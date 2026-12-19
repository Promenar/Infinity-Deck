package com.promenar.infinity.ui.settings

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.core.design.R as DesignR
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.SessionHeaderPolicy
import com.promenar.infinity.data.proxy.BuiltInProxyUnavailableException
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.remote.protocol.iconRes
import com.promenar.infinity.data.remote.protocol.iconResource
import com.promenar.infinity.data.remote.protocol.labelRes
import com.promenar.infinity.data.remote.protocol.labelResource
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbe
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeFailure
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import com.promenar.infinity.data.tailnet.TailnetEndpoints
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.design.resources.Res as DesignRes
import com.promenar.infinity.resources.Res
import com.promenar.infinity.design.resources.ic_provider_anthropic
import com.promenar.infinity.design.resources.ic_provider_baichuan
import com.promenar.infinity.design.resources.ic_provider_cohere
import com.promenar.infinity.design.resources.ic_provider_custom
import com.promenar.infinity.design.resources.ic_provider_deepseek
import com.promenar.infinity.design.resources.ic_provider_doubao
import com.promenar.infinity.design.resources.ic_provider_gemini
import com.promenar.infinity.design.resources.ic_provider_kimi
import com.promenar.infinity.design.resources.ic_provider_local
import com.promenar.infinity.design.resources.ic_provider_minimax
import com.promenar.infinity.design.resources.ic_provider_mistral
import com.promenar.infinity.design.resources.ic_provider_openai
import com.promenar.infinity.design.resources.ic_provider_opencode
import com.promenar.infinity.design.resources.ic_provider_openrouter
import com.promenar.infinity.design.resources.ic_provider_qwen
import com.promenar.infinity.design.resources.ic_provider_siliconflow
import com.promenar.infinity.design.resources.ic_provider_xai
import com.promenar.infinity.design.resources.ic_provider_yi
import com.promenar.infinity.design.resources.ic_provider_zhipu
import com.promenar.infinity.resources.provider_badge_free_daily
import com.promenar.infinity.resources.provider_badge_free_models
import com.promenar.infinity.resources.provider_badge_free_tier
import com.promenar.infinity.resources.provider_badge_free_trial
import com.promenar.infinity.resources.provider_badge_one_click
import com.promenar.infinity.resources.provider_badge_payg
import com.promenar.infinity.resources.provider_badge_starter_credit
import com.promenar.infinity.resources.provider_preset_ark_coding
import com.promenar.infinity.resources.provider_preset_ark_media
import com.promenar.infinity.resources.provider_preset_baichuan
import com.promenar.infinity.resources.provider_preset_bailian_coding
import com.promenar.infinity.resources.provider_preset_custom
import com.promenar.infinity.resources.provider_preset_kimi_coding
import com.promenar.infinity.resources.provider_preset_local
import com.promenar.infinity.resources.provider_preset_minimax_token_plan
import com.promenar.infinity.resources.provider_preset_modelscope
import com.promenar.infinity.resources.provider_preset_qwen
import com.promenar.infinity.resources.provider_preset_siliconflow
import com.promenar.infinity.resources.provider_preset_zhipu
import com.promenar.infinity.resources.provider_preset_zhipu_coding
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.OpenRouterOAuthUiState
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.isDefaultProviderName
import com.promenar.infinity.ui.common.openExternalBrowserUrl
import com.promenar.infinity.ui.common.rememberOpenRouterOAuthController
import com.promenar.infinity.ui.testing.UiTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

actual enum class ProviderPresetBadge(
    actual val labelResource: StringResource,
    @param:StringRes val labelRes: Int,
    actual val tone: ProviderBadgeTone,
) {
    ONE_CLICK_OAUTH(Res.string.provider_badge_one_click, R.string.provider_badge_one_click, ProviderBadgeTone.PRIMARY),
    FREE_MODELS(Res.string.provider_badge_free_models, R.string.provider_badge_free_models, ProviderBadgeTone.SUCCESS),
    FREE_TIER(Res.string.provider_badge_free_tier, R.string.provider_badge_free_tier, ProviderBadgeTone.SUCCESS),
    FREE_DAILY(Res.string.provider_badge_free_daily, R.string.provider_badge_free_daily, ProviderBadgeTone.SUCCESS),
    NEW_USER_TRIAL(Res.string.provider_badge_free_trial, R.string.provider_badge_free_trial, ProviderBadgeTone.SUCCESS),
    STARTER_CREDIT(Res.string.provider_badge_starter_credit, R.string.provider_badge_starter_credit, ProviderBadgeTone.SUCCESS),
    DIRECT_PAYG(Res.string.provider_badge_payg, R.string.provider_badge_payg, ProviderBadgeTone.NEUTRAL),
}

/** Android 非组合兼容重载：保留 `ProviderPreset.label(Resources)` 供单测与 Android 路由层调用。 */
fun ProviderPreset.label(resources: Resources): String =
    labelRes?.let(::composePresetStringToAndroidRes)?.let(resources::getString) ?: name

/** Android 兼容工厂重载：保留 `@StringRes Int` 签名供仪器测试与未迁移调用方构造自定义预设。 */
fun ProviderPreset(
    name: String,
    protocolType: ProtocolType,
    defaultBaseUrl: String,
    @DrawableRes iconRes: Int? = null,
    @StringRes labelRes: Int,
    category: ProviderPresetCategory = ProviderPresetCategory.OFFICIAL_CLOUD,
    variants: List<ProviderPresetVariant> = emptyList(),
    region: ProviderPresetRegion = ProviderPresetRegion.GLOBAL,
    badges: List<ProviderPresetBadge> = emptyList(),
    consoleKeyUrl: String? = null,
    supportsOAuth: Boolean = false,
    needsProxyInChinaMainland: Boolean = false,
): ProviderPreset = ProviderPreset(
    name = name,
    protocolType = protocolType,
    defaultBaseUrl = defaultBaseUrl,
    iconRes = iconRes?.let(::androidPresetDrawableToCompose),
    labelRes = androidPresetStringToCompose(labelRes),
    category = category,
    variants = variants,
    region = region,
    badges = badges,
    consoleKeyUrl = consoleKeyUrl,
    supportsOAuth = supportsOAuth,
    needsProxyInChinaMainland = needsProxyInChinaMainland,
)

@StringRes
private fun composePresetStringToAndroidRes(res: StringResource): Int? = when (res) {
    Res.string.provider_preset_qwen -> R.string.provider_preset_qwen
    Res.string.provider_preset_zhipu -> R.string.provider_preset_zhipu
    Res.string.provider_preset_ark_media -> R.string.provider_preset_ark_media
    Res.string.provider_preset_baichuan -> R.string.provider_preset_baichuan
    Res.string.provider_preset_bailian_coding -> R.string.provider_preset_bailian_coding
    Res.string.provider_preset_zhipu_coding -> R.string.provider_preset_zhipu_coding
    Res.string.provider_preset_minimax_token_plan -> R.string.provider_preset_minimax_token_plan
    Res.string.provider_preset_kimi_coding -> R.string.provider_preset_kimi_coding
    Res.string.provider_preset_ark_coding -> R.string.provider_preset_ark_coding
    Res.string.provider_preset_siliconflow -> R.string.provider_preset_siliconflow
    Res.string.provider_preset_modelscope -> R.string.provider_preset_modelscope
    Res.string.provider_preset_local -> R.string.provider_preset_local
    Res.string.provider_preset_custom -> R.string.provider_preset_custom
    else -> ProtocolType.entries.firstOrNull { it.labelResource == res }?.labelRes
}

private fun androidPresetStringToCompose(@StringRes resId: Int): StringResource? = when (resId) {
    R.string.provider_preset_qwen -> Res.string.provider_preset_qwen
    R.string.provider_preset_zhipu -> Res.string.provider_preset_zhipu
    R.string.provider_preset_ark_media -> Res.string.provider_preset_ark_media
    R.string.provider_preset_baichuan -> Res.string.provider_preset_baichuan
    R.string.provider_preset_bailian_coding -> Res.string.provider_preset_bailian_coding
    R.string.provider_preset_zhipu_coding -> Res.string.provider_preset_zhipu_coding
    R.string.provider_preset_minimax_token_plan -> Res.string.provider_preset_minimax_token_plan
    R.string.provider_preset_kimi_coding -> Res.string.provider_preset_kimi_coding
    R.string.provider_preset_ark_coding -> Res.string.provider_preset_ark_coding
    R.string.provider_preset_siliconflow -> Res.string.provider_preset_siliconflow
    R.string.provider_preset_modelscope -> Res.string.provider_preset_modelscope
    R.string.provider_preset_local -> Res.string.provider_preset_local
    R.string.provider_preset_custom -> Res.string.provider_preset_custom
    else -> ProtocolType.entries.firstOrNull { it.labelRes == resId }?.labelResource
}

private fun androidPresetDrawableToCompose(@DrawableRes resId: Int): DrawableResource? = when (resId) {
    DesignR.drawable.ic_provider_openai -> DesignRes.drawable.ic_provider_openai
    DesignR.drawable.ic_provider_deepseek -> DesignRes.drawable.ic_provider_deepseek
    DesignR.drawable.ic_provider_anthropic -> DesignRes.drawable.ic_provider_anthropic
    DesignR.drawable.ic_provider_gemini -> DesignRes.drawable.ic_provider_gemini
    DesignR.drawable.ic_provider_kimi -> DesignRes.drawable.ic_provider_kimi
    DesignR.drawable.ic_provider_qwen -> DesignRes.drawable.ic_provider_qwen
    DesignR.drawable.ic_provider_zhipu -> DesignRes.drawable.ic_provider_zhipu
    DesignR.drawable.ic_provider_doubao -> DesignRes.drawable.ic_provider_doubao
    DesignR.drawable.ic_provider_minimax -> DesignRes.drawable.ic_provider_minimax
    DesignR.drawable.ic_provider_xai -> DesignRes.drawable.ic_provider_xai
    DesignR.drawable.ic_provider_baichuan -> DesignRes.drawable.ic_provider_baichuan
    DesignR.drawable.ic_provider_mistral -> DesignRes.drawable.ic_provider_mistral
    DesignR.drawable.ic_provider_opencode -> DesignRes.drawable.ic_provider_opencode
    DesignR.drawable.ic_provider_openrouter -> DesignRes.drawable.ic_provider_openrouter
    DesignR.drawable.ic_provider_siliconflow -> DesignRes.drawable.ic_provider_siliconflow
    DesignR.drawable.ic_provider_local -> DesignRes.drawable.ic_provider_local
    DesignR.drawable.ic_provider_custom -> DesignRes.drawable.ic_provider_custom
    DesignR.drawable.ic_provider_cohere -> DesignRes.drawable.ic_provider_cohere
    DesignR.drawable.ic_provider_yi -> DesignRes.drawable.ic_provider_yi
    else -> ProtocolType.entries.firstOrNull { it.iconRes == resId }?.iconResource
}

private data class AndroidProviderFormApiSourceExt(
    val apiSource: ProviderApiSourceState?,
    val tailnetInfo: ProviderTailnetInfo = ProviderTailnetInfo(),
    val useBuiltInProxy: Boolean = false,
    val builtInProxyInfo: ProviderBuiltInProxyInfo = ProviderBuiltInProxyInfo(),
)

private data class AndroidProviderFormActionExt(
    val onApiSourceSelected: (ProviderApiSource) -> Unit = {},
    val onUseBuiltInProxyChange: (Boolean) -> Unit = {},
    val onTailnetPeerSelected: (TailnetPeer) -> Unit = {},
    val onOpenTailscaleSettings: () -> Unit = {},
    val onOpenBuiltInProxySettings: () -> Unit = {},
)

/** Android 兼容工厂：保留带 Tailscale/BuiltInProxy 参数的 `ProviderFormUiState(...)` 构造签名供截图测试与实验室复用。 */
internal fun ProviderFormUiState(
    isEditing: Boolean = false,
    isExistingProvider: Boolean = false,
    name: String = "",
    selectedPreset: ProviderPreset = PROVIDER_PRESETS.first(),
    availablePresets: List<ProviderPreset> = PROVIDER_PRESETS,
    presetMenuExpanded: Boolean = false,
    baseUrl: String = PROVIDER_PRESETS.first().defaultBaseUrl,
    secretInput: String = "",
    hasStoredCredential: Boolean = false,
    localProtocol: ProtocolType = ProtocolType.Generic_OpenAI_Compat,
    variantProtocol: ProtocolType? = null,
    protocolMenuExpanded: Boolean = false,
    usesVertexCredential: Boolean = false,
    isLocal: Boolean = false,
    endpointValid: Boolean = true,
    protocolUnsupported: Boolean = false,
    legacyMigrationBlocked: Boolean = false,
    credentialKindMismatch: Boolean = false,
    unavailableLocalConfiguration: Boolean = false,
    connectionTestState: ProviderConnectionTestState = ProviderConnectionTestState.Idle,
    connectionTestFailureMessage: String? = null,
    isSaving: Boolean = false,
    saveFailed: Boolean = false,
    sessionHeadersEnabled: Boolean = false,
    sessionHeaderName: String = SessionHeaderPolicy.DEFAULT_NAME,
    sessionHeaderNameValid: Boolean = true,
    apiSource: ProviderApiSourceState?,
    tailnetInfo: ProviderTailnetInfo = ProviderTailnetInfo(),
    useBuiltInProxy: Boolean = false,
    builtInProxyInfo: ProviderBuiltInProxyInfo = ProviderBuiltInProxyInfo(),
    openRouterOAuthState: OpenRouterOAuthUiState = OpenRouterOAuthUiState.Idle,
    deleteEntry: UnavailableReasons.ProviderDeleteEntry = UnavailableReasons.ProviderDeleteEntry.HIDDEN,
): ProviderFormUiState = ProviderFormUiState(
    isEditing = isEditing,
    isExistingProvider = isExistingProvider,
    name = name,
    selectedPreset = selectedPreset,
    availablePresets = availablePresets,
    presetMenuExpanded = presetMenuExpanded,
    baseUrl = baseUrl,
    secretInput = secretInput,
    hasStoredCredential = hasStoredCredential,
    localProtocol = localProtocol,
    variantProtocol = variantProtocol,
    protocolMenuExpanded = protocolMenuExpanded,
    usesVertexCredential = usesVertexCredential,
    isLocal = isLocal,
    endpointValid = endpointValid,
    protocolUnsupported = protocolUnsupported,
    legacyMigrationBlocked = legacyMigrationBlocked,
    credentialKindMismatch = credentialKindMismatch,
    unavailableLocalConfiguration = unavailableLocalConfiguration,
    connectionTestState = connectionTestState,
    connectionTestFailureMessage = connectionTestFailureMessage,
    isSaving = isSaving,
    saveFailed = saveFailed,
    sessionHeadersEnabled = sessionHeadersEnabled,
    sessionHeaderName = sessionHeaderName,
    sessionHeaderNameValid = sessionHeaderNameValid,
    useBuiltInProxy = useBuiltInProxy,
    openRouterOAuthState = openRouterOAuthState,
    deleteEntry = deleteEntry,
    platformApiSourceExt = AndroidProviderFormApiSourceExt(
        apiSource = apiSource,
        tailnetInfo = tailnetInfo,
        useBuiltInProxy = useBuiltInProxy,
        builtInProxyInfo = builtInProxyInfo,
    ),
)

/** Android 兼容工厂：保留带 Tailnet/Proxy 回调的 `ProviderFormActions(...)` 构造签名供实验室与 Android 表单使用。 */
internal fun ProviderFormActions(
    onBack: () -> Unit = {},
    onPresetMenuExpandedChange: (Boolean) -> Unit = {},
    onPresetSelected: (ProviderPreset) -> Unit = {},
    onVariantSelected: (ProviderPresetVariant) -> Unit = {},
    onNameChange: (String) -> Unit = {},
    onBaseUrlChange: (String) -> Unit = {},
    onSecretChange: (String) -> Unit = {},
    onRevealSecret: suspend () -> CharArray? = { null },
    onClearSecret: () -> Unit = {},
    onProtocolSelected: (ProtocolType) -> Unit = {},
    onProtocolMenuExpandedChange: (Boolean) -> Unit = {},
    onTestConnection: () -> Unit = {},
    onSave: () -> Unit = {},
    onSessionHeadersEnabled: (Boolean) -> Unit = {},
    onSessionHeaderName: (String) -> Unit = {},
    onLocalPrimaryAction: () -> Unit = {},
    onApiSourceSelected: (ProviderApiSource) -> Unit = {},
    onUseBuiltInProxyChange: (Boolean) -> Unit = {},
    onTailnetPeerSelected: (TailnetPeer) -> Unit,
    onOpenTailscaleSettings: () -> Unit = {},
    onOpenBuiltInProxySettings: () -> Unit = {},
    onStartOpenRouterOAuth: () -> Unit = {},
    onRetryOpenRouterOAuth: () -> Unit = {},
    onReopenOpenRouterOAuth: () -> Unit = {},
    onCancelOpenRouterOAuth: () -> Unit = {},
    onOpenConsoleKeyUrl: ((String) -> Unit)? = null,
    onDelete: () -> Unit = {},
): ProviderFormActions = ProviderFormActions(
    onBack = onBack,
    onPresetMenuExpandedChange = onPresetMenuExpandedChange,
    onPresetSelected = onPresetSelected,
    onVariantSelected = onVariantSelected,
    onNameChange = onNameChange,
    onBaseUrlChange = onBaseUrlChange,
    onSecretChange = onSecretChange,
    onRevealSecret = onRevealSecret,
    onClearSecret = onClearSecret,
    onProtocolSelected = onProtocolSelected,
    onProtocolMenuExpandedChange = onProtocolMenuExpandedChange,
    onTestConnection = onTestConnection,
    onSave = onSave,
    onSessionHeadersEnabled = onSessionHeadersEnabled,
    onSessionHeaderName = onSessionHeaderName,
    onLocalPrimaryAction = onLocalPrimaryAction,
    onOpenBuiltInProxySettings = onOpenBuiltInProxySettings,
    onStartOpenRouterOAuth = onStartOpenRouterOAuth,
    onRetryOpenRouterOAuth = onRetryOpenRouterOAuth,
    onReopenOpenRouterOAuth = onReopenOpenRouterOAuth,
    onCancelOpenRouterOAuth = onCancelOpenRouterOAuth,
    onOpenConsoleKeyUrl = onOpenConsoleKeyUrl,
    onDelete = onDelete,
    platformActionExt = AndroidProviderFormActionExt(
        onApiSourceSelected = onApiSourceSelected,
        onUseBuiltInProxyChange = onUseBuiltInProxyChange,
        onTailnetPeerSelected = onTailnetPeerSelected,
        onOpenTailscaleSettings = onOpenTailscaleSettings,
        onOpenBuiltInProxySettings = onOpenBuiltInProxySettings,
    ),
)

@Composable
internal actual fun DefaultProviderFormApiSourceSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
) {
    val ext = state.platformApiSourceExt as? AndroidProviderFormApiSourceExt ?: return
    val source = ext.apiSource ?: return
    val actionExt = actions.platformActionExt as? AndroidProviderFormActionExt ?: AndroidProviderFormActionExt(
        onOpenBuiltInProxySettings = actions.onOpenBuiltInProxySettings,
    )
    ProviderApiSourceRows(
        source = source,
        tailnet = ext.tailnetInfo,
        onSourceSelected = actionExt.onApiSourceSelected,
        onOpenTailscaleSettings = actionExt.onOpenTailscaleSettings,
        useBuiltInProxy = ext.useBuiltInProxy,
        builtInProxy = ext.builtInProxyInfo,
        onUseBuiltInProxyChange = actionExt.onUseBuiltInProxyChange,
        onOpenBuiltInProxySettings = actionExt.onOpenBuiltInProxySettings,
    )
    InfinityGroupDivider()
}

@Composable
internal actual fun DefaultProviderFormTailnetPeerSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    initialPeerPickerOpen: Boolean,
) {
    val ext = state.platformApiSourceExt as? AndroidProviderFormApiSourceExt ?: return
    val tailnet = ext.apiSource?.selected == ProviderApiSource.TAILNET
    if (!tailnet || selectableTailnetPeers(ext.tailnetInfo.peers).isEmpty()) return
    val actionExt = actions.platformActionExt as? AndroidProviderFormActionExt ?: AndroidProviderFormActionExt()
    TailnetPeerPicker(
        peers = ext.tailnetInfo.peers,
        baseUrl = state.baseUrl,
        onPeerSelected = actionExt.onTailnetPeerSelected,
        initialOpen = initialPeerPickerOpen,
    )
    InfinityGroupDivider()
}

@Composable
internal actual fun DefaultProviderFormAddressHintSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
) {
    val ext = state.platformApiSourceExt as? AndroidProviderFormApiSourceExt ?: return
    val hint = ext.apiSource?.hint ?: return
    val actionExt = actions.platformActionExt as? AndroidProviderFormActionExt ?: AndroidProviderFormActionExt()
    ProviderAddressHint(hint = hint, onSourceSelected = actionExt.onApiSourceSelected)
}

/** Android NavGraph 顶层入口薄壳：装配 Tailscale、内置代理、本地推理门控与 [SettingsViewModel]。 */
@Composable
fun ProviderFormScreen(
    providerId: String? = null,
    onNavigateBack: () -> Unit,
    onOpenTailscaleSettings: () -> Unit = {},
    onOpenBuiltInProxySettings: () -> Unit = {},
    onNavigateToModels: () -> Unit = {},
    onNavigateToLocalModels: () -> Unit = {},
    onSave: suspend (ProtocolType, String, CredentialUpdate, String, String?, Boolean) -> String = { _, _, _, _, _, _ -> "" },
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val platformUiActions = LocalPlatformUiActions.current
    val app = context.applicationContext as InfinityApplication
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app))
    val availableProviderPresets = remember(app.localInferenceRuntimeGate.isAvailable) {
        if (app.localInferenceRuntimeGate.isAvailable) {
            PROVIDER_PRESETS
        } else {
            PROVIDER_PRESETS.filterNot { it.protocolType is ProtocolType.Local }
        }
    }
    var sessionHeadersEnabled by remember { mutableStateOf(false) }
    var sessionHeaderName by remember { mutableStateOf(SessionHeaderPolicy.DEFAULT_NAME) }
    var name by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(availableProviderPresets.first()) }
    var presetMenuExpanded by remember { mutableStateOf(false) }
    var baseUrl by remember { mutableStateOf(PROVIDER_PRESETS.first().defaultBaseUrl) }
    var secretInput by remember { mutableStateOf("") }
    var credentialUpdate by remember { mutableStateOf<CredentialUpdate>(CredentialUpdate.Preserve) }
    var hasCredential by remember { mutableStateOf(false) }
    var originalUsesVertex by remember { mutableStateOf<Boolean?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var unavailableLocalConfiguration by remember { mutableStateOf(false) }
    var localProtocol by remember { mutableStateOf<ProtocolType>(ProtocolType.Generic_OpenAI_Compat) }
    var variantProtocol by remember { mutableStateOf<ProtocolType?>(null) }
    var protocolMenuExpanded by remember { mutableStateOf(false) }
    var connectionTestState by remember { mutableStateOf(ProviderConnectionTestState.Idle) }
    var connectionTestFailureMessage by remember { mutableStateOf<String?>(null) }
    var legacyUnsupportedProtocol by remember { mutableStateOf<ProtocolType?>(null) }
    var recoveringUnknownProtocol by remember { mutableStateOf(false) }
    // API 源不保存：未手动切换时跟随地址自动识别。
    var manualApiSource by remember { mutableStateOf<ProviderApiSource?>(null) }
    var useBuiltInProxy by remember { mutableStateOf(false) }
    // 新建提供商时测试结果在保存拿到 ID 后再记录；编辑时记录载入时的连接参数，用于判断保存是否改了连接。
    var lastProbeResult by remember { mutableStateOf<ProviderConnectionProbeResult?>(null) }
    var loadedConnection by remember { mutableStateOf<Triple<ProtocolType, String, Boolean>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val tailnetState by app.tailnetManager.state.collectAsStateWithLifecycle()
    val proxyState by app.builtInProxyManager.state.collectAsStateWithLifecycle()
    val noticeController = LocalInfinityNoticeController.current
    val oauthFilledMsg = stringResource(R.string.oauth_openrouter_success_filled)
    val openRouterOAuth = rememberOpenRouterOAuthController { apiKey ->
        secretInput = apiKey
        credentialUpdate = CredentialUpdate.Replace(apiKey)
        connectionTestState = ProviderConnectionTestState.Idle
        connectionTestFailureMessage = null
        if (proxyState.running) useBuiltInProxy = true
        noticeController?.show(severity = InfinityNoticeSeverity.SUCCESS, message = oauthFilledMsg)
    }
    val connectionProbe = ProviderConnectionProbe.processScoped
    val scope = rememberCoroutineScope()

    LaunchedEffect(providerId) {
        if (providerId != null) {
            val headerSettings = viewModel.getProviderSessionHeaders(providerId)
            sessionHeadersEnabled = headerSettings.enabled
            sessionHeaderName = headerSettings.name
            val config = viewModel.getProviderSummary(providerId)
            if (config != null) {
                unavailableLocalConfiguration =
                    config.protocolType is ProtocolType.Local && !app.localInferenceRuntimeGate.isAvailable
                name = config.name.takeUnless(::isDefaultProviderName).orEmpty()
                baseUrl = config.baseUrl
                useBuiltInProxy = config.useBuiltInProxy
                hasCredential = config.hasApiKey || config.hasVertexCredentials
                originalUsesVertex = config.hasVertexCredentials
                legacyUnsupportedProtocol = config.protocolType.takeIf(::isRetiredProviderProtocol)
                val matched = matchProviderPreset(availableProviderPresets, config.protocolType, config.baseUrl)
                selectedPreset = when {
                    matched != null -> matched
                    legacyUnsupportedProtocol != null -> ProviderPreset(
                        name = config.protocolType.persistedId,
                        protocolType = config.protocolType,
                        defaultBaseUrl = config.baseUrl,
                        iconRes = config.protocolType.iconResource,
                        labelRes = config.protocolType.labelResource,
                    )
                    else -> availableProviderPresets.last()
                }
                if (selectedPreset.name == "Custom") {
                    localProtocol = config.protocolType.takeUnless {
                        it is ProtocolType.Local && !app.localInferenceRuntimeGate.isAvailable
                    } ?: ProtocolType.Generic_OpenAI_Compat
                    variantProtocol = null
                } else if (config.protocolType != selectedPreset.protocolType) {
                    variantProtocol = config.protocolType
                } else {
                    variantProtocol = null
                }
                loadedConnection = Triple(config.protocolType, config.baseUrl, config.useBuiltInProxy)
            } else {
                viewModel.getUnsupportedProviderSummary(providerId)?.let { unsupported ->
                    recoveringUnknownProtocol = true
                    name = unsupported.name.takeUnless(::isDefaultProviderName).orEmpty()
                    baseUrl = unsupported.baseUrl
                    hasCredential = unsupported.hasApiKey || unsupported.hasVertexCredentials
                    originalUsesVertex = when {
                        unsupported.hasVertexCredentials && !unsupported.hasApiKey -> true
                        unsupported.hasApiKey && !unsupported.hasVertexCredentials -> false
                        else -> null
                    }
                    selectedPreset = availableProviderPresets.last { it.name == "Custom" }
                    localProtocol = ProtocolType.Generic_OpenAI_Compat
                }
            }
        }
    }

    val effectiveProtocol = when {
        selectedPreset.name == "Custom" -> localProtocol
        variantProtocol != null -> variantProtocol!!
        else -> selectedPreset.protocolType
    }
    val endpointValid = isProviderEndpointAllowed(effectiveProtocol, baseUrl)
    val protocolUnsupported = isRetiredProviderProtocol(effectiveProtocol)
    val legacyMigrationBlocked = requiresLegacyCredentialMigration(
        legacyProtocol = legacyUnsupportedProtocol != null || recoveringUnknownProtocol,
        hasStoredCredential = hasCredential,
        credentialUpdate = credentialUpdate,
    )
    val selectedUsesVertex = effectiveProtocol is ProtocolType.Google_VertexAI
    val apiSource = if (effectiveProtocol is ProtocolType.Local) null
        else providerApiSourceState(baseUrl, manualApiSource, tailnetState)
    val showsTailnet = apiSource?.selected == ProviderApiSource.TAILNET
    val effectiveUseBuiltInProxy = useBuiltInProxy && apiSource?.selected == ProviderApiSource.PUBLIC
    val activeProxyNodeName = proxyState.activeNode?.let { id -> proxyState.nodes.firstOrNull { it.id == id }?.name }
    LaunchedEffect(showsTailnet, tailnetState.phase) {
        // 设备列表在设置页之外不会主动刷新；切到 Tailscale 内网时取一次最新节点。
        if (showsTailnet && tailnetState.phase == TailnetPhase.RUNNING) {
            // 刷新失败只是沿用旧列表；离开页面时的取消必须继续向上传递。
            try {
                app.tailnetManager.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }
    val credentialKindMismatch = hasCredential && credentialUpdate is CredentialUpdate.Preserve &&
        originalUsesVertex != null && originalUsesVertex != selectedUsesVertex

    val sessionHeaderNameValid = (!sessionHeadersEnabled && sessionHeaderName.isEmpty()) ||
        SessionHeaderPolicy.isValidName(sessionHeaderName)
    val saveWithSessionHeaders: suspend (ProtocolType, String, CredentialUpdate, String, String?) -> String =
        { protocol, url, credential, model, providerName ->
            check(sessionHeaderNameValid) { "会话请求头名称无效" }
            val savedEnabled = sessionHeadersEnabled
            val savedName = sessionHeaderName
            val savedProxy = effectiveUseBuiltInProxy
            val savedId = onSave(protocol, url, credential, model, providerName, savedProxy)
            viewModel.saveProviderSessionHeaders(savedId, savedEnabled, savedName)
            savedId
        }
    val launchSave: () -> Unit = {
        if (!isSaving && connectionTestState != ProviderConnectionTestState.Testing &&
            endpointValid && !protocolUnsupported && !legacyMigrationBlocked && !credentialKindMismatch && sessionHeaderNameValid
        ) {
            isSaving = true
            saveFailed = false
            scope.launch {
                try {
                    val testedCurrentInput = connectionTestState != ProviderConnectionTestState.Idle
                    val connectionChanged = loadedConnection != Triple(effectiveProtocol, baseUrl, effectiveUseBuiltInProxy) ||
                        credentialUpdate !is CredentialUpdate.Preserve
                    val savedId = saveWithSessionHeaders(
                        effectiveProtocol,
                        baseUrl,
                        credentialUpdate,
                        "",
                        name.ifBlank { null },
                    )
                    if (providerId == null && testedCurrentInput) {
                        lastProbeResult?.let { viewModel.recordProviderConnectionTest(savedId, it) }
                    } else if (providerId != null && !testedCurrentInput && connectionChanged) {
                        // 连接参数已变而没有重新测试：旧的测试结果不再代表当前配置。
                        viewModel.clearProviderConnectionTest(savedId)
                    }
                    if (providerId != null) {
                        onNavigateToModels()
                    } else {
                        onNavigateBack()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    saveFailed = true
                } finally {
                    isSaving = false
                }
            }
        }
    }

    val launchConnectionTest: () -> Unit = {
        if (connectionTestState != ProviderConnectionTestState.Testing && !isSaving &&
            endpointValid && !protocolUnsupported && !legacyMigrationBlocked && !credentialKindMismatch && sessionHeaderNameValid
        ) {
            connectionTestState = ProviderConnectionTestState.Testing
            connectionTestFailureMessage = null
            scope.launch {
                val probeResult = withContext(Dispatchers.IO) {
                    try {
                        if (effectiveProtocol is ProtocolType.Local) {
                            ProviderConnectionProbeResult.Success
                        } else {
                            val transient = when (val update = credentialUpdate) {
                                is CredentialUpdate.Replace -> update.value.toCharArray()
                                CredentialUpdate.Clear -> CharArray(0)
                                CredentialUpdate.Preserve -> providerId?.let {
                                    viewModel.revealProviderCredential(
                                        it,
                                        effectiveProtocol is ProtocolType.Google_VertexAI,
                                    )
                                } ?: CharArray(0)
                            }
                            try {
                                val credential = transient.concatToString()
                                connectionProbe.probe(
                                    UnifiedProviderConfig(
                                        protocolType = effectiveProtocol,
                                        baseUrl = baseUrl,
                                        apiKey = if (selectedUsesVertex) "" else credential,
                                        defaultModel = "",
                                        serviceAccountJson = if (selectedUsesVertex) credential else "",
                                        projectId = "",
                                        location = VERTEX_DEFAULT_LOCATION,
                                        useBuiltInProxy = effectiveUseBuiltInProxy,
                                        providerId = providerId,
                                    ),
                                )
                            } finally {
                                transient.fill('\u0000')
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: BuiltInProxyUnavailableException) {
                        ProviderConnectionProbeResult.Failure(
                            ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE,
                            detail = resources.getString(R.string.provider_form_test_failed_proxy_unavailable),
                        )
                    } catch (_: Exception) {
                        ProviderConnectionProbeResult.Failure(
                            ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE,
                        )
                    }
                }
                lastProbeResult = probeResult
                providerId?.let { viewModel.recordProviderConnectionTest(it, probeResult) }
                connectionTestState = when (probeResult) {
                    ProviderConnectionProbeResult.Success -> {
                        connectionTestFailureMessage = null
                        ProviderConnectionTestState.Success
                    }
                    ProviderConnectionProbeResult.Unsupported -> {
                        connectionTestFailureMessage = null
                        ProviderConnectionTestState.Unavailable
                    }
                    is ProviderConnectionProbeResult.Failure -> {
                        val reasonText = probeResult.detail?.takeIf {
                            probeResult.reason == ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE
                        } ?: when (probeResult.reason) {
                            ProviderConnectionProbeFailure.AUTHENTICATION_REJECTED ->
                                resources.getString(R.string.provider_form_test_failed_auth)
                            ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE ->
                                resources.getString(R.string.provider_form_test_failed_network)
                            ProviderConnectionProbeFailure.ENDPOINT_INVALID ->
                                resources.getString(R.string.provider_form_test_failed_endpoint)
                            ProviderConnectionProbeFailure.CREDENTIALS_INVALID ->
                                resources.getString(R.string.provider_form_test_failed_credentials)
                            ProviderConnectionProbeFailure.CREDENTIALS_MISSING ->
                                resources.getString(R.string.provider_form_test_failed_missing)
                            ProviderConnectionProbeFailure.RESPONSE_INVALID ->
                                resources.getString(R.string.provider_form_test_failed_response)
                        }
                        val prefix = resources.getString(R.string.common_cd_failed)
                        connectionTestFailureMessage = if (probeResult.statusCode != null) {
                            "$prefix (HTTP ${probeResult.statusCode})：$reasonText"
                        } else {
                            "$prefix：$reasonText"
                        }
                        ProviderConnectionTestState.Error
                    }
                }
                if (probeResult == ProviderConnectionProbeResult.Success && providerId != null) {
                    isSaving = true
                    saveFailed = false
                    try {
                        persistVerifiedProviderConnection(
                            protocolType = effectiveProtocol,
                            baseUrl = baseUrl,
                            credential = credentialUpdate,
                            model = "",
                            name = name.ifBlank { null },
                            onSave = saveWithSessionHeaders,
                            readSummary = viewModel::getProviderSummary,
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        connectionTestState = ProviderConnectionTestState.Error
                        saveFailed = true
                    } finally {
                        isSaving = false
                    }
                }
            }
        }
    }

    val launchLocalPrimary: () -> Unit = {
        if (!isSaving) {
            scope.launch {
                isSaving = true
                saveFailed = false
                try {
                    onSave(
                        ProtocolType.Local,
                        "",
                        CredentialUpdate.Preserve,
                        "",
                        null,
                        false,
                    )
                    onNavigateToLocalModels()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    saveFailed = true
                } finally {
                    isSaving = false
                }
            }
        }
    }

    val routeGlobalNotice = LocalInfinityNoticeController.current
    val currentNoticeKey = Triple(saveFailed, connectionTestState, connectionTestFailureMessage)
    var lastNoticeKey by remember { mutableStateOf<Triple<Boolean, ProviderConnectionTestState, String?>?>(null) }
    LaunchedEffect(currentNoticeKey, routeGlobalNotice) {
        val previous = lastNoticeKey
        lastNoticeKey = currentNoticeKey
        val host = routeGlobalNotice ?: return@LaunchedEffect
        if (previous == currentNoticeKey) return@LaunchedEffect
        val terminalNotice: Pair<InfinityStatusKind, String>? = when {
            saveFailed -> InfinityStatusKind.Error to resources.getString(R.string.provider_form_save_failed)
            else -> when (connectionTestState) {
                ProviderConnectionTestState.Idle, ProviderConnectionTestState.Testing -> null
                ProviderConnectionTestState.Success ->
                    InfinityStatusKind.Success to resources.getString(R.string.provider_form_connection_ok)
                ProviderConnectionTestState.Unavailable ->
                    InfinityStatusKind.Info to resources.getString(R.string.provider_form_connection_unavailable)
                ProviderConnectionTestState.Error -> InfinityStatusKind.Error to
                    (connectionTestFailureMessage ?: resources.getString(R.string.common_cd_failed))
            }
        }
        val (kind, message) = terminalNotice ?: return@LaunchedEffect
        host.showStatus(kind, message)
    }

    val tailnetInfo = ProviderTailnetInfo(
        selfName = tailnetState.summary?.selfName,
        tailnetName = tailnetState.summary?.tailnetName,
        peers = tailnetState.peers,
    )
    val builtInProxyInfo = ProviderBuiltInProxyInfo(
        available = app.builtInProxyManager.available,
        running = proxyState.running,
        activeNodeName = activeProxyNodeName,
    )
    val onTailnetPeerSelected: (TailnetPeer) -> Unit = { peer ->
        TailnetEndpoints.addressForPeer(peer, baseUrl)?.let { address ->
            baseUrl = address
            connectionTestState = ProviderConnectionTestState.Idle
            connectionTestFailureMessage = null
        }
    }

    ProviderFormContent(
        state = ProviderFormUiState(
            isEditing = providerId != null,
            isExistingProvider = providerId != null,
            name = name,
            selectedPreset = selectedPreset,
            availablePresets = availableProviderPresets,
            presetMenuExpanded = presetMenuExpanded,
            baseUrl = baseUrl,
            secretInput = secretInput,
            hasStoredCredential = hasCredential,
            localProtocol = localProtocol,
            variantProtocol = variantProtocol,
            protocolMenuExpanded = protocolMenuExpanded,
            usesVertexCredential = effectiveProtocol is ProtocolType.Google_VertexAI,
            isLocal = effectiveProtocol is ProtocolType.Local,
            endpointValid = endpointValid,
            protocolUnsupported = protocolUnsupported,
            legacyMigrationBlocked = legacyMigrationBlocked,
            credentialKindMismatch = credentialKindMismatch,
            unavailableLocalConfiguration = unavailableLocalConfiguration,
            connectionTestState = connectionTestState,
            connectionTestFailureMessage = connectionTestFailureMessage,
            isSaving = isSaving,
            saveFailed = saveFailed,
            sessionHeadersEnabled = sessionHeadersEnabled,
            sessionHeaderName = sessionHeaderName,
            sessionHeaderNameValid = sessionHeaderNameValid,
            useBuiltInProxy = useBuiltInProxy,
            openRouterOAuthState = openRouterOAuth.uiState,
            deleteEntry = UnavailableReasons.providerDeleteEntry(providerId),
        ),
        actions = ProviderFormActions(
            onBack = onNavigateBack,
            onPresetMenuExpandedChange = { presetMenuExpanded = it },
            onPresetSelected = { preset ->
                selectedPreset = preset
                variantProtocol = null
                openRouterOAuth.cancel()
                if (preset.name != "Custom" && preset.name != "Local") {
                    name = preset.label(resources)
                    baseUrl = preset.defaultBaseUrl
                }
                manualApiSource = null
                presetMenuExpanded = false
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onVariantSelected = { variant ->
                variantProtocol = variant.protocolType
                baseUrl = variant.baseUrl
                manualApiSource = null
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onNameChange = { name = it },
            onBaseUrlChange = {
                baseUrl = it
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onSecretChange = {
                secretInput = it
                credentialUpdate = credentialUpdateForSecretInput(it, hasCredential)
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onRevealSecret = {
                providerId?.let {
                    viewModel.revealProviderCredential(
                        it,
                        effectiveProtocol is ProtocolType.Google_VertexAI,
                    )
                }
            },
            onClearSecret = {
                secretInput = ""
                hasCredential = false
                credentialUpdate = CredentialUpdate.Clear
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onProtocolSelected = {
                localProtocol = it
                protocolMenuExpanded = false
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onProtocolMenuExpandedChange = { protocolMenuExpanded = it },
            onTestConnection = launchConnectionTest,
            onSave = launchSave,
            onSessionHeadersEnabled = { sessionHeadersEnabled = it },
            onSessionHeaderName = { sessionHeaderName = it },
            onLocalPrimaryAction = launchLocalPrimary,
            onOpenBuiltInProxySettings = onOpenBuiltInProxySettings,
            onStartOpenRouterOAuth = openRouterOAuth::start,
            onRetryOpenRouterOAuth = openRouterOAuth::retry,
            onReopenOpenRouterOAuth = openRouterOAuth::reopenBrowser,
            onCancelOpenRouterOAuth = openRouterOAuth::cancel,
            onOpenConsoleKeyUrl = { url ->
                if (platformUiActions !== NoopPlatformUiActions) {
                    platformUiActions.openExternalUrl(url)
                } else {
                    openExternalBrowserUrl(context, url)
                }
            },
            onDelete = { showDeleteConfirm = true },
        ),
        apiSourceSection = apiSource?.let { source ->
            {
                ProviderApiSourceRows(
                    source = source,
                    tailnet = tailnetInfo,
                    onSourceSelected = { manualApiSource = it },
                    onOpenTailscaleSettings = onOpenTailscaleSettings,
                    useBuiltInProxy = useBuiltInProxy,
                    builtInProxy = builtInProxyInfo,
                    onUseBuiltInProxyChange = {
                        useBuiltInProxy = it
                        connectionTestState = ProviderConnectionTestState.Idle
                        connectionTestFailureMessage = null
                    },
                    onOpenBuiltInProxySettings = onOpenBuiltInProxySettings,
                )
            }
        },
        tailnetPeerSection = if (showsTailnet && selectableTailnetPeers(tailnetInfo.peers).isNotEmpty()) {
            {
                TailnetPeerPicker(
                    peers = tailnetInfo.peers,
                    baseUrl = baseUrl,
                    onPeerSelected = onTailnetPeerSelected,
                )
            }
        } else {
            null
        },
        addressHintSection = apiSource?.hint?.let { hint ->
            {
                ProviderAddressHint(
                    hint = hint,
                    onSourceSelected = { manualApiSource = it },
                )
            }
        },
    )
    if (showDeleteConfirm && providerId != null) {
        InfinityConfirmDialog(
            title = stringResource(R.string.settings_delete_provider_title),
            message = stringResource(R.string.settings_delete_provider_message),
            confirmText = stringResource(R.string.settings_btn_delete),
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteProvider(providerId)
                onNavigateBack()
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
            modifier = Modifier.testTag(UiTags.PROVIDER_FORM_DELETE_CONFIRM),
        )
    }
}
