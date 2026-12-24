@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.backhandler.BackHandler
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_context_btn_compress
import com.promenar.infinity.resources.chat_context_compress_unavailable_generating
import com.promenar.infinity.resources.chat_context_compress_unavailable_running
import com.promenar.infinity.resources.chat_model_quick_pick_more
import com.promenar.infinity.resources.chat_model_quick_pick_title
import com.promenar.infinity.resources.common_model_picker_search
import com.promenar.infinity.resources.kg_spaces_shared_collection_title
import com.promenar.infinity.resources.ks_graph_group_own
import com.promenar.infinity.resources.ks_graph_rebind_title
import com.promenar.infinity.resources.memory_scope_row_documents
import com.promenar.infinity.resources.numeric_default_value
import com.promenar.infinity.resources.params_section_sampling
import com.promenar.infinity.resources.params_source_session
import com.promenar.infinity.resources.session_compaction_generating
import com.promenar.infinity.resources.session_compaction_running
import com.promenar.infinity.resources.session_retrieval_section
import com.promenar.infinity.resources.settings_ia_keep_web_search
import com.promenar.infinity.resources.settings_ia_message_font
import com.promenar.infinity.resources.settings_ia_message_font_desc
import com.promenar.infinity.resources.settings_ia_project_skills
import com.promenar.infinity.resources.settings_ia_project_skills_in
import com.promenar.infinity.resources.settings_ia_rerank
import com.promenar.infinity.resources.settings_ia_session_options
import com.promenar.infinity.resources.settings_ia_skills_enabled
import com.promenar.infinity.resources.settings_ia_skills_footer
import com.promenar.infinity.resources.settings_ia_skills_section
import com.promenar.infinity.resources.settings_ia_tools_off_web_only
import com.promenar.infinity.resources.sheet_settings_context_description
import com.promenar.infinity.resources.sheet_settings_docs
import com.promenar.infinity.resources.sheet_settings_keep_recent_turns
import com.promenar.infinity.resources.sheet_settings_kg
import com.promenar.infinity.resources.sheet_settings_memory
import com.promenar.infinity.resources.sheet_settings_rerank_unavailable
import com.promenar.infinity.resources.sheet_settings_section_context
import com.promenar.infinity.resources.sheet_settings_summary_threshold
import com.promenar.infinity.resources.sheet_settings_ui_title
import com.promenar.infinity.resources.sheet_tab_model
import com.promenar.infinity.resources.sheet_tab_settings
import com.promenar.infinity.resources.sheet_tab_thinking
import com.promenar.infinity.resources.sheet_tab_tools
import com.promenar.infinity.resources.sheet_title
import com.promenar.infinity.resources.sheet_tool_execution_mode
import com.promenar.infinity.resources.sheet_tool_mcp_servers
import com.promenar.infinity.resources.sheet_tool_section_usage
import com.promenar.infinity.resources.sheet_tool_time_injection
import com.promenar.infinity.resources.sheet_tool_tools_enabled
import com.promenar.infinity.resources.skills_runtime_error
import com.promenar.infinity.ui.common.InfinityPanelTabs
import com.promenar.infinity.ui.common.InfinityPanelTab
import com.promenar.infinity.data.model.params.sampling
import com.promenar.infinity.ui.common.params.ParameterSchemeSection
import com.promenar.infinity.ui.common.params.SAMPLING_PARAM_ORDER
import com.promenar.infinity.ui.common.params.SamplingEditorActions
import com.promenar.infinity.ui.common.params.SamplingEditorState
import com.promenar.infinity.ui.common.params.SamplingParamLayout
import com.promenar.infinity.ui.common.params.SamplingParamRows
import com.promenar.infinity.ui.common.params.samplingParamLayout
import com.promenar.infinity.domain.usecase.resolveKeepRecentTurns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.common.ModelSelectionListItem
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import com.promenar.infinity.data.manager.ProviderManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.data.remote.mcp.McpConnectionSettings
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.common.network.NetworkLightsRow
import com.promenar.infinity.ui.common.network.NetworkLightsUiState
import com.promenar.infinity.ui.common.network.lightFor
import com.promenar.infinity.ui.common.network.rememberPlatformNetworkLightsUiState
import com.promenar.infinity.ui.common.network.rememberPlatformTailscaleRetry
import com.promenar.infinity.ui.testing.UiTags
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun filterLocalInferenceModels(
    models: List<ModelInfo>,
    localProviderIds: Set<String>,
    localInferenceAvailable: Boolean,
): List<ModelInfo> {
    if (localInferenceAvailable || localProviderIds.isEmpty()) return models
    return models.filterNot { model ->
        val providerId = model.providerId ?: model.id.substringBefore("::").takeIf { "::" in model.id }
        providerId in localProviderIds
    }
}

/** 会话设置面板内的页面层级：主标签页为根，资料合集与图谱改绑作为单弹层内二级子页切入。 */
private sealed interface SessionSettingsSubpage {
    data object Main : SessionSettingsSubpage
    data object Documents : SessionSettingsSubpage
    data object GraphRebind : SessionSettingsSubpage

    val depth: Int get() = if (this == Main) 0 else 1
}

private class SessionContextPanelData(
    val memoryPolicy: com.promenar.infinity.data.agent.AgentMemoryPolicy,
    val reachStats: Map<com.promenar.infinity.data.model.ConversationScope, com.promenar.infinity.data.rag.ConversationReachStats>,
    val graphQueue: com.promenar.infinity.data.rag.SessionGraphQueueStatus?,
    val graphBinding: SessionGraphBindingUi?,
    val graphChoices: List<GraphChoice>,
    val libraryCollections: List<com.promenar.infinity.data.rag.KgCollectionSummary>,
    val ragOptions: com.promenar.infinity.data.model.RagOptions,
    val isRerankAvailable: Boolean,
    val onRagOptionsChange: ((com.promenar.infinity.data.model.RagOptions) -> com.promenar.infinity.data.model.RagOptions) -> Unit,
    val onGraphRebind: (GraphChoice) -> Unit,
    val onGraphReadOnlyChange: (Boolean) -> Unit,
    val onGraphRetract: () -> Unit,
)

@Composable
private fun rememberSessionContextPanelData(
    session: com.promenar.infinity.data.model.Session?,
    chatViewModel: ChatViewModel,
): SessionContextPanelData {
    val providerManager = rememberSessionProviderManager()
    val rerankModelFlow = remember(providerManager) {
        providerManager?.rerankModelId ?: kotlinx.coroutines.flow.flowOf("")
    }
    val presetRerankModel by rerankModelFlow.collectAsStateWithLifecycle(initialValue = "")
    val memoryPolicy by androidx.compose.runtime.produceState(
        initialValue = com.promenar.infinity.data.agent.AgentMemoryPolicy(), session?.agentId,
    ) { value = chatViewModel.agentMemoryPolicy() }
    val reachStats by androidx.compose.runtime.produceState(
        initialValue = emptyMap<com.promenar.infinity.data.model.ConversationScope, com.promenar.infinity.data.rag.ConversationReachStats>(),
        session?.id, memoryPolicy,
    ) { value = runCatching { chatViewModel.conversationReachStats() }.getOrDefault(emptyMap()) }
    val graphQueue by chatViewModel.sessionGraphQueue.collectAsStateWithLifecycle()
    val ragOptions = session?.ragOptions ?: com.promenar.infinity.data.model.RagOptions()
    val scope = rememberCoroutineScope()
    var graphRefresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val graphData by androidx.compose.runtime.produceState<com.promenar.infinity.data.rag.SessionGraphBindingData?>(
        initialValue = null, session?.id, ragOptions.graphBinding, ragOptions.enableKnowledgeGraph, graphRefresh,
    ) { value = runCatching { chatViewModel.sessionGraphBinding() }.getOrNull() }
    val sharedTitle = stringResource(Res.string.kg_spaces_shared_collection_title)
    val ownTitle = session?.title?.takeIf(String::isNotBlank) ?: stringResource(Res.string.ks_graph_group_own)
    val graphChoices = remember(graphData, sharedTitle, ownTitle) {
        graphData?.collections.orEmpty().map { it.toGraphChoice(sharedTitle, ownTitle) }
    }
    val graphBinding = remember(graphData, graphChoices) {
        graphData?.let { data ->
            graphChoices.firstOrNull { it.id == data.binding.collectionId }?.let { current ->
                SessionGraphBindingUi(current, readOnly = !data.binding.writable, contribution = data.contribution)
            }
        }
    }
    val libraryCollections = remember(graphData) {
        graphData?.collections.orEmpty().filter { it.kind != "session" }
    }
    return SessionContextPanelData(
        memoryPolicy = memoryPolicy,
        reachStats = reachStats,
        graphQueue = graphQueue,
        graphBinding = graphBinding,
        graphChoices = graphChoices,
        libraryCollections = libraryCollections,
        ragOptions = ragOptions,
        isRerankAvailable = presetRerankModel.isNotBlank(),
        onRagOptionsChange = { update -> chatViewModel.updateRagOptions(update(chatViewModel.currentRagOptions.value)) },
        onGraphRebind = { choice -> chatViewModel.updateGraphBinding(choice.id, readOnly = graphBinding?.readOnly ?: false) },
        onGraphReadOnlyChange = { readOnly -> chatViewModel.updateGraphBinding(graphBinding?.current?.id, readOnly) },
        onGraphRetract = {
            val target = graphBinding?.current?.id
            if (target != null) scope.launch {
                runCatching { chatViewModel.retractSessionGraph(target) }
                graphRefresh++
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SessionSettingsSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    chatViewModel: ChatViewModel,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    /** 打开时所在的标签页：0 模型、1 参数、2 工具、3 设置。 */
    initialPage: Int = 0,
) {
    if (!show) return

    val visibleProviderModels = rememberVisibleProviderModels()
    
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val compressionState by chatViewModel.compressionState.collectAsStateWithLifecycle()
    val session = uiState.session
    val contextData = rememberSessionContextPanelData(session, chatViewModel)
    
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 3), pageCount = { 4 })
    var subpage by remember { mutableStateOf<SessionSettingsSubpage>(SessionSettingsSubpage.Main) }
    val tabTitles = listOf(
        stringResource(Res.string.sheet_tab_model),
        stringResource(Res.string.sheet_tab_thinking),
        stringResource(Res.string.sheet_tab_tools),
        stringResource(Res.string.sheet_tab_settings)
    )

    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large) {
        val sheetNotice = remember { InfinityNoticeController() }
        BackHandler(enabled = subpage != SessionSettingsSubpage.Main) {
            subpage = SessionSettingsSubpage.Main
        }
        CompositionLocalProvider(LocalInfinityNoticeController provides sheetNotice) {
            ReportInfinityNoticeTopOffset(8.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                AnimatedContent(
                    targetState = subpage,
                    transitionSpec = { hierarchicalTransition { it.depth } },
                    modifier = Modifier.fillMaxSize(),
                    label = "session_settings_subpage",
                ) { activeSubpage ->
                    when (activeSubpage) {
                        SessionSettingsSubpage.Main -> Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                stringResource(Res.string.sheet_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                InfinityPanelTabs(
                                    tabs = tabTitles.mapIndexed { index, title -> InfinityPanelTab(index, title) },
                                    selected = pagerState.currentPage,
                                    onSelect = { index ->
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    },
                                    contentInset = InfinitySpacing.XLarge,
                                    pagerState = pagerState,
                                )

                                Spacer(modifier = Modifier.height(InfinitySpacing.Small))

                                HorizontalPager(
                                    state = pagerState,
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) { page ->
                                    when (page) {
                                        0 -> ModelPanel(
                                            selectedModelId = session?.modelId ?: "",
                                            onSelect = { modelId ->
                                                chatViewModel.updateModelId(modelId)
                                                onDismiss()
                                            },
                                            allModels = visibleProviderModels,
                                            networkLights = rememberPlatformNetworkLightsUiState(),
                                            onOpenTailscaleSettings = onOpenTailscaleSettings?.let { open -> { onDismiss(); open() } },
                                        )
                                        1 -> ParamsPanel(
                                            session = session,
                                            chatViewModel = chatViewModel
                                        )
                                        2 -> ToolsPanel(chatViewModel = chatViewModel, session = session, models = visibleProviderModels, onDismiss = onDismiss)
                                        3 -> SettingsPanel(
                                            session = session,
                                            chatViewModel = chatViewModel,
                                            contextData = contextData,
                                            isGenerating = uiState.isGenerating,
                                            isCompressing = compressionState.isCompressing,
                                            onCompactNow = {
                                                chatViewModel.compactNow()
                                                onDismiss()
                                            },
                                            onOpenDocumentsSubpage = { subpage = SessionSettingsSubpage.Documents },
                                            onOpenGraphRebindSubpage = { subpage = SessionSettingsSubpage.GraphRebind },
                                            onDismiss = onDismiss,
                                        )
                                    }
                                }
                            }
                        }
                        SessionSettingsSubpage.Documents -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = InfinitySpacing.XLarge),
                        ) {
                            InfinityNavigationHeader(
                                title = stringResource(Res.string.memory_scope_row_documents),
                                onBack = { subpage = SessionSettingsSubpage.Main },
                                depth = 1,
                                titleStyle = MaterialTheme.typography.titleLarge,
                                backButtonTag = "session_scope_documents_back",
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = InfinitySpacing.XLarge),
                            ) {
                                SessionDocumentsPickerContent(
                                    ragOptions = contextData.ragOptions,
                                    policy = contextData.memoryPolicy,
                                    collections = contextData.libraryCollections,
                                    onRagOptionsChange = contextData.onRagOptionsChange,
                                )
                            }
                        }
                        SessionSettingsSubpage.GraphRebind -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = InfinitySpacing.XLarge),
                        ) {
                            InfinityNavigationHeader(
                                title = stringResource(Res.string.ks_graph_rebind_title),
                                onBack = { subpage = SessionSettingsSubpage.Main },
                                depth = 1,
                                titleStyle = MaterialTheme.typography.titleLarge,
                                backButtonTag = "session_graph_rebind_back",
                            )
                            val activeBinding = contextData.graphBinding
                            if (activeBinding != null) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = InfinitySpacing.XLarge),
                                ) {
                                    GraphRebindContent(
                                        current = activeBinding.current,
                                        choices = contextData.graphChoices,
                                        onConfirm = { choice ->
                                            contextData.onGraphRebind(choice)
                                            subpage = SessionSettingsSubpage.Main
                                        },
                                        onDismiss = { subpage = SessionSettingsSubpage.Main },
                                    )
                                }
                            }
                        }
                    }
                }
                InfinityNoticeHost(
                    controller = sheetNotice,
                    backdrop = null,
                    respectStatusBarInset = false,
                )
            }
        }
    }
}

internal data class SessionSettingsActiveLocalModel(
    val model: ModelInfo,
    val providerId: String,
    val providerName: String,
)

internal data class SessionToolsHostState(
    val skillsSummary: SessionSkillsSummary?,
    val mcpConnectionSettings: McpConnectionSettings?,
)

/** 会话可切换的服务商模型（含当前已启用的本机对话/推理模型）。 */
@Composable
internal expect fun rememberVisibleProviderModels(): List<ModelInfo>

/** 当前设备上所有已启用、可直接用于对话/剧场的本机 GGUF 模型（仅支持本地推理端返回，桌面端暂为空）。 */
@Composable
internal expect fun rememberVisibleLocalModels(): List<ModelInfo>

/** 将云端已持久化模型与本机已启用的本地对话/推理模型合并去重，供对话、智能体、剧场与默认模型选择器复用。 */
@Composable
internal fun rememberMergedProviderModels(persisted: List<ModelInfo>): List<ModelInfo> {
    val localModels = rememberVisibleLocalModels()
    return remember(persisted, localModels) {
        if (localModels.isEmpty()) {
            persisted
        } else {
            val existingIds = persisted.mapTo(mutableSetOf()) { it.id }
            persisted + localModels.filterNot { it.id in existingIds }
        }
    }
}

/** 当前加载到内存的本机 GGUF 模型（仅 Android 启用本地推理时非空，桌面端为 null）。 */
@Composable
internal expect fun rememberSessionActiveLocalModel(): SessionSettingsActiveLocalModel?

/** 会话工具页所需的技能摘要与 MCP 连接策略（Android 复用 SkillCatalogViewModel，桌面端直连 SkillCatalog）。 */
@Composable
internal expect fun rememberSessionToolsHost(sessionId: String?): SessionToolsHostState

@Composable
internal expect fun rememberSessionProviderManager(): ProviderManager?

/**
 * 宽窗口下点输入区模型按钮弹出的模型速选：与会话设置“模型”页同一列表，选中即关闭；
 * 底部“更多会话设置”打开完整会话设置（参数页）。
 */
@Composable
internal fun ModelQuickPickPopover(
    anchor: InfinityPopoverAnchor,
    chatViewModel: ChatViewModel,
    onDismiss: () -> Unit,
    onMoreSettings: () -> Unit,
    onOpenTailscaleSettings: (() -> Unit)? = null,
) {
    val models = rememberVisibleProviderModels()
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    InfinityPopover(
        show = true,
        anchor = anchor,
        onDismissRequest = onDismiss,
        side = InfinityPopoverSide.Above,
        align = InfinityPopoverAlign.Start,
        width = ModelQuickPickWidth,
        title = stringResource(Res.string.chat_model_quick_pick_title),
        modifier = Modifier.testTag(UiTags.CHAT_MODEL_QUICK_PICK),
    ) {
        Box(modifier = Modifier.weight(1f, fill = false).heightIn(max = ModelQuickPickListMaxHeight)) {
            ModelPanel(
                selectedModelId = uiState.session?.modelId ?: "",
                onSelect = { modelId ->
                    chatViewModel.updateModelId(modelId)
                    onDismiss()
                },
                allModels = models,
                networkLights = rememberPlatformNetworkLightsUiState(),
                onOpenTailscaleSettings = onOpenTailscaleSettings?.let { open -> { onDismiss(); open() } },
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = InfinitySpacing.MinimumTouchTarget)
                .clickable(role = Role.Button, onClick = onMoreSettings)
                .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Small)
                .testTag(UiTags.CHAT_MODEL_QUICK_PICK_MORE),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
        ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(Res.string.chat_model_quick_pick_more),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val ModelQuickPickWidth = 360.dp
private val ModelQuickPickListMaxHeight = 480.dp

@Composable
internal fun ModelPanel(
    selectedModelId: String,
    onSelect: (String) -> Unit,
    allModels: List<ModelInfo>,
    networkLights: NetworkLightsUiState? = null,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    onRetryTailscale: (() -> Unit)? = null,
) {
    var searchQuery by remember { mutableStateOf("") }
    val modelItems = remember(allModels, selectedModelId) {
        sessionSelectableModels(allModels, selectedModelId)
    }
    val capabilities = com.promenar.infinity.platform.LocalPlatformCapabilities.current
    val showNetworkLights = networkLights != null &&
        (capabilities.supportsBuiltInTailscale || capabilities.supportsBuiltInProxy || !capabilities.isDesktop)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = InfinitySpacing.ScreenHorizontal)
            .padding(top = 16.dp)
    ) {
        InfinitySearchBar(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = stringResource(Res.string.common_model_picker_search)
        )

        if (showNetworkLights && networkLights != null) {
            NetworkLightsRow(
                state = networkLights,
                onOpenTailscaleSettings = onOpenTailscaleSettings,
                onRetryTailscale = onRetryTailscale ?: rememberPlatformTailscaleRetry(),
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        val filtered = remember(searchQuery, modelItems) {
            if (searchQuery.isBlank()) modelItems else modelItems.filter {
                it.displayName.contains(searchQuery, true) ||
                    it.remoteModelId.contains(searchQuery, true) ||
                    it.providerName.contains(searchQuery, true)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag(UiTags.CHAT_MODEL_LIST),
        ) {
            itemsIndexed(filtered, key = { _, it -> it.selectionId }) { index, model ->
                val isSelected = model.selectionId == selectedModelId
                ModelSelectionListItem(
                    model = model,
                    selected = isSelected,
                    onClick = { onSelect(model.selectionId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(UiTags.chatModelOption(model.selectionId)),
                    networkLight = if (showNetworkLights) networkLights?.lightFor(model) else null,
                    groupIndex = index,
                    groupSize = filtered.size,
                )
            }
        }
    }
}

/** 会话可选模型：已启用、可走对话接口，或是当前已选模型。 */
internal fun sessionSelectableModels(
    models: List<ModelInfo>,
    selectedModelId: String,
): List<ModelSelectionUiModel> = filterSessionSelectionModels(
    models = models.filter { it.enabled }.map { it.toModelSelectionUiModel() },
    selectedModelId = selectedModelId,
)

internal fun filterSessionSelectionModels(
    models: List<ModelSelectionUiModel>,
    selectedModelId: String,
): List<ModelSelectionUiModel> = models.filter { model ->
    model.selectionId == selectedModelId ||
        model.isChatSelectionCandidate()
}

@Composable
private fun ParamsPanel(
    session: com.promenar.infinity.data.model.Session?,
    chatViewModel: ChatViewModel,
) {
    val params = session?.inferenceParams ?: com.promenar.infinity.data.model.InferenceParams()
    val agentDefaults by androidx.compose.runtime.produceState<com.promenar.infinity.data.model.InferenceParams?>(
        initialValue = null, session?.agentId,
    ) { value = chatViewModel.agentInferenceDefaults() }
    val providerManager = rememberSessionProviderManager()
    val providersFlow = remember(providerManager) {
        providerManager?.providers ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }
    val providerModelsFlow = remember(providerManager) {
        providerManager?.providerModels ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }
    val providers by providersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val providerModels by providerModelsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeLocal = rememberSessionActiveLocalModel()
    val effectiveProviderModels = remember(providerModels, activeLocal) {
        val loaded = activeLocal?.model
        if (loaded != null && providerModels.none { it.id == loaded.id }) {
            providerModels + loaded
        } else providerModels
    }
    val effectiveProviders = remember(providers, activeLocal) {
        if (activeLocal != null && providers.none { it.id == activeLocal.providerId }) {
            providers + com.promenar.infinity.data.model.ProviderListItem(
                id = activeLocal.providerId,
                name = activeLocal.providerName,
                baseUrl = "",
                model = activeLocal.model.remoteModelId,
                protocolType = ProtocolType.Local,
                hasApiKey = false,
                enabled = true,
            )
        } else providers
    }
    val modelKey = session?.modelId?.takeIf(String::isNotBlank)
    val schemesFlow = remember(modelKey) {
        modelKey?.let(chatViewModel::parameterSchemes) ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }
    val schemes by schemesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val profile = remember(modelKey, effectiveProviders, effectiveProviderModels) {
        sessionModelParameterProfile(modelKey, effectiveProviders, effectiveProviderModels)
    }
    val storedEffort = com.promenar.infinity.data.model.params.ReasoningEffort.fromWireName(
        params.reasoningEffort ?: agentDefaults?.reasoningEffort,
    )
    val editor = sessionSamplingEditorState(params, agentDefaults, samplingParamLayout(profile, storedEffort), schemes)
    val actions = remember(chatViewModel, modelKey, editor) {
        SamplingEditorActions(
            onApplyModelDefault = chatViewModel::applyModelDefaultSampling,
            onApplyScheme = chatViewModel::applyParameterScheme,
            onParamChange = chatViewModel::updateSamplingParam,
            onSaveScheme = { name -> modelKey?.let { chatViewModel.saveParameterScheme(it, name, editor.savableValues) } },
            onOverwriteScheme = { scheme -> chatViewModel.overwriteParameterScheme(scheme, editor.savableValues) },
            onRenameScheme = chatViewModel::renameParameterScheme,
            onDeleteScheme = chatViewModel::deleteParameterScheme,
        )
    }
    SessionParamsContent(
        params = params,
        editor = editor,
        modelName = modelKey?.let { resolveModelDisplayName(it, effectiveProviderModels) },
        actions = actions,
    )
}

/** 会话参数页的编辑器数据；未识别的模型显示全部参数。 */
internal fun sessionSamplingEditorState(
    params: com.promenar.infinity.data.model.InferenceParams,
    agentDefaults: com.promenar.infinity.data.model.InferenceParams?,
    layout: SamplingParamLayout,
    schemes: List<com.promenar.infinity.data.model.params.ParameterScheme>,
) = SamplingEditorState(
    own = params.sampling,
    inherited = agentDefaults?.sampling ?: com.promenar.infinity.data.model.params.SamplingValues(),
    followsScheme = params.parameterSchemeId != null,
    baseSchemeId = params.parameterSchemeId,
    layout = layout,
    schemes = schemes,
)

@Composable
internal fun SessionParamsContent(
    params: com.promenar.infinity.data.model.InferenceParams,
    editor: SamplingEditorState = sessionSamplingEditorState(params, null, SamplingParamLayout(SAMPLING_PARAM_ORDER), emptyList()),
    modelName: String? = null,
    actions: SamplingEditorActions = SamplingEditorActions(),
    initialExpanded: com.promenar.infinity.data.model.params.SamplingParam? = null,
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = InfinitySpacing.ScreenHorizontal), state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 24.dp)) {
        item {
            ParameterSchemeSection(editor, actions, modelName, scrollState = listState)
        }
        item {
            InfinitySettingsSection(title = stringResource(Res.string.params_section_sampling)) {
                SamplingParamRows(editor, actions, ownLabel = stringResource(Res.string.params_source_session), initialExpanded = initialExpanded)
            }
        }
    }
}

@Composable
private fun ToolsPanel(
    chatViewModel: ChatViewModel,
    session: com.promenar.infinity.data.model.Session?,
    models: List<ModelInfo>,
    onDismiss: () -> Unit,
) {
    val toolsHost = rememberSessionToolsHost(session?.id)
    val navigation = LocalSessionSettingsNavigation.current
    val mcpServers by chatViewModel.availableSessionMcpServers.collectAsStateWithLifecycle()
    val mcpSettings = toolsHost.mcpConnectionSettings
    val mcpConnectionRevision = if (mcpSettings != null) {
        mcpSettings.revision.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val options = session?.options ?: com.promenar.infinity.data.model.SessionOptions()
    SessionToolsContent(
        options = options,
        executionMode = session?.executionMode?.ifEmpty { "workspace" } ?: "workspace",
        toolCallingSupported = remember(session?.modelId, models) { modelSupportsToolCalling(session?.modelId, models) },
        skillsSummary = toolsHost.skillsSummary,
        onToolToggle = chatViewModel::toggleTool, onExecutionModeChange = chatViewModel::updateExecutionMode,
        onOpenSkills = navigation?.let { nav -> { onDismiss(); nav.openSkills() } },
        additionalSections = {
        val selectableMcpServers = remember(mcpServers, mcpConnectionRevision, mcpSettings) {
            mcpServers.filter { server ->
                server.enabled && (mcpSettings?.isAllowed(server.id, server.type, server.url)
                    ?: McpEndpointPolicy.isAllowed(server.type, server.url))
            }
        }
        if (selectableMcpServers.isNotEmpty()) {
            val mcpDisabledReason = UnavailableReasons.executionModeResource(options.toolsEnabled)
            InfinitySettingsSection(
                title = stringResource(Res.string.sheet_tool_mcp_servers),
                footer = if (mcpDisabledReason != null) stringResource(mcpDisabledReason) else null,
            ) {
                selectableMcpServers.forEach { server ->
                    SettingsToggle(
                        title = server.name,
                        icon = Icons.Rounded.Sync,
                        checked = server.id in session?.activeMcpServerIds.orEmpty(),
                        enabled = options.toolsEnabled,
                        onCheckedChange = { chatViewModel.toggleSessionMcpServer(server.id) },
                    )
                }
            }
        }

        },
    )
}

/**
 * “工具”标签：工具使用（总开关、关闭时保留联网搜索、执行模式）置顶，其后是技能只读摘要与 MCP，最后是会话选项。
 * 工具关闭时执行模式、技能与 MCP 置灰，页脚说明本会话还剩什么（S1–S4）。
 */
@Composable
internal fun SessionToolsContent(
    options: com.promenar.infinity.data.model.SessionOptions = com.promenar.infinity.data.model.SessionOptions(),
    executionMode: String = "workspace",
    /** 当前模型不支持工具调用时隐藏“关闭工具时保留联网搜索”。 */
    toolCallingSupported: Boolean = true,
    /** 技能摘要；首次扫描完成前为 null，不显示技能分组。 */
    skillsSummary: SessionSkillsSummary? = SessionSkillsSummary(enabledUserSkills = 0, projectSkills = null, workspaceName = null),
    onToolToggle: (String, Boolean) -> Unit = { _, _ -> },
    onExecutionModeChange: (String) -> Unit = {},
    /** 跳转全局技能包；为 null 时摘要行不可点。 */
    onOpenSkills: (() -> Unit)? = null,
    additionalSections: @Composable () -> Unit = {},
) {
    val selectedExecutionMode = ExecutionMode.valueOf(
        com.promenar.infinity.domain.model.ExecutionModeCodec.parseOrWorkspace(executionMode).name,
    )
    var modeMenuOpen by remember { mutableStateOf(false) }
    val toolsEnabled = options.toolsEnabled
    val executionModeReason = UnavailableReasons.executionModeResource(toolsEnabled)
    LaunchedEffect(executionModeReason) {
        if (executionModeReason != null) modeMenuOpen = false
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 16.dp),
    ) {
        InfinitySettingsSection(
            title = stringResource(Res.string.sheet_tool_section_usage),
            footer = when (toolsOffState(options, toolCallingSupported)) {
                ToolsOffState.WebSearchOnly -> stringResource(Res.string.settings_ia_tools_off_web_only)
                ToolsOffState.NoTools, null -> null
            },
        ) {
            SettingsToggle(
                stringResource(Res.string.sheet_tool_tools_enabled),
                checked = toolsEnabled,
                icon = Icons.Rounded.Build,
                onCheckedChange = { onToolToggle("toolsEnabled", it) },
                modifier = Modifier.testTag("session_tools_enabled"),
            )
            val keepWebSearchReason = UnavailableReasons.keepWebSearchResource(toolCallingSupported)
            SettingsToggle(
                title = stringResource(Res.string.settings_ia_keep_web_search),
                description = if (keepWebSearchReason != null) stringResource(keepWebSearchReason) else null,
                checked = options.keepWebSearchWhenToolsOff,
                leadingSpacer = true,
                enabled = keepWebSearchReason == null,
                onCheckedChange = { onToolToggle("keepWebSearchWhenToolsOff", it) },
                modifier = Modifier.testTag("session_keep_web_search"),
            )
            val selectedModeLabel = stringResource(selectedExecutionMode.labelResource)
            val modeMenuActive = modeMenuOpen && executionModeReason == null
            InfinitySettingsItem(
                title = stringResource(Res.string.sheet_tool_execution_mode),
                subtitle = if (executionModeReason != null) stringResource(executionModeReason) else null,
                onClick = { modeMenuOpen = true },
                enabled = executionModeReason == null,
                modifier = Modifier
                    .infinityMenuHost(active = modeMenuActive)
                    .semantics { stateDescription = selectedModeLabel }
                    .testTag("session_execution_mode_picker"),
                trailingContent = {
                    // 在行尾贴合展开下拉选单，避免在会话设置弹层内再次弹出底部弹层。
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = selectedModeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InfinityDropdownMenu(
                            expanded = modeMenuActive,
                            onDismissRequest = { modeMenuOpen = false },
                            alignToAnchorEnd = true,
                        ) {
                            ExecutionMode.entries.forEach { mode ->
                                val label = stringResource(mode.labelResource)
                                val itemTitle = if (mode == ExecutionMode.WORKSPACE) {
                                    stringResource(Res.string.numeric_default_value, label)
                                } else {
                                    label
                                }
                                InfinityMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (mode == ExecutionMode.FULL_ACCESS) {
                                                Icons.Rounded.GppMaybe
                                            } else {
                                                Icons.Rounded.VerifiedUser
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = itemTitle,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    selected = mode == selectedExecutionMode,
                                    modifier = Modifier.testTag("session_execution_mode_${mode.name.lowercase()}"),
                                    onClick = {
                                        modeMenuOpen = false
                                        onExecutionModeChange(mode.name.lowercase())
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
        if (skillsSummary != null) {
            val summary = skillsSummary
            val projectCount = summary.projectSkills
            val projectSubtitle = if (projectCount != null) {
                val projectLabel = pluralStringResource(Res.plurals.settings_ia_project_skills, projectCount, projectCount)
                val wsName = summary.workspaceName
                if (wsName != null) stringResource(Res.string.settings_ia_project_skills_in, projectLabel, wsName) else projectLabel
            } else {
                null
            }
            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_skills_section),
                footer = stringResource(Res.string.settings_ia_skills_footer),
            ) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = pluralStringResource(Res.plurals.settings_ia_skills_enabled, summary.enabledUserSkills, summary.enabledUserSkills),
                    subtitle = projectSubtitle,
                    onClick = { onOpenSkills?.invoke() },
                    enabled = toolsEnabled && onOpenSkills != null,
                    showChevron = onOpenSkills != null,
                    modifier = Modifier.testTag("session_skills_summary"),
                )
            }
        }
        additionalSections()
        InfinitySettingsSection(title = stringResource(Res.string.settings_ia_session_options)) {
            SettingsToggle(
                stringResource(Res.string.sheet_tool_time_injection),
                checked = options.enableTimeInjection,
                icon = Icons.Rounded.Timer,
                onCheckedChange = { onToolToggle("timeInjection", it) },
            )
        }
    }
}

@Composable
private fun SettingsPanel(
    session: com.promenar.infinity.data.model.Session?,
    chatViewModel: ChatViewModel,
    contextData: SessionContextPanelData,
    isGenerating: Boolean,
    isCompressing: Boolean,
    onCompactNow: () -> Unit,
    onOpenDocumentsSubpage: () -> Unit,
    onOpenGraphRebindSubpage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val navigation = LocalSessionSettingsNavigation.current
    SessionContextPanelContent(
        params = session?.inferenceParams ?: com.promenar.infinity.data.model.InferenceParams(),
        ragOptions = contextData.ragOptions,
        memoryPolicy = contextData.memoryPolicy,
        reachStats = contextData.reachStats,
        graphQueue = contextData.graphQueue,
        graphBinding = contextData.graphBinding,
        graphChoices = contextData.graphChoices,
        libraryCollections = contextData.libraryCollections,
        onGraphRebind = contextData.onGraphRebind,
        onGraphReadOnlyChange = contextData.onGraphReadOnlyChange,
        onGraphRetract = contextData.onGraphRetract,
        fontSize = session?.options?.fontSize ?: 15,
        isRerankAvailable = contextData.isRerankAvailable, isGenerating = isGenerating, isCompressing = isCompressing,
        onParamsChange = chatViewModel::updateInferenceParams,
        onRagOptionsChange = contextData.onRagOptionsChange,
        onFontSizeChange = { chatViewModel.updateFontSizeLocally(it); chatViewModel.updateFontSize(it) },
        onCompactNow = onCompactNow,
        onOpenAgentSettings = navigation?.let { nav ->
            session?.agentId?.takeIf(String::isNotBlank)?.let { agentId -> { onDismiss(); nav.openAgentEdit(agentId) } }
        },
        onOpenDocumentsSubpage = onOpenDocumentsSubpage,
        onOpenGraphRebindSubpage = onOpenGraphRebindSubpage,
    )
}

@Composable
internal fun SessionContextPanelContent(
    params: com.promenar.infinity.data.model.InferenceParams = com.promenar.infinity.data.model.InferenceParams(),
    ragOptions: com.promenar.infinity.data.model.RagOptions = com.promenar.infinity.data.model.RagOptions(),
    memoryPolicy: com.promenar.infinity.data.agent.AgentMemoryPolicy = com.promenar.infinity.data.agent.AgentMemoryPolicy(),
    /** 三档对话范围各覆盖的会话数；为空时不显示。 */
    reachStats: Map<com.promenar.infinity.data.model.ConversationScope, com.promenar.infinity.data.rag.ConversationReachStats> = emptyMap(),
    /** 会话图谱后台抽取队列；全局开关关闭时为 null，不显示。 */
    graphQueue: com.promenar.infinity.data.rag.SessionGraphQueueStatus? = null,
    /** 会话绑定的图谱；读取中为 null。 */
    graphBinding: SessionGraphBindingUi? = null,
    graphChoices: List<GraphChoice> = emptyList(),
    libraryCollections: List<com.promenar.infinity.data.rag.KgCollectionSummary> = emptyList(),
    onGraphRebind: (GraphChoice) -> Unit = {},
    onGraphReadOnlyChange: (Boolean) -> Unit = {},
    onGraphRetract: () -> Unit = {},
    fontSize: Int = 15,
    isRerankAvailable: Boolean = true,
    isGenerating: Boolean = false,
    isCompressing: Boolean = false,
    onParamsChange: (com.promenar.infinity.data.model.InferenceParams) -> Unit = {},
    onRagOptionsChange: ((com.promenar.infinity.data.model.RagOptions) -> com.promenar.infinity.data.model.RagOptions) -> Unit = {},
    onFontSizeChange: (Int) -> Unit = {},
    onCompactNow: () -> Unit = {},
    /** 检索范围页脚“智能体设置”的去向；为 null 时页脚不可点。 */
    onOpenAgentSettings: (() -> Unit)? = null,
    onOpenDocumentsSubpage: (() -> Unit)? = null,
    onOpenGraphRebindSubpage: (() -> Unit)? = null,
) {
    val retainedTurns = resolveKeepRecentTurns(params.keepRecentTurns, params.activeContextWindow)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = 16.dp)) {
        SessionContextSettingsSection(params.autoSummaryThreshold, retainedTurns, isGenerating, isCompressing,
            onThresholdChange = { onParamsChange(params.copy(autoSummaryThreshold = it)) },
            onKeepRecentTurnsChange = { onParamsChange(params.copy(keepRecentTurns = it)) }, onCompactNow = onCompactNow)
        val retrievalFooter = stringResource(Res.string.sheet_settings_rerank_unavailable).takeIf { !isRerankAvailable }
        InfinitySettingsSection(title = stringResource(Res.string.session_retrieval_section), footer = retrievalFooter) {
            SettingsToggle(stringResource(Res.string.sheet_settings_memory), checked = ragOptions.enableMemory, icon = Icons.Rounded.History,
                onCheckedChange = { onRagOptionsChange { current -> current.withRetrievalToggle(SessionRetrievalToggle.Memory, it) } })
            SettingsToggle(stringResource(Res.string.sheet_settings_docs), checked = ragOptions.enableDocs, icon = Icons.Rounded.Description,
                onCheckedChange = { onRagOptionsChange { current -> current.withRetrievalToggle(SessionRetrievalToggle.Documents, it) } })
            SettingsToggle(stringResource(Res.string.settings_ia_rerank), checked = isRerankAvailable && ragOptions.enableRerank,
                icon = Icons.Rounded.Sync, enabled = isRerankAvailable,
                onCheckedChange = { onRagOptionsChange { current -> current.withRetrievalToggle(SessionRetrievalToggle.Rerank, it) } })
            SettingsToggle(stringResource(Res.string.sheet_settings_kg), checked = ragOptions.enableKnowledgeGraph ?: false, icon = Icons.Rounded.Psychology,
                onCheckedChange = { onRagOptionsChange { current -> current.withRetrievalToggle(SessionRetrievalToggle.KnowledgeGraph, it) } })
        }
        SessionScopeSection(
            ragOptions = ragOptions,
            policy = memoryPolicy,
            onRagOptionsChange = onRagOptionsChange,
            reachStats = reachStats,
            onOpenAgentSettings = onOpenAgentSettings,
            collections = libraryCollections,
            onOpenDocuments = onOpenDocumentsSubpage,
        )
        SessionGraphBindingSection(
            enabled = ragOptions.enableKnowledgeGraph == true,
            binding = graphBinding,
            choices = graphChoices,
            onRebind = onGraphRebind,
            onReadOnlyChange = onGraphReadOnlyChange,
            onRetract = onGraphRetract,
            graphQueue = graphQueue,
            onOpenRebind = onOpenGraphRebindSubpage,
        )
        InfinitySettingsSection(
            title = stringResource(Res.string.sheet_settings_ui_title),
        ) {
            InfinityStepperSetting(title = stringResource(Res.string.settings_ia_message_font),
                description = stringResource(Res.string.settings_ia_message_font_desc), value = fontSize.toString(),
                canDecrease = fontSize > 10, canIncrease = fontSize < 18,
                onDecrease = { onFontSizeChange((fontSize - 1).coerceAtLeast(10)) },
                onIncrease = { onFontSizeChange((fontSize + 1).coerceAtMost(18)) })
        }
    }
}

@Composable
internal fun SessionContextSettingsSection(
    autoCompactionThreshold: Double,
    keepRecentTurns: Int,
    isGenerating: Boolean,
    isCompressing: Boolean,
    onThresholdChange: (Double) -> Unit,
    onKeepRecentTurnsChange: (Int) -> Unit,
    onCompactNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thresholdPercent = (autoCompactionThreshold * 100).roundToInt().coerceIn(50, 95)
    val retainedTurns = keepRecentTurns.coerceIn(1, 20)
    val compressionUnavailableReason = when {
        isCompressing -> stringResource(Res.string.chat_context_compress_unavailable_running)
        isGenerating -> stringResource(Res.string.chat_context_compress_unavailable_generating)
        else -> null
    }
    InfinitySettingsSection(
        title = stringResource(Res.string.sheet_settings_section_context),
        modifier = modifier.testTag("session_context_management"),
    ) {
        // 原地步进调节自动压缩阈值（50%–95%，步长 5%），与紧邻的保留最近轮数一致，消除弹层套弹层。
        InfinityStepperSetting(
            title = stringResource(Res.string.sheet_settings_summary_threshold),
            description = stringResource(Res.string.sheet_settings_context_description, retainedTurns),
            value = "$thresholdPercent%",
            canDecrease = thresholdPercent > 50,
            canIncrease = thresholdPercent < 95,
            onDecrease = { onThresholdChange((thresholdPercent - 5).coerceAtLeast(50) / 100.0) },
            onIncrease = { onThresholdChange((thresholdPercent + 5).coerceAtMost(95) / 100.0) },
            modifier = Modifier.testTag("session_context_summary_threshold"),
        )
        InfinityStepperSetting(
            title = stringResource(Res.string.sheet_settings_keep_recent_turns), value = retainedTurns.toString(),
            canDecrease = retainedTurns > 1, canIncrease = retainedTurns < 20,
            onDecrease = { onKeepRecentTurnsChange((retainedTurns - 1).coerceAtLeast(1)) },
            onIncrease = { onKeepRecentTurnsChange((retainedTurns + 1).coerceAtMost(20)) },
        )
        InfinitySettingsItem(
            title = stringResource(Res.string.chat_context_btn_compress),
            subtitle = when {
                isCompressing -> stringResource(Res.string.session_compaction_running)
                isGenerating -> stringResource(Res.string.session_compaction_generating)
                else -> null
            },
            onClick = onCompactNow, enabled = compressionUnavailableReason == null,
            modifier = Modifier.testTag("session_context_compact_now"),
        )
    }
}

/** 仓库图谱摘要转为会话设置的图谱选项。 */
private fun com.promenar.infinity.data.rag.KgCollectionSummary.toGraphChoice(sharedTitle: String, ownTitle: String) = GraphChoice(
    id = id,
    group = when (kind) {
        "session" -> GraphGroup.Session
        "shared" -> GraphGroup.Shared
        else -> GraphGroup.Collection
    },
    title = when (kind) {
        "shared" -> sharedTitle
        "session" -> ownTitle
        else -> title
    },
    documents = documentCount,
    entities = nodeCount,
)
