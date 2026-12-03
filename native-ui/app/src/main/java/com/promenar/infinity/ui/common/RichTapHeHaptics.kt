package com.promenar.infinity.ui.common

import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/** RichTap HE v1.0 连续包络事件的控制点（时间相对当前事件起点，单位毫秒）。 */
internal data class RichTapCurvePoint(
    val timeMs: Int,
    /** 相对包络强度倍率（0.0..1.0）。 */
    val intensity: Float,
    /** 相对频率偏移（-100..100）。 */
    val frequencyOffset: Int,
)

/** RichTap HE v1.0 单个触感事件（瞬态短脉冲或带包络曲线的连续波形）。 */
internal sealed interface RichTapHeEvent {
    val relativeTimeMs: Int
    val intensity: Int
    val frequency: Int

    /** 瞬态短脉冲：适合清脆按键、表冠刻度、流式打字轻触与双/三连敲击。 */
    data class Transient(
        override val relativeTimeMs: Int,
        override val intensity: Int,
        override val frequency: Int,
    ) : RichTapHeEvent

    /** 连续包络波形：适合审批提示起势、长任务完成收尾等带频率扫频的柔和质感。 */
    data class Continuous(
        override val relativeTimeMs: Int,
        val durationMs: Int,
        override val intensity: Int,
        override val frequency: Int,
        val curve: List<RichTapCurvePoint>,
    ) : RichTapHeEvent
}

/**
 * 为 13 档语义触感编排 RichTap HE v1.0 瞬态/包络波形。
 * - 高频（72–86）：清脆细腻的表冠/轻触感（步进、次级点按、流式轻打字）；
 * - 中频（52–68）：干脆有辨识度的段落与按键反馈（主导航切换、主行动按压、开关拨动）；
 * - 低频（20–38）：厚重沉稳的警示与破坏性反馈（拒绝、删除、失败）。
 */
internal fun buildRichTapHePattern(
    event: InfinityHapticEvent,
    accent: Boolean = false,
    previewBurst: Boolean = false,
): List<RichTapHeEvent> = when (event) {
    InfinityHapticEvent.TAP -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 56, frequency = 76),
    )
    InfinityHapticEvent.STEP -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 48, frequency = 84),
    )
    InfinityHapticEvent.SELECTION -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 72, frequency = 66),
    )
    InfinityHapticEvent.PRIMARY_ACTION -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 84, frequency = 58),
        RichTapHeEvent.Transient(relativeTimeMs = 28, intensity = 54, frequency = 80),
    )
    InfinityHapticEvent.TOGGLE_ON -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 52, frequency = 54),
        RichTapHeEvent.Transient(relativeTimeMs = 28, intensity = 82, frequency = 78),
    )
    InfinityHapticEvent.TOGGLE_OFF -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 64, frequency = 72),
        RichTapHeEvent.Transient(relativeTimeMs = 26, intensity = 44, frequency = 42),
    )
    InfinityHapticEvent.CONFIRM -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 62, frequency = 68),
        RichTapHeEvent.Transient(relativeTimeMs = 34, intensity = 90, frequency = 82),
    )
    InfinityHapticEvent.REJECT -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 76, frequency = 48),
        RichTapHeEvent.Transient(relativeTimeMs = 38, intensity = 72, frequency = 26),
    )
    InfinityHapticEvent.DESTRUCTIVE -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 92, frequency = 28),
        RichTapHeEvent.Transient(relativeTimeMs = 44, intensity = 62, frequency = 36),
    )
    InfinityHapticEvent.ATTENTION -> listOf(
        RichTapHeEvent.Continuous(
            relativeTimeMs = 0,
            durationMs = 55,
            intensity = 58,
            frequency = 52,
            curve = listOf(
                RichTapCurvePoint(timeMs = 0, intensity = 0.2f, frequencyOffset = -10),
                RichTapCurvePoint(timeMs = 32, intensity = 0.9f, frequencyOffset = 8),
                RichTapCurvePoint(timeMs = 55, intensity = 0.1f, frequencyOffset = 14),
            ),
        ),
        RichTapHeEvent.Transient(relativeTimeMs = 72, intensity = 86, frequency = 72),
        RichTapHeEvent.Transient(relativeTimeMs = 138, intensity = 94, frequency = 80),
    )
    InfinityHapticEvent.COMPLETED -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 66, frequency = 62),
        RichTapHeEvent.Continuous(
            relativeTimeMs = 40,
            durationMs = 70,
            intensity = 72,
            frequency = 70,
            curve = listOf(
                RichTapCurvePoint(timeMs = 0, intensity = 0.35f, frequencyOffset = -6),
                RichTapCurvePoint(timeMs = 38, intensity = 1.0f, frequencyOffset = 12),
                RichTapCurvePoint(timeMs = 70, intensity = 0.0f, frequencyOffset = 16),
            ),
        ),
    )
    InfinityHapticEvent.FAILED -> listOf(
        RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 92, frequency = 26),
        RichTapHeEvent.Transient(relativeTimeMs = 52, intensity = 84, frequency = 22),
        RichTapHeEvent.Transient(relativeTimeMs = 104, intensity = 64, frequency = 18),
    )
    InfinityHapticEvent.STREAM_TICK -> if (previewBurst) {
        listOf(
            RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 46, frequency = 84),
            RichTapHeEvent.Transient(relativeTimeMs = 76, intensity = 52, frequency = 80),
            RichTapHeEvent.Transient(relativeTimeMs = 152, intensity = 46, frequency = 84),
            RichTapHeEvent.Transient(relativeTimeMs = 236, intensity = 66, frequency = 66),
        )
    } else if (accent) {
        listOf(
            RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 66, frequency = 66),
        )
    } else {
        listOf(
            RichTapHeEvent.Transient(relativeTimeMs = 0, intensity = 46, frequency = 84),
        )
    }
}

/**
 * 将事件列表序列化为标准 RichTap HE v1.0 JSON（供系统框架 `android.os.DynamicEffect.create(String)` 解析）。
 * 纯字符串拼接，零外部依赖且在单测 JVM 中无 Android `org.json` 桩差异。
 */
internal fun serializeRichTapHeV1Json(events: List<RichTapHeEvent>): String {
    require(events.isNotEmpty()) { "RichTap HE 事件列表不能为空" }
    val sb = StringBuilder(256)
    sb.append("""{"Metadata":{"Created":"2026-12-03","Description":"Infinity Deck","Version":1},"Pattern":[""")
    events.forEachIndexed { index, item ->
        if (index > 0) sb.append(',')
        val clampedIntensity = item.intensity.coerceIn(1, 100)
        val clampedFrequency = item.frequency.coerceIn(0, 100)
        val relTime = item.relativeTimeMs.coerceAtLeast(0)
        sb.append("""{"Event":{"Type":""")
        when (item) {
            is RichTapHeEvent.Transient -> {
                sb.append(""""transient","RelativeTime":""")
                sb.append(relTime)
                sb.append(""","Parameters":{"Frequency":""")
                sb.append(clampedFrequency)
                sb.append(""","Intensity":""")
                sb.append(clampedIntensity)
                sb.append("}}}")
            }
            is RichTapHeEvent.Continuous -> {
                val duration = item.durationMs.coerceAtLeast(15)
                sb.append(""""continuous","RelativeTime":""")
                sb.append(relTime)
                sb.append(""","Duration":""")
                sb.append(duration)
                sb.append(""","Parameters":{"Frequency":""")
                sb.append(clampedFrequency)
                sb.append(""","Intensity":""")
                sb.append(clampedIntensity)
                sb.append(""","Curve":[""")
                item.curve.forEachIndexed { ptIndex, pt ->
                    if (ptIndex > 0) sb.append(',')
                    sb.append("""{"Frequency":""")
                    sb.append(pt.frequencyOffset.coerceIn(-100, 100))
                    sb.append(""","Intensity":""")
                    sb.append(formatCurveIntensity(pt.intensity.coerceIn(0f, 1f)))
                    sb.append(""","Time":""")
                    sb.append(pt.timeMs.coerceIn(0, duration))
                    sb.append('}')
                }
                sb.append("]}}}")
            }
        }
    }
    sb.append("]}")
    return sb.toString()
}

private fun formatCurveIntensity(value: Float): String {
    val scaled = kotlin.math.round(value * 100f).toInt().coerceIn(0, 100)
    return when (scaled) {
        0 -> "0"
        100 -> "1"
        else -> {
            val tenths = scaled / 10
            val hundredths = scaled % 10
            if (hundredths == 0) "0.$tenths" else "0.$tenths$hundredths"
        }
    }
}

/** 零遥测系统 RichTap HE 播放桥接口（便于单元测试注入与故障回退校验）。 */
internal interface RichTapHeBackend {
    val isAvailable: Boolean
    fun play(event: InfinityHapticEvent, accent: Boolean, previewBurst: Boolean): Boolean
}

/**
 * 零第三方 AAR、零联网遥测的 ROM 原生 RichTap HE 直连桥。
 * 通过反射接入系统框架内置的 `android.os.DynamicEffect` 与 `android.os.HapticPlayer`
 * （ColorOS / OriginOS / HyperOS 等国产旗舰 ROM 预装在系统 bootclasspath，底层直通 X 轴 LRA）；
 * 任意反射或运行异常均静默失效并交回标准 Android 振动通道，不抛崩溃。
 */
internal class AndroidRichTapHeBackend : RichTapHeBackend {
    private data class EffectKey(
        val event: InfinityHapticEvent,
        val accent: Boolean,
        val previewBurst: Boolean,
    )

    private val createDynamicEffectMethod: Method?
    private val hapticPlayerConstructor: Constructor<*>?
    private val startWithAmplitudeMethod: Method?
    private val startSimpleMethod: Method?

    @Volatile
    private var runtimeHealthy: Boolean

    private val effectCache = ConcurrentHashMap<EffectKey, Any>()

    init {
        var createMethod: Method? = null
        var playerCtor: Constructor<*>? = null
        var start3: Method? = null
        var start1: Method? = null
        var available = false
        runCatching {
            val dynamicEffectClass = Class.forName("android.os.DynamicEffect")
            val hapticPlayerClass = Class.forName("android.os.HapticPlayer")
            val isAvailableMethod = hapticPlayerClass.getMethod("isAvailable")
            val reportedAvailable = (isAvailableMethod.invoke(null) as? Boolean) == true
            if (reportedAvailable) {
                createMethod = dynamicEffectClass.getMethod("create", String::class.java)
                playerCtor = hapticPlayerClass.getConstructor(dynamicEffectClass)
                start3 = runCatching {
                    hapticPlayerClass.getMethod(
                        "start",
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                }.getOrNull()
                start1 = runCatching {
                    hapticPlayerClass.getMethod("start", Int::class.javaPrimitiveType)
                }.getOrNull()
                available = createMethod != null && playerCtor != null && (start3 != null || start1 != null)
            }
        }
        createDynamicEffectMethod = createMethod
        hapticPlayerConstructor = playerCtor
        startWithAmplitudeMethod = start3
        startSimpleMethod = start1
        runtimeHealthy = available
    }

    override val isAvailable: Boolean
        get() = runtimeHealthy

    override fun play(event: InfinityHapticEvent, accent: Boolean, previewBurst: Boolean): Boolean {
        if (!runtimeHealthy) return false
        val createMethod = createDynamicEffectMethod ?: return false
        val playerCtor = hapticPlayerConstructor ?: return false
        return try {
            val key = EffectKey(event, accent, previewBurst)
            val dynamicEffect = effectCache[key] ?: run {
                val json = serializeRichTapHeV1Json(
                    buildRichTapHePattern(event, accent = accent, previewBurst = previewBurst),
                )
                val created = createMethod.invoke(null, json) ?: return false
                effectCache.putIfAbsent(key, created)
                created
            }
            val player = playerCtor.newInstance(dynamicEffect) ?: return false
            val start3 = startWithAmplitudeMethod
            if (start3 != null) {
                start3.invoke(player, 1, 0, 255)
            } else {
                val start1 = startSimpleMethod ?: return false
                start1.invoke(player, 1)
            }
            true
        } catch (_: Throwable) {
            // 某些定制系统可能对隐藏接口施加运行时限制：自动熔断并无缝交回标准振动通道。
            runtimeHealthy = false
            effectCache.clear()
            false
        }
    }
}
