package com.promenar.infinity.ui.story

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import org.junit.Test

class TheaterBranchTransitionTest {

    private fun visibleItem(id: String, syncGroupId: String? = null) = StoryTimelineItem.Visible(
        messageId = id,
        authorKind = "PLAYER",
        authorName = "玩家",
        participantId = null,
        avatarPath = null,
        avatarIcon = null,
        avatarColor = null,
        content = "内容-$id",
        createdAt = 1L,
        parentMessageId = null,
        branchIndex = 0,
        branchCount = 2,
        siblingMessageIds = emptyList(),
        orderedBranchMessageIds = emptyList(),
        canReroll = false,
        canEdit = true,
        canDelete = true,
        canRegenerate = true,
        canSettleWorldEffects = false,
        privateAudienceNames = null,
        diceRolls = emptyList(),
        hiddenDiceCount = 0,
        presenceEvents = emptyList(),
        expressionMood = null,
        retrievalTrace = null,
        speechOverride = null,
        syncGroupId = syncGroupId,
    )

    @Test
    fun `共享前缀保持绝对静止，分叉点及后代按方向滑入淡入并最终归零`() {
        val slidePx = 84f
        val prefixStart = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 0, forkIndex = 2, direction = 1, progress = 0f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        assertThat(prefixStart).isEqualTo(TheaterBranchItemMotion(alpha = 1f, translationX = 0f))

        // 切往下一分支 (>)：从右侧 (+slidePx) 滑入，起步透明避开旧分支淡出
        val forkAtStart = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 2, forkIndex = 2, direction = 1, progress = 0f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        assertThat(forkAtStart.alpha).isEqualTo(0f)
        assertThat(forkAtStart.translationX).isEqualTo(slidePx)

        // 中段微级联：后续行进度略晚于分叉行，但均朝 0 平滑收敛
        val forkMid = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 2, forkIndex = 2, direction = 1, progress = 0.5f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        val childMid = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 3, forkIndex = 2, direction = 1, progress = 0.5f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        assertThat(forkMid.alpha).isGreaterThan(0f)
        assertThat(forkMid.alpha).isLessThan(1f)
        assertThat(forkMid.translationX).isGreaterThan(0f)
        assertThat(forkMid.translationX).isLessThan(slidePx)
        assertThat(childMid.translationX).isGreaterThan(forkMid.translationX)

        // 终点归位
        val forkEnd = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 2, forkIndex = 2, direction = 1, progress = 1f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        assertThat(forkEnd).isEqualTo(TheaterBranchItemMotion(alpha = 1f, translationX = 0f))
    }

    @Test
    fun `切往上一分支自左滑入，且关闭动画时立即静止`() {
        val slidePx = 84f
        val prevStart = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 1, forkIndex = 1, direction = -1, progress = 0f, slideDistancePx = slidePx, animationsEnabled = true,
        )
        assertThat(prevStart.alpha).isEqualTo(0f)
        assertThat(prevStart.translationX).isEqualTo(-slidePx)

        val reduced = TheaterBranchTransitionPolicy.computeItemMotion(
            itemIndex = 1, forkIndex = 1, direction = -1, progress = 0.2f, slideDistancePx = slidePx, animationsEnabled = false,
        )
        assertThat(reduced).isEqualTo(TheaterBranchItemMotion(alpha = 1f, translationX = 0f))
    }

    @Test
    fun `支持按普通消息 ID 与同步组 ID 精确定位分叉索引`() {
        val list = listOf(
            visibleItem("m0"),
            visibleItem("m1"),
            visibleItem("m2", syncGroupId = "sync-root-2"),
        )
        assertThat(TheaterBranchTransitionPolicy.resolveForkIndex(list, "m1")).isEqualTo(1)
        assertThat(TheaterBranchTransitionPolicy.resolveForkIndex(list, "sync-root-2")).isEqualTo(2)
        assertThat(TheaterBranchTransitionPolicy.resolveForkIndex(list, "missing")).isNull()
    }
}
