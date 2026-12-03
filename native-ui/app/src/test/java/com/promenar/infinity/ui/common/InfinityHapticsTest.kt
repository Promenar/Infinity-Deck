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
        override val motorTier: HapticMotorTier =
            if (supportsRichPrimitives) HapticMotorTier.COMPOSITION else HapticMotorTier.SYSTEM_FALLBACK,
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
            HapticPrimitiveStep(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.30f),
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

    @Test
    fun `马达能力分级准确识别 RichTap HE、多原语、旗舰振幅波形与普通转子回退`() {
        val fullPrimitives = setOf(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
        )
        // 优先命中 ROM 原生 RichTap HE 框架（覆盖 ColorOS / OriginOS / HyperOS 旗舰 X 轴 LRA）
        assertThat(
            resolveHapticMotorTier(
                supportsRichTapHe = true,
                supportedPrimitives = emptySet(),
                hasAmplitudeControl = true,
                supportsCrispPredefinedEffects = true,
            ),
        ).isEqualTo(HapticMotorTier.RICHTAP_HE)

        assertThat(
            resolveHapticMotorTier(
                supportsRichTapHe = false,
                supportedPrimitives = fullPrimitives,
                hasAmplitudeControl = true,
                supportsCrispPredefinedEffects = true,
            ),
        ).isEqualTo(HapticMotorTier.COMPOSITION)

        // 未开放 RichTap HE 与 Composition 原语，但支持振幅控制与预置效果的旗舰机型命中振幅波形档
        assertThat(
            resolveHapticMotorTier(
                supportsRichTapHe = false,
                supportedPrimitives = emptySet(),
                hasAmplitudeControl = true,
                supportsCrispPredefinedEffects = true,
            ),
        ).isEqualTo(HapticMotorTier.AMPLITUDE_WAVEFORM)

        // 缺乏振幅控制或硬件预置短脉冲的普通机型必须安全回退
        assertThat(
            resolveHapticMotorTier(
                supportsRichTapHe = false,
                supportedPrimitives = emptySet(),
                hasAmplitudeControl = true,
                supportsCrispPredefinedEffects = false,
            ),
        ).isEqualTo(HapticMotorTier.SYSTEM_FALLBACK)
        assertThat(
            resolveHapticMotorTier(
                supportsRichTapHe = false,
                supportedPrimitives = emptySet(),
                hasAmplitudeControl = false,
                supportsCrispPredefinedEffects = true,
            ),
        ).isEqualTo(HapticMotorTier.SYSTEM_FALLBACK)
    }

    @Test
    fun `振幅波形翻译器避开 ColorOS 低振幅截断地板并清晰区分各语义档位`() {
        assertThat(buildAmplitudeWaveform(emptyList())).isNull()

        val tap = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.TAP))!!
        assertThat(tap.timings.toList()).containsExactly(8L).inOrder()
        assertThat(tap.amplitudes.single()).isIn(112..210)

        val selection = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.SELECTION))!!
        assertThat(selection.timings.toList()).containsExactly(12L).inOrder()
        assertThat(selection.amplitudes.single()).isGreaterThan(tap.amplitudes.single())

        val primary = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.PRIMARY_ACTION))!!
        assertThat(primary.timings.toList()).containsExactly(18L, 24L, 12L).inOrder()
        assertThat(primary.amplitudes[0]).isGreaterThan(primary.amplitudes[2])
        assertThat(primary.amplitudes[1]).isEqualTo(0)

        val toggleOn = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.TOGGLE_ON))!!
        val toggleOff = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.TOGGLE_OFF))!!
        // 开：轻起重落（8ms → 18ms）；关：脆起轻收（12ms → 8ms）
        assertThat(toggleOn.timings.last()).isGreaterThan(toggleOn.timings.first())
        assertThat(toggleOn.amplitudes.last()).isGreaterThan(toggleOn.amplitudes.first())
        assertThat(toggleOff.timings.last()).isLessThan(toggleOff.timings.first())
        assertThat(toggleOff.amplitudes.last()).isLessThan(toggleOff.amplitudes.first())

        val attention = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.ATTENTION))!!
        assertThat(attention.timings.toList()).containsExactly(14L, 36L, 18L, 56L, 18L).inOrder()
        assertThat(attention.amplitudes[4]).isGreaterThan(attention.amplitudes[2])

        val streamSubtle = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.STREAM_TICK, accent = false))!!
        val streamAccent = buildAmplitudeWaveform(infinityHapticRecipe(InfinityHapticEvent.STREAM_TICK, accent = true))!!
        assertThat(streamSubtle.timings.toList()).containsExactly(8L)
        // 避开 ColorOS amplitude < 85 地板截断，保证普通字符与句末标点均处于有效动态范围
        assertThat(streamSubtle.amplitudes.single()).isAtLeast(112)
        assertThat(streamAccent.amplitudes.single()).isGreaterThan(streamSubtle.amplitudes.single())

        val streamPreview = buildAmplitudeWaveform(
            infinityHapticRecipe(InfinityHapticEvent.STREAM_TICK, previewBurst = true),
        )!!
        assertThat(streamPreview.timings.toList()).containsExactly(8L, 76L, 8L, 76L, 8L, 84L, 8L).inOrder()
        assertThat(streamPreview.amplitudes.count { it > 0 }).isEqualTo(4)
        assertThat(streamPreview.amplitudes.count { it == 0 }).isEqualTo(3)
    }

    @Test
    fun `RichTap HE 编排覆盖全部事件且输出合法 HE v1 JSON 结构`() {
        for (event in InfinityHapticEvent.entries) {
            val pattern = buildRichTapHePattern(event)
            assertThat(pattern).isNotEmpty()
            val json = serializeRichTapHeV1Json(pattern)
            assertThat(json).contains("\"Version\":1")
            assertThat(json).contains("\"Pattern\":[")
            assertThat(json).contains("\"Parameters\":{")
        }

        // 流式普通轻触高频轻柔，句末重音更扎实偏中频
        val subtle = buildRichTapHePattern(InfinityHapticEvent.STREAM_TICK, accent = false).single()
        val accent = buildRichTapHePattern(InfinityHapticEvent.STREAM_TICK, accent = true).single()
        assertThat(accent.intensity).isGreaterThan(subtle.intensity)
        assertThat(subtle.frequency).isGreaterThan(accent.frequency)

        // 审批与完成事件包含连续包络曲线（Duration >= 48ms，首末点覆盖 0..Duration）
        val attentionJson = serializeRichTapHeV1Json(buildRichTapHePattern(InfinityHapticEvent.ATTENTION))
        assertThat(attentionJson).contains("\"Type\":\"continuous\"")
        assertThat(attentionJson).contains("\"Curve\":[")
        val completedJson = serializeRichTapHeV1Json(buildRichTapHePattern(InfinityHapticEvent.COMPLETED))
        assertThat(completedJson).contains("\"Type\":\"continuous\"")
        assertThat(completedJson).contains("\"Time\":70")

        // 导航切换 SELECTION 的强度与频段清晰可辨
        val selection = buildRichTapHePattern(InfinityHapticEvent.SELECTION).single()
        assertThat(selection.intensity).isAtLeast(70)
    }
}
