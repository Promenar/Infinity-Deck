package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class ChatState(
    val sessions: List<Session> = emptyList(),
    val currentGeneratingSessionId: String? = null,
    val activeKGExtractions: Set<String> = emptySet(),
    internal val sessionCatalogVersion: Long = 0,
)

class ChatStore {
    val turnAdmission = com.promenar.infinity.data.generation.GenerationTurnAdmission()
    // 界面与应用级运行器按会话共享插入锁，确保同会话同毫秒消息按 Room 写入顺序同步且不阻塞其它会话。
    private val messageInsertions = ConcurrentHashMap<String, Mutex>()
    internal fun messageInsertionLock(sessionId: String): Mutex =
        messageInsertions.computeIfAbsent(sessionId) { Mutex() }
    // 界面与应用级运行器各自持有 MessageManager，共享同一会话的编辑快照。
    internal val pendingUserEditSnapshots = ConcurrentHashMap<String, Message>()
    private val loading = ConcurrentHashMap<String, Mutex>()
    private val stateLock = Any()
    private val activeLoads = mutableMapOf<String, Any>()
    private val hydratedSessionIds = ConcurrentHashMap.newKeySet<String>()
    private val localQuestionContinuations = ConcurrentHashMap<String, String>()
    // 跨 NavBackStackEntry 共享的「新建分支待自动生成」登记表（记录单调毫秒时间戳，支持原子单次消费与超时自清理）。
    private val pendingAutoStartBranchTimestamps = ConcurrentHashMap<String, Long>()
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state
    private val _recentRemoteUpdatedSessionIds = MutableStateFlow<Set<String>>(emptySet())
    val recentRemoteUpdatedSessionIds: StateFlow<Set<String>> = _recentRemoteUpdatedSessionIds.asStateFlow()

    val current: ChatState get() = _state.value

    fun get(): ChatState = _state.value

    fun update(transform: (ChatState) -> ChatState) {
        synchronized(stateLock) { publish(transform(current)) }
    }

    private fun publish(next: ChatState, catalogChanged: Boolean = false) {
        val current = _state.value
        val membershipChanged = !sameSessionMembership(current.sessions, next.sessions)
        if (membershipChanged) {
            val remaining = next.sessions.mapTo(hashSetOf()) { it.id }
            val removed = current.sessions.mapNotNullTo(hashSetOf()) { it.id.takeUnless(remaining::contains) }
            hydratedSessionIds.removeAll(removed)
            removed.forEach { id ->
                activeLoads.remove(id)
                localQuestionContinuations.remove(id)
                pendingAutoStartBranchTimestamps.remove(id)
            }
            clearRemoteUpdatedSessions(removed)
        }
        val version = current.sessionCatalogVersion + if (membershipChanged || catalogChanged) 1 else 0
        _state.value = next.copy(sessionCatalogVersion = version)
    }

    fun replaceSessionsIfCatalogUnchanged(
        expectedVersion: Long,
        replacement: List<Session>,
        beforeRead: List<Session>? = null,
    ): Boolean = synchronized(stateLock) {
        if (current.sessionCatalogVersion != expectedVersion) return@synchronized false
        val old = current.sessions.associateBy { it.id }
        val baseline = beforeRead?.associateBy { it.id }
        val merged = replacement.map { persisted ->
            val local = old[persisted.id]
            if (local != null && baseline != null && local !== baseline[local.id]) local
            else mergeSummary(persisted, local, preserveLoopStatus = local?.loopStatus == LoopStatus.RUNNING)
        }
        val ids = replacement.mapTo(hashSetOf()) { it.id }
        val running = current.sessions.filter { it.id !in ids && it.loopStatus == LoopStatus.RUNNING }
        publish(current.copy(sessions = merged + running))
        true
    }

    fun upsertSession(session: Session, prepend: Boolean = true, hydrated: Boolean = true) {
        synchronized(stateLock) {
            val remaining = current.sessions.filterNot { it.id == session.id }
            if (hydrated) hydratedSessionIds.add(session.id) else hydratedSessionIds.remove(session.id)
            publish(current.copy(sessions = if (prepend) listOf(session) + remaining else remaining + session))
        }
    }

    fun removeSession(sessionId: String) {
        synchronized(stateLock) {
            activeLoads.remove(sessionId)
            hydratedSessionIds.remove(sessionId)
            pendingAutoStartBranchTimestamps.remove(sessionId)
            publish(current.copy(sessions = current.sessions.filterNot { it.id == sessionId }))
        }
    }

    fun hydratedSessionIds(): Set<String> = synchronized(stateLock) { hydratedSessionIds.toSet() }

    internal fun openedSessionIds(): Set<String> = synchronized(stateLock) { hydratedSessionIds + activeLoads.keys }

    internal fun isLoadingSession(id: String): Boolean = synchronized(stateLock) { id in activeLoads }

    internal fun noteLocalQuestionContinuation(sessionId: String, assistantId: String) {
        synchronized(stateLock) {
            if (getSession(sessionId) != null) localQuestionContinuations[sessionId] = assistantId
        }
    }

    internal fun ownsLocalQuestionContinuation(sessionId: String, assistantId: String): Boolean =
        localQuestionContinuations[sessionId] == assistantId

    internal fun markBranchPendingAutoStart(
        sessionId: String,
        nowMs: Long = System.nanoTime() / 1_000_000L,
        ttlMs: Long = PENDING_AUTO_START_BRANCH_TTL_MS,
    ) {
        pruneExpiredAutoStartBranches(nowMs, ttlMs)
        pendingAutoStartBranchTimestamps[sessionId] = nowMs
    }

    internal fun consumePendingAutoStartBranch(
        sessionId: String,
        nowMs: Long = System.nanoTime() / 1_000_000L,
        ttlMs: Long = PENDING_AUTO_START_BRANCH_TTL_MS,
    ): Boolean {
        val createdAt = pendingAutoStartBranchTimestamps.remove(sessionId) ?: return false
        pruneExpiredAutoStartBranches(nowMs, ttlMs)
        return (nowMs - createdAt) in 0L..ttlMs
    }

    private fun pruneExpiredAutoStartBranches(nowMs: Long, ttlMs: Long) {
        if (pendingAutoStartBranchTimestamps.isEmpty()) return
        for ((id, createdAt) in pendingAutoStartBranchTimestamps) {
            if ((nowMs - createdAt) !in 0L..ttlMs) {
                pendingAutoStartBranchTimestamps.remove(id, createdAt)
            }
        }
    }

    fun getHydratedSession(id: String): Session? = synchronized(stateLock) {
        if (id in hydratedSessionIds) getSession(id) else null
    }

    fun reconcileRemoteSummaries(persistedSummaries: List<Session>, busySessionIds: Set<String>): Set<String> =
        synchronized(stateLock) { applyRemoteSummaries(persistedSummaries, busySessionIds) }

    internal fun reconcileRemoteSummariesIfCatalogUnchanged(
        expectedVersion: Long,
        persistedSummaries: List<Session>,
        busySessionIds: Set<String>,
    ): Set<String>? = synchronized(stateLock) {
        if (current.sessionCatalogVersion != expectedVersion) null
        else applyRemoteSummaries(persistedSummaries, busySessionIds)
    }

    private fun applyRemoteSummaries(persistedSummaries: List<Session>, busySessionIds: Set<String>): Set<String> {
        val persisted = persistedSummaries.associateBy { it.id }.toMutableMap()
        val changed = linkedSetOf<String>()
        val sessions = current.sessions.mapNotNull { local ->
            val summary = persisted.remove(local.id)
            val busy = local.id in busySessionIds || hasPendingUserEdit(local.id)
            if (summary == null) local.takeIf { busy }
            else mergeSummary(summary, local, preserveLoopStatus = busy).also {
                if (it != local) changed.add(local.id)
            }
        } + persisted.values.map { summary ->
            changed.add(summary.id)
            mergeSummary(summary, local = null, preserveLoopStatus = false)
        }
        publish(current.copy(sessions = sessions), catalogChanged = changed.isNotEmpty())
        return changed
    }

    private fun mergeSummary(persisted: Session, local: Session?, preserveLoopStatus: Boolean): Session =
        persisted.copy(
            messages = local?.messages.orEmpty(),
            summary = local?.summary,
            draft = local?.draft ?: persisted.draft,
            loopStatus = if (preserveLoopStatus && local != null) local.loopStatus else persisted.loopStatus,
            // 流式计费以当前统计为基线，等尾包落盘后再接收完整统计。
            stats = if (preserveLoopStatus && local != null && local.loopStatus == LoopStatus.RUNNING) local.stats else persisted.stats,
        )

    internal fun hasPendingUserEdit(sessionId: String): Boolean =
        pendingUserEditSnapshots.containsKey(sessionId) || pendingUserEditSnapshots.keys.any { it.startsWith("$sessionId:") }

    fun reconcileRemoteSessionDetail(persisted: Session, isBusy: Boolean): Boolean = synchronized(stateLock) {
        if (isBusy || hasPendingUserEdit(persisted.id)) return@synchronized false
        applyRemoteDetail(persisted)
    }

    /** 空结果表示读取期间本地会话发生变化，桥接需要稍后重新读取。 */
    internal fun reconcileRemoteSessionDetailIfUnchanged(local: Session, persisted: Session?): Boolean? =
        synchronized(stateLock) {
            if (getSession(local.id) !== local || hasPendingUserEdit(local.id)) return@synchronized null
            if (persisted == null) {
                removeSession(local.id)
                false
            } else applyRemoteDetail(persisted)
        }

    private fun applyRemoteDetail(persisted: Session): Boolean {
        val local = getSession(persisted.id)
        val merged = persisted.copy(draft = local?.draft?.takeIf(String::isNotEmpty) ?: persisted.draft)
        hydratedSessionIds.add(persisted.id)
        if (local == merged) return false
        val sessions = if (local == null) current.sessions + merged else current.sessions.map {
            if (it.id == persisted.id) merged else it
        }
        publish(current.copy(sessions = sessions), catalogChanged = true)
        return true
    }

    fun noteRemoteUpdatedSessions(ids: Set<String>) {
        _recentRemoteUpdatedSessionIds.update { it + ids }
    }

    fun clearRemoteUpdatedSessions(ids: Set<String>) {
        _recentRemoteUpdatedSessionIds.update { it - ids }
    }

    private fun sameSessionMembership(left: List<Session>, right: List<Session>): Boolean =
        left === right || (left.size == right.size &&
            (left.indices.all { left[it].id == right[it].id } ||
                left.mapTo(hashSetOf()) { it.id } == right.mapTo(hashSetOf()) { it.id }))

    fun getSession(id: String): Session? {
        return _state.value.sessions.find { it.id == id }
    }

    /** 同一会话按需水合一次；较新的本地状态与删除结果优先于在途读取。 */
    suspend fun getOrLoadSession(id: String, load: suspend () -> Session?): Session? {
        getHydratedSession(id)?.let { return it }
        return loading.computeIfAbsent(id) { Mutex() }.withLock {
            val token = Any()
            val beforeRead = synchronized(stateLock) {
                getHydratedSession(id)?.let { return@withLock it }
                activeLoads[id] = token
                getSession(id)
            }
            try {
                val loaded = load()
                synchronized(stateLock) {
                    getHydratedSession(id)?.let { return@synchronized it }
                    if (activeLoads[id] !== token || loaded == null) return@synchronized null
                    val local = getSession(id)
                    val metadata = local?.takeIf { it !== beforeRead } ?: loaded
                    val running = local?.takeIf { it.loopStatus == LoopStatus.RUNNING }
                    val merged = metadata.copy(
                        messages = local?.messages?.takeIf { it.isNotEmpty() } ?: loaded.messages,
                        summary = local?.summary ?: loaded.summary,
                        draft = local?.draft ?: metadata.draft,
                        loopStatus = running?.loopStatus ?: metadata.loopStatus,
                        approvalRequest = if (running != null) running.approvalRequest else metadata.approvalRequest,
                        pendingIntervention = if (running != null) running.pendingIntervention else metadata.pendingIntervention,
                        stats = if (running != null) running.stats else metadata.stats,
                    )
                    hydratedSessionIds.add(id)
                    val sessions = if (local == null) current.sessions + merged else current.sessions.map {
                        if (it.id == id) merged else it
                    }
                    publish(current.copy(sessions = sessions))
                    merged
                }
            } finally {
                synchronized(stateLock) { if (activeLoads[id] === token) activeLoads.remove(id) }
            }
        }
    }

    fun updateSession(id: String, transform: (Session) -> Session) {
        update { state ->
            state.copy(
                sessions = state.sessions.map { s ->
                    if (s.id == id) transform(s) else s
                }
            )
        }
    }

    fun updateMessageInSession(
        sessionId: String,
        messageId: String,
        transform: (com.promenar.infinity.data.model.Message) -> com.promenar.infinity.data.model.Message
    ) {
        update { state ->
            state.copy(
                sessions = state.sessions.map { s ->
                    if (s.id == sessionId) {
                        s.copy(
                            messages = s.messages.map { m ->
                                if (m.id == messageId) transform(m) else m
                            }
                        )
                    } else s
                }
            )
        }
    }

    fun clear() {
        synchronized(stateLock) {
            pendingUserEditSnapshots.clear()
            activeLoads.clear()
            hydratedSessionIds.clear()
            localQuestionContinuations.clear()
            pendingAutoStartBranchTimestamps.clear()
            _recentRemoteUpdatedSessionIds.value = emptySet()
            publish(ChatState(), catalogChanged = true)
        }
    }

    companion object {
        internal const val PENDING_AUTO_START_BRANCH_TTL_MS: Long = 60_000L
    }
}

/** “本轮记忆”面板的内容：本轮写入的片段，以及决定其他会话能否检索到它的设置。 */
data class TurnMemoryDetails(
    val chunks: List<String>,
    val shareWithOtherAgents: Boolean,
)
