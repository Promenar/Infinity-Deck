package com.promenar.infinity.data.local.inference

import android.content.Context

fun LocalInferenceEngine(appContext: Context): LocalInferenceEngine = LocalInferenceEngine(
    LlamaCppBackend(),
    LlamaCppBackend(),
    LlamaCppBackend(),
    defaultMainContextSize = recommendedAndroidLocalContextSize(appContext),
    defaultUseGpu = false,
)
