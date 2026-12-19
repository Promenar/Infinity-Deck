@file:Suppress("EXTENSION_SHADOWED_BY_MEMBER")

package com.promenar.infinity.data.local.inference

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.model.ModelInfo

// 兼容桥接对象的原成员调用；上下文预算的 actual 与其余生成平台钩子放在同包文件中。

@Composable
internal actual fun LocalSessionModelBridge.rememberLocalInferenceEnabled(): Boolean = currentLocalModelsEnabled()

@Composable
internal actual fun LocalSessionModelBridge.rememberVisibleLocalModels(): List<ModelInfo> = currentVisibleLocalModels()

@Composable
internal actual fun LocalSessionModelBridge.rememberActiveLocalModelInfo(): ModelInfo? = currentActiveModelInfo()
