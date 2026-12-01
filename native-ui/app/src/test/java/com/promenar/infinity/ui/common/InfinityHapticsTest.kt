package com.promenar.infinity.ui.common

import android.os.VibrationEffect
import android.view.HapticFeedbackConstants
import android.view.View
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

class InfinityHapticsTest {
    private class FakeHapticEngine(
        override val supportsRichPrimitives: Boolean = true,
        override val supportsStreamTick: Boolean = true,
        var playResult: Boolean = true,
    ) : InfinityHapticEngine {
        val played = mutableListOf<List<HapticPrimitiveStep>>()
        override fun playRecipe(steps: List<HapticPrimitiveStep>): Boolean {
            played += steps
            return playResult
        }
    }

    @Test
    fun `选择与步进在新系统使用分段 tick，旧系统回退时钟 tick`() {
        assertThat(infinityHapticConstant(InfinityHapticEvent.TAP, 34)).isEqualTo(HapticFeedbackConstants.SEGMENT_TICK)
        assertThat(infinityHapticConstant(InfinityHapticEvent.SELECTION, 34)).isEqualTo(HapticFeedbackConstants.SEGMENT_TICK)
        assertThat(infinityHapticConstant(InfinityHapticEvent.STEP, 34)).isEqualTo(HapticFeedbackConstants.SEGMENT_TICK)
        assertThat(infinityHapticConstant(InfinityHapticEvent.SELECTION, 33)).isEqualTo(HapticFeedbackConstants.CLOCK_TICK)
    }

    @Test
    fun `开关、确认与拒绝在旧系统回退到已有常量`() {
        assertThat(infinityHapticConstant(InfinityHapticEvent.TOGGLE_ON, 34)).isEqualTo(HapticFeedbackConstants.TOGGLE_ON)
        assertThat(infinityHapticConstant(InfinityHapticEvent.TOGGLE_OFF, 34)).isEqualTo(HapticFeedbackConstants.TOGGLE_OFF)
        assertThat(infinityHapticConstant(InfinityHapticEvent.TOGGLE_ON, 33)).isEqualTo(HapticFeedbackConstants.CLOCK_TICK)
        assertThat(infinityHapticConstant(InfinityHapticEvent.PRIMARY_ACTION, 30)).isEqualTo(HapticFeedbackConstants.CONFIRM)
        assertThat(infinityHapticConstant(InfinityHapticEvent.CONFIRM, 30)).isEqualTo(HapticFeedbackConstants.CONFIRM)
        assertThat(infinityHapticConstant(InfinityHapticEvent.CONFIRM, 29)).isEqualTo(HapticFeedbackConstants.VIRTUAL_KEY)
        assertThat(infinityHapticConstant(InfinityHapticEvent.DESTRUCTIVE, 30)).isEqualTo(HapticFeedbackConstants.REJECT)
        assertThat(infinityHapticConstant(InfinityHapticEvent.REJECT, 30)).isEqualTo(HapticFeedbackConstants.REJECT)
        assertThat(infinityHapticConstant(InfinityHapticEvent.REJECT, 29)).isEqualTo(HapticFeedbackConstants.LONG_PRESS)
    }

    @Test
    fun `状态事件与对应交互共用同一档，等待审批使用长按档`() {
        assertThat(infinityHapticConstant(InfinityHapticEvent.COMPLETED, 34)).isEqualTo(HapticFeedbackConstants.CONFIRM)
        assertThat(infinityHapticConstant(InfinityHapticEvent.FAILED, 34)).isEqualTo(HapticFeedbackConstants.REJECT)
        assertThat(infinityHapticConstant(InfinityHapticEvent.ATTENTION, 34)).isEqualTo(HapticFeedbackConstants.LONG_PRESS)
    }

    @Test
    fun `关闭触感反馈后全部事件静音，状态与流式开关各自独立控制`() {
        val off = InfinityHaptics(view = null, interaction = false, status = true, rich = true, streaming = true)
        assertThat(InfinityHapticEvent.entries.none(off::allows)).isTrue()

        val interactionOnly = InfinityHaptics(view = null, interaction = true, status = false, rich = true, streaming = false)
        assertThat(interactionOnly.allows(InfinityHapticEvent.TAP)).isTrue()
        assertThat(interactionOnly.allows(InfinityHapticEvent.PRIMARY_ACTION)).isTrue()
        assertThat(interactionOnly.allows(InfinityHapticEvent.CONFIRM)).isTrue()
        assertThat(interactionOnly.allows(InfinityHapticEvent.SELECTION)).isTrue()
        assertThat(interactionOnly.allows(InfinityHapticEvent.ATTENTION)).isFalse()
        assertThat(interactionOnly.allows(InfinityHapticEvent.COMPLETED)).isFalse()
        assertThat(interactionOnly.allows(InfinityHapticEvent.FAILED)).isFalse()
        assertThat(interactionOnly.allows(InfinityHapticEvent.STREAM_TICK)).isFalse()

        val all = InfinityHaptics(view = null, interaction = true, status = true, rich = true, streaming = true)
        assertThat(InfinityHapticEvent.entries.all(all::allows)).isTrue()
    }

    @Test
    fun `单选只在选中项变化时振动，打开触感的回应不受旧偏好限制`() {
        val view = mockk<View> { every { performHapticFeedback(any<Int>()) } returns true }
        val haptics = InfinityHaptics(view = view, interaction = true, status = true)
        haptics.select(alreadySelected = true)
        verify(exactly = 0) { view.performHapticFeedback(any<Int>()) }
        haptics.select(alreadySelected = false)
        verify(exactly = 1) { view.performHapticFeedback(any<Int>()) }

        val offView = mockk<View> { every { performHapticFeedback(any<Int>()) } returns true }
        val off = InfinityHaptics(view = offView, interaction = false, status = false)
        off.select(alreadySelected = false)
        verify(exactly = 0) { offView.performHapticFeedback(any<Int>()) }
        off.confirmEnabled()
        verify(exactly = 1) { offView.performHapticFeedback(any<Int>()) }
    }

    @Test
    fun `线性马达多原语模式按事件输出差异化波形，关闭精细波形后回退系统视图触感`() {
        val view = mockk<View> { every { performHapticFeedback(any<Int>()) } returns true }
        val engine = FakeHapticEngine(supportsRichPrimitives = true, supportsStreamTick = true)
        val rich = InfinityHaptics(view = view, interaction = true, status = true, rich = true, streaming = true, engine = engine)

        rich.perform(InfinityHapticEvent.PRIMARY_ACTION)
        rich.perform(InfinityHapticEvent.DESTRUCTIVE)
        rich.perform(InfinityHapticEvent.ATTENTION)
        rich.performStreamTick(accent = true)

        assertThat(engine.played).hasSize(4)
        assertThat(engine.played[0]).hasSize(2) // PRIMARY_ACTION: CLICK + TICK
        assertThat(engine.played[1]).hasSize(2) // DESTRUCTIVE: THUD + LOW_TICK
        assertThat(engine.played[2]).hasSize(3) // ATTENTION: 3 连叩
        assertThat(engine.played[3]).containsExactly(
            HapticPrimitiveStep(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.22f),
        )
        assertThat(rich.dispatchSeq).isEqualTo(4L)
        verify(exactly = 0) { view.performHapticFeedback(any<Int>()) }

        // 关闭精细波形后常规事件回退到 View.performHapticFeedback
        val basic = InfinityHaptics(view = view, interaction = true, status = true, rich = false, streaming = true, engine = engine)
        basic.perform(InfinityHapticEvent.CONFIRM)
        verify(exactly = 1) { view.performHapticFeedback(any<Int>()) }
        assertThat(engine.played).hasSize(4)
    }

    @Test
    fun `非线性马达设备静默忽略流式打字微振，且设置页试振流式输出 4 击节奏`() {
        val view = mockk<View> { every { performHapticFeedback(any<Int>()) } returns true }
        val noLra = FakeHapticEngine(supportsRichPrimitives = false, supportsStreamTick = false)
        val hapticsNoLra = InfinityHaptics(view = view, interaction = true, status = true, rich = true, streaming = true, engine = noLra)
        hapticsNoLra.performStreamTick(accent = false)
        assertThat(noLra.played).isEmpty()
        verify(exactly = 0) { view.performHapticFeedback(any<Int>()) }

        val lra = FakeHapticEngine(supportsRichPrimitives = true, supportsStreamTick = true)
        val hapticsLra = InfinityHaptics(view = view, interaction = true, status = true, rich = true, streaming = true, engine = lra)
        hapticsLra.previewSample(InfinityHapticEvent.STREAM_TICK)
        assertThat(lra.played).hasSize(1)
        assertThat(lra.played.first()).hasSize(4)
    }

    @Test
    fun `原语适配器在仅支持 CLICK 与 TICK 的机型上自动降级代换，不支持原语则返回空`() {
        val basicLra = setOf(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
        )
        val adaptedDestructive = adaptHapticRecipe(infinityHapticRecipe(InfinityHapticEvent.DESTRUCTIVE), basicLra)
        assertThat(adaptedDestructive).hasSize(2)
        assertThat(adaptedDestructive[0].primitiveId).isEqualTo(VibrationEffect.Composition.PRIMITIVE_CLICK)
        assertThat(adaptedDestructive[1].primitiveId).isEqualTo(VibrationEffect.Composition.PRIMITIVE_TICK)

        val empty = adaptHapticRecipe(infinityHapticRecipe(InfinityHapticEvent.CONFIRM), emptySet())
        assertThat(empty).isEmpty()
    }
}
