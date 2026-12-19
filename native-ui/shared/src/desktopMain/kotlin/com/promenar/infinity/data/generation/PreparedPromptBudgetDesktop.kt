package com.promenar.infinity.data.generation

import com.promenar.infinity.data.local.inference.LocalSessionModelBridge

internal actual fun platformLocalContextTokens(modelId: String): Int? =
    LocalSessionModelBridge.runtimeContextTokens(modelId)
