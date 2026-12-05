package com.promenar.infinity.data.story.orchestration

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.StorySummary
import com.promenar.infinity.data.story.storage.StoryRunEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
) {
    internal fun enqueue(
        run: StoryRunEntity, message: MessageEntity, reader: StoryReader, audience: List<String>?,
    ) {
        applicationScope.launch(Dispatchers.IO) {
            if (message.content.isBlank()) return@launch
            suspend fun validScope(): StoryScope? {
                val scope = access.openScope(message.sessionId, reader, reader, audience)
                val position = scope.chainOrder[message.id] ?: return null
                val distance = scope.activeChain.lastIndex - position
                // 只接纳同策略下的线性追加。切换分支后即使切回，修订差也不再等于祖先距离。
                return scope.takeIf {
                    it.policyRevision == run.expectedPolicyRevision &&
                        it.headRevision - run.expectedHeadRevision == distance.toLong() &&
                        it.messagesById[message.id] == message
                }
            }
            if (bestEffort { validScope() } == null) return@launch
            val embedding = bestEffort { embed?.invoke(message.content) }?.takeIf {
                it.modelKey.isNotBlank() && it.values.isNotEmpty() && it.values.all(Float::isFinite)
            }
            bestEffort {
                db.withTransaction {
                    val current = validScope() ?: return@withTransaction
                    retrieval.storeMemory(current, message.id, listOf(message.id), message.content,
                        embedding = embedding?.values, embeddingModelKey = embedding?.modelKey)
                }
            }
            if (extract == null) return@launch
            val scope = bestEffort { validScope() } ?: return@launch
            val history = scope.stageMessages().takeWhile { scope.chainOrder.getValue(it.id) <= scope.chainOrder.getValue(message.id) }
            val input = history.map { it.id to it.content }
            val extraction = bestEffort {
                val current = validScope() ?: return@bestEffort null
                if (history.any { current.messagesById[it.id] != it }) return@bestEffort null
                extract.invoke(input)
            } ?: return@launch
            if (extraction.facts.isNotEmpty()) bestEffort {
                db.withTransaction {
                    val current = validScope() ?: return@withTransaction
                    if (history.all { current.messagesById[it.id] == it }) {
                        graph.record(current, history.map { it.id }, extraction.facts)
                    }
                }
            }
            extraction.summary?.let { summary ->
                bestEffort {
                    db.withTransaction {
                        val current = validScope() ?: return@withTransaction
                        // 现有摘要以真实分支头标记版本，只在该提取输入仍到达活跃头时写回。
                        if (current.activeHeadMessageId == message.id && history.all { current.messagesById[it.id] == it }) {
                            retrieval.storeSummary(current, summary.coveredMessageIds, summary.text)
                        }
                    }
                }
            }
        }
    }

    private suspend fun <T> bestEffort(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
