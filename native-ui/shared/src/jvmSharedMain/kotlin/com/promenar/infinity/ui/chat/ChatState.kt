package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    internal data class PartialHydrationEntry(
        val knownTotalCount: Int,
        val fullLoad: CompletableDeferred<Unit>,
    )

    private val loading = ConcurrentHashMap<String, Mutex>()
    private val stateLock = Any()
    private val activeLoads = mutableMapOf<String, Any>()
    private val hydratedSessionIds = ConcurrentHashMap.newKeySet<String>()
    private val partiallyHydrated = ConcurrentHashMap<String, PartialHydrationEntry>()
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
                partiallyHydrated.remove(id)?.fullLoad?.cancel()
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
            if (hydrated) {
                partiallyHydrated.remove(session.id)?.fullLoad?.complete(Unit)
                hydratedSessionIds.add(session.id)
            } else {
                partiallyHydrated.remove(session.id)?.fullLoad?.cancel()
                hydratedSessionIds.remove(session.id)
            }
            publish(current.copy(sessions = if (prepend) listOf(session) + remaining else remaining + session))
        }
    }

    fun removeSession(sessionId: String) {
        synchronized(stateLock) {
            activeLoads.remove(sessionId)
            partiallyHydrated.remove(sessionId)?.fullLoad?.cancel()
            hydratedSessionIds.remove(sessionId)
            pendingAutoStartBranchTimestamps.remove(sessionId)
            publish(current.copy(sessions = current.sessions.filterNot { it.id == sessionId }))
        }
    }

    fun hydratedSessionIds(): Set<String> = synchronized(stateLock) { hydratedSessionIds.toSet() }

    internal fun openedSessionIds(): Set<String> =
        synchronized(stateLock) { hydratedSessionIds + activeLoads.keys + partiallyHydrated.keys }

    internal fun isLoadingSession(id: String): Boolean =
        synchronized(stateLock) { id in activeLoads || partiallyHydrated.containsKey(id) }

    internal fun partialHydration(id: String): PartialHydrationEntry? = partiallyHydrated[id]

    internal fun isPartiallyHydrated(id: String): Boolean = partiallyHydrated.containsKey(id)

    /** 在窗口加载读库前登记在途令牌，防止读取期间会话被删除或清空后写回复活。 */
    internal fun beginLoadToken(id: String): Any = synchronized(stateLock) {
        Any().also { activeLoads[id] = it }
    }

    /** 释放窗口加载在途令牌（仅当令牌仍归属本次加载时移除）。 */
    internal fun endLoadToken(id: String, token: Any) {
        synchronized(stateLock) {
            if (activeLoads[id] === token) activeLoads.remove(id)
        }
    }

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
        // 处于 Stage 1 部分水合态的会话必须返回 null，防止写入/编辑/发消息/同步桥误读残缺窗口。
        if (id in hydratedSessionIds && !partiallyHydrated.containsKey(id)) getSession(id) else null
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
        partiallyHydrated.remove(persisted.id)?.fullLoad?.complete(Unit)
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

    /**
     * Stage 1：发布首屏窗口并登记总数与全量完成信号，绝不加入 [hydratedSessionIds]。
     * 返回 true 表示当前进入部分水合态并需要启动 Stage 2；若会话已完整水合或在途被删除/取代则跳过并返回 false。
     */
    internal fun applyPartialHydration(
        windowedSession: Session,
        knownTotalCount: Int,
        fullLoad: CompletableDeferred<Unit>,
        loadToken: Any? = null,
    ): Boolean = synchronized(stateLock) {
        val id = windowedSession.id
        if (loadToken != null && activeLoads[id] !== loadToken) {
            fullLoad.complete(Unit)
            return@synchronized false
        }
        if (id in hydratedSessionIds && !partiallyHydrated.containsKey(id)) {
            if (loadToken != null && activeLoads[id] === loadToken) activeLoads.remove(id)
            fullLoad.complete(Unit)
            return@synchronized false
        }
        val local = getSession(id)
        val running = local?.takeIf { it.loopStatus == LoopStatus.RUNNING }
        val merged = windowedSession.copy(
            messages = mergeFullHistoryWithLocalDelta(windowedSession.messages, local?.messages.orEmpty()),
            summary = local?.summary ?: windowedSession.summary,
            draft = local?.draft ?: windowedSession.draft,
            loopStatus = running?.loopStatus ?: windowedSession.loopStatus,
            approvalRequest = if (running != null) running.approvalRequest else (local?.approvalRequest ?: windowedSession.approvalRequest),
            pendingIntervention = if (running != null) running.pendingIntervention else (local?.pendingIntervention ?: windowedSession.pendingIntervention),
            stats = if (running != null) running.stats else (local?.stats ?: windowedSession.stats),
        )
        val previous = partiallyHydrated.put(id, PartialHydrationEntry(knownTotalCount, fullLoad))
        if (previous != null && previous.fullLoad !== fullLoad && !previous.fullLoad.isCompleted) {
            fullLoad.invokeOnCompletion { cause ->
                if (cause != null) previous.fullLoad.cancel(cause as? CancellationException)
                else previous.fullLoad.complete(Unit)
            }
        }
        if (loadToken != null && activeLoads[id] === loadToken) activeLoads.remove(id)
        val sessions = if (local == null) current.sessions + merged else current.sessions.map {
            if (it.id == id) merged else it
        }
        publish(current.copy(sessions = sessions))
        true
    }

    /**
     * Stage 2 专用全量合并：以全量历史 [fullSession.messages] 为基底，按消息 ID 保留/覆盖 Stage 1 后
     * 本地产生的编辑、流式或新增消息，绝不走 `local.messages.takeIf { it.isNotEmpty() }` 丢弃历史。
     */
    internal fun completeFullHydration(
        id: String,
        fullSession: Session,
        expectedFullLoad: CompletableDeferred<Unit>? = null,
        loadToken: Any? = null,
    ): Session? = synchronized(stateLock) {
        if (loadToken != null && activeLoads[id] !== loadToken) {
            expectedFullLoad?.complete(Unit)
            return@synchronized null
        }
        val currentEntry = partiallyHydrated[id]
        if (expectedFullLoad != null) {
            // 若在途加载期间会话已被删除、清空或被更新的加载接管，不复活也不覆盖。
            if (currentEntry == null || currentEntry.fullLoad !== expectedFullLoad) {
                expectedFullLoad.complete(Unit)
                return@synchronized getHydratedSession(id)
            }
        }
        val local = getSession(id)
        val mergedMessages = mergeFullHistoryWithLocalDelta(fullSession.messages, local?.messages.orEmpty())
        val running = local?.takeIf { it.loopStatus == LoopStatus.RUNNING }
        val metadata = local ?: fullSession
        val merged = metadata.copy(
            messages = mergedMessages,
            summary = local?.summary ?: fullSession.summary,
            draft = local?.draft ?: fullSession.draft,
            loopStatus = running?.loopStatus ?: fullSession.loopStatus,
            approvalRequest = if (running != null) running.approvalRequest else (local?.approvalRequest ?: fullSession.approvalRequest),
            pendingIntervention = if (running != null) running.pendingIntervention else (local?.pendingIntervention ?: fullSession.pendingIntervention),
            stats = if (running != null) running.stats else (local?.stats ?: fullSession.stats),
            ragOptions = local?.ragOptions ?: fullSession.ragOptions,
            workspaceRootUuid = local?.workspaceRootUuid ?: fullSession.workspaceRootUuid,
        )
        if (loadToken != null && activeLoads[id] === loadToken) activeLoads.remove(id)
        partiallyHydrated.remove(id)
        hydratedSessionIds.add(id)
        val sessions = if (local == null) current.sessions + merged else current.sessions.map {
            if (it.id == id) merged else it
        }
        publish(current.copy(sessions = sessions))
        currentEntry?.fullLoad?.complete(Unit)
        expectedFullLoad?.complete(Unit)
        merged
    }

    internal fun abortPartialHydration(
        id: String,
        expectedFullLoad: CompletableDeferred<Unit>,
        cause: Throwable? = null,
    ) {
        synchronized(stateLock) {
            val currentEntry = partiallyHydrated[id]
            if (currentEntry != null && currentEntry.fullLoad === expectedFullLoad) {
                partiallyHydrated.remove(id)
                // 中断部分水合时清理 Stage 1 残缺消息窗口，防止后续读库或写路径误把残缺窗口当完整历史。
                val local = getSession(id)
                if (local != null && id !in hydratedSessionIds && local.loopStatus != LoopStatus.RUNNING && local.messages.isNotEmpty()) {
                    val cleaned = local.copy(messages = emptyList())
                    publish(current.copy(sessions = current.sessions.map { if (it.id == id) cleaned else it }))
                }
            }
        }
        if (cause is CancellationException) {
            expectedFullLoad.cancel(cause)
        } else if (cause != null) {
            expectedFullLoad.completeExceptionally(cause)
        } else {
            expectedFullLoad.complete(Unit)
        }
    }

    private fun mergeFullHistoryWithLocalDelta(
        fullMessages: List<Message>,
        localMessages: List<Message>,
    ): List<Message> {
        if (localMessages.isEmpty()) return fullMessages
        val localById = LinkedHashMap<String, Message>(localMessages.size)
        for (msg in localMessages) {
            localById[msg.id] = msg
        }
        val result = ArrayList<Message>(fullMessages.size + localMessages.size)
        val seenIds = HashSet<String>(fullMessages.size + localMessages.size)
        for (base in fullMessages) {
            seenIds.add(base.id)
            result.add(localById[base.id] ?: base)
        }
        for (local in localMessages) {
            if (seenIds.add(local.id)) {
                result.add(local)
            }
        }
        return result
    }

    /** 同一会话按需水合一次；较新的本地状态与删除结果优先于在途读取。 */
    suspend fun getOrLoadSession(id: String, load: suspend () -> Session?): Session? {
        getHydratedSession(id)?.let { return it }
        // 若 Stage 2 全量水合已在途，优先等待其收口，避免重复全量读库或误用残缺窗口。
        partiallyHydrated[id]?.let { entry ->
            try {
                entry.fullLoad.await()
            } catch (_: CancellationException) {
                currentCoroutineContext().ensureActive()
            } catch (_: Throwable) {
                // Stage 2 失败时回退到下面的常规加载流程。
            }
            getHydratedSession(id)?.let { return it }
        }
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
                    // 进入该分支时会话必然未完整水合：始终以全量 loaded.messages 为基底合入本地增量，绝不丢弃旧历史。
                    val mergedMessages = mergeFullHistoryWithLocalDelta(loaded.messages, local?.messages.orEmpty())
                    val merged = metadata.copy(
                        messages = mergedMessages,
                        summary = local?.summary ?: loaded.summary,
                        draft = local?.draft ?: metadata.draft,
                        loopStatus = running?.loopStatus ?: metadata.loopStatus,
                        approvalRequest = if (running != null) running.approvalRequest else metadata.approvalRequest,
                        pendingIntervention = if (running != null) running.pendingIntervention else metadata.pendingIntervention,
                        stats = if (running != null) running.stats else metadata.stats,
                    )
                    partiallyHydrated.remove(id)?.fullLoad?.complete(Unit)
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
            partiallyHydrated.values.forEach { it.fullLoad.cancel() }
            partiallyHydrated.clear()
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
