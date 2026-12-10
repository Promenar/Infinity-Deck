package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import org.junit.Test

class TheaterComposerDraftStoreTest {

    @Test
    fun `草稿与同步队列编解码往返保留完整输入状态`() {
        val original = TheaterComposerDraftSnapshot.fromInputs(
            draftText = "推开门把苏晚让进屋里",
            composerMode = TheaterComposerMode.PRIVATE,
            privateTargetIds = linkedSetOf("host-1", "npc-suwan"),
            settleWorldEffects = true,
            queuedSyncActions = listOf(
                TheaterQueuedSyncAction(
                    id = "q-1",
                    channel = StorySyncActionChannel.PUBLIC,
                    content = "先朝楼道看一眼",
                    expandIntent = true,
                ),
                TheaterQueuedSyncAction(
                    id = "q-2",
                    channel = StorySyncActionChannel.PRIVATE,
                    content = "暗中确认空间剩余体积",
                    privateTargetIds = listOf("host-1"),
                    settleWorldEffects = true,
                    expandIntent = false,
                ),
                TheaterQueuedSyncAction(
                    id = "q-3",
                    channel = StorySyncActionChannel.NARRATOR,
                    content = "  楼道冷风灌进玄关。",
                    expandIntent = true,
                ),
            ),
        )

        val encoded = TheaterComposerDraftStore.encode(original)
        assertThat(encoded).isNotNull()

        val decoded = TheaterComposerDraftStore.decode(encoded)
        assertThat(decoded).isNotNull()
        assertThat(decoded!!.draftText).isEqualTo("推开门把苏晚让进屋里")
        assertThat(decoded.parsedMode()).isEqualTo(TheaterComposerMode.PRIVATE)
        assertThat(decoded.privateTargetIds).containsExactly("host-1", "npc-suwan").inOrder()
        assertThat(decoded.settleWorldEffects).isTrue()

        val parsedQueue = decoded.parsedQueuedActions()
        assertThat(parsedQueue).hasSize(3)
        assertThat(parsedQueue[0].channel).isEqualTo(StorySyncActionChannel.PUBLIC)
        assertThat(parsedQueue[0].content).isEqualTo("先朝楼道看一眼")
        assertThat(parsedQueue[0].expandIntent).isTrue()
        assertThat(parsedQueue[1].channel).isEqualTo(StorySyncActionChannel.PRIVATE)
        assertThat(parsedQueue[1].privateTargetIds).containsExactly("host-1")
        assertThat(parsedQueue[1].settleWorldEffects).isTrue()
        assertThat(parsedQueue[1].expandIntent).isFalse()
        assertThat(parsedQueue[2].channel).isEqualTo(StorySyncActionChannel.NARRATOR)
        assertThat(parsedQueue[2].content).isEqualTo("  楼道冷风灌进玄关。")
        assertThat(parsedQueue[2].expandIntent).isFalse()
    }

    @Test
    fun `默认空态编码为 null 并从进程缓存移除，兼容旧纯文本草稿解码`() {
        val empty = TheaterComposerDraftSnapshot()
        assertThat(empty.isEmptyDefault).isTrue()
        assertThat(TheaterComposerDraftStore.encode(empty)).isNull()

        val store = TheaterComposerDraftStore()
        val nonEmpty = TheaterComposerDraftSnapshot(draftText = "半句未发完的台词")
        store.put("room-1", nonEmpty)
        assertThat(store.get("room-1")).isEqualTo(nonEmpty)

        // 置空后自动清除缓存，折叠重进不再恢复脏态
        store.put("room-1", empty)
        assertThat(store.get("room-1")).isNull()

        // 兼容历史纯文本 draft 列内容
        val legacy = TheaterComposerDraftStore.decode("之前写的一段纯文本草稿")
        assertThat(legacy).isNotNull()
        assertThat(legacy!!.draftText).isEqualTo("之前写的一段纯文本草稿")
        assertThat(legacy.parsedMode()).isEqualTo(TheaterComposerMode.PUBLIC)
        assertThat(legacy.parsedQueuedActions()).isEmpty()
    }

    @Test
    fun `多房间进程镜像按房间隔离且删除房间时精准清理`() {
        val store = TheaterComposerDraftStore()
        val roomADraft = TheaterComposerDraftSnapshot(draftText = "末世房间草稿")
        val roomBDraft = TheaterComposerDraftSnapshot(
            draftText = "游戏化房间草稿",
            composerMode = TheaterComposerMode.NARRATOR.name,
        )
        store.put("room-a", roomADraft)
        store.put("room-b", roomBDraft)

        assertThat(store.get("room-a")?.draftText).isEqualTo("末世房间草稿")
        assertThat(store.get("room-b")?.parsedMode()).isEqualTo(TheaterComposerMode.NARRATOR)

        store.clear("room-a")
        assertThat(store.get("room-a")).isNull()
        assertThat(store.get("room-b")?.draftText).isEqualTo("游戏化房间草稿")
    }
}
