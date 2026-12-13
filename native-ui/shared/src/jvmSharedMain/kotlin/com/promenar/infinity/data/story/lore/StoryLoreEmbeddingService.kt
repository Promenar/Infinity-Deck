package com.promenar.infinity.data.story.lore

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.rag.EmbeddingBatchException
import com.promenar.infinity.data.rag.EmbeddingTimeoutException
import java.io.IOException
import java.net.SocketTimeoutException
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageState.*
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStageStatus
import com.promenar.infinity.data.story.orchestration.StoryBackgroundStatusStore
import com.promenar.infinity.data.story.retrieval.toStoryBlob
import com.promenar.infinity.data.story.storage.StoryLoreEmbeddingEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

class StoryLoreEmbeddingRoute(
    val modelKey: String,
    val embed: suspend (List<String>) -> List<FloatArray>,
    val isCurrent: () -> Boolean = { true },
)

data class StoryLoreIndexStatus(
    val revision: Long,
    val indexedEntryIds: Set<String> = emptySet(),
    val stage: StoryBackgroundStageStatus = StoryBackgroundStageStatus(),
    val failedEntryIds: Set<String> = emptySet(),
)

class StoryLoreEmbeddingService(
    private val db: InfinityDatabase,
    private val applicationScope: CoroutineScope,
    private val route: () -> StoryLoreEmbeddingRoute?,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val rooms = db.storyRoomDao()
    private val jobs = mutableMapOf<String, Job>()
    private val deletingSessions = hashSetOf<String>()
    private val pending = hashSetOf<String>()
    private val state = MutableStateFlow<Map<String, Map<String, StoryLoreIndexStatus>>>(emptyMap())
    val status = state.asStateFlow()
    internal val background = StoryBackgroundStatusStore()

    fun ensureIndexed(sessionId: String, restart: Boolean = false) {
        synchronized(jobs) {
            if (sessionId in deletingSessions) return
            val previous = jobs[sessionId]
            if (previous != null && !restart) {
                pending += sessionId
                return
            }
            pending.remove(sessionId)
            previous?.cancel()
            val job = applicationScope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                try {
                    index(sessionId)
                } finally {
                    val owner = coroutineContext[Job]
                    synchronized(jobs) {
                        if (jobs[sessionId] === owner) {
                            jobs.remove(sessionId)
                            if (pending.remove(sessionId)) ensureIndexed(sessionId)
                        }
                    }
                }
            }
            jobs[sessionId] = job
            job.start()
        }
    }

    fun cancelSession(sessionId: String) {
        synchronized(jobs) {
            pending.remove(sessionId)
            jobs.remove(sessionId)?.cancel()
            state.value = state.value - sessionId
            background.updateLore(sessionId, emptyList())
        }
    }

    internal fun beginRoomDeletion(sessionId: String) {
        synchronized(jobs) {
            deletingSessions += sessionId
            cancelSession(sessionId)
        }
    }

    internal fun endRoomDeletion(sessionId: String) {
        synchronized(jobs) { deletingSessions.remove(sessionId) }
    }

    private suspend fun index(sessionId: String) {
        val owner = coroutineContext[Job]
        val bindings = db.runInDatabaseTransaction {
            if (rooms.getRoom(sessionId)?.playerSnapshot()?.roomConfig?.let { it.ragEnabled && it.ragTopK > 0 } != true) return@runInDatabaseTransaction emptyList()
            rooms.getLorebookBindings(sessionId)
        }
        fun publish(bindingId: String, value: StoryLoreIndexStatus) {
            synchronized(jobs) {
                if (jobs[sessionId] !== owner) return
                val existing = state.value[sessionId].orEmpty()
                val updated = existing + (bindingId to value)
                state.value = state.value + (sessionId to updated)
                background.updateLore(sessionId, updated.values.map { it.stage })
            }
        }
        synchronized(jobs) {
            if (jobs[sessionId] !== owner) return
            val revisions = bindings.associate { it.id to it.bindingRevision }
            val valid = state.value[sessionId].orEmpty().filter { (id, value) -> revisions[id] == value.revision }
            state.value = if (valid.isEmpty()) state.value - sessionId else state.value + (sessionId to valid)
            background.updateLore(sessionId, valid.values.map { it.stage })
        }
        val modelResult = runCatching { route() }
        val model = modelResult.getOrNull()
        for (binding in bindings) {
            val indexed = linkedSetOf<String>()
            var total = 0
            var unresolved = emptySet<String>()
            fun report(status: StoryBackgroundStageState, error: String? = null) = publish(binding.id,
                StoryLoreIndexStatus(binding.bindingRevision, indexed.toSet(),
                    StoryBackgroundStageStatus(status, indexed.size, total, error),
                    unresolved.takeIf { status == FAILED }.orEmpty()))
            try {
                val entries = LorebookCodec.decode(binding.bookSnapshotJson).entries
                    .filter { it.enabled && it.content.isNotBlank() }.distinctBy { it.id }
                total = entries.size
                unresolved = entries.mapTo(linkedSetOf()) { it.id }
                modelResult.getOrThrow()
                if (model == null) {
                    report(UNCONFIGURED, StoryLoreEmbeddingFailure.MODEL_NOT_CONFIGURED.summary)
                    continue
                }
                indexed += rooms.getLoreEmbeddings(binding.id, binding.bindingRevision, model.modelKey)
                    .map { it.entryId }.intersect(entries.map { it.id }.toSet())
                val pending = entries.filterNot { it.id in indexed }
                if (pending.isNotEmpty()) report(RUNNING)
                for (batch in pending.chunked(32)) {
                    unresolved = batch.mapTo(linkedSetOf()) { it.id }
                    val vectors = model.embed(batch.map { it.content })
                    check(vectors.size == batch.size && model.isCurrent()) { "世界书向量模型已变更或返回了不完整结果" }
                    val saved = db.runInDatabaseTransaction {
                        coroutineContext.ensureActive()
                        val current = rooms.getRoom(sessionId)
                        val currentBinding = rooms.getLorebookBindings(sessionId).firstOrNull { it.id == binding.id }
                        if (current?.playerSnapshot()?.roomConfig?.let { it.ragEnabled && it.ragTopK > 0 } != true ||
                            currentBinding?.bindingRevision != binding.bindingRevision ||
                            currentBinding.bookSnapshotJson != binding.bookSnapshotJson ||
                            !model.isCurrent()
                        ) return@runInDatabaseTransaction false
                        rooms.saveLoreEmbeddings(batch.zip(vectors).map { (entry, vector) ->
                            StoryLoreEmbeddingEntity(binding.id, binding.bindingRevision, entry.id, model.modelKey,
                                vector.toStoryBlob(), clock())
                        })
                        true
                    }
                    if (!saved) break
                    indexed += batch.map { it.id }
                    report(RUNNING)
                }
                if (indexed.size == total) report(SUCCESS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                report(FAILED, classifyStoryLoreEmbeddingFailure(failure).summary)
            }
        }
    }
}

internal enum class StoryLoreEmbeddingFailure(val summary: String) {
    MODEL_NOT_CONFIGURED("未配置向量模型"),
    TIMEOUT("世界书向量请求超时"),
    NETWORK_ERROR("世界书向量请求网络异常"),
    HTTP_4XX("世界书向量请求被服务拒绝"),
    HTTP_5XX("世界书向量服务异常"),
    UNKNOWN("世界书向量索引失败"),
}

internal fun classifyStoryLoreEmbeddingFailure(failure: Exception): StoryLoreEmbeddingFailure = when (failure) {
    is CancellationException -> throw failure
    is EmbeddingTimeoutException, is SocketTimeoutException -> StoryLoreEmbeddingFailure.TIMEOUT
    is EmbeddingBatchException -> when (failure.httpStatus) {
        in 400..499 -> StoryLoreEmbeddingFailure.HTTP_4XX
        in 500..599 -> StoryLoreEmbeddingFailure.HTTP_5XX
        // EmbeddingClient 当前以无状态码的固定异常包装传输层 IOException。
        null -> if (failure.message == "向量请求网络错误，请检查连接") StoryLoreEmbeddingFailure.NETWORK_ERROR
            else StoryLoreEmbeddingFailure.UNKNOWN
        else -> StoryLoreEmbeddingFailure.UNKNOWN
    }
    is IOException -> StoryLoreEmbeddingFailure.NETWORK_ERROR
    else -> StoryLoreEmbeddingFailure.UNKNOWN
}
