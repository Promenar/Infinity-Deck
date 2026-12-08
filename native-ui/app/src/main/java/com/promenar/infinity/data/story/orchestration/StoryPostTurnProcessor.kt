package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingService
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.StorySummary
import com.promenar.infinity.data.story.storage.StoryRunEntity
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.*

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
    gateway: StoryLlmGateway? = null,
    private val summaryModelId: () -> String? = { null },
    private val lore: StoryLoreEmbeddingService? = null,
) {
    private val store = StoryRunStore(db, access, System::currentTimeMillis)
    private val extractor = gateway?.let(::StoryBackgroundExtractor)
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
            val scope = db.withTransaction {
                if (store.rooms.getRoom(sessionId) == null) return@withTransaction null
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
                process(message, reader, audience, scope.headRevision - (scope.activeChain.lastIndex - index))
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
            val distance = current.activeChain.lastIndex - position
            if (current.headRevision - headRevision != distance.toLong() || current.messagesById[message.id] != message) return null
            val anchored = store.scopeFromParent(current, message.id)
            if (audience == null) return anchored
            return try {
                access.withSpeaker(anchored, reader, audience)
            } catch (_: IllegalArgumentException) {
                // 历史席位可能已退役，若玩家原已参与，则保留原受众处理私聊来源。
                if ("PLAYER" in audience) access.withSpeaker(anchored, StoryReader.Player, audience) else null
            }
        }
        val scope = db.withTransaction { validScope() } ?: return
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

        if (config.ragEnabled) runStage(Stage.MEMORY, "剧情记忆向量化失败") {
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
            val saved = db.withTransaction {
                val current = validScope() ?: return@withTransaction false
                val currentRag = current.room.playerSnapshot().roomConfig.ragEnabled
                val currentVector = vector.takeIf { currentRag }
                retrieval.storeMemory(current, message.id, listOf(message.id), message.content,
                    embedding = currentVector?.values, embeddingModelKey = currentVector?.modelKey)
                currentRag
            }
            failure?.let { throw it }
            if (!saved) IDLE else if (vector == null) UNCONFIGURED else SUCCESS
        } else {
            publish(Stage.MEMORY, StoryBackgroundStageStatus())
            db.withTransaction {
                validScope()?.let { retrieval.storeMemory(it, message.id, listOf(message.id), message.content) }
            }
        }

        val model = summaryModelId() ?: store.rooms.getSession(id)?.modelId
        if (config.graphEnabled && (extractor != null || extract != null)) runStage(Stage.GRAPH, "剧情关系抽取失败") {
            val inputs = listOf(message.id)
            val input = db.withTransaction {
                val current = validScope() ?: return@withTransaction null
                graph.extractionInput(current, inputs)
            } ?: return@runStage IDLE
            val result = extractor?.graph(id, model, input)
                ?: StoryBackgroundExtractor.Graph(extract?.invoke(listOf(message.id to message.content))?.facts.orEmpty())
            db.withTransaction {
                val latest = validScope() ?: return@withTransaction IDLE
                if (!latest.room.playerSnapshot().roomConfig.graphEnabled) return@withTransaction IDLE
                graph.record(latest, inputs, result.facts, result.nodes)
                SUCCESS
            }
        } else publish(Stage.GRAPH, StoryBackgroundStageStatus())

        if (extractor == null) return
        val (visible, previous) = db.withTransaction {
            val current = validScope() ?: return@withTransaction null
            current.stageMessages() to retrieval.findSummary(current)
        } ?: return
        val covered = previous?.coveredMessageIds.orEmpty().size
        if (visible.size - covered < 14) return
        val prefix = visible.dropLast(6)
        runStage(Stage.SUMMARY, "前情摘要生成失败") {
            val input = buildJsonObject {
                put("previousSummary", previous?.text)
                putJsonArray("messages") {
                    prefix.drop(covered).forEach { message ->
                        add(buildJsonObject {
                            put("author", scope.authorDisplayName(message))
                            put("content", message.content.take(4_000))
                        })
                    }
                }
            }
            val summary = extractor.summary(id, model, input.toString())
            db.withTransaction {
                val latest = validScope() ?: return@withTransaction IDLE
                if (latest.stageMessages() != visible) return@withTransaction IDLE
                retrieval.storeSummary(latest, prefix.map { it.id }, summary, anchorAtHead = true)
                SUCCESS
            }
        }
    }

    private enum class Stage { MEMORY, GRAPH, SUMMARY }
}
