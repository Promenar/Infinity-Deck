package com.promenar.infinity.ui.story

import com.promenar.infinity.data.story.orchestration.StoryTimelineItem

/**
 * 剧场分叉切换过渡参数与逐条微级联数学计算（纯函数，无 UI 依赖）：
 * - 分叉点之前（idx < forkIndex）的共享历史保持绝对静止（alpha = 1f, translationX = 0f）；
 * - 分叉点及之后（idx >= forkIndex）的新分支沿切换方向（< 自左入 / > 自右入）做 Shared-Axis-X 滑入淡入，
 *   配合移除旧分支的短促淡出（DurationFadeOut），前 4 条可见行叠加轻微级联以提升阅读跟手感。
 */
internal data class TheaterBranchSwitchRequest(
    val id: Long,
    val fromMessageId: String,
    val targetMessageId: String,
    val direction: Int, // -1: 切往上一分支 (<)，+1: 切往下一分支 (>)
    val anchorOffsetPx: Int?,
)

internal data class TheaterActiveBranchTransition(
    val id: Long,
    val forkIndex: Int,
    val direction: Int,
)

internal data class TheaterBranchItemMotion(
    val alpha: Float,
    val translationX: Float,
)

internal object TheaterBranchTransitionPolicy {
    /** 水平滑入位移（dp），贴合 Material 3 Shared-Axis-X 克制位移量。 */
    const val SLIDE_DISTANCE_DP = 28f

    /** 新分支淡入起步延迟占比（避开旧分支 90ms 淡出峰值，避免文字重影）。 */
    private const val FADE_LEAD_FRACTION = 0.20f

    /** 逐条微级联步进占比与封顶条数，保证既具层次感又不拖沓。 */
    private const val STAGGER_STEP_FRACTION = 0.06f
    private const val MAX_STAGGER_STEPS = 3

    fun resolveForkIndex(
        items: List<StoryTimelineItem>,
        targetMessageId: String,
    ): Int? {
        val idx = items.indexOfFirst { item ->
            item is StoryTimelineItem.Visible &&
                (item.messageId == targetMessageId || item.syncGroupId == targetMessageId)
        }
        return idx.takeIf { it >= 0 }
    }

    fun computeItemMotion(
        itemIndex: Int,
        forkIndex: Int,
        direction: Int,
        progress: Float,
        slideDistancePx: Float,
        animationsEnabled: Boolean,
    ): TheaterBranchItemMotion {
        if (!animationsEnabled || itemIndex < forkIndex || direction == 0) {
            return TheaterBranchItemMotion(alpha = 1f, translationX = 0f)
        }
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped >= 1f) {
            return TheaterBranchItemMotion(alpha = 1f, translationX = 0f)
        }
        val step = (itemIndex - forkIndex).coerceIn(0, MAX_STAGGER_STEPS)
        val stagger = step * STAGGER_STEP_FRACTION
        val slideProgress = ((clamped - stagger) / (1f - stagger)).coerceIn(0f, 1f)
        val fadeStart = (FADE_LEAD_FRACTION + stagger * 0.7f).coerceAtMost(0.55f)
        val alphaProgress = ((clamped - fadeStart) / (1f - fadeStart)).coerceIn(0f, 1f)
        val sign = if (direction > 0) 1f else -1f
        return TheaterBranchItemMotion(
            alpha = alphaProgress,
            translationX = sign * slideDistancePx * (1f - slideProgress),
        )
    }
}
