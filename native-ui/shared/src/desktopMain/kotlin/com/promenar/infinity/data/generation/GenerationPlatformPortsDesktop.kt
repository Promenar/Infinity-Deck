package com.promenar.infinity.data.generation

import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.model.ModelInfo

internal actual fun platformActiveGenerationModel(): ModelInfo? =
    LocalSessionModelBridge.currentActiveModelInfo()

internal actual fun platformGenerationDiagnostics(): Boolean = false
