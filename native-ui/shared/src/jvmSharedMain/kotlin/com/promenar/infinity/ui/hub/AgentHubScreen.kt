package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.PresetAgentDisplay
import com.promenar.infinity.resources.preset_agent_theater_badge
import com.promenar.infinity.data.model.LoopStatus
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.model.Agent
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.domain.usecase.AgentCreationType
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_edit_delete_confirm
import com.promenar.infinity.resources.agent_edit_delete_title
import com.promenar.infinity.resources.agent_edit_prompt_hint
import com.promenar.infinity.resources.agent_edit_prompt_placeholder
import com.promenar.infinity.resources.ask_card_status_queued
import com.promenar.infinity.resources.ask_card_status_waiting
import com.promenar.infinity.resources.branch_label
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_pin
import com.promenar.infinity.resources.common_cd_unpin
import com.promenar.infinity.resources.common_search_no_results
import com.promenar.infinity.resources.common_state_collapsed
import com.promenar.infinity.resources.common_state_expanded
import com.promenar.infinity.resources.hub_agent_session_count
import com.promenar.infinity.resources.hub_btn_add_agent
import com.promenar.infinity.resources.hub_cd_agent_actions
import com.promenar.infinity.resources.hub_cd_session_actions
import com.promenar.infinity.resources.hub_dialog_add_title
import com.promenar.infinity.resources.hub_dialog_label_model
import com.promenar.infinity.resources.hub_dialog_label_name
import com.promenar.infinity.resources.hub_dialog_label_prompt
import com.promenar.infinity.resources.hub_dialog_placeholder_select_model
import com.promenar.infinity.resources.hub_empty_title
import com.promenar.infinity.resources.hub_new_chat
import com.promenar.infinity.resources.hub_search_placeholder
import com.promenar.infinity.resources.hub_section_agents
import com.promenar.infinity.resources.hub_section_pinned
import com.promenar.infinity.resources.hub_section_recent
import com.promenar.infinity.resources.hub_section_sessions
import com.promenar.infinity.resources.hub_session_awaiting_approval
import com.promenar.infinity.resources.hub_session_untitled
import com.promenar.infinity.resources.hub_sessions_empty
import com.promenar.infinity.resources.nav_tab_chat
import com.promenar.infinity.resources.sessions_operation_failed
import com.promenar.infinity.resources.sessions_tag_pinned
import com.promenar.infinity.resources.shared_btn_add
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.shared_btn_edit
import com.promenar.infinity.resources.theater_studio_badge
import com.promenar.infinity.resources.ux2_agent_dialog_prompt_optional
import com.promenar.infinity.resources.ux2_agent_dialog_type
import com.promenar.infinity.resources.ux2_agent_type_agent
import com.promenar.infinity.resources.ux2_agent_type_agent_desc
import com.promenar.infinity.resources.ux2_agent_type_chat
import com.promenar.infinity.resources.ux2_agent_type_chat_desc
import com.promenar.infinity.startup.StartupIssue
import com.promenar.infinity.ui.common.AgentAvatar
import com.promenar.infinity.ui.common.EditorMode
import com.promenar.infinity.ui.common.GenerationDots
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuDivider
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.theme.isSilver
import com.promenar.infinity.ui.common.InfinityTabHeader
import com.promenar.infinity.ui.common.InfinityTabHeaderCircleAction
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelBrandIcon
import com.promenar.infinity.ui.common.ModelPicker
import com.promenar.infinity.ui.common.ModelSelectionUiModel
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.UnifiedPromptEditor
import com.promenar.infinity.ui.common.ambientGlassInfiltration
import com.promenar.infinity.ui.common.infinityContextClickable
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.infinityMenuTouch
import androidx.compose.ui.unit.IntOffset
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.motion.LocalGenerationMotion
import com.promenar.infinity.ui.common.motion.generationMotionPhase
import com.promenar.infinity.ui.common.motion.rememberGenerationMotion
import com.promenar.infinity.ui.common.rememberInfinityMenuTouch
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.startup.LinuxUnavailableBanner
import com.promenar.infinity.ui.startup.StartupIssuesBanner
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastPositive
import com.promenar.infinity.ui.workspace.DeleteSessionDialog
import com.promenar.infinity.ui.workspace.DeleteSessionFileSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// =====================================================================================
// 跨平台 Route —— 消费显式注入的 ViewModel、模型目录、生成态与平台操作回调
// =====================================================================================

@Composable
fun AgentHubScreen(
    viewModel: AgentHubViewModel,
    sessionListViewModel: SessionListViewModel,
    allModels: List<ModelInfo>,
    activeGeneration: Map<String, GenerationTaskSnapshot>,
    onNavigateToChat: (String) -> Unit,
    onNavigateToAgentEdit: (String) -> Unit,
    onOpenLinuxEnvironment: () -> Unit = {},
    /** 内屏三列：点会话改为在右侧会话列选中；为 null 时打开整页会话。 */
    threePane: HubThreePaneHost? = null,
    defaultModelId: String = "",
    startupIssues: List<StartupIssue> = emptyList(),
    linuxAffectedCount: Int = 0,
    onRemoveBranchWorktree: (suspend (String) -> Unit)? = null,
    coordinatedDeletion: Boolean = false,
    loadWorkspaceSummary: (suspend (String) -> DeleteSessionFileSummary?)? = null,
    loadWorktreeBranch: (suspend (String) -> String?)? = null,
    startupIssuesSheetSlot: (@Composable (
        onDismiss: () -> Unit,
        diagnosisAgentId: (List<StartupIssue>) -> String?,
        onOpenSession: (String) -> Unit,
    ) -> Unit)? = null,
) {
    val deleteScope = rememberCoroutineScope()
    val capabilities = LocalPlatformCapabilities.current
    LaunchedEffect(sessionListViewModel) {
        // 全量刷新会话目录，供“置顶”“最近”、各助手会话计数与展开列表使用
        sessionListViewModel.loadSessions()
    }
    val operationFailed by sessionListViewModel.operationFailed.collectAsState()
    val noticeController = LocalInfinityNoticeController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val operationFailedMessage = stringResource(Res.string.sessions_operation_failed)
    LaunchedEffect(operationFailed, noticeController) {
        if (operationFailed) {
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.ERROR, operationFailedMessage)
            } else {
                snackbarHostState.showSnackbar(operationFailedMessage)
            }
            sessionListViewModel.dismissOperationFailure()
        }
    }
    val agents by viewModel.agents.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val allSessions by sessionListViewModel.sessions.collectAsState()
    val recentRemoteUpdatedSessionIds by sessionListViewModel.recentRemoteUpdatedSessionIds.collectAsState()
    val boundStudioSessionIds by sessionListViewModel.boundStudioSessionIds.collectAsState()
    val sessionsByAgent = remember(allSessions) {
        allSessions.groupBy { it.agentId }
    }
    val displayAgents = agents.map { agent ->
        val (title, subtitle) = resolveAgentDisplay(agent)
        AgentDisplayItem(agent, title, subtitle)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    val selectedSessionId = threePane?.state?.hubSessionId
    val sessionActivity = hubSessionActivities(activeGeneration, allSessions)
    val createSession: (String, (String) -> Unit) -> Unit = { agentId, open ->
        sessionListViewModel.createSession(agentId) { sessionId -> open(sessionId) }
    }

    // 列表本身与它的弹窗：三列时放在列表列里，点会话在会话列选中。
    @Composable
    fun HubListContent(openChat: (String) -> Unit, selectedSessionId: String?, closeSessions: (Set<String>) -> Unit = {}) {
        SideEffect {
            viewModel.bindSessionCloser { ids ->
                closeSessions(ids)
                threePane?.state?.let { if (it.hubSessionId in ids) it.restoreHubStack(emptyList()) }
            }
        }
        var agentToDelete by remember { mutableStateOf<String?>(null) }
        var pendingDeleteSessionId by remember { mutableStateOf<String?>(null) }
        val finder = com.promenar.infinity.ui.common.LocalTouchQuickFind.current
        finder?.BindDirectory(openChat, onNavigateToAgentEdit)
        var searchActive by rememberSaveable { mutableStateOf(false) }
        var showStartupIssues by remember { mutableStateOf(false) }

        val state = AgentHubScreenState(
            displayAgents = displayAgents,
            searchQuery = searchQuery,
            searchActive = searchActive,
            showAddDialog = showAddDialog,
            pendingDeleteAgentId = agentToDelete,
            pendingDeleteSessionId = pendingDeleteSessionId,
            sessionsByAgent = sessionsByAgent,
            sessionActivity = sessionActivity,
            sessionGeneration = activeGeneration,
            selectedSessionId = selectedSessionId,
            recentRemoteUpdatedSessionIds = recentRemoteUpdatedSessionIds,
            boundStudioSessionIds = boundStudioSessionIds,
        )
        val actions = AgentHubScreenActions(
            onSearch = viewModel::updateSearchQuery,
            onSearchActiveChange = { active ->
                searchActive = active
                if (!active) viewModel.updateSearchQuery("")
            },
            onRequestAdd = { showAddDialog = true },
            onCancelAdd = { showAddDialog = false },
            onCreateAgent = { name, type, model, systemPrompt ->
                viewModel.createAgent(name, type, model, systemPrompt)
                showAddDialog = false
            },
            onRequestDelete = { agentToDelete = it },
            onCancelDelete = { agentToDelete = null },
            onConfirmDelete = { id ->
                viewModel.deleteAgent(id)
                agentToDelete = null
            },
            onTogglePin = viewModel::togglePin,
            onEdit = onNavigateToAgentEdit,
            onOpenChat = openChat,
            onCreateSession = { agentId -> createSession(agentId, openChat) },
            onToggleSessionPin = sessionListViewModel::pinSession,
            onRequestDeleteSession = { sessionId ->
                pendingDeleteSessionId = sessionId
            },
            onCancelDeleteSession = {
                pendingDeleteSessionId = null
            },
            onDeleteSession = { sessionId, retentionMode, removeWorktree ->
                if (!coordinatedDeletion) closeSessions(setOf(sessionId))
                pendingDeleteSessionId = null
                // 未向用户展示文件保留选项时（如桌面端或无私有空间摘要），收口为直接删除，避免回传默认归档枚举触发保护异常。
                val effectiveRetentionMode = if (loadWorkspaceSummary == null) {
                    SessionFileRetentionMode.DELETE
                } else {
                    retentionMode
                }
                if (coordinatedDeletion) {
                    sessionListViewModel.deleteSession(sessionId, effectiveRetentionMode, removeWorktree) {
                        closeSessions(setOf(sessionId))
                    }
                } else if (removeWorktree && onRemoveBranchWorktree != null) {
                    deleteScope.launch {
                        withContext(NonCancellable) {
                            onRemoveBranchWorktree(sessionId)
                        }
                        sessionListViewModel.deleteSession(sessionId, effectiveRetentionMode)
                    }
                } else {
                    sessionListViewModel.deleteSession(sessionId, effectiveRetentionMode)
                }
            },
            loadWorkspaceSummary = loadWorkspaceSummary,
            loadWorktreeBranch = loadWorktreeBranch,
        )

        val effectiveLinuxAffected = if (capabilities.supportsLocalLinuxRuntime) linuxAffectedCount else 0
        AgentHubScreenContent(
            state = state,
            actions = actions,
            snackbarHostState = snackbarHostState,
            startupBanner = {
                val shownIssueCount = rememberLastPositive(startupIssues.size)
                val shownLinuxAffected = rememberLastPositive(effectiveLinuxAffected)
                AnimatedVisibility(
                    visible = startupIssues.isNotEmpty(),
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    StartupIssuesBanner(shownIssueCount, onOpen = { showStartupIssues = true })
                }
                AnimatedVisibility(
                    visible = effectiveLinuxAffected > 0,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    LinuxUnavailableBanner(shownLinuxAffected, onOpen = onOpenLinuxEnvironment)
                }
            },
        )
        if (showStartupIssues && startupIssuesSheetSlot != null) {
            startupIssuesSheetSlot(
                { showStartupIssues = false },
                { issues ->
                    issues.firstNotNullOfOrNull { issue ->
                        allSessions.firstOrNull { it.id == issue.scope.id }?.agentId
                    } ?: displayAgents.firstOrNull()?.agent?.id
                },
                openChat,
            )
        }

        if (state.showAddDialog) {
            AddAgentDialog(
                allModels = allModels,
                defaultModelId = defaultModelId,
                onDismiss = actions.onCancelAdd,
                onConfirm = actions.onCreateAgent,
            )
        }
    }

    if (threePane != null) {
        HubThreePane(
            host = threePane,
            strip = hubStripEntries(displayAgents, sessionsByAgent, selectedSessionId),
            activity = sessionActivity,
            empty = { open ->
                HubPaneEmpty(
                    agents = displayAgents,
                    onCreateSession = { agentId -> createSession(agentId, open) },
                    onRequestAdd = { showAddDialog = true },
                )
            },
            list = { open, close -> HubListContent(open, selectedSessionId, close) },
            generation = activeGeneration,
        )
    } else {
        HubListContent(onNavigateToChat, null)
    }
}

// =====================================================================================
// AddAgentDialog —— overlay，仅消费显式模型列表与默认模型 ID
// =====================================================================================

internal data class AddAgentModelDisplay(
    val displayName: String,
    val providerName: String? = null,
    val brandModelId: String? = null,
)

private val OPAQUE_EXTRA_PROVIDER_PREFIX = Regex("^extra_[0-9a-fA-F-]{8,}$")
private val OPAQUE_EXTRA_COMPOSITE_PREFIX = Regex("^extra_[0-9a-fA-F-]{8,}[:/](.+)$")

/**
 * 将「创建新智能体」弹窗里的模型 selectionId 解析为可读展示名与提供商副标题。
 * 优先复用 [ModelSelectionUiModel]；若列表尚未加载或遇旧数据中的裸 `extra_<uuid>`，
 * 绝不向用户暴露内部 UUID。
 */
internal fun resolveAddAgentModelDisplay(
    modelId: String,
    resolvedModels: List<ModelSelectionUiModel>,
    selectedDisplayName: String? = null,
): AddAgentModelDisplay? {
    val trimmed = modelId.trim()
    if (trimmed.isEmpty()) return null
    val matched = resolvedModels.firstOrNull { it.selectionId == trimmed }
        ?: resolvedModels.firstOrNull { it.remoteModelId == trimmed }
    if (matched != null) {
        return AddAgentModelDisplay(
            displayName = matched.displayName,
            providerName = matched.providerName.takeIf { it.isNotBlank() },
            brandModelId = matched.remoteModelId.ifBlank { matched.displayName },
        )
    }
    selectedDisplayName?.trim()?.takeIf { it.isNotEmpty() && !OPAQUE_EXTRA_PROVIDER_PREFIX.matches(it) }?.let {
        return AddAgentModelDisplay(displayName = it, brandModelId = it)
    }
    OPAQUE_EXTRA_COMPOSITE_PREFIX.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { slug ->
        return AddAgentModelDisplay(displayName = slug, brandModelId = slug)
    }
    if (OPAQUE_EXTRA_PROVIDER_PREFIX.matches(trimmed)) return null
    return AddAgentModelDisplay(displayName = trimmed, brandModelId = trimmed)
}

@Composable
private fun AddAgentDialog(
    allModels: List<ModelInfo>,
    defaultModelId: String,
    onDismiss: () -> Unit,
    onConfirm: (String, AgentCreationType, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AgentCreationType.CHAT) }
    var model by remember { mutableStateOf(defaultModelId) }
    var selectedModelName by remember { mutableStateOf<String?>(null) }
    var systemPrompt by remember { mutableStateOf("") }
    var showPromptEditor by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }

    val resolver = ModelCatalogRuntime.resolver
    val resolvedModels = remember(allModels, resolver) {
        allModels.map { it.toModelSelectionUiModel(resolver) }
    }
    val modelItems = remember(allModels, resolvedModels) {
        resolvedModels.filter { resolved ->
            allModels.firstOrNull { it.id == resolved.selectionId }?.enabled == true
        }
    }
    val modelDisplay = remember(model, resolvedModels, selectedModelName) {
        resolveAddAgentModelDisplay(model, resolvedModels, selectedModelName)
    }

    UnifiedPromptEditor(
        show = showPromptEditor,
        onDismiss = { showPromptEditor = false },
        onSave = {
            systemPrompt = it
            Result.success(Unit)
        },
        title = stringResource(Res.string.hub_dialog_label_prompt),
        initialText = systemPrompt,
        placeholder = stringResource(Res.string.agent_edit_prompt_placeholder),
        mode = EditorMode.DIALOG,
    )

    ModelPicker(
        show = showModelPicker,
        onDismiss = { showModelPicker = false },
        filterTag = "chat",
        models = modelItems,
        onSelect = { modelId, modelName ->
            model = modelId
            selectedModelName = modelName
            showModelPicker = false
        },
        currentModelId = model,
    )

    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.hub_dialog_add_title),
        message = "",
        confirmText = stringResource(Res.string.shared_btn_add),
        cancelText = stringResource(Res.string.common_btn_cancel),
        onConfirm = { onConfirm(name, type, model, systemPrompt) },
        onCancel = onDismiss,
        confirmEnabled = name.isNotBlank(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityTextField(
                    textStyle = LocalTextStyle.current.forInput(),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.hub_dialog_label_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                AgentTypeSelector(type = type, onSelect = { type = it })

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showModelPicker = true },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        modelDisplay?.brandModelId?.let { brandId ->
                            ModelBrandIcon(
                                modelId = brandId,
                                modifier = Modifier.size(20.dp),
                                contentDescription = null,
                                fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.hub_dialog_label_model),
                                style = InfinityTypography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = modelDisplay?.displayName ?: stringResource(Res.string.hub_dialog_placeholder_select_model),
                                style = InfinityTypography.bodyMedium,
                                color = if (modelDisplay != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            modelDisplay?.providerName?.let { providerLabel ->
                                Text(
                                    text = providerLabel,
                                    style = InfinityTypography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showPromptEditor = true },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(Res.string.ux2_agent_dialog_prompt_optional),
                            style = InfinityTypography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = systemPrompt.ifBlank { stringResource(Res.string.agent_edit_prompt_hint) },
                            style = InfinityTypography.bodyMedium,
                            color = if (systemPrompt.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    )
}

/** 类型两段式按钮、一行说明，以及该类型写入的三项参数；类型只是一次性模板。 */
@Composable
private fun AgentTypeSelector(
    type: AgentCreationType,
    onSelect: (AgentCreationType) -> Unit,
) {
    Column(
        modifier = Modifier.testTag(UiTags.HUB_ADD_DIALOG_TYPE),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.ux2_agent_dialog_type),
            style = InfinityTypography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InfinitySegmentedControl(
            segments = listOf(
                InfinitySegment(AgentCreationType.CHAT, stringResource(Res.string.ux2_agent_type_chat), tag = UiTags.HUB_ADD_DIALOG_TYPE_CHAT),
                InfinitySegment(AgentCreationType.AGENT, stringResource(Res.string.ux2_agent_type_agent), tag = UiTags.HUB_ADD_DIALOG_TYPE_AGENT),
            ),
            selected = type,
            onSelect = onSelect,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(
                if (type == AgentCreationType.CHAT) Res.string.ux2_agent_type_chat_desc else Res.string.ux2_agent_type_agent_desc,
            ),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// =====================================================================================
// 状态提升 seam —— Content 只消费显式 state/actions，不触碰 ViewModel / ProviderManager
// =====================================================================================

internal data class AgentHubScreenState(
    val displayAgents: List<AgentDisplayItem> = emptyList(),
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val showAddDialog: Boolean = false,
    val pendingDeleteAgentId: String? = null,
    val pendingDeleteSessionId: String? = null,
    val sessionsByAgent: Map<String, List<Session>> = emptyMap(),
    /** 正在生成或等待批准的会话，列表行以此替换时间显示状态。 */
    val sessionActivity: Map<String, HubSessionActivity> = emptyMap(),
    /** 应用级生成任务快照，生成中的会话行据此按阶段播放与会话界面相同的指示动效。 */
    val sessionGeneration: Map<String, GenerationTaskSnapshot> = emptyMap(),
    /** 内屏三列时会话列正在显示的会话，列表中高亮。 */
    val selectedSessionId: String? = null,
    /** 近期经远端实时同步新增或更新的会话，用于极轻背景微光过渡。 */
    val recentRemoteUpdatedSessionIds: Set<String> = emptySet(),
    /** 已绑定为剧场视觉画室的普通会话 ID 集合。 */
    val boundStudioSessionIds: Set<String> = emptySet(),
)

internal enum class HubSessionActivity { GENERATING, QUEUED, AWAITING_APPROVAL, AWAITING_ANSWER }

/**
 * 应用级生成任务投影到会话列表：进行中标为生成中，排队、等待批准与待回答各自标出，已结束的不标。
 * 待回答以会话持久化的 [LoopStatus.WAITING_FOR_INPUT] 为准，生成任务退出后仍保留。
 */
internal fun hubSessionActivities(
    active: Map<String, GenerationTaskSnapshot>,
    sessions: List<Session> = emptyList(),
): Map<String, HubSessionActivity> {
    val waiting = sessions.filter { it.loopStatus == LoopStatus.WAITING_FOR_INPUT }
        .associate { it.id to HubSessionActivity.AWAITING_ANSWER }
    return waiting + active.mapNotNull { (sessionId, snapshot) ->
        val activity = when (snapshot.phase) {
            GenerationPhase.COMPLETED, GenerationPhase.FAILED, GenerationPhase.CANCELLED, GenerationPhase.PERSISTENCE_FAILED -> null
            GenerationPhase.WAITING_APPROVAL -> HubSessionActivity.AWAITING_APPROVAL
            GenerationPhase.WAITING_INPUT -> HubSessionActivity.AWAITING_ANSWER
            GenerationPhase.QUEUED -> HubSessionActivity.QUEUED
            else -> HubSessionActivity.GENERATING
        }
        activity?.let { sessionId to it }
    }
}

internal data class AgentHubScreenActions(
    val onSearch: (String) -> Unit = {},
    val onSearchActiveChange: (Boolean) -> Unit = {},
    val onRequestAdd: () -> Unit = {},
    val onCancelAdd: () -> Unit = {},
    val onCreateAgent: (String, AgentCreationType, String, String) -> Unit = { _, _, _, _ -> },
    val onRequestDelete: (String) -> Unit = {},
    val onCancelDelete: () -> Unit = {},
    val onConfirmDelete: (String) -> Unit = {},
    val onTogglePin: (String) -> Unit = {},
    val onEdit: (String) -> Unit = {},
    val onOpenChat: (String) -> Unit = {},
    val onCreateSession: (String) -> Unit = {},
    val onToggleSessionPin: (String) -> Unit = {},
    val onRequestDeleteSession: (String) -> Unit = {},
    val onCancelDeleteSession: () -> Unit = {},
    val onDeleteSession: (
        sessionId: String,
        retentionMode: SessionFileRetentionMode,
        removeWorktree: Boolean,
    ) -> Unit = { _, _, _ -> },
    val loadWorkspaceSummary: (suspend (String) -> DeleteSessionFileSummary?)? = null,
    val loadWorktreeBranch: (suspend (String) -> String?)? = null,
)

internal data class HubSessionEntry(val session: Session, val agentTitle: String)

/**
 * 分支紧跟在同一列表里的主会话之后，按创建先后排列，标为嵌套；主会话不在列表中（已删除、未置顶或不匹配搜索）时分支留在原位。
 */
internal fun <T> nestBranchSessions(items: List<T>, session: (T) -> Session): List<Pair<T, Boolean>> {
    val ids = items.mapTo(mutableSetOf()) { session(it).id }
    val children = items.filter { session(it).parentSessionId?.let(ids::contains) == true }
        .groupBy { session(it).parentSessionId }
        .mapValues { (_, branches) -> branches.sortedBy { session(it).createdAt } }
    return buildList {
        items.forEach { item ->
            if (session(item).parentSessionId?.let(ids::contains) == true) return@forEach
            add(item to false)
            children[session(item).id]?.forEach { add(it to true) }
        }
    }
}

internal data class HubAgentEntry(val item: AgentDisplayItem, val sessionCount: Int)

/**
 * 对话页分区：未搜索时为“置顶”“最近”“助手”，搜索时 [sessions] 为匹配的会话。
 * 只收录列表中存在的助手的会话，系统助手名下的资料会话等不会出现。
 */
internal data class HubSections(
    val pinnedSessions: List<HubSessionEntry>,
    val sessions: List<HubSessionEntry>,
    val agents: List<HubAgentEntry>,
) {
    val isEmpty: Boolean get() = pinnedSessions.isEmpty() && sessions.isEmpty() && agents.isEmpty()
}

/** 宽屏桌面提供等高查找入口，移动端继续使用原有标签页头。 */
internal typealias HubDirectoryHeader = @Composable (AgentHubScreenState, AgentHubScreenActions, @Composable () -> Unit) -> Unit
internal val LocalHubDirectoryHeader = androidx.compose.runtime.staticCompositionLocalOf<HubDirectoryHeader?> { null }

internal const val HUB_RECENT_LIMIT = 5
internal const val HUB_PINNED_LIMIT = 20
internal const val HUB_SEARCH_SESSION_LIMIT = 50

internal fun buildHubSections(
    agents: List<AgentDisplayItem>,
    sessionsByAgent: Map<String, List<Session>>,
    query: String,
): HubSections {
    val agentTitles = agents.associate { it.agent.id to it.title }
    val sessions = agents.flatMap { sessionsByAgent[it.agent.id].orEmpty() }
    fun List<Session>.entries() = map { HubSessionEntry(it, agentTitles.getValue(it.agentId)) }
    val needle = query.trim()
    if (needle.isNotEmpty()) {
        val matches = sessions
            .filter {
                it.title.contains(needle, ignoreCase = true) ||
                    it.lastMessage?.contains(needle, ignoreCase = true) == true
            }
            .sortedWith(compareByDescending<Session> { it.isPinned }.thenByDescending { it.updatedAt })
            .take(HUB_SEARCH_SESSION_LIMIT)
        return HubSections(
            pinnedSessions = emptyList(),
            sessions = matches.entries(),
            agents = filterAgentDisplays(agents, needle).map { HubAgentEntry(it, sessionsByAgent[it.agent.id]?.size ?: 0) },
        )
    }
    val (pinned, others) = sessions.sortedByDescending { it.updatedAt }.partition { it.isPinned }
    return HubSections(
        pinnedSessions = pinned.take(HUB_PINNED_LIMIT).entries(),
        sessions = others.take(HUB_RECENT_LIMIT).entries(),
        agents = agents.map { HubAgentEntry(it, sessionsByAgent[it.agent.id]?.size ?: 0) },
    )
}

/** 当天显示时刻，当年显示月/日，更早的带年份。 */
internal fun formatHubSessionTime(
    epochMillis: Long,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val time = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val pattern = when {
        time.toLocalDate() == now.toLocalDate() -> "HH:mm"
        time.year == now.year -> "M/d"
        else -> "yyyy/M/d"
    }
    return DateTimeFormatter.ofPattern(pattern, locale).format(time)
}

@Composable
internal fun AgentHubScreenContent(
    state: AgentHubScreenState,
    actions: AgentHubScreenActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    initialExpandedAgentId: String? = null,
    /** 标题栏下方的启动自检提示；没有问题时不占位。 */
    startupBanner: @Composable () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val searching = state.searchActive && state.searchQuery.isNotBlank()
    val sections = remember(state.displayAgents, state.sessionsByAgent, searching, state.searchQuery) {
        buildHubSections(state.displayAgents, state.sessionsByAgent, if (searching) state.searchQuery else "")
    }
    // 会话目录晚于助手加载：会话分组插到助手分组之前时，列表会按原首项锚定而停在中途，停在顶部附近时回到顶部。
    val sessionGroupsShown = sections.pinnedSessions.isNotEmpty() to sections.sessions.isNotEmpty()
    // 同一时间只展开一个助手，就地列出它的会话与“新建会话”。
    var expandedAgentId by rememberSaveable { mutableStateOf(initialExpandedAgentId) }
    val haptics = LocalInfinityHaptics.current
    val globalNotice = LocalInfinityNoticeController.current
    // 若外层存在全站通知宿主且有调用方仍经 snackbarHostState 发送提示，立即转发至顶栏微光胶囊避免弹出底部条。
    LaunchedEffect(globalNotice, snackbarHostState.currentSnackbarData) {
        val host = globalNotice ?: return@LaunchedEffect
        val pending = snackbarHostState.currentSnackbarData ?: return@LaunchedEffect
        host.show(InfinityNoticeSeverity.ERROR, pending.visuals.message)
        pending.dismiss()
    }
    LaunchedEffect(sessionGroupsShown) {
        if (listState.firstVisibleItemIndex <= 1) listState.animateScrollToItem(0)
    }
    val externalChrome = LocalFrostedChromeMaterial.current != null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (externalChrome) {
                    Modifier
                } else {
                    // 三栏展开态左侧会话栏在底层承接来自相邻输入浮岛的厚玻璃光效浸润；单栏无光源时零绘制。
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .ambientGlassInfiltration(cornerRadius = 0.dp)
                },
            ),
    ) {
        Scaffold(
            modifier = Modifier.testTag(UiTags.HUB_ROOT),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(Modifier.animateContentSize(InfinityMotion.contentSizeSpec())) {
                    val desktopHeader = LocalHubDirectoryHeader.current
                    val create: @Composable () -> Unit = {
                        HubNewChatAction(
                            agents = state.displayAgents,
                            onCreateSession = actions.onCreateSession,
                            onRequestAdd = actions.onRequestAdd,
                        )
                    }
                    if (desktopHeader != null) {
                        desktopHeader(state, actions, create)
                    } else {
                        InfinityTabHeader(
                            title = stringResource(Res.string.nav_tab_chat),
                            searchActive = state.searchActive,
                            query = state.searchQuery,
                            onQueryChange = actions.onSearch,
                            onSearchActiveChange = actions.onSearchActiveChange.takeIf {
                                state.displayAgents.isNotEmpty()
                            },
                            searchPlaceholder = stringResource(Res.string.hub_search_placeholder),
                            searchFieldTag = UiTags.HUB_SEARCH,
                        ) { create() }
                    }
                    startupBanner()
                }
            },
        ) { paddingValues ->
            if (state.pendingDeleteAgentId != null) {
                InfinityConfirmDialog(
                    title = stringResource(Res.string.agent_edit_delete_title),
                    message = agentDeleteMessage(state.sessionsByAgent[state.pendingDeleteAgentId].orEmpty().size),
                    confirmText = stringResource(Res.string.agent_edit_delete_confirm),
                    onConfirm = {
                        state.pendingDeleteAgentId.let(actions.onConfirmDelete)
                    },
                    onCancel = actions.onCancelDelete,
                    onDismissRequest = actions.onCancelDelete,
                    isDestructive = true,
                )
            }
            state.pendingDeleteSessionId?.let { sessionId ->
                DeleteSessionDialog(
                    sessionId = sessionId,
                    loadSummary = actions.loadWorkspaceSummary,
                    onConfirm = { retentionMode, removeWorktree -> actions.onDeleteSession(sessionId, retentionMode, removeWorktree) },
                    loadWorktreeBranch = actions.loadWorktreeBranch,
                    onCancel = actions.onCancelDeleteSession,
                )
            }

            // 无助手、搜索无结果与列表之间交叉淡入。
            AnimatedContent(
                targetState = when {
                    state.displayAgents.isEmpty() -> 0
                    searching && sections.isEmpty -> 1
                    else -> 2
                },
                transitionSpec = { InfinityMotion.fadeThrough() },
                label = "hub_content_phase",
            ) { phase ->
                when (phase) {
                    0 -> EmptyAgentState(
                        onCreateAgent = actions.onRequestAdd,
                        modifier = Modifier.padding(paddingValues),
                    )

                    1 -> HubSearchEmptyState(modifier = Modifier.padding(paddingValues))

                    else -> ProvideGroupedPress {
                        val animationsEnabled = rememberAnimationsEnabled()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(UiTags.HUB_AGENT_LIST),
                            contentPadding = PaddingValues(
                                top = paddingValues.calculateTopPadding() + InfinitySpacing.Small,
                                bottom = paddingValues.calculateBottomPadding() + InfinitySpacing.XLarge,
                            ),
                        ) {
                            if (sections.pinnedSessions.isNotEmpty()) {
                                item(key = "pinned") {
                                    HubSessionSection(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                                            placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                                            fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                                        ),
                                        title = stringResource(Res.string.hub_section_pinned),
                                        entries = sections.pinnedSessions,
                                        pinned = true,
                                        activity = state.sessionActivity,
                                        generation = state.sessionGeneration,
                                        selectedSessionId = state.selectedSessionId,
                                        recentRemoteUpdatedSessionIds = state.recentRemoteUpdatedSessionIds,
                                        boundStudioSessionIds = state.boundStudioSessionIds,
                                        actions = actions,
                                    )
                                }
                            }
                            if (sections.sessions.isNotEmpty()) {
                                item(key = "sessions") {
                                    HubSessionSection(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                                            placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                                            fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                                        ),
                                        title = stringResource(if (searching) Res.string.hub_section_sessions else Res.string.hub_section_recent),
                                        entries = sections.sessions,
                                        activity = state.sessionActivity,
                                        generation = state.sessionGeneration,
                                        selectedSessionId = state.selectedSessionId,
                                        recentRemoteUpdatedSessionIds = state.recentRemoteUpdatedSessionIds,
                                        boundStudioSessionIds = state.boundStudioSessionIds,
                                        actions = actions,
                                    )
                                }
                            }
                            if (sections.agents.isNotEmpty() || !searching) {
                                item(key = "agents") {
                                    HubDirectoryGroup(
                                        count = sections.agents.size,
                                        agents = true,
                                        title = stringResource(Res.string.hub_section_agents),
                                        headerStartPadding = InfinitySpacing.ScreenHorizontal,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else null,
                                            placementSpec = if (animationsEnabled) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold) else null,
                                            fadeOutSpec = if (animationsEnabled) tween(InfinityMotion.DurationShort) else null,
                                        ),
                                    ) {
                                        sections.agents.forEach { entry ->
                                            val agentId = entry.item.agent.id
                                            key(agentId) {
                                                val expanded = expandedAgentId == agentId
                                                HubAgentRow(
                                                    entry = entry,
                                                    expanded = expanded,
                                                    onToggleExpand = {
                                                        // 展开与收起分别使用开/关两档轻振，与开关控件的触感一致。
                                                        haptics.toggle(!expanded)
                                                        expandedAgentId = if (expanded) null else agentId
                                                    },
                                                    onTogglePin = { actions.onTogglePin(agentId) },
                                                    onEdit = { actions.onEdit(agentId) },
                                                    onDelete = { actions.onRequestDelete(agentId) },
                                                )
                                                AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                                                    HubAgentSessions(
                                                        sessions = state.sessionsByAgent[agentId].orEmpty(),
                                                        activity = state.sessionActivity,
                                                        generation = state.sessionGeneration,
                                                        selectedSessionId = state.selectedSessionId,
                                                        recentRemoteUpdatedSessionIds = state.recentRemoteUpdatedSessionIds,
                                                        boundStudioSessionIds = state.boundStudioSessionIds,
                                                        actions = actions,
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
            }
        }
    }
}

@Composable
private fun HubSessionSection(
    pinned: Boolean = false,
    title: String,
    entries: List<HubSessionEntry>,
    activity: Map<String, HubSessionActivity>,
    actions: AgentHubScreenActions,
    modifier: Modifier = Modifier,
    generation: Map<String, GenerationTaskSnapshot> = emptyMap(),
    selectedSessionId: String? = null,
    recentRemoteUpdatedSessionIds: Set<String> = emptySet(),
    boundStudioSessionIds: Set<String> = emptySet(),
) {
    val animationsEnabled = rememberAnimationsEnabled()
    HubDirectoryGroup(
        count = entries.size,
        pinned = pinned,
        title = title,
        headerStartPadding = InfinitySpacing.ScreenHorizontal,
        modifier = modifier,
    ) {
        // 置顶、删除或新会话进入时，分组高度平滑变化而不是整块跳动。
        Column(
            if (animationsEnabled) {
                Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
            } else {
                Modifier
            },
        ) {
            val nestedEntries = remember(entries) { nestBranchSessions(entries) { it.session } }
            nestedEntries.forEach { (entry, nested) ->
                val sessionId = entry.session.id
                key(sessionId) {
                    HubSessionRow(
                        session = entry.session,
                        nested = nested,
                        subtitle = entry.agentTitle,
                        activity = activity[sessionId],
                        generation = generation[sessionId],
                        selected = sessionId == selectedSessionId,
                        remoteUpdated = sessionId in recentRemoteUpdatedSessionIds,
                        isTheaterStudio = sessionId in boundStudioSessionIds,
                        onOpen = { actions.onOpenChat(sessionId) },
                        onTogglePin = { actions.onToggleSessionPin(sessionId) },
                        onRequestDelete = { actions.onRequestDeleteSession(sessionId) },
                    )
                }
            }
        }
    }
}

/** 页头“新对话”：选择助手后直接新建会话；还没有助手时转为添加助手。 */
@Composable
private fun HubNewChatAction(
    agents: List<AgentDisplayItem>,
    onCreateSession: (String) -> Unit,
    onRequestAdd: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val actionLabel = stringResource(Res.string.hub_new_chat)
    Box {
        InfinityTabHeaderCircleAction(
            icon = Icons.Rounded.Add,
            contentDescription = actionLabel,
            onClick = { if (agents.isEmpty()) onRequestAdd() else expanded = true },
            modifier = Modifier.testTag(UiTags.HUB_NEW_CHAT),
        )
        HubNewChatMenu(
            expanded = expanded,
            onDismiss = { expanded = false },
            agents = agents,
            onCreateSession = onCreateSession,
            onRequestAdd = onRequestAdd,
        )
    }
}

/** “新对话”的助手选择菜单：选择助手后直接新建会话，末项添加助手。页头与内屏会话列的新建入口共用。 */
@Composable
internal fun HubNewChatMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    agents: List<AgentDisplayItem>,
    onCreateSession: (String) -> Unit,
    onRequestAdd: () -> Unit,
) {
    InfinityDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        minWidth = 200.dp,
    ) {
        Text(
            text = stringResource(Res.string.hub_new_chat),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = InfinitySpacing.Medium, vertical = InfinitySpacing.Small),
        )
        agents.forEach { item ->
            InfinityMenuItem(
                leadingIcon = {
                    AgentAvatar(
                        icon = item.agent.icon,
                        color = item.agent.color,
                        seed = item.agent.id,
                        name = item.title,
                        photoUri = item.agent.avatarPath,
                        size = 28.dp,
                    )
                },
                text = {
                    Text(
                        text = item.title,
                        style = InfinityTypography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = {
                    onDismiss()
                    onCreateSession(item.agent.id)
                },
                modifier = Modifier.testTag(UiTags.hubNewChatAgent(item.agent.id)),
            )
        }
        InfinityMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            text = { Text(stringResource(Res.string.hub_btn_add_agent), style = InfinityTypography.labelLarge) },
            onClick = {
                onDismiss()
                onRequestAdd()
            },
            modifier = Modifier.testTag(UiTags.HUB_ADD_AGENT),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionDirectoryLine(
    selected: Boolean,
    activity: HubSessionActivity?,
    title: String,
    subtitle: String?,
    horizontalPadding: Dp,
    modifier: Modifier,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: @Composable () -> Unit,
) {
    if (MaterialTheme.isSilver) {
        SilverSessionLine(title, subtitle, horizontalPadding, modifier, leadingContent, trailingContent, selected, activity)
        return
    }
    if (com.promenar.infinity.ui.chat.LocalInspectorLayout.current == null) {
        InfinitySettingsRowLayout(
            title = title, subtitle = subtitle, singleLineTitle = true, horizontalPadding = horizontalPadding,
            modifier = modifier, leadingContent = leadingContent, trailingContent = trailingContent,
        )
        return
    }
    // 只收紧桌面会话目录。保留助手、分支、同步状态、右键菜单和长标题横滑。
    Row(
        modifier.fillMaxWidth().heightIn(min = if (subtitle == null) 38.dp else 49.dp)
            .padding(horizontal = minOf(horizontalPadding, 12.dp), vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        leadingContent?.invoke()
        Column(Modifier.weight(1f)) {
            HubRowText(title, MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp),
                MaterialTheme.colorScheme.onSurface, Modifier.fillMaxWidth())
            if (subtitle != null) HubRowText(subtitle, MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                MaterialTheme.colorScheme.onSurfaceVariant, Modifier.fillMaxWidth())
        }
        trailingContent()
    }
}

@Composable
private fun HubSessionRow(
    session: Session,
    subtitle: String?,
    activity: HubSessionActivity?,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    /** 该会话的生成任务；生成中的指示按它的阶段、重试与出字量变化。 */
    generation: GenerationTaskSnapshot? = null,
    selected: Boolean = false,
    remoteUpdated: Boolean = false,
    isTheaterStudio: Boolean = false,
    tag: String = UiTags.hubSession(session.id),
    /** 分支排在主会话之下时缩进。 */
    nested: Boolean = false,
    rowShape: Shape = RectangleShape,
    horizontalPadding: Dp = InfinitySpacing.RowHorizontal,
) {
    val isBranch = session.parentSessionId != null
    val branchState = stringResource(Res.string.branch_label)
    var menuExpanded by remember { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val pinLabel = stringResource(if (session.isPinned) Res.string.common_cd_unpin else Res.string.common_cd_pin)
    val deleteLabel = stringResource(Res.string.shared_btn_delete)
    val pinnedState = stringResource(Res.string.sessions_tag_pinned)
    val activityState = activity?.let { stringResource(hubSessionActivityLabel(it)) }
    val time = remember(session.updatedAt) {
        formatHubSessionTime(session.updatedAt, System.currentTimeMillis())
    }
    val chrome = LocalFrostedChromeMaterial.current
    val animationsEnabled = rememberAnimationsEnabled()
    val remoteTintColor by animateColorAsState(
        targetValue = if (remoteUpdated && !selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
        } else {
            androidx.compose.ui.graphics.Color.Transparent
        },
        animationSpec = if (animationsEnabled) tween(InfinityMotion.DurationMedium) else snap(),
        label = "hub_session_remote_sync_tint",
    )
    Box {
        SessionDirectoryLine(
            selected = selected,
            activity = activity,
            title = session.title.ifBlank { stringResource(Res.string.hub_session_untitled) },
            subtitle = subtitle,
            // 会话行固定单行：长标题横滑查看，不折成两行撑高列表。
            horizontalPadding = horizontalPadding,
            modifier = Modifier
                .testTag(tag)
                .then(if (rowShape != RectangleShape) Modifier.clip(rowShape) else Modifier)
                // 内屏三列：会话列正在显示的会话与设置目录的选中项同样高亮；远端同步命中时叠极轻主色淡层（0px 高度变化）。
                .then(
                    when {
                        selected && !MaterialTheme.isSilver -> Modifier.background(chrome?.innerCard ?: MaterialTheme.colorScheme.secondaryContainer)
                        selected -> Modifier
                        remoteTintColor.alpha > 0f -> Modifier.background(remoteTintColor)
                        else -> Modifier
                    },
                )
                .semantics {
                    if (selected) this.selected = true
                    listOfNotNull(branchState.takeIf { isBranch }, pinnedState.takeIf { session.isPinned }, activityState)
                        .takeIf { it.isNotEmpty() }?.let { stateDescription = it.joinToString("，") }
                    customActions = listOf(
                        CustomAccessibilityAction(pinLabel) { onTogglePin(); true },
                        CustomAccessibilityAction(deleteLabel) { onRequestDelete(); true },
                    )
                }
                .infinityMenuHost(menuExpanded)
                .infinityMenuTouch(menuTouch)
                .infinityContextClickable(
                    onClick = onOpen,
                    onLongClick = { menuExpanded = true },
                    onLongClickLabel = stringResource(Res.string.hub_cd_session_actions),
                    touch = menuTouch,
                ),
            leadingContent = if (!isBranch) null else {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (nested) Spacer(Modifier.width(InfinitySpacing.Medium))
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isTheaterStudio) {
                        val badgeAccent = MaterialTheme.colorScheme.primary
                        val darkTheme = MaterialTheme.infinityDomainColors.isDark
                        Surface(
                            shape = InfinityShapeTokens.XSmall,
                            color = badgeAccent.copy(alpha = if (darkTheme) 0.16f else 0.10f),
                            border = BorderStroke(0.5.dp, badgeAccent.copy(alpha = if (darkTheme) 0.30f else 0.24f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = badgeAccent,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = stringResource(Res.string.theater_studio_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Spacer(Modifier.width(InfinitySpacing.Small))
                    }
                    if (session.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(InfinitySpacing.XSmall))
                    }
                    // 生成中以生成指示、等待批准以文字替换时间，回到首页一眼看出哪个会话还在跑。
                    Crossfade(targetState = activity, label = "hub_session_activity") { current ->
                        when (current) {
                            HubSessionActivity.GENERATING -> HubGenerationIndicator(
                                generation = generation,
                                modifier = Modifier.testTag(UiTags.hubSessionGenerating(tag)),
                            )
                            HubSessionActivity.AWAITING_APPROVAL -> Text(
                                text = stringResource(Res.string.hub_session_awaiting_approval),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                softWrap = false,
                            )
                            // 待回答与提问卡同用琥珀色；排队用中性色，表示尚未开始。
                            HubSessionActivity.AWAITING_ANSWER -> Text(
                                text = stringResource(Res.string.ask_card_status_waiting),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.infinityDomainColors.warning,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag(UiTags.hubSessionAwaitingAnswer(tag)),
                            )
                            HubSessionActivity.QUEUED -> Text(
                                text = stringResource(Res.string.ask_card_status_queued),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                            null -> Text(
                                text = time,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            },
        )
        InfinityDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            offset = DpOffset(InfinitySpacing.RowHorizontal, 0.dp),
            touch = menuTouch,
        ) {
            HubPinMenuItem(isPinned = session.isPinned) {
                menuExpanded = false
                onTogglePin()
            }
            InfinityMenuDivider()
            HubDeleteMenuItem {
                menuExpanded = false
                onRequestDelete()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HubAgentRow(
    entry: HubAgentEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val agent = entry.item.agent
    var menuExpanded by remember { mutableStateOf(false) }
    val menuTouch = rememberInfinityMenuTouch()
    val pinLabel = stringResource(if (agent.isPinned) Res.string.common_cd_unpin else Res.string.common_cd_pin)
    val editLabel = stringResource(Res.string.shared_btn_edit)
    val deleteLabel = stringResource(Res.string.shared_btn_delete)
    val rowState = listOfNotNull(
        stringResource(Res.string.sessions_tag_pinned).takeIf { agent.isPinned },
        stringResource(if (expanded) Res.string.common_state_expanded else Res.string.common_state_collapsed),
    ).joinToString(", ")
    val undeletable = PresetAgents.isUndeletable(agent.id)
    val isBuiltInTheaterAssistant = PresetAgents.isTheaterAssistant(agent.id)
    Box {
        HubRowLayout(
            modifier = Modifier
                .testTag(UiTags.hubAgentCard(agent.id))
                .semantics {
                    stateDescription = rowState
                    customActions = buildList {
                        add(CustomAccessibilityAction(pinLabel) { onTogglePin(); true })
                        add(CustomAccessibilityAction(editLabel) { onEdit(); true })
                        if (!undeletable) add(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                    }
                }
                .infinityMenuHost(menuExpanded)
                .infinityMenuTouch(menuTouch)
                .infinityContextClickable(
                    onClick = onToggleExpand,
                    onLongClick = { menuExpanded = true },
                    onLongClickLabel = stringResource(Res.string.hub_cd_agent_actions),
                    touch = menuTouch,
                ),
            leading = {
                Box(
                    modifier = if (agent.avatarPath != null) {
                        Modifier.testTag(UiTags.hubAgentCustomAvatar(agent.id))
                    } else {
                        Modifier
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    HubPortrait {
                        AgentAvatar(
                            icon = agent.icon,
                            color = agent.color,
                            seed = agent.id,
                            name = entry.item.title,
                            photoUri = agent.avatarPath,
                            size = 40.dp,
                        )
                    }
                }
            },
            title = entry.item.title,
            // 会话数放在副标题开头，右侧只留展开箭头，长名称与大字号下标题不被挤压。
            subtitle = listOf(
                pluralStringResource(Res.plurals.hub_agent_session_count, entry.sessionCount, entry.sessionCount),
                entry.item.subtitle,
            ).filter { it.isNotBlank() }.joinToString(" · "), // wrap-check: allow 含可能很长的智能体说明，单行渐隐横滑
            pinned = agent.isPinned,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isBuiltInTheaterAssistant) {
                        val badgeAccent = MaterialTheme.colorScheme.primary
                        Surface(
                            shape = InfinityShapeTokens.XSmall,
                            color = badgeAccent.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = stringResource(Res.string.preset_agent_theater_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (expanded) 180f else 0f),
                    )
                }
            },
        )
        InfinityDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            offset = DpOffset(InfinitySpacing.RowHorizontal, 0.dp),
            touch = menuTouch,
        ) {
            HubPinMenuItem(isPinned = agent.isPinned, modifier = Modifier.testTag(UiTags.HUB_AGENT_MENU_PIN)) {
                menuExpanded = false
                onTogglePin()
            }
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                },
                text = { Text(editLabel, style = InfinityTypography.labelLarge) },
                onClick = {
                    menuExpanded = false
                    onEdit()
                },
                modifier = Modifier.testTag(UiTags.HUB_AGENT_MENU_EDIT),
            )
            if (!undeletable) {
                InfinityMenuDivider()
                HubDeleteMenuItem(modifier = Modifier.testTag(UiTags.HUB_AGENT_MENU_DELETE)) {
                    menuExpanded = false
                    onDelete()
                }
            }
        }
    }
}

/**
 * 会话行的生成指示：与会话界面同一套动效，按该会话自己的生成阶段、重试倒计时与出字量驱动，
 * 首字前、流式、工具执行与重试各有节奏。
 */
@Composable
private fun HubGenerationIndicator(generation: GenerationTaskSnapshot?, modifier: Modifier = Modifier) {
    val dots = @Composable { GenerationDots(dotSize = 5.dp, gap = 4.dp, lift = 3.dp, modifier = modifier) }
    // 没有任务快照（静态预览）时沿用环境动效。
    if (generation == null) return dots()
    val motion = rememberGenerationMotion(
        phase = generationMotionPhase(generation.phase, awaitingUser = false),
        retry = generation.retry,
        outputTokens = generation.generatedChars * 0.6f,
    )
    CompositionLocalProvider(LocalGenerationMotion provides motion, content = dots)
}

/** 助手展开区：该助手的全部会话（长按置顶/删除）；新建会话统一走页头“新建会话”菜单。 */
@Composable
private fun HubAgentSessions(
    sessions: List<Session>,
    activity: Map<String, HubSessionActivity>,
    actions: AgentHubScreenActions,
    generation: Map<String, GenerationTaskSnapshot> = emptyMap(),
    selectedSessionId: String? = null,
    recentRemoteUpdatedSessionIds: Set<String> = emptySet(),
    boundStudioSessionIds: Set<String> = emptySet(),
) {
    val guideColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val animationsEnabled = rememberAnimationsEnabled()
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (animationsEnabled) {
                    Modifier.animateContentSize(tween(InfinityMotion.DurationMedium, easing = InfinityMotion.EmphasizedDecelerate))
                } else {
                    Modifier
                },
            ),
    ) {
        if (sessions.isEmpty()) {
            Text(
                text = stringResource(Res.string.hub_sessions_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = InfinitySpacing.RowHorizontal + 28.dp,
                    end = InfinitySpacing.RowHorizontal,
                    top = InfinitySpacing.Small,
                    bottom = InfinitySpacing.Small,
                ),
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val lineX = (InfinitySpacing.RowHorizontal + 20.dp).toPx()
                        val topInset = 4.dp.toPx()
                        val bottomInset = 10.dp.toPx()
                        if (size.height > topInset + bottomInset) {
                            drawLine(
                                color = guideColor,
                                start = Offset(lineX, topInset),
                                end = Offset(lineX, size.height - bottomInset),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    .padding(start = 46.dp, end = 8.dp, bottom = 6.dp),
            ) {
                val nestedSessions = remember(sessions) { nestBranchSessions(sessions) { it } }
                nestedSessions.forEach { (session, nested) ->
                    HubSessionRow(
                        session = session,
                        nested = nested,
                        subtitle = null,
                        activity = activity[session.id],
                        generation = generation[session.id],
                        selected = session.id == selectedSessionId,
                        remoteUpdated = session.id in recentRemoteUpdatedSessionIds,
                        isTheaterStudio = session.id in boundStudioSessionIds,
                        rowShape = RoundedCornerShape(10.dp),
                        horizontalPadding = 12.dp,
                        onOpen = { actions.onOpenChat(session.id) },
                        onTogglePin = { actions.onToggleSessionPin(session.id) },
                        onRequestDelete = { actions.onRequestDeleteSession(session.id) },
                        tag = UiTags.hubAgentSession(session.id),
                    )
                }
            }
        }
    }
}

/** 带头像的列表行：几何与设置行一致，头像位放大到 40dp；标题与副标题始终严格单行渐隐横滑。 */
@Composable
private fun HubRowLayout(
    modifier: Modifier,
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    pinned: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val typography = MaterialTheme.typography
    val minHeight = with(LocalDensity.current) {
        maxOf(
            InfinitySpacing.RowTwoLineHeight,
            InfinitySpacing.Small * 2 +
                typography.bodyLarge.lineHeight.toDp() +
                InfinitySpacing.RowTwoLineGap +
                typography.bodySmall.lineHeight.toDp(),
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(InfinitySpacing.Medium))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(InfinitySpacing.XSmall))
                }
                HubRowText(title, typography.bodyLarge, titleColor, Modifier.weight(1f))
            }
            if (subtitle != null) {
                Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
                HubRowText(subtitle, typography.bodySmall, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.fillMaxWidth())
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(InfinitySpacing.Medium))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                content = trailing,
            )
        }
    }
}

/** 列表行单行文本：放不下时横向滑动并渐隐，保证各行在不同字号下严格等高。 */
@Composable
internal fun HubRowText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    InfinityScrollingLine(modifier) {
        Text(text = text, style = style, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun HubPinMenuItem(isPinned: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    InfinityMenuItem(
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        text = {
            Text(
                stringResource(if (isPinned) Res.string.common_cd_unpin else Res.string.common_cd_pin),
                style = InfinityTypography.labelLarge,
            )
        },
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun HubDeleteMenuItem(modifier: Modifier = Modifier, onClick: () -> Unit) {
    InfinityMenuItem(
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
        },
        text = {
            Text(
                stringResource(Res.string.shared_btn_delete),
                style = InfinityTypography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
        },
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun HubSearchEmptyState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(Res.string.common_search_no_results),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// =====================================================================================
// Empty State —— 使用 Material Icon，不使用 emoji
// =====================================================================================

@Composable
private fun EmptyAgentState(
    onCreateAgent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(UiTags.HUB_EMPTY_STATE),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SmartToy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(Res.string.hub_empty_title),
                style = InfinityTypography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(24.dp))
            InfinityButton(
                text = stringResource(Res.string.hub_btn_add_agent),
                onClick = onCreateAgent,
                variant = InfinityButtonVariant.AccentSurface,
                icon = Icons.Rounded.Add,
                modifier = Modifier.testTag(UiTags.HUB_EMPTY_ADD_AGENT),
            )
        }
    }
}

// =====================================================================================
// 辅助函数
// =====================================================================================

/**
 * 显示叠加层解析：预置未定制 → 当前 Locale 资源；已定制/非预置 → DB 原文。
 * 实时求值，跟随语言切换重组，不写 DB。
 */
@Composable
private fun resolveAgentDisplay(agent: Agent): Pair<String, String> {
    val name = PresetAgentDisplay.nameResource(agent)?.let { stringResource(it) } ?: agent.name
    val description = PresetAgentDisplay.descriptionResource(agent)?.let { stringResource(it) } ?: agent.description
    return name to description
}

internal data class AgentDisplayItem(val agent: Agent, val title: String, val subtitle: String)

internal fun filterAgentDisplays(items: List<AgentDisplayItem>, query: String): List<AgentDisplayItem> =
    if (query.isBlank()) items else items.filter {
        it.title.contains(query, ignoreCase = true) ||
            it.subtitle.contains(query, ignoreCase = true)
    }
