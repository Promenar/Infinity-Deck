package com.promenar.infinity.ui.hub

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.domain.model.AgentField
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_avatar_row_title
import com.promenar.infinity.resources.agent_delete_message_sessions
import com.promenar.infinity.resources.agent_edit_conflict_local_value
import com.promenar.infinity.resources.agent_edit_default_params
import com.promenar.infinity.resources.agent_edit_delete_confirm
import com.promenar.infinity.resources.agent_edit_delete_message
import com.promenar.infinity.resources.agent_edit_delete_title
import com.promenar.infinity.resources.agent_edit_error_avatar
import com.promenar.infinity.resources.agent_edit_error_delete
import com.promenar.infinity.resources.agent_edit_error_load
import com.promenar.infinity.resources.agent_edit_error_save
import com.promenar.infinity.resources.agent_edit_notice_adopted
import com.promenar.infinity.resources.agent_edit_notice_adopted_prompt
import com.promenar.infinity.resources.agent_edit_notice_kept
import com.promenar.infinity.resources.agent_edit_notice_kept_prompt
import com.promenar.infinity.resources.agent_edit_notice_restored
import com.promenar.infinity.resources.agent_edit_prompt_label
import com.promenar.infinity.resources.agent_edit_prompt_placeholder
import com.promenar.infinity.resources.agent_edit_section_new_session
import com.promenar.infinity.resources.agent_edit_title
import com.promenar.infinity.resources.common_model_picker_title
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.spectrum_agent_memory
import com.promenar.infinity.resources.subagent_model_section
import com.promenar.infinity.resources.workspace_agent_default_none
import com.promenar.infinity.resources.workspace_missing_name
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.chat.ChatReasoningControl
import com.promenar.infinity.ui.chat.sessionModelParameterProfile
import com.promenar.infinity.ui.common.EditorMode
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelPicker
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.UnifiedPromptEditor
import com.promenar.infinity.ui.common.params.SamplingEditorActions
import com.promenar.infinity.ui.common.params.samplingParamLayout
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.rememberLastNonNull
import com.promenar.infinity.ui.workspace.WorkspacePickerSheet
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 跨平台智能体编辑页：消费显式注入的 [AgentEditViewModel]、提供商与模型目录，
 * 并通过 [enabledUserSkills] / [skillBindingsSlot] 与 Wave 4 技能目录解耦。
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun AgentEditScreen(
    agentId: String,
    viewModel: AgentEditViewModel,
    providers: List<ProviderListItem>,
    allModels: List<ModelInfo>,
    onNavigateBack: () -> Unit,
    onNavigateToSkills: () -> Unit = {},
    onNavigateToKnowledgeSettings: () -> Unit = {},
    libraryCollections: List<KgCollectionSummary> = emptyList(),
    mcpConnectionRevision: Any? = null,
    isMcpServerAllowed: (McpServerEntity) -> Boolean = { server ->
        server.enabled && server.type.equals("http", ignoreCase = true)
    },
    enabledUserSkills: Int? = null,
    skillBindingsSlot: (@Composable () -> Unit)? = null,
) {
    val name by viewModel.name.collectAsState()
    val description by viewModel.description.collectAsState()
    val systemPrompt by viewModel.systemPrompt.collectAsState()
    val selectedColor by viewModel.selectedColor.collectAsState()
    val selectedIcon by viewModel.selectedIcon.collectAsState()
    val selectedModel by viewModel.selectedModel.collectAsState()
    val saveError by viewModel.saveError.collectAsState()
    val avatarPath by viewModel.avatarPath.collectAsState()
    val defaultWorkspaceId by viewModel.defaultWorkspaceId.collectAsState()
    val defaultWorkspace by viewModel.defaultWorkspace.collectAsState()
    val memoryPolicy by viewModel.memoryPolicy.collectAsState()
    val subagentModels by viewModel.subagentModels.collectAsState()
    val agentSampling by viewModel.sampling.collectAsState()
    val agentReasoningEffort by viewModel.reasoningEffort.collectAsState()
    val baseSchemeId by viewModel.baseSchemeId.collectAsState()
    val parameterSchemes by viewModel.parameterSchemes.collectAsState()
    val executionMode by viewModel.executionMode.collectAsState()
    val toolsEnabledByDefault by viewModel.toolsEnabledByDefault.collectAsState()
    val retrievalConfig by viewModel.retrievalConfig.collectAsState()
    val mcpServerIds by viewModel.mcpServerIds.collectAsState()
    val mcpServers by viewModel.mcpServers.collectAsState()
    val sessionCount by viewModel.sessionCount.collectAsState()
    val conflict by viewModel.conflict.collectAsState()
    val promptConflict by viewModel.promptConflict.collectAsState()
    val refreshedFields by viewModel.refreshedFields.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val promptRevisions by viewModel.promptRevisions.collectAsState()

    val mcpRows = remember(mcpServers, mcpServerIds, mcpConnectionRevision, isMcpServerAllowed) {
        agentMcpRows(mcpServers, mcpServerIds, isMcpServerAllowed)
    }

    val resolver = ModelCatalogRuntime.resolver
    val resolvedModels = remember(allModels, resolver) {
        allModels.map { it.toModelSelectionUiModel(resolver) }
    }
    val modelItems = remember(allModels, resolvedModels) {
        val enabledIds = allModels.filter { it.enabled }.mapTo(hashSetOf()) { it.id }
        resolvedModels.filter { it.selectionId in enabledIds }
    }
    val subagentModelItems = remember(modelItems) { modelItems.subagentCapable() }
    val currentModel = remember(resolvedModels, selectedModel) { resolvedModels.agentProfileModel(selectedModel) }
    val modelDisplay = remember(resolvedModels, selectedModel) { resolveAddAgentModelDisplay(selectedModel, resolvedModels) }
    val currentModelDisplayName = modelDisplay?.displayName.orEmpty()

    val localizedPresetName = PresetAgents.nameResource(agentId)?.let { stringResource(it) }
    val localizedPresetDescription = PresetAgents.descriptionResource(agentId)?.let { stringResource(it) }

    var showSystemPromptEditor by remember { mutableStateOf(false) }
    // 编辑器打开时的内容；编辑期间智能体改了提示词不会替换草稿，改由提示条处理。
    var promptEditorText by remember { mutableStateOf("") }
    var page by rememberSaveable(agentId) { mutableStateOf(AgentPage.Profile) }
    var revisionId by rememberSaveable(agentId) { mutableStateOf<String?>(null) }
    val profileScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var saving by remember(agentId) { mutableStateOf(false) }
    val back = { page = AgentPage.Profile }
    BackHandler(enabled = page != AgentPage.Profile, onBack = back)
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showWorkspacePicker by remember { mutableStateOf(false) }

    val modelProfile = remember(selectedModel, providers, allModels) {
        sessionModelParameterProfile(selectedModel, providers, allModels)
    }
    val reasoningControl = modelProfile?.reasoning?.let {
        ChatReasoningControl(it, ReasoningEffort.fromWireName(agentReasoningEffort))
    }
    val samplingEditor = agentSamplingEditorState(
        sampling = agentSampling,
        baseSchemeId = baseSchemeId,
        layout = samplingParamLayout(modelProfile, reasoningControl?.stored),
        schemes = parameterSchemes,
    )
    val samplingActions = remember(viewModel, samplingEditor) {
        SamplingEditorActions(
            onApplyModelDefault = viewModel::applyModelDefaultSampling,
            onApplyScheme = viewModel::applyParameterScheme,
            onParamChange = viewModel::setSamplingParam,
            onSaveScheme = { schemeName -> viewModel.saveParameterScheme(schemeName, samplingEditor.savableValues) },
            onOverwriteScheme = { scheme -> viewModel.overwriteParameterScheme(scheme, samplingEditor.savableValues) },
            onRenameScheme = viewModel::renameParameterScheme,
            onDeleteScheme = viewModel::deleteParameterScheme,
        )
    }

    val avatarCropLauncher = rememberAvatarCropLauncher(
        onCropped = viewModel::importAvatar,
        onFailure = viewModel::reportAvatarImportFailure,
    )

    LaunchedEffect(agentId) {
        viewModel.loadAgent(agentId, localizedPresetName, localizedPresetDescription)
    }

    UnifiedPromptEditor(
        show = showSystemPromptEditor,
        onDismiss = {
            showSystemPromptEditor = false
            viewModel.endPromptEdit()
        },
        onSave = viewModel::saveSystemPrompt,
        title = stringResource(Res.string.agent_edit_prompt_label),
        initialText = promptEditorText,
        placeholder = stringResource(Res.string.agent_edit_prompt_placeholder),
        mode = EditorMode.DIALOG,
        banner = { handle ->
            AgentPromptConflictBanner(
                conflict = promptConflict,
                notice = notice,
                handle = handle,
                onAdopt = viewModel::adoptRemotePrompt,
                onKeep = viewModel::keepMyPrompt,
                onNoticeShown = viewModel::consumeNotice,
            )
        },
    )

    AgentPromptRevisionSheet(
        revision = promptRevisions.firstOrNull { it.id == revisionId },
        currentPrompt = systemPrompt,
        isCurrent = revisionId != null && revisionId == currentRevisionId(promptRevisions, systemPrompt),
        onRestore = { revision ->
            revisionId = null
            viewModel.restorePromptRevision(revision.id)
        },
        onDismiss = { revisionId = null },
    )

    if (showDeleteConfirm) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.agent_edit_delete_title),
            message = agentDeleteMessage(sessionCount),
            confirmText = stringResource(Res.string.agent_edit_delete_confirm),
            onConfirm = {
                viewModel.deleteAgent(agentId) {
                    showDeleteConfirm = false
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            onDismissRequest = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }

    if (showModelPicker) {
        ModelPicker(
            show = true,
            title = stringResource(Res.string.common_model_picker_title),
            filterTag = "chat",
            currentModelId = selectedModel,
            models = modelItems,
            onDismiss = { showModelPicker = false },
            onSelect = { id, _ ->
                viewModel.setModel(id)
                showModelPicker = false
            },
        )
    }

    WorkspacePickerSheet(
        show = showWorkspacePicker,
        onDismiss = { showWorkspacePicker = false },
        currentWorkspaceId = defaultWorkspaceId,
        onPicked = { picked ->
            showWorkspacePicker = false
            viewModel.setDefaultWorkspace(picked.id)
        },
        onPickPrivate = {
            showWorkspacePicker = false
            viewModel.setDefaultWorkspace(null)
        },
        privateTitle = stringResource(Res.string.workspace_agent_default_none),
    )

    val noticeController = LocalInfinityNoticeController.current
    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarIsError by remember { mutableStateOf(false) }
    val noticeText = when (notice) {
        AgentEditNotice.ADOPTED_REMOTE_PROMPT -> stringResource(Res.string.agent_edit_notice_adopted_prompt)
        AgentEditNotice.KEPT_MY_PROMPT -> stringResource(Res.string.agent_edit_notice_kept_prompt)
        AgentEditNotice.ADOPTED_REMOTE -> stringResource(Res.string.agent_edit_notice_adopted)
        AgentEditNotice.KEPT_MINE -> stringResource(Res.string.agent_edit_notice_kept)
        AgentEditNotice.RESTORED -> stringResource(Res.string.agent_edit_notice_restored)
        null -> null
    }
    LaunchedEffect(notice, showSystemPromptEditor, noticeText, noticeController) {
        if (!showSystemPromptEditor && notice != null && noticeText != null) {
            snackbarIsError = false
            viewModel.consumeNotice()
            if (noticeController != null) {
                noticeController.show(InfinityNoticeSeverity.SUCCESS, noticeText, source = InfinityNoticeSource.AGENT)
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(noticeText)
            }
        }
    }

    val lastSaveError = rememberLastNonNull(saveError)
    val lastConflict = rememberLastNonNull(conflict)
    val localValue = stringResource(Res.string.agent_edit_conflict_local_value)
    LaunchedEffect(conflict, saveError, page) {
        if (page == AgentPage.Profile && (conflict != null || saveError != null)) profileScroll.animateScrollTo(0)
    }
    Box(Modifier.fillMaxSize()) {
        InfinitySettingsPageLayout(
            title = stringResource(Res.string.agent_edit_title),
            showTopBar = false, horizontalContentPadding = 0.dp, maxContentWidth = Dp.Unspecified,
        ) { contentPadding ->
            AnimatedContent(
                targetState = page, modifier = Modifier.fillMaxSize().padding(contentPadding),
                transitionSpec = { InfinityMotion.sharedAxisX(targetState != AgentPage.Profile) },
                label = "智能体设置",
            ) { current ->
                when (current) {
                    AgentPage.Profile -> AgentProfileContent(
                        state = AgentProfileState(
                            name = name, model = currentModel, description = description, prompt = systemPrompt,
                            historyCount = promptRevisions.size, seed = agentId, icon = selectedIcon,
                            color = selectedColor, photo = avatarPath, modelFallback = modelDisplay,
                            parameters = agentDefaultParamsSummary(samplingEditor, reasoningControl),
                            workspace = defaultWorkspace?.displayName ?: stringResource(
                                if (defaultWorkspaceId == null) Res.string.workspace_agent_default_none else Res.string.workspace_missing_name,
                            ),
                            tools = toolsEnabledByDefault || PresetAgents.isAgentModeLocked(agentId),
                            perTask = subagentModels.allowPerTaskModel, fixedModel = subagentModels.defaultModelId != null,
                            allowedCollections = memoryPolicy.allowedCollectionIds?.size,
                            readOnlyName = PresetAgents.isTheaterAssistant(agentId),
                            canDelete = !PresetAgents.isUndeletable(agentId), canSave = !saving && conflict == null,
                            refreshed = refreshedFields,
                        ),
                        actions = AgentProfileActions(
                            onName = viewModel::setName, onDescription = viewModel::setDescription,
                            onModel = { showModelPicker = true },
                            onBack = onNavigateBack,
                            onSave = {
                                if (!saving) {
                                    saving = true
                                    scope.launch {
                                        try {
                                            if (viewModel.saveProfile(agentId)) onNavigateBack()
                                        } finally {
                                            saving = false
                                        }
                                    }
                                }
                            },
                            onPage = { page = it },
                            onExpandPrompt = {
                                promptEditorText = viewModel.beginPromptEdit()
                                showSystemPromptEditor = true
                            },
                            onDelete = {
                                viewModel.refreshSessionCount()
                                showDeleteConfirm = true
                            },
                        ),
                        scroll = profileScroll,
                        banner = {
                            AnimatedVisibility(
                                visible = saveError != null,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                lastSaveError?.let { error ->
                                    InfinityStatusStrip(
                                        kind = InfinityStatusKind.Error,
                                        message = stringResource(
                                            when (error) {
                                                AgentEditErrorCode.NOT_FOUND -> Res.string.agent_edit_error_load
                                                AgentEditErrorCode.LOAD_FAILED -> Res.string.agent_edit_error_load
                                                AgentEditErrorCode.SAVE_FAILED -> Res.string.agent_edit_error_save
                                                AgentEditErrorCode.DELETE_FAILED -> Res.string.agent_edit_error_delete
                                                AgentEditErrorCode.AVATAR_IMPORT_FAILED -> Res.string.agent_edit_error_avatar
                                            },
                                        ),
                                        action = {
                                            InfinityStripActionButton(
                                                text = stringResource(Res.string.shared_btn_retry),
                                                onClick = viewModel::retryLastFailure,
                                                emphasized = true,
                                                icon = Icons.Rounded.Refresh,
                                            )
                                        },
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = conflict != null,
                                enter = InfinityMotion.expandIn,
                                exit = InfinityMotion.shrinkOut,
                            ) {
                                lastConflict?.let { current ->
                                    AgentFieldConflictBanner(
                                        conflict = current,
                                        local = { field ->
                                            when (field) {
                                                AgentField.NAME -> name
                                                AgentField.DESCRIPTION -> description
                                                else -> localValue
                                            }
                                        },
                                        onAdopt = viewModel::adoptRemoteConflict,
                                        onKeep = viewModel::keepMineConflict,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                        },
                    )
                    AgentPage.History -> AgentPromptHistoryContent(
                        revisions = promptRevisions, currentPrompt = systemPrompt, onBack = back,
                        onSelect = { revisionId = it.id },
                    )
                    else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val title = when (current) {
                            AgentPage.Avatar -> stringResource(Res.string.agent_avatar_row_title)
                            AgentPage.Params -> currentModelDisplayName.ifBlank { stringResource(Res.string.agent_edit_default_params) }
                            AgentPage.Defaults -> stringResource(Res.string.agent_edit_section_new_session)
                            AgentPage.Delegation -> stringResource(Res.string.subagent_model_section)
                            AgentPage.Memory -> stringResource(Res.string.spectrum_agent_memory)
                            else -> error("智能体设置子页类型不匹配")
                        }
                        AgentProfileHeader(title, onBack = back)
                        BoxWithConstraints(Modifier.widthIn(max = 740.dp).fillMaxWidth().weight(1f)) {
                            val body = Modifier.fillMaxSize().padding(horizontal = agentProfileEdge(maxWidth), vertical = 14.dp)
                            when (current) {
                                AgentPage.Avatar -> AgentAvatarPickerContent(
                                    agentId = agentId, agentName = name, initialIcon = selectedIcon,
                                    initialColor = selectedColor, photoUri = avatarPath, onDismiss = back,
                                    onConfirm = { icon, color ->
                                        // 图标会立即保存并清除照片，先写入颜色。
                                        viewModel.setColor(color)
                                        viewModel.setIcon(icon)
                                        back()
                                    },
                                    onPickPhoto = {
                                        back()
                                        avatarCropLauncher.launch()
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp).testTag(UiTags.AGENT_AVATAR_PICKER),
                                )
                                AgentPage.Params -> AgentDefaultParamsContent(
                                    reasoning = reasoningControl,
                                    onReasoningChange = { viewModel.setReasoningEffort(it?.wireName) },
                                    editor = samplingEditor, actions = samplingActions,
                                    modelName = currentModelDisplayName.takeIf { it.isNotBlank() },
                                    modifier = body,
                                )
                                AgentPage.Defaults -> Column(body.verticalScroll(rememberScrollState())) {
                                    AgentNewSessionDefaultsSection(
                                        executionMode = executionMode,
                                        workspaceId = defaultWorkspaceId,
                                        workspace = defaultWorkspace,
                                        enabledUserSkills = enabledUserSkills,
                                        mcpRows = mcpRows,
                                        toolsEnabledByDefault = toolsEnabledByDefault,
                                        onToolsEnabledByDefaultChange = viewModel::setToolsEnabledByDefault,
                                        onExecutionModeChange = viewModel::setExecutionMode,
                                        onChooseWorkspace = { showWorkspacePicker = true },
                                        onOpenSkills = onNavigateToSkills,
                                        onMcpToggle = viewModel::setMcpServerEnabled,
                                        skillBindingsSlot = skillBindingsSlot,
                                        toolsToggleLocked = PresetAgents.isAgentModeLocked(agentId),
                                    )
                                }
                                AgentPage.Delegation -> Column(body.verticalScroll(rememberScrollState())) {
                                    AgentSubagentModelSection(
                                        policy = subagentModels,
                                        available = subagentModelItems,
                                        displayName = { id -> resolvedModels.firstOrNull { it.selectionId == id }?.displayName ?: id },
                                        onPolicyChange = viewModel::updateSubagentModels,
                                    )
                                }
                                AgentPage.Memory -> Column(body.verticalScroll(rememberScrollState())) {
                                    AgentKnowledgeMemorySection(
                                        retrievalMode = retrievalConfig.retrievalMode,
                                        fileAccess = retrievalConfig.knowledgeFileAccess,
                                        policy = memoryPolicy,
                                        onRetrievalModeChange = viewModel::setRetrievalMode,
                                        onFileAccessChange = viewModel::setKnowledgeFileAccess,
                                        onPolicyChange = viewModel::updateMemoryPolicy,
                                    )
                                    AgentScopeSection(memoryPolicy, viewModel::updateMemoryPolicy, onNavigateToKnowledgeSettings, libraryCollections)
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
        if (noticeController == null) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Large),
            ) { data ->
                InfinitySnackbar(
                    InfinitySnackbarData(
                        message = data.visuals.message,
                        type = if (snackbarIsError) SnackbarType.ERROR else SnackbarType.SUCCESS,
                    ),
                )
            }
        }
    }
}

/** 删除确认写明将先关闭的会话数；没有会话时只提示无法撤销。首页删除共用此文案。 */
@Composable
internal fun agentDeleteMessage(sessionCount: Int): String =
    if (sessionCount > 0) pluralStringResource(Res.plurals.agent_delete_message_sessions, sessionCount, sessionCount)
    else stringResource(Res.string.agent_edit_delete_message)

/** 系统提示词预览：去掉空行并合并多余空白，最多取 120 个字符；空白提示词返回 null。 */
internal fun systemPromptPreview(prompt: String): String? {
    val lines = prompt.lineSequence().map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
    val text = lines.joinToString(" ").takeIf { it.isNotEmpty() } ?: return null
    return if (text.length > PROMPT_PREVIEW_LENGTH) text.take(PROMPT_PREVIEW_LENGTH).trimEnd() + "…" else text
}

private const val PROMPT_PREVIEW_LENGTH = 120

/** 智能体静默刷新某字段后的短暂高亮底色。 */
@Composable
internal fun agentRefreshHighlight(active: Boolean): Color {
    val target = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent
    return animateColorAsState(target, label = "agent_refresh_highlight").value
}
