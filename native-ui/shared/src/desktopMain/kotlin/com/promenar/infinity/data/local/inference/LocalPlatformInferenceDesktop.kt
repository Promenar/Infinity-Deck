package com.promenar.infinity.data.local.inference

import com.promenar.infinity.desktop.nativebridge.NativeDylibLoader
import java.util.concurrent.TimeUnit

internal actual object LocalNativeLibraryLoader {
    actual fun load() {
        NativeDylibLoader.load("infinity_llama")
    }
}

internal actual object LocalHardwareProfile {
    private val cached: LocalHardwareSnapshot by lazy { probeDesktopHardware() }

    actual fun current(): LocalHardwareSnapshot = cached

    internal fun isAppleSiliconMac(): Boolean {
        val os = System.getProperty("os.name").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        return os.startsWith("Mac", ignoreCase = true) && arch in setOf("aarch64", "arm64")
    }

    private fun probeDesktopHardware(): LocalHardwareSnapshot {
        val appleSilicon = isAppleSiliconMac()
        val chipName = if (appleSilicon) runSysctl("machdep.cpu.brand_string") else null
        val totalRamBytes = if (appleSilicon) {
            runSysctl("hw.memsize")?.toLongOrNull() ?: fallbackRamBytes()
        } else {
            fallbackRamBytes()
        }
        val ramGb = if (totalRamBytes > 0L) (totalRamBytes / 1_073_741_824L).toInt() else 0
        val defaultCtx = when {
            ramGb >= 32 -> 16384
            ramGb >= 16 -> 8192
            else -> 4096
        }
        return LocalHardwareSnapshot(
            supportsGpuOffload = appleSilicon,
            gpuLabel = if (appleSilicon) "Apple Silicon Metal GPU" else null,
            chipName = chipName,
            totalRamBytes = totalRamBytes,
            recommendedThreads = recommendedDesktopThreadCount(),
            defaultContextSize = defaultCtx,
            isDesktop = true,
        )
    }

    private fun recommendedDesktopThreadCount(): Int {
        val cores = Runtime.getRuntime().availableProcessors()
        return when {
            cores >= 12 -> 8
            cores >= 8 -> 6
            cores >= 6 -> 4
            else -> 2
        }
    }

    private fun runSysctl(key: String): String? = runCatching {
        val process = ProcessBuilder("/usr/sbin/sysctl", "-n", key)
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(2, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            return null
        }
        if (process.exitValue() != 0) return null
        process.inputStream.bufferedReader().readText().trim().takeIf(String::isNotBlank)
    }.getOrNull()

    private fun fallbackRamBytes(): Long = runCatching {
        val bean = java.lang.management.ManagementFactory.getOperatingSystemMXBean()
        val method = bean.javaClass.getMethod("getTotalMemorySize")
        (method.invoke(bean) as? Long) ?: 0L
    }.getOrDefault(0L)
}
