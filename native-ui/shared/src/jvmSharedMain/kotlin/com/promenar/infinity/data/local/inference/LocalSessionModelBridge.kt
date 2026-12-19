@file:Suppress("EXTENSION_SHADOWED_BY_MEMBER")

package com.promenar.infinity.data.local.inference

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.local.inference.rememberLocalInferenceEnabled as rememberPlatformLocalInferenceEnabled
import com.promenar.infinity.data.local.inference.rememberVisibleLocalModels as rememberPlatformVisibleLocalModels
import com.promenar.infinity.data.local.inference.rememberActiveLocalModelInfo as rememberPlatformActiveLocalModelInfo
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelMetadataOverride
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.stableModelId
import com.promenar.infinity.distribution.AppBuildInfo

/**
 * 将已注册的本地生成模型及当前主槽位元数据桥接到会话模型选择器。
 * 保留仅绑定运行时主槽位的调用方式。
 */
internal object LocalSessionModelBridge {
    const val LOCAL_RUNTIME_PROVIDER_ID = "local"
    const val LOCAL_RUNTIME_PROVIDER_NAME = "本地推理"

    private data class RuntimeBinding(
        val owner: Any?,
        val slotReader: () -> SlotState?,
        val enabledReader: () -> Boolean,
        val storedModelsReader: (() -> List<StoredModel>)?,
        val overridesReader: (() -> Map<String, LocalModelOverride>)?,
    )

    @Volatile
    private var globalBinding: RuntimeBinding? = null
    private val scopedBinding = ThreadLocal<RuntimeBinding>()

    private val runtimeBinding: RuntimeBinding?
        get() = scopedBinding.get() ?: globalBinding

    internal fun hasStoredModelsReader(): Boolean = runtimeBinding?.storedModelsReader != null

    @Synchronized
    internal fun bindRuntime(
        slotReader: () -> SlotState?,
        enabledReader: () -> Boolean,
        storedModelsReader: (() -> List<StoredModel>)? = null,
        overridesReader: (() -> Map<String, LocalModelOverride>)? = null,
    ) {
        globalBinding = RuntimeBinding(null, slotReader, enabledReader, storedModelsReader, overridesReader)
    }

    @Synchronized
    internal fun bindRuntimeWithOwner(
        owner: Any,
        slotReader: () -> SlotState?,
        enabledReader: () -> Boolean,
        storedModelsReader: (() -> List<StoredModel>)? = null,
        overridesReader: (() -> Map<String, LocalModelOverride>)? = null,
    ) {
        globalBinding = RuntimeBinding(owner, slotReader, enabledReader, storedModelsReader, overridesReader)
    }

    @Synchronized
    internal fun unbindRuntime(owner: Any) {
        if (globalBinding?.owner === owner) globalBinding = null
    }

    @Synchronized
    internal fun clearBindingForTest() {
        globalBinding = null
    }

    /** 同步路由解析期间使用调用图的模型清单，避免临时应用图修改进程级绑定。 */
    internal fun <T> withRuntime(
        slotReader: () -> SlotState?,
        enabledReader: () -> Boolean,
        storedModelsReader: () -> List<StoredModel>,
        overridesReader: () -> Map<String, LocalModelOverride>,
        action: () -> T,
    ): T {
        val previous = scopedBinding.get()
        scopedBinding.set(RuntimeBinding(null, slotReader, enabledReader, storedModelsReader, overridesReader))
        return try {
            action()
        } finally {
            if (previous == null) scopedBinding.remove() else scopedBinding.set(previous)
        }
    }

    internal fun currentLocalModelsEnabled(): Boolean =
        AppBuildInfo.localInferenceAvailable && runtimeBinding?.enabledReader?.invoke() == true

    fun localModelId(modelName: String): String =
        stableModelId(LOCAL_RUNTIME_PROVIDER_ID, modelName)

    fun isRuntimeLocalModelId(modelId: String?): Boolean =
        !modelId.isNullOrBlank() && modelId.startsWith("$LOCAL_RUNTIME_PROVIDER_ID::")

    fun activeLocalModelInfo(
        slot: SlotState?,
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
        localModelsEnabled: Boolean = true,
    ): ModelInfo? {
        if (!localInferenceAvailable || !localModelsEnabled || slot == null || !slot.isLoaded || slot.modelName.isBlank()) {
            return null
        }
        val contextTokens = slot.contextSize.takeIf { it > 0 } ?: 8192
        val maxOutput = (contextTokens / 4).coerceIn(1024, 4096)
        val displayName = slot.modelName.removeSuffix(".gguf")
        val supportsThinking = slot.localReasoning?.let { it.support != null || it.thinksByDefault } ?: true
        val hasVision = slot.supportsVision && LocalModelStorage.isValidProjectorPath(slot.mmprojPath)
        val capabilities = if (supportsThinking) listOf("chat", "reasoning", "toolcalling") else listOf("chat", "toolcalling")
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
            capabilities = capabilities + if (hasVision) listOf("vision") else emptyList(),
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
                    ModelCapability.VISION_INPUT to if (hasVision) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
    ): ModelInfo? {
        if (!localInferenceAvailable) return null
        val binding = runtimeBinding ?: return null
        val slot = binding.slotReader()
        val override = slot?.let { binding.overridesReader?.invoke()?.get(it.modelName) }
        return activeLocalModelInfo(
            slot = if (override?.mmprojFileName == LocalModelOverride.MMPROJ_DISABLED) {
                slot?.copy(supportsVision = false)
            } else slot,
            localInferenceAvailable = localInferenceAvailable,
            localModelsEnabled = binding.enabledReader(),
        )
    }

    fun currentActiveProviderItem(
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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
        localInferenceAvailable: Boolean = AppBuildInfo.localInferenceAvailable,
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

    // 保留只导入桥接对象的既有 Android 调用入口，由平台扩展承载 Compose 钩子。
    @Composable
    fun rememberLocalInferenceEnabled(): Boolean = this.rememberPlatformLocalInferenceEnabled()

    @Composable
    fun rememberVisibleLocalModels(): List<ModelInfo> = this.rememberPlatformVisibleLocalModels()

    @Composable
    fun rememberActiveLocalModelInfo(): ModelInfo? = this.rememberPlatformActiveLocalModelInfo()
}

@Composable
internal expect fun LocalSessionModelBridge.rememberLocalInferenceEnabled(): Boolean

@Composable
internal expect fun LocalSessionModelBridge.rememberVisibleLocalModels(): List<ModelInfo>

@Composable
internal expect fun LocalSessionModelBridge.rememberActiveLocalModelInfo(): ModelInfo?
