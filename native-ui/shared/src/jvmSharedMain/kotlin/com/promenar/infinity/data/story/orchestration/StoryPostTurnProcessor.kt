package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingService
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.StorySummary
import com.promenar.infinity.data.story.context.StoryContextUsageEstimator
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow

data class StoryTurnEmbedding(val modelKey: String, val values: FloatArray)

data class StoryPostTurnExtraction(
    val facts: List<StoryGraphFact> = emptyList(),
    val summary: StorySummary? = null,
)

class StoryPostTurnProcessor(
    private val db: InfinityDatabase,
    private val applicationScope: CoroutineScope,
    private val access: StoryAccessPolicy,
    private val retrieval: StoryRetrievalService,
    private val graph: StoryGraphService,
    private val embed: (suspend (String) -> StoryTurnEmbedding?)? = null,
    private val extract: (suspend (List<Pair<String, String>>) -> StoryPostTurnExtraction)? = null,
    private val gateway: StoryLlmGateway? = null,
    private val summaryModelId: () -> String? = { null },
    private val lore: StoryLoreEmbeddingService? = null,
) {
    private val store = StoryRunStore(db, access, System::currentTimeMillis)
    private val extractor = gateway?.let(::StoryBackgroundExtractor)
    private val usage = StoryContextUsageEstimator(db, access)
    private val jobs = mutableMapOf<String, MutableSet<Job>>()
    private val deletingSessions = hashSetOf<String>()
    private val background = lore?.background ?: StoryBackgroundStatusStore()
    val status: StateFlow<Map<String, StoryRoomBackgroundStatus>> = background.state

    fun cancelSession(sessionId: String) {
        synchronized(jobs) {
            jobs.remove(sessionId)?.forEach { it.cancel() }
            background.remove(sessionId)
        }
    }

    internal fun beginRoomDeletion(sessionId: String) {
        lore?.beginRoomDeletion(sessionId)
        synchronized(jobs) {
            deletingSessions += sessionId
            cancelSession(sessionId)
        }
    }

    internal fun endRoomDeletion(sessionId: String) {
        synchronized(jobs) { deletingSessions.remove(sessionId) }
        lore?.endRoomDeletion(sessionId)
    }

    fun retryBackgroundTasks(sessionId: String) {
        lore?.ensureIndexed(sessionId, restart = true)
        launch(sessionId) {
            val scope = db.runInDatabaseTransaction {
                if (store.rooms.getRoom(sessionId) == null) return@runInDatabaseTransaction null
                access.openScope(sessionId, StoryReader.Player, StoryReader.Player)
            } ?: return@launch
            for ((index, message) in scope.activeChain.withIndex()) {
                if (message.content.isBlank()) continue
                val audience = runCatching { scope.access.decode(message.visibleToJson)?.sorted() }.getOrElse { continue }
                val reader = when (message.storyAuthorKind) {
                    "GM" -> StoryReader.Gm
                    "CHARACTER" -> StoryReader.Character(requireNotNull(message.storyParticipantId))
                    else -> StoryReader.Player
                }
                process(message, reader, audience, scope.headRevision - scope.activeChain.revisionsAfter(index))
            }
        }
    }

    internal fun enqueue(run: StoryRunEntity, message: MessageEntity, reader: StoryReader, audience: List<String>?) {
        enqueue(message, reader, audience, run.expectedHeadRevision)
    }

    internal fun enqueue(message: MessageEntity, reader: StoryReader, audience: List<String>?, headRevision: Long) {
        launch(message.sessionId) {
            process(message, reader, audience, headRevision)
        }
    }

    private fun launch(sessionId: String, block: suspend () -> Unit) {
        synchronized(jobs) {
            if (sessionId in deletingSessions) return
            val queue = jobs.getOrPut(sessionId) { linkedSetOf() }
            val predecessor = queue.lastOrNull()
            val job = applicationScope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                val owner = coroutineContext[Job]
                try {
                    predecessor?.join()
                    block()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // 数据库关闭或房间销毁时，后台任务随当前队列结束。
                } finally {
                    synchronized(jobs) {
                        jobs[sessionId]?.let { pending ->
                            pending.remove(owner)
                            if (pending.isEmpty()) jobs.remove(sessionId)
                        }
                    }
                }
            }
            queue += job
            job.start()
        }
    }

    private suspend fun process(
        message: MessageEntity, reader: StoryReader, audience: List<String>?, headRevision: Long,
    ) {
        if (message.content.isBlank()) return
        val id = message.sessionId
        val owner = currentCoroutineContext()[Job]
        suspend fun validScope(): StoryScope? {
            val current = try {
                access.openScope(id, StoryReader.Player, StoryReader.Player)
            } catch (_: IllegalArgumentException) {
                return null
            }
            val position = current.chainOrder[message.id] ?: return null
            val distance = current.activeChain.revisionsAfter(position)
            if (current.headRevision - headRevision != distance || current.messagesById[message.id] != message) return null
            val anchored = store.scopeFromParent(current, message.id)
            if (audience == null) return anchored
            return try {
                access.withSpeaker(anchored, reader, audience)
            } catch (_: IllegalArgumentException) {
                // 历史席位可能已退役，若玩家原已参与，则保留原受众处理私聊来源。
                if ("PLAYER" in audience) access.withSpeaker(anchored, StoryReader.Player, audience) else null
            }
        }
        val scope = db.runInDatabaseTransaction { validScope() } ?: return
        val config = scope.room.playerSnapshot().roomConfig
        fun publish(stage: Stage, status: StoryBackgroundStageStatus) {
            synchronized(jobs) {
                if (owner !in jobs[id].orEmpty()) return
                background.update(id) { previous ->
                    when (stage) {
                        Stage.MEMORY -> previous.copy(memoryEmbedding = status)
                        Stage.GRAPH -> previous.copy(graphExtraction = status)
                        Stage.SUMMARY -> previous.copy(rollingSummary = status)
                    }
                }
            }
        }
        suspend fun runStage(stage: Stage, error: String, work: suspend () -> StoryBackgroundStageState) {
            publish(stage, StoryBackgroundStageStatus(RUNNING, totalCount = 1))
            try {
                val result = work()
                publish(stage, StoryBackgroundStageStatus(result, if (result == SUCCESS) 1 else 0, 1))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                publish(stage, StoryBackgroundStageStatus(FAILED, totalCount = 1, lastError = error))
            }
        }

        if (config.ragEnabled && config.ragTopK > 0) runStage(Stage.MEMORY, "剧情记忆向量化失败") {
            var failure: Exception? = null
            val vector = try {
                embed?.invoke(message.content)?.also {
                    check(it.modelKey.isNotBlank() && it.values.isNotEmpty() && it.values.all(Float::isFinite))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error
                null
            }
            val saved = db.runInDatabaseTransaction {
                val current = validScope() ?: return@runInDatabaseTransaction false
                val currentRag = current.room.playerSnapshot().roomConfig.let { it.ragEnabled && it.ragTopK > 0 }
                val currentVector = vector.takeIf { currentRag }
                retrieval.storeMemory(current, message.id, listOf(message.id), message.content,
                    embedding = currentVector?.values, embeddingModelKey = currentVector?.modelKey)
                currentRag
            }
            failure?.let { throw it }
            if (!saved) IDLE else if (vector == null) UNCONFIGURED else SUCCESS
        } else {
            publish(Stage.MEMORY, StoryBackgroundStageStatus())
            db.runInDatabaseTransaction {
                validScope()?.let { retrieval.storeMemory(it, message.id, listOf(message.id), message.content) }
            }
        }

        val model = summaryModelId() ?: store.rooms.getSession(id)?.modelId
        if (config.graphEnabled && (extractor != null || extract != null)) runStage(Stage.GRAPH, "剧情关系抽取失败") {
            val inputs = listOf(message.id)
            val input = db.runInDatabaseTransaction {
                val current = validScope() ?: return@runInDatabaseTransaction null
                graph.extractionInput(current, inputs)
            } ?: return@runStage IDLE
            val result = extractor?.graph(id, model, input)
                ?: StoryBackgroundExtractor.Graph(extract?.invoke(listOf(message.id to message.content))?.facts.orEmpty())
            db.runInDatabaseTransaction {
                val latest = validScope() ?: return@runInDatabaseTransaction IDLE
                if (!latest.room.playerSnapshot().roomConfig.graphEnabled) return@runInDatabaseTransaction IDLE
                graph.record(latest, inputs, result.facts, result.nodes)
                SUCCESS
            }
        } else publish(Stage.GRAPH, StoryBackgroundStageStatus())

        val summaryGateway = gateway ?: return
        val candidates = db.runInDatabaseTransaction {
            val current = validScope() ?: return@runInDatabaseTransaction emptyList()
            val roomModel = store.rooms.getSession(id)?.modelId
            StoryCompaction.scopes(current, access).mapNotNull { candidate ->
                val compaction = StoryCompaction.prepare(candidate, retrieval) ?: return@mapNotNull null
                if (usage.estimate(candidate, roomModel, summaryGateway).shouldCompact) candidate to compaction else null
            }
        }
        if (candidates.isEmpty()) return
        runStage(Stage.SUMMARY, "前情摘要生成失败") {
            var saved = false
            for ((summaryScope, compaction) in candidates) {
                val trace = StoryHostTrace(id, StoryLiveStage.COMPACTION)
                val status = trace.track {
                    val summary = compaction.generate(summaryScope, summaryGateway, model, trace)
                    trace.failureAt(StoryHostFailure.COMMIT_FAILED)
                    val committed = db.runInDatabaseTransaction {
                        val current = validScope() ?: return@runInDatabaseTransaction false
                        if (current.policyRevision != summaryScope.policyRevision) return@runInDatabaseTransaction false
                        val latest = if (summaryScope.speaker is StoryReader.Character && summaryScope.outputAudience == null) {
                            access.withSpeaker(current, summaryScope.speaker, null)
                        } else current
                        if (latest.stageMessages() != compaction.visible ||
                            retrieval.findSummary(latest) != compaction.previous
                        ) return@runInDatabaseTransaction false
                        retrieval.storeSummary(latest, compaction.coveredMessageIds, summary, anchorAtHead = true)
                        true
                    }
                    if (committed) trace.complete() else trace.stale()
                    committed
                }
                if (status && summaryScope.speaker is StoryReader.Character && summaryScope.outputAudience == null) {
                    recordMessageOperation(id, "COMPACT_CHARACTER_CONTEXT", "COMPLETED", summaryScope.headRevision)
                }
                saved = saved || status
            }
            if (saved) SUCCESS else IDLE
        }
    }

    private enum class Stage { MEMORY, GRAPH, SUMMARY }
}
