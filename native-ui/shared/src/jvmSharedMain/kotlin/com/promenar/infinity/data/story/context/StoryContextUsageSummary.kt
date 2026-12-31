package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.generation.ContextUsageCategory
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.outputAudienceNames
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryToolBridge
import com.promenar.infinity.data.story.orchestration.StoryToolContext
import com.promenar.infinity.data.story.orchestration.actorInstruction
import com.promenar.infinity.data.story.orchestration.isAvailable
import com.promenar.infinity.data.story.orchestration.narratorInstruction
import com.promenar.infinity.data.story.orchestration.reader

data class StoryContextUsageSummary(
    val usedTokens: Int,
    val maxTokens: Int,
    val autoCompactionThreshold: Double,
    val keepRecentMessages: Int,
    val ragTopK: Int,
    val canCompactNow: Boolean,
    val categories: List<ContextUsageCategory>,
) {
    internal val shouldCompact: Boolean get() = canCompactNow && usedTokens >= maxTokens * autoCompactionThreshold
}

internal fun estimateStoryTools(tools: List<ProtocolTool>): Int = tools.sumOf {
    ApproximateTokenEstimator.estimate(it.function.name + it.function.description + it.function.parameters).toLong()
}.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

internal class StoryContextUsageEstimator(
    db: InfinityDatabase,
    private val access: StoryAccessPolicy = StoryAccessPolicy(db),
    private val builder: StoryTurnContextBuilder = StoryTurnContextBuilder(db),
) {
    constructor(db: InfinityDatabase, access: StoryAccessPolicy, graph: com.promenar.infinity.data.story.graph.StoryGraphService) :
        this(db, access, StoryTurnContextBuilder(db, graph = graph))

    private val bridge = StoryToolBridge()

    suspend fun estimate(
        scope: StoryScope, roomModelId: String?, gateway: StoryLlmGateway?,
    ): StoryContextUsageSummary {
        val config = scope.room.playerSnapshot().roomConfig
        val cast = scope.participants.values.toList()
        val available = cast.filter { it.kind == "CHARACTER" && it.isAvailable() }
        // 采用活跃分支最近的台前 AI 类型，开场时优先采用首个可发言角色。
        val visible = scope.stageMessages()
        val lastAi = visible.asReversed().firstOrNull { it.role == "assistant" && it.storyAuthorKind in setOf("CHARACTER", "NARRATOR") }
        val actor = if (scope.speaker is StoryReader.Character) {
            available.find { it.id == scope.speaker.participantId }
        } else if (scope.outputAudience == null) {
            if (lastAi?.storyAuthorKind == "NARRATOR") null
            else available.find { it.id == lastAi?.storyParticipantId } ?: available.firstOrNull()
        } else cast.find { it.reader() == scope.speaker && it.isAvailable() }
        val stage = if (actor == null) scope else access.withSpeaker(scope, actor.reader(), scope.outputAudience)
        val tools = actor?.let {
            bridge.tools(StoryToolContext(it, cast, scope.outputAudience, scope.room.allowSelfStateWrite))
        }.orEmpty()
        val audienceNames = stage.outputAudienceNames()
        val instruction = actor?.let { actorInstruction(it, audienceNames, false, config) }
            ?: narratorInstruction(config, audienceNames)
        val preferredModel = if (actor == null && scope.outputAudience == null) config.narratorModelId else actor?.modelId
        val contextLength = gateway?.let { it.modelContextLength(it.resolveModelId(preferredModel ?: roomModelId)) }
        val budget = StoryContextBudgetResolver.resolve(contextLength, ragEnabled = config.ragEnabled && config.ragTopK > 0)
        val context = builder.build(stage, StoryContextOptions(
            loreBudget = budget.toLorebookBudget(), stateToolsAvailable = tools.isNotEmpty(),
            instruction = instruction, tools = tools, localExternalSearch = true,
            stateBoardPublicOnly = stage.outputAudience == null && stage.speaker == StoryReader.Player,
            ownActorStateSecrets = stage.outputAudience == null && stage.speaker is StoryReader.Character,
        ))
        val covered = if (stage.speaker == scope.speaker) context.summary?.coveredMessageIds.orEmpty().size
            else builder.summaryCoverage(scope)
        return summarize(config, budget.modelContextLength, visible.size - covered, context, tools)
    }

    private fun summarize(
        config: StoryRoomConfig, maxTokens: Int, remainingMessages: Int, context: StoryTurnContext, tools: List<ProtocolTool>,
    ): StoryContextUsageSummary {
        val counts = context.usageParts.groupingBy { it.id }.fold(0L) { tokens, section ->
            tokens + ApproximateTokenEstimator.estimate(section.content)
        }
        var capacity = Int.MAX_VALUE.toLong()
        fun leaf(id: String, tokens: Long): ContextUsageCategory {
            val count = minOf(tokens, capacity)
            capacity -= count
            return ContextUsageCategory(id, count.toInt())
        }
        fun group(id: String, children: List<ContextUsageCategory>) = ContextUsageCategory(id, children.sumOf { it.tokens }, children)
        fun part(id: String) = leaf(id, counts[id] ?: 0)
        val systemOverhead = context.messages.count { it.role == "system" } * 4L
        val dialogueOverhead = context.messages.count { it.role != "system" } * 4L
        val categories = listOf(
            group("system_prompt", listOf(
                leaf("stage_instructions", (counts["stage_instructions"] ?: 0) + systemOverhead),
                part("character_scenario"), part("lorebook"), part("state_board"), part("history_summary"), part("dice_log"), part("relations"),
            )),
            group("tool_definitions", listOf(leaf("story_tools", estimateStoryTools(tools).toLong()))),
            group("conversation", listOf(
                leaf("uncompressed_dialogue", (counts["uncompressed_dialogue"] ?: 0) + dialogueOverhead),
                part("rag_history"), part("rag_lore"), part("external_knowledge"), part("story_graph"),
            )),
        )
        return StoryContextUsageSummary(categories.sumOf { it.tokens }, maxTokens, config.autoCompactionThreshold,
            config.keepRecentMessages, config.ragTopK, remainingMessages > config.keepRecentMessages, categories)
    }
}
