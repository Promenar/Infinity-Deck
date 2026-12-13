package com.promenar.infinity.recording

import com.promenar.infinity.platform.LegacyContext

internal enum class RecordingRefineCapability {
    /** 旗舰 / 次旗舰设备：支持录音中逐句实时二遍精修，同时在暂停与结束时做兜底精修。 */
    REALTIME_TWO_PASS,
    /** 主流中端设备：录音中优先保障流式识别不卡顿，仅在暂停与结束时运行二遍精修。 */
    DEFERRED_TWO_PASS,
    /** 入门设备或可用内存偏紧：默认关闭二遍精修，仅保留低开销流式听写。 */
    STREAMING_ONLY,
}

internal enum class RecordingRefineStrategy {
    NONE,
    DEFERRED_ONLY,
    REALTIME_AND_DEFERRED,
}

internal data class DeviceHardwareMetrics(
    val isArm64: Boolean,
    val totalRamBytes: Long,
    val availRamBytes: Long,
    val isLowMemory: Boolean,
    val cpuCoreCount: Int,
    val bigCoreCount: Int,
    val cpuMaxFreqKhz: Long,
    val socModel: String,
)

internal data class RecordingHardwareAssessment(
    val metrics: DeviceHardwareMetrics,
    val capability: RecordingRefineCapability,
    val defaultEnabled: Boolean,
)

internal object RecordingHardwareAdvisor {
    const val RAM_12G_THRESHOLD_BYTES = 10_500_000_000L
    const val RAM_8G_THRESHOLD_BYTES = 7_000_000_000L
    const val RAM_6G_THRESHOLD_BYTES = 5_200_000_000L

    const val AVAIL_RAM_REALTIME_BYTES = 1_200_000_000L
    const val AVAIL_RAM_DEFERRED_BYTES = 900_000_000L

    const val BIG_CORE_FREQ_KHZ = 2_350_000L
    const val FLAGSHIP_MAX_FREQ_KHZ = 2_550_000L
    const val MIN_FLAGSHIP_BIG_CORES = 3

    private val flagshipSocTokens = listOf(
        "SM8750", "SM8650", "SM8635", "SM8550", "SM8475", "SM8450",
        "SM7675", "SM7550",
        "MT6991", "MT6989", "MT6985", "MT6983", "MT6897", "MT6899",
        "TENSOR G3", "TENSOR G4", "TENSOR G5",
        "EXYNOS 2400", "EXYNOS 2500", "S5E9945", "S5E9955",
    )

    fun readMetrics(context: LegacyContext): DeviceHardwareMetrics = readRecordingHardwareMetrics(context)

    fun assess(metrics: DeviceHardwareMetrics): RecordingHardwareAssessment {
        val capability = classifyCapability(metrics)
        return RecordingHardwareAssessment(
            metrics = metrics,
            capability = capability,
            defaultEnabled = capability != RecordingRefineCapability.STREAMING_ONLY,
        )
    }

    fun assess(context: LegacyContext): RecordingHardwareAssessment = assess(readMetrics(context))

    fun classifyCapability(metrics: DeviceHardwareMetrics): RecordingRefineCapability {
        if (!metrics.isArm64 || metrics.isLowMemory) {
            return RecordingRefineCapability.STREAMING_ONLY
        }
        val flagshipCpu = (metrics.cpuMaxFreqKhz >= FLAGSHIP_MAX_FREQ_KHZ && metrics.bigCoreCount >= MIN_FLAGSHIP_BIG_CORES) ||
            isKnownFlagshipSoc(metrics.socModel) ||
            metrics.totalRamBytes >= RAM_12G_THRESHOLD_BYTES
        if (metrics.totalRamBytes >= RAM_8G_THRESHOLD_BYTES &&
            metrics.availRamBytes >= AVAIL_RAM_REALTIME_BYTES &&
            flagshipCpu
        ) {
            return RecordingRefineCapability.REALTIME_TWO_PASS
        }
        if (metrics.totalRamBytes >= RAM_6G_THRESHOLD_BYTES &&
            metrics.availRamBytes >= AVAIL_RAM_DEFERRED_BYTES
        ) {
            return RecordingRefineCapability.DEFERRED_TWO_PASS
        }
        return RecordingRefineCapability.STREAMING_ONLY
    }

    fun resolveStrategy(
        mode: RecordingRefineMode,
        refineModelInstalled: Boolean,
        capability: RecordingRefineCapability,
        runtimeDegraded: Boolean = false,
    ): RecordingRefineStrategy {
        if (!refineModelInstalled || mode == RecordingRefineMode.OFF) {
            return RecordingRefineStrategy.NONE
        }
        if (mode == RecordingRefineMode.ALWAYS_ON) {
            return RecordingRefineStrategy.REALTIME_AND_DEFERRED
        }
        return when (capability) {
            RecordingRefineCapability.REALTIME_TWO_PASS ->
                if (runtimeDegraded) RecordingRefineStrategy.DEFERRED_ONLY
                else RecordingRefineStrategy.REALTIME_AND_DEFERRED
            RecordingRefineCapability.DEFERRED_TWO_PASS -> RecordingRefineStrategy.DEFERRED_ONLY
            RecordingRefineCapability.STREAMING_ONLY -> RecordingRefineStrategy.NONE
        }
    }

    fun recommendedLocalContextSize(metrics: DeviceHardwareMetrics): Int = when {
        metrics.isLowMemory -> 4096
        metrics.totalRamBytes >= RAM_12G_THRESHOLD_BYTES -> 16_384
        metrics.totalRamBytes >= RAM_8G_THRESHOLD_BYTES -> 8_192
        else -> 4096
    }

    fun recommendedLocalContextSize(context: LegacyContext): Int =
        recommendedLocalContextSize(readMetrics(context))

    fun recommendedAsrThreads(coreCount: Int = Runtime.getRuntime().availableProcessors()): Int =
        if (coreCount >= 8) 3 else 2

    fun isKnownFlagshipSoc(socModel: String): Boolean {
        val upper = socModel.trim().uppercase()
        if (upper.isBlank()) return false
        return flagshipSocTokens.any { token -> upper.contains(token) }
    }


}

/**
 * 实时二遍精修 RTF 熔断器：连续多段精修耗时过长（RTF > 0.65）时，
 * 表明设备正处于发热降频或后台高负载状态，自动退避到暂停/结束再统一精修。
 */
internal class RefineRtfTracker(
    private val rtfThreshold: Float = 0.65f,
    private val minSegmentAudioMs: Long = 1_500L,
    private val consecutiveLimit: Int = 2,
) {
    private var consecutiveSlow = 0
    @Volatile
    var isDegraded: Boolean = false
        private set

    fun record(elapsedMs: Long, segmentAudioMs: Long): Boolean {
        if (segmentAudioMs < minSegmentAudioMs) return isDegraded
        val rtf = elapsedMs.toFloat() / segmentAudioMs.toFloat()
        if (rtf > rtfThreshold) {
            consecutiveSlow++
            if (consecutiveSlow >= consecutiveLimit) {
                isDegraded = true
            }
        } else {
            consecutiveSlow = 0
        }
        return isDegraded
    }

    fun reset() {
        consecutiveSlow = 0
        isDegraded = false
    }
}

internal expect fun readRecordingHardwareMetrics(context: LegacyContext): DeviceHardwareMetrics
