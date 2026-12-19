package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelMetadataOverride
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.remote.stableModelId
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.PlatformFormatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LocalModelOverride(
    val fileName: String,
    val displayName: String? = null,
    val type: String? = null,
    val contextLength: Int? = null,
    val maxOutputTokens: Int? = null,
    val capabilities: List<String>? = null,
    val reasoningConfig: ModelReasoningConfig? = null,
    val enabled: Boolean = true,
    val catalogId: String? = null,
    val mmprojFileName: String? = null,
) {
    companion object {
        const val MMPROJ_DISABLED = "__none__"
    }
}

/** 调用方通过 [PREFS_NAME] 打开专用偏好，每个文件独立持久化覆写。 */
class LocalModelOverrideStore(private val store: KeyValueStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(readOverrides())
    val overrides: StateFlow<Map<String, LocalModelOverride>> = state.asStateFlow()
    private val preferredRecordingModelState = MutableStateFlow(store.all()[KEY_PREFERRED_RECORDING_MODEL] as? String)
    val preferredRecordingModel: StateFlow<String?> = preferredRecordingModelState.asStateFlow()

    fun get(fileName: String): LocalModelOverride? = state.value[fileName]

    @Synchronized
    fun upsert(override: LocalModelOverride) {
        store.edit().putString(override.fileName, json.encodeToString(override)).apply()
        state.value = state.value + (override.fileName to override)
    }

    @Synchronized
    fun setEnabled(fileName: String, enabled: Boolean) {
        upsert((get(fileName) ?: LocalModelOverride(fileName)).copy(enabled = enabled))
    }

    @Synchronized
    fun setMmprojFileName(fileName: String, mmprojFileName: String?) {
        upsert((get(fileName) ?: LocalModelOverride(fileName)).copy(mmprojFileName = mmprojFileName))
    }

    @Synchronized
    fun setPreferredRecordingModel(fileName: String?) {
        val editor = store.edit()
        if (fileName == null) editor.remove(KEY_PREFERRED_RECORDING_MODEL)
        else editor.putString(KEY_PREFERRED_RECORDING_MODEL, fileName)
        editor.apply()
        preferredRecordingModelState.value = fileName
    }

    @Synchronized
    fun remove(fileName: String) {
        val clearPreferred = preferredRecordingModelState.value == fileName
        val editor = store.edit().remove(fileName)
        if (clearPreferred) editor.remove(KEY_PREFERRED_RECORDING_MODEL)
        editor.apply()
        if (clearPreferred) preferredRecordingModelState.value = null
        state.value = state.value - fileName
    }

    @Synchronized
    fun seedIfAbsent(fileName: String, seed: LocalModelOverride) {
        if (get(fileName) == null) upsert(seed.copy(fileName = fileName))
    }

    private fun readOverrides(): Map<String, LocalModelOverride> = buildMap {
        store.all().forEach { (fileName, raw) ->
            if (fileName != KEY_PREFERRED_RECORDING_MODEL && raw is String) {
                val entry = runCatching { json.decodeFromString<LocalModelOverride>(raw) }.getOrNull()
                if (entry != null && entry.fileName == fileName) put(fileName, entry)
            }
        }
    }

    companion object {
        const val PREFS_NAME = "local_model_overrides"
        const val KEY_PREFERRED_RECORDING_MODEL = "__preferred_recording_model__"
    }
}

/** 将注册文件、当前加载信息及用户设置合并为统一模型描述。 */
fun buildLocalModelInfo(
    stored: StoredModel,
    override: LocalModelOverride?,
    loadedSlot: SlotState?,
    localInferenceAvailable: Boolean,
    localModelsEnabled: Boolean,
    hardware: LocalHardwareSnapshot = LocalHardwareProfile.current(),
): ModelInfo {
    val slot = loadedSlot?.takeIf {
        it.isLoaded && (it.modelPath?.let { path -> path == stored.filePath } ?: (it.modelName == stored.fileName))
    }
    val detectedReasoning = slot?.localReasoning ?: LocalChatTemplateReasoningDetector.detect(
        chatTemplate = slot?.chatTemplate,
        architecture = stored.architecture.ifBlank { slot?.architecture.orEmpty() },
        modelName = "${stored.modelName} ${stored.fileName}",
    )
    val detectedType = when (stored.poolingType) {
        1, 2, 3 -> "embedding"
        4 -> "rerank"
        else -> when {
            override?.type == null && stored.poolingType == null &&
                (stored.fileName.contains("rerank", ignoreCase = true) ||
                    stored.modelName.contains("rerank", ignoreCase = true)) -> "rerank"
            detectedReasoning.support != null || detectedReasoning.thinksByDefault -> "reasoning"
            else -> "chat"
        }
    }
    val type = override?.type?.takeIf { it in setOf("chat", "reasoning", "embedding", "rerank") } ?: detectedType
    val workload = when (type) {
        "embedding" -> ModelWorkload.EMBEDDING
        "rerank" -> ModelWorkload.RERANK
        else -> ModelWorkload.GENERATIVE_TEXT
    }
    val isChat = workload == ModelWorkload.GENERATIVE_TEXT
    val chatSupport = if (isChat) SupportState.SUPPORTED else SupportState.UNSUPPORTED
    val hasVision = isChat && override?.mmprojFileName != LocalModelOverride.MMPROJ_DISABLED &&
        ((stored.hasVisionProjector && LocalModelStorage.isValidProjectorPath(stored.mmprojPath)) ||
            (slot?.supportsVision == true && LocalModelStorage.isValidProjectorPath(slot.mmprojPath)))
    val baseCapabilities = override?.capabilities ?: when (type) {
        "reasoning" -> listOf("chat", "reasoning", "toolcalling")
        "chat" -> listOf("chat", "toolcalling")
        else -> listOf(type)
    }
    val capabilities = baseCapabilities.filterNot { it.equals("vision", ignoreCase = true) } +
        if (hasVision) listOf("vision") else emptyList()
    val displayName = override?.displayName?.takeIf(String::isNotBlank)
        ?: stored.modelName.ifBlank { stored.fileName.substringBeforeLast('.') }
    val contextTokens = slot?.contextSize?.takeIf { it > 0 }
        ?: if (isChat) hardware.resolveContextSize(override?.contextLength, stored.contextLength)
        else (override?.contextLength ?: stored.contextLength).takeIf { it > 0 } ?: 2048
    val maxOutput = override?.maxOutputTokens?.takeIf { it >= 0 }
        ?: if (isChat) (contextTokens / 4).coerceIn(1024, 4096).coerceAtMost(contextTokens) else 0
    val quantization = stored.quantization.takeIf { it.isNotBlank() && it != "Unknown" }
        ?: slot?.quantization?.takeIf { it.isNotBlank() && it != "Unknown" }
    val description = listOfNotNull(
        slot?.modelSize?.takeIf(String::isNotBlank) ?: PlatformFormatters.formatFileSize(stored.sizeBytes),
        quantization,
    ).joinToString(" · ")
    return ModelInfo(
        name = displayName,
        id = stableModelId("local", stored.fileName),
        description = description,
        enabled = localInferenceAvailable && localModelsEnabled && (override?.enabled ?: true),
        type = type,
        contextLength = contextTokens,
        capabilities = capabilities,
        providerName = "本地推理",
        providerId = "local",
        remoteModelId = stored.fileName,
        maxOutputTokens = maxOutput,
        canonicalModelId = override?.catalogId,
        chatEndpointCompatible = chatSupport,
        reasoningConfig = override?.reasoningConfig,
        localReasoning = detectedReasoning.takeIf { isChat },
        providerMetadata = ModelMetadataOverride(
            displayName = displayName,
            workload = workload,
            capabilities = mapOf(
                ModelCapability.CHAT_ENDPOINT to chatSupport,
                ModelCapability.VISION_INPUT to if (hasVision) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
                ModelCapability.REASONING to if (isChat && "reasoning" in capabilities) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
                ModelCapability.TOOL_CALLING to if (isChat && "toolcalling" in capabilities) SupportState.SUPPORTED else SupportState.UNSUPPORTED,
            ),
            contextTokens = contextTokens,
            outputTokens = maxOutput,
        ),
    )
}
