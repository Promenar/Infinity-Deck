package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.data.manager.ModelSyncResult
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.builtInMediaModelIds
import com.promenar.infinity.data.proxy.BuiltInProxyUnavailableException
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.RemoteModelDescriptor
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCatalogUpdater
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.local.SessionHeaderPreferences
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ModelTimeoutSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 提供商设置与会话头编辑共享同一配置源。 */
class ProviderSettingsViewModel(
    private val pm: ProviderManager,
    private val sessionHeaderPreferences: SessionHeaderPreferences,
    private val catalogUpdater: () -> ModelCatalogUpdater,
    ownerScope: CoroutineScope? = null,
    requestRouter: () -> ProviderRequestRouter = { DefaultProviderRequestRouter(pm) },
    private val listLocalModels: suspend (ProviderConfig) -> List<RemoteModelDescriptor> = { emptyList() },
    remoteHeaderChanges: kotlinx.coroutines.flow.Flow<Long>? = null,
    backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val scope = ownerScope ?: viewModelScope

    private val modelTestCoordinator by lazy {
        ProviderModelTestCoordinator(
            router = requestRouter(),
            scope = scope,
            resolveModel = { id -> pm.providerModels.value.firstOrNull { it.id == id } },
            onProviderVerified = { pm.recordProviderConnectionTest(it, ProviderConnectionProbeResult.Success) },
        )
    }
    val modelTestStates get() = modelTestCoordinator.states

    fun testModel(modelId: String) = modelTestCoordinator.test(modelId)

    fun cancelModelTest(modelId: String) = modelTestCoordinator.cancel(modelId)

    val modelCatalogStatus get() = catalogUpdater().status

    fun refreshModelCatalog() {
        scope.launch { catalogUpdater().refresh(force = true) }
    }

    private val sessionHeaderRevision = MutableStateFlow(0L)
    private val sessionHeaderEdits = com.promenar.infinity.data.local.SessionHeaderModelEdits(sessionHeaderPreferences) { id ->
        pm.providerModels.value.any { it.id == id }
    }
    // 初始值直接沿用 pm.providerModels，逐模型会话头偏好读取切入后台调度器异步水合，避免构造期阻塞主线程。
    val providerModels: StateFlow<List<ModelInfo>> = kotlinx.coroutines.flow.combine(pm.providerModels, sessionHeaderRevision) { models, _ ->
        models.map { it.copy(sessionHeaderMode = sessionHeaderPreferences.model(it.id)) }
    }
        .flowOn(backgroundDispatcher)
        .stateIn(scope, kotlinx.coroutines.flow.SharingStarted.Eagerly, pm.providerModels.value)

    init {
        if (remoteHeaderChanges != null) scope.launch {
            remoteHeaderChanges.collect { sessionHeaderRevision.update { it + 1L } }
        }
    }

    fun getProviderSessionHeaders(providerId: String) = sessionHeaderPreferences.provider(providerId)

    suspend fun saveProviderSessionHeaders(providerId: String, enabled: Boolean, name: String) = withContext(Dispatchers.IO) {
        com.promenar.infinity.data.manager.ProviderConfigurationRevision.publishMutation {
            sessionHeaderPreferences.saveProvider(providerId, enabled, name)
        }
    }

    val providers: StateFlow<List<ProviderListItem>> = pm.providers
    val unsupportedProviders: StateFlow<List<UnsupportedProviderListItem>> = pm.unsupportedProviders
    /** 各提供商最近一次连接测试与模型同步记录（本机状态，不进备份）。 */
    val providerStatuses: StateFlow<Map<String, com.promenar.infinity.data.local.ProviderStatus>> = pm.providerStatuses

    fun recordProviderConnectionTest(
        providerId: String,
        result: com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult,
    ) = pm.recordProviderConnectionTest(providerId, result)

    /** 连接参数改动后未重新测试即保存时，清掉已过期的连接记录。 */
    fun clearProviderConnectionTest(providerId: String) = pm.clearProviderConnectionTest(providerId)

    val currentModelSummary: StateFlow<String> = pm.currentModelSummary

    val summaryModelId: StateFlow<String> = pm.summaryModelId
    val modelTimeouts: StateFlow<ModelTimeoutSettings> = pm.modelTimeouts
    fun setModelTimeout(kind: ModelTimeoutKind, seconds: Int) = pm.setModelTimeout(kind, seconds)
    val imageModelId: StateFlow<String> = pm.imageModelId
    val videoModelId: StateFlow<String> = pm.videoModelId
    val speechModelId: StateFlow<String> = pm.speechModelId
    val musicModelId: StateFlow<String> = pm.musicModelId
    val embeddingModelId: StateFlow<String> = pm.embeddingModelId
    val rerankModelId: StateFlow<String> = pm.rerankModelId

    fun getProviderConfig(providerId: String): ProviderConfig? {
        return pm.getProviderConfig(providerId)
    }

    suspend fun getProviderSummary(providerId: String) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            pm.getProviderSummary(providerId)
        }

    suspend fun getUnsupportedProviderSummary(providerId: String) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            pm.getUnsupportedProviderSummary(providerId)
        }

    suspend fun revealProviderCredential(providerId: String, vertex: Boolean): CharArray? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            pm.revealCredential(providerId, vertex)
        }

    fun deleteProvider(providerId: String) {
        val ids = pm.providerModels.value.filter { it.providerId == providerId }.map { it.id }
        sessionHeaderEdits.remove(ids) { pm.deleteProvider(providerId) }
        sessionHeaderPreferences.removeProvider(providerId)
        sessionHeaderRevision.update { it + 1 }
    }

    fun updateExtraProvider(
        id: String, item: ProviderListItem, credentials: CredentialUpdate = CredentialUpdate.Preserve,
    ) {
        pm.updateExtraProvider(id, item, credentials)
    }

    fun addProvider(item: ProviderListItem, credentials: CredentialUpdate = CredentialUpdate.Preserve) {
        pm.addProvider(item, credentials)
    }

    fun updateMainProvider(
        protocolType: ProtocolType,
        baseUrl: String,
        credentials: CredentialUpdate,
        model: String,
        name: String? = null,
        useBuiltInProxy: Boolean? = null,
    ) = pm.updateMainProvider(protocolType, baseUrl, credentials, model, name, useBuiltInProxy)

    fun updateModel(updatedModel: ModelInfo) {
        pm.replaceModelFromInternalFlow(updatedModel)
    }

    fun updateUserModel(updatedModel: ModelInfo) {
        sessionHeaderEdits.update(updatedModel.id, updatedModel.sessionHeaderMode) {
            pm.applyUserModelUpdate(updatedModel)
        }
        sessionHeaderRevision.update { it + 1 }
    }

    val mediaChannelOrders get() = pm.mediaChannelOrders.orders

    fun setMediaChannelOrder(group: com.promenar.infinity.domain.mediagen.MediaGroup, channelIds: List<String>) =
        scope.launch(Dispatchers.IO) { pm.mediaChannelOrders.reorder(group, channelIds) }

    fun setMediaModelSettings(modelId: String, settings: com.promenar.infinity.data.model.MediaModelSettings?) =
        pm.setMediaModelSettings(modelId, settings)

    fun setCustomModelPricing(modelId: String, pricing: com.promenar.infinity.data.model.ModelPricing?) =
        pm.setCustomModelPricing(modelId, pricing)

    fun setMediaCharacterReferences(modelId: String, mode: com.promenar.infinity.domain.mediagen.CharacterReferenceMode, order: List<String>) {
        val model = pm.providerModels.value.firstOrNull { it.id == modelId } ?: error("模型不存在")
        val settings = model.effectiveMediaSettings()
            ?: error("模型未配置媒体生成能力")
        pm.setMediaModelSettings(modelId, settings.withCharacterReferences(mode, order))
    }

    fun toggleModel(id: String) = pm.toggleModel(id)

    fun disableAllModels(providerId: String) = pm.disableAllModels(providerId)

    fun deleteAllModels(providerId: String) {
        val ids = pm.providerModels.value.filter { it.providerId == providerId }.map { it.id }
        sessionHeaderEdits.remove(ids) { pm.deleteAllModels(providerId) }
        sessionHeaderRevision.update { it + 1 }
    }

    fun addCustomModel(providerId: String, id: String, name: String): Boolean =
        pm.addCustomModel(providerId, id, name)

    fun previewModelCatalogMatch(providerId: String, remoteModelId: String) =
        pm.previewModelCatalogMatch(providerId, remoteModelId)

    fun deleteModel(id: String) {
        sessionHeaderEdits.remove(listOf(id)) { pm.deleteModel(id) }
        sessionHeaderRevision.update { it + 1 }
    }

    fun setPresetModel(type: String, modelId: String) = pm.setPresetModel(type, modelId)


    suspend fun syncProviderModels(providerId: String): ProviderModelSyncOutcome = withContext(Dispatchers.IO) {
        val config = pm.getProviderConfig(providerId) ?: return@withContext ProviderModelSyncOutcome.ProviderNotFound
        val providerName = pm.providers.value.firstOrNull { it.id == providerId }?.name.orEmpty()
        val remote = try {
            if (config.protocolType == ProtocolType.Local) listLocalModels(config) else {
                LlmProvider.builder()
                    .protocolType(config.protocolType)
                    .baseUrl(config.baseUrl)
                    .apiKey(config.apiKey)
                    .model(config.model)
                    .serviceAccountJson(config.vertexServiceAccountJson)
                    .projectId("")
                    .location(VERTEX_DEFAULT_LOCATION)
                    .useBuiltInProxy(config.useBuiltInProxy, providerId)
                    .build().listModelDescriptors()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (unavailable: BuiltInProxyUnavailableException) {
            throw unavailable
        } catch (_: Exception) {
            emptyList()
        }
        currentCoroutineContext().ensureActive()

        val builtIn = builtInMediaModelIds(config.baseUrl)
        val fallback = if (remote.isEmpty() && builtIn.isEmpty()) getFallbackModelIds(config.protocolType) else emptyList()
        val models = (remote + (builtIn + fallback).map { RemoteModelDescriptor(it) }).distinctBy { it.id }
        if (models.isEmpty()) return@withContext ProviderModelSyncOutcome.NoModels

        var added = 0
        var updated = 0
        for (descriptor in models) {
            when (pm.syncModelMetadata(providerId, providerName, descriptor)) {
                ModelSyncResult.ADDED -> added++
                ModelSyncResult.UPDATED -> updated++
                ModelSyncResult.UNCHANGED -> Unit
            }
        }
        // 只有远端返回模型列表才更新连接与同步回执。
        if (remote.isNotEmpty()) {
            pm.recordProviderModelSync(providerId)
            pm.recordProviderConnectionTest(providerId, ProviderConnectionProbeResult.Success)
        }
        ProviderModelSyncOutcome.Synced(added, updated, usedFallback = remote.isEmpty())
    }

    /**
     * 当远程 API 不可用时，从 ModelSpecs 数据库匹配已知模型 ID。
     * 按协议类型的关键词匹配 ModelSpec 条目。
     */
    private fun getFallbackModelIds(protocolType: com.promenar.infinity.data.remote.protocol.ProtocolType): List<String> {
        val keywords = when (protocolType) {
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Anthropic_Messages -> listOf("claude")
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Google_VertexAI,
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Google_Gemini,
            -> listOf("gemini")
            is com.promenar.infinity.data.remote.protocol.ProtocolType.DeepSeek -> listOf("deepseek")
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Mistral_Chat -> listOf("mistral")
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Cohere_Chat,
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Yi_ZeroOne,
            -> return emptyList()
            is com.promenar.infinity.data.remote.protocol.ProtocolType.OpenAI_ChatCompletions -> listOf("gpt", "o1", "o3", "o4")
            is com.promenar.infinity.data.remote.protocol.ProtocolType.Local -> return emptyList()
            else -> return emptyList()
        }
        // 扫描 MODEL_SPECS，匹配 StringPattern 包含任一关键词的条目
        return com.promenar.infinity.data.model.MODEL_SPECS
            .filter { spec ->
                keywords.any { kw -> spec.pattern.matches(kw) }
            }
            .mapNotNull { spec ->
                when (val p = spec.pattern) {
                    is com.promenar.infinity.data.model.ModelPattern.StringPattern -> p.value
                    else -> null
                }
            }
            .distinct()
    }
}

sealed interface ProviderModelSyncOutcome {
    data object ProviderNotFound : ProviderModelSyncOutcome
    data object NoModels : ProviderModelSyncOutcome
    data class Synced(val added: Int, val updated: Int, val usedFallback: Boolean) : ProviderModelSyncOutcome
}

/**
 * `listModels` 只有模型 ID，不能据此证明未知模型具备聊天能力。
 * 已知规格优先；明显的专用模型按名称保守分类；其余保持 unknown，
 * 交由首次引导对具体模型执行最小聊天探测，避免无证据误放行。
 */
internal fun classifyFetchedModelType(
    remoteModelId: String,
    knownType: String?,
): String {
    knownType?.lowercase()?.let { return it }
    val normalized = remoteModelId.lowercase()
    return when {
        Regex("(?:^|[-_/.])(embed(?:ding)?|bge-m3)(?:$|[-_/.])").containsMatchIn(normalized) -> "embedding"
        Regex("(?:^|[-_/.])(rerank(?:er)?|bge-reranker)(?:$|[-_/.])").containsMatchIn(normalized) -> "rerank"
        Regex("(?:^|[-_/.])(image|dall-e|flux|stable-diffusion)(?:$|[-_/.])").containsMatchIn(normalized) -> "image"
        Regex("(?:^|[-_/.])(video|seedance|hailuo|minimax-h3|s2v-01|veo|sora|kling)(?:$|[-_/.])").containsMatchIn(normalized) -> "video"
        Regex("(?:^|[-_/.])(live|realtime|native-audio)(?:$|[-_/.])").containsMatchIn(normalized) -> "realtime"
        Regex("(?:^|[-_/.])(lyria|music|suno|udio)(?:$|[-_/.])").containsMatchIn(normalized) -> "music"
        Regex("(?:^|[-_/.])(audio|speech|tts|whisper)(?:$|[-_/.])").containsMatchIn(normalized) -> "speech"
        else -> "unknown"
    }
}
