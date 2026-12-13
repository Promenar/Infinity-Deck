package com.promenar.infinity.recording

import com.promenar.infinity.platform.LegacyContext
import java.lang.management.ManagementFactory

internal actual fun isPlatformStorageExhausted(error: Throwable): Boolean =
    error is java.nio.file.FileSystemException &&
        error.reason?.contains("No space left on device", ignoreCase = true) == true

internal actual fun recordingMessageCode(message: RecordingMessage): Int = message.ordinal + 1

internal actual fun readRecordingHardwareMetrics(context: LegacyContext): DeviceHardwareMetrics =
    desktopRecordingHardwareMetrics()

internal fun desktopRecordingHardwareMetrics(): DeviceHardwareMetrics {
    val os = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
    val arm64 = System.getProperty("os.arch").lowercase() in setOf("aarch64", "arm64")
    val total = os?.totalMemorySize ?: 0L
    val free = os?.freeMemorySize ?: 0L
    return DeviceHardwareMetrics(
        isArm64 = arm64, totalRamBytes = total, availRamBytes = free,
        isLowMemory = free < RecordingHardwareAdvisor.AVAIL_RAM_DEFERRED_BYTES,
        cpuCoreCount = Runtime.getRuntime().availableProcessors(), bigCoreCount = 0, cpuMaxFreqKhz = 0L, socModel = "",
    )
}
