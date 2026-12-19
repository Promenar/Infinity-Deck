@file:JvmName("LocalSessionModelBridgeAndroidKt")
@file:Suppress("EXTENSION_SHADOWED_BY_MEMBER")

package com.promenar.infinity.data.local.inference

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.model.ModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

private const val PREF_LOCAL_MODELS_ENABLED = "local_models_enabled"

@Composable
internal actual fun LocalSessionModelBridge.rememberLocalInferenceEnabled(): Boolean {
    if (!BuildConfig.LOCAL_INFERENCE_AVAILABLE) return false
    val context = LocalContext.current
    var localEnabled by remember(context) {
        mutableStateOf(
            context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
                .getBoolean(PREF_LOCAL_MODELS_ENABLED, false),
        )
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        localEnabled = prefs.getBoolean(PREF_LOCAL_MODELS_ENABLED, false)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
            if (key == PREF_LOCAL_MODELS_ENABLED) {
                localEnabled = shared.getBoolean(PREF_LOCAL_MODELS_ENABLED, false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return localEnabled
}

@Composable
internal actual fun LocalSessionModelBridge.rememberVisibleLocalModels(): List<ModelInfo> {
    if (!BuildConfig.LOCAL_INFERENCE_AVAILABLE) return emptyList()
    if (!hasStoredModelsReader()) return listOfNotNull(rememberActiveLocalModelInfo())
    val app = LocalContext.current.applicationContext as? InfinityApplication
    if (app?.localInferenceRuntimeGate?.isAvailable != true) return emptyList()
    val overrides by app.localModelOverrideStore.overrides.collectAsStateWithLifecycle()
    val mainSlot by app.localInferenceEngine.mainSlot.collectAsStateWithLifecycle()
    val localEnabled = rememberLocalInferenceEnabled()
    val initial = remember(app, overrides, mainSlot, localEnabled) {
        if (!localEnabled) emptyList() else currentVisibleLocalModels()
    }
    val models by remember(app, overrides, mainSlot, localEnabled) {
        flow {
            if (!localEnabled) {
                emit(emptyList())
                return@flow
            }
            while (currentCoroutineContext().isActive) {
                emit(currentVisibleLocalModels())
                delay(1_500)
            }
        }.flowOn(Dispatchers.IO)
    }.collectAsStateWithLifecycle(initialValue = initial)
    return models
}

@Composable
internal actual fun LocalSessionModelBridge.rememberActiveLocalModelInfo(): ModelInfo? {
    if (!BuildConfig.LOCAL_INFERENCE_AVAILABLE) return null
    val context = LocalContext.current
    val app = context.applicationContext as? InfinityApplication
    val engine = remember(app) {
        app?.takeIf { it.localInferenceRuntimeGate.isAvailable }?.localInferenceEngine
    }
    val mainSlot by (engine?.mainSlot ?: remember { MutableStateFlow(SlotState()) })
        .collectAsStateWithLifecycle()
    var localEnabled by remember(context) {
        mutableStateOf(
            context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
                .getBoolean(PREF_LOCAL_MODELS_ENABLED, false),
        )
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        localEnabled = prefs.getBoolean(PREF_LOCAL_MODELS_ENABLED, false)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
            if (key == PREF_LOCAL_MODELS_ENABLED) {
                localEnabled = shared.getBoolean(PREF_LOCAL_MODELS_ENABLED, false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return remember(mainSlot, localEnabled) {
        activeLocalModelInfo(
            slot = mainSlot,
            localInferenceAvailable = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
            localModelsEnabled = localEnabled,
        )
    }
}
