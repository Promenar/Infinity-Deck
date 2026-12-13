package com.promenar.infinity.data.mediagen.queue

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.domain.mediagen.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 明确注入真实注册表与后端；不安装模块时不执行媒体任务。 */
class MediaGenerationModule internal constructor(
    private val host: MediaQueueHost,
    database: InfinityDatabase,
    val registry: MediaChannelRegistry,
    bindings: List<MediaBackendBinding>,
    concurrency: MediaQueueConcurrency = MediaQueueConcurrency(),
    requestAvailable: suspend (MediaGenerationRequest) -> Boolean = { true },
) : AutoCloseable {
    constructor(
        context: LegacyContext,
        database: InfinityDatabase,
        registry: MediaChannelRegistry,
        bindings: List<MediaBackendBinding>,
        concurrency: MediaQueueConcurrency = MediaQueueConcurrency(),
        requestAvailable: suspend (MediaGenerationRequest) -> Boolean = { true },
    ) : this(platformMediaQueueHost(context), database, registry, bindings, concurrency, requestAvailable)

    constructor(
        database: InfinityDatabase,
        registry: MediaChannelRegistry,
        bindings: List<MediaBackendBinding>,
        concurrency: MediaQueueConcurrency = MediaQueueConcurrency(),
        requestAvailable: suspend (MediaGenerationRequest) -> Boolean = { true },
        messages: MediaQueueMessages = MediaQueueMessages { it.name },
    ) : this(inProcessMediaQueueHost(messages), database, registry, bindings, concurrency, requestAvailable)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _background = MutableStateFlow(MediaQueueBackgroundState.IDLE)
    val background: StateFlow<MediaQueueBackgroundState> = _background.asStateFlow()
    val queue = PersistentMediaGenerationQueue(RoomMediaTaskStore(database), registry, bindings,
        concurrency = concurrency,
        messages = host.messages,
        wake = ::resume,
        requestAvailable = { request -> database.sessionDao().getById(request.sessionId) != null && requestAvailable(request) },
    )

    internal fun start() {
        scope.launch { host.start(::resume) }
        resume()
    }

    /** FGS 启动受限或超时后保留持久任务；应用下次回前台时重新唤醒。 */
    fun resume() {
        scope.launch {
            try {
                if (!queue.hasRunnableTasks()) return@launch
                host.run(queue)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _background.value = MediaQueueBackgroundState.WAITING_FOR_FOREGROUND
            }
        }
    }
    override fun close() { scope.cancel() }

    suspend fun shutdown() { scope.coroutineContext[Job]?.cancelAndJoin() }

    internal fun serviceStarted() { _background.value = MediaQueueBackgroundState.RUNNING }
    internal fun serviceStopped(interrupted: Boolean) {
        _background.value = if (interrupted) MediaQueueBackgroundState.WAITING_FOR_FOREGROUND else MediaQueueBackgroundState.IDLE
    }
}

enum class MediaQueueBackgroundState { IDLE, RUNNING, WAITING_FOR_FOREGROUND }

internal interface MediaQueueHost {
    val messages: MediaQueueMessages
    suspend fun start(resume: () -> Unit) = Unit
    suspend fun run(queue: PersistentMediaGenerationQueue)
}

internal fun inProcessMediaQueueHost(strings: MediaQueueMessages): MediaQueueHost = object : MediaQueueHost {
    override val messages = strings
    override suspend fun run(queue: PersistentMediaGenerationQueue) = queue.runUntilIdle()
}

internal expect fun platformMediaQueueHost(context: LegacyContext): MediaQueueHost
