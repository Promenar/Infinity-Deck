package com.promenar.infinity.recording

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

fun RecordingHardwareAdvisor.readMetrics(context: Context): DeviceHardwareMetrics =
    readRecordingHardwareMetrics(context)

fun RecordingHardwareAdvisor.assess(context: Context): RecordingHardwareAssessment =
    assess(readRecordingHardwareMetrics(context))

fun RecordingHardwareAdvisor.recommendedLocalContextSize(context: Context): Int =
    recommendedLocalContextSize(readRecordingHardwareMetrics(context))

fun readRecordingHardwareMetrics(context: Context): DeviceHardwareMetrics {
    val memoryInfo = ActivityManager.MemoryInfo()
    val activityManager = context.getSystemService(ActivityManager::class.java)
    activityManager?.getMemoryInfo(memoryInfo)
    val isArm64 = Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" }
    val socModel = if (Build.VERSION.SDK_INT >= 31) {
        Build.SOC_MODEL.orEmpty().ifBlank { Build.HARDWARE.orEmpty() }
    } else {
        Build.HARDWARE.orEmpty()
    }
    val (cpuMaxFreq, bigCores) = readCpuFrequencyStats()
    return DeviceHardwareMetrics(
        isArm64 = isArm64,
        totalRamBytes = memoryInfo.totalMem,
        availRamBytes = memoryInfo.availMem,
        isLowMemory = memoryInfo.lowMemory,
        cpuCoreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
        bigCoreCount = bigCores,
        cpuMaxFreqKhz = cpuMaxFreq,
        socModel = socModel,
    )
}

private fun readCpuFrequencyStats(): Pair<Long, Int> {
    val cpuDir = File("/sys/devices/system/cpu")
    val cores = cpuDir.listFiles { file ->
        file.isDirectory && file.name.startsWith("cpu") && file.name.drop(3).all(Char::isDigit)
    } ?: return 0L to 0
    var maxKhz = 0L
    var bigCount = 0
    for (core in cores) {
        val freqFile = File(core, "cpufreq/cpuinfo_max_freq")
        val khz = runCatching {
            if (freqFile.isFile) freqFile.readText().trim().toLongOrNull() ?: 0L else 0L
        }.getOrDefault(0L)
        if (khz > maxKhz) maxKhz = khz
        if (khz >= RecordingHardwareAdvisor.BIG_CORE_FREQ_KHZ) bigCount++
    }
    return maxKhz to bigCount
}
