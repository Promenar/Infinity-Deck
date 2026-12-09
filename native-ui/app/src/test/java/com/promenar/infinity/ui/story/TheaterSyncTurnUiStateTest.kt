package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StorySyncActionChannel
import com.promenar.infinity.data.story.orchestration.StorySyncActionInput
import com.promenar.infinity.data.story.orchestration.StorySyncSegmentSnapshot
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import org.junit.Test

class TheaterSyncTurnUiStateTest {

    @Test
    fun `同步分轨草稿按通道规则转换为后端输入并保留旁白原始缩进`() {
        val publicAction = TheaterQueuedSyncAction(
            channel = StorySyncActionChannel.PUBLIC,
            content = "  笑着拉开门接过关东煮  ",
            privateTargetIds = listOf("npc-1"),
            settleWorldEffects = true,
        ).toStorySyncActionInput()
        assertThat(publicAction).isEqualTo(
            StorySyncActionInput(
                channel = StorySyncActionChannel.PUBLIC,
                content = "笑着拉开门接过关东煮",
                audience = null,
                settleWorldEffects = false,
            ),
        )

        val privateAction = TheaterQueuedSyncAction(
            channel = StorySyncActionChannel.PRIVATE,
            content = "  暗中收起桌上水瓶  ",
            privateTargetIds = listOf("host-1", "npc-2"),
            settleWorldEffects = true,
        ).toStorySyncActionInput()
        assertThat(privateAction).isEqualTo(
            StorySyncActionInput(
                channel = StorySyncActionChannel.PRIVATE,
                content = "暗中收起桌上水瓶",
                audience = listOf("host-1", "npc-2"),
                settleWorldEffects = true,
            ),
        )

        val narratorAction = TheaterQueuedSyncAction(
            channel = StorySyncActionChannel.NARRATOR,
            content = "  寒风从门缝灌入客厅。",
        ).toStorySyncActionInput()
        assertThat(narratorAction).isEqualTo(
            StorySyncActionInput(
                channel = StorySyncActionChannel.NARRATOR,
                content = "  寒风从门缝灌入客厅。",
                audience = null,
                settleWorldEffects = false,
            ),
        )
    }

    @Test
    fun `快照同步分轨还原为可编辑列表时将 GM 映射为在场主持人并过滤缺席角色`() {
        val presentActors = listOf(
            participant(id = "host-seat", kind = "GM", name = "主持人"),
            participant(id = "npc-suwan", kind = "CHARACTER", name = "苏晚"),
        )
        val snapshots = listOf(
            StorySyncSegmentSnapshot(
                messageId = "m1",
                channel = StorySyncActionChannel.PUBLIC,
                content = "请进",
                audienceIds = null,
                audienceNames = null,
                settleWorldEffects = false,
            ),
            StorySyncSegmentSnapshot(
                messageId = "m2",
                channel = StorySyncActionChannel.PRIVATE,
                content = "测试随身空间",
                audienceIds = listOf("GM", "npc-suwan", "npc-gone"),
                audienceNames = listOf("主持人", "苏晚", "已离场角色"),
                settleWorldEffects = true,
            ),
        )

        val editable = snapshots.toEditableSyncActions(presentActors)
        assertThat(editable).hasSize(2)
        assertThat(editable[0].channel).isEqualTo(StorySyncActionChannel.PUBLIC)
        assertThat(editable[0].privateTargetIds).isEmpty()
        assertThat(editable[1].channel).isEqualTo(StorySyncActionChannel.PRIVATE)
        assertThat(editable[1].privateTargetIds).containsExactly("host-seat", "npc-suwan").inOrder()
        assertThat(editable[1].settleWorldEffects).isTrue()
    }

    @Test
    fun `输入模式与同步通道双向映射无损`() {
        TheaterComposerMode.entries.forEach { mode ->
            assertThat(mode.toSyncChannel().toComposerMode()).isEqualTo(mode)
        }
    }

    private fun participant(id: String, kind: String, name: String) = SessionParticipantEntity(
        id = id,
        sessionId = "room-1",
        kind = kind,
        displayName = name,
        presence = "PRESENT",
        sortIndex = 0,
        characterSnapshotJson = "{}",
        createdAt = 1L,
        updatedAt = 1L,
    )
}
