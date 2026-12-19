package com.promenar.infinity.data.local.inference

import android.content.Context

fun LocalInferenceEngine(appContext: Context): LocalInferenceEngine {
    val hardware = LocalHardwareProfile.current()
    return LocalInferenceEngine(
        LlamaCppBackend(),
        LlamaCppBackend(),
        LlamaCppBackend(),
        defaultMainContextSize = hardware.defaultContextSize,
        defaultUseGpu = false,
    ).also { it.mainHardwareProfile = hardware }
}
