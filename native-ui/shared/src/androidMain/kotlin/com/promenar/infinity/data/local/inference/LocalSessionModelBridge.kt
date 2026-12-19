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
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelMetadataOverride
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.stableModelId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

/**
 * 将已注册的本地生成模型及当前主槽位元数据桥接到会话模型选择器。
 * 保留仅绑定运行时主槽位的调用方式。
 */
internal object LocalSessionModelBridge {
    const val LOCAL_RUNTIME_PROVIDER_ID = "local"
    const val LOCAL_RUNTIME_PROVIDER_NAME = "本地推理"
    private const val PREF_LOCAL_MODELS_ENABLED = "local_models_enabled"

    private data class RuntimeBinding(
        val slotReader: () -> SlotState?,
        val enabledReader: () -> Boolean,
        val storedModelsReader: (() -> List<StoredModel>)?,
        val overridesReader: (() -> Map<String, LocalModelOverride>)?,
    )

    @Volatile
    private var runtimeBinding: RuntimeBinding? = null

    internal fun bindRuntime(
        slotReader: () -> SlotState?,
        enabledReader: () -> Boolean,
        storedModelsReader: (() -> List<StoredModel>)? = null,
        overridesReader: (() -> Map<String, LocalModelOverride>)? = null,
    ) {
        runtimeBinding = RuntimeBinding(slotReader, enabledReader, storedModelsReader, overridesReader)
    }

    internal fun clearBindingForTest() {
        runtimeBinding = null
    }

    fun localModelId(modelName: String): String =
        stableModelId(LOCAL_RUNTIME_PROVIDER_ID, modelName)

    fun isRuntimeLocalModelId(modelId: String?): Boolean =
        !modelId.isNullOrBlank() && modelId.startsWith("$LOCAL_RUNTIME_PROVIDER_ID::")

    fun activeLocalModelInfo(
        slot: SlotState?,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        localModelsEnabled: Boolean = true,
    ): ModelInfo? {
        if (!localInferenceAvailable || !localModelsEnabled || slot == null || !slot.isLoaded || slot.modelName.isBlank()) {
            return null
        }
        val contextTokens = slot.contextSize.takeIf { it > 0 } ?: 8192
        val maxOutput = (contextTokens / 4).coerceIn(1024, 4096)
        val displayName = slot.modelName.removeSuffix(".gguf")
        val supportsThinking = slot.localReasoning?.let { it.support != null || it.thinksByDefault } ?: true
        return ModelInfo(
            name = displayName,
            id = localModelId(slot.modelName),
            description = listOfNotNull(
                slot.modelSize.takeIf(String::isNotBlank),
                slot.quantization.takeIf { it.isNotBlank() && it != "Unknown" },
            ).joinToString(" · "),
            enabled = true,
            type = if (supportsThinking) "reasoning" else "chat",
            contextLength = contextTokens,
            capabilities = if (supportsThinking) listOf("chat", "reasoning", "toolcalling") else listOf("chat", "toolcalling"),
            providerName = LOCAL_RUNTIME_PROVIDER_NAME,
            providerId = LOCAL_RUNTIME_PROVIDER_ID,
            remoteModelId = slot.modelName,
            maxOutputTokens = maxOutput,
            chatEndpointCompatible = SupportState.SUPPORTED,
            localReasoning = slot.localReasoning,
            providerMetadata = ModelMetadataOverride(
                displayName = displayName,
                workload = ModelWorkload.GENERATIVE_TEXT,
                capabilities = mapOf(
                    ModelCapability.CHAT_ENDPOINT to SupportState.SUPPORTED,
                    ModelCapability.REASONING to if (supportsThinking) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
                    ModelCapability.TOOL_CALLING to SupportState.SUPPORTED,
                ),
                contextTokens = contextTokens,
                outputTokens = maxOutput,
            ),
        )
    }

    fun activeLocalProviderItem(
        slot: SlotState?,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        localModelsEnabled: Boolean = true,
    ): ProviderListItem? {
        if (!localInferenceAvailable || !localModelsEnabled || slot == null || !slot.isLoaded || slot.modelName.isBlank()) {
            return null
        }
        return ProviderListItem(
            id = LOCAL_RUNTIME_PROVIDER_ID,
            name = LOCAL_RUNTIME_PROVIDER_NAME,
            baseUrl = "",
            model = slot.modelName,
            protocolType = ProtocolType.Local,
            hasApiKey = false,
            hasVertexCredentials = false,
            enabled = true,
        )
    }

    fun activeLocalProviderConfig(
        slot: SlotState?,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        localModelsEnabled: Boolean = true,
    ): ProviderConfig? {
        if (!localInferenceAvailable || !localModelsEnabled || slot == null || !slot.isLoaded || slot.modelName.isBlank()) {
            return null
        }
        return ProviderConfig(
            protocolType = ProtocolType.Local,
            baseUrl = "",
            apiKey = "",
            model = slot.modelName,
            name = LOCAL_RUNTIME_PROVIDER_NAME,
        )
    }

    fun currentActiveModelInfo(
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): ModelInfo? {
        if (!localInferenceAvailable) return null
        val binding = runtimeBinding ?: return null
        return activeLocalModelInfo(
            slot = binding.slotReader(),
            localInferenceAvailable = localInferenceAvailable,
            localModelsEnabled = binding.enabledReader(),
        )
    }

    fun currentActiveProviderItem(
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): ProviderListItem? {
        if (!localInferenceAvailable) return null
        val binding = runtimeBinding ?: return null
        return activeLocalProviderItem(
            slot = binding.slotReader(),
            localInferenceAvailable = localInferenceAvailable,
            localModelsEnabled = binding.enabledReader(),
        )
    }

    fun visibleLocalModels(
        storedModels: List<StoredModel>,
        overrides: Map<String, LocalModelOverride> = emptyMap(),
        slot: SlotState? = null,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
        localModelsEnabled: Boolean = true,
    ): List<ModelInfo> {
        if (!localInferenceAvailable || !localModelsEnabled) return emptyList()
        return storedModels
            .filter { it.format == "GGUF" }
            .map { stored ->
                buildLocalModelInfo(stored, overrides[stored.fileName], slot, localInferenceAvailable, localModelsEnabled)
            }
            .filter { it.enabled && it.providerMetadata?.workload == ModelWorkload.GENERATIVE_TEXT }
            .distinctBy { it.id }
    }

    fun currentVisibleLocalModels(
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): List<ModelInfo> {
        if (!localInferenceAvailable) return emptyList()
        val binding = runtimeBinding ?: return emptyList()
        if (!binding.enabledReader()) return emptyList()
        val slot = binding.slotReader()
        val storedModels = binding.storedModelsReader?.invoke()
            ?: return listOfNotNull(activeLocalModelInfo(slot, localInferenceAvailable))
        return visibleLocalModels(
            storedModels = storedModels,
            overrides = binding.overridesReader?.invoke().orEmpty(),
            slot = slot,
            localInferenceAvailable = localInferenceAvailable,
        )
    }

    fun runtimeContextTokens(
        modelId: String?,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): Int? {
        if (!isRuntimeLocalModelId(modelId)) return null
        return currentVisibleLocalModels(localInferenceAvailable)
            .firstOrNull { it.id == modelId }
            ?.contextLength?.takeIf { it > 0 }
    }

    /** 兼容只提供当前已加载模型的调用方。 */
    fun mergeVisibleModels(
        persistedModels: List<ModelInfo>,
        loadedLocalModel: ModelInfo?,
        localProviderIds: Set<String>,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): List<ModelInfo> = mergeVisibleModels(
        persistedModels,
        listOfNotNull(loadedLocalModel),
        localProviderIds,
        localInferenceAvailable,
    )

    /** 使用当前本地注册条目更新会话模型列表，保留远程模型。 */
    fun mergeVisibleModels(
        persistedModels: List<ModelInfo>,
        visibleLocalModels: List<ModelInfo>,
        localProviderIds: Set<String>,
        localInferenceAvailable: Boolean = BuildConfig.LOCAL_INFERENCE_AVAILABLE,
    ): List<ModelInfo> {
        val allLocalProviders = localProviderIds + LOCAL_RUNTIME_PROVIDER_ID
        val remoteModels = persistedModels.filterNot { model ->
            val pid = model.providerId ?: model.id.substringBefore("::").takeIf { "::" in model.id }
            pid in allLocalProviders
        }
        if (!localInferenceAvailable) return remoteModels
        val remoteIds = remoteModels.mapTo(mutableSetOf()) { it.id }
        return remoteModels + visibleLocalModels.distinctBy { it.id }.filterNot { it.id in remoteIds }
    }

    @Composable
    fun rememberLocalInferenceEnabled(): Boolean {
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
    fun rememberVisibleLocalModels(): List<ModelInfo> {
        if (!BuildConfig.LOCAL_INFERENCE_AVAILABLE) return emptyList()
        if (runtimeBinding?.storedModelsReader == null) return listOfNotNull(rememberActiveLocalModelInfo())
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
    fun rememberActiveLocalModelInfo(): ModelInfo? {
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
}
