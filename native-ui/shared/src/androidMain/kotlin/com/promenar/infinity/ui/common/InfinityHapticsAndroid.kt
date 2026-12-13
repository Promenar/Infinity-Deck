package com.promenar.infinity.ui.common

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.promenar.infinity.platform.AndroidPlatformHaptics
import com.promenar.infinity.platform.NoopPlatformHaptics
import com.promenar.infinity.platform.PlatformHaptics
import com.promenar.infinity.utils.InfinityLogger

/** 事件对应的系统回退触感常量；新常量不可用时回退到旧系统上语义最接近的一档。 */
internal fun infinityHapticConstant(event: InfinityHapticEvent, sdkInt: Int): Int = when (event) {
    InfinityHapticEvent.TAP, InfinityHapticEvent.SELECTION, InfinityHapticEvent.STEP, InfinityHapticEvent.STREAM_TICK ->
        if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    InfinityHapticEvent.TOGGLE_ON ->
        if (sdkInt >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.CLOCK_TICK
    InfinityHapticEvent.TOGGLE_OFF ->
        if (sdkInt >= 34) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
    InfinityHapticEvent.PRIMARY_ACTION, InfinityHapticEvent.CONFIRM, InfinityHapticEvent.COMPLETED ->
        if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    InfinityHapticEvent.REJECT, InfinityHapticEvent.DESTRUCTIVE, InfinityHapticEvent.FAILED ->
        if (sdkInt >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
    InfinityHapticEvent.ATTENTION -> HapticFeedbackConstants.LONG_PRESS
}

private fun androidViewFallback(view: View?): InfinityFallbackHapticPerformer? =
    view?.let { target ->
        InfinityFallbackHapticPerformer { event ->
            // 视图已分离或系统拒绝时不影响调用方的动作本身。
            runCatching { target.performHapticFeedback(infinityHapticConstant(event, Build.VERSION.SDK_INT)) }
        }
    }

/** Android 兼容工厂重载（不含引擎参数，供 `:app` 及外部测试使用）。 */
fun InfinityHaptics(
    view: View?,
    interaction: Boolean,
    status: Boolean,
    rich: Boolean = true,
    streaming: Boolean = true,
): InfinityHaptics = InfinityHaptics(
    interaction = interaction,
    status = status,
    rich = rich,
    streaming = streaming,
    engine = null,
    fallback = androidViewFallback(view),
)

/** Android 兼容工厂重载（含自定义线性马达引擎，供模块内与单元测试使用）。 */
internal fun InfinityHaptics(
    view: View?,
    interaction: Boolean,
    status: Boolean,
    rich: Boolean = true,
    streaming: Boolean = true,
    engine: InfinityHapticEngine?,
): InfinityHaptics = InfinityHaptics(
    interaction = interaction,
    status = status,
    rich = rich,
    streaming = streaming,
    engine = engine,
    fallback = androidViewFallback(view),
)

@Composable
internal actual fun rememberPlatformInfinityHaptics(
    interaction: Boolean,
    status: Boolean,
    rich: Boolean,
    streaming: Boolean,
): InfinityHaptics {
    val view = LocalView.current
    val context = LocalContext.current
    val engine = remember(context, view.isInEditMode) {
        if (view.isInEditMode) null else AndroidLinearMotorHapticEngine(context)
    }
    return remember(view, interaction, status, rich, streaming, engine) {
        if (view.isInEditMode) {
            InfinityHaptics.None
        } else {
            InfinityHaptics(
                view = view,
                interaction = interaction,
                status = status,
                rich = rich,
                streaming = streaming,
                engine = engine,
            )
        }
    }
}

@Composable
internal actual fun rememberPlatformHaptics(enabled: Boolean): PlatformHaptics {
    val view = LocalView.current
    return remember(view, enabled) {
        if (!enabled || view.isInEditMode) NoopPlatformHaptics else AndroidPlatformHaptics(view)
    }
}

/** Android 12+ 原生线性马达后端（四档静默探测并遵循系统触摸振动总开关，运行期可自动逐级回退）。 */
internal class AndroidLinearMotorHapticEngine(
    context: Context,
    private val richTapBackend: RichTapHeBackend = AndroidRichTapHeBackend(),
) : InfinityHapticEngine {
    private val appContext = context.applicationContext
    private val vibrator: Vibrator? = runCatching {
        appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            ?.takeIf { it.hasVibrator() }
    }.getOrNull()

    internal val supportedPrimitives: Set<Int> = runCatching {
        val vib = vibrator ?: return@runCatching emptySet()
        val flags = vib.arePrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
        )
        val ids = intArrayOf(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
        )
        buildSet {
            for (i in ids.indices) {
                if (i < flags.size && flags[i]) add(ids[i])
            }
        }
    }.getOrDefault(emptySet())

    private val hasAmplitudeControl: Boolean = runCatching {
        vibrator?.hasAmplitudeControl() == true
    }.getOrDefault(false)

    private val supportsCrispPredefinedEffects: Boolean = runCatching {
        val vib = vibrator ?: return@runCatching false
        val flags = vib.areEffectsSupported(
            VibrationEffect.EFFECT_CLICK,
            VibrationEffect.EFFECT_TICK,
            VibrationEffect.EFFECT_HEAVY_CLICK,
            VibrationEffect.EFFECT_DOUBLE_CLICK,
        )
        flags.size >= 4 && flags.all { it == Vibrator.VIBRATION_EFFECT_SUPPORT_YES }
    }.getOrDefault(false)

    private val fallbackTier: HapticMotorTier = resolveHapticMotorTier(
        supportsRichTapHe = false,
        supportedPrimitives = supportedPrimitives,
        hasAmplitudeControl = hasAmplitudeControl,
        supportsCrispPredefinedEffects = supportsCrispPredefinedEffects,
    )

    override val motorTier: HapticMotorTier
        get() = resolveHapticMotorTier(
            supportsRichTapHe = vibrator != null && richTapBackend.isAvailable,
            supportedPrimitives = supportedPrimitives,
            hasAmplitudeControl = hasAmplitudeControl,
            supportsCrispPredefinedEffects = supportsCrispPredefinedEffects,
        )

    override val supportsRichPrimitives: Boolean
        get() = motorTier != HapticMotorTier.SYSTEM_FALLBACK

    override val supportsStreamTick: Boolean
        get() = when (motorTier) {
            HapticMotorTier.RICHTAP_HE -> true
            HapticMotorTier.COMPOSITION ->
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK in supportedPrimitives ||
                    VibrationEffect.Composition.PRIMITIVE_TICK in supportedPrimitives
            HapticMotorTier.AMPLITUDE_WAVEFORM -> true
            HapticMotorTier.SYSTEM_FALLBACK -> false
        }

    init {
        InfinityLogger.diagnostic(
            "haptics.engine_init",
            mapOf(
                "tier" to motorTier.name,
                "fallbackTier" to fallbackTier.name,
                "richTapAvailable" to richTapBackend.isAvailable,
                "primitives" to supportedPrimitives.size,
                "amplitudeControl" to hasAmplitudeControl,
                "predefinedEffects" to supportsCrispPredefinedEffects,
            ),
        )
    }

    override fun playEvent(event: InfinityHapticEvent, accent: Boolean, previewBurst: Boolean): Boolean {
        val vib = vibrator ?: return false
        if (!isSystemTouchHapticsEnabled()) return true // 系统关闭触摸振动时视为已静默处理，不再回退
        if (richTapBackend.isAvailable && richTapBackend.play(event, accent = accent, previewBurst = previewBurst)) {
            return true
        }
        return playStandardFallback(vib, infinityHapticRecipe(event, accent = accent, previewBurst = previewBurst))
    }

    override fun playRecipe(steps: List<HapticPrimitiveStep>): Boolean {
        val vib = vibrator ?: return false
        if (!isSystemTouchHapticsEnabled()) return true // 系统关闭触摸振动时视为已静默处理，不再回退
        return playStandardFallback(vib, steps)
    }

    private fun playStandardFallback(vib: Vibrator, steps: List<HapticPrimitiveStep>): Boolean = when (fallbackTier) {
        HapticMotorTier.COMPOSITION -> playComposition(vib, steps)
        HapticMotorTier.AMPLITUDE_WAVEFORM -> playAmplitudeWaveform(vib, steps)
        HapticMotorTier.RICHTAP_HE, HapticMotorTier.SYSTEM_FALLBACK -> false
    }

    private fun playComposition(vib: Vibrator, steps: List<HapticPrimitiveStep>): Boolean {
        val adapted = adaptHapticRecipe(steps, supportedPrimitives)
        if (adapted.isEmpty()) return false
        return runCatching {
            val composition = VibrationEffect.startComposition()
            adapted.forEach { step ->
                composition.addPrimitive(
                    step.primitiveId,
                    step.scale.coerceIn(0.05f, 1f),
                    step.delayMs.coerceAtLeast(0),
                )
            }
            dispatchEffect(vib, composition.compose())
            true
        }.getOrDefault(false)
    }

    private fun playAmplitudeWaveform(vib: Vibrator, steps: List<HapticPrimitiveStep>): Boolean {
        val waveform = buildAmplitudeWaveform(steps) ?: return false
        return runCatching {
            val effect = VibrationEffect.createWaveform(waveform.timings, waveform.amplitudes, -1)
            dispatchEffect(vib, effect)
            true
        }.getOrDefault(false)
    }

    private fun dispatchEffect(vib: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_TOUCH)
                .build()
            vib.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            vib.vibrate(effect, attrs)
        }
    }

    @Suppress("DEPRECATION")
    private fun isSystemTouchHapticsEnabled(): Boolean = runCatching {
        Settings.System.getInt(
            appContext.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1,
        ) != 0
    }.getOrDefault(true)
}
