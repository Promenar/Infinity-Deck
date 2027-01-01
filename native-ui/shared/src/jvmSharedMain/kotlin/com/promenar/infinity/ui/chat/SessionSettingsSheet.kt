@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.promenar.infinity.ui.chat

import com.promenar.infinity.ui.common.rememberChildNoticeController
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalDensity
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.model.params.SamplingParam
import com.promenar.infinity.resources.chat_context_usage_title
import com.promenar.infinity.resources.settings_ia_scope_footer_link
import com.promenar.infinity.resources.settings_ia_skills_title
import com.promenar.infinity.resources.spectrum_session_close
import com.promenar.infinity.resources.spectrum_session_disabled
import com.promenar.infinity.resources.spectrum_session_enabled
import com.promenar.infinity.resources.spectrum_session_keep_search
import com.promenar.infinity.resources.spectrum_session_output
import com.promenar.infinity.resources.spectrum_session_sampling
import com.promenar.infinity.resources.spectrum_session_search_only
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import androidx.compose.ui.backhandler.BackHandler
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_context_btn_compress
import com.promenar.infinity.resources.chat_context_compress_unavailable_generating
import com.promenar.infinity.resources.chat_context_compress_unavailable_running
import com.promenar.infinity.resources.chat_model_quick_pick_more
import com.promenar.infinity.resources.chat_model_quick_pick_title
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
import com.promenar.infinity.resources.settings_ia_message_font
import com.promenar.infinity.resources.settings_ia_project_skills
import com.promenar.infinity.resources.settings_ia_project_skills_in
import com.promenar.infinity.resources.settings_ia_rerank
import com.promenar.infinity.resources.settings_ia_session_options
import com.promenar.infinity.resources.settings_ia_skills_enabled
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.toModelSelectionUiModel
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
import com.promenar.infinity.data.manager.ProviderManager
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
import com.promenar.infinity.data.remote.mcp.McpConnectionSettings
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.hierarchicalTransition
import com.promenar.infinity.ui.common.network.NetworkLightsRow
import com.promenar.infinity.ui.common.network.NetworkLightsUiState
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
    data object Usage : SessionSettingsSubpage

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
    /** 打开时所在的标签页：0 模型、1 参数、2 工具、3 上下文。 */
    initialPage: Int = 0,
) {
    if (!show) return

    val visibleProviderModels = rememberVisibleProviderModels()

    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val compressionState by chatViewModel.compressionState.collectAsStateWithLifecycle()
    val session = uiState.session
    val contextData = rememberSessionContextPanelData(session, chatViewModel)

    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 3), pageCount = { 4 })
    val holder = rememberSaveableStateHolder()
    var subpage by remember { mutableStateOf<SessionSettingsSubpage>(SessionSettingsSubpage.Main) }
    val networkLights = rememberPlatformNetworkLightsUiState()
    val openNetwork = onOpenTailscaleSettings?.let { open -> { onDismiss(); open() } }
    val selectedModel = remember(session?.modelId, visibleProviderModels) {
        session?.modelId?.takeIf(String::isNotBlank)?.let { id ->
            visibleProviderModels.firstOrNull { it.id == id }?.toModelSelectionUiModel()
                ?: ModelInfo(
                    name = "", id = id, description = "", enabled = false,
                    remoteModelId = id.substringAfter("::"), providerId = id.substringBefore("::", ""),
                ).toModelSelectionUiModel()
        }
    }
    val estimate by chatViewModel.tokenIndicatorState.collectAsStateWithLifecycle()
    val usage = estimate.forSession(session)
    val inspectable = usage != null && usage.capacityKnown && usage.max > 0
    val compactNow: () -> Unit = {
        chatViewModel.compactNow()
        onDismiss()
    }
    LaunchedEffect(inspectable) {
        if (!inspectable && subpage == SessionSettingsSubpage.Usage) subpage = SessionSettingsSubpage.Main
    }

    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large) {
        val sheetNotice = rememberChildNoticeController()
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
                        SessionSettingsSubpage.Main -> holder.SaveableStateProvider("session-main") {
                            SessionDeskFrame(
                                selectedModel = selectedModel,
                                pagerState = pagerState,
                                onDismiss = onDismiss,
                                networkLights = networkLights,
                                onOpenTailscaleSettings = openNetwork,
                            ) { page, showNetworkRow ->
                                when (page) {
                                    0 -> ModelPanel(
                                        selectedModelId = session?.modelId.orEmpty(),
                                        onSelect = { modelId ->
                                            chatViewModel.updateModelId(modelId)
                                            onDismiss()
                                        },
                                        allModels = visibleProviderModels,
                                        networkLights = networkLights,
                                        onOpenTailscaleSettings = openNetwork,
                                        showNetworkRow = showNetworkRow,
                                    )
                                    1 -> ParamsPanel(session, chatViewModel)
                                    2 -> ToolsPanel(chatViewModel, session, visibleProviderModels, onDismiss)
                                    3 -> SettingsPanel(
                                        session = session,
                                        chatViewModel = chatViewModel,
                                        contextData = contextData,
                                        isGenerating = uiState.isGenerating,
                                        isCompressing = compressionState.isCompressing,
                                        onCompactNow = compactNow,
                                        onOpenDocumentsSubpage = { subpage = SessionSettingsSubpage.Documents },
                                        onOpenGraphRebindSubpage = { subpage = SessionSettingsSubpage.GraphRebind },
                                        onDismiss = onDismiss,
                                        usage = usage,
                                        onOpenUsage = { subpage = SessionSettingsSubpage.Usage },
                                        agentName = uiState.agentName,
                                    )
                                }
                            }
                        }
                        SessionSettingsSubpage.Usage -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            InfinityNavigationHeader(
                                title = stringResource(Res.string.chat_context_usage_title),
                                onBack = { subpage = SessionSettingsSubpage.Main },
                                depth = 1,
                                backButtonTag = "session_usage_back",
                            )
                            if (usage != null && inspectable) {
                                var expanded by remember { mutableStateOf(setOf("conversation")) }
                                ContextUsagePanel(
                                    state = usage.copy(isGenerating = uiState.isGenerating),
                                    onManualSummary = compactNow,
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    isCompressing = compressionState.isCompressing,
                                    expandedSections = expanded,
                                    onToggleSection = { id ->
                                        expanded = if (id in expanded) expanded - id else expanded + id
                                    },
                                )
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

@Composable
private fun showSessionNetworkLights(): Boolean {
    val capabilities = com.promenar.infinity.platform.LocalPlatformCapabilities.current
    return capabilities.supportsBuiltInTailscale || capabilities.supportsBuiltInProxy || !capabilities.isDesktop
}

/** 横滑和页签共用同一位置，窄屏的网络操作随模型页展示。 */
@Composable
internal fun SessionDeskFrame(
    selectedModel: ModelSelectionUiModel?,
    pagerState: PagerState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    networkLights: NetworkLightsUiState? = null,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    content: @Composable (page: Int, showNetworkRow: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val reduced = LocalDesktopReduceMotion.current
    val ink = MaterialTheme.colorScheme.primary
    val labels = listOf(
        stringResource(Res.string.sheet_tab_model),
        stringResource(Res.string.sheet_tab_thinking),
        stringResource(Res.string.sheet_tab_tools),
        stringResource(Res.string.sheet_tab_settings),
    )
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > 24.dp + 485.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp).heightIn(min = 58.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    (pagerState.currentPage + 1).toString().padStart(2, '0'),
                    color = ink, fontFamily = InfinityMonospace, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
                Box(Modifier.height(20.dp).width(1.dp).background(ink.copy(alpha = .38f)))
                Column(Modifier.weight(1f)) {
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(Res.string.sheet_title), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, softWrap = false,
                        )
                    }
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        val detail = listOfNotNull(
                            selectedModel?.displayName, formatModelSelectionContextShort(selectedModel?.contextTokens),
                        ).joinToString("  /  ")
                        Text(
                            detail, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
                        )
                    }
                }
                if (wide && networkLights != null && showSessionNetworkLights()) {
                    NetworkLightsRow(networkLights, onOpenTailscaleSettings)
                }
                InfinityIconButton(
                    Icons.Rounded.Close, stringResource(Res.string.spectrum_session_close), onDismiss,
                    modifier = Modifier.testTag("session_close"), variant = InfinityIconButtonVariant.Surface,
                )
            }
            InfinityPanelTabs(
                tabs = labels.mapIndexed { index, title -> InfinityPanelTab(index, title, testTag = "session_tab_$index") },
                selected = pagerState.currentPage,
                onSelect = { index ->
                    scope.launch {
                        if (reduced) pagerState.scrollToPage(index) else pagerState.animateScrollToPage(index)
                    }
                },
                pagerState = pagerState,
                compactPadding = true,
            )
            HorizontalPager(
                state = pagerState, verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag("session_pages"),
            ) { page -> content(page, !wide) }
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
    showNetworkRow: Boolean = true,
) {
    val modelItems = remember(allModels, selectedModelId) {
        sessionSelectableModels(allModels, selectedModelId)
    }
    val lights = if (showSessionNetworkLights()) networkLights else null
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        if (showNetworkRow && lights != null) {
            InfinityScrollingLine(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                NetworkLightsRow(
                    state = lights,
                    onOpenTailscaleSettings = onOpenTailscaleSettings,
                    onRetryTailscale = onRetryTailscale ?: rememberPlatformTailscaleRetry(),
                )
            }
        }
        SpectrumModelList(
            models = modelItems,
            selectedModelId = selectedModelId,
            onSelect = { onSelect(it.selectionId) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            networkLights = lights,
            session = true,
        )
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
    val groups = remember(editor.layout) { sessionParamGroups(editor.layout) }
    val split = groups.size == 2
    var editingRight by remember { mutableStateOf(false) }
    val ownLabel = stringResource(Res.string.params_source_session)
    val firstTitle = stringResource(Res.string.spectrum_session_sampling)
    val lastTitle = stringResource(if (split) Res.string.spectrum_session_output else Res.string.params_section_sampling)
    val group: @Composable (Int, String, SamplingParam?) -> Unit = { index, title, default ->
        val layout = groups[index]
        val own = layout.visible.count { editor.own.valueOf(it) != null }
        InfinitySettingsSection(
            ordinal = index + 2, title = title, bottomSpacing = 17.dp,
            trailingHeader = if (layout.visible.isEmpty()) null else "$own / ${layout.visible.size}",
            trailingHeaderColor = MaterialTheme.colorScheme.primary,
        ) {
            val rowActions = remember(actions, index, split) {
                SamplingEditorActions(onParamChange = { param, value ->
                    editingRight = index == groups.lastIndex
                    actions.onParamChange(param, value)
                })
            }
            SamplingParamRows(
                editor.copy(layout = layout), rowActions, ownLabel,
                initialExpanded = initialExpanded?.takeIf { it in layout.visible } ?: default?.takeIf { it in layout.visible },
            )
        }
    }
    SessionColumns(editingRight = editingRight, first = { scroll ->
        ParameterSchemeSection(editor, actions, modelName, scrollState = scroll, ordinal = 1)
        if (split) group(0, firstTitle, SamplingParam.TEMPERATURE)
    }) {
        group(groups.lastIndex, lastTitle, SamplingParam.MAX_TOKENS)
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
        mcpServers = remember(mcpServers, mcpConnectionRevision, mcpSettings) {
            mcpServers.filter { server ->
                server.enabled && (mcpSettings?.isAllowed(server.id, server.type, server.url)
                    ?: McpEndpointPolicy.isAllowed(server.type, server.url))
            }
        },
        activeMcpServerIds = session?.activeMcpServerIds.orEmpty(),
        onToggleMcpServer = chatViewModel::toggleSessionMcpServer,
    )
}

/**
 * “工具”标签：工具使用（总开关、关闭时保留联网搜索、执行模式）置顶，其后是技能只读摘要与 MCP，最后是会话选项。
 * 工具关闭时执行模式、技能与 MCP 置灰，标题行标明剩余能力。
 */
@Composable
internal fun SessionToolsContent(
    options: com.promenar.infinity.data.model.SessionOptions = com.promenar.infinity.data.model.SessionOptions(),
    executionMode: String = "workspace",
    /** 当前模型不支持工具调用时禁用“关闭工具时保留联网搜索”。 */
    toolCallingSupported: Boolean = true,
    /** 技能摘要；首次扫描完成前为 null，不显示技能分组。 */
    skillsSummary: SessionSkillsSummary? = SessionSkillsSummary(enabledUserSkills = 0, projectSkills = null, workspaceName = null),
    onToolToggle: (String, Boolean) -> Unit = { _, _ -> },
    onExecutionModeChange: (String) -> Unit = {},
    /** 跳转全局技能包；为 null 时摘要行不可点。 */
    onOpenSkills: (() -> Unit)? = null,
    mcpServers: List<McpServerEntity> = emptyList(),
    activeMcpServerIds: List<String> = emptyList(),
    onToggleMcpServer: (String) -> Unit = {},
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
    val afterSkills = if (skillsSummary == null) 2 else 3
    SessionColumns(first = {
        InfinitySettingsSection(
            ordinal = 1, bottomSpacing = 17.dp,
            title = stringResource(Res.string.sheet_tool_section_usage),
            trailingHeader = stringResource(when (toolsOffState(options, toolCallingSupported)) {
                ToolsOffState.WebSearchOnly -> Res.string.spectrum_session_search_only
                ToolsOffState.NoTools -> Res.string.spectrum_session_disabled
                null -> Res.string.spectrum_session_enabled
            }),
            trailingHeaderColor = MaterialTheme.colorScheme.primary,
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
                title = stringResource(Res.string.spectrum_session_keep_search),
                description = if (keepWebSearchReason != null) stringResource(keepWebSearchReason) else null,
                checked = options.keepWebSearchWhenToolsOff,
                icon = Icons.Rounded.Language,
                enabled = keepWebSearchReason == null,
                onCheckedChange = { onToolToggle("keepWebSearchWhenToolsOff", it) },
                modifier = Modifier.testTag("session_keep_web_search"),
            )
            val selectedModeLabel = stringResource(selectedExecutionMode.labelResource)
            val modeMenuActive = modeMenuOpen && executionModeReason == null
            InfinitySettingsItem(
                title = stringResource(Res.string.sheet_tool_execution_mode),
                icon = Icons.Rounded.VerifiedUser,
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
        AnimatedVisibility(
            visible = skillsSummary != null,
            enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut,
        ) {
            val summary = skillsSummary ?: return@AnimatedVisibility
            val projectCount = summary.projectSkills
            val projectSubtitle = if (projectCount != null) {
                val projectLabel = pluralStringResource(Res.plurals.settings_ia_project_skills, projectCount, projectCount)
                val wsName = summary.workspaceName
                if (wsName != null) stringResource(Res.string.settings_ia_project_skills_in, projectLabel, wsName) else projectLabel
            } else {
                null
            }
            InfinitySettingsSection(
                title = stringResource(Res.string.settings_ia_skills_title),
                ordinal = 2, bottomSpacing = 17.dp,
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
    }) {
        AnimatedVisibility(
            visible = mcpServers.isNotEmpty(),
            enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut,
        ) {
            val active = mcpServers.count { it.id in activeMcpServerIds }
            InfinitySettingsSection(
                ordinal = afterSkills, bottomSpacing = 17.dp,
                title = stringResource(Res.string.sheet_tool_mcp_servers),
                trailingHeader = if (executionModeReason != null) stringResource(executionModeReason)
                    else "$active / ${mcpServers.size}",
                trailingHeaderColor = MaterialTheme.colorScheme.primary,
            ) {
                mcpServers.forEach { server ->
                    SettingsToggle(
                        title = server.name,
                        icon = Icons.Rounded.Sync,
                        checked = server.id in activeMcpServerIds,
                        enabled = toolsEnabled,
                        onCheckedChange = { onToggleMcpServer(server.id) },
                    )
                }
            }
        }
        InfinitySettingsSection(
            title = stringResource(Res.string.settings_ia_session_options),
            ordinal = if (mcpServers.isEmpty()) afterSkills else afterSkills + 1, bottomSpacing = 17.dp,
        ) {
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
    usage: ChatViewModel.TokenIndicatorState?,
    onOpenUsage: () -> Unit,
    agentName: String,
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
        usage = usage,
        onOpenUsage = onOpenUsage,
        agentName = agentName,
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
    usage: ChatViewModel.TokenIndicatorState? = null,
    capacityKnown: Boolean = usage?.capacityKnown == true,
    onOpenUsage: (() -> Unit)? = null,
    agentName: String? = null,
) {
    val retainedTurns = resolveKeepRecentTurns(params.keepRecentTurns, params.activeContextWindow)
    SessionColumns(first = {
        SessionContextSettingsSection(params.autoSummaryThreshold, retainedTurns, isGenerating, isCompressing,
            onThresholdChange = { onParamsChange(params.copy(autoSummaryThreshold = it)) },
            onKeepRecentTurnsChange = { onParamsChange(params.copy(keepRecentTurns = it)) }, onCompactNow = onCompactNow,
            usage = usage, capacityKnown = capacityKnown, onOpenUsage = onOpenUsage,
        )
        val retrievalFooter = stringResource(Res.string.sheet_settings_rerank_unavailable).takeIf { !isRerankAvailable }
        val enabled = listOf(
            ragOptions.enableMemory, ragOptions.enableDocs, isRerankAvailable && ragOptions.enableRerank,
            ragOptions.enableKnowledgeGraph == true,
        ).count { it }
        InfinitySettingsSection(
            title = stringResource(Res.string.session_retrieval_section), footer = retrievalFooter,
            ordinal = 2, bottomSpacing = 17.dp, trailingHeader = "$enabled / 4",
            trailingHeaderColor = MaterialTheme.colorScheme.primary,
        ) {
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
    }) {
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
            ordinal = 5, bottomSpacing = 17.dp,
        ) {
            InfinityStepperSetting(title = stringResource(Res.string.settings_ia_message_font),
                value = fontSize.toString(),
                canDecrease = fontSize > 10, canIncrease = fontSize < 18,
                onDecrease = { onFontSizeChange((fontSize - 1).coerceAtLeast(10)) },
                onIncrease = { onFontSizeChange((fontSize + 1).coerceAtMost(18)) })
            if (onOpenAgentSettings != null) {
                InfinitySettingsItem(
                    icon = Icons.Rounded.Person, title = stringResource(Res.string.settings_ia_scope_footer_link),
                    subtitle = agentName?.takeIf(String::isNotBlank), onClick = onOpenAgentSettings, showChevron = true,
                    modifier = Modifier.testTag("session_agent_settings"),
                )
            }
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
    usage: ChatViewModel.TokenIndicatorState? = null,
    capacityKnown: Boolean = usage?.capacityKnown == true,
    onOpenUsage: (() -> Unit)? = null,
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
        ordinal = 1, bottomSpacing = 17.dp,
        modifier = modifier.testTag("session_context_management"),
    ) {
        if (usage != null || onOpenUsage != null) {
            SessionContextMeter(usage, capacityKnown, thresholdPercent, onOpenUsage)
        }
        // 原地步进调节自动压缩阈值（50%–95%，步长 5%），与紧邻的保留最近轮数一致，消除弹层套弹层。
        InfinityStepperSetting(
            title = stringResource(Res.string.sheet_settings_summary_threshold),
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
        Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            InfinityButton(
                text = stringResource(when {
                    isCompressing -> Res.string.session_compaction_running
                    isGenerating -> Res.string.session_compaction_generating
                    else -> Res.string.chat_context_btn_compress
                }),
                onClick = onCompactNow, enabled = compressionUnavailableReason == null,
                variant = InfinityButtonVariant.AccentSurface, icon = Icons.Rounded.Compress,
                accentOverride = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().testTag("session_context_compact_now").semantics {
                    if (compressionUnavailableReason != null) stateDescription = compressionUnavailableReason
                },
            )
        }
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
