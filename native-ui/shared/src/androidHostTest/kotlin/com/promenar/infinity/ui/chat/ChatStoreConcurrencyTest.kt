package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatStoreConcurrencyTest {
    @Test fun `目录摘要按需水合并保留本地草稿和已加载历史`() = runTest {
        val store = ChatStore()
        val row = Session("a", "agent", title = "旧标题")
        val message = Message("m", MessageRole.USER, "历史消息")
        assertThat(store.replaceSessionsIfCatalogUnchanged(0, listOf(row))).isTrue()
        assertThat(store.hydratedSessionIds()).isEmpty()
        store.updateSession(row.id) { it.copy(draft = "本地草稿", loopStatus = LoopStatus.RUNNING) }

        val hydrated = store.getOrLoadSession(row.id) { row.copy(messages = listOf(message), summary = "摘要") }
        assertThat(hydrated?.messages).containsExactly(message)
        assertThat(hydrated?.draft).isEqualTo("本地草稿")
        assertThat(hydrated?.loopStatus).isEqualTo(LoopStatus.RUNNING)
        store.replaceSessionsIfCatalogUnchanged(
            store.get().sessionCatalogVersion,
            listOf(row.copy(title = "新标题", workspaceId = "workspace")),
        )

        val updated = store.getOrLoadSession(row.id) { error("已水合的会话无需回库") }
        assertThat(updated?.title).isEqualTo("新标题")
        assertThat(updated?.workspaceId).isEqualTo("workspace")
        assertThat(updated?.messages).containsExactly(message)
        assertThat(updated?.summary).isEqualTo("摘要")
        assertThat(updated?.draft).isEqualTo("本地草稿")
        assertThat(updated?.loopStatus).isEqualTo(LoopStatus.RUNNING)
    }

    @Test fun `远端目录增删改并保护忙碌会话和待提交编辑`() {
        val store = ChatStore()
        val old = Message("old", MessageRole.USER, "正在编辑")
        val live = Session("live", "agent", draft = "本地草稿", loopStatus = LoopStatus.RUNNING, messages = listOf(old))
        val removed = Session("removed", "agent")
        val new = Session("new", "agent")
        val busyRemoved = Session("busy-removed", "agent")
        listOf(live, removed, busyRemoved).forEach { store.upsertSession(it) }
        val summary = live.copy(title = "远端标题", loopStatus = LoopStatus.IDLE, messages = emptyList(), draft = null)

        val changed = store.reconcileRemoteSummaries(listOf(summary, new), setOf(live.id, busyRemoved.id))

        assertThat(changed).containsExactly(live.id, new.id)
        assertThat(store.get().sessions.map { it.id }).containsExactly(live.id, new.id, busyRemoved.id)
        assertThat(store.hydratedSessionIds()).containsExactly(live.id, busyRemoved.id)
        assertThat(store.getSession(live.id)).isEqualTo(live.copy(title = summary.title))
        val remote = summary.copy(messages = listOf(old.copy(content = "远端正文")))
        assertThat(store.reconcileRemoteSessionDetail(remote, isBusy = true)).isFalse()
        store.pendingUserEditSnapshots["${live.id}:${old.id}"] = old
        assertThat(store.reconcileRemoteSessionDetail(remote, isBusy = false)).isFalse()
        assertThat(store.pendingUserEditSnapshots["${live.id}:${old.id}"]).isEqualTo(old)
        assertThat(store.getSession(live.id)?.messages).containsExactly(old)
        store.pendingUserEditSnapshots.clear()
        assertThat(store.reconcileRemoteSessionDetail(remote, isBusy = false)).isTrue()
        assertThat(store.getSession(live.id)).isEqualTo(remote.copy(draft = live.draft))
        store.removeSession(live.id)
        store.clear()
        assertThat(store.hydratedSessionIds()).isEmpty()
    }

    @Test fun `不同会话冷加载互不等待且同会话去重`() = runTest {
        val store = ChatStore()
        val release = CompletableDeferred<Unit>()
        var loads = 0
        val first = async {
            store.getOrLoadSession("a") { loads++; release.await(); Session("a", "agent") }
        }
        runCurrent()
        val duplicate = async { store.getOrLoadSession("a") { error("不应重复加载") } }
        val other = async { store.getOrLoadSession("b") { Session("b", "agent") } }
        runCurrent()
        try {
            assertThat(other.isCompleted).isTrue()
            assertThat(duplicate.isCompleted).isFalse()
        } finally { release.complete(Unit) }
        assertThat(first.await()).isSameInstanceAs(duplicate.await())
        assertThat(other.await()?.id).isEqualTo("b")
        assertThat(loads).isEqualTo(1)
    }

    @Test fun `冷加载不会覆盖期间进入内存的消息且取消后可重试`() = runTest {
        val store = ChatStore()
        val release = CompletableDeferred<Unit>()
        val loading = async { store.getOrLoadSession("a") { release.await(); Session("a", "agent") } }
        runCurrent()
        val live = Session("a", "agent", messages = listOf(Message("new", MessageRole.USER, "新消息")))
        store.upsertSession(live)
        release.complete(Unit)
        assertThat(loading.await()).isSameInstanceAs(live)
        val cancelled = async { store.getOrLoadSession("b") { CompletableDeferred<Unit>().await(); null } }
        runCurrent()
        cancelled.cancelAndJoin()
        assertThat(store.getOrLoadSession("b") { Session("b", "agent") }?.id).isEqualTo("b")
    }

    @Test fun `远端删除或清空之后迟到的水合结果不会复活会话`() = runTest {
        val store = ChatStore()
        val row = Session("a", "agent")
        store.upsertSession(row, hydrated = false)
        val release = CompletableDeferred<Unit>()
        val loading = async { store.getOrLoadSession(row.id) { release.await(); row } }
        runCurrent()
        store.reconcileRemoteSummaries(emptyList(), emptySet())
        release.complete(Unit)
        assertThat(loading.await()).isNull()
        assertThat(store.getSession(row.id)).isNull()

        val releaseAfterClear = CompletableDeferred<Unit>()
        val loadingBeforeClear = async { store.getOrLoadSession("b") { releaseAfterClear.await(); Session("b", "agent") } }
        runCurrent()
        store.clear()
        releaseAfterClear.complete(Unit)
        assertThat(loadingBeforeClear.await()).isNull()
        assertThat(store.hydratedSessionIds()).isEmpty()
    }

    @Test fun `待自动启动分支登记支持单次消费、超时失效与会话清理`() {
        val store = ChatStore()
        // 1) 未进入会话目录的新建分支不受其他目录刷新误清，且严格单次消费
        store.markBranchPendingAutoStart("branch-1", nowMs = 1_000L, ttlMs = 5_000L)
        store.reconcileRemoteSummaries(listOf(Session("other", "agent")), emptySet())
        assertThat(store.consumePendingAutoStartBranch("branch-1", nowMs = 3_000L, ttlMs = 5_000L)).isTrue()
        assertThat(store.consumePendingAutoStartBranch("branch-1", nowMs = 3_001L, ttlMs = 5_000L)).isFalse()

        // 2) 超过 TTL 自动失效
        store.markBranchPendingAutoStart("branch-expired", nowMs = 1_000L, ttlMs = 5_000L)
        assertThat(store.consumePendingAutoStartBranch("branch-expired", nowMs = 6_001L, ttlMs = 5_000L)).isFalse()

        // 3) 删除会话或清空 store 时同步清理残留登记
        store.upsertSession(Session("branch-removed", "agent"))
        store.markBranchPendingAutoStart("branch-removed", nowMs = 10_000L, ttlMs = 5_000L)
        store.removeSession("branch-removed")
        assertThat(store.consumePendingAutoStartBranch("branch-removed", nowMs = 10_100L, ttlMs = 5_000L)).isFalse()

        store.markBranchPendingAutoStart("branch-cleared", nowMs = 10_000L, ttlMs = 5_000L)
        store.clear()
        assertThat(store.consumePendingAutoStartBranch("branch-cleared", nowMs = 10_100L, ttlMs = 5_000L)).isFalse()
    }

    @Test fun `部分水合态对getHydratedSession返回空且二段合并保留阶段一本地增量`() = runTest {
        val store = ChatStore()
        val allMessages = List(150) { idx -> Message("m-$idx", MessageRole.USER, "原文-$idx", createdAt = idx.toLong()) }
        val full = Session("long", "agent", title = "长会话", messages = allMessages, summary = "远端摘要")
        store.upsertSession(full.copy(messages = emptyList(), summary = null), hydrated = false)

        val window = full.copy(messages = allMessages.takeLast(60))
        val fullLoad = kotlinx.coroutines.CompletableDeferred<Unit>()
        assertThat(store.applyPartialHydration(window, knownTotalCount = 150, fullLoad = fullLoad)).isTrue()
        assertThat(store.isPartiallyHydrated("long")).isTrue()
        assertThat(store.getHydratedSession("long")).isNull()
        assertThat(store.openedSessionIds()).contains("long")
        assertThat(store.isLoadingSession("long")).isTrue()
        assertThat(store.partialHydration("long")?.knownTotalCount).isEqualTo(150)

        // Stage 1 期间发生的本地草稿、尾部编辑与新增消息必须完整保留。
        val localAppended = Message("m-local", MessageRole.ASSISTANT, "阶段一新增", createdAt = 999L)
        store.updateSession("long") { current ->
            current.copy(
                draft = "阶段一草稿",
                messages = current.messages.map { if (it.id == "m-149") it.copy(content = "阶段一改写") else it } + localAppended,
            )
        }

        val merged = store.completeFullHydration("long", full, expectedFullLoad = fullLoad)
        assertThat(merged).isNotNull()
        assertThat(fullLoad.isCompleted).isTrue()
        assertThat(store.isPartiallyHydrated("long")).isFalse()
        assertThat(store.getHydratedSession("long")).isEqualTo(merged)
        assertThat(merged!!.draft).isEqualTo("阶段一草稿")
        assertThat(merged.summary).isEqualTo("远端摘要")
        assertThat(merged.messages.size).isEqualTo(151)
        assertThat(merged.messages.first().id).isEqualTo("m-0")
        assertThat(merged.messages.first { it.id == "m-149" }.content).isEqualTo("阶段一改写")
        assertThat(merged.messages.last()).isEqualTo(localAppended)

        // 中止部分水合应安全完成 Deferred、清理标记并清掉残缺窗口，使后续 getOrLoadSession 完整拉回全部历史（P0-1）。
        val other = Session("abort-me", "agent", messages = allMessages.takeLast(60))
        val abortFullLoad = kotlinx.coroutines.CompletableDeferred<Unit>()
        assertThat(store.applyPartialHydration(other, knownTotalCount = 150, fullLoad = abortFullLoad)).isTrue()
        store.abortPartialHydration("abort-me", expectedFullLoad = abortFullLoad)
        assertThat(abortFullLoad.isCompleted).isTrue()
        assertThat(store.isPartiallyHydrated("abort-me")).isFalse()
        assertThat(store.getSession("abort-me")?.messages).isEmpty()
        val reloaded = store.getOrLoadSession("abort-me") { full.copy(id = "abort-me") }
        assertThat(reloaded?.messages).hasSize(150)

        // 窗口加载在途若会话被删除，带令牌写回必须被丢弃且绝不复活（P0-2）。
        store.upsertSession(full.copy(id = "deleted-mid-load", messages = emptyList()), hydrated = false)
        val loadToken = store.beginLoadToken("deleted-mid-load")
        store.removeSession("deleted-mid-load")
        val deadFullLoad = kotlinx.coroutines.CompletableDeferred<Unit>()
        assertThat(
            store.applyPartialHydration(
                windowedSession = full.copy(id = "deleted-mid-load", messages = allMessages.takeLast(60)),
                knownTotalCount = 150,
                fullLoad = deadFullLoad,
                loadToken = loadToken,
            ),
        ).isFalse()
        assertThat(deadFullLoad.isCompleted).isTrue()
        assertThat(store.getSession("deleted-mid-load")).isNull()
        assertThat(
            store.completeFullHydration(
                id = "deleted-mid-load",
                fullSession = full.copy(id = "deleted-mid-load"),
                loadToken = loadToken,
            ),
        ).isNull()
        assertThat(store.getSession("deleted-mid-load")).isNull()
    }
}
