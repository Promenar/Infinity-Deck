package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ProviderSummary
import com.promenar.infinity.data.model.SessionHeaderPolicy
import com.promenar.infinity.data.proxy.BuiltInProxyUnavailableException
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.oauth.OpenRouterCallbackResult
import com.promenar.infinity.data.remote.oauth.OpenRouterExchangeResult
import com.promenar.infinity.data.remote.oauth.OpenRouterLoopbackServer
import com.promenar.infinity.data.remote.oauth.OpenRouterOAuth
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.ProviderEndpointOperation
import com.promenar.infinity.data.remote.protocol.ProviderEndpointResolver
import com.promenar.infinity.data.remote.protocol.ProviderEndpointTarget
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.remote.protocol.iconResource
import com.promenar.infinity.data.remote.protocol.labelResource
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbe
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeFailure
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeResult
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_oauth_openrouter_err_network_desc
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.common_cd_failed
import com.promenar.infinity.resources.common_cd_success
import com.promenar.infinity.resources.ic_provider_anthropic
import com.promenar.infinity.resources.ic_provider_baichuan
import com.promenar.infinity.resources.ic_provider_custom
import com.promenar.infinity.resources.ic_provider_deepseek
import com.promenar.infinity.resources.ic_provider_doubao
import com.promenar.infinity.resources.ic_provider_gemini
import com.promenar.infinity.resources.ic_provider_kimi
import com.promenar.infinity.resources.ic_provider_local
import com.promenar.infinity.resources.ic_provider_minimax
import com.promenar.infinity.resources.ic_provider_mistral
import com.promenar.infinity.resources.ic_provider_openai
import com.promenar.infinity.resources.ic_provider_opencode
import com.promenar.infinity.resources.ic_provider_openrouter
import com.promenar.infinity.resources.ic_provider_qwen
import com.promenar.infinity.resources.ic_provider_siliconflow
import com.promenar.infinity.resources.ic_provider_xai
import com.promenar.infinity.resources.ic_provider_zhipu
import com.promenar.infinity.resources.local_inference_release_unavailable
import com.promenar.infinity.resources.local_models_title
import com.promenar.infinity.resources.oauth_openrouter_btn_reopen
import com.promenar.infinity.resources.oauth_openrouter_btn_retry
import com.promenar.infinity.resources.oauth_openrouter_btn_signin
import com.promenar.infinity.resources.oauth_openrouter_card_subtitle
import com.promenar.infinity.resources.oauth_openrouter_card_title
import com.promenar.infinity.resources.oauth_openrouter_err_browser
import com.promenar.infinity.resources.oauth_openrouter_err_network_desc_form
import com.promenar.infinity.resources.oauth_openrouter_err_network_title
import com.promenar.infinity.resources.oauth_openrouter_err_rejected
import com.promenar.infinity.resources.oauth_openrouter_err_state
import com.promenar.infinity.resources.oauth_openrouter_exchanging_title
import com.promenar.infinity.resources.oauth_openrouter_proxy_action
import com.promenar.infinity.resources.oauth_openrouter_success_filled
import com.promenar.infinity.resources.oauth_openrouter_waiting_desc
import com.promenar.infinity.resources.oauth_openrouter_waiting_title
import com.promenar.infinity.resources.provider_form_btn_save
import com.promenar.infinity.resources.provider_form_btn_test
import com.promenar.infinity.resources.provider_form_connection_ok
import com.promenar.infinity.resources.provider_form_connection_unavailable
import com.promenar.infinity.resources.provider_form_console_helper_label
import com.promenar.infinity.resources.provider_form_credential_kind_changed
import com.promenar.infinity.resources.provider_form_credentials_footer
import com.promenar.infinity.resources.provider_form_delete
import com.promenar.infinity.resources.provider_form_get_key_console
import com.promenar.infinity.resources.provider_form_group_credentials
import com.promenar.infinity.resources.provider_form_group_interface
import com.promenar.infinity.resources.provider_form_group_provider
import com.promenar.infinity.resources.provider_form_http_url_required
import com.promenar.infinity.resources.provider_form_label_api_key
import com.promenar.infinity.resources.provider_form_label_name
import com.promenar.infinity.resources.provider_form_label_sa
import com.promenar.infinity.resources.provider_form_label_url
import com.promenar.infinity.resources.provider_form_legacy_migration_required
import com.promenar.infinity.resources.provider_form_manual_key_hint
import com.promenar.infinity.resources.provider_form_paste_json
import com.promenar.infinity.resources.provider_form_placeholder_api_key
import com.promenar.infinity.resources.provider_form_placeholder_name
import com.promenar.infinity.resources.provider_form_placeholder_url
import com.promenar.infinity.resources.provider_form_preset_title
import com.promenar.infinity.resources.provider_form_protocol_type
import com.promenar.infinity.resources.provider_form_protocol_unsupported
import com.promenar.infinity.resources.provider_form_save_failed
import com.promenar.infinity.resources.provider_form_saving
import com.promenar.infinity.resources.provider_form_test_failed_auth
import com.promenar.infinity.resources.provider_form_test_failed_credentials
import com.promenar.infinity.resources.provider_form_test_failed_endpoint
import com.promenar.infinity.resources.provider_form_test_failed_missing
import com.promenar.infinity.resources.provider_form_test_failed_network
import com.promenar.infinity.resources.provider_form_test_failed_proxy_unavailable
import com.promenar.infinity.resources.provider_form_test_failed_response
import com.promenar.infinity.resources.provider_form_testing
import com.promenar.infinity.resources.provider_form_title_add
import com.promenar.infinity.resources.provider_form_title_edit
import com.promenar.infinity.resources.provider_preset_ark_coding
import com.promenar.infinity.resources.provider_preset_ark_media
import com.promenar.infinity.resources.provider_preset_baichuan
import com.promenar.infinity.resources.provider_preset_bailian_coding
import com.promenar.infinity.resources.provider_preset_cat_custom
import com.promenar.infinity.resources.provider_preset_cat_official
import com.promenar.infinity.resources.provider_preset_cat_subscription
import com.promenar.infinity.resources.provider_preset_custom
import com.promenar.infinity.resources.provider_preset_kimi_coding
import com.promenar.infinity.resources.provider_preset_local
import com.promenar.infinity.resources.provider_preset_minimax_token_plan
import com.promenar.infinity.resources.provider_preset_modelscope
import com.promenar.infinity.resources.provider_preset_qwen
import com.promenar.infinity.resources.provider_preset_region_china
import com.promenar.infinity.resources.provider_preset_region_custom_local
import com.promenar.infinity.resources.provider_preset_region_global
import com.promenar.infinity.resources.provider_preset_region_oauth
import com.promenar.infinity.resources.provider_preset_search_placeholder
import com.promenar.infinity.resources.provider_preset_siliconflow
import com.promenar.infinity.resources.provider_preset_variant_title
import com.promenar.infinity.resources.provider_preset_variants_count
import com.promenar.infinity.resources.provider_preset_zhipu
import com.promenar.infinity.resources.provider_preset_zhipu_coding
import com.promenar.infinity.resources.provider_variant_anthropic
import com.promenar.infinity.resources.provider_variant_beijing
import com.promenar.infinity.resources.provider_variant_cn
import com.promenar.infinity.resources.provider_variant_cn_anthropic
import com.promenar.infinity.resources.provider_variant_cn_coding
import com.promenar.infinity.resources.provider_variant_cn_openai
import com.promenar.infinity.resources.provider_variant_cn_standard
import com.promenar.infinity.resources.provider_variant_coding
import com.promenar.infinity.resources.provider_variant_global
import com.promenar.infinity.resources.provider_variant_intl_anthropic
import com.promenar.infinity.resources.provider_variant_intl_coding
import com.promenar.infinity.resources.provider_variant_intl_openai
import com.promenar.infinity.resources.provider_variant_intl_standard
import com.promenar.infinity.resources.provider_variant_openai_compat
import com.promenar.infinity.resources.provider_variant_singapore
import com.promenar.infinity.resources.provider_variant_standard
import com.promenar.infinity.resources.settings_batch1_local_inference
import com.promenar.infinity.resources.settings_btn_delete
import com.promenar.infinity.resources.settings_delete_provider_message
import com.promenar.infinity.resources.settings_delete_provider_title
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityOptionSectionHeader
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPopoverSpec
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.OpenRouterOAuthCallbackOutcome
import com.promenar.infinity.ui.common.OpenRouterOAuthExchangeOutcome
import com.promenar.infinity.ui.common.OpenRouterOAuthFailureKind
import com.promenar.infinity.ui.common.OpenRouterOAuthLoopbackHandle
import com.promenar.infinity.ui.common.OpenRouterOAuthPkce
import com.promenar.infinity.ui.common.OpenRouterOAuthStateMachine
import com.promenar.infinity.ui.common.OpenRouterOAuthUiState
import com.promenar.infinity.ui.common.ProviderPresetBadgeChip
import com.promenar.infinity.ui.common.ProviderPresetBadgeChipTone
import com.promenar.infinity.ui.common.SecretField
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.brandAccentColor
import com.promenar.infinity.ui.common.cleartextUrlHelp
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.infinityPopoverAnchor
import com.promenar.infinity.ui.common.isDefaultProviderName
import com.promenar.infinity.ui.common.isMulticolorBrandDrawable
import com.promenar.infinity.ui.common.label
import com.promenar.infinity.ui.common.rememberInfinityPopoverAnchor
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.net.URI
import java.net.URISyntaxException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 预设分组：主流官方云、订阅与聚合网关、本地与自定义。 */
enum class ProviderPresetCategory(val titleRes: StringResource) {
    OFFICIAL_CLOUD(Res.string.provider_preset_cat_official),
    SUBSCRIPTION_GATEWAY(Res.string.provider_preset_cat_subscription),
    LOCAL_CUSTOM(Res.string.provider_preset_cat_custom),
}

/** 明确中立的地域/授权能力分组（供设置与新手引导下拉预设弹层共用）。 */
enum class ProviderPresetRegion(val titleRes: StringResource) {
    OAUTH_ONE_CLICK(Res.string.provider_preset_region_oauth),
    CHINA(Res.string.provider_preset_region_china),
    GLOBAL(Res.string.provider_preset_region_global),
    CUSTOM_LOCAL(Res.string.provider_preset_region_custom_local),
}

enum class ProviderBadgeTone { PRIMARY, SUCCESS, NEUTRAL }

/** 紧跟提供商名称的紧凑权益小徽章（一键登录 / 免费额度 / 含免费模型 / 每日免费 / 新客试用等）。 */
expect enum class ProviderPresetBadge {
    ONE_CLICK_OAUTH,
    FREE_MODELS,
    FREE_TIER,
    FREE_DAILY,
    NEW_USER_TRIAL,
    STARTER_CREDIT,
    DIRECT_PAYG;

    val labelResource: StringResource
    val tone: ProviderBadgeTone
}

/** 同一平台下的端点地域或协议变体（如 OpenAI Compat vs Anthropic Messages）。 */
data class ProviderPresetVariant(
    val label: String,
    val protocolType: ProtocolType,
    val baseUrl: String,
    val labelRes: StringResource? = null,
)

@Composable
fun ProviderPresetVariant.displayLabel(): String = labelRes?.let { stringResource(it) } ?: label

/** [name] 是稳定键（分支判断、testTag），界面名称取 [label]。 */
data class ProviderPreset(
    val name: String,
    val protocolType: ProtocolType,
    val defaultBaseUrl: String,
    val iconRes: DrawableResource? = null,
    /** 需要翻译的预设名；为空时品牌名 [name] 直接显示。 */
    val labelRes: StringResource? = null,
    val category: ProviderPresetCategory = ProviderPresetCategory.OFFICIAL_CLOUD,
    val variants: List<ProviderPresetVariant> = emptyList(),
    val region: ProviderPresetRegion = ProviderPresetRegion.GLOBAL,
    val badges: List<ProviderPresetBadge> = emptyList(),
    val consoleKeyUrl: String? = null,
    val supportsOAuth: Boolean = false,
    val needsProxyInChinaMainland: Boolean = false,
)

@Composable
fun ProviderPreset.label(): String = labelRes?.let { stringResource(it) } ?: name

internal enum class ProviderConnectionTestState { Idle, Testing, Success, Unavailable, Error }

internal data class ProviderFormUiState(
    val isEditing: Boolean = false,
    val isExistingProvider: Boolean = false,
    val name: String = "",
    val selectedPreset: ProviderPreset = PROVIDER_PRESETS.first(),
    val availablePresets: List<ProviderPreset> = PROVIDER_PRESETS,
    val presetMenuExpanded: Boolean = false,
    val baseUrl: String = PROVIDER_PRESETS.first().defaultBaseUrl,
    val secretInput: String = "",
    val hasStoredCredential: Boolean = false,
    val localProtocol: ProtocolType = ProtocolType.Generic_OpenAI_Compat,
    val variantProtocol: ProtocolType? = null,
    val protocolMenuExpanded: Boolean = false,
    val usesVertexCredential: Boolean = false,
    val isLocal: Boolean = false,
    val endpointValid: Boolean = true,
    val protocolUnsupported: Boolean = false,
    val legacyMigrationBlocked: Boolean = false,
    val credentialKindMismatch: Boolean = false,
    val unavailableLocalConfiguration: Boolean = false,
    val connectionTestState: ProviderConnectionTestState = ProviderConnectionTestState.Idle,
    val connectionTestFailureMessage: String? = null,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val sessionHeadersEnabled: Boolean = false,
    val sessionHeaderName: String = SessionHeaderPolicy.DEFAULT_NAME,
    val sessionHeaderNameValid: Boolean = true,
    val useBuiltInProxy: Boolean = false,
    val openRouterOAuthState: OpenRouterOAuthUiState = OpenRouterOAuthUiState.Idle,
    /** “删除提供商”行：已保存的提供商可删，内置默认灰显并说明原因，新建时不出现。 */
    val deleteEntry: UnavailableReasons.ProviderDeleteEntry = UnavailableReasons.ProviderDeleteEntry.HIDDEN,
    /** Android 兼容扩展数据载荷（由 Android 薄壳填充，桌面端始终为 null）。 */
    val platformApiSourceExt: Any? = null,
)

internal data class ProviderFormActions(
    val onBack: () -> Unit = {},
    val onPresetMenuExpandedChange: (Boolean) -> Unit = {},
    val onPresetSelected: (ProviderPreset) -> Unit = {},
    val onVariantSelected: (ProviderPresetVariant) -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onBaseUrlChange: (String) -> Unit = {},
    val onSecretChange: (String) -> Unit = {},
    val onRevealSecret: suspend () -> CharArray? = { null },
    val onClearSecret: () -> Unit = {},
    val onProtocolSelected: (ProtocolType) -> Unit = {},
    val onProtocolMenuExpandedChange: (Boolean) -> Unit = {},
    val onTestConnection: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onSessionHeadersEnabled: (Boolean) -> Unit = {},
    val onSessionHeaderName: (String) -> Unit = {},
    val onLocalPrimaryAction: () -> Unit = {},
    val onOpenBuiltInProxySettings: () -> Unit = {},
    val onStartOpenRouterOAuth: () -> Unit = {},
    val onRetryOpenRouterOAuth: () -> Unit = {},
    val onReopenOpenRouterOAuth: () -> Unit = {},
    val onCancelOpenRouterOAuth: () -> Unit = {},
    val onOpenConsoleKeyUrl: ((String) -> Unit)? = null,
    val onDelete: () -> Unit = {},
    /** Android 兼容动作载荷（由 Android 薄壳填充，桌面端始终为 null）。 */
    val platformActionExt: Any? = null,
)

internal suspend fun persistVerifiedProviderConnection(
    protocolType: ProtocolType,
    baseUrl: String,
    credential: CredentialUpdate,
    model: String,
    name: String?,
    onSave: suspend (ProtocolType, String, CredentialUpdate, String, String?) -> String,
    readSummary: suspend (String) -> ProviderSummary?,
): String {
    val savedProviderId = onSave(protocolType, baseUrl, credential, model, name)
    val summary = checkNotNull(readSummary(savedProviderId)) { "保存后的提供商不可读" }
    check(summary.protocolType == protocolType && summary.baseUrl == baseUrl) {
        "保存后的提供商配置与已验证输入不一致"
    }
    when (credential) {
        is CredentialUpdate.Replace -> check(
            if (protocolType is ProtocolType.Google_VertexAI) summary.hasVertexCredentials else summary.hasApiKey,
        ) { "保存后的提供商凭证不可用" }
        CredentialUpdate.Clear -> check(!summary.hasApiKey && !summary.hasVertexCredentials) {
            "提供商凭证清除未生效"
        }
        CredentialUpdate.Preserve -> Unit
    }
    return savedProviderId
}

internal fun requiresLegacyCredentialMigration(
    legacyProtocol: Boolean,
    hasStoredCredential: Boolean,
    credentialUpdate: CredentialUpdate,
): Boolean = legacyProtocol && hasStoredCredential && credentialUpdate is CredentialUpdate.Preserve

val PROVIDER_PRESETS = listOf(
    ProviderPreset(
        name = "OpenAI",
        protocolType = ProtocolType.OpenAI_ChatCompletions,
        defaultBaseUrl = "https://api.openai.com",
        iconRes = Res.drawable.ic_provider_openai,
        region = ProviderPresetRegion.GLOBAL,
        consoleKeyUrl = "https://platform.openai.com/api-keys",
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "DeepSeek",
        protocolType = ProtocolType.DeepSeek,
        defaultBaseUrl = "https://api.deepseek.com",
        iconRes = Res.drawable.ic_provider_deepseek,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.DIRECT_PAYG),
        consoleKeyUrl = "https://platform.deepseek.com/api_keys",
    ),
    ProviderPreset(
        name = "Anthropic",
        protocolType = ProtocolType.Anthropic_Messages,
        defaultBaseUrl = "https://api.anthropic.com",
        iconRes = Res.drawable.ic_provider_anthropic,
        region = ProviderPresetRegion.GLOBAL,
        consoleKeyUrl = "https://console.anthropic.com/settings/keys",
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "Gemini",
        protocolType = ProtocolType.Google_Gemini,
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        iconRes = Res.drawable.ic_provider_gemini,
        region = ProviderPresetRegion.GLOBAL,
        badges = listOf(ProviderPresetBadge.FREE_TIER),
        consoleKeyUrl = "https://aistudio.google.com/apikey",
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "Vertex AI",
        protocolType = ProtocolType.Google_VertexAI,
        defaultBaseUrl = "https://us-central1-aiplatform.googleapis.com",
        iconRes = Res.drawable.ic_provider_gemini,
        region = ProviderPresetRegion.GLOBAL,
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "Kimi",
        protocolType = ProtocolType.Moonshot_Kimi,
        defaultBaseUrl = "https://api.moonshot.cn",
        iconRes = Res.drawable.ic_provider_kimi,
        region = ProviderPresetRegion.CHINA,
        consoleKeyUrl = "https://platform.moonshot.cn/console/api-keys",
        variants = listOf(
            ProviderPresetVariant("CN (.cn)", ProtocolType.Moonshot_Kimi, "https://api.moonshot.cn", Res.string.provider_variant_cn),
            ProviderPresetVariant("International (.ai)", ProtocolType.Generic_OpenAI_Compat, "https://api.moonshot.ai/v1", Res.string.provider_variant_global),
        ),
    ),
    ProviderPreset(
        name = "通义千问",
        protocolType = ProtocolType.Qwen_DashScope,
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode",
        iconRes = Res.drawable.ic_provider_qwen,
        labelRes = Res.string.provider_preset_qwen,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.NEW_USER_TRIAL),
        consoleKeyUrl = "https://bailian.console.aliyun.com/?apiKey=1",
        variants = listOf(
            ProviderPresetVariant("Beijing", ProtocolType.Qwen_DashScope, "https://dashscope.aliyuncs.com/compatible-mode", Res.string.provider_variant_beijing),
            ProviderPresetVariant("Singapore", ProtocolType.Qwen_DashScope, "https://dashscope-intl.aliyuncs.com/compatible-mode", Res.string.provider_variant_singapore),
        ),
    ),
    ProviderPreset(
        name = "智谱",
        protocolType = ProtocolType.Zhipu_GLM,
        defaultBaseUrl = "https://open.bigmodel.cn/api/paas",
        iconRes = Res.drawable.ic_provider_zhipu,
        labelRes = Res.string.provider_preset_zhipu,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.NEW_USER_TRIAL),
        consoleKeyUrl = "https://open.bigmodel.cn/usercenter/proj-mgmt/apikeys",
        variants = listOf(
            ProviderPresetVariant("CN Standard", ProtocolType.Zhipu_GLM, "https://open.bigmodel.cn/api/paas", Res.string.provider_variant_cn_standard),
            ProviderPresetVariant("CN Coding", ProtocolType.Generic_OpenAI_Compat, "https://open.bigmodel.cn/api/coding/paas/v4", Res.string.provider_variant_cn_coding),
            ProviderPresetVariant("International (Z.AI)", ProtocolType.Generic_OpenAI_Compat, "https://api.z.ai/api/paas/v4", Res.string.provider_variant_intl_standard),
            ProviderPresetVariant("International Coding (Z.AI)", ProtocolType.Generic_OpenAI_Compat, "https://api.z.ai/api/coding/paas/v4", Res.string.provider_variant_intl_coding),
        ),
    ),
    ProviderPreset(
        name = "豆包",
        protocolType = ProtocolType.Doubao_ByteDance,
        defaultBaseUrl = "https://ark.cn-beijing.volces.com/api",
        iconRes = Res.drawable.ic_provider_doubao,
        labelRes = Res.string.provider_preset_ark_media,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.NEW_USER_TRIAL),
        consoleKeyUrl = "https://console.volcengine.com/ark/region:ark+cn-beijing/apiKey",
    ),
    ProviderPreset(
        name = "MiniMax",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://api.minimax.cn/v1",
        iconRes = Res.drawable.ic_provider_minimax,
        region = ProviderPresetRegion.CHINA,
        consoleKeyUrl = "https://platform.minimaxi.com/user-center/basic-information/interface-key",
        variants = listOf(
            ProviderPresetVariant("CN OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://api.minimax.cn/v1", Res.string.provider_variant_cn_openai),
            ProviderPresetVariant("CN Anthropic", ProtocolType.Anthropic_Messages, "https://api.minimax.cn/anthropic", Res.string.provider_variant_cn_anthropic),
            ProviderPresetVariant("International OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://api.minimax.io/v1", Res.string.provider_variant_intl_openai),
            ProviderPresetVariant("International Anthropic", ProtocolType.Anthropic_Messages, "https://api.minimax.io/anthropic", Res.string.provider_variant_intl_anthropic),
        ),
    ),
    ProviderPreset(
        name = "xAI",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://api.x.ai/v1",
        iconRes = Res.drawable.ic_provider_xai,
        region = ProviderPresetRegion.GLOBAL,
        consoleKeyUrl = "https://console.x.ai/",
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "百川",
        protocolType = ProtocolType.Baichuan,
        defaultBaseUrl = "https://api.baichuan-ai.com",
        iconRes = Res.drawable.ic_provider_baichuan,
        labelRes = Res.string.provider_preset_baichuan,
        region = ProviderPresetRegion.CHINA,
    ),
    ProviderPreset(
        name = "Mistral",
        protocolType = ProtocolType.Mistral_Chat,
        defaultBaseUrl = "https://api.mistral.ai",
        iconRes = Res.drawable.ic_provider_mistral,
        region = ProviderPresetRegion.GLOBAL,
        consoleKeyUrl = "https://console.mistral.ai/api-keys",
        needsProxyInChinaMainland = true,
    ),
    // 订阅计划与聚合网关
    ProviderPreset(
        name = "OpenCode Go",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://opencode.ai/zen/go/v1",
        iconRes = Res.drawable.ic_provider_opencode,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.GLOBAL,
        needsProxyInChinaMainland = true,
        variants = listOf(
            ProviderPresetVariant("OpenAI Compat", ProtocolType.Generic_OpenAI_Compat, "https://opencode.ai/zen/go/v1", Res.string.provider_variant_openai_compat),
            ProviderPresetVariant("Anthropic", ProtocolType.Anthropic_Messages, "https://opencode.ai/zen/go", Res.string.provider_variant_anthropic),
        ),
    ),
    ProviderPreset(
        name = "OpenCode Zen",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://opencode.ai/zen/v1",
        iconRes = Res.drawable.ic_provider_opencode,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.GLOBAL,
        needsProxyInChinaMainland = true,
        variants = listOf(
            ProviderPresetVariant("OpenAI Compat", ProtocolType.Generic_OpenAI_Compat, "https://opencode.ai/zen/v1", Res.string.provider_variant_openai_compat),
            ProviderPresetVariant("Anthropic", ProtocolType.Anthropic_Messages, "https://opencode.ai/zen", Res.string.provider_variant_anthropic),
        ),
    ),
    ProviderPreset(
        name = "百炼 Coding Plan",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://coding.dashscope.aliyuncs.com/v1",
        iconRes = Res.drawable.ic_provider_qwen,
        labelRes = Res.string.provider_preset_bailian_coding,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        variants = listOf(
            ProviderPresetVariant("OpenAI Compat", ProtocolType.Generic_OpenAI_Compat, "https://coding.dashscope.aliyuncs.com/v1", Res.string.provider_variant_openai_compat),
            ProviderPresetVariant("Anthropic", ProtocolType.Anthropic_Messages, "https://coding.dashscope.aliyuncs.com/apps/anthropic", Res.string.provider_variant_anthropic),
        ),
    ),
    ProviderPreset(
        name = "智谱 Coding Plan",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://open.bigmodel.cn/api/coding/paas/v4",
        iconRes = Res.drawable.ic_provider_zhipu,
        labelRes = Res.string.provider_preset_zhipu_coding,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        variants = listOf(
            ProviderPresetVariant("CN OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://open.bigmodel.cn/api/coding/paas/v4", Res.string.provider_variant_cn_openai),
            ProviderPresetVariant("CN Anthropic", ProtocolType.Anthropic_Messages, "https://open.bigmodel.cn/api/anthropic", Res.string.provider_variant_cn_anthropic),
            ProviderPresetVariant("International OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://api.z.ai/api/coding/paas/v4", Res.string.provider_variant_intl_openai),
            ProviderPresetVariant("International Anthropic", ProtocolType.Anthropic_Messages, "https://api.z.ai/api/anthropic", Res.string.provider_variant_intl_anthropic),
        ),
    ),
    ProviderPreset(
        name = "MiniMax Token Plan",
        protocolType = ProtocolType.Anthropic_Messages,
        defaultBaseUrl = "https://api.minimax.cn/anthropic",
        iconRes = Res.drawable.ic_provider_minimax,
        labelRes = Res.string.provider_preset_minimax_token_plan,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        variants = listOf(
            ProviderPresetVariant("CN Anthropic", ProtocolType.Anthropic_Messages, "https://api.minimax.cn/anthropic", Res.string.provider_variant_cn_anthropic),
            ProviderPresetVariant("CN OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://api.minimax.cn/v1", Res.string.provider_variant_cn_openai),
            ProviderPresetVariant("International Anthropic", ProtocolType.Anthropic_Messages, "https://api.minimax.io/anthropic", Res.string.provider_variant_intl_anthropic),
            ProviderPresetVariant("International OpenAI", ProtocolType.Generic_OpenAI_Compat, "https://api.minimax.io/v1", Res.string.provider_variant_intl_openai),
        ),
    ),
    ProviderPreset(
        name = "Kimi Coding Plan",
        protocolType = ProtocolType.Anthropic_Messages,
        defaultBaseUrl = "https://api.kimi.com/coding",
        iconRes = Res.drawable.ic_provider_kimi,
        labelRes = Res.string.provider_preset_kimi_coding,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        variants = listOf(
            ProviderPresetVariant("Anthropic", ProtocolType.Anthropic_Messages, "https://api.kimi.com/coding", Res.string.provider_variant_anthropic),
            ProviderPresetVariant("OpenAI Compat", ProtocolType.Generic_OpenAI_Compat, "https://api.kimi.com/coding/v1", Res.string.provider_variant_openai_compat),
        ),
    ),
    ProviderPreset(
        name = "方舟 Coding Plan",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://ark.cn-beijing.volces.com/api/coding/v3",
        iconRes = Res.drawable.ic_provider_doubao,
        labelRes = Res.string.provider_preset_ark_coding,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        variants = listOf(
            ProviderPresetVariant("Coding Plan", ProtocolType.Generic_OpenAI_Compat, "https://ark.cn-beijing.volces.com/api/coding/v3", Res.string.provider_variant_coding),
            ProviderPresetVariant("Standard API", ProtocolType.Doubao_ByteDance, "https://ark.cn-beijing.volces.com/api", Res.string.provider_variant_standard),
        ),
    ),
    ProviderPreset(
        name = "OpenRouter",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        iconRes = Res.drawable.ic_provider_openrouter,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.OAUTH_ONE_CLICK,
        badges = listOf(ProviderPresetBadge.ONE_CLICK_OAUTH, ProviderPresetBadge.FREE_MODELS),
        consoleKeyUrl = "https://openrouter.ai/settings/keys",
        supportsOAuth = true,
        needsProxyInChinaMainland = true,
    ),
    ProviderPreset(
        name = "SiliconFlow",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://api.siliconflow.cn/v1",
        iconRes = Res.drawable.ic_provider_siliconflow,
        labelRes = Res.string.provider_preset_siliconflow,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.STARTER_CREDIT, ProviderPresetBadge.FREE_MODELS),
        consoleKeyUrl = "https://cloud.siliconflow.cn/account/ak",
        variants = listOf(
            ProviderPresetVariant("CN (.cn)", ProtocolType.Generic_OpenAI_Compat, "https://api.siliconflow.cn/v1", Res.string.provider_variant_cn),
            ProviderPresetVariant("International", ProtocolType.Generic_OpenAI_Compat, "https://api.siliconflow.com/v1", Res.string.provider_variant_global),
        ),
    ),
    ProviderPreset(
        name = "ModelScope",
        protocolType = ProtocolType.Generic_OpenAI_Compat,
        defaultBaseUrl = "https://api-inference.modelscope.cn/v1",
        iconRes = Res.drawable.ic_provider_qwen,
        labelRes = Res.string.provider_preset_modelscope,
        category = ProviderPresetCategory.SUBSCRIPTION_GATEWAY,
        region = ProviderPresetRegion.CHINA,
        badges = listOf(ProviderPresetBadge.FREE_DAILY),
        consoleKeyUrl = "https://modelscope.cn/my/myaccesstoken",
    ),
    // 本地与自定义
    ProviderPreset("Local", ProtocolType.Local, "", Res.drawable.ic_provider_local, Res.string.provider_preset_local, ProviderPresetCategory.LOCAL_CUSTOM, region = ProviderPresetRegion.CUSTOM_LOCAL),
    ProviderPreset("Custom", ProtocolType.Generic_OpenAI_Compat, "", Res.drawable.ic_provider_custom, Res.string.provider_preset_custom, ProviderPresetCategory.LOCAL_CUSTOM, region = ProviderPresetRegion.CUSTOM_LOCAL),
)

/** 通用协议按主机与路径精准匹配预设，保留自定义提供商的协议选择入口。 */
internal fun matchProviderPreset(presets: List<ProviderPreset>, protocol: ProtocolType, baseUrl: String): ProviderPreset? {
    fun parseUri(value: String): URI? = try {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) null else URI(trimmed)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: URISyntaxException) {
        null
    }

    val inputUri = parseUri(baseUrl)
    val inputHost = inputUri?.host?.lowercase()
    val inputPath = inputUri?.path?.trimEnd('/')?.lowercase().orEmpty()

    if (inputHost != null) {
        fun matchesEndpoint(url: String): Boolean {
            val uri = parseUri(url)
            val vHost = uri?.host?.lowercase()
            val vPath = uri?.path?.trimEnd('/')?.lowercase().orEmpty()
            return vHost == inputHost && vPath.isNotEmpty() && inputPath.startsWith(vPath)
        }
        // 第一优先级：主默认端点 host + 路径前缀精准命中（且协议一致或兼容），避免 Coding Plan 被同名标准预设截胡
        presets.firstOrNull { preset ->
            preset.name != "Custom" && preset.name != "Local" &&
                preset.protocolType == protocol && matchesEndpoint(preset.defaultBaseUrl)
        }?.let { return it }
        // 第二优先级：主默认端点 host + 路径前缀命中（允许在同预设内切换了协议变体）
        presets.firstOrNull { preset ->
            preset.name != "Custom" && preset.name != "Local" && matchesEndpoint(preset.defaultBaseUrl)
        }?.let { return it }
        // 第三优先级：优先匹配主协议一致的预设变体（避免国际 Coding / Token Plan 被同品牌标准预设抢先截胡）
        presets.firstOrNull { preset ->
            preset.name != "Custom" && preset.name != "Local" &&
                preset.protocolType == protocol &&
                preset.variants.any { it.protocolType == protocol && matchesEndpoint(it.baseUrl) }
        }?.let { return it }
        // 第四优先级：命中所属预设下的任意变体端点
        presets.firstOrNull { preset ->
            preset.name != "Custom" && preset.name != "Local" &&
                preset.variants.any { matchesEndpoint(it.baseUrl) }
        }?.let { return it }
        // 兼容历史域名（如 MiniMax 旧国内域名 api.minimaxi.com）
        if (inputHost == "api.minimaxi.com") {
            presets.firstOrNull { it.name == "MiniMax" }?.let { return it }
        }
    }

    if (protocol != ProtocolType.Generic_OpenAI_Compat) {
        return presets.firstOrNull { it.protocolType == protocol && it.category != ProviderPresetCategory.SUBSCRIPTION_GATEWAY }
            ?: presets.firstOrNull { it.protocolType == protocol }
    }

    if (inputHost != null) {
        val hostMatch = presets.firstOrNull { preset ->
            preset.name != "Custom" && preset.name != "Local" &&
                (listOf(ProviderPresetVariant(preset.name, preset.protocolType, preset.defaultBaseUrl)) + preset.variants).any { variant ->
                    variant.protocolType == protocol && parseUri(variant.baseUrl)?.host?.lowercase() == inputHost
                }
        }
        if (hostMatch != null) return hostMatch
    }
    return presets.firstOrNull { it.name == "Custom" }
}

internal val CUSTOM_PROTOCOL_OPTIONS = listOf(
    ProtocolType.Generic_OpenAI_Compat,
    ProtocolType.Anthropic_Messages,
    ProtocolType.OpenAI_Responses,
    ProtocolType.Google_Gemini,
)

/** 只在桌面当前目录的内存中保留输入，不保存密钥、授权状态或连接测试结果。 */
internal class ProviderFormDraft {
    var input: ProviderFormInput? = null
}

internal data class ProviderFormInput(
    val name: String,
    val preset: ProviderPreset,
    val baseUrl: String,
    val localProtocol: ProtocolType,
    val variant: ProtocolType?,
    val headersEnabled: Boolean,
    val headerName: String,
)

internal val LocalProviderFormDraft = compositionLocalOf<ProviderFormDraft?> { null }

internal const val PROVIDER_FORM_LIST_TAG = "provider_form_list"

/** 跨端提供商新增/编辑页主入口：直接绑定 [ProviderSettingsViewModel]，桌面端隐藏 Tailscale/BuiltInProxy。 */
@Composable
fun ProviderFormScreen(
    viewModel: ProviderSettingsViewModel,
    providerId: String? = null,
    onNavigateBack: () -> Unit,
    onNavigateToModels: () -> Unit = {},
    onNavigateToLocalModels: () -> Unit = {},
    localInferenceAvailable: Boolean = LocalPlatformCapabilities.current.supportsLocalGgufInference,
    onSave: suspend (ProtocolType, String, CredentialUpdate, String, String?, Boolean) -> String = { _, _, _, _, _, _ -> "" },
    apiSourceSection: (@Composable () -> Unit)? = null,
    tailnetPeerSection: (@Composable () -> Unit)? = null,
    addressHintSection: (@Composable () -> Unit)? = null,
    onProviderCreated: ((String) -> Unit)? = null,
) {
    val platformUiActions = LocalPlatformUiActions.current
    val availableProviderPresets = remember(localInferenceAvailable) {
        if (localInferenceAvailable) {
            PROVIDER_PRESETS
        } else {
            PROVIDER_PRESETS.filterNot { it.protocolType is ProtocolType.Local }
        }
    }
    val presetLabels = availableProviderPresets.associateWith { it.label() }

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
    var lastProbeResult by remember { mutableStateOf<ProviderConnectionProbeResult?>(null) }
    var loadedConnection by remember { mutableStateOf<Triple<ProtocolType, String, Boolean>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val noticeController = LocalInfinityNoticeController.current
    val oauthFilledMsg = stringResource(Res.string.oauth_openrouter_success_filled)
    val scope = rememberCoroutineScope()
    val latestOAuthCallback by rememberUpdatedState<(String) -> Unit> { apiKey ->
        secretInput = apiKey
        credentialUpdate = CredentialUpdate.Replace(apiKey)
        connectionTestState = ProviderConnectionTestState.Idle
        connectionTestFailureMessage = null
        noticeController?.show(severity = InfinityNoticeSeverity.SUCCESS, message = oauthFilledMsg, source = InfinityNoticeSource.MODEL)
    }
    val openRouterOAuth = remember(scope, platformUiActions) {
        OpenRouterOAuthStateMachine(
            scope = scope,
            onApiKeyReceived = { latestOAuthCallback(it) },
            openBrowser = { url -> platformUiActions.openExternalUrl(url) },
            bindLoopback = {
                val server = OpenRouterLoopbackServer.bind()
                object : OpenRouterOAuthLoopbackHandle {
                    override val callbackUrl: String get() = server.callbackUrl
                    override suspend fun awaitCallback(expectedState: String): OpenRouterOAuthCallbackOutcome =
                        when (val result = server.awaitAuthorizationCode(expectedState = expectedState)) {
                            is OpenRouterCallbackResult.Authorized -> OpenRouterOAuthCallbackOutcome.Authorized(result.code)
                            OpenRouterCallbackResult.StateMismatch -> OpenRouterOAuthCallbackOutcome.StateMismatch
                            OpenRouterCallbackResult.TimedOut, is OpenRouterCallbackResult.Failed ->
                                OpenRouterOAuthCallbackOutcome.Rejected
                            OpenRouterCallbackResult.Cancelled -> OpenRouterOAuthCallbackOutcome.Cancelled
                        }
                    override fun close() = server.close()
                }
            },
            generatePkce = {
                val pair = OpenRouterOAuth.generatePkcePair()
                OpenRouterOAuthPkce(pair.codeVerifier, pair.codeChallenge, pair.state)
            },
            buildAuthUrl = { callbackUrl, codeChallenge, state ->
                OpenRouterOAuth.buildAuthorizationUrl(
                    callbackUrl = callbackUrl,
                    codeChallenge = codeChallenge,
                    state = state,
                )
            },
            exchangeCode = { code, codeVerifier ->
                when (val result = OpenRouterOAuth.exchangeAuthorizationCodeWithRetry(code, codeVerifier)) {
                    is OpenRouterExchangeResult.Success -> OpenRouterOAuthExchangeOutcome.Success(result.apiKey)
                    is OpenRouterExchangeResult.NetworkOrBlocked -> OpenRouterOAuthExchangeOutcome.NetworkOrBlocked
                    is OpenRouterExchangeResult.Rejected, OpenRouterExchangeResult.InvalidResponse ->
                        OpenRouterOAuthExchangeOutcome.Rejected
                }
            },
        )
    }
    DisposableEffect(openRouterOAuth) {
        onDispose { openRouterOAuth.cancel() }
    }
    val connectionProbe = ProviderConnectionProbe.processScoped
    val draft = LocalProviderFormDraft.current
    var hydrated by remember(providerId) { mutableStateOf(false) }
    DisposableEffect(draft, providerId) {
        onDispose {
            if (draft != null && hydrated) {
                draft.input = ProviderFormInput(
                    name, selectedPreset, baseUrl, localProtocol, variantProtocol,
                    sessionHeadersEnabled, sessionHeaderName,
                )
            }
        }
    }

    LaunchedEffect(providerId) {
        if (providerId != null) {
            val headerSettings = viewModel.getProviderSessionHeaders(providerId)
            sessionHeadersEnabled = headerSettings.enabled
            sessionHeaderName = headerSettings.name
            val config = viewModel.getProviderSummary(providerId)
            if (config != null) {
                unavailableLocalConfiguration =
                    config.protocolType is ProtocolType.Local && !localInferenceAvailable
                name = config.name.takeUnless(::isDefaultProviderName).orEmpty()
                baseUrl = config.baseUrl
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
                        it is ProtocolType.Local && !localInferenceAvailable
                    } ?: ProtocolType.Generic_OpenAI_Compat
                    variantProtocol = null
                } else if (config.protocolType != selectedPreset.protocolType) {
                    variantProtocol = config.protocolType
                } else {
                    variantProtocol = null
                }
                loadedConnection = Triple(config.protocolType, config.baseUrl, false)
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
        draft?.input?.let { previous ->
            name = previous.name
            selectedPreset = previous.preset
            baseUrl = previous.baseUrl
            localProtocol = previous.localProtocol
            variantProtocol = previous.variant
            sessionHeadersEnabled = previous.headersEnabled
            sessionHeaderName = previous.headerName
        }
        hydrated = true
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
    val credentialKindMismatch = hasCredential && credentialUpdate is CredentialUpdate.Preserve &&
        originalUsesVertex != null && originalUsesVertex != selectedUsesVertex
    val sessionHeaderNameValid = (!sessionHeadersEnabled && sessionHeaderName.isEmpty()) ||
        SessionHeaderPolicy.isValidName(sessionHeaderName)

    val saveWithSessionHeaders: suspend (ProtocolType, String, CredentialUpdate, String, String?) -> String =
        { protocol, url, credential, model, providerName ->
            check(sessionHeaderNameValid) { "会话请求头名称无效" }
            val savedEnabled = sessionHeadersEnabled
            val savedName = sessionHeaderName
            val savedId = onSave(protocol, url, credential, model, providerName, false)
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
                    val connectionChanged = loadedConnection != Triple(effectiveProtocol, baseUrl, false) ||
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
                        viewModel.clearProviderConnectionTest(savedId)
                    }
                    if (providerId != null) {
                        onNavigateToModels()
                    } else if (onProviderCreated != null) {
                        onProviderCreated(savedId)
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
                val proxyUnavailableMsg = getString(Res.string.provider_form_test_failed_proxy_unavailable)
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
                                        useBuiltInProxy = false,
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
                            detail = proxyUnavailableMsg,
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
                        } ?: getString(
                            when (probeResult.reason) {
                                ProviderConnectionProbeFailure.AUTHENTICATION_REJECTED -> Res.string.provider_form_test_failed_auth
                                ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE -> Res.string.provider_form_test_failed_network
                                ProviderConnectionProbeFailure.ENDPOINT_INVALID -> Res.string.provider_form_test_failed_endpoint
                                ProviderConnectionProbeFailure.CREDENTIALS_INVALID -> Res.string.provider_form_test_failed_credentials
                                ProviderConnectionProbeFailure.CREDENTIALS_MISSING -> Res.string.provider_form_test_failed_missing
                                ProviderConnectionProbeFailure.RESPONSE_INVALID -> Res.string.provider_form_test_failed_response
                            },
                        )
                        val prefix = getString(Res.string.common_cd_failed)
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
            saveFailed -> InfinityStatusKind.Error to getString(Res.string.provider_form_save_failed)
            else -> when (connectionTestState) {
                ProviderConnectionTestState.Idle, ProviderConnectionTestState.Testing -> null
                ProviderConnectionTestState.Success ->
                    InfinityStatusKind.Success to getString(Res.string.provider_form_connection_ok)
                ProviderConnectionTestState.Unavailable ->
                    InfinityStatusKind.Info to getString(Res.string.provider_form_connection_unavailable)
                ProviderConnectionTestState.Error -> InfinityStatusKind.Error to
                    (connectionTestFailureMessage ?: getString(Res.string.common_cd_failed))
            }
        }
        val (kind, message) = terminalNotice ?: return@LaunchedEffect
        host.showStatus(kind, message, source = InfinityNoticeSource.MODEL)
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
                    name = presetLabels[preset] ?: preset.name
                    baseUrl = preset.defaultBaseUrl
                }
                presetMenuExpanded = false
                connectionTestState = ProviderConnectionTestState.Idle
                connectionTestFailureMessage = null
            },
            onVariantSelected = { variant ->
                variantProtocol = variant.protocolType
                baseUrl = variant.baseUrl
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
            onStartOpenRouterOAuth = openRouterOAuth::start,
            onRetryOpenRouterOAuth = openRouterOAuth::retry,
            onReopenOpenRouterOAuth = openRouterOAuth::reopenBrowser,
            onCancelOpenRouterOAuth = openRouterOAuth::cancel,
            onOpenConsoleKeyUrl = { url -> platformUiActions.openExternalUrl(url) },
            onDelete = { showDeleteConfirm = true },
        ),
        apiSourceSection = apiSourceSection,
        tailnetPeerSection = tailnetPeerSection,
        addressHintSection = addressHintSection,
    )

    if (showDeleteConfirm && providerId != null) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.settings_delete_provider_title),
            message = stringResource(Res.string.settings_delete_provider_message),
            confirmText = stringResource(Res.string.settings_btn_delete),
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

/** 平台默认的接口来源区（Android 在未显式传 slot 时兼容渲染公网/Tailscale 与内置代理；桌面端为空）。 */
@Composable
internal expect fun DefaultProviderFormApiSourceSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
)

/** 平台默认的 Tailnet 设备选择区（Android 兼容渲染；桌面端为空）。 */
@Composable
internal expect fun DefaultProviderFormTailnetPeerSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    initialPeerPickerOpen: Boolean,
)

/** 平台默认的地址路径提示区（Android 兼容渲染；桌面端为空）。 */
@Composable
internal expect fun DefaultProviderFormAddressHintSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ProviderFormContent(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    initialPeerPickerOpen: Boolean = false,
    apiSourceSection: (@Composable () -> Unit)? = null,
    tailnetPeerSection: (@Composable () -> Unit)? = null,
    addressHintSection: (@Composable () -> Unit)? = null,
) {
    val title = when {
        state.isEditing && state.name.isNotBlank() -> state.name
        state.isEditing -> stringResource(Res.string.provider_form_title_edit)
        else -> stringResource(Res.string.provider_form_title_add)
    }
    InfinitySettingsPageLayout(
        title = title,
        onBack = actions.onBack,
        modifier = modifier,
    ) { contentPadding ->
        val density = LocalDensity.current
        val imeVisible = WindowInsets.ime.getBottom(density) > 0
        // 键盘弹出时只让出键盘高出导航栏的部分：底部按钮栏自带导航栏内边距，整段 imePadding 会把导航栏算两次。
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(PROVIDER_FORM_LIST_TAG),
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                if (state.unavailableLocalConfiguration) {
                    animatedFormItem("local-unavailable") {
                        ProviderFormNotice(stringResource(Res.string.local_inference_release_unavailable))
                    }
                }
                if (state.legacyMigrationBlocked) {
                    animatedFormItem("legacy-migration") {
                        ProviderFormNotice(stringResource(Res.string.provider_form_legacy_migration_required))
                    }
                }
                // 提供商：预设、自定义协议与显示名称。
                animatedFormItem("preset") {
                    InfinitySettingsSection(title = stringResource(Res.string.provider_form_group_provider)) {
                        ProviderPresetSelector(state = state, actions = actions)
                        if (state.selectedPreset.name == "Custom") {
                            InfinityGroupDivider()
                            ProviderProtocolSelector(state = state, actions = actions)
                        }
                        if (!state.isLocal) {
                            InfinityGroupDivider()
                            InfinityFieldRow(
                                label = stringResource(Res.string.provider_form_label_name),
                                value = state.name,
                                onValueChange = actions.onNameChange,
                                placeholder = stringResource(Res.string.provider_form_placeholder_name),
                            )
                        }
                    }
                }
                if (state.isLocal) {
                    animatedFormItem("local-section") {
                        LocalProviderSection(state = state, actions = actions)
                    }
                } else {
                    animatedFormItem("interface-section") {
                        ProviderInterfaceSection(
                            state = state,
                            actions = actions,
                            initialPeerPickerOpen = initialPeerPickerOpen,
                            apiSourceSection = apiSourceSection,
                            tailnetPeerSection = tailnetPeerSection,
                            addressHintSection = addressHintSection,
                        )
                    }
                    animatedFormItem("cloud-section") {
                        CloudProviderSection(state = state, actions = actions)
                    }
                    animatedFormItem("advanced-section") {
                        ProviderSessionHeaderFields(
                            enabled = state.sessionHeadersEnabled,
                            name = state.sessionHeaderName,
                            onEnabled = actions.onSessionHeadersEnabled,
                            onName = actions.onSessionHeaderName,
                        )
                    }
                }
                if (state.deleteEntry != UnavailableReasons.ProviderDeleteEntry.HIDDEN) {
                    animatedFormItem("delete") {
                        InfinityButton(
                            text = stringResource(Res.string.provider_form_delete),
                            onClick = actions.onDelete,
                            variant = InfinityButtonVariant.DestructiveSurface,
                            size = InfinityButtonSize.Large,
                            icon = Icons.Rounded.DeleteOutline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = InfinitySpacing.Large)
                                .testTag(UiTags.PROVIDER_FORM_DELETE),
                        )
                    }
                }
            }
            AnimatedVisibility(visible = !state.isLocal, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    ProviderFormActionsSection(
                        state = state,
                        actions = actions,
                        modifier = Modifier.padding(
                            start = InfinitySpacing.ScreenHorizontal,
                            top = 10.dp,
                            end = InfinitySpacing.ScreenHorizontal,
                            // 键盘弹出时按钮贴近键盘，只留小间距；收起后保持原有手势区留白。
                            bottom = (
                                contentPadding.calculateBottomPadding() -
                                    if (imeVisible) ProviderFormActionsImeTrim else 0.dp
                                ).coerceAtLeast(0.dp),
                        ),
                    )
                }
            }
        }
    }
}

/** 键盘弹出时从底部按钮栏留白中减去的高度：骨架给的 24dp 底部留白减到 12dp。 */
private val ProviderFormActionsImeTrim = 12.dp

/** 表单中按条件出现的分组与提示：出现时淡入、其余分组平滑让位。 */
private fun LazyListScope.animatedFormItem(key: String, content: @Composable () -> Unit) =
    item(key) { Box(Modifier.animateItem()) { content() } }

/** 预设提供商弹出层宽度（含搜索栏与权益徽章，比默认宽一些）。 */
private val ProviderProtocolPopoverWidth = 360.dp

@Composable
private fun ProviderPresetBadgePill(
    badge: ProviderPresetBadge,
    modifier: Modifier = Modifier,
) {
    val tone = when (badge.tone) {
        ProviderBadgeTone.PRIMARY -> ProviderPresetBadgeChipTone.PRIMARY
        ProviderBadgeTone.SUCCESS -> ProviderPresetBadgeChipTone.SUCCESS
        ProviderBadgeTone.NEUTRAL -> ProviderPresetBadgeChipTone.NEUTRAL
    }
    ProviderPresetBadgeChip(
        label = stringResource(badge.labelResource),
        tone = tone,
        modifier = modifier,
    )
}

@Composable
private fun ProviderProtocolSelector(state: ProviderFormUiState, actions: ProviderFormActions) {
    val selectedProtocolLabel = state.localProtocol.label()
    // 4 项闭合自定义接口协议使用紧贴行尾的轻量下拉选单，点选即生效关闭。
    InfinitySettingsItem(
        title = stringResource(Res.string.provider_form_protocol_type),
        onClick = { actions.onProtocolMenuExpandedChange(true) },
        modifier = Modifier
            .infinityMenuHost(active = state.protocolMenuExpanded)
            .semantics { stateDescription = selectedProtocolLabel }
            .testTag("provider_protocol_picker"),
        trailingContent = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 180.dp)) {
                        Text(
                            text = selectedProtocolLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                InfinityDropdownMenu(
                    expanded = state.protocolMenuExpanded,
                    onDismissRequest = { actions.onProtocolMenuExpandedChange(false) },
                    alignToAnchorEnd = true,
                ) {
                    CUSTOM_PROTOCOL_OPTIONS.forEach { protocol ->
                        val selected = protocol == state.localProtocol
                        val (drawable, fallbackIcon, brandKey) = when (protocol) {
                            ProtocolType.Generic_OpenAI_Compat -> Triple(Res.drawable.ic_provider_openai, null, "openai")
                            ProtocolType.OpenAI_Responses -> Triple(null, Icons.Rounded.Hub, "openai")
                            ProtocolType.Anthropic_Messages -> Triple(Res.drawable.ic_provider_anthropic, null, "anthropic")
                            ProtocolType.Google_Gemini -> Triple(Res.drawable.ic_provider_gemini, null, "google")
                            else -> Triple(null, Icons.Rounded.Psychology, null)
                        }
                        val accent = brandAccentColor(brandKey)
                        InfinityMenuItem(
                            leadingIcon = {
                                if (drawable != null) {
                                    Icon(
                                        painter = painterResource(drawable),
                                        contentDescription = null,
                                        tint = if (isMulticolorBrandDrawable(drawable)) {
                                            Color.Unspecified
                                        } else {
                                            accent ?: LocalContentColor.current
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = fallbackIcon ?: Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = accent ?: LocalContentColor.current,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            text = {
                                Text(
                                    text = protocol.label(),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            selected = selected,
                            onClick = {
                                actions.onProtocolSelected(protocol)
                                actions.onProtocolMenuExpandedChange(false)
                            },
                        )
                    }
                }
            }
        },
    )
}

/** 预设提供商：点按打开带搜索、中立地域分组与权益小徽章的底部面板（宽窗口下贴着本行弹出）选择。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderPresetSelector(state: ProviderFormUiState, actions: ProviderFormActions) {
    val anchor = rememberInfinityPopoverAnchor()
    val title = stringResource(Res.string.provider_form_preset_title)
    val selectedLabel = state.selectedPreset.label()
    val hostOnly = providerHostLabel(state.selectedPreset.defaultBaseUrl).takeIf { it.isNotEmpty() }
    var presetQuery by remember(state.presetMenuExpanded) { mutableStateOf("") }
    val presetLabels = state.availablePresets.associateWith { it.label() }
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(role = Role.Button) {
                if (!anchor.consumeRecentDismiss()) actions.onPresetMenuExpandedChange(true)
            }
            .infinityPointerHand()
            .infinityPopoverAnchor(anchor)
            .testTag(UiTags.PROVIDER_FORM_PRESET_PICKER)
            .semantics { stateDescription = selectedLabel }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderPresetIcon(state.selectedPreset, selected = false, tileSize = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                state.selectedPreset.badges.forEach { badge ->
                    ProviderPresetBadgePill(badge)
                }
            }
            if (hostOnly != null) {
                Text(
                    text = hostOnly,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = scheme.onSurfaceVariant,
        )
    }
    InfinityBottomSheet(
        show = state.presetMenuExpanded,
        scrollContent = true,
        title = title,
        onDismiss = { actions.onPresetMenuExpandedChange(false) },
        popover = InfinityPopoverSpec(anchor, width = ProviderProtocolPopoverWidth),
    ) {
        InfinitySearchBar(
            value = presetQuery,
            onValueChange = { presetQuery = it },
            placeholder = stringResource(Res.string.provider_preset_search_placeholder),
            borderless = true,
            modifier = Modifier
                .padding(bottom = 10.dp)
                .testTag("provider_preset_search"),
        )
        val trimmedQuery = presetQuery.trim()
        val regions = listOf(
            ProviderPresetRegion.OAUTH_ONE_CLICK,
            ProviderPresetRegion.CHINA,
            ProviderPresetRegion.GLOBAL,
            ProviderPresetRegion.CUSTOM_LOCAL,
        )
        regions.forEach { region ->
            val items = state.availablePresets.filter { preset ->
                preset.region == region && (
                    trimmedQuery.isEmpty() ||
                        preset.name.contains(trimmedQuery, ignoreCase = true) ||
                        presetLabels[preset].orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                        preset.defaultBaseUrl.contains(trimmedQuery, ignoreCase = true)
                    )
            }
            if (items.isNotEmpty()) {
                InfinityOptionSectionHeader(title = stringResource(region.titleRes))
                BettboxListGroup(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    items.forEachIndexed { idx, preset ->
                        if (idx > 0) InfinityGroupDivider(startInset = 60.dp)
                        val selected = preset == state.selectedPreset
                        val itemHost = providerHostLabel(preset.defaultBaseUrl).takeIf { it.isNotEmpty() }
                        val subtitle = when {
                            itemHost != null && preset.variants.size > 1 -> {
                                val countLabel = stringResource(Res.string.provider_preset_variants_count, preset.variants.size)
                                "$itemHost · $countLabel" // wrap-check: allow 预设主机与变体数摘要
                            }
                            itemHost != null -> itemHost
                            else -> null
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clickable(role = Role.RadioButton) { actions.onPresetSelected(preset) }
                                .infinityPointerHand()
                                .semantics {
                                    role = Role.RadioButton
                                    this.selected = selected
                                }
                                .testTag("provider_preset:${preset.name}")
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProviderPresetIcon(preset, selected, tileSize = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    InfinityScrollingLine(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = presetLabels[preset] ?: preset.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    preset.badges.forEach { badge ->
                                        ProviderPresetBadgePill(badge)
                                    }
                                }
                                if (subtitle != null) {
                                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProviderPresetIcon(preset: ProviderPreset, selected: Boolean, tileSize: Dp = 34.dp) {
    val scheme = MaterialTheme.colorScheme
    val brand = remember(preset.name, preset.defaultBaseUrl) {
        ModelBrandResolver.brandKey(preset.name, preset.defaultBaseUrl)
    }
    val accent = brandAccentColor(brand)
    val bg = when {
        accent != null -> accent.copy(alpha = if (selected) 0.20f else 0.12f)
        selected -> scheme.primaryContainer.copy(alpha = 0.72f)
        else -> scheme.surfaceContainerHighest.copy(alpha = 0.85f)
    }
    val rim = if (accent != null) accent.copy(alpha = 0.20f) else scheme.outlineVariant.copy(alpha = 0.35f)
    val tint = accent ?: if (selected) scheme.primary else scheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(InfinityShapeTokens.Chip)
            .background(bg)
            .border(0.5.dp, rim, InfinityShapeTokens.Chip),
        contentAlignment = Alignment.Center,
    ) {
        val iconRes = preset.iconRes
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isMulticolorBrandDrawable(iconRes)) Color.Unspecified else tint,
                modifier = Modifier.size(tileSize * 0.54f),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(tileSize * 0.54f),
            )
        }
    }
}

/** 接口：可选平台 API 源（公网 / Tailscale / 内置代理）、预设端点变体快切、可选设备行、接口地址与可选地址提示。 */
@Composable
private fun ProviderInterfaceSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    initialPeerPickerOpen: Boolean,
    apiSourceSection: (@Composable () -> Unit)?,
    tailnetPeerSection: (@Composable () -> Unit)?,
    addressHintSection: (@Composable () -> Unit)?,
) {
    val variants = state.selectedPreset.variants
    val effectiveProtocol = when {
        state.selectedPreset.name == "Custom" -> state.localProtocol
        state.variantProtocol != null -> state.variantProtocol
        else -> state.selectedPreset.protocolType
    }
    InfinitySettingsSection(
        title = stringResource(Res.string.provider_form_group_interface),
    ) {
        if (apiSourceSection != null) {
            apiSourceSection()
            InfinityGroupDivider()
        } else {
            DefaultProviderFormApiSourceSection(state = state, actions = actions)
        }
        if (variants.size > 1) {
            val activeVariant = variants.firstOrNull { variant ->
                variant.protocolType == effectiveProtocol &&
                    state.baseUrl.trim().trimEnd('/').equals(variant.baseUrl.trimEnd('/'), ignoreCase = true)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.provider_preset_variant_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfinitySegmentedControl(
                    segments = variants.mapIndexed { index, variant ->
                        val isDuplicateProtocol = variants.count { it.protocolType == variant.protocolType } > 1
                        InfinitySegment(
                            value = variant,
                            label = variant.displayLabel(),
                            tag = if (isDuplicateProtocol) {
                                "provider_variant:${variant.protocolType.persistedId}:$index"
                            } else {
                                "provider_variant:${variant.protocolType.persistedId}"
                            },
                        )
                    },
                    selected = activeVariant,
                    onSelect = actions.onVariantSelected,
                    fillWidth = variants.size <= 2,
                    compact = true,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth().testTag("provider_preset_variants"),
                )
            }
            InfinityGroupDivider()
        }
        if (tailnetPeerSection != null) {
            tailnetPeerSection()
            InfinityGroupDivider()
        } else {
            DefaultProviderFormTailnetPeerSection(
                state = state,
                actions = actions,
                initialPeerPickerOpen = initialPeerPickerOpen,
            )
        }
        InfinityFieldRow(
            label = stringResource(Res.string.provider_form_label_url),
            value = state.baseUrl,
            onValueChange = actions.onBaseUrlChange,
            placeholder = stringResource(Res.string.provider_form_placeholder_url),
            monospace = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            help = cleartextUrlHelp(state.baseUrl),
            error = if (!state.endpointValid) {
                stringResource(
                    when {
                        state.protocolUnsupported -> Res.string.provider_form_protocol_unsupported
                        else -> Res.string.provider_form_http_url_required
                    },
                )
            } else {
                null
            },
        )
        if (addressHintSection != null) {
            addressHintSection()
        } else {
            DefaultProviderFormAddressHintSection(state = state, actions = actions)
        }
    }
}

/** 凭证与授权：支持 OpenRouter 一键 OAuth 复用、控制台快捷领 Key 与无框密钥行。 */
@Composable
private fun CloudProviderSection(state: ProviderFormUiState, actions: ProviderFormActions) {
    val scheme = MaterialTheme.colorScheme
    val platformUiActions = LocalPlatformUiActions.current
    val supportsOAuth = state.selectedPreset.supportsOAuth
    val consoleUrl = state.selectedPreset.consoleKeyUrl?.takeUnless { state.usesVertexCredential }
    InfinitySettingsSection(
        title = stringResource(Res.string.provider_form_group_credentials),
        footer = stringResource(Res.string.provider_form_credentials_footer),
        typographicFooter = true,
    ) {
        if (supportsOAuth) {
            ProviderFormOpenRouterOAuthBanner(
                oauthState = state.openRouterOAuthState,
                onStart = actions.onStartOpenRouterOAuth,
                onRetry = actions.onRetryOpenRouterOAuth,
                onReopen = actions.onReopenOpenRouterOAuth,
                onCancel = actions.onCancelOpenRouterOAuth,
                onOpenBuiltInProxy = actions.onOpenBuiltInProxySettings,
            )
            InfinityGroupDivider()
        }
        if (consoleUrl != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = InfinitySpacing.RowHorizontal, end = InfinitySpacing.RowHorizontal, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (supportsOAuth) Res.string.provider_form_manual_key_hint
                        else Res.string.provider_form_console_helper_label,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                InfinityButton(
                    text = stringResource(Res.string.provider_form_get_key_console),
                    onClick = {
                        val handler = actions.onOpenConsoleKeyUrl
                        if (handler != null) {
                            handler(consoleUrl)
                        } else {
                            platformUiActions.openExternalUrl(consoleUrl)
                        }
                    },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    modifier = Modifier.testTag("provider_form_open_console"),
                )
            }
        }
        SecretField(
            value = state.secretInput,
            onValueChange = actions.onSecretChange,
            hasStoredSecret = state.hasStoredCredential,
            onRevealRequest = actions.onRevealSecret,
            onClear = actions.onClearSecret,
            modifier = if (state.credentialKindMismatch) {
                Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
            } else {
                Modifier
            },
            placeholder = stringResource(
                if (state.usesVertexCredential) {
                    Res.string.provider_form_paste_json
                } else {
                    Res.string.provider_form_placeholder_api_key
                },
            ),
            label = stringResource(
                if (state.usesVertexCredential) {
                    Res.string.provider_form_label_sa
                } else {
                    Res.string.provider_form_label_api_key
                },
            ),
            supportingText = if (state.credentialKindMismatch) stringResource(Res.string.provider_form_credential_kind_changed) else null,
            isError = state.credentialKindMismatch,
            frameless = true,
        )
    }
}

@Composable
private fun ProviderFormOpenRouterOAuthBanner(
    oauthState: OpenRouterOAuthUiState,
    onStart: () -> Unit,
    onRetry: () -> Unit,
    onReopen: () -> Unit,
    onCancel: () -> Unit,
    onOpenBuiltInProxy: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val supportsBuiltInProxy = LocalPlatformCapabilities.current.supportsBuiltInProxy
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (oauthState) {
            OpenRouterOAuthUiState.Idle -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Field)
                        .background(scheme.primary.copy(alpha = 0.11f))
                        .border(0.8.dp, scheme.primary.copy(alpha = 0.28f), InfinityShapeTokens.Field)
                        .padding(12.dp)
                        .testTag("provider_form_openrouter_oauth_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.oauth_openrouter_card_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(Res.string.oauth_openrouter_card_subtitle),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    InfinityButton(
                        text = stringResource(Res.string.oauth_openrouter_btn_signin),
                        onClick = onStart,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        modifier = Modifier.testTag("provider_form_openrouter_oauth_btn"),
                    )
                }
            }

            is OpenRouterOAuthUiState.WaitingBrowser, OpenRouterOAuthUiState.Exchanging -> {
                val exchanging = oauthState is OpenRouterOAuthUiState.Exchanging
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InfinityShapeTokens.Field)
                        .background(scheme.surfaceContainerHigh)
                        .border(0.8.dp, scheme.primary.copy(alpha = 0.35f), InfinityShapeTokens.Field)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(
                                    if (exchanging) Res.string.oauth_openrouter_exchanging_title
                                    else Res.string.oauth_openrouter_waiting_title,
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(Res.string.oauth_openrouter_waiting_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!exchanging) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfinityButton(
                                text = stringResource(Res.string.common_cancel),
                                onClick = onCancel,
                                variant = InfinityButtonVariant.Outline,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = stringResource(Res.string.oauth_openrouter_btn_reopen),
                                onClick = onReopen,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            is OpenRouterOAuthUiState.Failed -> {
                val isNetwork = oauthState.kind == OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED
                val tint = if (isNetwork) domain.warning else scheme.error
                val titleText = stringResource(
                    when (oauthState.kind) {
                        OpenRouterOAuthFailureKind.NETWORK_OR_BLOCKED -> Res.string.oauth_openrouter_err_network_title
                        OpenRouterOAuthFailureKind.REJECTED -> Res.string.oauth_openrouter_err_rejected
                        OpenRouterOAuthFailureKind.STATE_MISMATCH -> Res.string.oauth_openrouter_err_state
                        OpenRouterOAuthFailureKind.BROWSER_UNAVAILABLE -> Res.string.oauth_openrouter_err_browser
                    },
                )
                if (!isNetwork) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Field)
                            .background(tint.copy(alpha = 0.10f))
                            .border(0.8.dp, tint.copy(alpha = 0.35f), InfinityShapeTokens.Field)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityButton(
                            text = stringResource(Res.string.oauth_openrouter_btn_retry),
                            onClick = onRetry,
                            variant = InfinityButtonVariant.AccentSurface,
                            size = InfinityButtonSize.Compact,
                            icon = Icons.Rounded.Refresh,
                            accentOverride = tint,
                            modifier = Modifier.testTag("provider_form_openrouter_oauth_retry_btn"),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InfinityShapeTokens.Field)
                            .background(tint.copy(alpha = 0.10f))
                            .border(0.8.dp, tint.copy(alpha = 0.35f), InfinityShapeTokens.Field)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(
                                if (supportsBuiltInProxy) Res.string.oauth_openrouter_err_network_desc_form
                                else Res.string.desktop_oauth_openrouter_err_network_desc,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (supportsBuiltInProxy) {
                                InfinityButton(
                                    text = stringResource(Res.string.oauth_openrouter_proxy_action),
                                    onClick = onOpenBuiltInProxy,
                                    variant = InfinityButtonVariant.Outline,
                                    size = InfinityButtonSize.Compact,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            InfinityButton(
                                text = stringResource(Res.string.oauth_openrouter_btn_retry),
                                onClick = onRetry,
                                variant = InfinityButtonVariant.AccentSurface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Refresh,
                                accentOverride = tint,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("provider_form_openrouter_oauth_retry_btn"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 底部操作栏：测试结果以状态条贴在“测试连接 / 保存”上方。 */
@Composable
private fun ProviderFormActionsSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    modifier: Modifier = Modifier,
) {
    val testing = state.connectionTestState == ProviderConnectionTestState.Testing
    val connectionStatusDescription = when (state.connectionTestState) {
        ProviderConnectionTestState.Idle -> null
        ProviderConnectionTestState.Testing -> stringResource(Res.string.provider_form_testing)
        ProviderConnectionTestState.Success -> stringResource(Res.string.common_cd_success)
        ProviderConnectionTestState.Unavailable -> stringResource(Res.string.provider_form_connection_unavailable)
        ProviderConnectionTestState.Error -> stringResource(Res.string.common_cd_failed)
    }
    val globalNotice = LocalInfinityNoticeController.current
    val strip: Pair<InfinityStatusKind, String>? = when {
        state.saveFailed -> InfinityStatusKind.Error to stringResource(Res.string.provider_form_save_failed)
        else -> when (state.connectionTestState) {
            ProviderConnectionTestState.Idle -> null
            ProviderConnectionTestState.Testing -> InfinityStatusKind.Info to stringResource(Res.string.provider_form_testing)
            ProviderConnectionTestState.Success -> InfinityStatusKind.Success to stringResource(Res.string.provider_form_connection_ok)
            ProviderConnectionTestState.Unavailable ->
                InfinityStatusKind.Info to stringResource(Res.string.provider_form_connection_unavailable)
            ProviderConnectionTestState.Error -> InfinityStatusKind.Error to
                (state.connectionTestFailureMessage ?: stringResource(Res.string.common_cd_failed))
        }
    }
    // 进行中状态由“测试”按钮自带加载圈承担；终态结果与保存失败在路由层发往全局悬浮胶囊，纯内容区仅在无全局胶囊时回退显示状态条。
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small)) {
        if (globalNotice == null) {
            AnimatedVisibility(visible = strip != null, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                strip?.let { (kind, message) ->
                    InfinityStatusStrip(
                        kind = kind,
                        message = message,
                        busy = testing,
                        modifier = Modifier.testTag(UiTags.PROVIDER_FORM_STATUS_STRIP),
                    )
                }
            }
        }
        // 文字单行；窄屏大字号并排放不下时整组竖排，保存在上；改用闪电测试图标与勾选保存图标。
        InfinityPillRow(modifier = Modifier.fillMaxWidth(), spacing = 10.dp) {
            InfinityButton(
                onClick = actions.onTestConnection,
                variant = InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Large,
                enabled = !testing && !state.isSaving && state.endpointValid &&
                    !state.protocolUnsupported && !state.legacyMigrationBlocked &&
                    !state.credentialKindMismatch && state.sessionHeaderNameValid,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        connectionStatusDescription?.let { stateDescription = it }
                    },
            ) {
                if (testing) {
                    InfinityCircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LocalContentColor.current,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = stringResource(
                        if (testing) Res.string.provider_form_testing else Res.string.provider_form_btn_test,
                    ),
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityButton(
                onClick = actions.onSave,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = state.endpointValid && !state.protocolUnsupported &&
                    !state.legacyMigrationBlocked && !state.credentialKindMismatch && state.sessionHeaderNameValid && !state.isSaving &&
                    state.connectionTestState != ProviderConnectionTestState.Testing,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                if (state.isSaving) {
                    InfinityCircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LocalContentColor.current,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Text(
                    text = stringResource(
                        if (state.isSaving) Res.string.provider_form_saving else Res.string.provider_form_btn_save,
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 表单顶部的阻断提示（本地推理不可用、旧协议需迁移凭证）。 */
@Composable
private fun ProviderFormNotice(message: String) {
    InfinityStatusStrip(
        kind = InfinityStatusKind.Error,
        message = message,
        modifier = Modifier.padding(bottom = InfinitySpacing.Large),
    )
}

@Composable
private fun LocalProviderSection(state: ProviderFormUiState, actions: ProviderFormActions) {
    InfinitySettingsSection(
        title = stringResource(Res.string.settings_batch1_local_inference),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityButton(
                text = stringResource(Res.string.local_models_title),
                onClick = actions.onLocalPrimaryAction,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        }
    }
}

internal fun isHttpProviderEndpoint(value: String): Boolean = runCatching {
    val uri = URI(value)
    (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) && !uri.host.isNullOrBlank()
}.getOrDefault(false)

internal fun isProviderEndpointAllowed(protocol: ProtocolType, value: String): Boolean =
    when {
        protocol is ProtocolType.Local -> true
        isRetiredProviderProtocol(protocol) -> false
        !isHttpProviderEndpoint(value) -> false
        else -> runCatching {
            when (protocol) {
                ProtocolType.Google_VertexAI -> ProviderEndpointResolver.resolve(
                    protocol = protocol,
                    configuredBaseUrl = value,
                    target = ProviderEndpointTarget.VertexInference(
                        projectId = "endpoint-check",
                        location = VERTEX_DEFAULT_LOCATION,
                        model = "endpoint-check",
                        streaming = false,
                    ),
                )
                else -> ProviderEndpointResolver.resolve(
                    protocol = protocol,
                    configuredBaseUrl = value,
                    operation = ProviderEndpointOperation.INFERENCE,
                )
            }
        }.isSuccess
    }

internal fun isRetiredProviderProtocol(protocol: ProtocolType): Boolean =
    protocol == ProtocolType.Cohere_Chat || protocol == ProtocolType.Yi_ZeroOne

internal fun localProviderModelsForConnection(state: SlotState): List<String> =
    state.modelName.trim().takeIf { state.isLoaded && it.isNotEmpty() }?.let(::listOf).orEmpty()

internal fun credentialUpdateForSecretInput(
    input: String,
    hasStoredCredential: Boolean,
): CredentialUpdate = when {
    input.isNotBlank() -> CredentialUpdate.Replace(input)
    hasStoredCredential -> CredentialUpdate.Preserve
    else -> CredentialUpdate.Clear
}
