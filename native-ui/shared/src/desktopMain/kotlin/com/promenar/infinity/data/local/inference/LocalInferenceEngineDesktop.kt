package com.promenar.infinity.data.local.inference

/** 创建桌面端（Apple Silicon Metal GPU 优先）本地推理引擎实例。 */
fun createDesktopLocalInferenceEngine(): LocalInferenceEngine {
    val hardware = LocalHardwareProfile.current()
    return LocalInferenceEngine(
        mainBackend = LlamaCppBackend(),
        embeddingBackend = LlamaCppBackend(),
        rerankBackend = LlamaCppBackend(),
        defaultMainContextSize = hardware.defaultContextSize,
        defaultUseGpu = hardware.supportsGpuOffload,
    ).also { it.mainHardwareProfile = hardware }
}
