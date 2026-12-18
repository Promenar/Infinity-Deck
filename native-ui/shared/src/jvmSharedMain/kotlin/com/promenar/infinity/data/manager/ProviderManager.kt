package com.promenar.infinity.data.manager

import com.promenar.infinity.data.local.ProviderStatus
import com.promenar.infinity.data.local.ProviderStatusStore
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.ProviderSummary
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderSummary
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.CUSTOM_MODEL_PRICING_OVERRIDES_KEY
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.model.isUnknownModelType
import com.promenar.infinity.data.model.USER_EDITABLE_MODEL_FIELDS
import com.promenar.infinity.data.model.mergeResolvedMetadata
import com.promenar.infinity.data.model.migrateLegacyMetadata
import com.promenar.infinity.data.model.toModelInfo
import com.promenar.infinity.data.model.toLegacyType
import com.promenar.infinity.data.model.withRecordedUserEdits
import com.promenar.infinity.data.model.withReasoningEdit
import com.promenar.infinity.data.model.params.decodeModelReasoningConfig
import com.promenar.infinity.data.model.params.decodeProviderReasoningMetadata
import com.promenar.infinity.data.model.params.encodeModelReasoningConfig
import com.promenar.infinity.data.model.params.encodeProviderReasoningMetadata
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.model.catalog.MetadataSource
import com.promenar.infinity.data.model.catalog.ModelCapability
import com.promenar.infinity.data.model.catalog.ModelMetadataOverride
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.data.model.catalog.parseModelPricing
import com.promenar.infinity.data.remote.protocol.RemoteModelDescriptor
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.stableModelId
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ModelTimeoutPreferenceStore
import com.promenar.infinity.data.remote.ModelRequestTimeouts
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.legacyPreferences
import com.promenar.infinity.platform.legacySecrets
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.util.Collections

enum class ModelSyncResult {
    ADDED,
    UPDATED,
    UNCHANGED,
}

/**
 * 统一提供商与模型管理单例 — 全站唯一数据源。
 *
 * 替代原先散落在 SettingsViewModel 和 InfinityApplication 中的提供商
 * CRUD、模型持久化、预设模型管理逻辑。
 */
class ProviderManager private constructor(
    private val stores: KeyValueStoreFactory,
    private val secretStore: SecretStore,
    private val beforeModelMetadataTransform: () -> Unit = {},
    private val beforeModelPersistenceLock: () -> Unit = {},
    private val beforeModelPersistenceApply: (List<ModelInfo>) -> Unit = {},
    private val afterProviderConfigurationWriteStarted: () -> Unit = {},
    private val providerStatusStore: ProviderStatusStore = ProviderStatusStore(stores.open("infinity_provider_status")),
    observationDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val catalogResolver: () -> com.promenar.infinity.data.model.catalog.ModelMetadataResolver = { ModelCatalogRuntime.resolver },
) : AutoCloseable {
    private val observationScope = CoroutineScope(SupervisorJob() + observationDispatcher)
    private val suppressedProviderModelsKey = "suppressed_provider_models"
    // 与既有 @Synchronized 提供商访问共用监视器，模型变更与整表写回采用同一顺序。
    private val modelPersistenceLock = this
    private var projectingRemoteConfiguration = false
    private val mediaPresetKeys = setOf(
        "preset_image_model", "preset_video_model", "preset_speech_model", "preset_music_model", "preset_audio_model",
    )

    // ── SharedPreferences ────────────────────────────────────────────
    private val providerPrefs: KeyValueStore =
        stores.open("infinity_provider")
    private val settingsPrefs: KeyValueStore =
        stores.open("infinity_settings")

    val mediaChannelOrders: com.promenar.infinity.data.mediagen.registry.MediaChannelOrderStore

    private val modelTimeoutStore = ModelTimeoutPreferenceStore(settingsPrefs)
    val modelTimeouts = modelTimeoutStore.settings

    fun setModelTimeout(kind: ModelTimeoutKind, seconds: Int) = synchronized(modelPersistenceLock) {
        modelTimeoutStore.set(kind, seconds)
    }

    val providerStatuses: StateFlow<Map<String, ProviderStatus>> = providerStatusStore.statuses

    fun recordProviderConnectionTest(providerId: String, result: ProviderConnectionProbeResult) =
        providerStatusStore.recordConnectionTest(providerId, result)

    fun recordProviderModelSync(providerId: String) = providerStatusStore.recordModelSync(providerId)

    fun clearProviderConnectionTest(providerId: String) = providerStatusStore.clearConnectionTest(providerId)

    // ── StateFlow: 提供商列表 ────────────────────────────────────────
    private val _providers = MutableStateFlow<List<ProviderListItem>>(emptyList())
    val providers: StateFlow<List<ProviderListItem>> = _providers.asStateFlow()

    private val _unsupportedProviders = MutableStateFlow<List<UnsupportedProviderListItem>>(emptyList())
    val unsupportedProviders: StateFlow<List<UnsupportedProviderListItem>> =
        _unsupportedProviders.asStateFlow()

    private val _configurationChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val configurationChanges: SharedFlow<Unit> = _configurationChanges

    // ── StateFlow: 模型列表 ──────────────────────────────────────────
    private val _providerModels = MutableStateFlow<List<ModelInfo>>(emptyList())
    val providerModels: StateFlow<List<ModelInfo>> = _providerModels.asStateFlow()

    // ── StateFlow: 预设默认模型 ──────────────────────────────────────
    private val _summaryModelId = MutableStateFlow("")
    val summaryModelId: StateFlow<String> = _summaryModelId.asStateFlow()

    private val _imageModelId = MutableStateFlow("")
    val imageModelId: StateFlow<String> = _imageModelId.asStateFlow()

    private val _videoModelId = MutableStateFlow("")
    val videoModelId: StateFlow<String> = _videoModelId.asStateFlow()

    private val _speechModelId = MutableStateFlow("")
    val speechModelId: StateFlow<String> = _speechModelId.asStateFlow()

    private val _musicModelId = MutableStateFlow("")
    val musicModelId: StateFlow<String> = _musicModelId.asStateFlow()

    private val _embeddingModelId = MutableStateFlow("")
    val embeddingModelId: StateFlow<String> = _embeddingModelId.asStateFlow()

    private val _rerankModelId = MutableStateFlow("")
    val rerankModelId: StateFlow<String> = _rerankModelId.asStateFlow()

    // ── StateFlow: 当前模型摘要 ──────────────────────────────────────
    private val _currentModelSummary = MutableStateFlow("")
    val currentModelSummary: StateFlow<String> = _currentModelSummary.asStateFlow()

    private fun handleSettingsChange(key: String?) {
        if (key != null && key !in mediaPresetKeys) return
        synchronized(modelPersistenceLock) {
            if (!projectingRemoteConfiguration) loadPresetModels(persistMigration = false)
        }
    }

    // ── 初始化 ───────────────────────────────────────────────────────
    init {
        migrateLegacySecrets()
        loadProviders()
        loadModels()
        _providers.value.forEach { provider ->
            ensureConfiguredModel(provider.id, provider.name, provider.model)
        }
        loadPresetModels()
        mediaChannelOrders = com.promenar.infinity.data.mediagen.registry.MediaChannelOrderStore(settingsPrefs, observationScope)
        observationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            settingsPrefs.observeKeys().collect(::handleSettingsChange)
        }
    }

    override fun close() {
        observationScope.cancel()
    }

    private fun publishProviderMutation(write: () -> Unit) =
        ProviderConfigurationRevision.publishMutation(afterProviderConfigurationWriteStarted) {
            synchronized(modelPersistenceLock, write)
        }

    private fun <T> mutateModels(write: () -> T): T {
        beforeModelPersistenceLock()
        return synchronized(modelPersistenceLock, write)
    }

    // ── 主提供商配置读写 ─────────────────────────────────────────────

    /**
     * 写入主提供商配置（SharedPreferences "infinity_provider"）。
     */
    fun updateMainProvider(
        protocolType: ProtocolType,
        baseUrl: String,
        credentialUpdate: CredentialUpdate,
        model: String,
        name: String? = null,
        useBuiltInProxy: Boolean? = null,
    ) {
        publishProviderMutation {
            val existingName = providerPrefs.getString("protocol_id", null)
            val existingType = readMainProtocol()
            require(existingName == null || existingType != null || credentialUpdate !is CredentialUpdate.Preserve) {
                "未知历史协议必须明确替换或清除凭证"
            }
            validateCredentialTransition(existingType, protocolType, credentialUpdate)
            providerPrefs.edit()
                .putString("protocol_id", protocolType.persistedId)
                .putString("protocol_id_name", protocolType.legacyDisplayName)
                .putString("base_url", baseUrl)
                .putString("model", model)
                .apply {
                    // 旧调用方省略代理选项时保留现有配置。
                    if (useBuiltInProxy != null) putBoolean("use_built_in_proxy", useBuiltInProxy)
                }
                .apply()
            applyCredentialUpdate("default", protocolType, credentialUpdate)
            if (name != null) {
                providerPrefs.edit().putString("provider_name", name).apply()
            }
            // 重建提供商列表
            loadProviders()
            clearProviderModelSuppression("default")
            ensureConfiguredModel("default", name ?: protocolType.legacyDisplayName, model)
        }
    }

    /**
     * 读取主提供商完整配置。兼容旧 ProtocolId 枚举名。
     */
    @Synchronized
    fun getMainProviderConfig(): ProviderConfig? {
        val protocolType = readMainProtocol() ?: return null
        return ProviderConfig(
            protocolType = protocolType,
            baseUrl = providerPrefs.getString("base_url", "") ?: "",
            apiKey = readSecret(SecretCatalog.providerApiKey("default")),
            model = providerPrefs.getString("model", "") ?: "",
            name = providerPrefs.getString("provider_name", null),
            vertexServiceAccountJson = readSecret(SecretCatalog.vertexServiceAccount("default")),
            useBuiltInProxy = providerPrefs.getBoolean("use_built_in_proxy", false),
        )
    }

    fun getMainConfiguredModelId(): String? = getMainProviderConfig()
        ?.model
        ?.takeIf { it.isNotBlank() }
        ?.let { stableModelId("default", it) }

    fun getRemoteModelId(modelId: String): String? = _providerModels.value
        .firstOrNull { it.id == modelId }
        ?.remoteModelId

    // ── 提供商查询 ──────────────────────────────────────────────────

    /**
     * 根据模型 ID 反向查找其所属提供商的完整配置。
     *
     * 查找策略：
     * 1. 在模型列表中按 ID 匹配
     * 2. 使用模型的 providerId 精确查找
     * 3. providerId 缺失时失败，不按显示名称猜测归属
     */
    fun getProviderConfigByModelId(modelId: String): ProviderConfig? {
        val model = _providerModels.value.find { it.id == modelId }
        if (model == null) {
            InfinityLogger.log("[ProviderManager] 模型未找到: modelId=$modelId, 已加载模型IDs=${_providerModels.value.map { it.id }}")
            return null
        }
        val pid = model.providerId
        if (pid == null) {
            InfinityLogger.log("[ProviderManager] providerId 无法解析: modelId=$modelId providerName=${model.providerName}, 已加载提供商=${_providers.value.map { "${it.id}->${it.name}" }}")
            return null
        }
        val config = getProviderConfig(pid)
        if (config == null) {
            InfinityLogger.log("[ProviderManager] 提供商配置未找到: modelId=$modelId pid=$pid")
        } else if (config.baseUrl.isBlank()) {
            InfinityLogger.log("[ProviderManager] baseUrl 为空: modelId=$modelId pid=$pid protocolType=${config.protocolType.persistedId}")
        }
        return config
    }

    /**
     * 根据 providerId 获取完整配置。
     * - "default" → 主提供商配置
     * - "extra_N" → 额外提供商配置（新格式按索引，也支持按真实 ID 查找）
     */
    @Synchronized
    fun getProviderConfig(providerId: String): ProviderConfig? {
        if (providerId == "default") return getMainProviderConfig()
        val count = settingsPrefs.getInt("extra_providers_count", 0)
        for (i in 0 until count) {
            val prefix = "extra_provider_$i"
            val resolvedId = resolveExtraProviderId(i)
            if (resolvedId == providerId) {
                return ProviderConfig(
                    protocolType = readExtraProtocol(prefix) ?: return null,
                    baseUrl = settingsPrefs.getString("${prefix}_base_url", "") ?: "",
                    apiKey = readSecret(SecretCatalog.providerApiKey(resolvedId)),
                    model = settingsPrefs.getString("${prefix}_model", "") ?: "",
                    name = settingsPrefs.getString("${prefix}_name", null),
                    vertexServiceAccountJson = readSecret(
                        SecretCatalog.vertexServiceAccount(resolvedId)
                    ),
                    useBuiltInProxy = settingsPrefs.getBoolean("${prefix}_use_built_in_proxy", false),
                )
            }
        }
        return null
    }

    /** 保密输入直接写入加密存储，调用方负责清零字节数组。 */
    @Synchronized
    fun replaceApiKey(providerId: String, value: ByteArray) {
        val summary = getProviderSummary(providerId) ?: throw IllegalArgumentException("服务商不存在")
        require(summary.protocolType !is ProtocolType.Google_VertexAI) { "该服务商不使用 API Key" }
        require(value.isNotEmpty()) { "API Key 不能为空" }
        secretStore.put(SecretCatalog.providerApiKey(providerId), value)
        _configurationChanges.tryEmit(Unit)
        loadProviders()
    }

    /** 仅供当前可见配置页临时显示；调用方取得数组所有权并负责及时清零。 */
    fun revealCredential(providerId: String, vertex: Boolean): CharArray? {
        val id = if (vertex) {
            SecretCatalog.vertexServiceAccount(providerId)
        } else {
            SecretCatalog.providerApiKey(providerId)
        }
        val bytes = secretStore.get(id) ?: return null
        return try {
            bytes.toString(Charsets.UTF_8).toCharArray()
        } finally {
            bytes.fill(0)
        }
    }

    // ── 提供商列表 ───────────────────────────────────────────────────

    @Synchronized
    fun loadProviders() {
        val items = mutableListOf<ProviderListItem>()
        val unsupportedItems = mutableListOf<UnsupportedProviderListItem>()
        val config = getMainProviderConfig()
        _currentModelSummary.value = _summaryModelId.value.ifBlank { config?.model.orEmpty() }
        if (config != null) {
            items.add(
                ProviderListItem(
                    id = "default",
                    name = config.name ?: config.protocolType.legacyDisplayName,
                    baseUrl = config.baseUrl,
                    model = config.model,
                    protocolType = config.protocolType,
                    hasApiKey = config.apiKey.isNotBlank(),
                    hasVertexCredentials = config.vertexServiceAccountJson.isNotBlank(),
                    useBuiltInProxy = config.useBuiltInProxy,
                )
            )
        } else {
            getUnsupportedProviderSummary("default")?.let { unsupported ->
                unsupportedItems += UnsupportedProviderListItem(
                    id = unsupported.id,
                    name = unsupported.name,
                    rawProtocolId = unsupported.rawProtocolId,
                    enabled = true,
                    hasApiKey = unsupported.hasApiKey,
                    hasVertexCredentials = unsupported.hasVertexCredentials,
                )
            }
        }
        val count = settingsPrefs.getInt("extra_providers_count", 0)
        for (i in 0 until count) {
            val prefix = "extra_provider_$i"
            val realId = resolveExtraProviderId(i)
            val name = settingsPrefs.getString("${prefix}_name", null) ?: realId
            val protoName = settingsPrefs.getString("${prefix}_protocol", null)
                ?: settingsPrefs.getString("${prefix}_type", null) ?: ""
            val protocolType = readExtraProtocol(prefix)
            if (protocolType == null) {
                unsupportedItems += UnsupportedProviderListItem(
                    id = realId,
                    name = name,
                    rawProtocolId = protoName,
                    enabled = settingsPrefs.getBoolean("${prefix}_enabled", true),
                    hasApiKey = secretStore.contains(SecretCatalog.providerApiKey(realId)),
                    hasVertexCredentials = secretStore.contains(
                        SecretCatalog.vertexServiceAccount(realId),
                    ),
                )
                continue
            }
            items.add(
                ProviderListItem(
                    id = realId,
                    name = name,
                    baseUrl = settingsPrefs.getString("${prefix}_base_url", "") ?: "",
                    model = settingsPrefs.getString("${prefix}_model", "") ?: "",
                    protocolType = protocolType,
                    hasApiKey = secretStore.contains(SecretCatalog.providerApiKey(realId)),
                    hasVertexCredentials = secretStore.contains(SecretCatalog.vertexServiceAccount(realId)),
                    enabled = settingsPrefs.getBoolean("${prefix}_enabled", true),
                    useBuiltInProxy = settingsPrefs.getBoolean("${prefix}_use_built_in_proxy", false),
                )
            )
        }
        _providers.value = items
        _unsupportedProviders.value = unsupportedItems
        providerStatusStore.retainOnly(
            items.mapTo(mutableSetOf()) { it.id } + unsupportedItems.map { it.id },
        )
    }

    fun addProvider(
        item: ProviderListItem,
        credentialUpdate: CredentialUpdate = CredentialUpdate.Preserve,
    ) {
        publishProviderMutation {
            require(
                item.id != "default" &&
                    getProviderConfig(item.id) == null &&
                    !isPersistedProtocolUnsupported(item.id) &&
                    _providers.value.none { it.id == item.id }
            ) {
                "Provider ID 已存在: ${item.id}"
            }
            applyCredentialUpdate(item.id, item.protocolType, credentialUpdate)
            _providers.update { it + item }
            persistExtraProviders()
            loadProviders()
            clearProviderModelSuppression(item.id)
            ensureConfiguredModel(item.id, item.name, item.model)
            _configurationChanges.tryEmit(Unit)
        }
    }

    fun updateExtraProvider(
        id: String,
        item: ProviderListItem,
        credentialUpdate: CredentialUpdate = CredentialUpdate.Preserve,
    ) {
        publishProviderMutation {
            val existingType = getProviderConfig(id)?.protocolType
            require(existingType != null || !isPersistedProtocolUnsupported(id) || credentialUpdate !is CredentialUpdate.Preserve) {
                "未知历史协议必须明确替换或清除凭证"
            }
            validateCredentialTransition(existingType, item.protocolType, credentialUpdate)
            if (id != item.id) {
                moveSecret(SecretCatalog.providerApiKey(id), SecretCatalog.providerApiKey(item.id))
                moveSecret(SecretCatalog.vertexServiceAccount(id), SecretCatalog.vertexServiceAccount(item.id))
            }
            applyCredentialUpdate(item.id, item.protocolType, credentialUpdate)
            _providers.update { list ->
                val updated = list.map { if (it.id == id) item else it }
                if (updated.any { it.id == item.id }) updated else updated + item
            }
            persistExtraProviders(replacedUnsupportedProviderIds = setOf(id, item.id))
            loadProviders()
            clearProviderModelSuppression(item.id)
            ensureConfiguredModel(item.id, item.name, item.model)
            _configurationChanges.tryEmit(Unit)
        }
    }

    fun deleteProvider(providerId: String) {
        publishProviderMutation {
            if (providerId == "default") {
                // 主槽位与独立的 Embedding 配置共用偏好文件，只清理该提供商的键。
                providerPrefs.edit()
                    .remove("protocol_id")
                    .remove("protocol_id_name")
                    .remove("base_url")
                    .remove("model")
                    .remove("provider_name")
                    .remove("use_built_in_proxy")
                    .apply()
            }
            val removedModelIds = _providerModels.value
                .filter { model ->
                    model.providerId == providerId ||
                        (model.providerId == null && model.id.startsWith("$providerId::"))
                }
                .mapTo(mutableSetOf()) { model -> model.id }
            secretStore.remove(SecretCatalog.providerApiKey(providerId))
            secretStore.remove(SecretCatalog.vertexServiceAccount(providerId))
            providerStatusStore.remove(providerId)
            _providers.update { it.filter { p -> p.id != providerId } }
            _unsupportedProviders.update { it.filter { p -> p.id != providerId } }
            if (removedModelIds.isNotEmpty()) {
                persistModels(removedModelIds)
                clearPresetReferences(removedModelIds)
            }
            persistExtraProviders(replacedUnsupportedProviderIds = setOf(providerId))
            loadProviders()
            clearProviderModelSuppression(providerId)
            _configurationChanges.tryEmit(Unit)
        }
    }

    private fun clearPresetReferences(removedModelIds: Set<String>) {
        if (_summaryModelId.value in removedModelIds) setPresetModel("summary", "")
        if (_imageModelId.value in removedModelIds) setPresetModel("image", "")
        if (_videoModelId.value in removedModelIds) setPresetModel("video", "")
        if (_speechModelId.value in removedModelIds) setPresetModel("speech", "")
        if (_musicModelId.value in removedModelIds) setPresetModel("music", "")
        if (_embeddingModelId.value in removedModelIds) setPresetModel("embedding", "")
        if (_rerankModelId.value in removedModelIds) setPresetModel("rerank", "")
        if (settingsPrefs.getString("default_model", null) in removedModelIds) {
            settingsPrefs.edit().remove("default_model").apply()
        }
    }

    private fun clearProviderModelSuppression(providerId: String) {
        val suppressed = settingsPrefs.getStringSet(suppressedProviderModelsKey, emptySet()).orEmpty()
        if (providerId in suppressed) {
            settingsPrefs.edit()
                .putStringSet(suppressedProviderModelsKey, suppressed - providerId)
                .apply()
        }
    }

    private fun persistExtraProviders(
        replacedUnsupportedProviderIds: Set<String> = emptySet(),
    ) {
        val oldCount = settingsPrefs.getInt("extra_providers_count", 0)
        val known = _providers.value.filter { it.id != "default" }.map { item ->
            PersistedExtraProvider(
                id = item.id,
                name = item.name,
                protocolName = item.protocolType.persistedId,
                baseUrl = item.baseUrl,
                model = item.model,
                enabled = item.enabled,
                useBuiltInProxy = item.useBuiltInProxy,
            )
        }
        val knownIds = known.mapTo(mutableSetOf()) { it.id }
        val unsupported = readUnsupportedExtraProviders().filter {
            it.id !in knownIds && it.id !in replacedUnsupportedProviderIds
        }
        val extras = known + unsupported
        val editor = settingsPrefs.edit()
        for (index in 0 until oldCount) {
            val prefix = "extra_provider_$index"
            editor
                .remove("${prefix}_id")
                .remove("${prefix}_name")
                .remove("${prefix}_protocol")
                .remove("${prefix}_type")
                .remove("${prefix}_base_url")
                .remove("${prefix}_model")
                .remove("${prefix}_enabled")
                .remove("${prefix}_use_built_in_proxy")
        }
        editor
            .putInt("extra_providers_count", extras.size)
            .putString("extra_providers_ids", extras.joinToString(",") { it.id })
        extras.forEachIndexed { index, item ->
            val prefix = "extra_provider_$index"
            editor
                .putString("${prefix}_name", item.name)
                .putString("${prefix}_protocol", item.protocolName)
                .putString("${prefix}_base_url", item.baseUrl)
                .putString("${prefix}_model", item.model)
                .putString("${prefix}_id", item.id)
                .putBoolean("${prefix}_enabled", item.enabled)
                .putBoolean("${prefix}_use_built_in_proxy", item.useBuiltInProxy)
        }
        editor.apply()
    }

    private fun readUnsupportedExtraProviders(): List<PersistedExtraProvider> {
        val count = settingsPrefs.getInt("extra_providers_count", 0)
        return (0 until count).mapNotNull { index ->
            val prefix = "extra_provider_$index"
            val protocolName = settingsPrefs.getString("${prefix}_protocol", null)
                ?: settingsPrefs.getString("${prefix}_type", null)
                ?: return@mapNotNull null
            if (readExtraProtocol(prefix) != null) return@mapNotNull null
            PersistedExtraProvider(
                id = resolveExtraProviderId(index),
                name = settingsPrefs.getString("${prefix}_name", null) ?: return@mapNotNull null,
                protocolName = protocolName,
                baseUrl = settingsPrefs.getString("${prefix}_base_url", "").orEmpty(),
                model = settingsPrefs.getString("${prefix}_model", "").orEmpty(),
                enabled = settingsPrefs.getBoolean("${prefix}_enabled", true),
                useBuiltInProxy = settingsPrefs.getBoolean("${prefix}_use_built_in_proxy", false),
            )
        }
    }

    private data class PersistedExtraProvider(
        val id: String,
        val name: String,
        val protocolName: String,
        val baseUrl: String,
        val model: String,
        val enabled: Boolean,
        val useBuiltInProxy: Boolean,
    )

    @Synchronized
    fun getProviderSummary(providerId: String): ProviderSummary? {
        val protocolType: ProtocolType
        val baseUrl: String
        val model: String
        val name: String?
        val useBuiltInProxy: Boolean
        if (providerId == "default") {
            protocolType = readMainProtocol() ?: return null
            baseUrl = providerPrefs.getString("base_url", "").orEmpty()
            model = providerPrefs.getString("model", "").orEmpty()
            name = providerPrefs.getString("provider_name", null)
            useBuiltInProxy = providerPrefs.getBoolean("use_built_in_proxy", false)
        } else {
            val count = settingsPrefs.getInt("extra_providers_count", 0)
            val index = (0 until count).firstOrNull { resolveExtraProviderId(it) == providerId } ?: return null
            val prefix = "extra_provider_$index"
            protocolType = readExtraProtocol(prefix) ?: return null
            baseUrl = settingsPrefs.getString("${prefix}_base_url", "").orEmpty()
            model = settingsPrefs.getString("${prefix}_model", "").orEmpty()
            name = settingsPrefs.getString("${prefix}_name", null)
            useBuiltInProxy = settingsPrefs.getBoolean("${prefix}_use_built_in_proxy", false)
        }
        return ProviderSummary(
            id = providerId,
            name = name ?: protocolType.legacyDisplayName,
            protocolType = protocolType,
            baseUrl = baseUrl,
            model = model,
            hasApiKey = secretStore.contains(SecretCatalog.providerApiKey(providerId)),
            hasVertexCredentials = secretStore.contains(SecretCatalog.vertexServiceAccount(providerId)),
            useBuiltInProxy = useBuiltInProxy,
        )
    }

    @Synchronized
    fun getUnsupportedProviderSummary(providerId: String): UnsupportedProviderSummary? {
        val rawProtocolId: String
        val baseUrl: String
        val model: String
        val name: String
        if (providerId == "default") {
            rawProtocolId = providerPrefs.getString("protocol_id", null) ?: return null
            if (readMainProtocol() != null) return null
            baseUrl = providerPrefs.getString("base_url", "").orEmpty()
            model = providerPrefs.getString("model", "").orEmpty()
            name = providerPrefs.getString("provider_name", null) ?: rawProtocolId
        } else {
            val count = settingsPrefs.getInt("extra_providers_count", 0)
            val index = (0 until count).firstOrNull { resolveExtraProviderId(it) == providerId }
                ?: return null
            val prefix = "extra_provider_$index"
            rawProtocolId = settingsPrefs.getString("${prefix}_protocol", null)
                ?: settingsPrefs.getString("${prefix}_type", null)
                ?: return null
            if (readExtraProtocol(prefix) != null) return null
            baseUrl = settingsPrefs.getString("${prefix}_base_url", "").orEmpty()
            model = settingsPrefs.getString("${prefix}_model", "").orEmpty()
            name = settingsPrefs.getString("${prefix}_name", null) ?: providerId
        }
        return UnsupportedProviderSummary(
            id = providerId,
            name = name,
            rawProtocolId = rawProtocolId,
            baseUrl = baseUrl,
            model = model,
            hasApiKey = secretStore.contains(SecretCatalog.providerApiKey(providerId)),
            hasVertexCredentials = secretStore.contains(SecretCatalog.vertexServiceAccount(providerId)),
        )
    }

    fun isPersistedProtocolUnsupported(providerId: String): Boolean {
        return if (providerId == "default") {
            if (!providerPrefs.contains("protocol_id")) return false
            readMainProtocol() == null
        } else {
            val count = settingsPrefs.getInt("extra_providers_count", 0)
            val index = (0 until count).firstOrNull { resolveExtraProviderId(it) == providerId }
                ?: return false
            val prefix = "extra_provider_$index"
            if (!settingsPrefs.contains("${prefix}_protocol") && !settingsPrefs.contains("${prefix}_type")) return false
            readExtraProtocol(prefix) == null
        }
    }

    @Synchronized
    private fun readMainProtocol(): ProtocolType? {
        val name = providerPrefs.getString("protocol_id", null) ?: return null
        val protocol = decodePersistedProtocol(
            name = name,
            displayName = providerPrefs.getString("protocol_id_name", null),
            baseUrl = providerPrefs.getString("base_url", "").orEmpty(),
        ) ?: return null
        if (name != protocol.persistedId) {
            providerPrefs.edit().putString("protocol_id", protocol.persistedId).apply()
        }
        return protocol
    }

    @Synchronized
    private fun readExtraProtocol(prefix: String): ProtocolType? {
        val stored = settingsPrefs.getString("${prefix}_protocol", null)
        val name = stored ?: settingsPrefs.getString("${prefix}_type", null) ?: return null
        val protocol = decodePersistedProtocol(
            name = name,
            baseUrl = settingsPrefs.getString("${prefix}_base_url", "").orEmpty(),
        ) ?: return null
        if (stored != protocol.persistedId) {
            settingsPrefs.edit().putString("${prefix}_protocol", protocol.persistedId).apply()
        }
        return protocol
    }

    /** 成功解析后仅规范化协议字段，无法识别时保留全部原值与凭据。 */
    private fun decodePersistedProtocol(
        name: String,
        baseUrl: String,
        displayName: String? = null,
    ): ProtocolType? = try {
        ProtocolType.fromPersistedName(name = name, baseUrl = baseUrl, displayName = displayName)
    } catch (_: com.promenar.infinity.data.remote.protocol.UnsupportedPersistedProtocolException) {
        null
    }

    private fun migrateLegacySecrets() {
        migratePreference(providerPrefs, "api_key", SecretCatalog.providerApiKey("default"))
        migratePreference(providerPrefs, "embedding_api_key", SecretCatalog.embeddingApiKey)
        migratePreference(providerPrefs, "vertex_service_account_json", SecretCatalog.vertexServiceAccount("default"))

        val count = settingsPrefs.getInt("extra_providers_count", 0)
        for (index in 0 until count) {
            val prefix = "extra_provider_$index"
            val providerId = resolveExtraProviderId(index)
            migratePreference(settingsPrefs, "${prefix}_api_key", SecretCatalog.providerApiKey(providerId))
            migratePreference(
                settingsPrefs,
                "${prefix}_vertex_service_account_json",
                SecretCatalog.vertexServiceAccount(providerId),
            )
        }

        val searchPrefs = stores.open("infinity_search")
        migratePreference(searchPrefs, "tavily_api_key", SecretCatalog.tavilyApiKey)
        val backupPrefs = stores.open("infinity_backup_settings")
        migratePreference(backupPrefs, "webdav_pass", SecretCatalog.webDavPassword)
        migratePreference(backupPrefs, "automatic_backup_password", SecretCatalog.automaticBackupPassword)
    }

    private fun migratePreference(prefs: KeyValueStore, key: String, secretId: SecretId) {
        if (!prefs.contains(key)) return
        val plaintext = prefs.getString(key, null) ?: return
        if (plaintext.isNotEmpty() && !secretStore.contains(secretId)) {
            val bytes = plaintext.toByteArray(Charsets.UTF_8)
            try {
                secretStore.put(secretId, bytes)
            } finally {
                bytes.fill(0)
            }
        }
        check(prefs.edit().remove(key).commit()) { "旧明文凭证删除失败" }
    }

    private fun readSecret(id: SecretId): String =
        secretStore.get(id)?.toString(Charsets.UTF_8)?.trim().orEmpty()

    private fun writeSecret(id: SecretId, value: String) {
        val trimmed = value.trim()
        if (trimmed.isBlank()) secretStore.remove(id)
        else secretStore.put(id, trimmed.toByteArray(Charsets.UTF_8))
        _configurationChanges.tryEmit(Unit)
    }

    private fun writeProviderCredential(providerId: String, protocolType: ProtocolType, credential: String) {
        if (protocolType is ProtocolType.Google_VertexAI) {
            writeSecret(SecretCatalog.vertexServiceAccount(providerId), credential)
            secretStore.remove(SecretCatalog.providerApiKey(providerId))
        } else {
            writeSecret(SecretCatalog.providerApiKey(providerId), credential)
            secretStore.remove(SecretCatalog.vertexServiceAccount(providerId))
        }
    }

    private fun applyCredentialUpdate(
        providerId: String,
        protocolType: ProtocolType,
        update: CredentialUpdate,
    ) {
        when (update) {
            CredentialUpdate.Preserve -> Unit
            CredentialUpdate.Clear -> {
                secretStore.remove(SecretCatalog.providerApiKey(providerId))
                secretStore.remove(SecretCatalog.vertexServiceAccount(providerId))
                _configurationChanges.tryEmit(Unit)
            }
            is CredentialUpdate.Replace -> writeProviderCredential(providerId, protocolType, update.value)
        }
    }

    private fun resolveExtraProviderId(index: Int): String {
        val prefix = "extra_provider_$index"
        settingsPrefs.getString("${prefix}_id", null)
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return settingsPrefs.getString("extra_providers_ids", null)
            ?.split(',')
            ?.getOrNull(index)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "extra_$index"
    }

    private fun validateCredentialTransition(
        existingType: ProtocolType?,
        newType: ProtocolType,
        update: CredentialUpdate,
    ) {
        if (update !is CredentialUpdate.Preserve || existingType == null) return
        val existingUsesVertexJson = existingType is ProtocolType.Google_VertexAI
        val newUsesVertexJson = newType is ProtocolType.Google_VertexAI
        require(existingUsesVertexJson == newUsesVertexJson) {
            "跨凭证类别切换必须 Replace 或 Clear"
        }
    }

    private fun moveSecret(from: SecretId, to: SecretId) {
        secretStore.get(from)?.let { value ->
            secretStore.put(to, value)
            secretStore.remove(from)
        }
    }

    // ── 模型管理 ────────────────────────────────────────────────────

    fun loadModels() = loadModels(persistMigration = true)

    private fun loadModels(persistMigration: Boolean) = synchronized(modelPersistenceLock) {
        val allIds = settingsPrefs.getStringSet("all_models", null)
        if (allIds == null) {
            _providerModels.value = emptyList()
            return@synchronized
        }
        // 优先从有序 ID 列表恢复顺序（跨 session 稳定排序）
        val orderedIds = settingsPrefs.getString("all_models_order", null)
            ?.split(",")?.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
        val idOrder = if (orderedIds != null && orderedIds.size == allIds.size) {
            // 以持久化顺序为主，同时兼容新增/缺失的 ID
            val idIndex = orderedIds.withIndex().associate { (i, id) -> id to i }
            allIds.sortedBy { idIndex[it] ?: Int.MAX_VALUE }
        } else {
            allIds.toList()
        }
        val enabledSet = settingsPrefs.getStringSet("enabled_models", emptySet()) ?: emptySet()
        val customPricingOverrides = readCustomPricingOverrides()
        var migrated = false
        // 稳定排序：enabled 降序 → 持久化顺序 → name 字母序
        val models = idOrder.map { id ->
            val prefix = "model_info_$id"
            val storedName = settingsPrefs.getString("${prefix}_name", id) ?: id
            val storedCaps = settingsPrefs.getStringSet("${prefix}_caps", emptySet())?.toSet() ?: emptySet()
            val type = settingsPrefs.getString("${prefix}_type", "unknown") ?: "unknown"
            val contextLength = settingsPrefs.getInt("${prefix}_context", 0)
            val providerName = settingsPrefs.getString("${prefix}_provider", "Cloud") ?: "Cloud"
            val storedProviderId = settingsPrefs.getString("${prefix}_provider_id", null)
            val remoteModelId = settingsPrefs.getString("${prefix}_remote_model_id", null)
                ?: storedProviderId?.let { providerId ->
                    id.removePrefix("$providerId::").takeIf { it != id }
                }
                ?: id
            val enabled = enabledSet.contains(id)
            val maxOutput = settingsPrefs.getInt("${prefix}_maxoutput", 0)
            val cutoff = settingsPrefs.getString("${prefix}_cutoff", null)
            val releaseDate = settingsPrefs.getString("${prefix}_release_date", null)
            val deprecationDate = settingsPrefs.getString("${prefix}_deprecation_date", null)
            val familyName = settingsPrefs.getString("${prefix}_family", null)
            val canonicalModelId = settingsPrefs.getString("${prefix}_canonical_id", null)
            val chatEndpoint = settingsPrefs.getString("${prefix}_chat_endpoint", null)
                ?.let { value -> runCatching { SupportState.valueOf(value) }.getOrNull() }
                ?: SupportState.UNKNOWN
            val autoFingerprint = settingsPrefs.getString("${prefix}_auto_fingerprint", null)
            val inputTokens = settingsPrefs.getInt("${prefix}_input", 0)
            val metadataSourceByField = settingsPrefs.getStringSet("${prefix}_metadata_sources", emptySet())
                .orEmpty().mapNotNull { entry ->
                    val separator = entry.lastIndexOf('=')
                    if (separator <= 0) return@mapNotNull null
                    val source = runCatching { MetadataSource.valueOf(entry.substring(separator + 1)) }.getOrNull()
                        ?: return@mapNotNull null
                    entry.substring(0, separator) to source
                }.toMap()
            val metadataDiagnostics = settingsPrefs.getStringSet("${prefix}_metadata_diagnostics", emptySet())
                .orEmpty().toSet()
            val providerOwnedBy = settingsPrefs.getString("${prefix}_provider_owned_by", null)
            val sourceProviderId = settingsPrefs.getString("${prefix}_source_provider_id", null)
            val providerMetadata = loadProviderMetadata(prefix)
            val reasoningConfig = decodeModelReasoningConfig(settingsPrefs.getString("${prefix}_reasoning_config", null))
            val userEditedFields = settingsPrefs
                .getStringSet("${prefix}_user_edited_fields", emptySet())
                ?.intersect(USER_EDITABLE_MODEL_FIELDS)
                ?: emptySet()
            val customPricing = customPricingOverrides[id] ?: readModelPricing("${prefix}_custom_pricing")
            if (id in customPricingOverrides) migrated = true

            val storedMedia = settingsPrefs.getString("${prefix}_media_generation", null)
            val mediaSettings = com.promenar.infinity.data.model.MediaModelSettingsCodec.decode(storedMedia)
            var model = ModelInfo(
                name = storedName,
                id = id,
                description = "",
                enabled = enabled,
                type = type,
                contextLength = contextLength,
                capabilities = storedCaps.toList(),
                providerName = providerName,
                providerId = storedProviderId,
                remoteModelId = remoteModelId,
                maxOutputTokens = maxOutput,
                inputTokens = inputTokens,
                knowledgeCutoff = cutoff,
                releaseDate = releaseDate,
                deprecationDate = deprecationDate,
                familyName = familyName,
                canonicalModelId = canonicalModelId,
                chatEndpointCompatible = chatEndpoint,
                autoMetadataFingerprint = autoFingerprint,
                userEditedFields = userEditedFields.withPricingEdit(customPricing).withReasoningEdit(reasoningConfig),
                metadataSourceByField = metadataSourceByField,
                metadataDiagnostics = metadataDiagnostics,
                providerOwnedBy = providerOwnedBy,
                sourceProviderId = sourceProviderId,
                providerMetadata = providerMetadata,
                mediaSettings = mediaSettings,
                mediaSettingsInvalid = storedMedia != null && mediaSettings == null,
                customPricing = customPricing,
                reasoningConfig = reasoningConfig,
            )

            val inferredScopes = inferredSourceProviderScopes(storedProviderId)
            val effectiveSourceScope = sourceProviderId ?: inferredScopes.firstOrNull()
            val scopeFallbacks = if (sourceProviderId != null) emptyList() else inferredScopes.drop(1)
            val resolved = catalogResolver().resolve(
                remoteModelId = remoteModelId,
                providerId = storedProviderId,
                sourceProviderId = effectiveSourceScope,
                sourceProviderFallbacks = scopeFallbacks,
                ownedBy = providerOwnedBy,
                providerMetadata = providerMetadata,
            )
            val storedFieldPresence = buildSet {
                if (settingsPrefs.contains("${prefix}_name")) add("name")
                if (settingsPrefs.contains("${prefix}_type")) add("type")
                if (settingsPrefs.contains("${prefix}_caps")) add("capabilities")
                if (settingsPrefs.contains("${prefix}_context")) add("contextLength")
                if (settingsPrefs.contains("${prefix}_maxoutput")) add("maxOutputTokens")
            }
            val migratedModel = if (autoFingerprint != null || userEditedFields.isNotEmpty()) {
                model.mergeResolvedMetadata(resolved)
            } else {
                model.migrateLegacyMetadata(resolved, storedFieldPresence)
            }
            if (migratedModel != model) {
                migrated = true
            }
            // 历史裸 ID 无法可靠确定 Provider 归属，残留裸 ID 由 Router typed fail-close，
            // 禁止只迁 ModelInfo 却遗漏 Agent/Session/预设引用的半迁移。
            migratedModel
         }.sortedWith(compareByDescending<ModelInfo> { it.enabled }.thenBy { it.name.lowercase() })

        _providerModels.value = models
        if (persistMigration && migrated) persistModels()
    }

    fun toggleModel(id: String) = mutateModels {
        val models = _providerModels.value
        val target = models.firstOrNull { it.id == id } ?: return@mutateModels
        if (target.isUnknownModelType() && !target.enabled) return@mutateModels
        val updated = models.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        settingsPrefs.edit().putStringSet("enabled_models", updated.filter { it.enabled }.map { it.id }.toSet()).apply()
        _providerModels.value = updated
    }

    fun addModel(model: ModelInfo) = mutateModels {
        val sanitized = model.copy(
            userEditedFields = model.userEditedFields.intersect(USER_EDITABLE_MODEL_FIELDS)
                .withPricingEdit(model.customPricing).withReasoningEdit(model.reasoningConfig),
        )
        val normalized = sanitized.providerId?.let { providerId ->
            sanitized.copy(id = stableModelId(providerId, sanitized.remoteModelId))
        } ?: sanitized
        _providerModels.update { models ->
            require(models.none { it.id == normalized.id }) { "模型 ID 已存在: ${normalized.id}" }
            models + normalized
        }
        normalized.providerId?.let(::clearProviderModelSuppression)
        persistModels()
    }

    fun setCustomModelPricing(modelId: String, pricing: ModelPricing?) {
        require(modelId.isNotBlank()) { "模型 ID 不能为空" }
        synchronized(modelPersistenceLock) {
            val model = _providerModels.updateAndGet { models ->
                models.map { if (it.id == modelId) it.withCustomPricing(pricing) else it }
            }.firstOrNull { it.id == modelId }
            val overrides = readCustomPricingOverrides().toMutableMap()
            if (model == null && pricing != null) overrides[modelId] = pricing else overrides.remove(modelId)
            val editor = settingsPrefs.edit()
            val prefix = "model_info_$modelId"
            val activePricing = model?.customPricing
            editor.putNullableString("${prefix}_custom_pricing", activePricing?.let { Json.encodeToString(it) })
            if (model != null) {
                editor.putStringSet("${prefix}_user_edited_fields", model.userEditedFields)
            }
            editor.putCustomPricingOverrides(overrides)
            editor.apply()
        }
    }

    fun allCustomModelPricings(): Map<String, ModelPricing> = synchronized(modelPersistenceLock) {
        buildMap {
            putAll(readCustomPricingOverrides())
            _providerModels.value.forEach { model ->
                model.customPricing?.let { price -> getOrPut(model.id) { price } }
            }
        }
    }

    private fun readModelPricing(key: String): ModelPricing? = runCatching {
        settingsPrefs.getString(key, null)?.let { Json.parseToJsonElement(it).parseModelPricing() }
    }.getOrNull()

    private fun readCustomPricingOverrides(): Map<String, ModelPricing> {
        val entries = runCatching {
            settingsPrefs.getString(CUSTOM_MODEL_PRICING_OVERRIDES_KEY, null)?.let(Json::parseToJsonElement) as? JsonObject
        }.getOrNull() ?: return emptyMap()
        return buildMap {
            entries.forEach { (id, value) ->
                if (id.isNotBlank()) runCatching { value.parseModelPricing() }.getOrNull()?.let { put(id, it) }
            }
        }
    }

    private fun ModelInfo.withCustomPricing(pricing: ModelPricing?) = copy(
        customPricing = pricing,
        userEditedFields = userEditedFields.withPricingEdit(pricing),
    )

    private fun Set<String>.withPricingEdit(pricing: ModelPricing?): Set<String> =
        if (pricing == null) this - "pricing" else this + "pricing"

    private fun KeyValueEditor.putCustomPricingOverrides(overrides: Map<String, ModelPricing>) {
        putNullableString(CUSTOM_MODEL_PRICING_OVERRIDES_KEY, overrides.takeIf { it.isNotEmpty() }?.let { Json.encodeToString(it) })
    }

    /** 向指定提供商添加自定义远端模型；失败时不改变现有列表。 */
    @Synchronized
    fun addCustomModel(providerId: String, remoteModelId: String, displayName: String): Boolean {
        val provider = _providers.value.firstOrNull { it.id == providerId } ?: return false
        val remoteId = remoteModelId.trim()
        if (remoteId.isEmpty()) return false
        val stableId = stableModelId(providerId, remoteId)
        if (_providerModels.value.any { it.id == stableId }) return false
        val inferredScopes = inferredSourceProviderScopes(providerId)
        val resolved = catalogResolver().resolve(
            remoteModelId = remoteId,
            providerId = providerId,
            sourceProviderId = inferredScopes.firstOrNull(),
            sourceProviderFallbacks = inferredScopes.drop(1),
        )
        return runCatching {
            val customName = displayName.trim()
            addModel(resolved.toModelInfo(
                providerId = providerId,
                providerName = provider.name,
                enabled = !resolved.toLegacyType().equals("unknown", ignoreCase = true),
                description = "Custom model",
            ).copy(
                name = customName.ifEmpty { resolved.displayName },
                userEditedFields = if (customName.isEmpty()) emptySet() else setOf("name"),
            ))
        }.isSuccess
    }

    private fun ensureConfiguredModel(providerId: String, providerName: String, remoteModelId: String) {
        if (remoteModelId.isBlank()) return
        if (providerId in settingsPrefs.getStringSet(suppressedProviderModelsKey, emptySet()).orEmpty()) return
        val id = stableModelId(providerId, remoteModelId)
        if (_providerModels.value.any { it.id == id }) return
        val inferredScopes = inferredSourceProviderScopes(providerId)
        val resolved = catalogResolver().resolve(
            remoteModelId = remoteModelId,
            providerId = providerId,
            sourceProviderId = inferredScopes.firstOrNull(),
            sourceProviderFallbacks = inferredScopes.drop(1),
        )
        addModel(resolved.toModelInfo(
            providerId = providerId,
            providerName = providerName,
            enabled = true,
            description = "Provider configured model",
        ))
    }

    fun syncModelMetadata(
        providerId: String,
        providerName: String,
        remoteModelId: String,
    ): ModelSyncResult {
        return syncModelMetadata(providerId, providerName, RemoteModelDescriptor(id = remoteModelId))
    }

    fun syncModelMetadata(
        providerId: String,
        providerName: String,
        descriptor: RemoteModelDescriptor,
    ): ModelSyncResult {
        val remoteModelId = descriptor.id
        // 等待网络元数据的调用方可在取得写锁前让用户编辑先提交。
        if (_providerModels.value.any { it.id == stableModelId(providerId, remoteModelId) }) beforeModelMetadataTransform()
        return mutateModels { mergeModelMetadata(providerId, providerName, descriptor) }
    }

    private fun mergeModelMetadata(
        providerId: String,
        providerName: String,
        descriptor: RemoteModelDescriptor,
    ): ModelSyncResult {
        val remoteModelId = descriptor.id
        val incomingMetadata = descriptor.metadata.copy(
            capabilities = Collections.unmodifiableMap(LinkedHashMap(descriptor.metadata.capabilities)),
        )
        val id = stableModelId(providerId, remoteModelId)
        var result = ModelSyncResult.UNCHANGED
        _providerModels.update { models ->
            val existing = models.firstOrNull { it.id == id }
            val effective = mergeProviderDescriptor(existing, descriptor, incomingMetadata)
            val inferredScopes = inferredSourceProviderScopes(providerId)
            val effectiveScope = effective.sourceProviderId ?: inferredScopes.firstOrNull()
            val scopeFallbacks = if (effective.sourceProviderId != null) emptyList() else inferredScopes.drop(1)
            val resolved = catalogResolver().resolve(
                remoteModelId = remoteModelId,
                providerId = providerId,
                sourceProviderId = effectiveScope,
                sourceProviderFallbacks = scopeFallbacks,
                ownedBy = effective.ownedBy,
                providerMetadata = effective.metadata,
            )
            if (existing == null) {
                result = ModelSyncResult.ADDED
                models + resolved.toModelInfo(
                    providerId = providerId,
                    providerName = providerName,
                    enabled = false,
                    description = resolved.familyName ?: "Fetched model",
                    providerOwnedBy = effective.ownedBy,
                    sourceProviderId = effective.sourceProviderId,
                    providerMetadata = effective.metadata,
                )
            } else {
                val merged = existing.mergeResolvedMetadata(resolved).copy(
                    providerOwnedBy = effective.ownedBy,
                    sourceProviderId = effective.sourceProviderId,
                    providerMetadata = effective.metadata,
                )
                result = if (merged == existing) ModelSyncResult.UNCHANGED else ModelSyncResult.UPDATED
                if (result == ModelSyncResult.UNCHANGED) models
                else models.map { if (it.id == id) merged else it }
            }
        }
        if (result != ModelSyncResult.UNCHANGED) {
            clearProviderModelSuppression(providerId)
            persistModels()
        }
        return result
    }

    private fun mergeProviderDescriptor(
        existing: ModelInfo?,
        incoming: RemoteModelDescriptor,
        incomingMetadata: ModelMetadataOverride,
    ): EffectiveProviderDescriptor {
        if (existing == null) {
            return EffectiveProviderDescriptor(incoming.ownedBy, incoming.sourceProviderId, incomingMetadata)
        }
        val ownerChanged = incoming.ownedBy != null && incoming.ownedBy != existing.providerOwnedBy
        val scopeChanged = incoming.sourceProviderId != null && incoming.sourceProviderId != existing.sourceProviderId
        val identityChanged = ownerChanged || scopeChanged
        val previous = if (identityChanged) null else existing.providerMetadata
        val capabilities = LinkedHashMap(previous?.capabilities.orEmpty()).apply {
            putAll(incomingMetadata.capabilities)
        }
        return EffectiveProviderDescriptor(
            ownedBy = if (identityChanged) incoming.ownedBy else incoming.ownedBy ?: existing.providerOwnedBy,
            sourceProviderId = if (identityChanged) {
                incoming.sourceProviderId
            } else {
                incoming.sourceProviderId ?: existing.sourceProviderId
            },
            metadata = ModelMetadataOverride(
                displayName = incomingMetadata.displayName ?: previous?.displayName,
                workload = incomingMetadata.workload ?: previous?.workload,
                capabilities = Collections.unmodifiableMap(capabilities),
                contextTokens = incomingMetadata.contextTokens ?: previous?.contextTokens,
                inputTokens = incomingMetadata.inputTokens ?: previous?.inputTokens,
                outputTokens = incomingMetadata.outputTokens ?: previous?.outputTokens,
                reasoningMetadata = incomingMetadata.reasoningMetadata ?: previous?.reasoningMetadata,
            ),
        )
    }

    private data class EffectiveProviderDescriptor(
        val ownedBy: String?,
        val sourceProviderId: String?,
        val metadata: ModelMetadataOverride,
    )

    fun refreshCatalogMetadata(): Int = mutateModels {
        var changed = 0
        _providerModels.update { models ->
            val refreshed = models.map { existing ->
                val inferredScopes = inferredSourceProviderScopes(existing.providerId)
                val effectiveScope = existing.sourceProviderId ?: inferredScopes.firstOrNull()
                val scopeFallbacks = if (existing.sourceProviderId != null) emptyList() else inferredScopes.drop(1)
                val resolved = catalogResolver().resolve(
                    remoteModelId = existing.remoteModelId,
                    providerId = existing.providerId,
                    sourceProviderId = effectiveScope,
                    sourceProviderFallbacks = scopeFallbacks,
                    ownedBy = existing.providerOwnedBy,
                    providerMetadata = existing.providerMetadata,
                )
                existing.mergeResolvedMetadata(resolved)
            }
            changed = refreshed.zip(models).count { (after, before) -> after != before }
            if (changed == 0) models else refreshed
        }
        if (changed > 0) persistModels()
        changed
    }

    private fun inferredSourceProviderScopes(providerId: String?): List<String> {
        if (providerId.isNullOrBlank()) return emptyList()
        val provider = _providers.value.firstOrNull { it.id == providerId } ?: return emptyList()
        return inferCatalogSourceProviderScopes(provider.baseUrl, provider.protocolType)
    }

    fun applyUserModelUpdate(submitted: ModelInfo): Unit = mutateModels {
        val submittedFields = submitted.userEditedFields.intersect(USER_EDITABLE_MODEL_FIELDS)
        var changed = false
        _providerModels.update { models ->
            models.map { current ->
                if (current.id != submitted.id) return@map current
                val applied = current.copy(
                    remoteModelId = if ("remoteModelId" in submittedFields) {
                        submitted.remoteModelId.trim().ifBlank { current.remoteModelId }
                    } else {
                        current.remoteModelId
                    },
                    mediaSettings = if ("mediaSettings" in submittedFields) submitted.mediaSettings else current.mediaSettings,
                    mediaSettingsInvalid = if ("mediaSettings" in submittedFields) false else current.mediaSettingsInvalid,
                    name = if ("name" in submittedFields) submitted.name else current.name,
                    type = if ("type" in submittedFields) submitted.type else current.type,
                    capabilities = if ("capabilities" in submittedFields) {
                        submitted.capabilities.toList()
                    } else {
                        current.capabilities
                    },
                    contextLength = if ("contextLength" in submittedFields) {
                        submitted.contextLength
                    } else {
                        current.contextLength
                    },
                    maxOutputTokens = if ("maxOutputTokens" in submittedFields) {
                        submitted.maxOutputTokens
                    } else {
                        current.maxOutputTokens
                    },
                    reasoningConfig = if ("reasoningConfig" in submittedFields) {
                        submitted.reasoningConfig?.takeIf { it.isEffectiveOverride() }
                    } else {
                        current.reasoningConfig
                    },
                    userEditedFields = submittedFields,
                ).withRecordedUserEdits(current).withCustomPricing(current.customPricing)
                val updated = applied.copy(
                    userEditedFields = applied.userEditedFields.withReasoningEdit(applied.reasoningConfig),
                )
                if (updated != current) changed = true
                updated
            }
        }
        if (changed) persistModels()
    }

    internal fun replaceModelFromInternalFlow(updated: ModelInfo) = mutateModels {
        val sanitized = updated.copy(
            userEditedFields = updated.userEditedFields.intersect(USER_EDITABLE_MODEL_FIELDS)
                .withReasoningEdit(updated.reasoningConfig),
        )
        _providerModels.update { models ->
            models.map { if (it.id == sanitized.id) sanitized.withCustomPricing(it.customPricing) else it }
        }
        persistModels()
    }

    @Synchronized
    fun setMediaModelSettings(id: String, settings: com.promenar.infinity.data.model.MediaModelSettings?) {
        val current = _providerModels.value.firstOrNull { it.id == id } ?: error("模型不存在")
        applyUserModelUpdate(current.copy(
            mediaSettings = settings,
            type = settings?.group?.name?.lowercase() ?: current.type,
            userEditedFields = if (settings == null) setOf("mediaSettings") else setOf("mediaSettings", "type"),
        ))
    }

    fun deleteModel(id: String) = mutateModels {
        persistModels(setOf(id))
        clearPresetReferences(setOf(id))
    }

    fun disableAllModels(providerId: String) = mutateModels {
        _providerModels.update { models ->
            models.map { model ->
                if (model.providerId == providerId) model.copy(enabled = false) else model
            }
        }
        persistModels()
    }

    fun deleteAllModels(providerId: String) = mutateModels {
        val removedModelIds = _providerModels.value
            .filter { model -> model.providerId == providerId }
            .mapTo(mutableSetOf()) { model -> model.id }
        persistModels(removedModelIds)
        clearPresetReferences(removedModelIds)
        val suppressed = settingsPrefs.getStringSet(suppressedProviderModelsKey, emptySet()).orEmpty()
        settingsPrefs.edit()
            .putStringSet(suppressedProviderModelsKey, suppressed + providerId)
            .apply()
    }

    private fun persistModels(removedModelIds: Set<String> = emptySet()) {
        val storedOverrides = readCustomPricingOverrides()
        val overrides = storedOverrides - removedModelIds
        val models = if (overrides.isEmpty() && removedModelIds.isEmpty()) _providerModels.value else _providerModels.updateAndGet { current ->
            current.filterNot { it.id in removedModelIds }.map { model ->
                val historicalPricing = overrides[model.id]
                if (historicalPricing != null) model.withCustomPricing(historicalPricing)
                else model
            }
        }
        val editor = settingsPrefs.edit()
            .putStringSet("all_models", models.map { it.id }.toSet())
            .putStringSet("enabled_models", models.filter { it.enabled }.map { it.id }.toSet())
            .putString("all_models_order", models.joinToString(",") { it.id })
        if (removedModelIds.isNotEmpty()) {
            val prefixes = removedModelIds.map { id -> "model_info_${id}_" }
            settingsPrefs.all().keys.filter { key -> prefixes.any(key::startsWith) }.forEach(editor::remove)
        }
        val remainingOverrides = overrides - models.map { it.id }.toSet()
        if (remainingOverrides != storedOverrides) editor.putCustomPricingOverrides(remainingOverrides)
        models.forEach { model ->
            val prefix = "model_info_${model.id}"
            editor.apply {
                if (!model.mediaSettingsInvalid) {
                    if (model.mediaSettings == null) remove("${prefix}_media_generation")
                    else putString("${prefix}_media_generation", com.promenar.infinity.data.model.MediaModelSettingsCodec.encode(model.mediaSettings))
                }
                putString("${prefix}_name", model.name)
                putString("${prefix}_type", model.type)
                putInt("${prefix}_context", model.contextLength)
                putStringSet("${prefix}_caps", LinkedHashSet(model.capabilities))
                putString("${prefix}_provider", model.providerName)
                putString("${prefix}_provider_id", model.providerId)
                putString("${prefix}_remote_model_id", model.remoteModelId)
                putNullableString("${prefix}_custom_pricing", model.customPricing?.let { Json.encodeToString(it) })
                putNullableString("${prefix}_reasoning_config", model.reasoningConfig?.let(::encodeModelReasoningConfig))
                putInt("${prefix}_maxoutput", model.maxOutputTokens)
                putInt("${prefix}_input", model.inputTokens)
                putString("${prefix}_chat_endpoint", model.chatEndpointCompatible.name)
                putStringSet(
                    "${prefix}_user_edited_fields",
                    LinkedHashSet(model.userEditedFields.intersect(USER_EDITABLE_MODEL_FIELDS)),
                )
                putStringSet(
                    "${prefix}_metadata_sources",
                    model.metadataSourceByField.mapTo(LinkedHashSet()) { (field, source) -> "$field=${source.name}" },
                )
                putStringSet("${prefix}_metadata_diagnostics", LinkedHashSet(model.metadataDiagnostics))
                putNullableString("${prefix}_provider_owned_by", model.providerOwnedBy)
                putNullableString("${prefix}_source_provider_id", model.sourceProviderId)
                persistProviderMetadata(prefix, model.providerMetadata)
                if (model.knowledgeCutoff == null) remove("${prefix}_cutoff")
                else putString("${prefix}_cutoff", model.knowledgeCutoff)
                putNullableString("${prefix}_release_date", model.releaseDate)
                putNullableString("${prefix}_deprecation_date", model.deprecationDate)
                if (model.familyName == null) remove("${prefix}_family")
                else putString("${prefix}_family", model.familyName)
                if (model.canonicalModelId == null) remove("${prefix}_canonical_id")
                else putString("${prefix}_canonical_id", model.canonicalModelId)
                if (model.autoMetadataFingerprint == null) remove("${prefix}_auto_fingerprint")
                else putString("${prefix}_auto_fingerprint", model.autoMetadataFingerprint)
            }
        }
        beforeModelPersistenceApply(models)
        editor.apply()
    }

    /**
     * 为“添加自定义模型”提供无副作用的实时规格库匹配预览；仅在命中规范条目、上下文/输出或明确类型时返回结果。
     */
    fun previewModelCatalogMatch(providerId: String, rawRemoteModelId: String): com.promenar.infinity.data.model.catalog.ResolvedModelMetadata? {
        val remoteId = rawRemoteModelId.trim()
        if (remoteId.isEmpty()) return null
        val scopes = inferredSourceProviderScopes(providerId)
        val resolved = catalogResolver().resolve(
            remoteModelId = remoteId,
            providerId = providerId,
            sourceProviderId = scopes.firstOrNull(),
            sourceProviderFallbacks = scopes.drop(1),
        )
        val hasMatchedCatalogData = resolved.canonicalModelId != null ||
            resolved.contextTokens != null ||
            resolved.outputTokens != null ||
            resolved.knowledgeCutoff != null ||
            resolved.releaseDate != null
        return if (hasMatchedCatalogData) resolved else null
    }

    private fun KeyValueEditor.putNullableString(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    private fun KeyValueEditor.persistProviderMetadata(prefix: String, metadata: ModelMetadataOverride?) {
        putNullableString("${prefix}_provider_display_name", metadata?.displayName)
        putNullableString("${prefix}_provider_workload", metadata?.workload?.name)
        putNullableString("${prefix}_provider_context", metadata?.contextTokens?.toString())
        putNullableString("${prefix}_provider_input", metadata?.inputTokens?.toString())
        putNullableString("${prefix}_provider_output", metadata?.outputTokens?.toString())
        putNullableString("${prefix}_provider_reasoning", metadata?.reasoningMetadata?.let(::encodeProviderReasoningMetadata))
        putStringSet(
            "${prefix}_provider_capabilities",
            metadata?.capabilities?.mapTo(LinkedHashSet()) { (capability, state) ->
                "${capability.name}=${state.name}"
            } ?: emptySet(),
        )
    }

    private fun loadProviderMetadata(prefix: String): ModelMetadataOverride? {
        val displayName = settingsPrefs.getString("${prefix}_provider_display_name", null)
        val workload = settingsPrefs.getString("${prefix}_provider_workload", null)
            ?.let { runCatching { ModelWorkload.valueOf(it) }.getOrNull() }
        val context = settingsPrefs.getString("${prefix}_provider_context", null)?.toIntOrNull()
        val input = settingsPrefs.getString("${prefix}_provider_input", null)?.toIntOrNull()
        val output = settingsPrefs.getString("${prefix}_provider_output", null)?.toIntOrNull()
        val capabilities = settingsPrefs.getStringSet("${prefix}_provider_capabilities", emptySet())
            .orEmpty().mapNotNull { entry ->
                val parts = entry.split('=', limit = 2)
                if (parts.size != 2) return@mapNotNull null
                val capability = runCatching { ModelCapability.valueOf(parts[0]) }.getOrNull()
                    ?: return@mapNotNull null
                val state = runCatching { SupportState.valueOf(parts[1]) }.getOrNull()
                    ?: return@mapNotNull null
                capability to state
            }.toMap()
        val reasoning = decodeProviderReasoningMetadata(settingsPrefs.getString("${prefix}_provider_reasoning", null))
        return ModelMetadataOverride(displayName, workload, capabilities, context, input, output, reasoningMetadata = reasoning)
            .takeUnless { it == ModelMetadataOverride() }
    }

    // ── 预设模型管理 ────────────────────────────────────────────────

    fun loadPresetModels() = loadPresetModels(persistMigration = true)

    private fun loadPresetModels(persistMigration: Boolean) = synchronized(modelPersistenceLock) {
        _summaryModelId.value = settingsPrefs.getString("preset_summary_model", "") ?: ""
        _imageModelId.value = settingsPrefs.getString("preset_image_model", "") ?: ""
        _videoModelId.value = settingsPrefs.getString("preset_video_model", "") ?: ""
        _speechModelId.value = settingsPrefs.getString("preset_speech_model", "") ?: ""
        _musicModelId.value = settingsPrefs.getString("preset_music_model", "") ?: ""
        migrateLegacyPresetAudioModel(persistMigration)
        _embeddingModelId.value = settingsPrefs.getString("preset_embedding_model", "") ?: ""
        _rerankModelId.value = settingsPrefs.getString("preset_rerank_model", "") ?: ""
        _currentModelSummary.value = _summaryModelId.value.ifBlank {
            getProviderSummary("default")?.model.orEmpty()
        }
    }

    /** 历史 preset_audio_model 在语音/音乐拆分后按模型类型无损迁移到 preset_speech_model 或 preset_music_model。 */
    private fun migrateLegacyPresetAudioModel(persistMigration: Boolean = true) {
        val legacyAudio = settingsPrefs.getString("preset_audio_model", "")?.trim().orEmpty()
        if (legacyAudio.isEmpty()) return
        if (_speechModelId.value.isNotEmpty() || _musicModelId.value.isNotEmpty()) return
        val matched = _providerModels.value.firstOrNull { it.id == legacyAudio }
        val isMusic = matched?.type.equals("music", ignoreCase = true) ||
            matched?.effectiveMediaSettings()?.group == com.promenar.infinity.domain.mediagen.MediaGroup.MUSIC
        if (isMusic) {
            _musicModelId.value = legacyAudio
            if (persistMigration) settingsPrefs.edit().putString("preset_music_model", legacyAudio).remove("preset_audio_model").apply()
        } else {
            _speechModelId.value = legacyAudio
            if (persistMigration) settingsPrefs.edit().putString("preset_speech_model", legacyAudio).remove("preset_audio_model").apply()
        }
    }

    @Synchronized
    fun setPresetModel(type: String, modelId: String) {
        require(modelId.isBlank() || _providerModels.value.any { it.id == modelId }) {
            "预设模型必须使用已注册的稳定复合 ID"
        }
        val key = when (type) {
            "summary" -> {
                _summaryModelId.value = modelId
                _currentModelSummary.value = modelId
                "preset_summary_model"
            }
            "image" -> {
                _imageModelId.value = modelId
                if (modelId.isNotBlank()) {
                    val group = com.promenar.infinity.domain.mediagen.MediaGroup.IMAGE
                    if ("cloud:$modelId" in mediaChannelOrders.orders.value[group].orEmpty()) {
                        mediaChannelOrders.reorder(group, listOf("cloud:$modelId"))
                    }
                }
                "preset_image_model"
            }
            "video" -> {
                _videoModelId.value = modelId
                if (modelId.isNotBlank()) {
                    val group = com.promenar.infinity.domain.mediagen.MediaGroup.VIDEO
                    if ("cloud:$modelId" in mediaChannelOrders.orders.value[group].orEmpty()) {
                        mediaChannelOrders.reorder(group, listOf("cloud:$modelId"))
                    }
                }
                "preset_video_model"
            }
            "speech", "audio" -> {
                _speechModelId.value = modelId
                if (modelId.isNotBlank()) {
                    val group = com.promenar.infinity.domain.mediagen.MediaGroup.SPEECH
                    if ("cloud:$modelId" in mediaChannelOrders.orders.value[group].orEmpty()) {
                        mediaChannelOrders.reorder(group, listOf("cloud:$modelId"))
                    }
                }
                "preset_speech_model"
            }
            "music" -> {
                _musicModelId.value = modelId
                if (modelId.isNotBlank()) {
                    val group = com.promenar.infinity.domain.mediagen.MediaGroup.MUSIC
                    if ("cloud:$modelId" in mediaChannelOrders.orders.value[group].orEmpty()) {
                        mediaChannelOrders.reorder(group, listOf("cloud:$modelId"))
                    }
                }
                "preset_music_model"
            }
            "embedding" -> {
                _embeddingModelId.value = modelId
                "preset_embedding_model"
            }
            "rerank" -> {
                _rerankModelId.value = modelId
                "preset_rerank_model"
            }
            else -> return
        }
        settingsPrefs.edit().putString(key, modelId).apply()
    }

    // ── 全局刷新 ────────────────────────────────────────────────────

    @Synchronized
    fun refreshAll() {
        loadProviders()
        loadModels()
        loadPresetModels()
        mediaChannelOrders.reload()
        modelTimeoutStore.reload()
    }

    internal fun applyRemoteConfiguration(reloadProviders: Boolean, reloadModels: Boolean, write: () -> Unit) {
        try {
            ProviderConfigurationRevision.publishMutation {
                synchronized(modelPersistenceLock) {
                    projectingRemoteConfiguration = true
                    try {
                        if (reloadModels) mediaChannelOrders.project(write) else write()
                    } finally {
                        projectingRemoteConfiguration = false
                        // 即使保存中途失败，后续本地写入也以已实际落盘的内容为基准。
                        if (reloadProviders) loadProviders()
                        if (reloadModels) {
                            loadModels(persistMigration = false)
                            loadPresetModels(persistMigration = false)
                            modelTimeoutStore.reload()
                        }
                    }
                }
            }
        } finally {
            _configurationChanges.tryEmit(Unit)
        }
    }

    // ── 单例 ────────────────────────────────────────────────────────

    companion object {
        @Volatile
        private var INSTANCE: ProviderManager? = null

        fun init(app: LegacyApplication): ProviderManager =
            INSTANCE ?: init(app, legacySecrets(app))

        fun init(app: LegacyApplication, secretStore: SecretStore): ProviderManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ProviderManager(legacyPreferences(app), secretStore, observationDispatcher = Dispatchers.Unconfined).also {
                    ModelRequestTimeouts.install { it.modelTimeouts.value }
                    INSTANCE = it
                }
            }
        }

        internal fun createForTest(
            app: LegacyApplication,
            secretStore: SecretStore,
            beforeModelMetadataTransform: () -> Unit = {},
            beforeModelPersistenceLock: () -> Unit = {},
            beforeModelPersistenceApply: (List<ModelInfo>) -> Unit = {},
            afterProviderConfigurationWriteStarted: () -> Unit = {},
            providerStatusStore: ProviderStatusStore = ProviderStatusStore(
                legacyPreferences(app).open("infinity_provider_status"),
            ),
        ): ProviderManager = ProviderManager(
            legacyPreferences(app),
            secretStore,
            beforeModelMetadataTransform,
            beforeModelPersistenceLock,
            beforeModelPersistenceApply,
            afterProviderConfigurationWriteStarted,
            providerStatusStore,
            observationDispatcher = Dispatchers.Unconfined,
        )

        fun create(
            stores: KeyValueStoreFactory,
            secretStore: SecretStore,
            catalogResolver: () -> com.promenar.infinity.data.model.catalog.ModelMetadataResolver = { ModelCatalogRuntime.resolver },
        ): ProviderManager = ProviderManager(stores, secretStore, catalogResolver = catalogResolver)

        fun getInstance(): ProviderManager {
            return INSTANCE ?: throw IllegalStateException(
                "ProviderManager not initialized. Call ProviderManager.init(app) first."
            )
        }
    }
}

/**
 * 按提供商官方接口域名与协议推断线上模型规格库中对应的一方 providerScope 优先级列表；
 * 自建聚合网关（如 NEWAPI / OneAPI / 私有地址）返回空列表，直接消费全局规范条目，避免跨厂商污染。
 */
internal fun inferCatalogSourceProviderScopes(
    baseUrl: String?,
    protocolType: ProtocolType?,
): List<String> {
    val parsed = runCatching { baseUrl?.trim()?.takeIf { it.isNotEmpty() }?.let(java.net.URI::create) }.getOrNull()
    val host = parsed?.host?.lowercase()?.trimEnd('.') ?: ""
    val path = parsed?.path?.lowercase().orEmpty()
    return when {
        host == "generativelanguage.googleapis.com" || protocolType == ProtocolType.Google_Gemini ->
            listOf("google", "gemini")
        protocolType == ProtocolType.Google_VertexAI || host.endsWith("aiplatform.googleapis.com") ->
            listOf("google-vertex", "google", "gemini")
        host == "opencode.ai" || host.endsWith(".opencode.ai") ->
            if ("/go" in path) listOf("opencode-go", "opencode") else listOf("opencode", "opencode-go")
        host == "open.bigmodel.cn" ->
            if ("/coding" in path) listOf("zhipuai-coding-plan", "zhipuai", "zai-coding-plan", "zai")
            else listOf("zhipuai", "zai")
        host == "api.z.ai" ->
            if ("/coding" in path) listOf("zai-coding-plan", "zai", "zhipuai-coding-plan", "zhipuai")
            else listOf("zai", "zhipuai")
        host == "api.minimax.cn" || host == "api.minimaxi.com" ->
            listOf("minimax-cn", "minimax", "minimax-cn-coding-plan", "minimax-coding-plan")
        host == "api.minimax.io" ->
            listOf("minimax", "minimax-cn", "minimax-coding-plan")
        host == "openrouter.ai" || host.endsWith(".openrouter.ai") ->
            listOf("openrouter")
        host == "api.deepseek.com" ->
            listOf("deepseek")
        host == "api.openai.com" ->
            listOf("openai")
        host == "api.anthropic.com" ->
            listOf("anthropic")
        host == "api.x.ai" ->
            listOf("xai")
        host == "api.kimi.com" ->
            listOf("kimi-code-plan-cn", "kimi-code-plan-global", "moonshotai-cn", "moonshotai")
        host == "api.moonshot.cn" ->
            listOf("moonshotai-cn", "moonshotai")
        host == "api.moonshot.ai" ->
            listOf("moonshotai", "moonshotai-cn")
        host == "coding.dashscope.aliyuncs.com" ->
            listOf("alibaba-coding-plan-cn", "alibaba-cn", "alibaba")
        host == "dashscope.aliyuncs.com" ->
            listOf("alibaba-cn", "alibaba")
        host == "dashscope-intl.aliyuncs.com" ->
            listOf("alibaba", "alibaba-cn")
        host.endsWith(".volces.com") ->
            if ("/coding" in path) listOf("volcengine-coding-plan", "volcengine")
            else listOf("volcengine")
        host == "api.siliconflow.cn" ->
            listOf("siliconflow-cn", "siliconflow")
        host == "api.siliconflow.com" ->
            listOf("siliconflow", "siliconflow-cn")
        else -> emptyList()
    }
}
