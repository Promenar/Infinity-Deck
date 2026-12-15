package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.theme.ChatStreamScrollMode
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import org.junit.Test

class ChatAutoFollowPolicyTest {
    private val tolerance = 48
    private val forwardThreshold = 22f

    @Test
    fun `分模式初始化跟随且只有追底和阅读停留允许自动显露阻塞卡`() {
        val following = ChatAutoFollowPolicy.initialForTurn(ChatStreamScrollMode.FOLLOW_TAIL)
        val reading = ChatAutoFollowPolicy.initialForTurn(ChatStreamScrollMode.STAY_AT_TURN_START)

        assertThat(following).isEqualTo(ChatAutoFollowState.FOLLOWING)
        assertThat(reading).isEqualTo(ChatAutoFollowState.READING_HOLD)
        assertThat(reading.enabled).isFalse()
        assertThat(following.shouldRevealBlockingCard).isTrue()
        assertThat(reading.shouldRevealBlockingCard).isTrue()
        assertThat(ChatAutoFollowState.PAUSED_BY_USER.shouldRevealBlockingCard).isFalse()
    }

    @Test
    fun `阅读停留在尾部容差内或无法继续滚动时仍不自动追底且停稳清零拖动累计`() {
        val reading = ChatAutoFollowState.READING_HOLD
        val partialDrag = ChatAutoFollowPolicy.afterUserDrag(reading, -5f, forwardThreshold)
        assertThat(partialDrag).isEqualTo(reading.copy(forwardDragAccumulatorPx = 5f))
        assertThat(ChatAutoFollowPolicy.afterUserDrag(partialDrag, 0f, forwardThreshold)).isEqualTo(partialDrag)

        listOf(true, false).forEach { canScrollForward ->
            assertThat(ChatAutoFollowPolicy.afterScrollSettled(partialDrag, 20, canScrollForward, tolerance))
                .isEqualTo(reading)
        }
    }

    @Test
    fun `阅读停留时回看历史立即进入用户暂停`() {
        val reading = ChatAutoFollowState.READING_HOLD.copy(forwardDragAccumulatorPx = 5f)

        assertThat(ChatAutoFollowPolicy.afterUserDrag(reading, 1f, forwardThreshold))
            .isEqualTo(ChatAutoFollowState.PAUSED_BY_USER)
        assertThat(ChatAutoFollowPolicy.afterUserFling(reading, velocityY = 600f))
            .isEqualTo(ChatAutoFollowState.PAUSED_BY_USER)
    }

    @Test
    fun `阅读停留时向尾部拖够阈值退出停留并在到达尾部后恢复追底`() {
        val reading = ChatAutoFollowState.READING_HOLD
        val partialDrag = ChatAutoFollowPolicy.afterUserDrag(reading, -12f, forwardThreshold)
        val forward = ChatAutoFollowPolicy.afterUserDrag(partialDrag, -10f, forwardThreshold)

        assertThat(forward).isEqualTo(ChatAutoFollowState(enabled = false))
        assertThat(forward.shouldRevealBlockingCard).isFalse()
        assertThat(ChatAutoFollowPolicy.afterScrollSettled(forward, 300, true, tolerance)).isEqualTo(forward)
        assertThat(ChatAutoFollowPolicy.afterScrollSettled(forward, null, true, tolerance)).isEqualTo(forward)
        assertThat(ChatAutoFollowPolicy.afterScrollSettled(forward, tolerance, true, tolerance))
            .isEqualTo(ChatAutoFollowState.FOLLOWING)
        assertThat(ChatAutoFollowPolicy.afterScrollSettled(forward, 300, false, tolerance))
            .isEqualTo(ChatAutoFollowState.FOLLOWING)
    }

    @Test
    fun `阅读停留时只响应超过阈值的甩动和尾部越界`() {
        val reading = ChatAutoFollowState.READING_HOLD.copy(forwardDragAccumulatorPx = 5f)
        val velocityThreshold = ChatAutoFollowFlingIntentVelocityPx

        assertThat(ChatAutoFollowPolicy.afterUserFling(reading, velocityY = velocityThreshold)).isEqualTo(reading)
        assertThat(ChatAutoFollowPolicy.afterUserFling(reading, velocityY = -velocityThreshold)).isEqualTo(reading)
        assertThat(ChatAutoFollowPolicy.afterUserFling(reading, velocityY = -600f))
            .isEqualTo(ChatAutoFollowState(enabled = false))
        assertThat(ChatAutoFollowPolicy.afterUserOverscroll(reading, unconsumedDeltaY = 8f)).isEqualTo(reading)
        assertThat(ChatAutoFollowPolicy.afterUserOverscroll(reading, unconsumedDeltaY = 0f)).isEqualTo(reading)
        assertThat(ChatAutoFollowPolicy.afterUserOverscroll(reading, unconsumedDeltaY = -8f))
            .isEqualTo(ChatAutoFollowState.FOLLOWING)
    }

    @Test
    fun `往回看才切断跟随，向尾部拖动不切断`() {
        assertThat(ChatAutoFollowPolicy.afterUserDrag(enabled = true, deltaY = 12f)).isFalse()
        assertThat(ChatAutoFollowPolicy.afterUserDrag(enabled = true, deltaY = -12f)).isTrue()
        assertThat(ChatAutoFollowPolicy.afterUserDrag(enabled = false, deltaY = -12f)).isFalse()
    }

    @Test
    fun `用户把列表推到底时恢复跟随`() {
        assertThat(ChatAutoFollowPolicy.resumesOnOverscroll(unconsumedDeltaY = -8f)).isTrue()
        assertThat(ChatAutoFollowPolicy.resumesOnOverscroll(unconsumedDeltaY = 0f)).isFalse()
        // 顶部回弹不是回到尾部。
        assertThat(ChatAutoFollowPolicy.resumesOnOverscroll(unconsumedDeltaY = 8f)).isFalse()
    }

    @Test
    fun `滚动停下时尾部回到跟随位置附近即恢复`() {
        // 尾部超出跟随位置不足容差且并非往回看：用户已滑回底部。
        assertThat(ChatAutoFollowPolicy.resumesWhenSettled(tailOverflowPx = 30, canScrollForward = true, tolerancePx = tolerance)).isTrue()
        assertThat(ChatAutoFollowPolicy.resumesWhenSettled(tailOverflowPx = -20, canScrollForward = true, tolerancePx = tolerance)).isTrue()
        // 列表已到末端，即便尾部仍被输入区遮住一部分也视为回到底部。
        assertThat(ChatAutoFollowPolicy.resumesWhenSettled(tailOverflowPx = 400, canScrollForward = false, tolerancePx = tolerance)).isTrue()
    }

    @Test
    fun `停在历史内容处不恢复跟随`() {
        assertThat(ChatAutoFollowPolicy.resumesWhenSettled(tailOverflowPx = 300, canScrollForward = true, tolerancePx = tolerance)).isFalse()
        // 跟随目标不在可见范围内。
        assertThat(ChatAutoFollowPolicy.resumesWhenSettled(tailOverflowPx = null, canScrollForward = true, tolerancePx = tolerance)).isFalse()
    }

    @Test
    fun `单条长消息略超一屏时下拉看顶部，松手即使尾部溢出小于容差也绝不恢复跟随把画面弹回`() {
        val afterPullDown = ChatAutoFollowPolicy.afterUserDrag(
            state = ChatAutoFollowState.FOLLOWING,
            deltaY = 120f,
            forwardIntentThresholdPx = forwardThreshold,
        )
        assertThat(afterPullDown.enabled).isFalse()
        assertThat(afterPullDown.lastDragBackward).isTrue()

        // 单条旁白仅超出视口 36px（小于 48px 容差），但 canScrollForward=true 且用户刚下拉看顶部：
        val afterSettle = ChatAutoFollowPolicy.afterScrollSettled(
            state = afterPullDown,
            tailOverflowPx = 36,
            canScrollForward = true,
            tolerancePx = tolerance,
        )
        assertThat(afterSettle.enabled).isFalse()
        assertThat(afterSettle.lastDragBackward).isTrue()
    }

    @Test
    fun `下拉看顶部后松手前的微小反向指尖抖动不误判为滑回底部`() {
        var state = ChatAutoFollowPolicy.afterUserDrag(
            state = ChatAutoFollowState.FOLLOWING,
            deltaY = 160f,
            forwardIntentThresholdPx = forwardThreshold,
        )
        // 松手瞬间指尖轻微回抖 5px（小于 22px 阈值）
        state = ChatAutoFollowPolicy.afterUserDrag(
            state = state,
            deltaY = -5f,
            forwardIntentThresholdPx = forwardThreshold,
        )
        assertThat(state.lastDragBackward).isTrue()
        assertThat(state.forwardDragAccumulatorPx).isEqualTo(5f)

        val settled = ChatAutoFollowPolicy.afterScrollSettled(
            state = state,
            tailOverflowPx = 30,
            canScrollForward = true,
            tolerancePx = tolerance,
        )
        assertThat(settled.enabled).isFalse()
        assertThat(settled.lastDragBackward).isTrue()
        // 停下后局部抖动累计归零，避免多次微抖跨手势累加。
        assertThat(settled.forwardDragAccumulatorPx).isEqualTo(0f)
    }

    @Test
    fun `主动向底部回滑达到阈值、快速上甩或真正触底时恢复跟随`() {
        val paused = ChatAutoFollowState.PAUSED_BY_USER

        // 1. 主动向上滑回超过阈值并在容差内停下 -> 恢复跟随
        val draggedForward = ChatAutoFollowPolicy.afterUserDrag(
            state = paused,
            deltaY = -30f,
            forwardIntentThresholdPx = forwardThreshold,
        )
        assertThat(draggedForward.lastDragBackward).isFalse()
        assertThat(
            ChatAutoFollowPolicy.afterScrollSettled(
                state = draggedForward,
                tailOverflowPx = 30,
                canScrollForward = true,
                tolerancePx = tolerance,
            ),
        ).isEqualTo(ChatAutoFollowState.FOLLOWING)

        // 2. 快速向上甩动（惯性滑向底部）-> 清除回看标记并在容差内恢复
        val flungForward = ChatAutoFollowPolicy.afterUserFling(paused, velocityY = -600f)
        assertThat(flungForward.lastDragBackward).isFalse()
        assertThat(
            ChatAutoFollowPolicy.afterScrollSettled(
                state = flungForward,
                tailOverflowPx = 20,
                canScrollForward = true,
                tolerancePx = tolerance,
            ),
        ).isEqualTo(ChatAutoFollowState.FOLLOWING)

        // 3. 向下快速甩动 -> 保持回看暂停
        val flungBackward = ChatAutoFollowPolicy.afterUserFling(ChatAutoFollowState.FOLLOWING, velocityY = 600f)
        assertThat(flungBackward).isEqualTo(ChatAutoFollowState.PAUSED_BY_USER)

        // 4. 滑到绝对底部（!canScrollForward）或底部越界 -> 必然恢复跟随
        assertThat(
            ChatAutoFollowPolicy.afterScrollSettled(
                state = paused,
                tailOverflowPx = 0,
                canScrollForward = false,
                tolerancePx = tolerance,
            ),
        ).isEqualTo(ChatAutoFollowState.FOLLOWING)
        assertThat(ChatAutoFollowPolicy.afterUserOverscroll(paused, unconsumedDeltaY = -4f))
            .isEqualTo(ChatAutoFollowState.FOLLOWING)
    }

    @Test
    fun `剧场与智能体会话均采用方向感知停稳判定且被动恢复跟随不触发立即弹回`() {
        val nativeUiRoot = findNativeUiRoot()
        val theater = resolveSharedSource(nativeUiRoot, "ui/story/TheaterStageScreen.kt").readText()
        val chat = resolveSharedSource(nativeUiRoot, "ui/chat/ChatScreen.kt").readText()

        assertThat(theater).contains("ChatAutoFollowPolicy.afterScrollSettled(")
        assertThat(theater).doesNotContain("LaunchedEffect(roomScrollKey, initialSettled, autoFollowEnabled, tailItemIndex)")
        assertThat(chat).contains("ChatAutoFollowPolicy.afterScrollSettled(")
        assertThat(chat).contains("rememberTimelineAutoFollowConnection(")
        assertThat(chat).doesNotContain("LaunchedEffect(autoFollowEnabled, followTargetIndex, approvalIdentity)")
    }
}
