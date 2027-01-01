package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.CloudMediaPreset
import com.promenar.infinity.data.model.MediaModelSettings
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ResolvedModelPricing
import com.promenar.infinity.resources.shared_loading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.cloudMediaPresetsFor
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.model.matchCloudMediaPreset
import com.promenar.infinity.data.model.mediaPresetSettings
import com.promenar.infinity.data.model.params.ModelReasoningConfig
import com.promenar.infinity.data.model.resolveRemoteModelPricing
import com.promenar.infinity.data.model.withRecordedUserEdits
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.generation_failure_auth
import com.promenar.infinity.resources.generation_failure_invalid_request
import com.promenar.infinity.resources.generation_failure_network
import com.promenar.infinity.resources.generation_failure_quota
import com.promenar.infinity.resources.generation_failure_rate_limit
import com.promenar.infinity.resources.generation_failure_rate_limit_retry
import com.promenar.infinity.resources.generation_failure_server
import com.promenar.infinity.resources.generation_failure_timeout
import com.promenar.infinity.resources.generation_failure_unknown
import com.promenar.infinity.resources.media_preset_gemini_2_5_flash_tts
import com.promenar.infinity.resources.media_preset_gemini_2_5_pro_tts
import com.promenar.infinity.resources.media_preset_gemini_3_8_flash_lite_tts
import com.promenar.infinity.resources.media_preset_gemini_3_8_flash_tts
import com.promenar.infinity.resources.media_preset_gemini_lyria_3_5
import com.promenar.infinity.resources.media_preset_gemini_lyria_3_clip
import com.promenar.infinity.resources.media_preset_gemini_lyria_3_pro
import com.promenar.infinity.resources.media_preset_minimax_h3
import com.promenar.infinity.resources.media_preset_minimax_h3_highspeed
import com.promenar.infinity.resources.media_preset_minimax_h3_lite
import com.promenar.infinity.resources.media_preset_minimax_h3_max
import com.promenar.infinity.resources.media_preset_minimax_hailuo_02
import com.promenar.infinity.resources.media_preset_minimax_s2v_01
import com.promenar.infinity.resources.media_preset_minimax_speech_2_8_hd
import com.promenar.infinity.resources.media_preset_minimax_speech_2_8_turbo
import com.promenar.infinity.resources.media_preset_openai_gpt_4o_mini_tts
import com.promenar.infinity.resources.media_preset_seedance_1_0_pro
import com.promenar.infinity.resources.media_preset_seedance_1_0_pro_fast
import com.promenar.infinity.resources.media_preset_seedance_2_0
import com.promenar.infinity.resources.media_preset_seedance_2_0_fast
import com.promenar.infinity.resources.media_preset_seedance_2_5
import com.promenar.infinity.resources.media_settings_title
import com.promenar.infinity.resources.local_model_editor_delete_file
import com.promenar.infinity.resources.model_editor_capabilities_none
import com.promenar.infinity.resources.model_editor_capabilities_tap_hint
import com.promenar.infinity.resources.model_editor_classified_enabled
import com.promenar.infinity.resources.model_editor_copy_id
import com.promenar.infinity.resources.model_editor_delete
import com.promenar.infinity.resources.model_editor_group_cloud_media
import com.promenar.infinity.resources.model_editor_group_specs
import com.promenar.infinity.resources.model_editor_id_copied
import com.promenar.infinity.resources.model_editor_list_separator
import com.promenar.infinity.resources.model_editor_media_preset
import com.promenar.infinity.resources.model_editor_media_preset_none
import com.promenar.infinity.resources.model_editor_media_settings_image_subtitle
import com.promenar.infinity.resources.model_editor_media_settings_item
import com.promenar.infinity.resources.model_editor_media_settings_music_subtitle
import com.promenar.infinity.resources.model_editor_media_settings_speech_subtitle
import com.promenar.infinity.resources.model_editor_media_settings_video_subtitle
import com.promenar.infinity.resources.model_editor_media_test_action
import com.promenar.infinity.resources.model_editor_media_test_running
import com.promenar.infinity.resources.model_editor_media_test_success
import com.promenar.infinity.resources.model_editor_pricing_cache_read
import com.promenar.infinity.resources.model_editor_pricing_customize
import com.promenar.infinity.resources.model_editor_pricing_footer
import com.promenar.infinity.resources.model_editor_pricing_input
import com.promenar.infinity.resources.model_editor_pricing_output
import com.promenar.infinity.resources.model_editor_pricing_section
import com.promenar.infinity.resources.model_editor_pricing_source_row
import com.promenar.infinity.resources.model_editor_test_action
import com.promenar.infinity.resources.model_editor_test_running
import com.promenar.infinity.resources.model_editor_type_pending
import com.promenar.infinity.resources.model_editor_unknown_notice
import com.promenar.infinity.resources.model_editor_unknown_notice_auto_enable
import com.promenar.infinity.resources.model_spec_context_label
import com.promenar.infinity.resources.model_spec_input_label
import com.promenar.infinity.resources.model_spec_unknown
import com.promenar.infinity.resources.provider_models_editor_capabilities
import com.promenar.infinity.resources.provider_models_editor_output_limit
import com.promenar.infinity.resources.provider_models_editor_title
import com.promenar.infinity.resources.provider_models_editor_type
import com.promenar.infinity.resources.provider_models_editor_user_overrides
import com.promenar.infinity.resources.provider_models_field_display_name
import com.promenar.infinity.resources.provider_models_field_model_id
import com.promenar.infinity.resources.provider_models_placeholder_model_id
import com.promenar.infinity.resources.provider_models_test_success
import com.promenar.infinity.resources.settings_btn_cancel
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.token_pricing_reset_done
import com.promenar.infinity.resources.token_pricing_saved
import com.promenar.infinity.ui.common.InfinityBackButton
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHeaderTitle
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMultiChoiceSheet
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** 只由计价相关字段决定。编辑名称或切换能力时复用当前结果。 */
internal data class EditorPricingKey(
    val remoteId: String,
    val sourceId: String?,
    val owner: String?,
    val custom: ModelPricing?,
) {
    constructor(model: ModelInfo) : this(model.remoteModelId, model.sourceProviderId, model.providerOwnedBy, model.customPricing)

    fun resolve(): ResolvedModelPricing? = resolveRemoteModelPricing(remoteId, custom) {
        ModelCatalogRuntime.resolver.resolve(
            remoteModelId = remoteId,
            sourceProviderId = sourceId,
            ownedBy = owner,
        ).pricing
    }
}

/** 空结果与查询尚未完成需要区分，避免加载期间把目录价误作空值提交。 */
private data class EditorPrice(val resolved: ResolvedModelPricing?)

/** 进程级计价解析 LRU 缓存：规格库解析器刷新时自动失效，双端异步查价复开模型零等待。 */
private object EditorPricingCache {
    private const val MAX_ENTRIES = 128
    private var cachedResolver: Any? = null
    private val entries = object : LinkedHashMap<EditorPricingKey, EditorPrice>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<EditorPricingKey, EditorPrice>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(key: EditorPricingKey): EditorPrice? {
        val currentResolver = ModelCatalogRuntime.resolver
        if (cachedResolver !== currentResolver) {
            entries.clear()
            cachedResolver = currentResolver
            return null
        }
        return entries[key]
    }

    @Synchronized
    fun put(key: EditorPricingKey, price: EditorPrice) {
        val currentResolver = ModelCatalogRuntime.resolver
        if (cachedResolver !== currentResolver) {
            entries.clear()
            cachedResolver = currentResolver
        }
        entries[key] = price
    }
}

/**
 * 模型编辑整页（与模型列表同屏切换）：顶栏一键测速、品牌身份头卡、自适应规格与时间线、
 * 两行均衡零裁切类型选择器、可视化能力胶囊、会话请求头与统一语义红删除操作。
 * 修改即时保存；返回由宿主页的系统返回与预测性返回处理，本页左上角返回按钮调用 [onClose]。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ModelEditorScreen(
    model: ModelInfo,
    testState: ModelTestState,
    onClose: () -> Unit,
    onUpdate: (ModelInfo) -> Unit,
    onTest: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    autoEnableOnClassify: Boolean = false,
    onAutoEnableConsumed: () -> Unit = {},
    onOpenMediaSettings: (() -> Unit)? = null,
    onSetMediaSettings: ((MediaModelSettings?) -> Unit)? = null,
    onSetCustomPricing: ((ModelPricing?) -> Unit)? = null,
    providerProtocolType: ProtocolType = ProtocolType.Generic_OpenAI_Compat,
    providerBaseUrl: String? = null,
    localSectionContent: (@Composable () -> Unit)? = null,
    deleteButtonLabel: String? = null,
    testStatusOverride: String? = null,
) {
    val platformUiActions = LocalPlatformUiActions.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val noticeHost = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme

    var showDeleteConfirmation by remember(model.id) { mutableStateOf(false) }
    var selectedType by remember(model.id) { mutableStateOf(model.type) }
    var editName by remember(model.id) { mutableStateOf(model.name) }
    var editRemoteModelId by remember(model.id) { mutableStateOf(model.remoteModelId) }
    var editContext by remember(model.id) { mutableStateOf(model.contextLength.toString()) }
    var editOutput by remember(model.id) { mutableStateOf(model.maxOutputTokens) }
    var sessionHeaderMode by remember(model.id) { mutableStateOf(model.sessionHeaderMode) }
    var reasoningConfig by remember(model.id) { mutableStateOf(model.reasoningConfig) }
    var activeCaps by remember(model.id) { mutableStateOf(model.capabilities.toSet()) }
    var editingLimit by remember(model.id) { mutableStateOf<ModelSpecField?>(null) }
    var showCapabilities by remember(model.id) { mutableStateOf(false) }
    var showMediaPresetPicker by remember(model.id) { mutableStateOf(false) }
    var showPricingEditor by remember(model.id) { mutableStateOf(false) }
    val pricingKey = EditorPricingKey(model)
    val asyncPricing = onSetCustomPricing != null && !LocalInspectionMode.current
    val resolvedPriceState = remember(pricingKey, asyncPricing) {
        mutableStateOf(if (asyncPricing) EditorPricingCache.get(pricingKey) else null)
    }
    if (asyncPricing && resolvedPriceState.value == null) {
        // 双端统一将目录匹配与静态价格表首次加载放到后台并写入进程级 LRU，行和编辑面板共享同一份价格。
        LaunchedEffect(pricingKey) {
            val loaded = withContext(Dispatchers.Default) {
                EditorPricingCache.get(pricingKey) ?: EditorPrice(pricingKey.resolve()).also {
                    EditorPricingCache.put(pricingKey, it)
                }
            }
            resolvedPriceState.value = loaded
        }
    }

    // 同步或其它入口改动了模型时，以最新快照为准重置本地编辑态。
    LaunchedEffect(
        model.id,
        model.type,
        model.name,
        model.remoteModelId,
        model.contextLength,
        model.maxOutputTokens,
        model.capabilities,
        model.sessionHeaderMode,
        model.reasoningConfig,
    ) {
        selectedType = model.type
        editName = model.name
        editRemoteModelId = model.remoteModelId
        editContext = model.contextLength.toString()
        editOutput = model.maxOutputTokens
        activeCaps = model.capabilities.toSet()
        sessionHeaderMode = model.sessionHeaderMode
        reasoningConfig = model.reasoningConfig
    }

    LaunchedEffect(selectedType, editName, editRemoteModelId, editContext, editOutput, activeCaps, sessionHeaderMode, reasoningConfig) {
        val updated = model.copy(
            remoteModelId = editRemoteModelId.trim(),
            type = selectedType,
            name = editName,
            contextLength = editContext.toIntOrNull() ?: model.contextLength,
            maxOutputTokens = editOutput,
            capabilities = activeCaps.toList(),
            sessionHeaderMode = sessionHeaderMode,
            reasoningConfig = reasoningConfig?.takeIf { it.isEffectiveOverride() },
        )
        if (updated != model) {
            onUpdate(updated.withRecordedUserEdits(model))
        }
    }

    val identityFooter = modelIdentityFooter(model)
    val isUnknownType = normalizedModelFilterType(selectedType) == "unknown"
    val domain = MaterialTheme.infinityDomainColors
    val contextTokens = editContext.toIntOrNull() ?: model.contextLength
    val effectiveMedia = model.effectiveMediaSettings()
    val mediaPresetGroup = when (selectedType.lowercase()) {
        "video" -> MediaGroup.VIDEO
        "speech", "audio" -> MediaGroup.SPEECH
        "music" -> MediaGroup.MUSIC
        else -> null
    }
    val matchedCloudPreset = remember(effectiveMedia) { matchCloudMediaPreset(effectiveMedia) }
    val isLocalProtocol = providerProtocolType is ProtocolType.Local
    val visibleTypeSpecs = remember(isLocalProtocol) {
        if (isLocalProtocol) {
            ModelTypeSpecs.filter { it.key in setOf("chat", "reasoning", "embedding", "rerank") }
        } else {
            ModelTypeSpecs
        }
    }
    val isMediaModel = !isLocalProtocol &&
        (selectedType.lowercase() in setOf("video", "audio", "speech", "music", "realtime", "image") || effectiveMedia != null)
    val isTesting = testState == ModelTestState.Testing
    val statusText = testStatusOverride ?: modelTestStatus(testState, isMediaModel)
    val latestStatusText by rememberUpdatedState(statusText)
    var lastObservedTestState by remember(model.id) { mutableStateOf(testState) }
    LaunchedEffect(model.id, testState, noticeHost) {
        val previous = lastObservedTestState
        lastObservedTestState = testState
        val host = noticeHost ?: return@LaunchedEffect
        if (previous == testState) return@LaunchedEffect
        val text = latestStatusText ?: return@LaunchedEffect
        when (testState) {
            is ModelTestState.Success -> {
                host.history.recover(InfinityNoticeSource.MODEL, model.id)
                host.show(InfinityNoticeSeverity.SUCCESS, text, source = InfinityNoticeSource.MODEL, eventId = model.id)
            }
            is ModelTestState.Error -> host.show(
                InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.MODEL, eventId = model.id,
            )
            ModelTestState.Idle, ModelTestState.Testing -> Unit
        }
    }
    val heroSubtitle = model.canonicalModelId?.takeIf { it.isNotBlank() }
        ?: editRemoteModelId.ifBlank { model.id.substringAfter("::", model.id) }
    val copyIdLabel = stringResource(Res.string.model_editor_copy_id)
    val copiedTemplate = stringResource(Res.string.model_editor_id_copied, heroSubtitle)

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.provider_models_editor_title),
        modifier = modifier.testTag(UiTags.providerModelsEditorSheet(model.id)),
        headerFrosted = true,
        header = {
            TopAppBar(
                title = {
                    InfinityHeaderTitle(
                        text = stringResource(Res.string.provider_models_editor_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    InfinityBackButton(
                        onClick = onClose,
                        modifier = Modifier.testTag(UiTags.providerModelsEditorCloseAction(model.id)),
                    )
                },
                actions = {
                    InfinityButton(
                        onClick = if (isTesting) onCancel else onTest,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        enabled = !isUnknownType || isTesting,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag(UiTags.providerModelsEditorTestAction(model.id)),
                    ) {
                        if (isTesting) {
                            InfinityCircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current,
                            )
                        } else {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                when {
                                    isTesting -> Res.string.settings_btn_cancel
                                    isMediaModel -> Res.string.model_editor_media_test_action
                                    else -> Res.string.model_editor_test_action
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = scheme.onBackground,
                    navigationIconContentColor = scheme.onSurfaceVariant,
                ),
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .testTag(UiTags.providerModelsEditorList(model.id)),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            if (noticeHost == null) {
                item("test-feedback") {
                    AnimatedVisibility(
                        visible = statusText != null,
                        enter = InfinityMotion.expandIn,
                        exit = InfinityMotion.shrinkOut,
                    ) {
                        statusText?.let { text ->
                            val kind = when (testState) {
                                is ModelTestState.Success -> InfinityStatusKind.Success
                                is ModelTestState.Error -> InfinityStatusKind.Error
                                else -> InfinityStatusKind.Info
                            }
                            InfinityStatusStrip(
                                kind = kind,
                                message = text,
                                busy = isTesting,
                                modifier = Modifier
                                    .padding(bottom = InfinitySpacing.Medium)
                                    .semantics {
                                        liveRegion = LiveRegionMode.Polite
                                        stateDescription = text
                                    },
                            )
                        }
                    }
                }
            }
            item("identity") {
                InfinitySettingsGroup(
                    footer = identityFooter,
                    footerModifier = Modifier.testTag(UiTags.providerModelsEditorSource(model.id)),
                    typographicFooter = true,
                    bottomSpacing = if (isUnknownType) 12.dp else InfinitySpacing.SectionGap,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModelBrandTile(
                            modelId = model.canonicalModelId ?: editRemoteModelId,
                            size = 44.dp,
                            shape = RoundedCornerShape(13.dp),
                            fallbackIcon = modelTypeIcon(selectedType),
                            withHairlineBorder = true,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = editName.ifBlank { heroSubtitle },
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button, onClickLabel = copyIdLabel) {
                                        if (platformUiActions !== NoopPlatformUiActions) {
                                            platformUiActions.copyToClipboard(heroSubtitle)
                                        } else {
                                            clipboard.setText(AnnotatedString(heroSubtitle))
                                        }
                                        noticeHost?.show(InfinityNoticeSeverity.INFO, copiedTemplate, source = InfinityNoticeSource.MODEL)
                                    }
                                    .infinityPointerHand()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = heroSubtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = copyIdLabel,
                                    tint = scheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        if (onToggle != null) {
                            Spacer(Modifier.width(8.dp))
                            InfinitySwitch(
                                checked = model.enabled,
                                onCheckedChange = if (isUnknownType && !model.enabled) null else { { onToggle() } },
                                enabled = !isUnknownType || model.enabled,
                            )
                        }
                    }
                    InfinityGroupDivider(startInset = 16.dp)
                    InfinityFieldRow(
                        label = stringResource(Res.string.provider_models_field_display_name),
                        value = editName,
                        onValueChange = { editName = it },
                        fieldModifier = Modifier.testTag(UiTags.providerModelsNameField(model.id)),
                    )
                    if (!isLocalProtocol) {
                        InfinityGroupDivider(startInset = 16.dp)
                        InfinityFieldRow(
                            label = stringResource(Res.string.provider_models_field_model_id),
                            value = editRemoteModelId,
                            onValueChange = { editRemoteModelId = it },
                            placeholder = stringResource(Res.string.provider_models_placeholder_model_id),
                            monospace = true,
                        )
                    }
                }
            }
            item("unknown-notice") {
                AnimatedVisibility(
                    visible = isUnknownType,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    InfinityStatusStrip(
                        kind = InfinityStatusKind.Warning,
                        message = stringResource(
                            if (autoEnableOnClassify && !model.enabled) {
                                Res.string.model_editor_unknown_notice_auto_enable
                            } else {
                                Res.string.model_editor_unknown_notice
                            },
                        ),
                        modifier = Modifier
                            .padding(bottom = 16.dp)
                            .testTag(UiTags.providerModelsEditorUnknownNotice(model.id)),
                    )
                }
            }
            item("type") {
                InfinitySettingsSection(
                    title = stringResource(Res.string.provider_models_editor_type),
                    trailingHeader = if (isUnknownType) stringResource(Res.string.model_editor_type_pending) else null,
                    trailingHeaderColor = if (isUnknownType) domain.warning else null,
                    groupBorder = if (isUnknownType) BorderStroke(1.dp, domain.warning.copy(alpha = 0.42f)) else null,
                    typographicFooter = true,
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("model_editor_type_picker"),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        visibleTypeSpecs.forEach { spec ->
                            val isSelected = normalizedModelFilterType(selectedType) == spec.key
                            val label = stringResource(spec.labelRes)
                            val classifiedEnabledText = if (isUnknownType && autoEnableOnClassify && !model.enabled) {
                                stringResource(Res.string.model_editor_classified_enabled, label)
                            } else null
                            InfinityFilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (spec.key != selectedType) {
                                        val wasUnknown = normalizedModelFilterType(selectedType) == "unknown"
                                        val nextCaps = capabilitiesForTypeChange(activeCaps, spec.key)
                                        activeCaps = nextCaps
                                        selectedType = spec.key
                                        val existingMediaGroup = model.mediaSettings?.group
                                        val nextMediaGroup = when (spec.key.lowercase()) {
                                            "video" -> MediaGroup.VIDEO
                                            "speech", "audio" -> MediaGroup.SPEECH
                                            "music" -> MediaGroup.MUSIC
                                            "image" -> MediaGroup.IMAGE
                                            else -> null
                                        }
                                        if (existingMediaGroup != null && existingMediaGroup != nextMediaGroup) {
                                            onSetMediaSettings?.invoke(null)
                                        }
                                        if (wasUnknown && autoEnableOnClassify && !model.enabled && onToggle != null) {
                                            val updated = model.copy(
                                                remoteModelId = editRemoteModelId.trim(),
                                                type = spec.key,
                                                name = editName,
                                                contextLength = editContext.toIntOrNull() ?: model.contextLength,
                                                maxOutputTokens = editOutput,
                                                capabilities = nextCaps.toList(),
                                                sessionHeaderMode = sessionHeaderMode,
                                                reasoningConfig = reasoningConfig?.takeIf { it.isEffectiveOverride() },
                                            )
                                            onUpdate(updated.withRecordedUserEdits(model))
                                            onToggle()
                                            onAutoEnableConsumed()
                                            classifiedEnabledText?.let {
                                                noticeHost?.show(InfinityNoticeSeverity.SUCCESS, it, source = InfinityNoticeSource.MODEL)
                                            }
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = LocalContentColor.current,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = spec.icon,
                                        contentDescription = null,
                                        tint = LocalContentColor.current,
                                        modifier = Modifier.size(13.dp),
                                    )
                                },
                                showSelectedCheck = false,
                                modifier = Modifier
                                    .semantics {
                                        role = Role.RadioButton
                                        selected = isSelected
                                    }
                                    .testTag(UiTags.providerModelsTypeAction(model.id, spec.key)),
                            )
                        }
                    }
                }
            }
            if (localSectionContent != null) {
                item("local-section") {
                    localSectionContent()
                }
            }
            if (!isLocalProtocol) item("cloud-media") {
                val showCloudMediaSection = mediaPresetGroup != null || (onOpenMediaSettings != null && effectiveMedia != null)
                AnimatedVisibility(
                    visible = showCloudMediaSection,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (mediaPresetGroup != null) {
                        val presetIcon = when (mediaPresetGroup) {
                            MediaGroup.VIDEO -> Icons.Rounded.Movie
                            MediaGroup.SPEECH -> Icons.Rounded.RecordVoiceOver
                            MediaGroup.MUSIC -> Icons.Rounded.MusicNote
                            MediaGroup.IMAGE -> Icons.Rounded.Image
                        }
                        val currentPresetLabel = matchedCloudPreset?.let { stringResource(cloudMediaPresetLabelRes(it)) }
                            ?: stringResource(Res.string.model_editor_media_preset_none)
                        val canPickPreset = onSetMediaSettings != null
                        val presetMenuOpen = showMediaPresetPicker && canPickPreset
                        InfinitySettingsSection(
                            title = stringResource(Res.string.model_editor_group_cloud_media),
                            typographicFooter = true,
                        ) {
                            // 媒体参数预设采用行尾贴合下拉选单，点选即绑定协议并关闭。
                            InfinitySettingsItem(
                                title = stringResource(Res.string.model_editor_media_preset),
                                icon = presetIcon,
                                onClick = { if (canPickPreset) showMediaPresetPicker = true },
                                modifier = Modifier
                                    .infinityMenuHost(active = presetMenuOpen)
                                    .semantics { stateDescription = currentPresetLabel }
                                    .testTag(UiTags.providerModelsMediaPresetPicker(model.id)),
                                trailingContent = {
                                    Box {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            InfinityScrollingLine(Modifier.widthIn(max = 180.dp)) {
                                                Text(
                                                    text = currentPresetLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                            if (canPickPreset) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = scheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (canPickPreset) {
                                            InfinityDropdownMenu(
                                                expanded = showMediaPresetPicker,
                                                onDismissRequest = { showMediaPresetPicker = false },
                                                alignToAnchorEnd = true,
                                            ) {
                                                InfinityMenuItem(
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.NotInterested,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    },
                                                    text = {
                                                        Text(
                                                            text = stringResource(Res.string.model_editor_media_preset_none),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                    selected = matchedCloudPreset == null,
                                                    onClick = {
                                                        onSetMediaSettings(null)
                                                        showMediaPresetPicker = false
                                                    },
                                                    modifier = Modifier.testTag(UiTags.providerModelsMediaPresetOption("none")),
                                                )
                                                cloudMediaPresetsFor(mediaPresetGroup).forEach { preset ->
                                                    InfinityMenuItem(
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = presetIcon,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                            )
                                                        },
                                                        text = {
                                                            Text(
                                                                text = stringResource(cloudMediaPresetLabelRes(preset)),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        },
                                                        selected = matchedCloudPreset == preset,
                                                        onClick = {
                                                            onSetMediaSettings(mediaPresetSettings(preset))
                                                            showMediaPresetPicker = false
                                                        },
                                                        modifier = Modifier.testTag(UiTags.providerModelsMediaPresetOption(preset.name)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                            if (onOpenMediaSettings != null && effectiveMedia != null) {
                                InfinityGroupDivider()
                                InfinitySettingsItem(
                                    title = stringResource(Res.string.model_editor_media_settings_item),
                                    subtitle = stringResource(
                                        when (mediaPresetGroup) {
                                            MediaGroup.VIDEO -> Res.string.model_editor_media_settings_video_subtitle
                                            MediaGroup.SPEECH -> Res.string.model_editor_media_settings_speech_subtitle
                                            MediaGroup.MUSIC -> Res.string.model_editor_media_settings_music_subtitle
                                            MediaGroup.IMAGE -> Res.string.model_editor_media_settings_image_subtitle
                                        },
                                    ),
                                    icon = Icons.Rounded.Tune,
                                    showChevron = true,
                                    onClick = onOpenMediaSettings,
                                )
                            }
                        }
                    } else if (onOpenMediaSettings != null && effectiveMedia != null) {
                        InfinitySettingsSection(
                            title = stringResource(Res.string.media_settings_title),
                            typographicFooter = true,
                        ) {
                            InfinitySettingsItem(
                                title = stringResource(Res.string.model_editor_media_settings_item),
                                subtitle = stringResource(Res.string.model_editor_media_settings_image_subtitle),
                                icon = Icons.Rounded.Image,
                                showChevron = true,
                                onClick = onOpenMediaSettings,
                            )
                        }
                    }
                }
            }
            item("specs") {
                val unknown = stringResource(Res.string.model_spec_unknown)
                fun tokenCell(field: ModelSpecField, label: String, tokens: Int, onClick: (() -> Unit)?) = ModelSpecCell(
                    field = field,
                    label = label,
                    shortValue = formatTokenShort(tokens).ifEmpty { unknown },
                    exactValue = tokens.takeIf { it > 0 }?.let { formatTokenExact(it) },
                    source = modelSpecSource(model, field),
                    onClick = onClick,
                    tag = UiTags.providerModelsSpecCell(model.id, field.name),
                )
                val primaryCells = buildList {
                    add(
                        tokenCell(
                            ModelSpecField.Context,
                            stringResource(Res.string.model_spec_context_label),
                            contextTokens,
                        ) { editingLimit = ModelSpecField.Context },
                    )
                    add(
                        tokenCell(
                            ModelSpecField.Output,
                            stringResource(Res.string.provider_models_editor_output_limit),
                            editOutput,
                        ) { editingLimit = ModelSpecField.Output },
                    )
                    if (model.inputTokens > 0 && model.inputTokens != contextTokens) {
                        add(
                            tokenCell(
                                ModelSpecField.Input,
                                stringResource(Res.string.model_spec_input_label),
                                model.inputTokens,
                                null,
                            ),
                        )
                    }
                }
                InfinitySettingsSection(
                    title = stringResource(Res.string.model_editor_group_specs),
                    typographicFooter = true,
                ) {
                    ModelSpecGrid(primaryCells)
                    if (!isLocalProtocol || !model.knowledgeCutoff.isNullOrBlank() || !model.releaseDate.isNullOrBlank()) {
                        InfinityGroupDivider(startInset = 0.dp)
                        ModelSpecTimelineRow(
                            knowledgeCutoff = model.knowledgeCutoff,
                            releaseDate = model.releaseDate,
                            cutoffTag = UiTags.providerModelsSpecCell(model.id, ModelSpecField.KnowledgeCutoff.name),
                        )
                    }
                }
            }
            if (onSetCustomPricing != null) {
                item("pricing") {
                    val price = if (asyncPricing) resolvedPriceState.value else remember(pricingKey) { EditorPrice(pricingKey.resolve()) }
                    val resolvedPricing = price?.resolved
                    val pricing = resolvedPricing?.pricing
                    InfinitySettingsSection(
                        title = stringResource(Res.string.model_editor_pricing_section),
                        footer = stringResource(Res.string.model_editor_pricing_footer),
                        typographicFooter = true,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                stringResource(Res.string.model_editor_pricing_input) to formatUsdPerMillion(pricing?.inputPerMillion),
                                stringResource(Res.string.model_editor_pricing_output) to formatUsdPerMillion(pricing?.outputPerMillion),
                                stringResource(Res.string.model_editor_pricing_cache_read) to formatUsdPerMillion(pricing?.cacheReadPerMillion),
                            ).forEach { (label, value) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = if (pricing != null) scheme.onSurface else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        InfinityGroupDivider(startInset = 16.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (price == null) stringResource(Res.string.shared_loading) else stringResource(
                                    Res.string.model_editor_pricing_source_row,
                                    pricingSourceLabel(resolvedPricing?.source),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            InfinityButton(
                                text = stringResource(Res.string.model_editor_pricing_customize),
                                onClick = { showPricingEditor = true },
                                enabled = price != null,
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Edit,
                            )
                        }
                    }
                }
            }
            item("capabilities") {
                val activeLower = activeCaps.mapTo(mutableSetOf()) { it.lowercase() }
                val selectedSpecs = ModelCapabilitySpecs.filter { it.key in activeLower }
                val capabilityChoices = modelCapabilityChoices(model.id).let { choices ->
                    if (isLocalProtocol) choices.filterNot { it.value.equals("vision", ignoreCase = true) } else choices
                }
                val capabilitiesTitle = stringResource(Res.string.provider_models_editor_capabilities)
                InfinitySettingsSection(
                    title = capabilitiesTitle,
                    trailingHeader = stringResource(Res.string.model_editor_capabilities_tap_hint, selectedSpecs.size),
                    typographicFooter = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(role = Role.Button) { showCapabilities = true }
                            .infinityPointerHand()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag(UiTags.providerModelsCapabilityPicker(model.id)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectedSpecs.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.model_editor_capabilities_none),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                selectedSpecs.forEach { spec ->
                                    Surface(
                                        shape = InfinityShapeTokens.Small,
                                        color = scheme.surfaceContainerHighest.copy(alpha = 0.65f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = spec.icon,
                                                contentDescription = null,
                                                tint = scheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = stringResource(spec.labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (showCapabilities) {
                    InfinityMultiChoiceSheet(
                        show = true,
                        title = capabilitiesTitle,
                        choices = capabilityChoices,
                        selected = activeCaps,
                        onToggle = { key -> activeCaps = if (key in activeCaps) activeCaps - key else activeCaps + key },
                        onDismiss = { showCapabilities = false },
                    )
                }
            }
            val showReasoningControl = !isMediaModel && selectedType.lowercase() !in setOf("embedding", "rerank")
            if (showReasoningControl) {
                item("reasoning-control") {
                    ModelReasoningControlSetting(
                        modelId = model.id,
                        remoteModelId = editRemoteModelId.trim().ifBlank { model.remoteModelId },
                        selectedType = selectedType,
                        protocolType = providerProtocolType,
                        baseUrl = providerBaseUrl,
                        providerReasoning = model.providerMetadata?.reasoningMetadata,
                        localReasoning = model.localReasoning,
                        config = reasoningConfig,
                        onConfigChange = { reasoningConfig = it },
                    )
                }
            }
            if (!isLocalProtocol) {
                item("session-headers") {
                    ModelSessionHeaderSetting(mode = sessionHeaderMode, onMode = { sessionHeaderMode = it })
                }
            }
            item("delete") {
                val resolvedDeleteLabel = deleteButtonLabel ?: stringResource(
                    if (isLocalProtocol) Res.string.local_model_editor_delete_file else Res.string.model_editor_delete,
                )
                InfinityButton(
                    text = resolvedDeleteLabel,
                    onClick = { showDeleteConfirmation = true },
                    variant = InfinityButtonVariant.DestructiveSurface,
                    size = InfinityButtonSize.Large,
                    icon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = InfinitySpacing.Large)
                        .testTag(UiTags.providerModelsEditorDeleteAction(model.id)),
                )
            }
        }
    }

    // 首次点开限制项才创建面板，关闭时保留原实例完成退场。
    val lastLimit = com.promenar.infinity.ui.theme.rememberLastNonNull(editingLimit, model.id)
    if (lastLimit != null) {
        val context = lastLimit == ModelSpecField.Context
        ModelTokenLimitSheet(
            show = editingLimit != null,
            title = stringResource(if (context) Res.string.model_spec_context_label else Res.string.provider_models_editor_output_limit),
            value = if (context) contextTokens else editOutput,
            quickValues = if (context) ContextQuickValues else OutputQuickValues,
            onValueChange = { if (context) editContext = it.toString() else editOutput = it },
            onDismiss = { editingLimit = null },
            fieldTag = if (context) UiTags.providerModelsContextField(model.id) else UiTags.providerModelsOutputField(model.id),
        )
    }

    if (showPricingEditor && onSetCustomPricing != null && (!asyncPricing || resolvedPriceState.value != null)) {
        val resolvedPricing = if (asyncPricing) resolvedPriceState.value?.resolved else remember(pricingKey) { pricingKey.resolve() }
        val savedMsg = stringResource(Res.string.token_pricing_saved)
        val resetMsg = stringResource(Res.string.token_pricing_reset_done)
        ModelPricingEditorSheet(
            modelName = editName.ifBlank { heroSubtitle },
            brandModelId = model.canonicalModelId ?: editRemoteModelId,
            providerLabel = model.providerName.takeIf { it.isNotBlank() },
            currentPricing = resolvedPricing?.pricing,
            pricingSource = resolvedPricing?.source,
            hasCustomOverride = model.customPricing != null,
            onDismiss = { showPricingEditor = false },
            onSave = { pricing ->
                onSetCustomPricing(pricing)
                showPricingEditor = false
                noticeHost?.show(
                    InfinityNoticeSeverity.SUCCESS,
                    if (pricing != null) savedMsg else resetMsg,
                    source = InfinityNoticeSource.MODEL,
                )
            },
        )
    }

    if (showDeleteConfirmation) {
        val confirmTitle = deleteButtonLabel ?: stringResource(
            if (isLocalProtocol) Res.string.local_model_editor_delete_file else Res.string.model_editor_delete,
        )
        InfinityConfirmDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            modifier = Modifier.testTag(UiTags.providerModelsEditorDeleteConfirmDialog(model.id)),
            title = confirmTitle,
            message = model.name,
            confirmText = stringResource(Res.string.shared_btn_delete),
            confirmButtonModifier = Modifier.testTag(
                UiTags.providerModelsEditorDeleteConfirmButton(model.id),
            ),
            isDestructive = true,
            onConfirm = {
                showDeleteConfirmation = false
                onDelete()
            },
            onCancel = { showDeleteConfirmation = false },
        )
    }
}

/** 身份组脚注：用户手动改过的字段（规范 ID 已提升至顶部品牌头卡可一键复制）。 */
@Composable
private fun modelIdentityFooter(model: ModelInfo): String? {
    val edited = model.userEditedFields
    val editedLabels = listOfNotNull(
        if ("remoteModelId" in edited) stringResource(Res.string.provider_models_field_model_id) else null,
        if ("name" in edited) stringResource(Res.string.provider_models_field_display_name) else null,
        if ("type" in edited) stringResource(Res.string.provider_models_editor_type) else null,
        if ("capabilities" in edited) stringResource(Res.string.provider_models_editor_capabilities) else null,
        if ("contextLength" in edited) stringResource(Res.string.model_spec_context_label) else null,
        if ("maxOutputTokens" in edited) stringResource(Res.string.provider_models_editor_output_limit) else null,
        if ("pricing" in edited) stringResource(Res.string.model_editor_pricing_section) else null,
    )
    return editedLabels.takeIf { it.isNotEmpty() }?.let {
        stringResource(Res.string.provider_models_editor_user_overrides, it.joinToString(stringResource(Res.string.model_editor_list_separator)))
    }
}

internal fun cloudMediaPresetLabelRes(preset: CloudMediaPreset): StringResource = when (preset) {
    CloudMediaPreset.SEEDANCE_2_5 -> Res.string.media_preset_seedance_2_5
    CloudMediaPreset.SEEDANCE_2_0 -> Res.string.media_preset_seedance_2_0
    CloudMediaPreset.SEEDANCE_2_0_FAST -> Res.string.media_preset_seedance_2_0_fast
    CloudMediaPreset.SEEDANCE_1_0_PRO -> Res.string.media_preset_seedance_1_0_pro
    CloudMediaPreset.SEEDANCE_1_0_PRO_FAST -> Res.string.media_preset_seedance_1_0_pro_fast
    CloudMediaPreset.MINIMAX_H3 -> Res.string.media_preset_minimax_h3
    CloudMediaPreset.MINIMAX_H3_HIGHSPEED -> Res.string.media_preset_minimax_h3_highspeed
    CloudMediaPreset.MINIMAX_H3_LITE -> Res.string.media_preset_minimax_h3_lite
    CloudMediaPreset.MINIMAX_H3_MAX -> Res.string.media_preset_minimax_h3_max
    CloudMediaPreset.MINIMAX_HAILUO_02 -> Res.string.media_preset_minimax_hailuo_02
    CloudMediaPreset.MINIMAX_S2V_01 -> Res.string.media_preset_minimax_s2v_01
    CloudMediaPreset.GEMINI_3_8_FLASH_TTS -> Res.string.media_preset_gemini_3_8_flash_tts
    CloudMediaPreset.GEMINI_3_8_FLASH_LITE_TTS -> Res.string.media_preset_gemini_3_8_flash_lite_tts
    CloudMediaPreset.GEMINI_2_5_FLASH_TTS -> Res.string.media_preset_gemini_2_5_flash_tts
    CloudMediaPreset.GEMINI_2_5_PRO_TTS -> Res.string.media_preset_gemini_2_5_pro_tts
    CloudMediaPreset.MINIMAX_SPEECH_2_8_HD -> Res.string.media_preset_minimax_speech_2_8_hd
    CloudMediaPreset.MINIMAX_SPEECH_2_8_TURBO -> Res.string.media_preset_minimax_speech_2_8_turbo
    CloudMediaPreset.OPENAI_GPT_4O_MINI_TTS -> Res.string.media_preset_openai_gpt_4o_mini_tts
    CloudMediaPreset.GEMINI_LYRIA_3_5 -> Res.string.media_preset_gemini_lyria_3_5
    CloudMediaPreset.GEMINI_LYRIA_3_PRO -> Res.string.media_preset_gemini_lyria_3_pro
    CloudMediaPreset.GEMINI_LYRIA_3_CLIP -> Res.string.media_preset_gemini_lyria_3_clip
}

@Composable
private fun modelTestStatus(testState: ModelTestState, isMediaModel: Boolean): String? = when (testState) {
    ModelTestState.Idle -> null
    ModelTestState.Testing -> stringResource(
        if (isMediaModel) Res.string.model_editor_media_test_running else Res.string.model_editor_test_running,
    )
    is ModelTestState.Success -> stringResource(
        if (testState.isMediaVerify || isMediaModel) {
            Res.string.model_editor_media_test_success
        } else {
            Res.string.provider_models_test_success
        },
        "${testState.latencyMs}ms",
    )
    is ModelTestState.Error -> when (testState.code) {
        GenerationFailureCode.NETWORK -> stringResource(Res.string.generation_failure_network)
        GenerationFailureCode.AUTH -> stringResource(Res.string.generation_failure_auth)
        GenerationFailureCode.RATE_LIMIT -> testState.retryAfterSeconds?.takeIf { it > 0 }?.let {
            stringResource(Res.string.generation_failure_rate_limit_retry, it)
        } ?: stringResource(Res.string.generation_failure_rate_limit)
        GenerationFailureCode.QUOTA -> stringResource(Res.string.generation_failure_quota)
        GenerationFailureCode.TIMEOUT -> stringResource(Res.string.generation_failure_timeout)
        GenerationFailureCode.INVALID_REQUEST -> stringResource(Res.string.generation_failure_invalid_request)
        GenerationFailureCode.SERVER -> stringResource(Res.string.generation_failure_server)
        else -> stringResource(Res.string.generation_failure_unknown)
    }
}
