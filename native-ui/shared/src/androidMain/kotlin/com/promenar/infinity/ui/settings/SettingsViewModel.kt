package com.promenar.infinity.ui.settings

import com.promenar.infinity.platform.asKeyValueStore
import android.app.Application
import com.promenar.infinity.data.generation.BuiltinToolPreferences
import android.content.SharedPreferences
import com.promenar.infinity.data.remote.ModelTimeoutKind
import com.promenar.infinity.data.remote.ModelTimeoutSettings
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.local.db.entity.CustomSkillEntity
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.ui.chat.manager.registry.McpSkillRegistry
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.domain.repository.ITokenStatsRepository
import com.promenar.infinity.domain.repository.IVectorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.common.status.UiStatusNotice
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import com.promenar.infinity.ui.welcome.runOnboardingEndpointProbe
import com.promenar.infinity.ui.welcome.verifyOnboardingModelCandidate
import com.promenar.infinity.ui.theme.InfinityThemePreferences

data class McpServerUiModel(
    val id: String,
    val name: String,
    val url: String,
    val type: String,
    val isConnected: Boolean,
    val isEnabled: Boolean,
    val isDefault: Boolean,
    val callIntervalMs: Long,
    val tools: List<String>,
    val isSupported: Boolean = true,
    val syncError: String? = null,
)

enum class McpConfigError { INVALID_ENDPOINT, BEARER_REQUIRED, SAVE_FAILED }

data class SkillInfo(
    val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean
)

enum class SettingsAsyncErrorCode { AVATAR_IMPORT_FAILED }

internal fun UiStatusNotice.withFallbackWarning(usedFallback: Boolean): UiStatusNotice =
    if (usedFallback) {
        copy(
            severity = com.promenar.infinity.ui.common.status.NoticeSeverity.Warning,
            technical = "built_in_model_fallback_used",
        )
    } else {
        this
    }

// ProviderListItem 已迁移至 data/model/ProviderModels.kt，此处通过 import 引入。
// 保留此注释以防止 git diff 混乱。

class SettingsViewModel(
    application: Application,
    private val vectorRepository: IVectorRepository,
    private val tokenStatsRepository: ITokenStatsRepository,
    private val mcpSkillRegistry: McpSkillRegistry? = null,
    private val backgroundDispatcher: CoroutineDispatcher = backgroundDispatcherOverride ?: Dispatchers.Default,
) : ViewModel() {

    private val app = application as InfinityApplication
    private val prefs: SharedPreferences =
        application.getSharedPreferences("infinity_settings", 0)
    private val avatarStore by lazy { AvatarStore(
        directory = File(application.filesDir, "avatars"),
        mimeTypeOf = { uri: Uri ->
            application.contentResolver.getType(uri)
                ?: java.net.URLConnection.guessContentTypeFromName(uri.path)
        },
        openInput = { uri: Uri -> application.contentResolver.openInputStream(uri) },
    ) }

    /** 统一单例数据源 — 所有提供商/模型操作均通过 ProviderManager */
    private val pm: ProviderManager = ProviderManager.getInstance()
    private val providerSettings = ProviderSettingsViewModel(
        pm,
        com.promenar.infinity.data.local.SessionHeaderPreferences(prefs),
        { app.modelCatalogUpdater },
        viewModelScope,
        requestRouter = { app.providerRequestRouter },
        remoteHeaderChanges = app.settingsRemoteSyncBridge.changes("settings/session-headers"),
        listLocalModels = { config ->
            com.promenar.infinity.data.remote.provider.LlmProvider
                .local(app.localInferenceEngine, config.model).listModelDescriptors()
        },
        backgroundDispatcher = backgroundDispatcher,
    )
    val modelCatalogStatus get() = providerSettings.modelCatalogStatus
    val providerModels get() = providerSettings.providerModels

    fun refreshModelCatalog() { providerSettings.refreshModelCatalog() }

    fun getProviderSessionHeaders(providerId: String) = providerSettings.getProviderSessionHeaders(providerId)

    suspend fun saveProviderSessionHeaders(providerId: String, enabled: Boolean, name: String) =
        providerSettings.saveProviderSessionHeaders(providerId, enabled, name)

    private val _settingsError = MutableStateFlow<SettingsAsyncErrorCode?>(null)
    val settingsError: StateFlow<SettingsAsyncErrorCode?> = _settingsError.asStateFlow()
    private var avatarRetryUri: Uri? = null
    private var avatarImportJob: Job? = null

    private val _skills = MutableStateFlow<List<SkillInfo>>(emptyList())
    private val skillsStateFlow: StateFlow<List<SkillInfo>> = _skills.asStateFlow()
    private val skillsLoadRequested = AtomicBoolean(false)
    private val skillsObserving = AtomicBoolean(false)
    val skills: StateFlow<List<SkillInfo>>
        get() {
            ensureSkillsLoaded()
            return skillsStateFlow
        }

    /** 仅在首次访问内置工具列表时触发后台加载与一次性历史迁移，避免打开设置首页即执行百余次资源读取。 */
    fun ensureSkillsLoaded() {
        if (skillsLoadRequested.compareAndSet(false, true)) {
            loadSkillsAsync(migrate = true)
        }
    }

    private val _userSkills = MutableStateFlow<List<CustomSkillEntity>>(emptyList())
    val userSkills: StateFlow<List<CustomSkillEntity>> = _userSkills.asStateFlow()

    private val _mcpServers = MutableStateFlow<List<McpServerUiModel>>(emptyList())
    val mcpServers: StateFlow<List<McpServerUiModel>> = _mcpServers.asStateFlow()
    private val mcpSyncErrors = mutableMapOf<String, String>()
    private val _mcpConfigError = MutableStateFlow<McpConfigError?>(null)
    val mcpConfigError: StateFlow<McpConfigError?> = _mcpConfigError.asStateFlow()

    private val profileSettings = UserProfileSettingsViewModel(
        prefs.asKeyValueStore("infinity_settings"),
        { application.getString(R.string.settings_default_user_name) },
    )
    val userName: StateFlow<String> = profileSettings.userName
    val userAvatar: StateFlow<String?> = profileSettings.userAvatar
    val profilePrefersBrand: StateFlow<Boolean> = profileSettings.profilePrefersBrand

    private val _language = MutableStateFlow("zh")
    val language: StateFlow<String> = _language.asStateFlow()

    val themePreferences: StateFlow<InfinityThemePreferences> = app.themePreferenceStore.state

    private val _hapticEnabled = MutableStateFlow(true)
    val hapticEnabled: StateFlow<Boolean> = _hapticEnabled.asStateFlow()

    val providers: StateFlow<List<ProviderListItem>> = providerSettings.providers
    val unsupportedProviders: StateFlow<List<UnsupportedProviderListItem>> = providerSettings.unsupportedProviders
    /** 各提供商最近一次连接测试与模型同步记录（本机状态，不进备份）。 */
    val providerStatuses: StateFlow<Map<String, com.promenar.infinity.data.local.ProviderStatus>> = providerSettings.providerStatuses

    fun recordProviderConnectionTest(
        providerId: String,
        result: com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult,
    ) = providerSettings.recordProviderConnectionTest(providerId, result)

    /** 连接参数改动后未重新测试即保存时，清掉已过期的连接记录。 */
    fun clearProviderConnectionTest(providerId: String) = providerSettings.clearProviderConnectionTest(providerId)

    val currentModelSummary: StateFlow<String> = providerSettings.currentModelSummary

    private val _activeSourcesCount = MutableStateFlow(0)
    val activeSourcesCount: StateFlow<Int> = _activeSourcesCount.asStateFlow()

    private val _isFetchingModels = MutableStateFlow(false)
    val isFetchingModels: StateFlow<Boolean> = _isFetchingModels.asStateFlow()

    /**
     * 同步模型后的结构化反馈：稳定 code + severity + 类型化 args。
     * UI 据 severity 着色、据 code+args 经 stringResource 双语格式化，**禁止**用展示串 startsWith 判定颜色。
     * [UiStatusNotice.technical] 仅用于日志/诊断，不直接展示给用户。
     */
    private val _modelSyncNotice = MutableStateFlow<UiStatusNotice?>(null)
    val modelSyncNotice: StateFlow<UiStatusNotice?> = _modelSyncNotice.asStateFlow()
    private val modelSyncGate = ModelSyncGate()

    val modelTestStates: StateFlow<Map<String, ModelTestState>>
        get() = providerSettings.modelTestStates

    fun clearSyncNotice() { _modelSyncNotice.value = null }

    fun testModel(modelId: String) = providerSettings.testModel(modelId)

    fun cancelModelTest(modelId: String) = providerSettings.cancelModelTest(modelId)

    val summaryModelId: StateFlow<String> = providerSettings.summaryModelId
    val modelTimeouts: StateFlow<ModelTimeoutSettings> = providerSettings.modelTimeouts
    fun setModelTimeout(kind: ModelTimeoutKind, seconds: Int) = providerSettings.setModelTimeout(kind, seconds)
    val imageModelId: StateFlow<String> = providerSettings.imageModelId
    val videoModelId: StateFlow<String> = providerSettings.videoModelId
    val speechModelId: StateFlow<String> = providerSettings.speechModelId
    val musicModelId: StateFlow<String> = providerSettings.musicModelId
    val embeddingModelId: StateFlow<String> = providerSettings.embeddingModelId
    val rerankModelId: StateFlow<String> = providerSettings.rerankModelId

    private val _loopLimit = MutableStateFlow(prefs.getInt("loop_limit", 50))
    val loopLimit: StateFlow<Int> = _loopLimit.asStateFlow()

    fun updateLoopLimit(limit: Int) {
        _loopLimit.value = limit.coerceIn(0, 100)
        prefs.edit().putInt("loop_limit", _loopLimit.value).apply()
    }

    val taskTokenLimit = MutableStateFlow(prefs.getInt("task_token_limit", 0))
    val toolLoopRepeatLimit = MutableStateFlow(prefs.getInt("tool_loop_repeat_limit", 3))
    val streamRetryLimit = MutableStateFlow(readStreamRetryLimit())
    fun updateTaskTokenLimit(value: Int) = updateRuntimeInt("task_token_limit", value.coerceIn(0, 10_000_000), taskTokenLimit)
    fun updateToolLoopRepeatLimit(value: Int) = updateRuntimeInt("tool_loop_repeat_limit", value.coerceIn(2, 20), toolLoopRepeatLimit)
    fun updateStreamRetryLimit(value: Int) = updateRuntimeInt(
        com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY,
        value.coerceIn(0, com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT),
        streamRetryLimit,
    )

    private fun readStreamRetryLimit(): Int = prefs.getInt(
        com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY,
        com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT,
    ).coerceIn(0, com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT)

    private fun updateRuntimeInt(key: String, value: Int, state: MutableStateFlow<Int>) {
        prefs.edit().putInt(key, value).apply()
        state.value = value
    }

    fun resetUnlimitedAutoConsent() {
        viewModelScope.launch { com.promenar.infinity.data.generation.UnlimitedAutomationConsent(prefs).reset() }
    }


    init {
        loadAll()
        viewModelScope.launch {
            app.settingsRemoteSyncBridge.changes("settings").collectLatest { revision ->
                if (revision > 0L) {
                    loadUserProfile()
                    loadPreferences()
                    if (skillsLoadRequested.get()) {
                        loadSkillsAsync(migrate = false)
                    }
                }
            }
        }
    }

    private fun loadAll() {
        loadUserProfile()
        loadPreferences()
        loadKnowledgeStats()
        observeSkills()
        // 提供商和模型已由 ProviderManager 在 init 时加载；内置工具列表按需访问时再后台加载。
    }

    private fun observeSkills() {
        if (!skillsObserving.compareAndSet(false, true)) return
        viewModelScope.launch(backgroundDispatcher) {
            app.skillRepository.getAllCustomSkills().collectLatest { all ->
                // Filter out any skills that might have IDs matching preset skills to avoid duplication in UI
                val presetIds = setOf("web_search", "calculator", "image_generation")
                _userSkills.value = all.filter { it.id !in presetIds }
            }
        }
        viewModelScope.launch(backgroundDispatcher) {
            app.skillRepository.getAllMcpServers().collectLatest { entities ->
                if (entities.isEmpty()) {
                    _mcpServers.value = emptyList()
                    return@collectLatest
                }
                val snapshotsByServer = if (entities.size == 1) {
                    val serverId = entities[0].id
                    mapOf(serverId to app.skillRepository.getMcpToolSnapshots(serverId))
                } else {
                    app.skillRepository.getAllMcpToolSnapshots().groupBy { it.serverId }
                }
                _mcpServers.value = entities.map { entity ->
                    val snapshots = snapshotsByServer[entity.id].orEmpty()
                    val supported = isModernMcpServer(entity.type, entity.url, entity.id)
                    McpServerUiModel(
                        id = entity.id,
                        name = entity.name,
                        url = entity.url,
                        type = entity.type,
                        isConnected = supported && snapshots.isNotEmpty(),
                        isEnabled = entity.enabled,
                        isDefault = entity.isDefault,
                        callIntervalMs = entity.callIntervalMs,
                        tools = snapshots.map { it.remoteToolName },
                        isSupported = supported,
                        syncError = mcpSyncErrors[entity.id],
                    )
                }
            }
        }
    }

    private fun loadUserProfile() = profileSettings.refresh(prefs.getBoolean("profile_show_brand", false))

    private fun loadPreferences() {
        _language.value = prefs.getString("language", "zh") ?: "zh"
        _hapticEnabled.value = prefs.getBoolean("haptic_enabled", true)
        _loopLimit.value = prefs.getInt("loop_limit", 50)
        taskTokenLimit.value = prefs.getInt("task_token_limit", 0)
        toolLoopRepeatLimit.value = prefs.getInt("tool_loop_repeat_limit", 3)
        streamRetryLimit.value = readStreamRetryLimit()
    }

    /** 刷新模型列表；已有同步进行时返回 null。 */
    fun refreshProviderModels(providerId: String): Job? {
        if (!modelSyncGate.tryAcquire()) return null
        _isFetchingModels.value = true
        _modelSyncNotice.value = ModelSyncNotice.loading()
        val job = viewModelScope.launch {
            try {
                _modelSyncNotice.value = when (val result = providerSettings.syncProviderModels(providerId)) {
                    ProviderModelSyncOutcome.ProviderNotFound -> ModelSyncNotice.providerNotFound()
                    ProviderModelSyncOutcome.NoModels -> ModelSyncNotice.noModelsFound()
                    is ProviderModelSyncOutcome.Synced -> {
                        val notice = if (result.added > 0 || result.updated > 0) {
                            ModelSyncNotice.synced(result.added, result.updated)
                        } else {
                            ModelSyncNotice.upToDate()
                        }
                        notice.withFallbackWarning(result.usedFallback)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _modelSyncNotice.value = ModelSyncNotice.syncFailed(error.message)
            }
        }
        job.invokeOnCompletion {
            _isFetchingModels.value = false
            modelSyncGate.release()
        }
        return job
    }

    suspend fun verifyOnboardingModel(providerId: String, model: ModelInfo): ModelInfo? {
        // 这是用户明确选择具体模型后的最小生成能力验证，不是 Provider 连接探测。
        val verified = verifyOnboardingModelCandidate(model) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runOnboardingEndpointProbe {
                    val resolved = when (val result = com.promenar.infinity.ui.welcome.resolveOnboardingModelRoute(pm, providerId, model.id)) {
                        is ProviderResolution.Success -> result.value
                        is ProviderResolution.Failure -> throw IllegalStateException(result.reason.name)
                    }
                    val remoteModelId = resolved.remoteModelId
                    val protocol = app.createRoutedModelProtocol(
                        resolved = resolved,
                        defaultSessionId = "model-verify:${resolved.modelId}",
                    )
                    protocol.sendPromptSync(
                        com.promenar.infinity.data.remote.protocol.PromptRequest(
                            messages = listOf(
                                com.promenar.infinity.data.remote.protocol.ProtocolMessage(
                                    role = "user",
                                    content = "Reply OK.",
                                )
                            ),
                            model = remoteModelId,
                            maxTokens = null,
                            tools = null,
                            stream = false,
                            sessionId = "model-verify:${resolved.modelId}",
                        )
                    )
                }
            }
        }
        if (verified != null) {
            if (verified != model) pm.replaceModelFromInternalFlow(verified)
            if (providerId.isNotBlank()) {
                pm.recordProviderConnectionTest(
                    providerId,
                    com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult.Success,
                )
            }
        }
        return verified
    }

    /**
     * 根据 providerId 获取完整提供商配置（用于编辑回填）。
     * - "default" → 主提供商
     * - "extra_N" → 额外提供商
     */
    fun getProviderConfig(providerId: String): ProviderConfig? = providerSettings.getProviderConfig(providerId)

    suspend fun getProviderSummary(providerId: String) = providerSettings.getProviderSummary(providerId)

    suspend fun getUnsupportedProviderSummary(providerId: String) = providerSettings.getUnsupportedProviderSummary(providerId)

    suspend fun revealProviderCredential(providerId: String, vertex: Boolean): CharArray? =
        providerSettings.revealProviderCredential(providerId, vertex)

    private var loadSkillsJob: Job? = null

    /** 将 110 次 getString 与 40+ 次偏好读取切入后台调度器，避免阻塞设置页主线程首帧。 */
    private fun loadSkillsAsync(migrate: Boolean) {
        loadSkillsJob?.cancel()
        loadSkillsJob = viewModelScope.launch(backgroundDispatcher) {
            loadSkills(migrate = migrate)
        }
    }

    private fun loadSkills(migrate: Boolean = true) {
        val allPresetSkills = setOf(
            "web_search", "web_fetch",
            "calculator", "image_generation",
            "file_read", "file_write", "file_list", "file_search", "file_diff", "file_patch",
            "exec_js", "run_script", "initialize_plan", "update_plan", "get_plan", "drop_plan"
        )
        if (migrate && !prefs.getBoolean("preset_skills_migrated_v3", false)) {
            prefs.edit()
                .putStringSet("enabled_skills", allPresetSkills)
                .putBoolean("preset_skills_migrated_v3", true)
                .apply()
        }

        val enabledSet = prefs.getStringSet("enabled_skills", allPresetSkills)
        _skills.value = listOf(
            SkillInfo("web_search", app.getString(R.string.skill_web_search), app.getString(R.string.skill_web_search_desc), enabledSet?.contains("web_search") ?: true),
            SkillInfo("view_media", app.getString(R.string.skill_view_media), app.getString(R.string.skill_view_media_desc), BuiltinToolPreferences.isEnabled(prefs, "view_media")),
            SkillInfo("ask_user", app.getString(R.string.ask_user_tool_name), app.getString(R.string.ask_user_tool_description), BuiltinToolPreferences.isEnabled(prefs, "ask_user")),
            SkillInfo("web_fetch", app.getString(R.string.skill_web_fetch), app.getString(R.string.skill_web_fetch_desc), enabledSet?.contains("web_fetch") ?: true),
            SkillInfo("calculator", app.getString(R.string.skill_calculator), app.getString(R.string.skill_calculator_desc), enabledSet?.contains("calculator") ?: true),
            SkillInfo("image_generation", app.getString(R.string.skill_image_generation), app.getString(R.string.skill_image_generation_desc), enabledSet?.contains("image_generation") ?: true),
            SkillInfo("speech_generation", app.getString(R.string.skill_speech_generation), app.getString(R.string.skill_speech_generation_desc), BuiltinToolPreferences.isEnabled(prefs, "speech_generation")),
            SkillInfo("music_generation", app.getString(R.string.skill_music_generation), app.getString(R.string.skill_music_generation_desc), BuiltinToolPreferences.isEnabled(prefs, "music_generation")),
            SkillInfo("video_generation", app.getString(R.string.skill_video_generation), app.getString(R.string.skill_video_generation_desc), BuiltinToolPreferences.isEnabled(prefs, "video_generation")),
            SkillInfo("copy_knowledge_to_linux", "复制资料到 Linux", "将已授权的资料文件或目录复制到 Linux，默认 /home/session/inbox", BuiltinToolPreferences.isEnabled(prefs, "copy_knowledge_to_linux")),
            SkillInfo("file_read", app.getString(R.string.skill_file_read), app.getString(R.string.skill_file_read_desc), enabledSet?.contains("file_read") ?: true),
            SkillInfo("file_write", app.getString(R.string.skill_file_write), app.getString(R.string.skill_file_write_desc), enabledSet?.contains("file_write") ?: true),
            SkillInfo("file_list", app.getString(R.string.skill_file_list), app.getString(R.string.skill_file_list_desc), enabledSet?.contains("file_list") ?: true),
            SkillInfo("file_search", app.getString(R.string.skill_file_search), app.getString(R.string.skill_file_search_desc), enabledSet?.contains("file_search") ?: true),
            SkillInfo("file_diff", app.getString(R.string.skill_file_diff), app.getString(R.string.skill_file_diff_desc), enabledSet?.contains("file_diff") ?: true),
            SkillInfo("file_patch", app.getString(R.string.skill_file_patch), app.getString(R.string.skill_file_patch_desc), enabledSet?.contains("file_patch") ?: true),
            SkillInfo("exec_js", app.getString(R.string.skill_exec_js), app.getString(R.string.skill_exec_js_desc), enabledSet?.contains("exec_js") ?: true),
            SkillInfo("run_script", app.getString(R.string.skill_run_script), app.getString(R.string.skill_run_script_desc), BuiltinToolPreferences.isEnabled(prefs, "run_script")),
            SkillInfo("state_define", app.getString(R.string.state_tool_define), app.getString(R.string.state_tool_define_desc), BuiltinToolPreferences.isEnabled(prefs, "state_define")),
            SkillInfo("state_update", app.getString(R.string.state_tool_update), app.getString(R.string.state_tool_update_desc), BuiltinToolPreferences.isEnabled(prefs, "state_update")),
            SkillInfo("state_get", app.getString(R.string.state_tool_get), app.getString(R.string.state_tool_get_desc), BuiltinToolPreferences.isEnabled(prefs, "state_get")),
            SkillInfo("state_remove", app.getString(R.string.state_tool_remove), app.getString(R.string.state_tool_remove_desc), BuiltinToolPreferences.isEnabled(prefs, "state_remove")),
            SkillInfo("production_define", app.getString(R.string.production_tool_define), app.getString(R.string.production_tool_define_desc), BuiltinToolPreferences.isEnabled(prefs, "production_define")),
            SkillInfo("production_attach", app.getString(R.string.production_tool_attach), app.getString(R.string.production_tool_attach_desc), BuiltinToolPreferences.isEnabled(prefs, "production_attach")),
            SkillInfo("production_get", app.getString(R.string.production_tool_get), app.getString(R.string.production_tool_get_desc), BuiltinToolPreferences.isEnabled(prefs, "production_get")),
            SkillInfo("production_update", app.getString(R.string.production_tool_update), app.getString(R.string.production_tool_update_desc), BuiltinToolPreferences.isEnabled(prefs, "production_update")),
            SkillInfo("production_remove", app.getString(R.string.production_tool_remove), app.getString(R.string.production_tool_remove_desc), BuiltinToolPreferences.isEnabled(prefs, "production_remove")),
            SkillInfo("initialize_plan", app.getString(R.string.skill_initialize_plan), app.getString(R.string.skill_initialize_plan_desc), enabledSet?.contains("initialize_plan") ?: true),
            SkillInfo("update_plan", app.getString(R.string.skill_update_plan), app.getString(R.string.skill_update_plan_desc), enabledSet?.contains("update_plan") ?: true),
            SkillInfo("get_plan", app.getString(R.string.skill_get_plan), app.getString(R.string.skill_get_plan_desc), enabledSet?.contains("get_plan") ?: true),
            SkillInfo("drop_plan", app.getString(R.string.skill_drop_plan), app.getString(R.string.skill_drop_plan_desc), enabledSet?.contains("drop_plan") ?: true),
        ) + listOf(
            Triple("pet", R.string.skill_pet, R.string.skill_pet_desc),
            Triple("canvas_create", R.string.canvas_tool_create, R.string.canvas_tool_create_description),
            Triple("canvas_update", R.string.canvas_tool_update, R.string.canvas_tool_update_description),
            Triple("canvas_read", R.string.canvas_tool_read, R.string.canvas_tool_read_description),
            Triple("canvas_list", R.string.canvas_tool_list, R.string.canvas_tool_list_description),
            Triple("artifact_publish", R.string.artifact_tool_publish, R.string.artifact_tool_publish_description),
            Triple("artifact_list", R.string.artifact_tool_list, R.string.artifact_tool_list_description),
            Triple("media_fetch", R.string.skill_media_fetch, R.string.skill_media_fetch_desc),
            Triple("browser_open", R.string.skill_browser_open, R.string.skill_browser_open_desc),
            Triple("browser_snapshot", R.string.skill_browser_snapshot, R.string.skill_browser_snapshot_desc),
            Triple("browser_click", R.string.skill_browser_click, R.string.skill_browser_click_desc),
            Triple("browser_type", R.string.skill_browser_type, R.string.skill_browser_type_desc),
            Triple("create_file", R.string.skill_create_file, R.string.skill_create_file_desc),
            Triple("create_directory", R.string.skill_create_directory, R.string.skill_create_directory_desc),
            Triple("move_file", R.string.skill_move_file, R.string.skill_move_file_desc),
            Triple("delete_file", R.string.skill_delete_file, R.string.permanent_delete_tool_description),
            Triple("shell_exec", R.string.skill_shell_exec, R.string.skill_shell_exec_desc),
            Triple("python_exec", R.string.skill_python_exec, R.string.skill_python_exec_desc),
            Triple("python_sandbox", R.string.skill_python_sandbox, R.string.skill_python_sandbox_desc),
            Triple("agent_task", R.string.skill_agent_task, R.string.skill_agent_task_desc),
            Triple("theater_query", R.string.theater_tool_query, R.string.theater_tool_query_desc),
            Triple("theater_character", R.string.theater_tool_character, R.string.theater_tool_character_desc),
            Triple("theater_persona", R.string.theater_tool_persona, R.string.theater_tool_persona_desc),
            Triple("theater_lorebook", R.string.theater_tool_lorebook, R.string.theater_tool_lorebook_desc),
            Triple("theater_room", R.string.theater_tool_room, R.string.theater_tool_room_desc),
            Triple("theater_media", R.string.theater_tool_media, R.string.theater_tool_media_desc),
            Triple("theater_admin", R.string.theater_tool_admin, R.string.theater_tool_admin_desc),
        ).map { (id, nameRes, descRes) ->
            SkillInfo(id, app.getString(nameRes), app.getString(descRes), BuiltinToolPreferences.isEnabled(prefs, id))
        }
    }

    private fun loadKnowledgeStats() {
        _activeSourcesCount.value = 0
    }

    fun updateUserName(name: String) = profileSettings.updateUserName(name)

    fun setProfilePrefersBrand(prefersBrand: Boolean) = profileSettings.setProfilePrefersBrand(prefersBrand)

    fun updateUserAvatar(uriStr: String?) {
        if (uriStr == null) {
            avatarImportJob?.cancel()
            profileSettings.clearAvatar()
            return
        }

        avatarImportJob?.cancel()
        avatarImportJob = viewModelScope.launch {
            val source = Uri.parse(uriStr)
            val localPath = try {
                withContext(Dispatchers.IO) {
                    avatarStore.save(source, "user-avatar")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (localPath != null) {
                profileSettings.useImportedAvatar(localPath)
                AvatarCropFiles.deleteIfOwned(app.cacheDir, source)
                avatarRetryUri = null
                if (_settingsError.value == SettingsAsyncErrorCode.AVATAR_IMPORT_FAILED) {
                    _settingsError.value = null
                }
            } else {
                avatarRetryUri = source
                _settingsError.value = SettingsAsyncErrorCode.AVATAR_IMPORT_FAILED
            }
        }
    }

    fun reportAvatarImportFailure() {
        avatarRetryUri = null
        _settingsError.value = SettingsAsyncErrorCode.AVATAR_IMPORT_FAILED
    }

    fun setLanguage(lang: String) {
        if (com.promenar.infinity.util.LocaleController.setApplicationLanguage(app, lang)) {
            _language.value = lang
        }
    }

    fun setHaptic(enabled: Boolean) {
        _hapticEnabled.value = enabled
        prefs.edit().putBoolean("haptic_enabled", enabled).apply()
        app.hapticEnabled = enabled
    }

    fun deleteProvider(providerId: String) = providerSettings.deleteProvider(providerId)

    fun updateExtraProvider(id: String, item: ProviderListItem) = providerSettings.updateExtraProvider(id, item)

    fun addProvider(item: ProviderListItem) = providerSettings.addProvider(item)

    fun updateModel(updatedModel: ModelInfo) = providerSettings.updateModel(updatedModel)

    fun updateUserModel(updatedModel: ModelInfo) = providerSettings.updateUserModel(updatedModel)

    val mediaChannelOrders get() = providerSettings.mediaChannelOrders

    fun setMediaChannelOrder(group: com.promenar.infinity.domain.mediagen.MediaGroup, channelIds: List<String>) =
        providerSettings.setMediaChannelOrder(group, channelIds)

    fun setMediaModelSettings(modelId: String, settings: com.promenar.infinity.data.model.MediaModelSettings?) =
        providerSettings.setMediaModelSettings(modelId, settings)

    fun setCustomModelPricing(modelId: String, pricing: com.promenar.infinity.data.model.ModelPricing?) =
        providerSettings.setCustomModelPricing(modelId, pricing)

    fun setMediaCharacterReferences(modelId: String, mode: com.promenar.infinity.domain.mediagen.CharacterReferenceMode, order: List<String>) =
        providerSettings.setMediaCharacterReferences(modelId, mode, order)

    fun toggleModel(id: String) = providerSettings.toggleModel(id)

    fun disableAllModels(providerId: String) = providerSettings.disableAllModels(providerId)

    fun deleteAllModels(providerId: String) = providerSettings.deleteAllModels(providerId)

    fun addCustomModel(providerId: String, id: String, name: String): Boolean =
        providerSettings.addCustomModel(providerId, id, name)

    fun previewModelCatalogMatch(providerId: String, remoteModelId: String) =
        providerSettings.previewModelCatalogMatch(providerId, remoteModelId)

    fun toggleSkill(id: String) {
        if (id.startsWith("user_")) {
            viewModelScope.launch {
                val skill = _userSkills.value.find { it.id == id }
                if (skill != null) {
                    app.skillRepository.updateCustomSkillEnabled(id, !skill.enabled)
                }
            }
        } else {
            _skills.update { skills ->
                val updated = skills.map {
                    if (it.id == id) it.copy(enabled = !it.enabled) else it
                }
                saveEnabledSkills(updated)
                updated
            }
        }
    }

    private fun saveEnabledSkills(skills: List<SkillInfo>) {
        val enabled = skills.filter { it.enabled }.map { it.id }.toSet()
        prefs.edit()
            .putStringSet(BuiltinToolPreferences.ENABLED_KEY, enabled)
            .putStringSet(BuiltinToolPreferences.KNOWN_KEY, skills.map { it.id }.toSet())
            .apply()
    }

    // MCP 配置与同步。
    fun clearMcpConfigError() { _mcpConfigError.value = null }

    fun addMcpServer(
        name: String,
        url: String,
        type: String,
        bearerToken: String = "",
        onComplete: (Boolean) -> Unit = {},
    ) {
        val normalizedUrl = url.trim()
        if (bearerToken.isNotEmpty() && !McpEndpointPolicy.isValidBearerToken(bearerToken)) {
            _mcpConfigError.value = McpConfigError.BEARER_REQUIRED
            onComplete(false)
            return
        }
        if (name.isBlank() || !McpEndpointPolicy.isAllowed(
                type = type,
                url = normalizedUrl,
            )
        ) {
            _mcpConfigError.value = McpConfigError.INVALID_ENDPOINT
            onComplete(false)
            return
        }
        _mcpConfigError.value = null
        viewModelScope.launch {
            val server = McpServerEntity(
                id = "mcp_${IdGenerator.uuid()}",
                name = name.trim(),
                url = normalizedUrl,
                type = type
            )
            var bearerSaved = false
            var serverSaved = false
            val success = try {
                if (bearerToken.isNotEmpty()) {
                    app.mcpConnectionSettings.saveBearerToken(server.id, bearerToken)
                    bearerSaved = true
                    check(app.mcpConnectionSettings.isAllowed(server.id, type, normalizedUrl))
                }
                app.skillRepository.insertMcpServer(server)
                serverSaved = true
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _mcpConfigError.value = McpConfigError.SAVE_FAILED
                false
            } finally {
                if (bearerSaved && !serverSaved) {
                    withContext(kotlinx.coroutines.NonCancellable) {
                        runCatching { app.mcpConnectionSettings.removeBearerToken(server.id) }
                    }
                }
            }
            onComplete(success)
        }
    }

    fun deleteMcpServer(id: String) {
        viewModelScope.launch {
            val server = _mcpServers.value.find { it.id == id }
            if (server != null) {
                app.skillRepository.deleteMcpServer(com.promenar.infinity.data.local.db.entity.McpServerEntity(
                    id = server.id,
                    name = server.name,
                    url = server.url,
                    type = server.type,
                    enabled = server.isEnabled,
                    callIntervalMs = server.callIntervalMs,
                    isDefault = server.isDefault
                ))
                if (app.mcpConnectionSettings.hasBearerToken(id)) {
                    try {
                        app.mcpConnectionSettings.removeBearerToken(id)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        _mcpConfigError.value = McpConfigError.SAVE_FAILED
                    }
                }
            }
        }
    }

    fun toggleMcpServer(id: String, enabled: Boolean) {
        viewModelScope.launch {
            app.skillRepository.updateMcpServerEnabled(id, enabled)
        }
    }

    fun updateMcpServerDefault(id: String, isDefault: Boolean) {
        viewModelScope.launch {
            app.skillRepository.updateMcpServerDefault(id, isDefault)
        }
    }

    // User Skill Methods
    fun addCustomSkill(name: String, description: String, schema: String, code: String, id: String? = null) {
        viewModelScope.launch {
            val skill = CustomSkillEntity(
                id = id ?: IdGenerator.uuid(),
                name = name,
                description = description,
                parametersSchema = schema,
                code = code,
                enabled = true
            )
            app.skillRepository.insertCustomSkill(skill)
        }
    }

    fun deleteCustomSkill(id: String) {
        viewModelScope.launch {
            val skill = _userSkills.value.find { it.id == id }
            if (skill != null) {
                app.skillRepository.deleteCustomSkill(skill)
            }
        }
    }

    fun syncMcpServer(id: String) {
        viewModelScope.launch {
            val server = _mcpServers.value.find { it.id == id } ?: return@launch
            val result = mcpSkillRegistry?.syncServer(id)
                ?: com.promenar.infinity.ui.chat.manager.registry.McpSyncResult.Failure("MCP_REGISTRY_UNAVAILABLE")
            val snapshots = app.skillRepository.getMcpToolSnapshots(id)
            val error = (result as? com.promenar.infinity.ui.chat.manager.registry.McpSyncResult.Failure)?.code
            if (error == null) mcpSyncErrors.remove(id) else mcpSyncErrors[id] = error
            _mcpServers.update { list ->
                list.map {
                    if (it.id == id) it.copy(
                        isConnected = result is com.promenar.infinity.ui.chat.manager.registry.McpSyncResult.Success,
                        tools = snapshots.map { snapshot -> snapshot.remoteToolName },
                        syncError = error,
                    ) else it
                }
            }
        }
    }

    private fun isModernMcpServer(type: String, url: String, serverId: String): Boolean =
        app.mcpConnectionSettings.isAllowed(serverId, type, url)

    fun retryLastError() {
        when (_settingsError.value) {
            SettingsAsyncErrorCode.AVATAR_IMPORT_FAILED -> avatarRetryUri?.let { updateUserAvatar(it.toString()) }
            null -> Unit
        }
    }


    fun refreshAll() {
        loadUserProfile()
        loadPreferences()
        loadKnowledgeStats()
        if (skillsLoadRequested.get()) {
            loadSkillsAsync(migrate = false)
        }
    }

    fun deleteModel(id: String) = providerSettings.deleteModel(id)

    fun setPresetModel(type: String, modelId: String) = providerSettings.setPresetModel(type, modelId)

    companion object {
        /** 仅供单元测试注入确定性协程调度器，生产环境保持 null 使用 Dispatchers.Default。 */
        @Volatile
        internal var backgroundDispatcherOverride: CoroutineDispatcher? = null

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val app = application as InfinityApplication
                    return SettingsViewModel(application, app.vectorRepository, app.tokenStatsRepository, app.mcpSkillRegistry) as T
                }
            }
    }
}
