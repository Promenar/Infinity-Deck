package com.promenar.infinity.data.local.inference

/** 本机端侧推理硬件能力快照，供双端引擎初始化与界面展示统一消费。 */
data class LocalHardwareSnapshot(
    val supportsGpuOffload: Boolean,
    val gpuLabel: String? = null,
    val chipName: String? = null,
    val totalRamBytes: Long = 0L,
    val recommendedThreads: Int = recommendedInferenceThreadCount(),
    val defaultContextSize: Int = 8192,
    val isDesktop: Boolean = false,
) {
    val contextSafetyLimit: Int
        get() = if (isDesktop) {
            when {
                totalRamBytes >= 48L * GIB -> 65_536
                totalRamBytes >= 32L * GIB -> 32_768
                totalRamBytes >= 16L * GIB -> 16_384
                else -> 8_192
            }
        } else {
            // 按实际可见物理内存确定安全档位。
            when {
                totalRamBytes >= 12L * GIB -> 32_768
                totalRamBytes >= 8L * GIB -> 16_384
                else -> 8_192
            }
        }

    fun resolveContextSize(requested: Int?, modelContext: Int): Int =
        (requested?.takeIf { it > 0 } ?: defaultContextSize)
            .coerceIn(512, contextSafetyLimit)
            .let { if (modelContext > 0) minOf(it, modelContext) else it }

    private companion object {
        const val GIB = 1_073_741_824L
    }

    val totalRamGb: Int
        get() = if (totalRamBytes > 0L) ((totalRamBytes + 536_870_912L) / 1_073_741_824L).toInt() else 0
}

internal expect object LocalNativeLibraryLoader {
    fun load()
}

internal expect object LocalHardwareProfile {
    fun current(): LocalHardwareSnapshot
}
