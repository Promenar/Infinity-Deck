package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionStats
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.sync.realtime.ChatStoreRemoteSyncBridge
import com.promenar.infinity.data.sync.realtime.SyncDomain
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatStoreRemoteSyncBridgeTest {
    @Test fun `远端批次优先对齐活跃会话且在消息落盘后补齐忙碌会话`() = runTest {
        val repository = RemoteSessions()
        val store = ChatStore()
        val open = Session("open", "agent")
        val busy = Session(
            "busy", "agent", loopStatus = LoopStatus.RUNNING,
            messages = listOf(message("正在生成")), stats = SessionStats(totalTokens = 4),
        )
        val deleted = Session("deleted", "agent")
        val added = Session("added", "agent")
        listOf(busy, deleted, open).forEach { store.upsertSession(it, prepend = false) }
        repository.rows = listOf(
            open.copy(messages = listOf(message("远端回复")), summary = "远端摘要"),
            busy.copy(messages = listOf(message("完整回复")), loopStatus = LoopStatus.COMPLETED, stats = SessionStats(totalTokens = 20)),
            added.copy(messages = listOf(message("未打开的历史"))),
        )
        var generating = true
        var pendingFlush = true
        val bridge = ChatStoreRemoteSyncBridge(
            mockk(), repository, store,
            isSessionBusy = { it == busy.id && generating },
            hasPendingMessageFlush = { it == busy.id && pendingFlush },
            activeSessionIdProvider = { open.id },
        ).apply { reconciliationDispatcher = StandardTestDispatcher(testScheduler) }

        bridge.reconcileOnce()

        assertThat(repository.detailReads).containsExactly(open.id)
        assertThat(store.getSession(deleted.id)).isNull()
        assertThat(store.getSession(added.id)?.messages).isEmpty()
        assertThat(store.hydratedSessionIds()).containsExactly(busy.id, open.id)
        assertThat(store.getSession(open.id)?.messages).containsExactly(message("远端回复"))
        assertThat(store.getSession(open.id)?.summary).isEqualTo("远端摘要")
        assertThat(store.getSession(busy.id)).isEqualTo(busy)
        assertThat(store.recentRemoteUpdatedSessionIds.value).containsExactly(open.id, added.id)

        generating = false
        bridge.flushDeferredIfIdle(busy.id)
        assertThat(repository.detailReads).hasSize(1)
        pendingFlush = false
        bridge.flushDeferredIfIdle(busy.id)
        assertThat(repository.detailReads).containsExactly(open.id, busy.id).inOrder()
        assertThat(store.getSession(busy.id)).isEqualTo(repository.rows[1])
    }

    @Test fun `详情读取期间开始编辑与生成时等待空闲再对齐`() = runTest {
        val store = ChatStore()
        val local = Session("open", "agent", messages = listOf(message("本地回复")))
        val remote = local.copy(messages = listOf(message("远端回复")))
        store.upsertSession(local)
        val ready = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = RemoteSessions().apply {
            rows = listOf(remote)
            beforeReadDetail = { ready.complete(Unit); release.await() }
        }
        var busy = false
        val bridge = ChatStoreRemoteSyncBridge(mockk(), repository, store, isSessionBusy = { busy })
            .apply { reconciliationDispatcher = StandardTestDispatcher(testScheduler) }

        val reconciliation = launch { bridge.reconcileOnce(setOf(SyncDomain.MESSAGE)) }
        ready.await()
        busy = true
        val original = message("编辑快照")
        store.pendingUserEditSnapshots["${local.id}:message"] = original
        release.complete(Unit)
        reconciliation.join()
        assertThat(store.getSession(local.id)).isEqualTo(local)

        busy = false
        bridge.flushDeferredIfIdle(local.id)
        assertThat(store.pendingUserEditSnapshots["${local.id}:message"]).isSameInstanceAs(original)
        assertThat(store.getSession(local.id)).isEqualTo(local)

        store.pendingUserEditSnapshots.clear()
        bridge.flushDeferredIfIdle(local.id)
        assertThat(store.getSession(local.id)).isEqualTo(remote)
    }

    @Test fun `忽略无关域合并远端通知并在最后一次变更后清除提示`() = runTest {
        val store = ChatStore()
        val row = Session("open", "agent")
        store.upsertSession(row)
        val repository = RemoteSessions().apply { rows = listOf(row.copy(title = "第一次更新")) }
        val triggers = MutableSharedFlow<Set<SyncDomain>>(extraBufferCapacity = 1)
        val bridge = ChatStoreRemoteSyncBridge(mockk(), repository, store, { false }, remoteTriggers = triggers)
            .apply { reconciliationDispatcher = StandardTestDispatcher(testScheduler) }
        bridge.start(backgroundScope)
        runCurrent()
        triggers.tryEmit(setOf(SyncDomain.SETTINGS))
        advanceTimeBy(181)
        runCurrent()
        assertThat(repository.summaryReads).isEqualTo(0)

        triggers.tryEmit(setOf(SyncDomain.SESSION))
        advanceTimeBy(100)
        triggers.tryEmit(setOf(SyncDomain.WORKSPACE))
        advanceTimeBy(181)
        runCurrent()
        assertThat(repository.summaryReads).isEqualTo(1)
        assertThat(store.recentRemoteUpdatedSessionIds.value).containsExactly(row.id)

        advanceTimeBy(500)
        repository.rows = listOf(row.copy(title = "第二次更新"))
        bridge.reconcileOnce(setOf(SyncDomain.SESSION))
        advanceTimeBy(401)
        runCurrent()
        assertThat(store.recentRemoteUpdatedSessionIds.value).containsExactly(row.id)
        advanceTimeBy(500)
        runCurrent()
        assertThat(store.recentRemoteUpdatedSessionIds.value).isEmpty()
    }

    @Test fun `远端删除会在本机生成收尾后自动生效`() = runTest {
        val store = ChatStore()
        val session = Session("open", "agent", messages = listOf(message("本地回复")))
        store.upsertSession(session)
        val repository = RemoteSessions()
        var busy = true
        val bridge = ChatStoreRemoteSyncBridge(mockk(), repository, store, { busy })
            .apply { reconciliationDispatcher = StandardTestDispatcher(testScheduler) }
        bridge.start(backgroundScope)
        runCurrent()

        bridge.reconcileOnce()
        assertThat(store.getSession(session.id)).isEqualTo(session)
        assertThat(repository.detailReads).isEmpty()

        busy = false
        advanceTimeBy(181)
        runCurrent()
        assertThat(store.getSession(session.id)).isNull()
        assertThat(store.hydratedSessionIds()).isEmpty()
    }

    @Test fun `水合读取在途收到远端消息时补齐完整历史`() = runTest {
        val store = ChatStore()
        val local = Session("open", "agent", messages = listOf(message("较早历史")))
        val remote = local.copy(messages = listOf(message("远端完整历史")))
        store.upsertSession(local.copy(messages = emptyList()), hydrated = false)
        val release = CompletableDeferred<Unit>()
        val loading = launch { store.getOrLoadSession(local.id) { release.await(); local } }
        runCurrent()
        val repository = RemoteSessions().apply { rows = listOf(remote) }
        val bridge = ChatStoreRemoteSyncBridge(mockk(), repository, store, { false })
            .apply { reconciliationDispatcher = StandardTestDispatcher(testScheduler) }

        bridge.reconcileOnce(setOf(SyncDomain.MESSAGE))
        assertThat(repository.detailReads).isEmpty()
        release.complete(Unit)
        loading.join()
        bridge.flushDeferredIfIdle(local.id)
        assertThat(store.getSession(local.id)).isEqualTo(remote)
        assertThat(repository.detailReads).containsExactly(local.id)
    }

    private class RemoteSessions : ISessionRepository {
        var rows = emptyList<Session>()
        var summaryReads = 0
        val detailReads = mutableListOf<String>()
        var beforeReadDetail: suspend () -> Unit = {}

        override suspend fun getAll(): List<Session> {
            summaryReads++
            return rows.map { it.copy(messages = emptyList(), summary = null) }
        }

        override suspend fun getById(id: String): Session? {
            detailReads.add(id)
            beforeReadDetail()
            return rows.firstOrNull { it.id == id }
        }

        override suspend fun create(session: Session) = error("远端对齐不应创建数据库行")
        override suspend fun updatePartial(id: String, updates: Map<String, Any?>) = error("远端对齐不应更新数据库行")
        override suspend fun delete(id: String) = error("远端对齐不应删除数据库行")
    }

    private fun message(content: String) = Message("message", MessageRole.ASSISTANT, content, createdAt = 1)
}
