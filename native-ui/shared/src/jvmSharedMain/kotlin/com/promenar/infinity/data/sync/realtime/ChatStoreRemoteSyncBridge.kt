package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.getAllSummaries
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ChatStoreRemoteSyncBridge(
    private val database: InfinityDatabase,
    private val sessionRepository: ISessionRepository,
    private val chatStore: ChatStore,
    private val isSessionBusy: (String) -> Boolean,
    private val hasPendingMessageFlush: (String) -> Boolean = { false },
    private val activeSessionIdProvider: () -> String? = { null },
    private val remoteTriggers: Flow<Set<SyncDomain>> = emptyFlow(),
    private val debounceMs: Long = 180L,
    private val highlightDurationMs: Long = 900L,
) {
    internal var reconciliationDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default
    private val reconciliation = Mutex()
    private val wakeDeferred = Channel<Unit>(Channel.CONFLATED)
    private val deferredSessionIds = linkedSetOf<String>()
    private val highlightTokens = mutableMapOf<String, Any>()
    private var catalogRetryPending = false
    private var runningScope: CoroutineScope? = null
    private var job: Job? = null

    fun start(scope: CoroutineScope): Job = start(scope, remoteTriggers)

    internal fun startFromDatabase(scope: CoroutineScope): Job = start(scope, database.remoteChatChanges())

    @Synchronized
    @OptIn(FlowPreview::class)
    private fun start(scope: CoroutineScope, triggers: Flow<Set<SyncDomain>>): Job {
        job?.takeUnless { it.isCompleted }?.let { return it }
        return scope.launch {
            coroutineScope {
                reconciliation.withLock {
                    runningScope = this@coroutineScope
                    scheduleHighlightExpiry(chatStore.recentRemoteUpdatedSessionIds.value)
                }
                try {
                    launch {
                        triggers.filter { domains -> domains.any(chatDomains::contains) }
                            .debounce(debounceMs).collect { reconcileOnce(it) }
                    }
                    for (signal in wakeDeferred) {
                        do {
                            delay(DEFERRED_RETRY_MS)
                            reconciliation.withLock {
                                if (catalogRetryPending) reconcileCatalog()
                                else deferredSessionIds.toList().forEach { alignSessionDetail(it) }
                            }
                        } while (reconciliation.withLock { catalogRetryPending || deferredSessionIds.isNotEmpty() })
                    }
                } finally {
                    withContext(NonCancellable) {
                        reconciliation.withLock {
                            chatStore.clearRemoteUpdatedSessions(highlightTokens.keys)
                            highlightTokens.clear()
                            runningScope = null
                        }
                    }
                }
            }
        }.also { job = it }
    }

    suspend fun reconcileOnce(domains: Set<SyncDomain> = detailDomains) {
        if (domains.none(chatDomains::contains)) return
        reconciliation.withLock { reconcileCatalog() }
    }

    suspend fun flushDeferredIfIdle(sessionId: String) {
        reconciliation.withLock {
            if (sessionId in deferredSessionIds) alignSessionDetail(sessionId)
        }
    }

    private suspend fun reconcileCatalog() {
        catalogRetryPending = true
        try {
            val beforeRead = chatStore.get()
            val (summaries, persistedIds) = withContext(reconciliationDispatcher) {
                val rows = sessionRepository.getAllSummaries()
                rows to rows.mapTo(hashSetOf()) { it.id }
            }
            val busyIds = chatStore.get().sessions.mapNotNullTo(hashSetOf()) { session ->
                session.id.takeIf(::isProtected)
            }
            val changed = chatStore.reconcileRemoteSummariesIfCatalogUnchanged(
                beforeRead.sessionCatalogVersion, summaries, busyIds,
            ) ?: return
            catalogRetryPending = false
            noteChanges(changed)

            val opened = chatStore.openedSessionIds()
            val active = activeSessionIdProvider()
            val candidates = buildSet {
                if (active != null && active in opened && active in persistedIds) add(active)
                addAll(opened.intersect(persistedIds))
                addAll(busyIds - persistedIds)
                addAll(deferredSessionIds)
            }
            candidates.forEach { alignSessionDetail(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("远端会话目录对齐失败", failure)
        } finally {
            if (catalogRetryPending || deferredSessionIds.isNotEmpty()) wakeDeferred.trySend(Unit)
        }
    }

    private fun isProtected(sessionId: String): Boolean =
        isSessionBusy(sessionId) || hasPendingMessageFlush(sessionId) || chatStore.hasPendingUserEdit(sessionId)

    private suspend fun alignSessionDetail(sessionId: String) {
        if (chatStore.getSession(sessionId) == null) {
            deferredSessionIds.remove(sessionId)
            return
        }
        deferredSessionIds.add(sessionId)
        if (isProtected(sessionId) || chatStore.isLoadingSession(sessionId)) return
        try {
            chatStore.turnAdmission.withLock(sessionId) {
                val local = chatStore.getSession(sessionId)
                if (local == null) {
                    deferredSessionIds.remove(sessionId)
                    return@withLock
                }
                if (isProtected(sessionId) || chatStore.isLoadingSession(sessionId)) return@withLock
                val detail = withContext(reconciliationDispatcher) { sessionRepository.getById(sessionId) }
                if (isProtected(sessionId) || chatStore.isLoadingSession(sessionId)) return@withLock
                // 留在会话准入锁内完成深度比较与原子提交，保护状态仍在调用方作用域读取。
                val changed = withContext(reconciliationDispatcher) {
                    chatStore.reconcileRemoteSessionDetailIfUnchanged(local, detail)
                } ?: return@withLock
                deferredSessionIds.remove(sessionId)
                if (changed) noteChanges(setOf(sessionId))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("远端会话详情对齐失败", failure)
        }
    }

    private fun noteChanges(ids: Set<String>) {
        if (ids.isEmpty()) return
        chatStore.noteRemoteUpdatedSessions(ids)
        scheduleHighlightExpiry(ids)
    }

    private fun scheduleHighlightExpiry(ids: Set<String>) {
        if (ids.isEmpty()) return
        val scope = runningScope ?: return
        val token = Any()
        ids.forEach { highlightTokens[it] = token }
        scope.launch {
            delay(highlightDurationMs)
            reconciliation.withLock {
                val expired = ids.filterTo(hashSetOf()) { highlightTokens[it] === token }
                expired.forEach(highlightTokens::remove)
                chatStore.clearRemoteUpdatedSessions(expired)
            }
        }
    }

    internal companion object {
        private const val DEFERRED_RETRY_MS = 180L
        private val detailDomains = setOf(SyncDomain.SESSION, SyncDomain.MESSAGE, SyncDomain.TOOL_LEDGER)
        private val chatDomains = detailDomains + SyncDomain.WORKSPACE

        private data class RemoteCursor(val epoch: String, val sequence: Long)
        private data class JournalPosition(val epoch: String, val sequence: Long, val prunedThrough: Long)
        private data class ReceiptSnapshot(
            val cursors: Map<String, RemoteCursor>,
            val journal: JournalPosition?,
            val domains: Set<SyncDomain>,
        )

        /** 同一快照读取接收游标和已合并的领域日志，避开发件确认及分批失效通知造成的漏读。 */
        internal fun InfinityDatabase.remoteChatChanges(): Flow<Set<SyncDomain>> = flow {
            var previous: Map<String, RemoteCursor>? = null
            var lastJournal: JournalPosition? = null
            invalidationTracker.createFlow("sync_peer_cursors").collect {
                val current = withReadSql(
                    """SELECT 1, peer_id, remote_epoch, applied_seq, 0 FROM sync_peer_cursors
                       WHERE lane = ? AND remote_epoch IS NOT NULL
                       UNION ALL
                       SELECT 2, replica_epoch, NULL, data_seq, data_pruned_through FROM sync_replica_state WHERE id = 1
                       UNION ALL
                       SELECT 3, NULL, NULL, domain, 0 FROM sync_op_log WHERE lane = ? AND seq > ? GROUP BY domain""",
                    arrayOf(SyncLane.DATA.code, SyncLane.DATA.code, lastJournal?.sequence ?: Long.MAX_VALUE),
                ) { rows ->
                    val cursors = mutableMapOf<String, RemoteCursor>()
                    var journal: JournalPosition? = null
                    val domains = linkedSetOf<SyncDomain>()
                    while (rows.step()) {
                        when (rows.getInt(0)) {
                            1 -> cursors[rows.getString(1)] = RemoteCursor(rows.getString(2), rows.getLong(3))
                            2 -> journal = JournalPosition(rows.getString(1), rows.getLong(3), rows.getLong(4))
                            3 -> SyncDomain.entries.firstOrNull { it.code == rows.getInt(3) }?.let(domains::add)
                        }
                    }
                    ReceiptSnapshot(cursors, journal, domains)
                }
                // 首次 Room 发射仅建立游标基线，避免新建 ChatViewModel 后 180ms 必然触发冗余全量重载。
                val baseline = previous
                if (baseline == null) {
                    previous = current.cursors
                    lastJournal = current.journal
                    return@collect
                }
                val received = current.cursors.any { (peer, cursor) ->
                    val before = baseline[peer]
                    before == null || before.epoch != cursor.epoch || cursor.sequence > before.sequence
                }
                val priorJournal = lastJournal
                val journal = current.journal
                previous = current.cursors
                lastJournal = journal
                if (received) {
                    val domains = if (priorJournal == null || journal == null ||
                        priorJournal.epoch != journal.epoch || priorJournal.sequence < journal.prunedThrough
                    ) chatDomains else current.domains.intersect(chatDomains)
                    if (domains.isNotEmpty()) emit(domains)
                }
            }
        }.retryWhen { failure, _ ->
            if (failure is CancellationException) return@retryWhen false
            InfinityLogger.logError("远端接收游标观察失败", failure)
            delay(1_000L)
            true
        }.flowOn(Dispatchers.IO)
    }
}
