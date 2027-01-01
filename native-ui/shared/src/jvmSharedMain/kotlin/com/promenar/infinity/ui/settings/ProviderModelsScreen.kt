package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.ui.common.LocalSettingsObjectColumns
import com.promenar.infinity.ui.common.LocalSettingsObjectSplit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.MediaModelSettings
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.stableModelId
import com.promenar.infinity.data.model.catalog.CatalogUpdateStatus
import com.promenar.infinity.data.model.catalog.ResolvedModelMetadata
import com.promenar.infinity.data.model.toLegacyType
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_cd_options
import com.promenar.infinity.resources.generation_failure_invalid_request
import com.promenar.infinity.resources.model_editor_list_separator
import com.promenar.infinity.resources.model_spec_retry
import com.promenar.infinity.resources.model_spec_update
import com.promenar.infinity.resources.model_spec_updating
import com.promenar.infinity.resources.provider_models_add
import com.promenar.infinity.resources.provider_models_add_auto_name
import com.promenar.infinity.resources.provider_models_add_catalog_ctx
import com.promenar.infinity.resources.provider_models_add_catalog_cutoff
import com.promenar.infinity.resources.provider_models_add_catalog_matched
import com.promenar.infinity.resources.provider_models_add_catalog_out
import com.promenar.infinity.resources.provider_models_add_catalog_release
import com.promenar.infinity.resources.provider_models_add_catalog_unmatched_hint
import com.promenar.infinity.resources.provider_models_add_catalog_unmatched_title
import com.promenar.infinity.resources.provider_models_add_custom
import com.promenar.infinity.resources.provider_models_add_manually
import com.promenar.infinity.resources.provider_models_add_submit_label
import com.promenar.infinity.resources.provider_models_capabilities_description
import com.promenar.infinity.resources.provider_models_context_description
import com.promenar.infinity.resources.provider_models_delete_all
import com.promenar.infinity.resources.provider_models_delete_all_message
import com.promenar.infinity.resources.provider_models_delete_all_title
import com.promenar.infinity.resources.provider_models_disable_all
import com.promenar.infinity.resources.provider_models_edit_provider
import com.promenar.infinity.resources.provider_models_enabled_count
import com.promenar.infinity.resources.provider_models_field_display_name
import com.promenar.infinity.resources.provider_models_field_model_id
import com.promenar.infinity.resources.provider_models_filter_all
import com.promenar.infinity.resources.provider_models_filter_empty
import com.promenar.infinity.resources.provider_models_filter_enabled
import com.promenar.infinity.resources.provider_models_filter_type_count
import com.promenar.infinity.resources.provider_models_last_sync
import com.promenar.infinity.resources.provider_models_loading
import com.promenar.infinity.resources.provider_models_never_synced
import com.promenar.infinity.resources.provider_models_placeholder_model_id
import com.promenar.infinity.resources.provider_models_placeholder_optional
import com.promenar.infinity.resources.provider_models_retry
import com.promenar.infinity.resources.provider_models_search
import com.promenar.infinity.resources.provider_models_search_empty
import com.promenar.infinity.resources.provider_models_spec_version_inline
import com.promenar.infinity.resources.provider_models_sync_action
import com.promenar.infinity.resources.provider_models_sync_failed
import com.promenar.infinity.resources.provider_models_sync_no_models
import com.promenar.infinity.resources.provider_models_syncing
import com.promenar.infinity.resources.provider_models_unknown_adjust_action
import com.promenar.infinity.resources.provider_models_unknown_unavailable
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityFieldRow
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySearchBar
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.ModelCapabilityBadge
import com.promenar.infinity.ui.common.ModelCapabilityBadges
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.bettboxListGroupItem
import com.promenar.infinity.ui.common.brandAccentColor
import com.promenar.infinity.ui.common.horizontalFadingEdges
import com.promenar.infinity.ui.common.infinityHorizontalWheelScroll
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.providerDisplayName
import com.promenar.infinity.ui.common.status.NoticeSeverity
import com.promenar.infinity.ui.common.status.UiStatusNotice
import com.promenar.infinity.ui.common.verticalFadingEdges
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 目录内切换对象时沿用各自的同步状态。关闭整个目录后由所属协程作用域取消。 */
internal class ProviderSyncRequest {
    val gate = ModelSyncGate()
    val running = mutableStateOf(false)
    val notice = mutableStateOf<UiStatusNotice?>(null)
    var job: Job? = null
}

internal class ProviderSyncRequests(val scope: CoroutineScope? = null) {
    private val requests = mutableMapOf<String, ProviderSyncRequest>()

    fun forProvider(id: String): ProviderSyncRequest = requests.getOrPut(id) { ProviderSyncRequest() }

    fun remove(id: String) {
        requests.remove(id)?.job?.cancel()
    }
}

internal val LocalProviderSyncRequests = compositionLocalOf<ProviderSyncRequests?> { null }

@Immutable
internal data class ProviderModelsScreenState(
    val providerName: String,
    val providerId: String,
    val isFetching: Boolean,
    val syncNotice: UiStatusNotice?,
    val models: List<ModelInfo>,
    val modelTestStates: Map<String, ModelTestState>,
    val catalogStatus: CatalogUpdateStatus? = null,
    /** 上次成功同步模型的时间；从未同步为 null。 */
    val lastSyncAtMillis: Long? = null,
    /** 用于顶栏品牌图标按主机精确解析与中转网关回退。 */
    val providerBaseUrl: String? = null,
    val providerProtocolType: ProtocolType = ProtocolType.Generic_OpenAI_Compat,
    val isTailnetProvider: Boolean = false,
)

@Immutable
internal data class ProviderModelsScreenActions(
    val onRefresh: () -> Unit,
    val onAdd: (id: String, name: String) -> Boolean,
    val onDisableAll: () -> Unit,
    val onDeleteAll: () -> Unit,
    val onUpdate: (ModelInfo) -> Unit,
    val onToggle: (String) -> Unit,
    val onTest: (String) -> Unit,
    val onCancelTest: (String) -> Unit,
    val onDelete: (String) -> Unit,
    val onClearNotice: () -> Unit,
    val onRefreshCatalog: () -> Unit = {},
    val onEditProvider: () -> Unit = {},
    val onOpenMediaModel: ((String) -> Unit)? = null,
    val onSetMediaSettings: ((String, MediaModelSettings?) -> Unit)? = null,
    val onSetCustomPricing: ((String, ModelPricing?) -> Unit)? = null,
    val onPreviewCatalogMatch: (String) -> ResolvedModelMetadata? = { null },
)

/** 跨端提供商模型目录主入口：绑定 [ProviderSettingsViewModel]，供桌面端与独立宿主复用。 */
@Composable
fun ProviderModelsScreen(
    viewModel: ProviderSettingsViewModel,
    providerId: String,
    providerName: String = "",
    onNavigateBack: () -> Unit,
    onEditProvider: () -> Unit = {},
    onOpenMediaModel: ((String) -> Unit)? = null,
    isTailnetProvider: Boolean = false,
) {
    val models by viewModel.providerModels.collectAsState()
    val modelTestStates by viewModel.modelTestStates.collectAsState()
    val providers by viewModel.providers.collectAsState()
    val catalogStatus by viewModel.modelCatalogStatus.collectAsState()
    val providerStatuses by viewModel.providerStatuses.collectAsState()

    val requests = LocalProviderSyncRequests.current
    val scope = requests?.scope ?: rememberCoroutineScope()
    val request = remember(requests, providerId) { requests?.forProvider(providerId) ?: ProviderSyncRequest() }
    val isFetching by request.running
    val syncNotice by request.notice

    val provider = remember(providers, providerId) {
        providers.find { it.id == providerId }
    }
    var providerSeen by remember(providerId) { mutableStateOf(false) }
    LaunchedEffect(provider != null) {
        if (provider != null) {
            providerSeen = true
        } else if (providerSeen) {
            onNavigateBack()
        }
    }
    val effectiveTitle = provider?.let { providerDisplayName(it.name, it.protocolType) }
        ?: providerDisplayName(providerName, protocol = null)
    val scopedModels = remember(models, providerId) {
        models.filter { it.providerId == providerId }
    }

    val lastSyncAtMillis = providerStatuses[providerId]?.lastModelSyncAtMillis
    val providerBaseUrl = provider?.baseUrl
    val providerProtocolType = provider?.protocolType ?: ProtocolType.Generic_OpenAI_Compat
    val state = remember(
        effectiveTitle,
        providerId,
        isFetching,
        syncNotice,
        scopedModels,
        modelTestStates,
        catalogStatus,
        lastSyncAtMillis,
        providerBaseUrl,
        providerProtocolType,
        isTailnetProvider,
    ) {
        ProviderModelsScreenState(
            providerName = effectiveTitle,
            providerId = providerId,
            isFetching = isFetching,
            syncNotice = syncNotice,
            models = scopedModels,
            modelTestStates = modelTestStates,
            catalogStatus = catalogStatus,
            lastSyncAtMillis = lastSyncAtMillis,
            providerBaseUrl = providerBaseUrl,
            providerProtocolType = providerProtocolType,
            isTailnetProvider = isTailnetProvider,
        )
    }

    val currentOnEditProvider by rememberUpdatedState(onEditProvider)
    val currentOnOpenMediaModel by rememberUpdatedState(onOpenMediaModel)
    val hasOpenMediaModel = onOpenMediaModel != null
    val actions = remember(viewModel, providerId, request, scope, hasOpenMediaModel) {
        ProviderModelsScreenActions(
            onRefresh = {
                if (request.gate.tryAcquire()) {
                    request.running.value = true
                    request.notice.value = ModelSyncNotice.loading()
                    request.job = scope.launch {
                        try {
                            request.notice.value = when (val result = viewModel.syncProviderModels(providerId)) {
                                ProviderModelSyncOutcome.ProviderNotFound -> ModelSyncNotice.providerNotFound()
                                ProviderModelSyncOutcome.NoModels -> ModelSyncNotice.noModelsFound()
                                is ProviderModelSyncOutcome.Synced -> {
                                    val base = if (result.added > 0 || result.updated > 0) {
                                        ModelSyncNotice.synced(result.added, result.updated)
                                    } else {
                                        ModelSyncNotice.upToDate()
                                    }
                                    if (result.usedFallback) {
                                        base.copy(
                                            severity = NoticeSeverity.Warning,
                                            technical = "built_in_model_fallback_used",
                                        )
                                    } else {
                                        base
                                    }
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            request.notice.value = ModelSyncNotice.syncFailed(error.message)
                        } finally {
                            request.running.value = false
                            request.gate.release()
                        }
                    }
                }
            },
            onAdd = { id, name -> viewModel.addCustomModel(providerId, id, name) },
            onDisableAll = { viewModel.disableAllModels(providerId) },
            onDeleteAll = { viewModel.deleteAllModels(providerId) },
            onUpdate = { viewModel.updateUserModel(it) },
            onToggle = { modelId -> viewModel.toggleModel(modelId) },
            onTest = { modelId -> viewModel.testModel(modelId) },
            onCancelTest = { modelId -> viewModel.cancelModelTest(modelId) },
            onDelete = { modelId -> viewModel.deleteModel(modelId) },
            onClearNotice = { request.notice.value = null },
            onRefreshCatalog = { viewModel.refreshModelCatalog() },
            onEditProvider = { currentOnEditProvider() },
            onOpenMediaModel = if (hasOpenMediaModel) { modelId -> currentOnOpenMediaModel?.invoke(modelId) } else null,
            onSetMediaSettings = { modelId, settings -> viewModel.setMediaModelSettings(modelId, settings) },
            onSetCustomPricing = { modelId, pricing -> viewModel.setCustomModelPricing(modelId, pricing) },
            onPreviewCatalogMatch = { remoteId -> viewModel.previewModelCatalogMatch(providerId, remoteId) },
        )
    }

    ProviderModelsScreenContent(
        state = state,
        actions = actions,
        onNavigateBack = onNavigateBack,
    )
}

/**
 * 模型列表与模型编辑页同屏切换（沿 X 轴共享切换）：编辑页打开时系统返回与预测性返回先关闭编辑页；
 * 同步移除了正在编辑的模型时自动退出编辑。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ProviderModelsScreenContent(
    state: ProviderModelsScreenState,
    actions: ProviderModelsScreenActions,
    onNavigateBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    com.promenar.infinity.ui.PrepareWorkspaceResources(editor = true)
    var searchQuery by rememberSaveable(state.providerId) { mutableStateOf("") }
    var selectedFilterKey by rememberSaveable(state.providerId) { mutableStateOf(ProviderModelFilter.All.key) }
    var selectedModelId by rememberSaveable(state.providerId) { mutableStateOf<String?>(null) }
    var autoEnableEditingModelId by rememberSaveable(state.providerId) { mutableStateOf<String?>(null) }
    var lastFocus by rememberSaveable(state.providerId) { mutableStateOf<String?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    // 列表滚动位置提到切换容器之外，从编辑页返回时停在原处。
    val listState = rememberLazyListState()
    val globalNotice = LocalInfinityNoticeController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var completion by remember { mutableStateOf<SpecLibraryCompletion?>(null) }
    val specLibrary = rememberSpecLibraryUi(state.catalogStatus) { completion = it }
    completion?.let { done ->
        val message = specLibraryCompletionText(done)
        LaunchedEffect(done, globalNotice) {
            completion = null
            if (globalNotice != null) {
                globalNotice.show(InfinityNoticeSeverity.SUCCESS, message, source = InfinityNoticeSource.MODEL)
            } else {
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    // 选中项始终从最新同步结果派生，删除或同步移除后不会继续编辑旧快照。
    val selectedModel = remember(state.models, selectedModelId) {
        state.models.firstOrNull { it.id == selectedModelId }
    }
    LaunchedEffect(selectedModelId, selectedModel) {
        if (selectedModelId != null && selectedModel == null) {
            selectedModelId = reconcileEditingModelId(selectedModelId, state.models)
        }
        if (selectedModelId == null) {
            autoEnableEditingModelId = null
        } else {
            backProgress = 0f
        }
    }
    PredictiveBackHandler(enabled = selectedModel != null) { progress ->
        try {
            progress.collect { backProgress = it.progress }
            selectedModelId = null
        } catch (cancelled: CancellationException) {
            backProgress = 0f
            throw cancelled
        }
    }

    val filterOptions = remember(state.models) { buildModelFilterOptions(state.models) }
    val activeFilter = remember(filterOptions, selectedFilterKey) {
        filterOptions.firstOrNull { it.filter.key == selectedFilterKey }?.filter ?: ProviderModelFilter.All
    }
    LaunchedEffect(activeFilter.key) {
        if (selectedFilterKey != activeFilter.key) selectedFilterKey = activeFilter.key
    }

    val filteredModels = remember(state.models, searchQuery, activeFilter) {
        val bySearch = if (searchQuery.isBlank()) state.models
        else state.models.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.remoteModelId.contains(searchQuery, ignoreCase = true) ||
                it.id.contains(searchQuery, ignoreCase = true)
        }
        applyProviderModelFilter(bySearch, activeFilter)
    }

    // 底层列表在进出模型编辑页期间保持挂载，消除百条模型列表的销毁与重建开销；
    // 仅当编辑页转场彻底结束且无预测性返回拖动手势时切入零尺寸静音保活，保证 sharedAxisX 与跟手缩放出底零闪白。
    val editorOpen = selectedModel != null
    val lastEditingModel = rememberLastNonNull(selectedModel, state.providerId)
    val editorVis = remember(state.providerId) { MutableTransitionState(editorOpen) }
    editorVis.targetState = editorOpen
    val editorTransition = rememberTransition(editorVis, label = "provider_models_editor_switch")
    val listShiftFraction = editorTransition.animateFloat(
        transitionSpec = { tween(InfinityMotion.effectiveDurationMedium, easing = InfinityMotion.EmphasizedDecelerate) },
        label = "provider_models_list_shift",
    ) { editing -> if (editing) -1f else 0f }
    val listAlpha = editorTransition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(if (InfinityMotion.desktopProfile) 60 else InfinityMotion.DurationFadeOut, easing = FastOutLinearInEasing)
            } else {
                val fadeOut = InfinityMotion.effectiveDurationFadeOut
                val dur = (InfinityMotion.effectiveDurationMedium - fadeOut).coerceAtLeast(60)
                tween(dur, delayMillis = fadeOut, easing = LinearOutSlowInEasing)
            }
        },
        label = "provider_models_list_alpha",
    ) { editing -> if (editing) 0f else 1f }
    val listHidden by remember(editorVis) {
        androidx.compose.runtime.derivedStateOf {
            editorVis.isIdle && editorVis.currentState && backProgress <= 0f
        }
    }
    LaunchedEffect(editorVis.isIdle, editorVis.currentState) {
        // 预测性返回松手确认后保持手势进度至退场动画收尾，避免瞬间清零引起列表闪黑跳顿。
        if (editorVis.isIdle && !editorVis.currentState && backProgress != 0f) {
            backProgress = 0f
        }
    }
    val parentMotionPaused = LocalMotionPaused.current

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalMotionPaused provides (parentMotionPaused || listHidden)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = !listHidden && !editorOpen }
                    .then(
                        if (listHidden) {
                            Modifier.clearAndSetSemantics { hideFromAccessibility() }
                        } else {
                            Modifier
                        },
                    )
                    .layout { measurable, constraints ->
                        if (listHidden) return@layout layout(0, 0) {}
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
                    .graphicsLayer {
                        val p = backProgress.coerceIn(0f, 1f)
                        val divisor = if (InfinityMotion.desktopProfile) 16f else 10f
                        val shift = if (p > 0f) listShiftFraction.value * (1f - p) else listShiftFraction.value
                        translationX = size.width / divisor * shift
                        alpha = if (p > 0f) maxOf(listAlpha.value, p) else listAlpha.value
                    },
            ) {
                ProviderModelsListPage(
                    state = state,
                    selectedModelId = selectedModelId,
                    initialFocus = lastFocus,
                    onFocus = { lastFocus = it },
                    actions = actions,
                    filteredModels = filteredModels,
                    filterOptions = filterOptions,
                    activeFilter = activeFilter,
                    onSelectFilter = { selectedFilterKey = it.key },
                    searchQuery = searchQuery,
                    onSearchQuery = { searchQuery = it },
                    listState = listState,
                    onNavigateBack = onNavigateBack,
                    onAdd = { showAddDialog = true },
                    onDeleteAll = { showDeleteAllDialog = true },
                    onRowClick = { model ->
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        autoEnableEditingModelId = null
                        lastFocus = model.id
                        selectedModelId = model.id
                    },
                    onAdjustUnknown = { model ->
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        autoEnableEditingModelId = model.id
                        lastFocus = model.id
                        selectedModelId = model.id
                    },
                    specLibrary = specLibrary,
                )
            }
        }
        editorTransition.AnimatedVisibility(
            visible = { it },
            enter = InfinityMotion.sharedAxisXEnter(forward = true),
            exit = InfinityMotion.sharedAxisXExit(forward = false),
        ) {
            val editing = selectedModel ?: lastEditingModel
            if (editing != null) {
                val density = LocalDensity.current
                ModelEditorScreen(
                    model = editing,
                    testState = state.modelTestStates[editing.id] ?: ModelTestState.Idle,
                    onClose = { selectedModelId = null },
                    onToggle = { actions.onToggle(editing.id) },
                    autoEnableOnClassify = autoEnableEditingModelId == editing.id,
                    onAutoEnableConsumed = { autoEnableEditingModelId = null },
                    onOpenMediaSettings = actions.onOpenMediaModel?.let { open -> { open(editing.id) } },
                    onSetMediaSettings = actions.onSetMediaSettings?.let { set -> { settings -> set(editing.id, settings) } },
                    onSetCustomPricing = actions.onSetCustomPricing?.let { set -> { pricing -> set(editing.id, pricing) } },
                    providerProtocolType = state.providerProtocolType,
                    providerBaseUrl = state.providerBaseUrl,
                    onUpdate = actions.onUpdate,
                    onTest = { actions.onTest(editing.id) },
                    onCancel = { actions.onCancelTest(editing.id) },
                    onDelete = {
                        actions.onDelete(editing.id)
                        selectedModelId = null
                    },
                    // 预测性返回：随手势右移并略微缩小，松手后由切换动效退回列表。
                    modifier = Modifier.graphicsLayer {
                        val p = backProgress
                        translationX = with(density) { 32.dp.toPx() } * p
                        scaleX = 1f - 0.06f * p
                        scaleY = 1f - 0.06f * p
                    },
                )
            }
        }
        if (globalNotice == null) {
            // 无全局悬浮通知宿主（独立预览/测试）时保留底部提示兜底。
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            ) { data ->
                InfinitySnackbar(InfinitySnackbarData(data.visuals.message, SnackbarType.SUCCESS))
            }
        }
    }

    if (showDeleteAllDialog) {
        InfinityConfirmDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_DELETE_ALL_CONFIRM_DIALOG),
            title = stringResource(Res.string.provider_models_delete_all_title),
            message = stringResource(Res.string.provider_models_delete_all_message),
            confirmText = stringResource(Res.string.shared_btn_delete),
            confirmButtonModifier = Modifier.testTag(UiTags.PROVIDER_MODELS_DELETE_ALL_CONFIRM_BUTTON),
            isDestructive = true,
            onConfirm = {
                actions.onDeleteAll()
                showDeleteAllDialog = false
            },
            onCancel = { showDeleteAllDialog = false },
        )
    }

    if (showAddDialog) {
        ProviderModelsAddSheet(
            onDismiss = { showAddDialog = false },
            onSubmit = { id, name ->
                val trimmedId = id.trim()
                val added = actions.onAdd(id, name)
                if (added) {
                    showAddDialog = false
                    val matchedType = actions.onPreviewCatalogMatch(trimmedId)?.toLegacyType()
                    if (matchedType == null || normalizedModelFilterType(matchedType) == "unknown") {
                        val createdId = stableModelId(state.providerId, trimmedId)
                        autoEnableEditingModelId = createdId
                        selectedModelId = createdId
                    }
                }
                added
            },
            onAdded = { showAddDialog = false },
            onPreviewCatalogMatch = actions.onPreviewCatalogMatch,
        )
    }
}

@Composable
private fun ProviderModelsListPage(
    selectedModelId: String?,
    initialFocus: String?,
    onFocus: (String) -> Unit,
    state: ProviderModelsScreenState,
    actions: ProviderModelsScreenActions,
    filteredModels: List<ModelInfo>,
    filterOptions: List<ProviderModelFilterOption>,
    activeFilter: ProviderModelFilter,
    onSelectFilter: (ProviderModelFilter) -> Unit,
    searchQuery: String,
    onSearchQuery: (String) -> Unit,
    listState: LazyListState,
    onNavigateBack: () -> Unit,
    onAdd: () -> Unit,
    onDeleteAll: () -> Unit,
    onRowClick: (ModelInfo) -> Unit,
    onAdjustUnknown: (ModelInfo) -> Unit,
    specLibrary: SpecLibraryUi?,
) {
    // 列表保活期间只在首次重返或从编辑态关闭时恢复焦点，滚动后新进入视口的行不再抢焦点。
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val latestInitialFocus by rememberUpdatedState(initialFocus)
    var restoreTarget by remember(state.providerId) {
        mutableStateOf(if (desktop && selectedModelId == null) initialFocus else null)
    }
    var wasEditing by remember(state.providerId) { mutableStateOf(selectedModelId != null) }
    val requester = remember { FocusRequester() }
    fun control(id: String) = if (!desktop) Modifier else Modifier
        .then(if (id == restoreTarget) Modifier.focusRequester(requester) else Modifier)
        .onFocusChanged { if (it.isFocused) onFocus(id) }
    LaunchedEffect(selectedModelId) {
        val editing = selectedModelId != null
        val returnedFromEditor = wasEditing && !editing
        wasEditing = editing
        val target = when {
            !desktop || editing -> null
            returnedFromEditor -> latestInitialFocus
            else -> restoreTarget
        }
        if (target != null) {
            restoreTarget = target
            withFrameNanos { }
            withFrameNanos { }
            if (target == "@search" || listState.layoutInfo.visibleItemsInfo.any { it.key == target }) {
                runCatching { requester.requestFocus() }
            }
            restoreTarget = null
        } else if (editing) {
            restoreTarget = null
        }
    }
    val enabledCount = remember(state.models) { state.models.count { it.enabled } }
    InfinitySettingsPageLayout(
        title = state.providerName,
        onBack = if (LocalSettingsObjectSplit.current) null else onNavigateBack,
        modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_SCREEN_ROOT),
        titleLeading = {
            ProviderModelsHeaderIcon(
                name = state.providerName,
                baseUrl = state.providerBaseUrl,
                onTailnet = state.isTailnetProvider,
            )
        },
        actions = {
            ProviderModelsTopActions(
                onAdd = onAdd,
                onEditProvider = actions.onEditProvider,
                onDisableAll = actions.onDisableAll,
                onDeleteAll = onDeleteAll,
                specLibrary = specLibrary,
                onUpdateSpecLibrary = actions.onRefreshCatalog,
            )
        },
    ) { contentPadding ->
        // 两层精简顶区：无硬描边搜索框 + 无外框单行同步状态条 + 动态分类筛选胶囊；失败条按需滑出。
        val layoutDirection = LocalLayoutDirection.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = contentPadding.calculateTopPadding(),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                )
                .imePadding(),
        ) {
            InfinitySearchBar(
                value = searchQuery,
                fieldModifier = control("@search"),
                onValueChange = onSearchQuery,
                placeholder = stringResource(Res.string.provider_models_search),
                borderless = true,
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_SEARCH_FIELD),
            )
            ProviderModelsSyncBar(
                enabledCount = enabledCount,
                totalCount = state.models.size,
                isFetching = state.isFetching,
                lastSyncAtMillis = state.lastSyncAtMillis,
                onRefresh = actions.onRefresh,
                specVersionLabel = specLibrary?.current?.date,
            )
            AnimatedVisibility(
                visible = filterOptions.size > 1,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                ProviderModelsFilterRow(
                    options = filterOptions,
                    active = activeFilter,
                    onSelect = onSelectFilter,
                )
            }
            val failure = specLibrary?.failure
            AnimatedVisibility(visible = failure != null) {
                // 收起动画期间沿用最后一次的失败内容。
                val shown = remember { mutableStateOf<SpecLibraryUi?>(null) }
                if (failure != null) shown.value = specLibrary
                shown.value?.let { ui ->
                    ModelSpecLibraryFailureNotice(
                        failure = ui.failure ?: return@let,
                        kept = ui.kept,
                        onRetry = actions.onRefreshCatalog,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }

            val reducedState = reduceProviderModelsListState(
                isLoading = state.isFetching,
                modelCount = state.models.size,
                filteredCount = filteredModels.size,
                searchQuery = if (searchQuery.isBlank() && activeFilter != ProviderModelFilter.All) activeFilter.key else searchQuery,
                notice = state.syncNotice,
            )
            // 同步反馈：据 severity 着色，据 code+args 经 stringResource 双语格式化；列表已表达的状态不重复提示。
            val globalNotice = LocalInfinityNoticeController.current
            val effectiveSyncNotice = visibleSyncNotice(state.syncNotice, reducedState)
            val syncFallback = stringResource(Res.string.provider_models_sync_failed)
            val syncNoticeMessage = effectiveSyncNotice?.formatSyncMessage(unknownFallback = syncFallback)
            LaunchedEffect(effectiveSyncNotice, globalNotice) {
                val active = effectiveSyncNotice ?: return@LaunchedEffect
                val host = globalNotice ?: return@LaunchedEffect
                val message = syncNoticeMessage ?: return@LaunchedEffect
                host.showStatus(active.severity.statusKind(), message, source = InfinityNoticeSource.MODEL)
                // 空列表错误态依赖 syncNotice 维持页面错误占位；其余场景消费后立即清理，避免返回或切页重复弹出。
                if (!state.isFetching && reducedState != ProviderModelsListState.Error) {
                    actions.onClearNotice()
                }
            }
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = contentPadding.calculateBottomPadding()),
                modifier = Modifier
                    .weight(1f)
                    .verticalFadingEdges(top = listState.canScrollBackward)
                    .testTag(UiTags.PROVIDER_MODELS_LIST),
            ) {
                if (globalNotice == null && effectiveSyncNotice != null) {
                    item("notice") {
                        Box(modifier = Modifier.animateItem().padding(bottom = 12.dp).testTag(UiTags.PROVIDER_MODELS_NOTICE)) {
                            ModelSyncNoticeBanner(
                                notice = effectiveSyncNotice,
                                dismissEnabled = !state.isFetching,
                                onDismiss = actions.onClearNotice,
                            )
                        }
                    }
                }

                when (reducedState) {
                    ProviderModelsListState.Loading -> item("loading") {
                        Box(Modifier.animateItem()) { ProviderModelsSkeleton() }
                    }

                    ProviderModelsListState.Error -> item("error") {
                        Box(Modifier.animateItem()) {
                            ProviderModelsListMessage(
                                message = stringResource(Res.string.provider_models_sync_failed),
                                tag = UiTags.PROVIDER_MODELS_STATE_ERROR,
                                assertive = true,
                                primaryLabel = stringResource(Res.string.provider_models_retry),
                                onPrimary = actions.onRefresh,
                                onAdd = onAdd,
                            )
                        }
                    }

                    ProviderModelsListState.Empty -> item("empty") {
                        Box(Modifier.animateItem()) {
                            ProviderModelsListMessage(
                                message = stringResource(Res.string.provider_models_sync_no_models),
                                tag = UiTags.PROVIDER_MODELS_STATE_EMPTY,
                                primaryLabel = stringResource(Res.string.provider_models_sync_action),
                                onPrimary = actions.onRefresh,
                                onAdd = onAdd,
                            )
                        }
                    }

                    ProviderModelsListState.SearchEmpty -> item("search-empty") {
                        Box(Modifier.animateItem()) {
                            ProviderModelsListMessage(
                                message = if (searchQuery.isNotBlank()) {
                                    stringResource(Res.string.provider_models_search_empty, searchQuery)
                                } else {
                                    stringResource(Res.string.provider_models_filter_empty)
                                },
                                tag = UiTags.PROVIDER_MODELS_STATE_SEARCH_EMPTY,
                            )
                        }
                    }

                    ProviderModelsListState.Content -> {
                        itemsIndexed(
                            filteredModels,
                            key = { _, model -> model.id },
                        ) { index, model ->
                            // 搜索过滤、启用全部、删除时模型行平滑补位。
                            Box(Modifier.animateItem()) {
                                ProviderModelsModelRow(
                                    model = model,
                                    modifier = control(model.id),
                                    groupIndex = index,
                                    groupSize = filteredModels.size,
                                    onRowClick = { onRowClick(model) },
                                    onToggle = { actions.onToggle(model.id) },
                                    onAdjustUnknown = { onAdjustUnknown(model) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderModelsFilterRow(
    options: List<ProviderModelFilterOption>,
    active: ProviderModelFilter,
    onSelect: (ProviderModelFilter) -> Unit,
) {
    val scrollState = rememberScrollState()
    val domain = MaterialTheme.infinityDomainColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalFadingEdges(scrollState)
            .infinityHorizontalWheelScroll(scrollState)
            .horizontalScroll(scrollState)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val isSelected = option.filter == active
            val isUnknownFilter = (option.filter as? ProviderModelFilter.Type)?.typeKey == "unknown"
            val label = when (val f = option.filter) {
                ProviderModelFilter.All -> stringResource(Res.string.provider_models_filter_all, option.count)
                ProviderModelFilter.Enabled -> stringResource(Res.string.provider_models_filter_enabled, option.count)
                is ProviderModelFilter.Type -> stringResource(
                    Res.string.provider_models_filter_type_count,
                    stringResource(modelTypeLabelRes(f.typeKey)),
                    option.count,
                )
            }
            InfinityFilterChip(
                selected = isSelected,
                onClick = { onSelect(option.filter) },
                accentOverride = if (isUnknownFilter) domain.warning else null,
                leadingIcon = if (isUnknownFilter) {
                    {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(domain.warning),
                        )
                    }
                } else {
                    null
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (isUnknownFilter && !isSelected) domain.warning else LocalContentColor.current,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                shape = CircleShape,
                showSelectedCheck = false,
                modifier = Modifier
                    .testTag("provider_models_filter:${option.filter.key}")
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderModelsAddSheet(
    onDismiss: () -> Unit,
    onSubmit: (id: String, name: String) -> Boolean,
    onAdded: () -> Unit,
    onPreviewCatalogMatch: (String) -> ResolvedModelMetadata? = { null },
) {
    InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Content,
        modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ADD_SHEET),
    ) {
        Text(
            text = stringResource(Res.string.provider_models_add_custom),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        AddCustomModelForm(
            onSubmit = onSubmit,
            onAdded = onAdded,
            onPreviewCatalogMatch = onPreviewCatalogMatch,
        )
    }
}

@Composable
internal fun AddCustomModelForm(
    onSubmit: (id: String, name: String) -> Boolean,
    onAdded: () -> Unit,
    onPreviewCatalogMatch: (String) -> ResolvedModelMetadata? = { null },
) {
    var modelId by remember { mutableStateOf("") }
    var modelName by remember { mutableStateOf("") }
    var submissionFailed by remember { mutableStateOf(false) }
    val matchedCatalog = remember(modelId, onPreviewCatalogMatch) {
        modelId.trim().takeIf { it.isNotEmpty() }?.let(onPreviewCatalogMatch)
    }
    val scheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .testTag(UiTags.PROVIDER_MODELS_ADD_FORM_LIST),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("fields-group") {
            BettboxListGroup(Modifier.fillMaxWidth()) {
                InfinityFieldRow(
                    label = stringResource(Res.string.provider_models_field_model_id),
                    value = modelId,
                    onValueChange = {
                        modelId = it
                        submissionFailed = false
                    },
                    placeholder = stringResource(Res.string.provider_models_placeholder_model_id),
                    monospace = true,
                    fieldModifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ADD_ID_FIELD),
                )
                InfinityGroupDivider(startInset = 16.dp)
                InfinityFieldRow(
                    label = stringResource(Res.string.provider_models_field_display_name),
                    value = modelName,
                    onValueChange = {
                        modelName = it
                        submissionFailed = false
                    },
                    placeholder = matchedCatalog?.let {
                        stringResource(Res.string.provider_models_add_auto_name, it.displayName)
                    } ?: stringResource(Res.string.provider_models_placeholder_optional),
                    fieldModifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ADD_NAME_FIELD),
                )
            }
        }
        item("catalog-preview") {
            val domain = MaterialTheme.infinityDomainColors
            val trimmedInput = modelId.trim()
            val showPreviewCard = trimmedInput.isNotEmpty()
            AnimatedVisibility(
                visible = showPreviewCard,
                enter = InfinityMotion.expandIn,
                exit = InfinityMotion.shrinkOut,
            ) {
                if (matchedCatalog != null) {
                    val match = matchedCatalog
                    val typeText = stringResource(modelTypeLabelRes(match.toLegacyType()))
                    val summaryParts = listOfNotNull(
                        typeText,
                        match.contextTokens?.takeIf { it > 0 }?.let {
                            stringResource(Res.string.provider_models_add_catalog_ctx, formatTokenShort(it))
                        },
                        match.outputTokens?.takeIf { it > 0 }?.let {
                            stringResource(Res.string.provider_models_add_catalog_out, formatTokenShort(it))
                        },
                        match.knowledgeCutoff?.takeIf { it.isNotBlank() }?.let {
                            stringResource(Res.string.provider_models_add_catalog_cutoff, it)
                        } ?: match.releaseDate?.takeIf { it.isNotBlank() }?.let {
                            stringResource(Res.string.provider_models_add_catalog_release, it)
                        },
                    )
                    Surface(
                        shape = InfinityShapeTokens.Field,
                        color = scheme.primaryContainer.copy(alpha = 0.36f),
                        border = BorderStroke(0.5.dp, scheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_models_add_catalog_preview"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ModelBrandTile(
                                modelId = match.canonicalModelId ?: modelId,
                                size = 34.dp,
                                shape = RoundedCornerShape(9.dp),
                                fallbackIcon = modelTypeIcon(match.toLegacyType()),
                                withHairlineBorder = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(Res.string.provider_models_add_catalog_matched, match.displayName),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = summaryParts.joinToString(" · "), // wrap-check: allow 规格库匹配摘要，短词组允许自然折行
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = InfinityShapeTokens.Field,
                        color = domain.warning.copy(alpha = 0.12f),
                        border = BorderStroke(0.6.dp, domain.warning.copy(alpha = 0.32f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_models_add_catalog_unmatched"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(domain.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = domain.warning,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(Res.string.provider_models_add_catalog_unmatched_title),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = domain.warning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(Res.string.provider_models_add_catalog_unmatched_hint),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (submissionFailed) {
            item("submission-error") {
                val failureMessage = stringResource(Res.string.generation_failure_invalid_request)
                Text(
                    text = failureMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Assertive
                        stateDescription = failureMessage
                    },
                )
            }
        }
        item("submit") {
            InfinityButton(
                text = stringResource(Res.string.provider_models_add_submit_label),
                onClick = {
                    if (modelId.isNotBlank()) {
                        if (onSubmit(modelId, modelName)) {
                            onAdded()
                        } else {
                            submissionFailed = true
                        }
                    }
                },
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .testTag(UiTags.PROVIDER_MODELS_ADD_SUBMIT_BUTTON),
            )
        }
    }
}

/** 顶栏动作：+ 添加模型；⋮ 内为编辑提供商、全部禁用、更新规格库、全部删除。 */
@Composable
internal fun ProviderModelsTopActions(
    onAdd: () -> Unit,
    onEditProvider: () -> Unit,
    onDisableAll: () -> Unit,
    onDeleteAll: () -> Unit,
    specLibrary: SpecLibraryUi? = null,
    onUpdateSpecLibrary: () -> Unit = {},
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    if (LocalSettingsObjectSplit.current) {
        InfinityButton(
            text = stringResource(Res.string.provider_models_add_submit_label),
            icon = Icons.Rounded.Add,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Compact,
            modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ACTION_ADD),
            onClick = onAdd,
        )
    } else InfinityIconButton(
        icon = Icons.Rounded.Add,
        contentDescription = stringResource(Res.string.provider_models_add),
        onClick = onAdd,
        variant = InfinityIconButtonVariant.Ghost,
        modifier = Modifier.size(48.dp).testTag(UiTags.PROVIDER_MODELS_ACTION_ADD),
    )
    Box {
        InfinityIconButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = stringResource(Res.string.chat_cd_options),
            onClick = { overflowExpanded = true },
            variant = InfinityIconButtonVariant.Ghost,
            modifier = Modifier.size(48.dp).testTag(UiTags.PROVIDER_MODELS_ACTION_OVERFLOW),
        )
        InfinityDropdownMenu(
            expanded = overflowExpanded,
            onDismissRequest = { overflowExpanded = false },
        ) {
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { Text(stringResource(Res.string.provider_models_edit_provider)) },
                onClick = {
                    overflowExpanded = false
                    onEditProvider()
                },
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ACTION_EDIT_PROVIDER),
            )
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { Text(stringResource(Res.string.provider_models_disable_all)) },
                onClick = {
                    overflowExpanded = false
                    onDisableAll()
                },
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ACTION_DISABLE_ALL),
            )
            if (specLibrary != null) {
                InfinityMenuDivider()
                ModelSpecLibraryMenuItem(specLibrary, onUpdate = onUpdateSpecLibrary)
            }
            InfinityMenuDivider()
            InfinityMenuItem(
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { Text(stringResource(Res.string.provider_models_delete_all)) },
                onClick = {
                    overflowExpanded = false
                    onDeleteAll()
                },
                destructive = true,
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ACTION_DELETE_ALL),
            )
        }
    }
}

/**
 * ⋮ 菜单的“更新规格库”：第二行是当前版本。点按后菜单不收起，原地显示进度，
 * 更新中再次点按无效；完成后由页面底部提示新版本。
 */
@Composable
internal fun ModelSpecLibraryMenuItem(specLibrary: SpecLibraryUi, onUpdate: () -> Unit) {
    val updating = specLibrary.updating
    val title = stringResource(if (updating) Res.string.model_spec_updating else Res.string.model_spec_update)
    val version = specLibraryVersionText(specLibrary.current)
    InfinityMenuItem(
        leadingIcon = {
            if (updating) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title)
                Text(
                    version,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onClick = { if (!updating) onUpdate() },
        haptic = if (updating) null else InfinityHapticEvent.SELECTION,
        modifier = Modifier
            .semantics { if (updating) stateDescription = title }
            .testTag(UiTags.PROVIDER_MODELS_ACTION_SPEC_LIBRARY),
    )
}

/** 搜索栏下一行：无冗余外框单行状态同步条，左侧“已启用 x / y · 规格库版本”与上次同步时间，右侧同步胶囊按钮。 */
@Composable
internal fun ProviderModelsSyncBar(
    enabledCount: Int,
    totalCount: Int,
    isFetching: Boolean,
    lastSyncAtMillis: Long?,
    onRefresh: () -> Unit,
    specVersionLabel: String? = null,
) {
    val now = rememberMinuteClock()
    val enabledText = stringResource(Res.string.provider_models_enabled_count, enabledCount, totalCount)
    val headlineText = if (!specVersionLabel.isNullOrBlank()) {
        val specPart = stringResource(Res.string.provider_models_spec_version_inline, specVersionLabel)
        "$enabledText · $specPart" // wrap-check: allow 单行省略汇总，含短日期与计数
    } else {
        enabledText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = headlineText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_ENABLED_COUNT),
            )
            Text(
                text = lastSyncAtMillis?.let {
                    stringResource(Res.string.provider_models_last_sync, relativeTimeLabel(it, now))
                } ?: stringResource(Res.string.provider_models_never_synced),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_LAST_SYNC),
            )
        }
        Spacer(Modifier.width(12.dp))
        InfinityButton(
            onClick = onRefresh,
            variant = InfinityButtonVariant.AccentSurface,
            size = InfinityButtonSize.Standard,
            enabled = !isFetching,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 44.dp)
                .testTag(UiTags.PROVIDER_MODELS_ACTION_SYNC),
        ) {
            AnimatedContent(
                targetState = isFetching,
                transitionSpec = { InfinityMotion.fadeThrough() },
                contentAlignment = Alignment.Center,
                label = "provider_models_sync_icon",
            ) { fetching ->
                if (fetching) {
                    InfinityCircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.width(5.dp))
            Text(
                stringResource(if (isFetching) Res.string.provider_models_syncing else Res.string.provider_models_sync_action),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
internal fun ProviderModelsModelRow(
    model: ModelInfo,
    onRowClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    groupIndex: Int = 0,
    groupSize: Int = 1,
    onAdjustUnknown: () -> Unit = onRowClick,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val normalizedType = remember(model.type) { normalizedModelFilterType(model.type) }
    val isUnknown = normalizedType == "unknown"
    val remoteModelId = remember(model.id, model.remoteModelId) {
        model.remoteModelId.ifBlank { model.id.substringAfter("::", model.id) }
    }
    val brandKey = remember(remoteModelId) { ModelBrandResolver.brandKey(remoteModelId) }
    val showRemoteId = remember(model.name, remoteModelId) {
        shouldShowModelRemoteId(model.name, remoteModelId)
    }
    val capabilitySpecs = remember(model.capabilities, isUnknown) {
        if (isUnknown || model.capabilities.isEmpty()) {
            emptyList()
        } else {
            val keys = model.capabilities.mapTo(mutableSetOf()) { it.lowercase() }
            ModelCapabilitySpecs.filter { it.key in keys }
        }
    }
    val badgeLabels = capabilitySpecs.map { stringResource(it.labelRes) }
    val badges = remember(capabilitySpecs, badgeLabels) {
        capabilitySpecs.indices.map { index ->
            ModelCapabilityBadge(icon = capabilitySpecs[index].icon, label = badgeLabels[index])
        }
    }
    val listSeparator = stringResource(Res.string.model_editor_list_separator)
    val joinedCapabilities = remember(badges, listSeparator, isUnknown) {
        if (badges.isEmpty() || isUnknown) "" else badges.joinToString(listSeparator) { it.label }
    }
    val capabilitiesDescription = if (joinedCapabilities.isEmpty()) {
        ""
    } else {
        stringResource(Res.string.provider_models_capabilities_description, joinedCapabilities)
    }
    val contextShort = remember(model.contextLength) { formatTokenShort(model.contextLength) }
    val (typeBg, typeFg) = when (normalizedType) {
        "reasoning" -> scheme.primaryContainer.copy(alpha = 0.65f) to scheme.onPrimaryContainer
        "speech", "realtime" -> scheme.tertiaryContainer.copy(alpha = 0.72f) to scheme.onTertiaryContainer
        "unknown" -> domain.warning.copy(alpha = 0.14f) to domain.warning
        else -> scheme.secondaryContainer.copy(alpha = 0.80f) to scheme.onSecondaryContainer
    }
    val rowTint = if (isUnknown) domain.warning.copy(alpha = 0.045f) else Color.Transparent

    val density = LocalDensity.current
    // 按当前字体缩放实算 3 行模型管理行高度，确保无别名 2 行项垂直居中并保持零差值等高、无重复文本。
    val columns = LocalSettingsObjectColumns.current
    val summary: @Composable () -> Unit = {
        ModelCapabilityBadges(
            typeLabel = stringResource(modelTypeLabelRes(model.type)),
            capabilities = if (isUnknown) emptyList() else badges,
            contextLabel = contextShort.ifEmpty { null },
            capabilitiesDescription = capabilitiesDescription,
            contextDescription = contextShort.takeIf { it.isNotEmpty() }?.let {
                stringResource(Res.string.provider_models_context_description, it)
            },
            typeContainerColor = typeBg,
            typeContentColor = typeFg,
            typeLeadingIcon = if (isUnknown) Icons.AutoMirrored.Rounded.HelpOutline else null,
        )
    }
    val threeLineMinHeight = if (columns) 72.dp else 22.dp + with(density) { 20.sp.toDp() + 18.sp.toDp() } + 26.dp

    // 全部模型拼成一个连续分组；行间细线从正文起点开始。
    ProvideGroupedPress {
        Column(modifier = modifier.fillMaxWidth().bettboxListGroupItem(groupIndex, groupSize)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rowTint)
                    .heightIn(min = threeLineMinHeight)
                    .clickable(onClick = onRowClick)
                    .testTag(UiTags.providerModelsModelCard(model.id))
                    .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModelBrandTile(
                    modelId = remoteModelId,
                    size = ModelTileSize,
                    shape = RoundedCornerShape(11.dp),
                    brandOverride = brandKey,
                    fallbackIcon = modelTypeIcon(model.type),
                    withHairlineBorder = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier.weight(1f).padding(end = if (columns) 12.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            model.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isUnknown) {
                            Text(
                                text = stringResource(Res.string.provider_models_unknown_unavailable),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = domain.warning,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .testTag(UiTags.providerModelsUnavailableBadge(model.id))
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(domain.warning.copy(alpha = 0.14f))
                                    .border(0.6.dp, domain.warning.copy(alpha = 0.34f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp),
                            )
                        }
                    }
                    if (showRemoteId) {
                        Text(
                            remoteModelId,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace, fontSize = 11.5.sp),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .testTag(UiTags.providerModelsRemoteId(model.id))
                                .semantics { contentDescription = remoteModelId },
                        )
                    }
                    if (!columns) summary()
                }
                if (columns) Box(Modifier.weight(.9f)) { summary() }
                Spacer(Modifier.width(if (isUnknown) 8.dp else 6.dp))
                if (isUnknown) {
                    InfinityButton(
                        onClick = onAdjustUnknown,
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                        accentOverride = domain.warning,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag(UiTags.providerModelsAdjustAction(model.id)),
                    ) {
                        Text(
                            text = stringResource(Res.string.provider_models_unknown_adjust_action),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = LocalContentColor.current,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    InfinitySwitch(
                        checked = model.enabled,
                        onCheckedChange = { onToggle() },
                        modifier = Modifier.heightIn(min = 48.dp).testTag(UiTags.providerModelsToggleAction(model.id)),
                    )
                }
            }
            if (groupIndex < groupSize - 1) {
                InfinityGroupDivider(startInset = 14.dp + ModelTileSize + 12.dp)
            }
        }
    }
}

private val ModelTileSize = 38.dp

/** 规格库更新失败的浅色提示：原因、沿用的版本与“重试”。正常与更新中不显示。 */
@Composable
internal fun ModelSpecLibraryFailureNotice(
    failure: SpecLibraryFailure,
    kept: SpecLibraryVersion?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reason = specLibraryFailureText(failure)
    val keptText = specLibraryKeptText(kept)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(InfinityShapeTokens.Medium)
            .background(scheme.error.copy(alpha = 0.08f))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp)
            .testTag(UiTags.PROVIDER_MODELS_SPEC_FAILURE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = scheme.error,
            modifier = Modifier.size(18.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(reason, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium), color = scheme.onSurface)
            Text(keptText, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        InfinityIconButton(
            icon = Icons.Rounded.Refresh,
            contentDescription = stringResource(Res.string.model_spec_retry),
            onClick = onRetry,
            variant = InfinityIconButtonVariant.Ghost,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_SPEC_RETRY),
        )
    }
}

/** 同步反馈：四色状态条，错误立即播报；同步进行中不可关闭。 */
@Composable
internal fun ModelSyncNoticeBanner(
    notice: UiStatusNotice,
    dismissEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    val message = notice.formatSyncMessage(
        unknownFallback = stringResource(Res.string.provider_models_sync_failed),
    )
    InfinityStatusStrip(
        kind = notice.severity.statusKind(),
        message = message,
        modifier = Modifier.semantics { stateDescription = message },
        onDismiss = onDismiss,
        dismissEnabled = dismissEnabled,
        dismissModifier = Modifier.testTag(UiTags.PROVIDER_MODELS_NOTICE_DISMISS),
    )
}

/** 加载中：五行骨架代替单行“加载中”，读屏播报一次正在同步。 */
@Composable
private fun ProviderModelsSkeleton() {
    val loading = stringResource(Res.string.provider_models_loading)
    val transition = rememberInfiniteTransition(label = "provider_models_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "provider_models_skeleton_alpha",
    )
    val block = MaterialTheme.colorScheme.surfaceContainerHighest
    BettboxListGroup(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.PROVIDER_MODELS_STATE_LOADING)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                stateDescription = loading
                contentDescription = loading
            },
    ) {
        Column(Modifier.testTag(UiTags.PROVIDER_MODELS_SKELETON).graphicsLayer { this.alpha = alpha }) {
            repeat(5) { index ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.RowHorizontal, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(ModelTileSize).background(block, InfinityShapeTokens.Chip))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth(if (index % 2 == 0) 0.55f else 0.4f).height(12.dp).background(block, InfinityShapeTokens.XSmall))
                        Box(Modifier.fillMaxWidth(0.7f).height(10.dp).background(block, InfinityShapeTokens.XSmall))
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(width = 40.dp, height = 24.dp).background(block, InfinityShapeTokens.Medium))
                }
                if (index < 4) InfinityGroupDivider(startInset = InfinitySpacing.RowHorizontal + ModelTileSize + 12.dp)
            }
        }
    }
}

/** 空态与错误态：说明文字加主动作（同步 / 重试）与“手动添加”。 */
@Composable
private fun ProviderModelsListMessage(
    message: String,
    tag: String,
    assertive: Boolean = false,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
) {
    BettboxListGroup(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics {
                    liveRegion = if (assertive) LiveRegionMode.Assertive else LiveRegionMode.Polite
                    stateDescription = message
                },
            )
            val syncAction = if (primaryLabel != null && onPrimary != null) primaryLabel to onPrimary else null
            when {
                syncAction != null && onAdd != null -> InfinityPillRow(Modifier.fillMaxWidth()) {
                    ProviderModelsAddManuallyButton(onAdd)
                    ProviderModelsEmptySyncButton(syncAction.first, syncAction.second)
                }
                syncAction != null -> ProviderModelsEmptySyncButton(syncAction.first, syncAction.second)
                onAdd != null -> ProviderModelsAddManuallyButton(onAdd)
            }
        }
    }
}

@Composable
private fun ProviderModelsAddManuallyButton(onClick: () -> Unit) {
    InfinityPillButton(
        text = stringResource(Res.string.provider_models_add_manually),
        onClick = onClick,
        modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_EMPTY_ADD),
    )
}

@Composable
private fun ProviderModelsEmptySyncButton(label: String, onClick: () -> Unit) {
    InfinityPillButton(
        text = label,
        onClick = onClick,
        icon = Icons.Rounded.Sync,
        tone = InfinityPillTone.PRIMARY,
        modifier = Modifier.testTag(UiTags.PROVIDER_MODELS_EMPTY_SYNC),
    )
}

private fun NoticeSeverity.statusKind(): InfinityStatusKind = when (this) {
    NoticeSeverity.Success -> InfinityStatusKind.Success
    NoticeSeverity.Warning -> InfinityStatusKind.Warning
    NoticeSeverity.Error -> InfinityStatusKind.Error
    NoticeSeverity.Info -> InfinityStatusKind.Info
}

/**
 * 用 stringResource 把结构化 notice 格式化为本地化文案。
 * 未知 code 回落到 [unknownFallback] 安全通用文案，**不**直接泄漏 code 或裸串。
 */
@Composable
private fun UiStatusNotice.formatSyncMessage(unknownFallback: String): String {
    val template = ModelSyncNotice.resourceTemplate(this) ?: return unknownFallback
    return if (template.args.isEmpty()) {
        stringResource(template.resource)
    } else {
        stringResource(template.resource, *template.args.toTypedArray())
    }
}

/** 顶栏提供商图标：28dp 圆角方砖，复用全站品牌解析与柔和品牌底托，未命中时回退中性网关矢量图标。 */
@Composable
private fun ProviderModelsHeaderIcon(
    name: String,
    baseUrl: String?,
    onTailnet: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val brand = remember(name, baseUrl) { ModelBrandResolver.brandKey(name, baseUrl) }
    val accent = brandAccentColor(brand)
    val bg = accent?.copy(alpha = 0.14f) ?: scheme.surfaceContainerHighest.copy(alpha = 0.90f)
    val rim = accent?.copy(alpha = 0.24f) ?: scheme.outlineVariant.copy(alpha = 0.40f)
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(InfinityShapeTokens.Small)
            .background(bg)
            .border(0.5.dp, rim, InfinityShapeTokens.Small)
            .testTag("provider_models_header_icon"),
        contentAlignment = Alignment.Center,
    ) {
        if (brand != null) {
            ModelBrandIcon(
                modelId = name.ifBlank { baseUrl },
                modifier = Modifier.size(16.dp),
                contentDescription = null,
                fallbackTint = accent ?: scheme.onSurfaceVariant,
                brandOverride = brand,
            )
        } else {
            Icon(
                imageVector = if (onTailnet) Icons.Rounded.Lan else Icons.Rounded.Hub,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
