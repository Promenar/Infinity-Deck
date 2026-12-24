package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.generation.ContextPromptSection
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.catalog.StoryCanonSpoilerPolicy
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.isDirectorParticipation
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.story.external.referenceBlock
import com.promenar.infinity.data.story.orchestration.StoryExternalStatus
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.graph.StoryGraphProjection
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.interop.StoryMacroExpander
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.retrieval.*
import com.promenar.infinity.data.story.relation.StoryRelationService
import kotlinx.serialization.json.*

data class StoryContextOptions(
    val query: String? = null,
    val queryEmbedding: FloatArray? = null,
    val embeddingModelKey: String? = null,
    val memoryTopK: Int? = null,
    val loreBudget: LorebookBudget? = null,
    val stateToolsAvailable: Boolean = false,
    val estimateTokens: (String) -> Int = ApproximateTokenEstimator::estimate,
    val includeGraph: Boolean = true,
    val externalResult: StoryExternalContext? = null,
    val instruction: String = "",
    val tools: List<ProtocolTool> = emptyList(),
    val boardOverride: StoryStateBoardEnvelope? = null,
    val localExternalSearch: Boolean = false,
    val publicPlanningHistory: Boolean = false,
    val stateBoardPublicOnly: Boolean = false,
    val hostSettlementBoard: Boolean = false,
    val ownActorStateSecrets: Boolean = false,
    val playerIntent: String? = null,
)

class StoryExternalContext internal constructor(
    private val scope: StoryScope,
    private val config: StoryExternalKnowledgeConfig,
    private val query: String,
    private val result: StoryExternalResult,
) {
    internal fun resolve(current: StoryScope, configuration: StoryExternalKnowledgeConfig, currentQuery: String): StoryExternalResult =
        if (config != configuration || scope.sessionId != current.sessionId || scope.headRevision != current.headRevision ||
            scope.policyRevision != current.policyRevision || scope.activeHeadMessageId != current.activeHeadMessageId ||
            scope.speaker != current.speaker || scope.outputAudience != current.outputAudience || query != currentQuery
        ) StoryExternalResult(StoryExternalStatus.STALE_CONTEXT)
        else result
}

data class StoryTurnContext(
    val messages: List<StoryPromptMessage>,
    val memory: List<StoryMemoryHit>,
    val stateMemory: List<StoryStateMemory>,
    val stateBoardText: String,
    val lore: LorebookMatch,
    val graph: StoryGraphProjection,
    val summary: StorySummary?,
    val publicLore: LorebookMatch = lore,
    val publicGraph: StoryGraphProjection = graph,
    val publicMemory: List<StoryMemoryHit> = memory.filter { it.playerVisible },
    val external: StoryExternalResult? = null,
    internal val externalEvidence: StoryExternalResult? = null,
    internal val usageParts: List<ContextPromptSection> = emptyList(),
)

class StoryTurnContextBuilder(
    private val db: InfinityDatabase,
    private val retrieval: StoryRetrievalService = StoryRetrievalService(db),
    private val graph: StoryGraphService = StoryGraphService(db),
    private val externalKnowledgeService: StoryExternalKnowledgeService = StoryExternalKnowledgeService(db),
) {
    private val rooms = db.storyRoomDao()
    private val access = StoryAccessPolicy(db)
    private val state = StoryStateProjection(db)
    private val projector = StoryMessageProjector(db)
    private val dice = StoryDiceProjection(db)
    private val relationSnapshots = StoryRelationService(db)

    internal suspend fun summaryCoverage(scope: StoryScope): Int = retrieval.findSummary(scope)?.coveredMessageIds.orEmpty().size

    suspend fun build(scope: StoryScope, options: StoryContextOptions = StoryContextOptions()): StoryTurnContext =
        db.runInDatabaseTransaction {
            access.requireCurrent(scope, verifyHistory = true)
            val publicScope = if (scope.outputAudience == null) scope else StoryScope(
                scope.room, scope.activeChain, scope.participants.values.toList(),
                StoryReader.Player, scope.speaker, null, scope.access, presenceByMessage = scope.presenceByMessage,
                excludedStageMessageIds = scope.excludedStageMessageIds,
            )
            val historyScope = if (options.publicPlanningHistory) publicScope else scope
            val history = projector.attributed(historyScope)
            val historyText = historyScope.stageMessages().map(historyScope::cleanStoryHistoryText).filter(String::isNotBlank)
            val query = options.query ?: historyText.lastOrNull().orEmpty()
            val player = scope.room.playerSnapshot()
            val config = player.roomConfig
            val directorParticipation = scope.room.isDirectorParticipation()
            val topK = minOf(options.memoryTopK ?: config.ragTopK, config.ragTopK).coerceAtLeast(0)
            val externalConfig = config.externalKnowledge
            val allowsBackstage = scope.speaker == StoryReader.Gm && scope.outputAudience == listOf("GM") &&
                (scope.room.allowBackstageActions || directorParticipation) &&
                (externalConfig.spoilerPolicy == StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA ||
                    externalConfig.gmOnlyDocumentIds.isNotEmpty() || externalConfig.gmOnlyFolderIds.isNotEmpty())
            val externalCandidates = if (topK == 0 || !config.externalKnowledge.enabled) null else {
                val result = options.externalResult?.resolve(scope, config.externalKnowledge, query)
                    ?: if (options.localExternalSearch) externalKnowledgeService.retrieve(
                        scope.sessionId, config.externalKnowledge, query, null, null,
                        scope.speaker, scope.outputAudience, allowsBackstage, options.loreBudget?.availableTokens ?: 96_000,
                        options.estimateTokens, rankForSharedBudget = true,
                    ) else null
                result?.let {
                    if ((!allowsBackstage && it.hasBackstage) ||
                        !externalKnowledgeService.sourcesAreCurrent(config.externalKnowledge, it)
                    ) StoryExternalResult(StoryExternalStatus.STALE_CONTEXT) else it
                }
            }
            val effective = options.copy(
                queryEmbedding = options.queryEmbedding.takeIf { config.ragEnabled && topK > 0 },
                embeddingModelKey = options.embeddingModelKey.takeIf { config.ragEnabled && topK > 0 },
                loreBudget = options.loreBudget ?: StoryContextBudgetResolver.resolve(null, config.contextBudgetPreset,
                    config.ragEnabled && topK > 0).toLorebookBudget(),
            )
            val playerIntent = options.playerIntent
            // 摘要须匹配当前轨道的来源与可见历史前缀。扩写省略独立检索的状态记忆。
            val stateMemory = if (playerIntent == null) retrieval.latestState(historyScope) else emptyList()
            val summary = retrieval.findSummary(historyScope)
            val covered = summary?.coveredMessageIds.orEmpty().toHashSet()
            val dialogue = history.filterNot { it.first in covered }.map { it.second }
            val graphEnabled = config.graphEnabled && effective.includeGraph
            val emptyGraph = StoryGraphProjection(emptyList(), emptyList(), emptyList())
            val relations = if (graphEnabled) graph.query(historyScope, query) else emptyGraph
            val offeredStateTools = options.tools.map { it.function.name }.filterTo(hashSetOf()) { it.startsWith("state_") }
                .takeIf { options.tools.isNotEmpty() }
            val stateToolsAvailable = effective.stateToolsAvailable && (offeredStateTools == null || offeredStateTools.isNotEmpty())
            val stateText = state.format(
                historyScope, stateToolsAvailable, options.boardOverride, offeredStateTools,
                publicOnly = options.stateBoardPublicOnly, hostSettlement = options.hostSettlementBoard,
                ownActorSecrets = options.ownActorStateSecrets, playerIntentExpansion = playerIntent != null,
            )
            val seat = when (val speaker = scope.speaker) {
                StoryReader.Gm -> scope.gmSeat
                is StoryReader.Character -> scope.participants[speaker.participantId]
                else -> null
            }
            val actor = seat?.takeUnless { scope.speaker == StoryReader.Gm }?.snapshot()
            val actorName = seat?.storyDisplayName ?: player.name

            fun expand(value: String) = StoryMacroExpander.expand(value, actorName, player.name)
            val scenario = player.scenario
            val castText = formatCast(scope)
            val base = listOf(options.instruction, castText)
            val character = buildList {
                if (scope.speaker == StoryReader.Gm) {
                    add("你是戏外客观主持人，负责幕后调度、规则和状态结算。剧中的系统或 GM 由角色席位扮演。")
                }
                if (actor != null && seat != null) {
                    add(expand(seat.promptOverride ?: actor.systemPrompt))
                    addAll(listOf(actor.description, actor.personality, actor.scenario, actor.messageExamples).map(::expand))
                    val soul = listOf(
                        "外貌形象" to actor.appearance, "语言风格与口癖" to actor.speechStyle,
                        "行为习惯与小动作" to actor.mannerisms, "行动原则与底线" to actor.boundaries,
                    ).filter { (_, value) -> value.isNotBlank() }
                    if (soul.isNotEmpty()) add(soul.joinToString("\n", prefix = "## 角色灵魂档案\n") { (label, value) ->
                        "$label：${expand(value)}"
                    })
                    if (scope.outputAudience != null && scope.allows(scope.access.encode(listOf(scope.speaker.key)))) {
                        add(expand(seat.secretNotes))
                    }
                }
                if (!directorParticipation) add(expand(player.description))
                if (listOf(scenario.premise, scenario.currentAct, scenario.publicObjective).any(String::isNotBlank)) {
                    add(listOf("## 剧本公开设定", scenario.premise, scenario.currentAct, scenario.publicObjective)
                        .filter(String::isNotBlank).joinToString("\n", transform = ::expand))
                }
                if (scope.speaker == StoryReader.Gm && scope.outputAudience == listOf("GM") &&
                    listOf(scenario.hiddenTruth, scenario.worldTimeline, scenario.privateObjective).any(String::isNotBlank)
                ) {
                    add(listOf("## 主持人幕后设定",
                        "时间轴仅在玩家未干预时按惯性推进。以当前分支已发生剧情为准，禁止强行拉回原定路线。幕后设定仅用于内部判断。",
                        scenario.hiddenTruth, scenario.worldTimeline, scenario.privateObjective)
                        .filter(String::isNotBlank).joinToString("\n", transform = ::expand))
                }
                if (!directorParticipation && scope.speaker == StoryReader.Player && scope.allows(scope.access.encode(listOf("PLAYER")))) {
                    add(expand(player.secretNotes))
                }
            }.filter(String::isNotBlank)
            val actorAfter = expand(actor?.postHistoryInstructions.orEmpty())
            val stateParts = listOf(stateText, if (stateMemory.isEmpty()) "" else
                "## 状态记忆\n" + stateMemory.joinToString("\n") { "${it.subjectId} · ${it.attribute} = ${it.value}" })
            val graphText = if (relations.edges.isEmpty()) "" else "## 剧情关系\n" +
                relations.paths.joinToString("\n") { path ->
                    path.joinToString(" / ") { "${it.source} → ${it.relation} → ${it.target}" }
                }
            val summaryText = summary?.let { "## 前情摘要\n${it.text}" }.orEmpty()
            // 主持人规划使用真实授权作用域，公开历史裁剪不改变幕后判定权限。
            val diceText = if (playerIntent == null) dice.format(if (scope.speaker == StoryReader.Gm) scope else historyScope,
                hostPhase = options.publicPlanningHistory || options.hostSettlementBoard) else ""
            val relationText = if (playerIntent == null) relationSnapshots.format(if (scope.speaker == StoryReader.Gm) scope else historyScope,
                hostPhase = options.publicPlanningHistory || options.hostSettlementBoard) else ""
            val fixedParts = usageParts(base, character + actorAfter, stateParts, summaryText, graphText, dialogue) +
                ContextPromptSection("dice_log", diceText) + ContextPromptSection("relations", relationText)
            val fixedTokens = fixedParts.filter { it.content.isNotBlank() }.sumOf {
                effective.estimateTokens(it.content + "\n\n").toLong()
            } + (dialogue.size + 3) * 4L + estimateStoryTools(options.tools).toLong()
            val budget = requireNotNull(effective.loreBudget)
            val remaining = (budget.availableTokens - fixedTokens).coerceAtLeast(0).toInt()

            val mandatory = if (playerIntent == null) {
                matchLore(scope, historyText, effective.copy(loreBudget = budget.copy(availableTokens = remaining)), ::expand)
            } else LorebookMatch(emptyMap(), emptyList(), 0)
            val memories = retrieval.searchMemory(historyScope, query, topK, effective.queryEmbedding, effective.embeddingModelKey)
            val selected = selectStoryRecall(topK, remaining - mandatory.usedTokens, mandatory.semanticCandidates,
                memories, externalCandidates, effective.estimateTokens)
            val loreHits = mandatory.hits + selected.lore
            val lore = mandatory.copy(
                hits = loreHits,
                byPosition = loreHits.groupBy { it.entry.insertionPosition },
                usedTokens = loreHits.sumOf { it.tokens },
                semanticHitCount = selected.lore.size,
                semanticCandidates = emptyList(),
            )
            val memory = selected.memory
            val external = selected.external
            val publicHistory = if (publicScope === scope) historyText else
                publicScope.stageMessages().map(publicScope::cleanStoryHistoryText).filter(String::isNotBlank)
            val publicQuery = publicHistory.lastOrNull().orEmpty()
            val publicLore = if (playerIntent != null || publicScope === scope) lore else matchLore(publicScope,
                publicHistory, effective.copy(queryEmbedding = null), ::expand)
            val publicMemory = if (publicScope === scope) memory.filter { it.playerVisible }
                else retrieval.searchMemory(publicScope, publicQuery, topK)
            val publicGraph = when {
                publicScope === scope -> relations
                graphEnabled -> graph.query(publicScope, publicQuery)
                else -> emptyGraph
            }

            fun loreText(position: LoreInsertionPosition) =
                lore.byPosition[position].orEmpty().joinToString("\n") { expand(it.entry.content) }

            // 检索已按授权来源清洗正文，注入与预算共用同一份文本。
            val memoryText = if (memory.isEmpty()) "" else "## 剧场记忆\n" + memory.joinToString("\n") { it.text }
            val externalText = listOfNotNull(
                external?.let { referenceBlock(it.snippets, it.graphPaths, backstage = false) },
                external?.let { referenceBlock(it.backstageSnippets, it.backstageGraphPaths, backstage = true) },
            )
            val system = (listOf(loreText(LoreInsertionPosition.BEFORE_CHAR)) + character +
                listOf(loreText(LoreInsertionPosition.AFTER_CHAR), castText) + stateParts +
                listOf(memoryText, graphText, diceText, relationText, summaryText, loreText(LoreInsertionPosition.BEFORE_HISTORY)) + externalText)
                .filter(String::isNotBlank).joinToString("\n\n")
            val afterHistory = listOf(loreText(LoreInsertionPosition.AFTER_HISTORY), actorAfter)
                .filter(String::isNotBlank).joinToString("\n\n")
            val messages = buildList {
                if (options.instruction.isNotBlank()) add(StoryPromptMessage("system", options.instruction))
                if (system.isNotBlank()) add(StoryPromptMessage("system", system))
                addAll(dialogue)
                if (afterHistory.isNotBlank()) add(StoryPromptMessage("system", afterHistory))
                playerIntent?.let { add(StoryPromptMessage("user", it)) }
            }
            val parts = fixedParts +
                lore.hits.map { ContextPromptSection(if (it.reason == LoreHitReason.SEMANTIC) "rag_lore" else "lorebook", expand(it.entry.content)) } +
                ContextPromptSection("rag_history", memoryText) +
                externalText.map { ContextPromptSection("external_knowledge", it) }
            StoryTurnContext(messages, memory, stateMemory, stateText, lore, relations, summary, publicLore, publicGraph, publicMemory,
                external, externalCandidates, parts)
        }

    private fun usageParts(
        base: List<String>, character: List<String>, state: List<String>, summary: String,
        graph: String, dialogue: List<StoryPromptMessage>,
    ) = base.map { ContextPromptSection("stage_instructions", it) } +
        character.map { ContextPromptSection("character_scenario", it) } +
        state.map { ContextPromptSection("state_board", it) } +
        ContextPromptSection("history_summary", summary) +
        ContextPromptSection("story_graph", graph) +
        dialogue.map { ContextPromptSection("uncompressed_dialogue", it.content) }

    private fun formatCast(scope: StoryScope): String {
        val seats = scope.participants.values.sortedWith(compareBy({ it.sortIndex }, { it.displayName }))
            .filter { it.isActiveOnBranch() }.map { it to it.snapshot() }
        fun publicText(text: String): String =
            scope.participants.keys.fold(text) { value, id -> value.replace(id, "", ignoreCase = true) }

        val (present, absent) = seats.partition { (seat, _) -> seat.presence == "PRESENT" }
        return buildString {
            appendLine("## 当前席位状态")
            append("在场：")
            append(present.joinToString("、") { (seat, _) ->
                "${publicText(seat.storyDisplayName)}（${if (seat.kind == "GM") "主持人" else "角色"}）"
            }.ifEmpty { "无" })
            if (scope.speaker == StoryReader.Gm || scope.speaker == StoryReader.Player) {
                for ((seat, profile) in present) {
                    if (seat.kind != "CHARACTER") continue
                    val details = listOf("外貌形象" to profile.appearance, "行为习惯与小动作" to profile.mannerisms)
                        .filter { (_, value) -> value.isNotBlank() }
                    if (details.isNotEmpty()) {
                        appendLine()
                        append(publicText(seat.storyDisplayName))
                        append("：")
                        append(details.joinToString("；") { (label, value) -> "$label：${publicText(value)}" })
                    }
                }
            }
            if (absent.isNotEmpty()) {
                appendLine()
                append("暂离：")
                appendLine(absent.joinToString("、") { (seat, snapshot) ->
                    val name = publicText(seat.storyDisplayName)
                    val note = if (seat.kind == "GM") "" else publicText(snapshot.absenceNote)
                    if (note.isBlank()) name else "$name（$note）"
                })
                append("暂离角色当前不在剧情现场，请勿描写其直接在场发言或面对面互动，除非剧情明确安排其回归现场。")
            }
        }
    }

    private suspend fun matchLore(
        scope: StoryScope, history: List<String>, options: StoryContextOptions, expand: (String) -> String,
    ): LorebookMatch {
        val visible = mutableListOf<LorebookEntry>()
        val semantic = mutableMapOf<Pair<Int, String>, Double>()
        for ((index, binding) in rooms.getLorebookBindings(scope.sessionId).withIndex()) {
            val snapshot = runCatching { LorebookCodec.decode(binding.bookSnapshotJson) }.getOrNull() ?: continue
            val acl = runCatching { StoryJson.decode(binding.entryAclMapJson).storyObject() }.getOrNull() ?: continue
            val entries = snapshot.entriesForBinding(index).filter { entry ->
                if (!entry.enabled) return@filter false
                when (val encoded = acl[entry.id]) {
                    JsonNull -> entry.visibleRoles == null
                    is JsonArray -> entry.visibleRoles != null && scope.allows(encoded.toString())
                    else -> false
                }
            }
            visible += entries.map { it.copy(visibleRoles = null) }
            if (entries.isEmpty() || options.embeddingModelKey == null || options.queryEmbedding == null) continue
            val eligible = entries.map { it.id }.toSet()
            for (row in rooms.getLoreEmbeddings(binding.id, binding.bindingRevision, options.embeddingModelKey)) {
                if (row.entryId !in eligible) continue
                val score = storyCosine(options.queryEmbedding, row.embedding) ?: continue
                semantic[index to row.entryId] = score
            }
        }
        return LorebookMatcher.matchForSharedRecall(visible, history, { semantic[it.bindOrder to it.id] }, requireNotNull(options.loreBudget),
            { options.estimateTokens(expand(it) + "\n\n") })
    }
}
