@file:Suppress("EXTENSION_SHADOWED_BY_MEMBER")

package com.promenar.infinity.data.local.inference

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.chat.LocalDesktopSessionSettingsGraph
import com.promenar.infinity.ui.chat.rememberDesktopActiveLocalModelInfo
import com.promenar.infinity.ui.chat.rememberDesktopLocalInferenceEnabled
import com.promenar.infinity.ui.chat.rememberDesktopVisibleLocalModels

@Composable
internal actual fun LocalSessionModelBridge.rememberLocalInferenceEnabled(): Boolean {
    val graph = LocalDesktopSessionSettingsGraph.current
    return if (graph != null) rememberDesktopLocalInferenceEnabled(graph) else currentLocalModelsEnabled()
}

@Composable
internal actual fun LocalSessionModelBridge.rememberVisibleLocalModels(): List<ModelInfo> {
    val graph = LocalDesktopSessionSettingsGraph.current
    return if (graph != null) rememberDesktopVisibleLocalModels(graph) else currentVisibleLocalModels()
}

@Composable
internal actual fun LocalSessionModelBridge.rememberActiveLocalModelInfo(): ModelInfo? {
    val graph = LocalDesktopSessionSettingsGraph.current
    return if (graph != null) rememberDesktopActiveLocalModelInfo(graph) else currentActiveModelInfo()
}
