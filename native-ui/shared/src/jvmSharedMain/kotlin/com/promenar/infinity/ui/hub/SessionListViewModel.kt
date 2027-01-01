package com.promenar.infinity.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.getAllSummaries
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.domain.usecase.newSessionDefaults
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 新建会话的默认模型：优先摘要模型，其次主模型；都未配置时为 null。 */
internal fun defaultNewSessionModelId(): String? = runCatching {
    val providerManager = ProviderManager.getInstance()
    providerManager.summaryModelId.value.takeIf { it.isNotBlank() }
        ?: providerManager.getMainConfiguredModelId()
}.getOrNull()

class SessionListViewModel(
    private val store: ChatStore,
    private val sessionRepository: ISessionRepository,
    private val agentRepository: AgentRepository,
    private val globalRagConfig: () -> RagConfiguration = { RagConfiguration() },
    /**
     * 可选的平台/协调式删除实现（例如 Android 端带工作区文件保留与通知反馈的删除协调器）。
     * 为 null 时执行基础删除：仅允许 [SessionFileRetentionMode.DELETE]，直接删除数据库行并同步 [ChatStore]。
     */
    private val deleteSessionAction: (suspend (sessionId: String, retentionMode: SessionFileRetentionMode) -> Unit)? = null,
    private val deleteSessionWithWorktreeAction: (suspend (String, SessionFileRetentionMode) -> Unit)? = null,
    boundStudioSessionIdsFlow: Flow<List<String>> = flowOf(emptyList()),
) : ViewModel() {

    private val sessionMutationMutex = Mutex()
    private val catalogRefreshRequests = Channel<Unit>(Channel.CONFLATED)

    private val _operationFailed = MutableStateFlow(false)
    val operationFailed: StateFlow<Boolean> = _operationFailed.asStateFlow()

    /** 全部助手的会话目录，置顶在前，其余按更新时间倒序；对话页据此分组。 */
    val sessions: StateFlow<List<Session>> = store.state.map { state ->
        state.sessions.sortedWith(
            compareByDescending<Session> { it.isPinned }
                .thenByDescending { it.updatedAt },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 近期经局域网实时同步新增或更新的会话 ID，供对话列表渲染极轻背景提示。 */
    val recentRemoteUpdatedSessionIds: StateFlow<Set<String>> = store.recentRemoteUpdatedSessionIds

    /** 当前被剧场房间绑定为「视觉画室」的普通会话 ID 集合，供列表渲染轻量微标。 */
    val boundStudioSessionIds: StateFlow<Set<String>> = boundStudioSessionIdsFlow
        .map { it.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        viewModelScope.launch {
            catalogRefreshRequests.consumeEach {
                try {
                    val refreshed = sessionMutationMutex.withLock { refreshSessionsFromRepository() }
                    if (!refreshed) {
                        // 给并发目录写入让出时间，期间收到的刷新请求与补刷合并。
                        delay(50)
                        catalogRefreshRequests.trySend(Unit)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    InfinityLogger.logError("SessionListViewModel.loadSessions", failure)
                }
            }
        }
    }

    fun loadSessions() {
        catalogRefreshRequests.trySend(Unit)
    }

    fun createSession(agentId: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _operationFailed.value = false
            val agent = try {
                agentRepository.observeById(agentId).first()
            } catch (_: Exception) {
                null
            }
            val sessionId = IdGenerator.session()
            val session = newSessionDefaults(
                sessionId,
                agentId,
                agent,
                resolveDefaultModelId(),
                globalRagConfig(),
                System.currentTimeMillis(),
            )
            try {
                sessionMutationMutex.withLock {
                    addSessionToStoreAndRepo(session)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _operationFailed.value = true
                return@launch
            }
            onCreated(sessionId)
        }
    }

    fun deleteSession(id: String, keepFiles: Boolean = false) {
        deleteSession(
            id = id,
            retentionMode = if (keepFiles) SessionFileRetentionMode.PROMOTE_TO_PROJECT
            else SessionFileRetentionMode.DELETE,
        )
    }

    fun deleteSession(
        id: String,
        retentionMode: SessionFileRetentionMode,
        removeWorktree: Boolean = false,
        onDeleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            runSessionOperation {
                val customDelete = if (removeWorktree) checkNotNull(deleteSessionWithWorktreeAction) else deleteSessionAction
                if (customDelete != null) {
                    try {
                        customDelete(id, retentionMode)
                    } catch (failure: com.promenar.infinity.ui.chat.manager.SessionDeletionFailedException) {
                        if (sessionRepository.getById(id) == null) onDeleted()
                        throw failure
                    }
                } else {
                    check(retentionMode == SessionFileRetentionMode.DELETE) { "保留会话文件需要删除协调器" }
                    sessionRepository.delete(id)
                    store.removeSession(id)
                    InfinityLogger.diagnostic(
                        "session.delete",
                        mapOf("sessionId" to id, "retentionMode" to retentionMode.name, "deleted" to true, "outcome" to "Deleted"),
                    )
                }
                onDeleted()
            }
        }
    }

    fun pinSession(id: String) {
        viewModelScope.launch {
            runSessionOperation {
                val session = store.getSession(id) ?: return@runSessionOperation
                val newPinned = !session.isPinned
                sessionRepository.updatePartial(id, mapOf("isPinned" to newPinned))
                store.updateSession(id) { it.copy(isPinned = newPinned) }
            }
        }
    }

    fun dismissOperationFailure() {
        _operationFailed.value = false
    }

    private fun resolveDefaultModelId(): String? = defaultNewSessionModelId()

    private suspend fun addSessionToStoreAndRepo(session: Session) {
        val enrichedSession = session.copy(
            executionMode = ExecutionModeCodec.serialize(ExecutionModeCodec.parseOrWorkspace(session.executionMode)),
            loopStatus = if (session.loopStatus == LoopStatus.IDLE) LoopStatus.COMPLETED else session.loopStatus,
        )
        sessionRepository.create(enrichedSession)
        store.upsertSession(sessionRepository.getById(enrichedSession.id) ?: enrichedSession)
    }

    private suspend fun runSessionOperation(operation: suspend () -> Unit) {
        _operationFailed.value = false
        try {
            sessionMutationMutex.withLock { operation() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            InfinityLogger.logError("SessionListViewModel", failure)
            _operationFailed.value = true
        }
    }

    private suspend fun refreshSessionsFromRepository(): Boolean {
        repeat(2) {
            val beforeRead = store.get()
            val summaries = sessionRepository.getAllSummaries()
            if (store.replaceSessionsIfCatalogUnchanged(beforeRead.sessionCatalogVersion, summaries, beforeRead.sessions)) return true
        }
        return false
    }

    companion object {
        fun provideFactory(
            store: ChatStore,
            sessionRepository: ISessionRepository,
            agentRepository: AgentRepository,
            globalRagConfig: () -> RagConfiguration = { RagConfiguration() },
            deleteSessionAction: (suspend (sessionId: String, retentionMode: SessionFileRetentionMode) -> Unit)? = null,
            deleteSessionWithWorktreeAction: (suspend (String, SessionFileRetentionMode) -> Unit)? = null,
            boundStudioSessionIdsFlow: Flow<List<String>> = flowOf(emptyList()),
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SessionListViewModel(
                    store = store,
                    sessionRepository = sessionRepository,
                    agentRepository = agentRepository,
                    globalRagConfig = globalRagConfig,
                    deleteSessionAction = deleteSessionAction,
                    deleteSessionWithWorktreeAction = deleteSessionWithWorktreeAction,
                    boundStudioSessionIdsFlow = boundStudioSessionIdsFlow,
                )
            }
        }
    }
}
