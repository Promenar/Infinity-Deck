package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.ui.common.InfinityHapticEvent
import org.junit.Test

class ChatStatusHapticTrackerTest {
    private fun snap(status: GenerationStatus, approval: String? = null, session: String = "s1") =
        ChatHapticSnapshot(session, status, approval)

    private fun outcome(kind: ChatGenerationOutcome.Kind, session: String = "s1") =
        ChatGenerationOutcome(session, kind)

    @Test
    fun `超过阈值的一轮完成振动一次，流式过程中不振动`() {
        val tracker = ChatStatusHapticTracker(minCompletedMs = 10_000)
        assertThat(tracker.next(snap(GenerationStatus.IDLE), 0)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.UPLOADING), 1_000)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.THINKING), 2_000)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.RECEIVING), 5_000)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.COMPLETED), 11_000)).isNull()
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 11_100))
            .isEqualTo(InfinityHapticEvent.COMPLETED)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 11_200)).isNull()
    }

    @Test
    fun `终态状态被合并掉时仍按完成事件振动`() {
        // 终态确认后状态立即回到空闲，界面可能从未看到 COMPLETED。
        val tracker = ChatStatusHapticTracker(minCompletedMs = 10_000)
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.RECEIVING), 1_000)
        assertThat(tracker.next(snap(GenerationStatus.IDLE), 40_000)).isNull()
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 40_050))
            .isEqualTo(InfinityHapticEvent.COMPLETED)
    }

    @Test
    fun `短回复完成与主动停止都不振动`() {
        val tracker = ChatStatusHapticTracker(minCompletedMs = 10_000)
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.RECEIVING), 1_000)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 4_000)).isNull()
        tracker.next(snap(GenerationStatus.IDLE), 5_000)
        tracker.next(snap(GenerationStatus.THINKING), 6_000)
        tracker.next(snap(GenerationStatus.IDLE), 30_000)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.CANCELLED), 30_000)).isNull()
    }

    @Test
    fun `新一轮重新计时，不沿用上一轮未收到结果的起点`() {
        val tracker = ChatStatusHapticTracker(minCompletedMs = 10_000)
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.RECEIVING), 1_000)
        tracker.next(snap(GenerationStatus.IDLE), 2_000)
        tracker.next(snap(GenerationStatus.RECEIVING), 50_000)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 53_000)).isNull()
    }

    @Test
    fun `生成失败无论用时都振动一次`() {
        val tracker = ChatStatusHapticTracker()
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.UPLOADING), 100)
        tracker.next(snap(GenerationStatus.ERROR), 600)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.FAILED), 600)).isEqualTo(InfinityHapticEvent.FAILED)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.FAILED), 700)).isNull()
    }

    @Test
    fun `新的审批请求振动，等待时间不计入生成用时`() {
        val tracker = ChatStatusHapticTracker(minCompletedMs = 10_000)
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.THINKING), 1_000)
        assertThat(tracker.next(snap(GenerationStatus.THINKING, approval = "a"), 3_000)).isEqualTo(InfinityHapticEvent.ATTENTION)
        assertThat(tracker.next(snap(GenerationStatus.THINKING, approval = "a"), 60_000)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.THINKING, approval = "b"), 61_000)).isEqualTo(InfinityHapticEvent.ATTENTION)
        // 批准后重新计时：审批前后合计虽长，批准后只跑了 2 秒。
        assertThat(tracker.next(snap(GenerationStatus.RECEIVING), 62_000)).isNull()
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED), 64_000)).isNull()
    }

    @Test
    fun `进入会话或切换会话时不补发已有的审批与结果`() {
        val tracker = ChatStatusHapticTracker()
        assertThat(tracker.next(snap(GenerationStatus.THINKING, approval = "a"), 0)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.ERROR, session = "s2"), 100)).isNull()
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.FAILED, session = "s2"), 100)).isNull()
        assertThat(tracker.next(snap(GenerationStatus.IDLE, session = "s3"), 200)).isNull()
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED, session = "s3"), 200)).isNull()
        // 进入时已在生成：从进入时刻计时。
        tracker.next(snap(GenerationStatus.RECEIVING, session = "s4"), 1_000)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.COMPLETED, session = "s4"), 12_000))
            .isEqualTo(InfinityHapticEvent.COMPLETED)
    }

    @Test
    fun `其他会话的结果不振动`() {
        val tracker = ChatStatusHapticTracker()
        tracker.next(snap(GenerationStatus.IDLE), 0)
        tracker.next(snap(GenerationStatus.RECEIVING), 1_000)
        assertThat(tracker.onOutcome(outcome(ChatGenerationOutcome.Kind.FAILED, session = "other"), 2_000)).isNull()
    }

    @Test
    fun `终态阶段映射为结果类别`() {
        assertThat(chatGenerationOutcomeKind(GenerationPhase.COMPLETED, handledFailure = false))
            .isEqualTo(ChatGenerationOutcome.Kind.COMPLETED)
        assertThat(chatGenerationOutcomeKind(GenerationPhase.COMPLETED, handledFailure = true))
            .isEqualTo(ChatGenerationOutcome.Kind.FAILED)
        assertThat(chatGenerationOutcomeKind(GenerationPhase.FAILED, handledFailure = false))
            .isEqualTo(ChatGenerationOutcome.Kind.FAILED)
        assertThat(chatGenerationOutcomeKind(GenerationPhase.PERSISTENCE_FAILED, handledFailure = false))
            .isEqualTo(ChatGenerationOutcome.Kind.FAILED)
        assertThat(chatGenerationOutcomeKind(GenerationPhase.CANCELLED, handledFailure = false))
            .isEqualTo(ChatGenerationOutcome.Kind.CANCELLED)
        assertThat(chatGenerationOutcomeKind(GenerationPhase.STREAMING, handledFailure = false)).isNull()
    }

    @Test
    fun `流式打字控制器在前台接收时按最小间隔限频并在句末标点加强`() {
        val tracker = ChatStreamingHapticTracker(minIntervalMs = 50L, maxBurstMs = 15_000L)
        // 首次进入会话建立基线，不补发历史内容
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "你好", isForeground = true, touchLocked = false, nowMs = 1_000L),
        ).isNull()
        // 文本增长触发轻柔微振
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "你好世界", isForeground = true, touchLocked = false, nowMs = 1_060L),
        ).isEqualTo(StreamHapticPulse.SUBTLE)
        // 未满 50ms 间隔被限频抑制
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "你好世界呀", isForeground = true, touchLocked = false, nowMs = 1_090L),
        ).isNull()
        // 满间隔且新增包含句末标点触发轻重音
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "你好世界呀。", isForeground = true, touchLocked = false, nowMs = 1_120L),
        ).isEqualTo(StreamHapticPulse.ACCENT)
    }

    @Test
    fun `流式打字在后台、触摸锁或连续超过防疲劳时长后自动静默，新消息重置`() {
        val tracker = ChatStreamingHapticTracker(minIntervalMs = 50L, maxBurstMs = 1_000L)
        tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "a", isForeground = true, touchLocked = false, nowMs = 0L)
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "ab", isForeground = true, touchLocked = false, nowMs = 100L),
        ).isEqualTo(StreamHapticPulse.SUBTLE)
        // 后台与触摸锁静默
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "abc", isForeground = false, touchLocked = false, nowMs = 200L),
        ).isNull()
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "abcd", isForeground = true, touchLocked = true, nowMs = 300L),
        ).isNull()
        // 超过 1000ms 防疲劳阈值后静默
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "abcde", isForeground = true, touchLocked = false, nowMs = 1_200L),
        ).isNull()
        // 同一会话的新一条流式回复重新计入防疲劳窗口
        assertThat(
            tracker.onStreamSnapshot("s1", "m2", GenerationStatus.RECEIVING, "新回复", isForeground = true, touchLocked = false, nowMs = 1_300L),
        ).isEqualTo(StreamHapticPulse.SUBTLE)
    }

    @Test
    fun `思考内容、内联 think 标签、工具执行、待审批与纯空格增量均静默，仅正文与工具链中途进度汇报生效`() {
        val tracker = ChatStreamingHapticTracker(minIntervalMs = 76L, maxBurstMs = 15_000L)

        // 1. 思考阶段与内联 <think> 未闭合流式输出完全静默
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.THINKING, "", isForeground = true, touchLocked = false, nowMs = 0L),
        ).isNull()
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求", isForeground = true, touchLocked = false, nowMs = 100L),
        ).isNull()
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求，准备查配置", isForeground = true, touchLocked = false, nowMs = 200L),
        ).isNull()
        // 闭合思考块后仅跟空格同样静默
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求，准备查配置</think>   ", isForeground = true, touchLocked = false, nowMs = 300L),
        ).isNull()

        // 2. 工具链中途进度汇报文本开始输出：正常触发微振与句末重音
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求，准备查配置</think>我先读取配置文件", isForeground = true, touchLocked = false, nowMs = 400L),
        ).isEqualTo(StreamHapticPulse.SUBTLE)
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求，准备查配置</think>我先读取配置文件。", isForeground = true, touchLocked = false, nowMs = 500L),
        ).isEqualTo(StreamHapticPulse.ACCENT)

        // 3. 进入工具审批与工具执行（EXECUTING_TOOLS -> THINKING）：完全静默
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.RECEIVING, "<think>正在分析需求，准备查配置</think>我先读取配置文件。追加", isForeground = true, touchLocked = false, nowMs = 600L, approvalPending = true),
        ).isNull()
        assertThat(
            tracker.onStreamSnapshot("s1", "m1", GenerationStatus.THINKING, "", isForeground = true, touchLocked = false, nowMs = 700L),
        ).isNull()

        // 4. 工具返回后，新一轮消息输出最终正文：正常恢复微振
        assertThat(
            tracker.onStreamSnapshot("s1", "m2", GenerationStatus.RECEIVING, "配置已确认", isForeground = true, touchLocked = false, nowMs = 1_500L),
        ).isEqualTo(StreamHapticPulse.SUBTLE)
        // 纯水平空格增量静默，换行仍触发重音
        assertThat(
            tracker.onStreamSnapshot("s1", "m2", GenerationStatus.RECEIVING, "配置已确认   ", isForeground = true, touchLocked = false, nowMs = 1_600L),
        ).isNull()
        assertThat(
            tracker.onStreamSnapshot("s1", "m2", GenerationStatus.RECEIVING, "配置已确认   \n", isForeground = true, touchLocked = false, nowMs = 1_700L),
        ).isEqualTo(StreamHapticPulse.ACCENT)
    }

    @Test
    fun `extractVisibleStreamingProse 剥离闭合与流式未闭合 think 标签并保留正常文本`() {
        assertThat(extractVisibleStreamingProse("普通文本")).isEqualTo("普通文本")
        assertThat(extractVisibleStreamingProse("<think>内部推理")).isEmpty()
        assertThat(extractVisibleStreamingProse("<think>内部推理</think>正文")).isEqualTo("正文")
        assertThat(extractVisibleStreamingProse("前缀<THINK>推理</THINK>后缀")).isEqualTo("前缀后缀")
        assertThat(extractVisibleStreamingProse("正文<think")).isEqualTo("正文")
        assertThat(extractVisibleStreamingProse("a < b && c > d")).isEqualTo("a < b && c > d")
    }
}
