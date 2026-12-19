package com.promenar.infinity.data.local.inference

import android.content.Context

private fun resolveDefaultMainContextSize(appContext: Context): Int = try {
    com.promenar.infinity.recording.RecordingHardwareAdvisor.recommendedLocalContextSize(appContext)
} catch (_: Throwable) {
    8192
}

fun LocalInferenceEngine(appContext: Context): LocalInferenceEngine = LocalInferenceEngine(
    LlamaCppBackend(),
    LlamaCppBackend(),
    LlamaCppBackend(),
    defaultMainContextSize = resolveDefaultMainContextSize(appContext),
    defaultUseGpu = false,
)
