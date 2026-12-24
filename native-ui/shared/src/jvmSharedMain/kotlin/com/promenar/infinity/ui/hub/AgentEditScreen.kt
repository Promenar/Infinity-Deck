package com.promenar.infinity.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.local.db.entity.McpServerEntity
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.params.ReasoningEffort
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.domain.avatar.AgentAvatarCodec
import com.promenar.infinity.domain.model.AgentField
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_avatar_row_title
import com.promenar.infinity.resources.agent_delete_message_sessions
import com.promenar.infinity.resources.agent_edit_conflict_local_value
import com.promenar.infinity.resources.agent_edit_current_model
import com.promenar.infinity.resources.agent_edit_default_params
import com.promenar.infinity.resources.agent_edit_delete_btn
import com.promenar.infinity.resources.agent_edit_delete_confirm
import com.promenar.infinity.resources.agent_edit_delete_message
import com.promenar.infinity.resources.agent_edit_delete_title
import com.promenar.infinity.resources.agent_edit_error_avatar
import com.promenar.infinity.resources.agent_edit_error_delete
import com.promenar.infinity.resources.agent_edit_error_load
import com.promenar.infinity.resources.agent_edit_error_save
import com.promenar.infinity.resources.agent_edit_label_desc
import com.promenar.infinity.resources.agent_edit_label_name
import com.promenar.infinity.resources.agent_edit_notice_adopted
import com.promenar.infinity.resources.agent_edit_notice_adopted_prompt
import com.promenar.infinity.resources.agent_edit_notice_kept
import com.promenar.infinity.resources.agent_edit_notice_kept_prompt
import com.promenar.infinity.resources.agent_edit_notice_restored
import com.promenar.infinity.resources.agent_edit_placeholder_desc
import com.promenar.infinity.resources.agent_edit_placeholder_name
import com.promenar.infinity.resources.agent_edit_prompt_label
import com.promenar.infinity.resources.agent_edit_prompt_not_set
import com.promenar.infinity.resources.agent_edit_prompt_placeholder
import com.promenar.infinity.resources.agent_edit_section_basic
import com.promenar.infinity.resources.agent_edit_section_model
import com.promenar.infinity.resources.agent_edit_section_personality
import com.promenar.infinity.resources.agent_edit_title
import com.promenar.infinity.resources.agent_prompt_history_row
import com.promenar.infinity.resources.agent_prompt_history_row_count
import com.promenar.infinity.resources.agent_prompt_history_row_empty
import com.promenar.infinity.resources.common_model_picker_title
import com.promenar.infinity.resources.settings_not_set
import com.promenar.infinity.resources.settings_retrieval_agent_actions_section
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.workspace_agent_default_none
import com.promenar.infinity.ui.avatar.rememberAvatarCropLauncher
import com.promenar.infinity.ui.chat.ChatReasoningControl
import com.promenar.infinity.ui.chat.sessionModelParameterProfile
import com.promenar.infinity.ui.common.AgentAvatar
import com.promenar.infinity.ui.common.EditorMode
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySnackbar
import com.promenar.infinity.ui.common.InfinitySnackbarData
import com.promenar.infinity.ui.common.InfinityStatusKind
import com.promenar.infinity.ui.common.InfinityStatusStrip
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelPicker
import com.promenar.infinity.ui.common.SnackbarType
import com.promenar.infinity.ui.common.UnifiedPromptEditor
import com.promenar.infinity.ui.common.parseAgentColor
import com.promenar.infinity.ui.common.params.SamplingEditorActions
import com.promenar.infinity.ui.common.params.samplingParamLayout
import com.promenar.infinity.ui.common.toModelSelectionUiModel
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.rememberLastNonNull
import com.promenar.infinity.ui.workspace.WorkspacePickerSheet
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * 跨平台智能体编辑页：消费显式注入的 [AgentEditViewModel]、提供商与模型目录，
 * 并通过 [enabledUserSkills] / [skillBindingsSlot] 与 Wave 4 技能目录解耦。
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        resolvedModels.filter { resolved ->
            allModels.firstOrNull { it.id == resolved.selectionId }?.enabled == true
        }
    }
    val subagentModelItems = remember(modelItems) { modelItems.subagentCapable() }
    val currentModelDisplayName = remember(resolvedModels, selectedModel) {
        if (selectedModel.isBlank()) ""
        else resolvedModels.firstOrNull { it.selectionId == selectedModel }?.displayName ?: selectedModel
    }

    val localizedPresetName = PresetAgents.nameResource(agentId)?.let { stringResource(it) }
    val localizedPresetDescription = PresetAgents.descriptionResource(agentId)?.let { stringResource(it) }

    var showSystemPromptEditor by remember { mutableStateOf(false) }
    // 编辑器打开时的内容；编辑期间智能体改了提示词不会替换草稿，改由提示条处理。
    var promptEditorText by remember { mutableStateOf("") }
    var showPromptHistory by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showIconPicker by remember { mutableStateOf(false) }
    var showWorkspacePicker by remember { mutableStateOf(false) }
    var showDefaultParams by remember { mutableStateOf(false) }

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

    val defaultPrimary = MaterialTheme.colorScheme.primary
    val parsedColor = remember(selectedColor, defaultPrimary) { parseAgentColor(selectedColor) ?: defaultPrimary }
    val avatarSpec = remember(selectedIcon) { AgentAvatarCodec.decode(selectedIcon) }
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

    AgentPromptHistoryDialog(
        show = showPromptHistory,
        revisions = promptRevisions,
        currentPrompt = systemPrompt,
        onRestore = { viewModel.restorePromptRevision(it.id) },
        onDismiss = { showPromptHistory = false },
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

    InfinityBottomSheet(show = showDefaultParams, onDismiss = { showDefaultParams = false }) {
        AgentDefaultParamsContent(
            reasoning = reasoningControl,
            onReasoningChange = { viewModel.setReasoningEffort(it?.wireName) },
            editor = samplingEditor,
            actions = samplingActions,
            modelName = currentModelDisplayName.takeIf { selectedModel.isNotBlank() },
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

    AgentAvatarPickerSheet(
        show = showIconPicker,
        agentId = agentId,
        agentName = name,
        initialIcon = selectedIcon,
        initialColor = selectedColor,
        photoUri = avatarPath,
        onDismiss = { showIconPicker = false },
        onConfirm = { icon, color ->
            showIconPicker = false
            // 先改颜色再提交图标：setIcon 会立即持久化，并清掉照片头像。
            viewModel.setColor(color)
            viewModel.setIcon(icon)
        },
        onPickPhoto = {
            showIconPicker = false
            avatarCropLauncher.launch()
        },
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
                noticeController.show(InfinityNoticeSeverity.SUCCESS, noticeText)
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(noticeText)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        InfinitySettingsPageLayout(
            title = stringResource(Res.string.agent_edit_title),
            onBack = onNavigateBack,
        ) { contentPadding ->
            val lastSaveError = rememberLastNonNull(saveError)
            val lastConflict = rememberLastNonNull(conflict)
            val localValue = stringResource(Res.string.agent_edit_conflict_local_value)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item(key = "agent_edit_save_error") {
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
                    }

                    item(key = "agent_edit_conflict") {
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
                    }

                    // ─── 1. Hero 角色舞台：大头像 + 柔和光晕 + 实时身份预览 ───
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(108.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    parsedColor.copy(alpha = 0.35f),
                                                    parsedColor.copy(alpha = 0.10f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        ),
                                )

                                // 主头像：点击打开头像选择器，照片也从选择器里选。
                                AgentAvatar(
                                    spec = avatarSpec,
                                    color = selectedColor,
                                    seed = agentId,
                                    name = name,
                                    photoUri = avatarPath,
                                    size = 80.dp,
                                    onClick = { showIconPicker = true },
                                )

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = (-4).dp, y = (-4).dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = name.ifBlank { stringResource(Res.string.agent_edit_placeholder_name) },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (name.isNotBlank()) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                )
                            }
                        }
                    }

                    // 基本信息与外观：名称、描述与头像三行，头像的图标、生成样式、照片与颜色都在选择器里改。
                    item {
                        InfinitySettingsSection(title = stringResource(Res.string.agent_edit_section_basic)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        agentRefreshHighlight(
                                            AgentField.NAME in refreshedFields ||
                                                AgentField.DESCRIPTION in refreshedFields,
                                        ),
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                InCardInputField(
                                    label = stringResource(Res.string.agent_edit_label_name),
                                    value = name,
                                    onValueChange = viewModel::setName,
                                    placeholder = stringResource(Res.string.agent_edit_placeholder_name),
                                    singleLine = true,
                                    readOnly = PresetAgents.isTheaterAssistant(agentId),
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                )
                                InCardInputField(
                                    label = stringResource(Res.string.agent_edit_label_desc),
                                    value = description,
                                    onValueChange = viewModel::setDescription,
                                    placeholder = stringResource(Res.string.agent_edit_placeholder_desc),
                                    singleLine = false,
                                    maxLines = 3,
                                )
                            }
                            // 头像、图标与颜色合并为一个入口，行首直接展示当前头像。
                            InfinitySettingsItem(
                                title = stringResource(Res.string.agent_avatar_row_title),
                                subtitle = agentAvatarSummary(avatarSpec, hasPhoto = avatarPath != null),
                                onClick = { showIconPicker = true },
                                showChevron = true,
                                modifier = Modifier.testTag(UiTags.AGENT_EDIT_AVATAR_ROW),
                                leadingContent = {
                                    AgentAvatar(
                                        spec = avatarSpec,
                                        color = selectedColor,
                                        seed = agentId,
                                        name = name,
                                        photoUri = avatarPath,
                                        size = 24.dp,
                                    )
                                },
                            )
                        }
                    }

                    // 模型与参数：新会话沿用，会话内可再单独调整。
                    item {
                        InfinitySettingsSection(
                            title = stringResource(Res.string.agent_edit_section_model),
                        ) {
                            InfinitySettingsItem(
                                icon = Icons.Rounded.SmartToy,
                                title = stringResource(Res.string.agent_edit_current_model),
                                subtitle = currentModelDisplayName.ifBlank { stringResource(Res.string.settings_not_set) },
                                onClick = { showModelPicker = true },
                                showChevron = true,
                                modifier = Modifier
                                    .background(agentRefreshHighlight(AgentField.MODEL_ID in refreshedFields))
                                    .testTag("agent_edit_model"),
                            )
                            InfinitySettingsItem(
                                icon = Icons.Rounded.Tune,
                                title = stringResource(Res.string.agent_edit_default_params),
                                subtitle = agentDefaultParamsSummary(samplingEditor, reasoningControl),
                                onClick = { showDefaultParams = true },
                                showChevron = true,
                                modifier = Modifier.testTag("agent_edit_default_params"),
                            )
                        }
                    }

                    // 系统提示词以短状态呈现，完整内容由编辑器承载。
                    item {
                        InfinitySettingsSection(title = stringResource(Res.string.agent_edit_section_personality)) {
                            // 副标题预览提示词开头两行，完整内容在编辑器中查看。
                            InfinitySettingsItem(
                                icon = Icons.Rounded.Psychology,
                                title = stringResource(Res.string.agent_edit_prompt_label),
                                subtitle = systemPromptPreview(systemPrompt) ?: stringResource(Res.string.agent_edit_prompt_not_set),
                                subtitleMaxLines = 2, // wrap-check: allow T4-系统提示词多行预览
                                modifier = Modifier
                                    .background(agentRefreshHighlight(AgentField.SYSTEM_PROMPT in refreshedFields))
                                    .testTag("agent_edit_prompt"),
                                onClick = {
                                    promptEditorText = viewModel.beginPromptEdit()
                                    showSystemPromptEditor = true
                                },
                                showChevron = true,
                            )
                            // 智能体修改、编辑页保存与恢复都会记一版，可对比并恢复。
                            InfinitySettingsItem(
                                icon = Icons.Rounded.History,
                                title = stringResource(Res.string.agent_prompt_history_row),
                                subtitle = if (promptRevisions.isEmpty()) stringResource(Res.string.agent_prompt_history_row_empty)
                                else pluralStringResource(Res.plurals.agent_prompt_history_row_count, promptRevisions.size, promptRevisions.size),
                                onClick = { showPromptHistory = true },
                                showChevron = true,
                                modifier = Modifier.testTag("agent_edit_prompt_history"),
                            )
                        }
                    }

                    item {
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

                    item {
                        AgentSubagentModelSection(
                            policy = subagentModels,
                            available = subagentModelItems,
                            displayName = { id -> resolvedModels.firstOrNull { it.selectionId == id }?.displayName ?: id },
                            onPolicyChange = viewModel::updateSubagentModels,
                        )
                    }

                    item {
                        AgentKnowledgeMemorySection(
                            retrievalMode = retrievalConfig.retrievalMode,
                            fileAccess = retrievalConfig.knowledgeFileAccess,
                            policy = memoryPolicy,
                            onRetrievalModeChange = viewModel::setRetrievalMode,
                            onFileAccessChange = viewModel::setKnowledgeFileAccess,
                            onPolicyChange = viewModel::updateMemoryPolicy,
                        )
                    }

                    item {
                        AgentScopeSection(memoryPolicy, viewModel::updateMemoryPolicy, onNavigateToKnowledgeSettings, libraryCollections)
                    }

                    if (!PresetAgents.isUndeletable(agentId)) {
                        item {
                            InfinitySettingsSection(title = stringResource(Res.string.settings_retrieval_agent_actions_section)) {
                                InfinitySettingsItem(
                                    icon = Icons.Rounded.DeleteOutline,
                                    title = stringResource(Res.string.agent_edit_delete_btn),
                                    titleColor = MaterialTheme.colorScheme.error,
                                    onClick = {
                                        viewModel.refreshSessionCount()
                                        showDeleteConfirm = true
                                    },
                                    modifier = Modifier.testTag("agent_edit_delete"),
                                )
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

@Composable
private fun InCardInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    readOnly: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(2.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = if (readOnly) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            ).forInput(),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 系统提示词预览：去掉空行并合并多余空白，最多取 120 个字符；空白提示词返回 null。 */
internal fun systemPromptPreview(prompt: String): String? {
    val lines = prompt.lineSequence().map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
    val text = lines.joinToString(" ").takeIf { it.isNotEmpty() } ?: return null
    return if (text.length > PROMPT_PREVIEW_LENGTH) text.take(PROMPT_PREVIEW_LENGTH).trimEnd() + "…" else text
}

private const val PROMPT_PREVIEW_LENGTH = 120

/** 智能体静默刷新某字段后的短暂高亮底色。 */
@Composable
private fun agentRefreshHighlight(active: Boolean): Color {
    val target = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent
    return animateColorAsState(target, label = "agent_refresh_highlight").value
}
