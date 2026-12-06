package com.promenar.infinity.data.story.context

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.graph.StoryGraphProjection
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.interop.StoryMacroExpander
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.retrieval.*
import kotlinx.serialization.json.*

data class StoryContextOptions(
    val query: String? = null,
    val queryEmbedding: FloatArray? = null,
    val embeddingModelKey: String? = null,
    val memoryTopK: Int = 5,
    val loreBudget: LorebookBudget = LorebookBudget(1600, 600),
    val stateToolsAvailable: Boolean = false,
    val estimateTokens: (String) -> Int = { (it.length + 2) / 3 },
)

data class StoryTurnContext(
    val messages: List<StoryPromptMessage>,
    val memory: List<StoryMemoryHit>,
    val stateMemory: List<StoryStateMemory>,
    val stateBoardText: String,
    val lore: LorebookMatch,
    val graph: StoryGraphProjection,
    val summary: StorySummary?,
)

class StoryTurnContextBuilder(
    private val db: InfinityDatabase,
    private val retrieval: StoryRetrievalService = StoryRetrievalService(db),
    private val graph: StoryGraphService = StoryGraphService(db),
) {
    private val rooms = db.storyRoomDao()
    private val access = StoryAccessPolicy(db)
    private val state = StoryStateProjection(db)
    private val projector = StoryMessageProjector(db)

    suspend fun build(scope: StoryScope, options: StoryContextOptions = StoryContextOptions()): StoryTurnContext =
        db.withTransaction {
            access.requireCurrent(scope, verifyHistory = true)
            val history = projector.attributed(scope)
            val historyText = scope.stageMessages().map { it.content }
            val query = options.query ?: historyText.lastOrNull().orEmpty()
            val memory = retrieval.searchMemory(scope, query, options.memoryTopK, options.queryEmbedding, options.embeddingModelKey)
            val stateMemory = retrieval.latestState(scope)
            val summary = retrieval.findSummary(scope)
            val relations = graph.query(scope, query)
            val stateText = state.format(scope, options.stateToolsAvailable)
            val lore = matchLore(scope, historyText, options)
            val seat = when (val speaker = scope.speaker) {
                StoryReader.Gm -> scope.gmSeat
                is StoryReader.Character -> scope.participants[speaker.participantId]
                else -> null
            }
            val actor = seat?.snapshot()
            val player = scope.room.playerSnapshot()
            val actorName = seat?.displayName ?: player.name

            fun expand(value: String) = StoryMacroExpander.expand(value, actorName, player.name)
            fun loreText(position: LoreInsertionPosition) =
                lore.byPosition[position].orEmpty().joinToString("\n") { expand(it.entry.content) }

            val system = buildList {
                add(loreText(LoreInsertionPosition.BEFORE_CHAR))
                if (actor != null) {
                    add(expand(seat.promptOverride ?: actor.systemPrompt))
                    addAll(listOf(actor.description, actor.personality, actor.scenario, actor.messageExamples).map(::expand))
                    val ownerAcl = scope.access.encode(listOf(scope.speaker.key))
                    if (scope.outputAudience != null && scope.allows(ownerAcl)) {
                        add(expand(seat.secretNotes))
                    }
                }
                add(expand(player.description))
                if (scope.speaker == StoryReader.Player && scope.allows(scope.access.encode(listOf("PLAYER")))) {
                    add(expand(player.secretNotes))
                }
                add(loreText(LoreInsertionPosition.AFTER_CHAR))
                add(formatCast(scope))
                add(stateText)
                if (memory.isNotEmpty()) add("## 剧场记忆\n" + memory.joinToString("\n") { it.text })
                if (stateMemory.isNotEmpty()) add("## 状态记忆\n" + stateMemory.joinToString("\n") {
                    "${it.subjectId} · ${it.attribute} = ${it.value}"
                })
                if (relations.edges.isNotEmpty()) add("## 剧情关系\n" + relations.paths.joinToString("\n") { path ->
                    path.joinToString(" / ") { "${it.source} → ${it.relation} → ${it.target}" }
                })
                if (summary != null) add("## 前情摘要\n${summary.text}")
                add(loreText(LoreInsertionPosition.BEFORE_HISTORY))
            }.filter(String::isNotBlank).joinToString("\n\n")
            val afterHistory = listOf(loreText(LoreInsertionPosition.AFTER_HISTORY), expand(actor?.postHistoryInstructions.orEmpty()))
                .filter(String::isNotBlank).joinToString("\n\n")
            val messages = buildList {
                if (system.isNotBlank()) add(StoryPromptMessage("system", system))
                val covered = summary?.coveredMessageIds.orEmpty().toSet()
                history.filterNot { it.first in covered }.forEach { add(it.second) }
                if (afterHistory.isNotBlank()) add(StoryPromptMessage("system", afterHistory))
            }
            StoryTurnContext(messages, memory, stateMemory, stateText, lore, relations, summary)
        }

    private fun formatCast(scope: StoryScope): String {
        val seats = scope.participants.values.sortedWith(compareBy({ it.sortIndex }, { it.displayName }))
            .map { it to it.snapshot() }.filterNot { (_, snapshot) -> snapshot.retired }
        fun publicText(text: String): String =
            scope.participants.keys.fold(text) { value, id -> value.replace(id, "", ignoreCase = true) }

        val (present, absent) = seats.partition { (seat, _) -> seat.presence == "PRESENT" }
        return buildString {
            appendLine("## 当前席位状态")
            append("在场：")
            append(present.joinToString("、") { (seat, _) ->
                "${publicText(seat.displayName)}（${if (seat.kind == "GM") "GM" else "角色"}）"
            }.ifEmpty { "无" })
            if (absent.isNotEmpty()) {
                appendLine()
                append("暂离：")
                appendLine(absent.joinToString("、") { (seat, snapshot) ->
                    val name = publicText(seat.displayName)
                    val note = publicText(snapshot.absenceNote)
                    if (note.isBlank()) name else "$name（$note）"
                })
                append("暂离角色当前不在剧情现场，请勿描写其直接在场发言或面对面互动，除非剧情明确安排其回归现场。")
            }
        }
    }

    private suspend fun matchLore(scope: StoryScope, history: List<String>, options: StoryContextOptions): LorebookMatch {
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
        return LorebookMatcher.match(visible, history, { semantic[it.bindOrder to it.id] }, options.loreBudget, options.estimateTokens)
    }
}
