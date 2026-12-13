package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.platform.PlatformHaptics
import kotlin.math.roundToInt

/** 与 Android `VibrationEffect.Composition` 数值一致的原语标识，供跨平台配方与振幅波形纯逻辑共享。 */
internal object HapticPrimitives {
    const val CLICK = 1
    const val THUD = 2
    const val QUICK_RISE = 4
    const val QUICK_FALL = 6
    const val TICK = 7
    const val LOW_TICK = 8
}

/**
 * 应用内的触感事件语义分类。
 * - 交互类在用户操作时立即触发；
 * - 状态类（[status] = true）仅在需要留意的节点触发一次；
 * - 流式类（[streaming] = true）用于回复流式输出时的轻柔高频打字微振，仅在线性马达支持原语合成时触发。
 */
enum class InfinityHapticEvent(
    val status: Boolean = false,
    val streaming: Boolean = false,
) {
    /** 次级按钮、图标钮的极轻点按。 */
    TAP,
    /** 发送、保存、录音启停等主行动按钮。 */
    PRIMARY_ACTION,
    /** 删除、清空、移出等破坏性动作。 */
    DESTRUCTIVE,
    /** 分段、标签、选项等离散选择。 */
    SELECTION,
    /** 步进器加减、滑块跨过刻度。 */
    STEP,
    TOGGLE_ON,
    TOGGLE_OFF,
    /** 批准、复制、提交等确认动作。 */
    CONFIRM,
    /** 拒绝审批等否定动作。 */
    REJECT,
    /** 有工具调用等待你审批或出现重要警告。 */
    ATTENTION(status = true),
    /** 较长的一轮生成完成。 */
    COMPLETED(status = true),
    /** 生成或操作失败。 */
    FAILED(status = true),
    /** 回复流式输出时的轻柔高频打字微振（独立开关控制）。 */
    STREAM_TICK(streaming = true),
}

/** 单段线性马达原语脉冲。 */
internal data class HapticPrimitiveStep(
    val primitiveId: Int,
    val scale: Float,
    val delayMs: Int = 0,
)

/**
 * 线性马达多原语组合波形配方（基于 Android 12+ `VibrationEffect.Composition`）。
 * 不同交互赋予明确区分的起振、间隔与收尾质感，同时把振幅克制在低眩光、不震手的区间。
 */
internal fun infinityHapticRecipe(
    event: InfinityHapticEvent,
    accent: Boolean = false,
    previewBurst: Boolean = false,
): List<HapticPrimitiveStep> = when (event) {
    InfinityHapticEvent.TAP -> listOf(
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.32f),
    )
    InfinityHapticEvent.STEP -> listOf(
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.28f),
    )
    InfinityHapticEvent.SELECTION -> listOf(
        HapticPrimitiveStep(HapticPrimitives.TICK, 0.50f),
    )
    InfinityHapticEvent.PRIMARY_ACTION -> listOf(
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.54f),
        HapticPrimitiveStep(HapticPrimitives.TICK, 0.34f, delayMs = 16),
    )
    InfinityHapticEvent.TOGGLE_ON -> listOf(
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.34f),
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.54f, delayMs = 18),
    )
    InfinityHapticEvent.TOGGLE_OFF -> listOf(
        HapticPrimitiveStep(HapticPrimitives.TICK, 0.38f),
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.24f, delayMs = 16),
    )
    InfinityHapticEvent.CONFIRM -> listOf(
        HapticPrimitiveStep(HapticPrimitives.TICK, 0.44f),
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.68f, delayMs = 28),
    )
    InfinityHapticEvent.REJECT -> listOf(
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.48f),
        HapticPrimitiveStep(HapticPrimitives.THUD, 0.46f, delayMs = 32),
    )
    InfinityHapticEvent.DESTRUCTIVE -> listOf(
        HapticPrimitiveStep(HapticPrimitives.THUD, 0.68f),
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.48f, delayMs = 38),
    )
    InfinityHapticEvent.ATTENTION -> listOf(
        HapticPrimitiveStep(HapticPrimitives.QUICK_RISE, 0.46f),
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.64f, delayMs = 36),
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.74f, delayMs = 56),
    )
    InfinityHapticEvent.COMPLETED -> listOf(
        HapticPrimitiveStep(HapticPrimitives.QUICK_RISE, 0.42f),
        HapticPrimitiveStep(HapticPrimitives.CLICK, 0.60f, delayMs = 30),
        HapticPrimitiveStep(HapticPrimitives.THUD, 0.48f, delayMs = 46),
    )
    InfinityHapticEvent.FAILED -> listOf(
        HapticPrimitiveStep(HapticPrimitives.THUD, 0.72f),
        HapticPrimitiveStep(HapticPrimitives.THUD, 0.62f, delayMs = 44),
        HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.46f, delayMs = 44),
    )
    InfinityHapticEvent.STREAM_TICK -> if (previewBurst) {
        // 试振：连贯 4 击轻柔节奏，直觉体验流式打字感。
        listOf(
            HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.18f),
            HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.22f, delayMs = 76),
            HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.18f, delayMs = 76),
            HapticPrimitiveStep(HapticPrimitives.LOW_TICK, 0.30f, delayMs = 84),
        )
    } else {
        listOf(
            HapticPrimitiveStep(
                HapticPrimitives.LOW_TICK,
                if (accent) 0.30f else 0.18f,
            ),
        )
    }
}

/**
 * 将配方映射到当前设备实际支持的原语集合；不支持某项 API 31 原语但具备基础 LRA `CLICK/TICK` 时
 * 自动等价代换，完全不具备 LRA 原语的设备返回空列表由调用方回退系统标准触感。
 */
internal fun adaptHapticRecipe(
    recipe: List<HapticPrimitiveStep>,
    supportedPrimitives: Set<Int>,
): List<HapticPrimitiveStep> {
    if (recipe.isEmpty() || supportedPrimitives.isEmpty()) return emptyList()
    val adapted = ArrayList<HapticPrimitiveStep>(recipe.size)
    for (step in recipe) {
        val mapped = when {
            step.primitiveId in supportedPrimitives -> step
            step.primitiveId == HapticPrimitives.LOW_TICK &&
                HapticPrimitives.TICK in supportedPrimitives ->
                step.copy(
                    primitiveId = HapticPrimitives.TICK,
                    scale = (step.scale * 0.72f).coerceIn(0.08f, 1f),
                )
            step.primitiveId == HapticPrimitives.THUD &&
                HapticPrimitives.CLICK in supportedPrimitives ->
                step.copy(
                    primitiveId = HapticPrimitives.CLICK,
                    scale = (step.scale * 0.85f).coerceIn(0.12f, 1f),
                )
            step.primitiveId == HapticPrimitives.QUICK_RISE &&
                HapticPrimitives.TICK in supportedPrimitives ->
                step.copy(
                    primitiveId = HapticPrimitives.TICK,
                    scale = (step.scale * 0.80f).coerceIn(0.12f, 1f),
                )
            else -> return emptyList()
        }
        adapted.add(mapped)
    }
    return adapted
}

/**
 * 线性马达硬件能力四档自适应分级：
 * 1. `RICHTAP_HE`：ROM 原生 RichTap HE 框架直连（ColorOS / OriginOS / HyperOS 等旗舰 X 轴 LRA）；
 * 2. `COMPOSITION`：Android 12+ 多原语合成（Pixel / Samsung 等）；
 * 3. `AMPLITUDE_WAVEFORM`：校准后高精振幅短脉冲波形（规避国产 ROM 低振幅地板截断）；
 * 4. `SYSTEM_FALLBACK`：普通马达系统标准触感回退。
 */
enum class HapticMotorTier {
    RICHTAP_HE,
    COMPOSITION,
    AMPLITUDE_WAVEFORM,
    SYSTEM_FALLBACK,
}

/** 振幅波形（`VibrationEffect.createWaveform`）脉冲时序与强度序列。 */
internal data class HapticAmplitudeWaveform(
    val timings: LongArray,
    val amplitudes: IntArray,
)

/**
 * 将多原语配方翻译为高精振幅短脉冲波形，服务于未开放 RichTap HE 或 AIDL `Composition` 原语、
 * 但具备 `AMPLITUDE_CONTROL` 与硬件预置效果的旗舰 X/Z 轴线性马达。
 */
internal fun buildAmplitudeWaveform(steps: List<HapticPrimitiveStep>): HapticAmplitudeWaveform? {
    if (steps.isEmpty()) return null
    val timings = ArrayList<Long>(steps.size * 2)
    val amplitudes = ArrayList<Int>(steps.size * 2)
    steps.forEachIndexed { index, step ->
        val gapMs = if (index == 0) {
            step.delayMs.coerceAtLeast(0).toLong()
        } else {
            step.delayMs.coerceAtLeast(24).toLong()
        }
        if (gapMs > 0L) {
            timings += gapMs
            amplitudes += 0
        }
        val clampedScale = step.scale.coerceIn(0.05f, 1f)
        val (pulseMs, amplitude) = when (step.primitiveId) {
            HapticPrimitives.LOW_TICK ->
                8L to (96f + clampedScale * 165f).roundToInt().coerceIn(112, 235)
            HapticPrimitives.TICK ->
                12L to (124f + clampedScale * 130f).roundToInt().coerceIn(136, 245)
            HapticPrimitives.QUICK_RISE ->
                14L to (130f + clampedScale * 125f).roundToInt().coerceIn(142, 248)
            HapticPrimitives.CLICK ->
                18L to (150f + clampedScale * 105f).roundToInt().coerceIn(165, 255)
            HapticPrimitives.THUD ->
                24L to (170f + clampedScale * 85f).roundToInt().coerceIn(185, 255)
            else ->
                16L to (135f + clampedScale * 115f).roundToInt().coerceIn(145, 250)
        }
        timings += pulseMs
        amplitudes += amplitude
    }
    return HapticAmplitudeWaveform(
        timings = timings.toLongArray(),
        amplitudes = amplitudes.toIntArray(),
    )
}

/** 结合 RichTap HE、原语、振幅控制与硬件预置短脉冲支持情况，判定当前机型的线性马达驱动档位。 */
internal fun resolveHapticMotorTier(
    supportsRichTapHe: Boolean = false,
    supportedPrimitives: Set<Int>,
    hasAmplitudeControl: Boolean,
    supportsCrispPredefinedEffects: Boolean,
): HapticMotorTier = when {
    supportsRichTapHe -> HapticMotorTier.RICHTAP_HE
    HapticPrimitives.CLICK in supportedPrimitives &&
        HapticPrimitives.TICK in supportedPrimitives -> HapticMotorTier.COMPOSITION
    hasAmplitudeControl && supportsCrispPredefinedEffects -> HapticMotorTier.AMPLITUDE_WAVEFORM
    else -> HapticMotorTier.SYSTEM_FALLBACK
}

/** 线性马达执行后端接口，便于单测注入验证 RichTap HE、原语组合、振幅波形与降级逻辑。 */
internal interface InfinityHapticEngine {
    val motorTier: HapticMotorTier
    val supportsRichPrimitives: Boolean
    val supportsStreamTick: Boolean
    fun playRecipe(steps: List<HapticPrimitiveStep>): Boolean
    fun playEvent(
        event: InfinityHapticEvent,
        accent: Boolean = false,
        previewBurst: Boolean = false,
    ): Boolean = playRecipe(infinityHapticRecipe(event, accent = accent, previewBurst = previewBurst))
}

/** 平台标准回退触感回调（Android 绑定 `View.performHapticFeedback`，Desktop 为 null）。 */
internal fun interface InfinityFallbackHapticPerformer {
    fun perform(event: InfinityHapticEvent)
}

/**
 * 统一触感反馈控制器。
 * - [interaction] 关闭时所有事件均静默；
 * - [status] 控制状态提醒类事件；
 * - [rich] 开启且设备支持 LRA 原语时启用线性马达多原语组合，否则自动回退平台标准触感；
 * - [streaming] 控制流式回复打字微振（仅在 LRA 原语可用时生效，避免普通转子马达产生杂音）。
 */
@Stable
class InfinityHaptics internal constructor(
    val interaction: Boolean,
    val status: Boolean,
    val rich: Boolean = true,
    val streaming: Boolean = true,
    private val engine: InfinityHapticEngine? = null,
    private val fallback: InfinityFallbackHapticPerformer? = null,
) {
    /** 本次会话已执行的触感计数，用于原子组件感知调用方是否已自行触发领域触感，杜绝同一次点按双重振动。 */
    @Volatile
    internal var dispatchSeq: Long = 0L
        private set

    /** 当前设备实际命中的线性马达驱动档位。 */
    val motorTier: HapticMotorTier
        get() = engine?.motorTier ?: HapticMotorTier.SYSTEM_FALLBACK

    /** 设备线性马达是否支持精细波形（多原语合成或振幅短脉冲波形）。 */
    val supportsRichMotor: Boolean
        get() = engine?.supportsRichPrimitives == true

    /** 设备线性马达是否支持流式打字微振。 */
    val supportsStreamingMotor: Boolean
        get() = engine?.supportsStreamTick == true

    fun allows(event: InfinityHapticEvent): Boolean = when {
        !interaction -> false
        event.status -> status
        event.streaming -> streaming
        else -> true
    }

    fun perform(event: InfinityHapticEvent) {
        if (!allows(event)) return
        play(event = event, accent = false, previewBurst = false)
    }

    /** 流式回复输出单次微振；[accent] 为 true 表示句末标点或换行处的轻微重音。 */
    fun performStreamTick(accent: Boolean = false) {
        if (!allows(InfinityHapticEvent.STREAM_TICK)) return
        play(event = InfinityHapticEvent.STREAM_TICK, accent = accent, previewBurst = false)
    }

    /** 设置页“试振不同手感”专用：按当前精细/回退模式实时示范指定事件手感（流式打字示范 4 击节奏）。 */
    fun previewSample(event: InfinityHapticEvent) {
        if (!interaction) return
        play(
            event = event,
            accent = false,
            previewBurst = event == InfinityHapticEvent.STREAM_TICK,
        )
    }

    fun toggle(checked: Boolean) = perform(if (checked) InfinityHapticEvent.TOGGLE_ON else InfinityHapticEvent.TOGGLE_OFF)

    /** 单选项被点击：选中项变化时轻振，点已选中的项不振动。 */
    fun select(alreadySelected: Boolean) {
        if (!alreadySelected) perform(InfinityHapticEvent.SELECTION)
    }

    /** 打开触感反馈的这一下偏好尚未生效，单独回应这次操作。 */
    fun confirmEnabled() = play(InfinityHapticEvent.TOGGLE_ON, accent = false, previewBurst = false)

    private fun play(event: InfinityHapticEvent, accent: Boolean, previewBurst: Boolean) {
        dispatchSeq += 1L
        val lra = engine
        if (event == InfinityHapticEvent.STREAM_TICK) {
            // 流式高频微振严格限定于支持精细波形的线性马达，避免非 LRA 机型产生粗糙嗡鸣。
            if (lra != null && lra.supportsStreamTick) {
                lra.playEvent(event, accent = accent, previewBurst = previewBurst)
            } else if (previewBurst) {
                // 手动试振在无 LRA 机型时给一次温和系统轻点作为反馈。
                fallback?.perform(event)
            }
            return
        }
        if (rich && lra != null && lra.supportsRichPrimitives) {
            if (lra.playEvent(event, accent = accent, previewBurst = previewBurst)) {
                return
            }
        }
        fallback?.perform(event)
    }

    companion object {
        val None = InfinityHaptics(
            interaction = false,
            status = false,
            rich = false,
            streaming = false,
            engine = null,
            fallback = null,
        )
    }
}

@Composable
internal expect fun rememberPlatformInfinityHaptics(
    interaction: Boolean,
    status: Boolean,
    rich: Boolean,
    streaming: Boolean,
): InfinityHaptics

@Composable
internal expect fun rememberPlatformHaptics(enabled: Boolean): PlatformHaptics

/** 由 [com.promenar.infinity.ui.theme.InfinityTheme] 按外观偏好提供；预览与测试中不振动。 */
val LocalInfinityHaptics = staticCompositionLocalOf { InfinityHaptics.None }
