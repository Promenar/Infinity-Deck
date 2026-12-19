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
    val totalRamGb: Int
        get() = if (totalRamBytes > 0L) ((totalRamBytes + 536_870_912L) / 1_073_741_824L).toInt() else 0
}

internal expect object LocalNativeLibraryLoader {
    fun load()
}

internal expect object LocalHardwareProfile {
    fun current(): LocalHardwareSnapshot
}
