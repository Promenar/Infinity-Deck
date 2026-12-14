package com.promenar.infinity.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.ProviderSummary
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbe
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeFailure
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.domain.repository.IAgentRepository
import com.promenar.infinity.domain.usecase.CreateAgentUseCase
import com.promenar.infinity.domain.usecase.IdGenerator
import com.promenar.infinity.onboarding.OnboardingLanguageSelectionCoordinator
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.createOnboardingAgentSession
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.onboarding_action_failed
import com.promenar.infinity.resources.onboarding_model_probe_failed
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.common.providerDisplayName
import com.promenar.infinity.ui.settings.ProviderSettingsViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_PROVIDER_ID = "default"

/** 跨端提供商配置写入：首次写入主提供商以激活兜底，已有主提供商则新增额外提供商。 */
internal suspend fun saveSharedProviderConfiguration(
    providerManager: ProviderManager,
    existingProviderId: String?,
    protocolType: ProtocolType,
    baseUrl: String,
    credential: CredentialUpdate,
    model: String,
    name: String?,
    useBuiltInProxy: Boolean? = null,
): String = withContext(Dispatchers.IO) {
    val existingSummary = existingProviderId?.let(providerManager::getProviderSummary)
    val resolvedUseProxy = useBuiltInProxy ?: existingSummary?.useBuiltInProxy ?: false
    val credentialPresent = when (credential) {
        is CredentialUpdate.Replace -> true
        CredentialUpdate.Clear -> false
        CredentialUpdate.Preserve -> existingSummary?.let { it.hasApiKey || it.hasVertexCredentials } ?: false
    }
    fun listItem(id: String) = ProviderListItem(
        id = id,
        name = name ?: protocolType.legacyDisplayName,
        baseUrl = baseUrl,
        model = model,
        protocolType = protocolType,
        hasApiKey = credentialPresent && protocolType !is ProtocolType.Google_VertexAI,
        hasVertexCredentials = credentialPresent && protocolType is ProtocolType.Google_VertexAI,
        useBuiltInProxy = resolvedUseProxy,
    )
    when (existingProviderId) {
        null -> {
            val mainConfig = providerManager.getProviderSummary(DEFAULT_PROVIDER_ID)
            if (mainConfig == null || (!mainConfig.hasApiKey && !mainConfig.hasVertexCredentials)) {
                providerManager.updateMainProvider(protocolType, baseUrl, credential, model, name, resolvedUseProxy)
                DEFAULT_PROVIDER_ID
            } else {
                val id = "extra_${UUID.randomUUID()}"
                providerManager.addProvider(listItem(id), credential)
                id
            }
        }
        DEFAULT_PROVIDER_ID -> {
            providerManager.updateMainProvider(protocolType, baseUrl, credential, model, name, resolvedUseProxy)
            existingProviderId
        }
        else -> {
            providerManager.updateExtraProvider(existingProviderId, listItem(existingProviderId), credential)
            existingProviderId
        }
    }
}

/** 跨端引导选模型探测：已知 chat/reasoning 直接放行，unknown 执行最小聊天请求确认端点兼容。 */
internal suspend fun verifySharedOnboardingModel(
    providerManager: ProviderManager,
    providerId: String,
    model: ModelInfo,
): ModelInfo? {
    val verified = verifyOnboardingModelCandidate(model) {
        withContext(Dispatchers.IO) {
            runOnboardingEndpointProbe {
                val resolved = when (val result = resolveOnboardingModelRoute(providerManager, providerId, model.id)) {
                    is ProviderResolution.Success -> result.value
                    is ProviderResolution.Failure -> throw IllegalStateException(result.reason.name)
                }
                val config = resolved.config
                val protocol = LlmProvider.builder()
                    .protocolType(config.protocolType)
                    .baseUrl(config.baseUrl)
                    .apiKey(config.apiKey)
                    .model(resolved.remoteModelId)
                    .serviceAccountJson(config.serviceAccountJson)
                    .projectId(config.projectId)
                    .location(config.location)
                    .useBuiltInProxy(config.useBuiltInProxy, resolved.providerId)
                    .build()
                protocol.sendPromptSync(
                    PromptRequest(
                        messages = listOf(
                            ProtocolMessage(
                                role = "user",
                                content = "Reply OK.",
                            ),
                        ),
                        model = resolved.remoteModelId,
                        maxTokens = null,
                        tools = null,
                        stream = false,
                        sessionId = "model-verify:${resolved.modelId}",
                    ),
                )
            }
        }
    }
    if (verified != null) {
        if (verified != model) providerManager.replaceModelFromInternalFlow(verified)
        if (providerId.isNotBlank()) {
            providerManager.recordProviderConnectionTest(providerId, ProviderConnectionProbeResult.Success)
        }
    }
    return verified
}

/**
 * 跨端首次引导主路由（Android 与桌面端共享单源码）：
 * - 直接消费 `OnboardingStateStore`、`ProviderManager`、`ProviderSettingsViewModel`、`IAgentRepository`、
 *   `SessionRepository`、`ChatStore` 与可选 `OnboardingRestoreBackend`；
 * - 桌面端传 `linuxSummary = null` / `linuxSlot = null` 时自动跳过 Linux 步骤（遵循 `store.linuxOffered = false`）。
 */
@Composable
fun SharedOnboardingRoute(
    store: OnboardingStateStore,
    languageSelection: OnboardingLanguageSelectionCoordinator,
    providerManager: ProviderManager,
    providerSettingsViewModel: ProviderSettingsViewModel,
    agentRepository: IAgentRepository,
    sessionRepository: SessionRepository,
    chatStore: ChatStore,
    onOpenFirstChat: (sessionId: String) -> Unit,
    onCompleteToMain: () -> Unit,
    modifier: Modifier = Modifier,
    restoreBackend: OnboardingRestoreBackend? = null,
    onRestoreCompleted: () -> Unit = onCompleteToMain,
    createAgentUseCase: CreateAgentUseCase = remember(agentRepository) { CreateAgentUseCase(agentRepository) },
    modelsOverride: List<ModelInfo>? = null,
    localInferenceAvailable: Boolean = LocalPlatformCapabilities.current.supportsLocalGgufInference,
    builtInProxyRunning: Boolean = false,
    onSaveProvider: OnboardingProviderSave? = null,
    onConnectLocal: (suspend (existingProviderId: String?) -> OnboardingConnectOutcome)? = null,
    onVerifyModel: (suspend (providerId: String, model: ModelInfo) -> ModelInfo?)? = null,
    onOpenLocalModels: () -> Unit = {},
    onOpenBuiltInProxy: () -> Unit = {},
    linuxSummary: OnboardingLinuxSummary? = null,
    onInstallLinux: () -> Unit = {},
    onSkipLinux: () -> Unit = {},
    onCancelLinux: () -> Unit = {},
    onRetryLinux: () -> Unit = {},
    onHideLinux: () -> Unit = {},
    onPlatformLinuxPackageToggle: ((Any, Boolean) -> Unit)? = null,
    linuxSlot: (@Composable () -> Unit)? = null,
    linuxSheetSlot: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
) {
    val onboarding by store.state.collectAsState()
    val providerModels by providerSettingsViewModel.providerModels.collectAsState()
    val scope = rememberCoroutineScope()

    var busy by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var connect by remember { mutableStateOf<OnboardingConnectStatus>(OnboardingConnectStatus.Idle) }
    var checkingModelId by remember { mutableStateOf<String?>(null) }
    var failedModelIds by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val restore = rememberSharedOnboardingRestore(
        store = store,
        backend = restoreBackend,
        onRestoreCompleted = onRestoreCompleted,
    )
    val actionFailed = stringResource(Res.string.onboarding_action_failed)
    val modelFailed = stringResource(Res.string.onboarding_model_probe_failed)

    val allModels = modelsOverride ?: providerModels
    val candidates = onboardingModelCandidates(allModels, onboarding.providerId)
    val hiddenCount = allModels.count { it.providerId == onboarding.providerId } - candidates.size

    suspend fun syncModels(providerId: String) {
        if (modelsOverride != null) return
        fetchingModels = true
        try {
            providerSettingsViewModel.syncProviderModels(providerId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 同步失败时界面退回空列表态，允许用户点击“刷新列表”或返回提供商重连。
        } finally {
            fetchingModels = false
        }
    }

    LaunchedEffect(onboarding.step) { errorMessage = null }
    LaunchedEffect(onboarding.step, onboarding.providerId) {
        val providerId = onboarding.providerId
        // 恢复到选模型步骤而本地还没有模型时补一次同步；连接成功时已经同步过。
        if (onboarding.step == OnboardingStep.MODEL && modelsOverride == null && providerId != null && candidates.isEmpty()) {
            syncModels(providerId)
        }
    }

    val providerSummary by produceState<ProviderSummary?>(null, onboarding.providerId, onboarding.step) {
        value = onboarding.providerId?.let { id -> providerSettingsViewModel.getProviderSummary(id) }
    }
    val providerName = providerSummary?.let { providerDisplayName(it.name, it.protocolType) }
    val agentName by produceState<String?>(null, onboarding.agentId) {
        value = onboarding.agentId?.let { agentRepository.getById(it)?.name }
    }
    val modelName = onboarding.modelId?.let { id -> allModels.firstOrNull { it.id == id }?.name ?: id }

    var lastConnectProbe by remember { mutableStateOf<ProviderConnectionProbeResult?>(null) }
    val finishConnect: suspend (OnboardingConnectOutcome) -> Unit = { outcome ->
        if (outcome is OnboardingConnectOutcome.Connected) {
            providerSettingsViewModel.recordProviderConnectionTest(
                outcome.providerId,
                lastConnectProbe ?: ProviderConnectionProbeResult.Success,
            )
            connect = OnboardingConnectStatus.Connected
            if (modelsOverride == null) syncModels(outcome.providerId)
            store.recordProviderConnected(outcome.providerId)
            connect = OnboardingConnectStatus.Idle
            failedModelIds = emptySet()
        } else {
            connect = OnboardingConnectStatus.Problem(outcome)
        }
    }
    val save: OnboardingProviderSave = onSaveProvider ?: { existing, protocol, baseUrl, credential, model, name, useBuiltInProxy ->
        saveSharedProviderConfiguration(
            providerManager = providerManager,
            existingProviderId = existing,
            protocolType = protocol,
            baseUrl = baseUrl,
            credential = credential,
            model = model,
            name = name,
            useBuiltInProxy = useBuiltInProxy,
        )
    }

    val actions = OnboardingActions(
        onLanguageSelected = { code ->
            if (!busy) {
                busy = true
                languageSelection.select(code)
                busy = false
            }
        },
        onInstallLinux = onInstallLinux,
        onSkipLinux = onSkipLinux,
        onCancelLinux = onCancelLinux,
        onRetryLinux = onRetryLinux,
        onHideLinux = onHideLinux,
        onPlatformLinuxPackageToggle = onPlatformLinuxPackageToggle,
        onConnect = { draft ->
            if (connect != OnboardingConnectStatus.Connecting) {
                connect = OnboardingConnectStatus.Connecting
                lastConnectProbe = null
                scope.launch {
                    finishConnect(
                        connectOnboardingProvider(
                            draft = draft,
                            existingProviderId = onboarding.providerId,
                            probe = { config ->
                                withContext(Dispatchers.IO) {
                                    try {
                                        ProviderConnectionProbe.processScoped.probe(config).also {
                                            lastConnectProbe = it
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        ProviderConnectionProbeResult.Failure(ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE)
                                    }
                                }
                            },
                            save = save,
                            readSummary = providerSettingsViewModel::getProviderSummary,
                        ),
                    )
                }
            }
        },
        onConnectLocal = {
            val localConnector = onConnectLocal
            if (localConnector != null && connect != OnboardingConnectStatus.Connecting) {
                connect = OnboardingConnectStatus.Connecting
                lastConnectProbe = ProviderConnectionProbeResult.Success
                scope.launch {
                    finishConnect(localConnector(onboarding.providerId))
                }
            }
        },
        onOpenLocalModels = onOpenLocalModels,
        onOpenBuiltInProxy = onOpenBuiltInProxy,
        onBackToProvider = {
            if (!busy) {
                connect = OnboardingConnectStatus.Idle
                store.returnToProvider()
            }
        },
        onUseModel = { modelId ->
            val model = candidates.firstOrNull { it.id == modelId }
            if (model != null && checkingModelId == null && !busy) {
                checkingModelId = modelId
                errorMessage = null
                scope.launch {
                    val providerId = onboarding.providerId.orEmpty()
                    val verified = onVerifyModel?.invoke(providerId, model)
                        ?: verifySharedOnboardingModel(providerManager, providerId, model)
                    if (verified == null) {
                        failedModelIds = failedModelIds + modelId
                        errorMessage = modelFailed
                    } else {
                        if (!verified.enabled) providerSettingsViewModel.updateModel(verified.copy(enabled = true))
                        store.selectModel(verified.id)
                    }
                    checkingModelId = null
                }
            }
        },
        onRefreshModels = {
            failedModelIds = emptySet()
            errorMessage = null
            onboarding.providerId?.let { providerId ->
                scope.launch { syncModels(providerId) }
            }
        },
        onBackToModel = { if (!busy) store.returnToModel() },
        onCreateAgent = { name ->
            if (!busy) {
                busy = true
                errorMessage = null
                scope.launch {
                    runCatching {
                        val modelId = requireNotNull(onboarding.modelId?.takeIf { it.isNotBlank() }) { "首次引导尚未选择模型" }
                        createOnboardingAgentSession(
                            modelId = modelId,
                            createAgent = {
                                createAgentUseCase(name = name, description = "", modelId = modelId, systemPrompt = "").id
                            },
                            newSessionId = IdGenerator::session,
                            createSession = sessionRepository::create,
                            loadSession = sessionRepository::getById,
                            deleteSession = sessionRepository::delete,
                            deleteAgent = agentRepository::delete,
                            upsertSessionInMemory = chatStore::upsertSession,
                            removeSessionInMemory = chatStore::removeSession,
                            recordCheckpoint = store::recordAgentCreated,
                        )
                    }.onFailure { failure ->
                        if (failure is CancellationException) throw failure
                        errorMessage = actionFailed
                    }
                    busy = false
                }
            }
        },
        onStartChat = {
            if (!busy) {
                val sessionId = onboarding.sessionId
                if (sessionId.isNullOrBlank()) {
                    store.skipToCompleted()
                    onCompleteToMain()
                } else {
                    busy = true
                    scope.launch {
                        val exists = withContext(Dispatchers.IO) {
                            sessionRepository.getById(sessionId) != null
                        }
                        withContext(Dispatchers.Main.immediate) {
                            busy = false
                            if (exists) {
                                onOpenFirstChat(sessionId)
                            } else {
                                store.skipToCompleted()
                                onCompleteToMain()
                            }
                        }
                    }
                }
            }
        },
        onSkipOnboarding = {
            if (!busy) {
                store.skipToCompleted()
                onCompleteToMain()
            }
        },
        onOpenRestore = restore.open,
        restore = restore.actions,
    )

    OnboardingScreen(
        state = OnboardingUiState(
            step = onboarding.step,
            linux = linuxSummary,
            localInferenceAvailable = localInferenceAvailable,
            builtInProxyRunning = builtInProxyRunning,
            connect = connect,
            models = candidates,
            hiddenModelCount = hiddenCount.coerceAtLeast(0),
            modelsLoading = fetchingModels,
            checkingModelId = checkingModelId,
            failedModelIds = failedModelIds,
            providerName = providerName,
            modelName = modelName,
            agentName = agentName,
            busy = busy,
            errorMessage = errorMessage,
            // 恢复入口只在第一个配置步骤；离开该步骤时面板随之关闭。
            restore = restore.state?.takeIf { onboarding.step == onboardingRestoreStep(store.linuxOffered) },
            restoreAvailable = restoreBackend != null,
        ),
        actions = actions,
        modifier = modifier,
        linuxSlot = linuxSlot,
        linuxSheetSlot = linuxSheetSlot,
    )
}
