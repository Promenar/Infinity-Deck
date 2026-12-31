package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.domain.chat.HistoryWindowState
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.story.storyGenerationMotionPhase
import org.junit.Test

class MessageTimelineWindowTest {
    @Test
    fun `跨页主动定位时不与旧阅读位置争抢滚动`() {
        val target = computePrependAnchorTarget(
            previousKeys = listOf("m999", "m1000"),
            currentKeys = (63..1000).map { "m$it" },
            anchor = TimelineViewportAnchor("m999", -42),
            currentLeadingItemCount = 1,
            navigating = true,
        )
        assertThat(target).isNull()
    }


    @Test
    fun `向上扩窗保留哨兵时精确按原锚点索引与负偏移恢复`() {
        val previous = listOf("m61", "m62", "m63")
        val current = listOf("m1", "m2", "m3", "m61", "m62", "m63")
        val target = computePrependAnchorTarget(
            previousKeys = previous,
            currentKeys = current,
            anchor = TimelineViewportAnchor(key = "m61", viewportOffsetPx = -42),
            currentLeadingItemCount = 1,
        )
        assertThat(target).isEqualTo(
            PrependAnchorTarget(listIndex = 4, scrollOffsetPx = 42, residualScrollByPx = 0f),
        )
    }

    @Test
    fun `加载到最后一页哨兵消失时索引自动扣减一位且保留正向偏移补偿`() {
        val previous = listOf("m61", "m62")
        val current = listOf("m1", "m2", "m61", "m62")
        val target = computePrependAnchorTarget(
            previousKeys = previous,
            currentKeys = current,
            anchor = TimelineViewportAnchor(key = "m61", viewportOffsetPx = 36),
            currentLeadingItemCount = 0,
        )
        assertThat(target).isEqualTo(
            PrependAnchorTarget(listIndex = 2, scrollOffsetPx = 0, residualScrollByPx = -36f),
        )
    }

    @Test
    fun `尾部新增流式消息或列表未前插时不触发锚点回跳`() {
        val previous = listOf("m1", "m2")
        val appended = listOf("m1", "m2", "m3")
        assertThat(
            computePrependAnchorTarget(
                previousKeys = previous,
                currentKeys = appended,
                anchor = TimelineViewportAnchor(key = "m2", viewportOffsetPx = 0),
                currentLeadingItemCount = 0,
            ),
        ).isNull()
    }

    @Test
    fun `未完成首帧落底或正在加载时不自动触发扩窗`() {
        val hasMore = HistoryWindowState(loadedCount = 60, totalCount = 180, hasOlder = true, loadingOlder = false)
        assertThat(shouldAutoLoadOlderHistory(initialSettled = false, historyWindow = hasMore, firstVisibleItemIndex = 0)).isFalse()
        assertThat(shouldAutoLoadOlderHistory(initialSettled = true, historyWindow = hasMore.copy(loadingOlder = true), firstVisibleItemIndex = 0)).isFalse()
        assertThat(shouldAutoLoadOlderHistory(initialSettled = true, historyWindow = hasMore.copy(hasOlder = false), firstVisibleItemIndex = 0)).isFalse()
        assertThat(shouldAutoLoadOlderHistory(initialSettled = true, historyWindow = hasMore, firstVisibleItemIndex = 8)).isFalse()
        assertThat(shouldAutoLoadOlderHistory(true, hasMore, 1, navigating = true)).isFalse()
        assertThat(shouldAutoLoadOlderHistory(initialSettled = true, historyWindow = hasMore, firstVisibleItemIndex = 3)).isTrue()
    }

    @Test
    fun `会话尾部卡片索引计入顶部历史窗口哨兵偏移`() {
        val withoutHeader = resolveChatTrailingItemIndices(
            pipelineGroupCount = 10,
            hasCompression = true,
            hasQuestion = true,
            hasSecretInput = false,
            hasBranchPlan = true,
            leadingItemCount = 0,
        )
        val withHeader = resolveChatTrailingItemIndices(
            pipelineGroupCount = 10,
            hasCompression = true,
            hasQuestion = true,
            hasSecretInput = false,
            hasBranchPlan = true,
            leadingItemCount = 1,
        )
        assertThat(withHeader.compression).isEqualTo(withoutHeader.compression + 1)
        assertThat(withHeader.question).isEqualTo(withoutHeader.question + 1)
        assertThat(withHeader.branchPlan).isEqualTo(withoutHeader.branchPlan + 1)
        assertThat(withHeader.approval).isEqualTo(withoutHeader.approval + 1)
    }

    @Test
    fun `剧场编排阶段准确映射到对话级生成动效阶段`() {
        assertThat(storyGenerationMotionPhase(StoryOrchestratorPhase.IDLE)).isNull()
        assertThat(storyGenerationMotionPhase(StoryOrchestratorPhase.PLANNING)).isEqualTo(GenerationMotionPhase.WAIT)
        assertThat(storyGenerationMotionPhase(StoryOrchestratorPhase.BUILDING_CONTEXT)).isEqualTo(GenerationMotionPhase.WAIT)
        assertThat(storyGenerationMotionPhase(StoryOrchestratorPhase.STREAMING)).isEqualTo(GenerationMotionPhase.STREAM)
        assertThat(storyGenerationMotionPhase(StoryOrchestratorPhase.EXECUTING_TOOLS)).isEqualTo(GenerationMotionPhase.TOOL)
    }
}
