package com.promenar.infinity.ui.chat

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.ChatStreamScrollMode

/** 滚动停下时尾部离跟随位置多近仍算“回到底部”。 */
internal val ChatAutoFollowResumeTolerance: Dp = 48.dp

/** 往回翻看后，需要向底部方向累计拖动至少该距离才视为“主动滑回底部”，防止松手前的微小指尖回抖误恢复跟随。 */
internal val ChatAutoFollowForwardIntentThreshold: Dp = 8.dp

/** 快速甩动方向判定速度阈值（px/s），避免微小松手抖动误判惯性方向。 */
internal const val ChatAutoFollowFlingIntentVelocityPx: Float = 240f

/**
 * 自动跟随手势状态：除开关本身外，同时记录最近一次有效拖动是否指向“往回看（内容下移）”，
 * 避免单条长消息仅略超出一屏（溢出量 ≤ 48dp）或用户小幅下拉查看顶部文字时，松手即误恢复跟随把页面弹回。
 */
internal data class ChatAutoFollowState(
    val enabled: Boolean = true,
    val lastDragBackward: Boolean = false,
    val forwardDragAccumulatorPx: Float = 0f,
    val readingHold: Boolean = false,
) {
    val shouldRevealBlockingCard: Boolean get() = enabled || readingHold

    companion object {
        val FOLLOWING = ChatAutoFollowState(enabled = true)
        val PAUSED_BY_USER = ChatAutoFollowState(enabled = false, lastDragBackward = true)
        val READING_HOLD = ChatAutoFollowState(enabled = false, readingHold = true)
    }
}

/**
 * 会话列表“跟随最新内容”的开关规则。
 *
 * 只有用户往回看（内容下移）才切断跟随；用户把列表推到底，或主动向尾部滑回且滚动停下时
 * 跟随目标的尾部已回到输入区上方附近，才恢复跟随。若用户正下拉查看顶部内容且下方仍有余量，
 * 松手后保持停留在阅读位置，绝不自动弹回。
 */
internal object ChatAutoFollowPolicy {
    fun initialForTurn(mode: ChatStreamScrollMode): ChatAutoFollowState = when (mode) {
        ChatStreamScrollMode.FOLLOW_TAIL -> ChatAutoFollowState.FOLLOWING
        ChatStreamScrollMode.STAY_AT_TURN_START -> ChatAutoFollowState.READING_HOLD
    }

    /** 拖动一帧后的跟随状态；[deltaY] 为正表示手指下移、查看更早的内容。 */
    fun afterUserDrag(enabled: Boolean, deltaY: Float): Boolean = enabled && deltaY <= 0f

    /** 处理单帧用户输入拖动，维护跟随开关与抗指尖抖动的方向意图。 */
    fun afterUserDrag(
        state: ChatAutoFollowState,
        deltaY: Float,
        forwardIntentThresholdPx: Float,
    ): ChatAutoFollowState {
        if (deltaY > 0f) {
            return ChatAutoFollowState.PAUSED_BY_USER
        }
        if (deltaY < 0f && (state.lastDragBackward || state.readingHold)) {
            val nextForward = state.forwardDragAccumulatorPx + (-deltaY)
            return if (nextForward >= forwardIntentThresholdPx) {
                state.copy(lastDragBackward = false, forwardDragAccumulatorPx = 0f, readingHold = false)
            } else {
                state.copy(forwardDragAccumulatorPx = nextForward)
            }
        }
        return state
    }

    /** 处理手指离开前的惯性速度：[velocityY] > 0 为向下甩动看顶部，< 0 为向上甩动回底部。 */
    fun afterUserFling(
        state: ChatAutoFollowState,
        velocityY: Float,
        velocityThresholdPx: Float = ChatAutoFollowFlingIntentVelocityPx,
    ): ChatAutoFollowState = when {
        velocityY > velocityThresholdPx -> ChatAutoFollowState.PAUSED_BY_USER
        velocityY < -velocityThresholdPx -> state.copy(
            lastDragBackward = false,
            forwardDragAccumulatorPx = 0f,
            readingHold = false,
        )
        else -> state
    }

    /** 拖动到末端后仍有未消费的向前位移，说明用户正把列表推向最新内容。 */
    fun resumesOnOverscroll(unconsumedDeltaY: Float): Boolean = unconsumedDeltaY < 0f

    /** 处理拖动越过列表底部后的未消费位移，触底即恢复跟随。 */
    fun afterUserOverscroll(state: ChatAutoFollowState, unconsumedDeltaY: Float): ChatAutoFollowState =
        if (resumesOnOverscroll(unconsumedDeltaY)) ChatAutoFollowState.FOLLOWING else state

    /**
     * 滚动（含惯性）停下时是否恢复跟随。
     *
     * [tailOverflowPx] 为跟随目标底边超出“输入区上方跟随位置”的像素，目标不可见时为 null；
     * 当下方仍可继续向前滚且用户最近一次有效手势是在往回看（[lastDragBackward]）时，不恢复跟随。
     */
    fun resumesWhenSettled(
        tailOverflowPx: Int?,
        canScrollForward: Boolean,
        tolerancePx: Int,
        lastDragBackward: Boolean = false,
    ): Boolean {
        if (!canScrollForward) return true
        if (lastDragBackward) return false
        return tailOverflowPx != null && tailOverflowPx <= tolerancePx
    }

    /** 滚动停下时更新跟随状态，同时清空本次手势的局部抖动累计值。 */
    fun afterScrollSettled(
        state: ChatAutoFollowState,
        tailOverflowPx: Int?,
        canScrollForward: Boolean,
        tolerancePx: Int,
    ): ChatAutoFollowState {
        if (state.enabled) {
            return ChatAutoFollowState.FOLLOWING
        }
        if (state.readingHold) {
            return state.copy(forwardDragAccumulatorPx = 0f)
        }
        return if (resumesWhenSettled(tailOverflowPx, canScrollForward, tolerancePx, state.lastDragBackward)) {
            ChatAutoFollowState.FOLLOWING
        } else {
            state.copy(forwardDragAccumulatorPx = 0f)
        }
    }
}
