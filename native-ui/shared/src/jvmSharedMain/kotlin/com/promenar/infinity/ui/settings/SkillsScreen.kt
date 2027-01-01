package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.SettingsObjectLayout
import com.promenar.infinity.ui.common.LocalSettingsObjectId
import com.promenar.infinity.ui.common.settingsObjectMark
import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.remote.mcp.McpEndpointPolicy
import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.SkillScope
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_skills_conflict_message
import com.promenar.infinity.resources.agent_skills_conflict_title
import com.promenar.infinity.resources.agent_skills_create
import com.promenar.infinity.resources.agent_skills_empty
import com.promenar.infinity.resources.agent_skills_files_count
import com.promenar.infinity.resources.agent_skills_import_failed
import com.promenar.infinity.resources.agent_skills_replace
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_cd_config
import com.promenar.infinity.resources.desktop_mcp_fill_chrome_preset
import com.promenar.infinity.resources.desktop_mcp_stdio_command_help
import com.promenar.infinity.resources.desktop_mcp_stdio_command_label
import com.promenar.infinity.resources.desktop_mcp_transport_http
import com.promenar.infinity.resources.desktop_mcp_transport_stdio
import com.promenar.infinity.resources.mcp_bearer_required
import com.promenar.infinity.resources.mcp_bearer_token
import com.promenar.infinity.resources.mcp_bearer_token_storage
import com.promenar.infinity.resources.mcp_config_save_failed
import com.promenar.infinity.resources.mcp_config_saving
import com.promenar.infinity.resources.mcp_invalid_endpoint
import com.promenar.infinity.resources.permanent_delete_skill_message
import com.promenar.infinity.resources.search_api_key
import com.promenar.infinity.resources.search_api_key_optional
import com.promenar.infinity.resources.search_count_label
import com.promenar.infinity.resources.search_depth_advanced
import com.promenar.infinity.resources.search_depth_basic
import com.promenar.infinity.resources.search_depth_label
import com.promenar.infinity.resources.search_engine_duckduckgo
import com.promenar.infinity.resources.search_engine_keenable
import com.promenar.infinity.resources.search_engine_searxng
import com.promenar.infinity.resources.search_engine_select
import com.promenar.infinity.resources.search_engine_tavily
import com.promenar.infinity.resources.search_instance_url
import com.promenar.infinity.resources.search_keenable_keyless_hint
import com.promenar.infinity.resources.search_sheet_web_title
import com.promenar.infinity.resources.settings_batch1_search_options
import com.promenar.infinity.resources.settings_batch1_search_results
import com.promenar.infinity.resources.settings_consent_reset
import com.promenar.infinity.resources.settings_execution_budget
import com.promenar.infinity.resources.settings_ia_builtin_tools_title
import com.promenar.infinity.resources.settings_ia_domain_any
import com.promenar.infinity.resources.settings_ia_domain_count
import com.promenar.infinity.resources.settings_ia_domain_dialog_hint
import com.promenar.infinity.resources.settings_ia_domain_exclude
import com.promenar.infinity.resources.settings_ia_domain_footer
import com.promenar.infinity.resources.settings_ia_domain_include
import com.promenar.infinity.resources.settings_ia_domain_none
import com.promenar.infinity.resources.settings_ia_domain_section
import com.promenar.infinity.resources.settings_ia_knowledge_search_desc
import com.promenar.infinity.resources.settings_ia_knowledge_search_title
import com.promenar.infinity.resources.settings_ia_mcp_title
import com.promenar.infinity.resources.settings_ia_skills_section
import com.promenar.infinity.resources.settings_ia_skills_title
import com.promenar.infinity.resources.shared_btn_close
import com.promenar.infinity.resources.shared_btn_delete
import com.promenar.infinity.resources.shared_btn_save
import com.promenar.infinity.resources.skills_add_mcp
import com.promenar.infinity.resources.skills_group_always_on
import com.promenar.infinity.resources.skills_group_batch_failed
import com.promenar.infinity.resources.skills_group_builtin
import com.promenar.infinity.resources.skills_group_enabled_count
import com.promenar.infinity.resources.skills_group_user
import com.promenar.infinity.resources.skills_loop_limit
import com.promenar.infinity.resources.skills_loop_limit_desc
import com.promenar.infinity.resources.skills_mcp_add_btn
import com.promenar.infinity.resources.skills_mcp_name_placeholder
import com.promenar.infinity.resources.skills_mcp_url_placeholder
import com.promenar.infinity.resources.skills_runtime_acknowledge
import com.promenar.infinity.resources.skills_runtime_delete_title
import com.promenar.infinity.resources.skills_runtime_detail_files
import com.promenar.infinity.resources.skills_runtime_detail_path
import com.promenar.infinity.resources.skills_runtime_detail_status
import com.promenar.infinity.resources.skills_runtime_document_unavailable
import com.promenar.infinity.resources.skills_runtime_edit
import com.promenar.infinity.resources.skills_runtime_error
import com.promenar.infinity.resources.skills_runtime_instructions_header
import com.promenar.infinity.resources.skills_runtime_status_broken
import com.promenar.infinity.resources.skills_runtime_status_broken_short
import com.promenar.infinity.resources.skills_runtime_status_disabled
import com.promenar.infinity.resources.skills_runtime_status_enabled
import com.promenar.infinity.resources.skills_runtime_status_explicit_only
import com.promenar.infinity.resources.skills_runtime_status_modified
import com.promenar.infinity.resources.skills_runtime_status_pending
import com.promenar.infinity.resources.skills_runtime_toggle_cd
import com.promenar.infinity.resources.skills_runtime_trust
import com.promenar.infinity.resources.skills_runtime_trust_message
import com.promenar.infinity.resources.skills_runtime_trust_title
import com.promenar.infinity.resources.skills_runtime_user_footer
import com.promenar.infinity.resources.tools_skill_import_row
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonGroup
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityModalSheet
import com.promenar.infinity.ui.common.InfinityNumericSetting
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySequenceBody
import com.promenar.infinity.ui.common.InfinitySequenceHeader
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityStepperSetting
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.InfinityValueRow
import com.promenar.infinity.ui.common.LocalCompactSequence
import com.promenar.infinity.ui.common.LocalSettingsSectionAnchor
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SecretKeyboardOptions
import com.promenar.infinity.ui.common.SecretTextInput
import com.promenar.infinity.ui.common.cleartextUrlHelp
import com.promenar.infinity.ui.common.excludeFromAutofill
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.sequenceRailWidth
import com.promenar.infinity.ui.skills.SkillCatalogActions
import com.promenar.infinity.ui.skills.SkillCatalogViewModel
import com.promenar.infinity.ui.skills.store.SkillStoreEntryRow
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forInput
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 技能编辑器的输入；name 为 null 表示新建。 */
private data class AgentSkillEditorState(
    val name: String?,
    val description: String,
    val body: String,
    val allowedTools: List<String>,
)

/** “智能体运行”下的四个页面，共用技能与工具的视图模型与面板。 */
enum class AgentRuntimeSection { Budget, BuiltinTools, SkillPacks, Mcp }

/** 平台技能包导入触发器：Android 走 SAF OpenDocument，Desktop 经 LocalPlatformUiActions.pickFiles。 */
@Composable
internal expect fun rememberPlatformSkillImporter(viewModel: AgentSkillsViewModel): () -> Unit

/** 跨平台智能体运行与技能中心页面宿主（预算 / 内置工具 / 技能包 / MCP 四分区复用）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillsScreenHost(
    section: AgentRuntimeSection,
    onNavigateBack: () -> Unit,
    agentSkillsViewModel: AgentSkillsViewModel? = null,
    skillCatalogViewModel: SkillCatalogViewModel? = null,
    searchConfigViewModel: SearchConfigViewModel? = null,
    storeUpdateCount: Int = 0,
    onOpenStore: (() -> Unit)? = null,
    budgetState: SkillsSettingsVisualState = SkillsSettingsVisualState(
        loopLimit = 10,
        tokenLimit = 0,
        repeatLimit = 5,
    ),
    onLoopLimitChange: (Int) -> Unit = {},
    onTokenLimitChange: (Int) -> Unit = {},
    onRepeatLimitChange: (Int) -> Unit = {},
    onRetryLimitChange: (Int) -> Unit = {},
    onResetConsent: () -> Unit = {},
    builtinTools: List<BuiltinToolEntry> = emptyList(),
    onToggleTool: (String) -> Unit = {},
    mcpServers: List<McpServerEntry> = emptyList(),
    mcpConfigError: McpServerConfigError? = null,
    onClearMcpConfigError: () -> Unit = {},
    onToggleMcpServer: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteMcpServer: (String) -> Unit = {},
    onSyncMcpServer: (String) -> Unit = {},
    onAddMcpServer: (name: String, url: String, type: String, bearer: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _, onDone -> onDone(false) },
) {
    // 仅在“技能包”分区才绑定通用工作区并订阅技能目录，避免预算/内置工具/MCP 页面误触发磁盘扫描。
    val activeAgentSkillsVm = if (section == AgentRuntimeSection.SkillPacks) agentSkillsViewModel else null
    val activeSkillCatalogVm = if (section == AgentRuntimeSection.SkillPacks) skillCatalogViewModel else null
    val skillGroups = if (activeAgentSkillsVm != null) {
        LaunchedEffect(activeAgentSkillsVm) { activeAgentSkillsVm.bindWorkspace(null) }
        activeAgentSkillsVm.groups.collectAsState().value
    } else {
        emptyList()
    }
    var agentSkillEditor by remember { mutableStateOf<AgentSkillEditorState?>(null) }
    var openedSkillId by remember { mutableStateOf<String?>(null) }
    var pendingTrustSkill by remember { mutableStateOf<DiscoveredSkill?>(null) }
    val agentSkillScope = rememberCoroutineScope()
    // 单项操作仍由技能目录视图模型执行；结束后（含失败）重扫分组，列表始终显示磁盘上的真实状态。
    val refreshSkillGroupsAfter: (Job) -> Unit = { job ->
        if (activeAgentSkillsVm != null) {
            agentSkillScope.launch {
                job.join()
                activeAgentSkillsVm.refreshGroups()
            }
        }
    }
    val importSkill: () -> Unit = if (activeAgentSkillsVm != null) {
        rememberPlatformSkillImporter(activeAgentSkillsVm)
    } else {
        {}
    }

    val notices = LocalInfinityNoticeController.current
    val resetMessage = stringResource(Res.string.settings_consent_reset)

    var showAddMcp by remember { mutableStateOf(false) }
    var showSearchConfig by remember { mutableStateOf(false) }
    var expandedServerId by remember { mutableStateOf<String?>(null) }

    val skillActions = remember(activeAgentSkillsVm, activeSkillCatalogVm) {
        if (activeAgentSkillsVm != null && activeSkillCatalogVm != null) {
            SkillCatalogActions(
                onToggle = { skill, enabled -> refreshSkillGroupsAfter(activeSkillCatalogVm.setEnabled(skill, enabled)) },
                onTrust = { skill -> refreshSkillGroupsAfter(activeSkillCatalogVm.trust(skill)) },
                onAcknowledge = { skill -> refreshSkillGroupsAfter(activeSkillCatalogVm.acknowledgeModified(skill)) },
                onDelete = { skill -> refreshSkillGroupsAfter(activeSkillCatalogVm.delete(skill)) },
                loadDocument = activeSkillCatalogVm::loadDocument,
                onEdit = { skill ->
                    agentSkillScope.launch {
                        val document = activeAgentSkillsVm.loadDocument(skill.name) ?: return@launch
                        agentSkillEditor = AgentSkillEditorState(
                            name = skill.name,
                            description = document.metadata.description,
                            body = document.body,
                            allowedTools = document.metadata.allowedTools,
                        )
                    }
                },
            )
        } else {
            null
        }
    }

    val desktop = LocalPlatformCapabilities.current.isDesktop
    val entries = remember(skillGroups) { skillGroups.flatMap { it.skills } }
    val openedSkill = entries.firstOrNull { it.id == openedSkillId }
    val selectedSkill = openedSkill ?: entries.firstOrNull()
    val selectedServer = mcpServers.firstOrNull { it.id == expandedServerId } ?: mcpServers.firstOrNull()
    LaunchedEffect(openedSkillId, openedSkill) {
        if (openedSkill == null) openedSkillId = null
    }
    val directory: @Composable (Boolean) -> Unit = { wide ->
        val selected = if (section == AgentRuntimeSection.Mcp) selectedServer?.id else selectedSkill?.id
        CompositionLocalProvider(LocalSettingsObjectId provides selected.takeIf { wide }) {
            InfinitySettingsPageLayout(
                title = stringResource(
                    when (section) {
                        AgentRuntimeSection.Budget -> Res.string.settings_execution_budget
                        AgentRuntimeSection.BuiltinTools -> Res.string.settings_ia_builtin_tools_title
                        AgentRuntimeSection.SkillPacks -> Res.string.settings_ia_skills_title
                        AgentRuntimeSection.Mcp -> Res.string.settings_ia_mcp_title
                    },
                ),
                onBack = onNavigateBack,
            ) { contentPadding ->
                Box(Modifier.fillMaxSize()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val layoutDirection = LocalLayoutDirection.current
                        val density = LocalDensity.current
                        val anchor = LocalSettingsSectionAnchor.current
                        val bodyWidth = (
                            maxWidth -
                                contentPadding.calculateStartPadding(layoutDirection) -
                                contentPadding.calculateEndPadding(layoutDirection)
                            ).coerceAtLeast(0.dp)
                        val rail = sequenceRailWidth(bodyWidth, density.fontScale, desktopDetail = anchor != null)
                        val compactSeq = bodyWidth - rail < 440.dp * density.fontScale.coerceAtLeast(1f)

                        val groupedTools = remember(section, builtinTools) {
                            if (section == AgentRuntimeSection.BuiltinTools) {
                                builtinTools.groupedByToolCategory().toMap()
                            } else {
                                emptyMap()
                            }
                        }
                        val toolCategories = remember(section, groupedTools) {
                            if (section == AgentRuntimeSection.BuiltinTools) {
                                BuiltinToolCategory.entries.filter { it in groupedTools || it == BuiltinToolCategory.FILES }
                            } else {
                                emptyList()
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = contentPadding,
                        ) {
                            when (section) {
                                AgentRuntimeSection.Budget -> item(key = "budget", contentType = "budget") {
                                    AgentRuntimeSettingsCard(
                                        state = budgetState,
                                        actions = SkillsSettingsVisualActions(
                                            onLoopLimitChange = onLoopLimitChange,
                                            onTokenLimitChange = onTokenLimitChange,
                                            onRepeatLimitChange = onRepeatLimitChange,
                                            onRetryLimitChange = onRetryLimitChange,
                                            onResetConsent = {
                                                onResetConsent()
                                                notices?.show(InfinityNoticeSeverity.SUCCESS, resetMessage, source = InfinityNoticeSource.SKILLS)
                                            },
                                        ),
                                    )
                                }
                                AgentRuntimeSection.BuiltinTools -> {
                                    // 窄屏按条目逐项虚拟化，宽屏保留侧栏同时按分类懒加载，彻底消除一次性组合全部 50+ 工具行。
                                    if (rail == 0.dp) {
                                        toolCategories.forEachIndexed { catIndex, category ->
                                            val catTools = groupedTools[category].orEmpty()
                                            item(
                                                key = "tool-cat-header:${category.name}",
                                                contentType = "section_header",
                                            ) {
                                                InfinitySequenceHeader(
                                                    ordinal = catIndex + 1,
                                                    title = stringResource(category.titleResource),
                                                )
                                            }
                                            items(
                                                items = catTools,
                                                key = { "tool:${it.id}" },
                                                contentType = { "builtin_tool" },
                                            ) { tool ->
                                                CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                                    InfinitySequenceBody {
                                                        // 统一 64dp 等高，与原分组保持像素一致。
                                                        ProvideUniformRowHeight(twoLine = true) {
                                                            LazyBuiltinToolRow(
                                                                tool = tool,
                                                                onToggle = { onToggleTool(tool.id) },
                                                                onConfig = if (tool.id == "web_search") ({ showSearchConfig = true }) else null,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (category == BuiltinToolCategory.FILES) {
                                                item(
                                                    key = "tool:knowledge_search",
                                                    contentType = "builtin_tool_info",
                                                ) {
                                                    CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                                        InfinitySequenceBody {
                                                            ProvideUniformRowHeight(twoLine = true) {
                                                                LazyKnowledgeSearchInfoRow()
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            item(
                                                key = "tool-cat-gap:${category.name}",
                                                contentType = "section_gap",
                                            ) {
                                                Spacer(Modifier.height(InfinitySpacing.SequenceGap))
                                            }
                                        }
                                    } else {
                                        toolCategories.forEachIndexed { catIndex, category ->
                                            item(
                                                key = "tool-cat:${category.name}",
                                                contentType = "tool_category_section",
                                            ) {
                                                InfinitySettingsSection(
                                                    title = stringResource(category.titleResource),
                                                    ordinal = catIndex + 1,
                                                ) {
                                                    ProvideUniformRowHeight(twoLine = true) {
                                                        groupedTools[category].orEmpty().forEach { tool ->
                                                            LazyBuiltinToolRow(
                                                                tool = tool,
                                                                onToggle = { onToggleTool(tool.id) },
                                                                onConfig = if (tool.id == "web_search") ({ showSearchConfig = true }) else null,
                                                            )
                                                        }
                                                        if (category == BuiltinToolCategory.FILES) LazyKnowledgeSearchInfoRow()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                AgentRuntimeSection.SkillPacks -> if (activeAgentSkillsVm != null && skillActions != null) {
                                    val totalSkills = skillGroups.sumOf { it.skills.size }
                                    if (rail == 0.dp || totalSkills > 16) {
                                        val builtinGroup = skillGroups.firstOrNull {
                                            it.scope == SkillScope.BUILTIN && it.skills.isNotEmpty()
                                        }
                                        val userGroup = skillGroups.firstOrNull { it.scope == SkillScope.USER }
                                        val userSkills = userGroup?.skills.orEmpty()
                                        val firstScopeOrdinal = if (onOpenStore != null) 2 else 1

                                        if (onOpenStore != null) {
                                            item(key = "skills-store", contentType = "skills_store") {
                                                InfinitySettingsSection(
                                                    title = stringResource(Res.string.settings_ia_skills_section),
                                                    ordinal = 1,
                                                ) {
                                                    SkillStoreEntryRow(updateCount = storeUpdateCount, onOpen = onOpenStore)
                                                }
                                            }
                                        }
                                        if (builtinGroup != null) {
                                            item(key = "skills-builtin-header", contentType = "section_header") {
                                                InfinitySequenceHeader(
                                                    ordinal = firstScopeOrdinal,
                                                    title = stringResource(Res.string.skills_group_builtin),
                                                )
                                            }
                                            items(
                                                items = builtinGroup.skills,
                                                key = { "skill:${it.id}" },
                                                contentType = { "skill_row" },
                                            ) { skill ->
                                                CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                                    InfinitySequenceBody {
                                                        ProvideUniformRowHeight(twoLine = true) {
                                                            LazySkillRow(
                                                                skill = skill,
                                                                onOpen = { openedSkillId = skill.id },
                                                                onToggle = { skillActions.onToggle(skill, it) },
                                                                onTrust = { pendingTrustSkill = skill },
                                                                builtinTrailingLabel = stringResource(Res.string.skills_group_always_on),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            item(key = "skills-builtin-gap", contentType = "section_gap") {
                                                Spacer(Modifier.height(InfinitySpacing.SequenceGap))
                                            }
                                        }
                                        val userOrdinal = firstScopeOrdinal + (if (builtinGroup != null) 1 else 0)
                                        val enabledCount = userGroup?.takeIf { it.canToggle && it.skills.isNotEmpty() }?.enabledCount
                                        item(key = "skills-user-header", contentType = "section_header") {
                                            InfinitySequenceHeader(
                                                ordinal = userOrdinal,
                                                title = stringResource(Res.string.skills_group_user),
                                                trailingHeader = if (enabledCount != null) {
                                                    stringResource(Res.string.skills_group_enabled_count, enabledCount, userSkills.size)
                                                } else null,
                                                headerActions = if (enabledCount != null) {
                                                    {
                                                        SkillGroupToggleActions(
                                                            onEnableAll = { activeAgentSkillsVm.setGroupEnabled(SkillScope.USER, true) },
                                                            onDisableAll = { activeAgentSkillsVm.setGroupEnabled(SkillScope.USER, false) },
                                                        )
                                                    }
                                                } else null,
                                            )
                                        }
                                        val userTwoLine: Boolean? = if (userSkills.isNotEmpty()) true else null
                                        items(
                                            items = userSkills,
                                            key = { "skill:${it.id}" },
                                            contentType = { "skill_row" },
                                        ) { skill ->
                                            CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                                InfinitySequenceBody {
                                                    ProvideUniformRowHeight(twoLine = userTwoLine) {
                                                        LazySkillRow(
                                                            skill = skill,
                                                            onOpen = { openedSkillId = skill.id },
                                                            onToggle = { skillActions.onToggle(skill, it) },
                                                            onTrust = { pendingTrustSkill = skill },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        item(key = "skills-user-actions", contentType = "skills_actions") {
                                            CompositionLocalProvider(LocalCompactSequence provides compactSeq) {
                                                InfinitySequenceBody {
                                                    ProvideUniformRowHeight(twoLine = userTwoLine) {
                                                        InfinitySettingsItem(
                                                            icon = Icons.Rounded.FileOpen,
                                                            title = stringResource(Res.string.tools_skill_import_row),
                                                            titleColor = MaterialTheme.colorScheme.primary,
                                                            onClick = importSkill,
                                                        )
                                                        InfinitySettingsItem(
                                                            icon = Icons.Rounded.Add,
                                                            title = stringResource(Res.string.agent_skills_create),
                                                            titleColor = MaterialTheme.colorScheme.primary,
                                                            onClick = { agentSkillEditor = AgentSkillEditorState(null, "", "", emptyList()) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        item(key = "skills-user-footer", contentType = "section_footer") {
                                            val footerText = if (userSkills.isEmpty()) {
                                                stringResource(Res.string.agent_skills_empty)
                                            } else {
                                                stringResource(Res.string.skills_runtime_user_footer)
                                            }
                                            InfinityTypographicFootnote(
                                                text = footerText,
                                                modifier = Modifier.padding(top = 2.dp),
                                            )
                                            Spacer(Modifier.height(InfinitySpacing.SequenceGap))
                                        }
                                    } else {
                                        item(key = "skill-packs", contentType = "skill_packs") {
                                            AgentSkillsSection(
                                                useSequence = true,
                                                groups = skillGroups,
                                                onSetGroupEnabled = { skillScope, enabled ->
                                                    activeAgentSkillsVm.setGroupEnabled(skillScope, enabled)
                                                },
                                                actions = skillActions,
                                                onImport = importSkill,
                                                onCreate = { agentSkillEditor = AgentSkillEditorState(null, "", "", emptyList()) },
                                                onOpenStore = onOpenStore,
                                                storeUpdateCount = storeUpdateCount,
                                            )
                                        }
                                    }
                                }
                                AgentRuntimeSection.Mcp -> item(key = "mcp-servers", contentType = "mcp_servers") {
                                    McpServersSection(
                                        servers = mcpServers,
                                        expandedServerId = expandedServerId.takeUnless { wide },
                                        onToggleExpand = { id -> expandedServerId = if (!wide && expandedServerId == id) null else id },
                                        onToggleEnabled = onToggleMcpServer,
                                        onDelete = onDeleteMcpServer,
                                        onSync = onSyncMcpServer,
                                        onAdd = { showAddMcp = true },
                                    )
                                }
                            }

                            item(key = "bottom-spacer", contentType = "spacer") {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
        if (!wide && openedSkill != null && skillActions != null) {
            LazySkillDetailSheet(
                skill = openedSkill,
                actions = skillActions,
                onRequestTrust = { pendingTrustSkill = openedSkill },
                onDismiss = { openedSkillId = null },
            )
        }
    }
    val servers = section == AgentRuntimeSection.Mcp
    if (desktop && (servers || section == AgentRuntimeSection.SkillPacks)) {
        SettingsObjectLayout(
            detailVisible = false,
            allowSplit = if (servers) selectedServer != null else selectedSkill != null && skillActions != null,
            directory = directory,
            detail = {
                if (servers) {
                    AnimatedContent(selectedServer, contentKey = { it?.id },
                        transitionSpec = { InfinityMotion.fadeThrough() }, label = "服务器详情") { server ->
                        if (server != null) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                                var expanded by remember(server.id) { mutableStateOf(true) }
                                McpServerRow(
                                    server, isExpanded = expanded, onToggleExpand = { expanded = !expanded },
                                    onToggleEnabled = { onToggleMcpServer(server.id, it) },
                                    onDelete = { onDeleteMcpServer(server.id) },
                                    onSync = { onSyncMcpServer(server.id) },
                                )
                            }
                        }
                    }
                } else if (skillActions != null) {
                    AnimatedContent(selectedSkill, contentKey = { it?.id },
                        transitionSpec = { InfinityMotion.fadeThrough() }, label = "技能详情") { shown ->
                        if (shown != null) LazySkillDetailSheet(
                            skill = shown, actions = skillActions, inline = true,
                            onRequestTrust = { pendingTrustSkill = shown },
                            onDismiss = {},
                        )
                    }
                }
            },
        )
    } else directory(false)

    if (showAddMcp) {
        val supportsStdio = LocalPlatformCapabilities.current.supportsLocalStdioMcp
        var mcpType by remember { mutableStateOf("http") }
        var mcpName by remember { mutableStateOf("") }
        var mcpUrl by remember { mutableStateOf("") }
        var mcpBearer by remember { mutableStateOf("") }
        var mcpSaving by remember { mutableStateOf(false) }
        val effectiveType = if (supportsStdio) mcpType else "http"
        val canSave = mcpName.isNotBlank() && !mcpSaving && McpEndpointPolicy.isAllowed(
            type = effectiveType,
            url = mcpUrl.trim(),
            allowStdio = supportsStdio,
        )
        LaunchedEffect(Unit) { onClearMcpConfigError() }
        InfinityModalSheet(onDismissRequest = { if (!mcpSaving) showAddMcp = false }, height = InfinitySheetHeight.Large) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(Res.string.skills_add_mcp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)

                if (supportsStdio) {
                    InfinitySegmentedControl(
                        segments = listOf(
                            InfinitySegment("http", stringResource(Res.string.desktop_mcp_transport_http)),
                            InfinitySegment("stdio", stringResource(Res.string.desktop_mcp_transport_stdio)),
                        ),
                        selected = mcpType,
                        onSelect = { next ->
                            if (next != mcpType) {
                                mcpType = next
                                mcpUrl = ""
                                mcpBearer = ""
                                onClearMcpConfigError()
                            }
                        },
                        fillWidth = true,
                        modifier = Modifier.testTag("mcp_transport_segmented"),
                    )
                }

                InfinityTextField(
                    textStyle = LocalTextStyle.current.forInput(),
                    value = mcpName,
                    onValueChange = { mcpName = it },
                    enabled = !mcpSaving,
                    label = { Text(stringResource(Res.string.skills_mcp_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (effectiveType == "stdio") {
                    InfinityTextField(
                        textStyle = LocalTextStyle.current.forInput().copy(fontFamily = com.promenar.infinity.ui.theme.InfinityMonospace),
                        value = mcpUrl,
                        onValueChange = { mcpUrl = it },
                        enabled = !mcpSaving,
                        label = { Text(stringResource(Res.string.desktop_mcp_stdio_command_label)) },
                        supportingText = { Text(stringResource(Res.string.desktop_mcp_stdio_command_help)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.desktop_mcp_fill_chrome_preset),
                        onClick = {
                            mcpName = "Chrome DevTools"
                            mcpUrl = "npx -y chrome-devtools-mcp@latest --autoConnect --backgroundNewPages --idleTimeout 15m"
                        },
                        variant = InfinityButtonVariant.AccentSurface,
                        size = InfinityButtonSize.Compact,
                    )
                } else {
                    val urlHint = cleartextUrlHelp(mcpUrl)
                    InfinityTextField(
                        textStyle = LocalTextStyle.current.forInput(),
                        value = mcpUrl,
                        onValueChange = { mcpUrl = it },
                        enabled = !mcpSaving,
                        label = { Text(stringResource(Res.string.skills_mcp_url_placeholder)) },
                        supportingText = if (urlHint != null) ({ Text(urlHint) }) else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SecretTextInput {
                        InfinityTextField(
                            textStyle = LocalTextStyle.current.forInput(),
                            value = mcpBearer,
                            onValueChange = { mcpBearer = it },
                            enabled = !mcpSaving,
                            label = { Text(stringResource(Res.string.mcp_bearer_token)) },
                            supportingText = { Text(stringResource(Res.string.mcp_bearer_token_storage)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = SecretKeyboardOptions,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().excludeFromAutofill(),
                        )
                    }
                }
                val errorMessage: StringResource? = when (mcpConfigError) {
                    McpServerConfigError.INVALID_ENDPOINT -> Res.string.mcp_invalid_endpoint
                    McpServerConfigError.BEARER_REQUIRED -> Res.string.mcp_bearer_required
                    McpServerConfigError.SAVE_FAILED -> Res.string.mcp_config_save_failed
                    null -> null
                }
                val lastErrorMessage = rememberLastNonNull(errorMessage)
                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (lastErrorMessage != null) {
                        Text(
                            stringResource(lastErrorMessage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                InfinityButton(
                    text = stringResource(if (mcpSaving) Res.string.mcp_config_saving else Res.string.skills_mcp_add_btn),
                    onClick = {
                        mcpSaving = true
                        onAddMcpServer(
                            mcpName,
                            mcpUrl,
                            effectiveType,
                            if (effectiveType == "http") mcpBearer else "",
                        ) { saved ->
                            mcpSaving = false
                            if (saved) {
                                mcpBearer = ""
                                showAddMcp = false
                            }
                        }
                    },
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (activeAgentSkillsVm != null && activeSkillCatalogVm != null) {
        val skillBatchResult by activeAgentSkillsVm.batchResult.collectAsState()
        val skillCatalogError by activeSkillCatalogVm.error.collectAsState()
        val agentSkillEvent by activeAgentSkillsVm.event.collectAsState()

        val trustSkill = pendingTrustSkill
        if (trustSkill != null && skillActions != null) {
            InfinityConfirmDialog(
                onDismissRequest = { pendingTrustSkill = null },
                title = stringResource(Res.string.skills_runtime_trust_title, trustSkill.displayName ?: trustSkill.name),
                message = stringResource(Res.string.skills_runtime_trust_message),
                confirmText = stringResource(Res.string.skills_runtime_trust),
                cancelText = stringResource(Res.string.common_btn_cancel),
                onConfirm = {
                    skillActions.onTrust(trustSkill)
                    pendingTrustSkill = null
                },
                onCancel = { pendingTrustSkill = null },
            )
        }

        val editorState = agentSkillEditor
        if (editorState != null) {
            AgentSkillEditorSheet(
                initialName = editorState.name,
                initialDescription = editorState.description,
                initialBody = editorState.body,
                allowedTools = editorState.allowedTools,
                onDismiss = { agentSkillEditor = null },
                onSave = { name, description, body ->
                    activeAgentSkillsVm.save(editorState.name, name, description, body)
                    agentSkillEditor = null
                },
            )
        }

        when (val event = agentSkillEvent) {
            is AgentSkillEvent.Conflict -> InfinityConfirmDialog(
                onDismissRequest = activeAgentSkillsVm::consumeEvent,
                title = stringResource(Res.string.agent_skills_conflict_title),
                message = stringResource(Res.string.agent_skills_conflict_message, event.name),
                confirmText = stringResource(Res.string.agent_skills_replace),
                cancelText = stringResource(Res.string.common_btn_cancel),
                onConfirm = {
                    activeAgentSkillsVm.consumeEvent()
                    event.retry()
                },
                onCancel = activeAgentSkillsVm::consumeEvent,
            )
            // 无独立标题的纯提示：错误文案作标题，正文留空。
            is AgentSkillEvent.Failed -> InfinityConfirmDialog(
                onDismissRequest = activeAgentSkillsVm::consumeEvent,
                title = "",
                message = stringResource(Res.string.agent_skills_import_failed, event.message),
                confirmText = stringResource(Res.string.shared_btn_close),
                cancelText = null,
                onConfirm = activeAgentSkillsVm::consumeEvent,
                onCancel = activeAgentSkillsVm::consumeEvent,
            )
            // 导入与应用内编辑完成后，视图模型已在同一次操作结束时重扫分组，这里只需消费事件。
            is AgentSkillEvent.Installed -> LaunchedEffect(event) {
                activeAgentSkillsVm.consumeEvent()
            }
            null -> Unit
        }

        // 批量切换允许部分成功：有失败项时提示一行数量；跳过的内置、损坏或待信任项不提示。
        val batchResult = skillBatchResult
        if (batchResult != null) {
            val failedCount = batchResult.failures.size
            val failedMessage = if (failedCount > 0) {
                pluralStringResource(Res.plurals.skills_group_batch_failed, failedCount, failedCount)
            } else null
            LaunchedEffect(batchResult) {
                if (failedMessage != null) {
                    notices?.show(InfinityNoticeSeverity.ERROR, failedMessage, source = InfinityNoticeSource.SKILLS)
                }
                activeAgentSkillsVm.consumeBatchResult()
            }
        }

        val catalogError = skillCatalogError
        if (catalogError != null) {
            InfinityConfirmDialog(
                onDismissRequest = activeSkillCatalogVm::consumeError,
                title = "",
                message = stringResource(Res.string.skills_runtime_error, catalogError),
                confirmText = stringResource(Res.string.shared_btn_close),
                cancelText = null,
                onConfirm = activeSkillCatalogVm::consumeError,
                onCancel = activeSkillCatalogVm::consumeError,
            )
        }
    }

    if (showSearchConfig && searchConfigViewModel != null) {
        SearchConfigBottomSheet(
            searchViewModel = searchConfigViewModel,
            onDismiss = { showSearchConfig = false },
        )
    }
}

@Composable
private fun LazyKnowledgeSearchInfoRow() {
    InfinitySettingsRowLayout(
        icon = Icons.AutoMirrored.Rounded.LibraryBooks,
        title = stringResource(Res.string.settings_ia_knowledge_search_title),
        subtitle = stringResource(Res.string.settings_ia_knowledge_search_desc),
        subtitleMaxLines = 1,
        modifier = Modifier.testTag("builtin_tool:knowledge_search"),
    )
}

@Composable
private fun LazyBuiltinToolRow(
    tool: BuiltinToolEntry,
    onToggle: () -> Unit,
    onConfig: (() -> Unit)?,
) {
    // 开关先在本地翻转，避免偏好写回前的闪烁。
    var enabled by remember(tool.id, tool.enabled) { mutableStateOf(tool.enabled) }
    InfinitySettingsItem(
        icon = builtinToolIcon(tool.id),
        title = tool.name,
        subtitle = tool.description.ifBlank { null },
        subtitleMaxLines = 1,
        onClick = { enabled = !enabled; onToggle() },
        modifier = Modifier.testTag("builtin_tool:${tool.id}"),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onConfig != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.common_cd_config),
                        onClick = onConfig,
                        variant = InfinityIconButtonVariant.Ghost,
                    )
                }
                InfinitySwitch(checked = enabled, onCheckedChange = { enabled = it; onToggle() })
            }
        },
    )
}

@Composable
private fun LazySkillRow(
    skill: DiscoveredSkill,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTrust: () -> Unit,
    builtinTrailingLabel: String? = null,
) {
    val title = skill.displayName ?: skill.name
    val description = (skill.shortDescription ?: skill.description).replace('\n', ' ').trim()
    val note = lazySkillStatusNote(skill)
    val subtitleSegments = listOfNotNull(note, description.takeIf(String::isNotEmpty)).takeIf { it.isNotEmpty() }
    var checked by remember(skill.id, skill.status) { mutableStateOf(skill.status == SkillStatus.ENABLED) }
    InfinitySettingsItem(
        icon = if (skill.scope != SkillScope.PROJECT) Icons.Rounded.AutoAwesome else Icons.Rounded.FolderSpecial,
        title = title,
        subtitleSegments = subtitleSegments,
        subtitleMaxLines = 1,
        singleLineTitle = true,
        onClick = onOpen,
        modifier = Modifier.settingsObjectMark(skill.id).testTag("skill_row:${skill.id}"),
        trailingContent = {
            if (skill.scope == SkillScope.BUILTIN) {
                if (builtinTrailingLabel != null) Text(
                    builtinTrailingLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            } else when (skill.status) {
                SkillStatus.ENABLED, SkillStatus.DISABLED -> {
                    val label = stringResource(Res.string.skills_runtime_toggle_cd, title)
                    InfinitySwitch(
                        checked = checked,
                        onCheckedChange = { checked = it; onToggle(it) },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                }
                SkillStatus.PENDING_TRUST -> InfinityPillButton(
                    text = stringResource(Res.string.skills_runtime_trust),
                    onClick = onTrust,
                    compact = true,
                )
                SkillStatus.BROKEN -> Icon(
                    Icons.Rounded.ErrorOutline,
                    contentDescription = stringResource(Res.string.skills_runtime_status_broken_short),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
}

@Composable
private fun lazySkillStatusNote(skill: DiscoveredSkill): String? = when {
    skill.scope == SkillScope.BUILTIN -> null
    skill.status == SkillStatus.BROKEN ->
        stringResource(Res.string.skills_runtime_status_broken, skill.brokenReason.orEmpty())
    skill.status == SkillStatus.PENDING_TRUST -> stringResource(Res.string.skills_runtime_status_pending)
    skill.modifiedSinceConfirmed -> stringResource(Res.string.skills_runtime_status_modified)
    !skill.allowImplicitInvocation -> stringResource(Res.string.skills_runtime_status_explicit_only, skill.name)
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LazySkillDetailSheet(
    skill: DiscoveredSkill,
    actions: SkillCatalogActions,
    onRequestTrust: () -> Unit,
    onDismiss: () -> Unit,
    inline: Boolean = false,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var document by remember(skill.id) { mutableStateOf<String?>(null) }
    var loading by remember(skill.id) { mutableStateOf(true) }
    LaunchedEffect(skill.id, skill.status, skill.modifiedSinceConfirmed) {
        loading = true
        document = actions.loadDocument(skill)
        loading = false
    }
    val content: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = skill.displayName ?: skill.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (skill.description.isNotBlank()) {
                Text(
                    skill.description,
                    style = MaterialTheme.typography.bodyMedium.forReading(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            LazySkillDetailLine(stringResource(Res.string.skills_runtime_detail_path), skill.virtualDir, monospace = true)
            LazySkillDetailLine(
                stringResource(Res.string.skills_runtime_detail_status),
                lazySkillStatusNote(skill) ?: stringResource(
                    if (skill.status == SkillStatus.ENABLED) Res.string.skills_runtime_status_enabled
                    else Res.string.skills_runtime_status_disabled,
                ),
            )
            if (skill.files.isNotEmpty()) {
                LazySkillDetailLine(
                    stringResource(Res.string.skills_runtime_detail_files),
                    pluralStringResource(Res.plurals.agent_skills_files_count, skill.files.size, skill.files.size),
                )
            }
            InfinityButtonGroup {
                if (skill.status == SkillStatus.PENDING_TRUST) {
                    InfinityButton(
                        text = stringResource(Res.string.skills_runtime_trust),
                        onClick = onRequestTrust,
                        variant = InfinityButtonVariant.Primary,
                    )
                }
                if (skill.modifiedSinceConfirmed) {
                    InfinityButton(
                        text = stringResource(Res.string.skills_runtime_acknowledge),
                        onClick = { actions.onAcknowledge(skill) },
                        variant = InfinityButtonVariant.AccentSurface,
                    )
                }
                val onEdit = actions.onEdit
                if (onEdit != null && skill.scope == SkillScope.USER && skill.status != SkillStatus.BROKEN) {
                    InfinityButton(
                        text = stringResource(Res.string.skills_runtime_edit),
                        onClick = { onDismiss(); onEdit(skill) },
                        variant = InfinityButtonVariant.Outline,
                    )
                }
                if (skill.scope != SkillScope.BUILTIN) {
                    InfinityButton(
                        text = stringResource(Res.string.shared_btn_delete),
                        onClick = { confirmDelete = true },
                        variant = InfinityButtonVariant.DestructiveSurface,
                    )
                }
            }
            Text(
                stringResource(Res.string.skills_runtime_instructions_header),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            val phase = when {
                loading -> 0
                document == null -> 1
                else -> 2
            }
            AnimatedContent(
                targetState = phase,
                transitionSpec = { InfinityMotion.fadeThrough() },
                label = "skill_document_state",
            ) { shown ->
                when (shown) {
                    0 -> InfinityCircularProgressIndicator(modifier = Modifier.size(24.dp))
                    1 -> Text(
                        stringResource(Res.string.skills_runtime_document_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    else -> SelectionContainer {
                        Text(
                            document.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
    if (inline) content() else InfinityModalSheet(
        onDismissRequest = onDismiss,
        height = InfinitySheetHeight.Large,
    ) { content() }
    if (confirmDelete) {
        InfinityConfirmDialog(
            onDismissRequest = { confirmDelete = false },
            title = stringResource(Res.string.skills_runtime_delete_title, skill.displayName ?: skill.name),
            message = stringResource(Res.string.permanent_delete_skill_message, skill.virtualDir),
            confirmText = stringResource(Res.string.shared_btn_delete),
            cancelText = stringResource(Res.string.common_btn_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete(skill)
                onDismiss()
            },
            onCancel = { confirmDelete = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun LazySkillDetailLine(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (monospace) MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace)
            else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 轮次预设与自定义值共用已有偏好回调，0 表示不限。 */
@Composable
internal fun LoopLimitCard(
    loopLimit: Int,
    onChange: (Int) -> Unit,
    icon: ImageVector? = null,
) {
    InfinityNumericSetting(
        icon = icon,
        title = stringResource(Res.string.skills_loop_limit),
        value = loopLimit,
        spec = ToolLoopLimitSpec,
        description = stringResource(Res.string.skills_loop_limit_desc),
        onValueChange = { onChange(it.toInt()) },
    )
}

/** 列表内分隔线：从正文起点开始，与图标列对齐。 */
@Composable
internal fun SkillRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = SkillTextStart, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}

/** 列表上方的小节标题与说明，放在卡片外，避免说明文字贴着卡片边缘。 */
@Composable
internal fun SectionCaption(title: String?, description: String?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (description != null) {
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 卡片内的空态：图标加居中说明。 */
@Composable
internal fun SkillsEmptyState(icon: ImageVector, message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** 工具图标底座。 */
@Composable
internal fun SkillIconTile(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(SkillIconSize)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, InfinityShapeTokens.Medium),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

/** 正文与公共设置行的图标列对齐。 */
private val SkillIconSize = 20.dp
internal val SkillTextStart = 52.dp

/** 跨平台联网搜索配置底部弹层。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchConfigBottomSheet(
    searchViewModel: SearchConfigViewModel,
    onDismiss: () -> Unit,
) {
    val searchState by searchViewModel.uiState.collectAsState()

    InfinityModalSheet(onDismissRequest = onDismiss, height = InfinitySheetHeight.Large) {
        SearchConfigContent(
            searchState = searchState,
            onSearchEngineChange = searchViewModel::updateSearchEngine,
            onResultCountChange = searchViewModel::updateResultCount,
            onSearchDepthChange = searchViewModel::updateSearchDepth,
            onSearXngUrlChange = searchViewModel::updateSearXngUrl,
            onIncludeDomainsChange = searchViewModel::setIncludeDomains,
            onExcludeDomainsChange = searchViewModel::setExcludeDomains,
            keenableSecretEditor = { KeenableSecretEditor(searchViewModel, searchState) },
            tavilySecretEditor = { TavilySecretEditor(searchViewModel, searchState) },
        )
    }
}

@Composable
internal fun SearchConfigContent(
    searchState: SearchConfigState = SearchConfigState(),
    onSearchEngineChange: (String) -> Unit = {},
    onResultCountChange: (Int) -> Unit = {},
    onSearchDepthChange: (String) -> Unit = {},
    onSearXngUrlChange: (String) -> Unit = {},
    onIncludeDomainsChange: (String) -> Unit = {},
    onExcludeDomainsChange: (String) -> Unit = {},
    keenableSecretEditor: @Composable () -> Unit = {},
    tavilySecretEditor: @Composable () -> Unit = {},
) {
    var editingDomains by remember { mutableStateOf<DomainListKind?>(null) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var showDepthPicker by remember(searchState.searchEngine) { mutableStateOf(false) }
    val engineLabel = when (searchState.searchEngine) {
        "duckduckgo" -> stringResource(Res.string.search_engine_duckduckgo)
        "keenable" -> stringResource(Res.string.search_engine_keenable)
        "tavily" -> stringResource(Res.string.search_engine_tavily)
        "searxng" -> stringResource(Res.string.search_engine_searxng)
        else -> searchState.searchEngine
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .padding(horizontal = 16.dp)
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = stringResource(Res.string.search_sheet_web_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 16.dp),
            color = MaterialTheme.colorScheme.onSurface,
        )

        InfinitySettingsSection(title = stringResource(Res.string.search_engine_select)) {
            // 4 项闭合搜索引擎枚举采用行尾紧贴下拉选单，与同页搜索深度保持一致。
            InfinitySettingsItem(
                title = stringResource(Res.string.search_engine_select),
                onClick = { showEnginePicker = true },
                modifier = Modifier
                    .infinityMenuHost(active = showEnginePicker)
                    .semantics { stateDescription = engineLabel }
                    .testTag("search_engine_picker"),
                trailingContent = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            InfinityScrollingLine(Modifier.widthIn(max = 180.dp)) {
                                Text(
                                    text = engineLabel,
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
                            expanded = showEnginePicker,
                            onDismissRequest = { showEnginePicker = false },
                            alignToAnchorEnd = true,
                        ) {
                            EngineOption("duckduckgo", stringResource(Res.string.search_engine_duckduckgo), searchState.searchEngine == "duckduckgo") {
                                onSearchEngineChange("duckduckgo")
                                showEnginePicker = false
                            }
                            EngineOption("keenable", stringResource(Res.string.search_engine_keenable), searchState.searchEngine == "keenable") {
                                onSearchEngineChange("keenable")
                                showEnginePicker = false
                            }
                            EngineOption("tavily", stringResource(Res.string.search_engine_tavily), searchState.searchEngine == "tavily") {
                                onSearchEngineChange("tavily")
                                showEnginePicker = false
                            }
                            EngineOption("searxng", stringResource(Res.string.search_engine_searxng), searchState.searchEngine == "searxng") {
                                onSearchEngineChange("searxng")
                                showEnginePicker = false
                            }
                        }
                    }
                },
            )
        }

        InfinitySettingsSection(title = stringResource(Res.string.settings_batch1_search_results)) {
            InfinityStepperSetting(
                title = stringResource(Res.string.search_count_label),
                value = searchState.resultCount.toString(),
                canDecrease = searchState.resultCount > 1,
                canIncrease = searchState.resultCount < 20,
                onDecrease = { onResultCountChange(searchState.resultCount - 1) },
                onIncrease = { onResultCountChange(searchState.resultCount + 1) },
            )
        }

        InfinitySettingsSection(
            title = stringResource(Res.string.settings_ia_domain_section),
            footer = stringResource(Res.string.settings_ia_domain_footer),
        ) {
            InfinityValueRow(
                title = stringResource(Res.string.settings_ia_domain_include),
                value = domainCountLabel(searchState.includeDomains, Res.string.settings_ia_domain_any),
                onClick = { editingDomains = DomainListKind.Include },
                modifier = Modifier.testTag("search_domains_include"),
            )
            InfinityValueRow(
                title = stringResource(Res.string.settings_ia_domain_exclude),
                value = domainCountLabel(searchState.excludeDomains, Res.string.settings_ia_domain_none),
                onClick = { editingDomains = DomainListKind.Exclude },
                modifier = Modifier.testTag("search_domains_exclude"),
            )
        }

        AnimatedVisibility(
            visible = searchState.searchEngine == "keenable",
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            InfinitySettingsSection(
                title = stringResource(Res.string.search_api_key_optional),
                footer = stringResource(Res.string.search_keenable_keyless_hint),
            ) { Column(Modifier.padding(16.dp)) { keenableSecretEditor() } }
        }

        AnimatedVisibility(
            visible = searchState.searchEngine == "tavily",
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column {
                InfinitySettingsSection(title = stringResource(Res.string.search_api_key)) {
                    Column(Modifier.padding(16.dp)) { tavilySecretEditor() }
                }

                InfinitySettingsSection(title = stringResource(Res.string.settings_batch1_search_options)) {
                    val depthLabel = when (searchState.searchDepth) {
                        "basic" -> stringResource(Res.string.search_depth_basic)
                        "advanced" -> stringResource(Res.string.search_depth_advanced)
                        else -> searchState.searchDepth
                    }
                    // 2 项闭合搜索深度枚举使用紧贴行尾的轻量下拉选单，避免在搜索配置弹层内再套弹层。
                    InfinitySettingsItem(
                        title = stringResource(Res.string.search_depth_label),
                        onClick = { showDepthPicker = true },
                        modifier = Modifier
                            .infinityMenuHost(active = showDepthPicker)
                            .semantics { stateDescription = depthLabel }
                            .testTag("search_depth_picker"),
                        trailingContent = {
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                                        Text(
                                            text = depthLabel,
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
                                    expanded = showDepthPicker,
                                    onDismissRequest = { showDepthPicker = false },
                                    alignToAnchorEnd = true,
                                ) {
                                    DepthChip("basic", stringResource(Res.string.search_depth_basic), searchState.searchDepth == "basic") {
                                        onSearchDepthChange("basic")
                                        showDepthPicker = false
                                    }
                                    DepthChip("advanced", stringResource(Res.string.search_depth_advanced), searchState.searchDepth == "advanced") {
                                        onSearchDepthChange("advanced")
                                        showDepthPicker = false
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = searchState.searchEngine == "searxng",
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            InfinityTextField(
                label = { Text(stringResource(Res.string.search_instance_url)) },
                value = searchState.searXngUrl,
                onValueChange = { onSearXngUrlChange(it) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontFamily = InfinityMonospace).forInput(),
            )
        }
    }
    when (editingDomains) {
        DomainListKind.Include -> DomainListDialog(
            title = stringResource(Res.string.settings_ia_domain_include),
            initial = searchState.includeDomains,
            onSave = onIncludeDomainsChange,
            onDismiss = { editingDomains = null },
        )
        DomainListKind.Exclude -> DomainListDialog(
            title = stringResource(Res.string.settings_ia_domain_exclude),
            initial = searchState.excludeDomains,
            onSave = onExcludeDomainsChange,
            onDismiss = { editingDomains = null },
        )
        null -> Unit
    }
}

/** Web 搜索的两份域名名单。 */
private enum class DomainListKind { Include, Exclude }

@Composable
private fun domainCountLabel(domains: List<String>, emptyLabel: StringResource): String =
    if (domains.isEmpty()) stringResource(emptyLabel)
    else pluralStringResource(Res.plurals.settings_ia_domain_count, domains.size, domains.size)

/** 每行一个域名的编辑对话框，保存时由视图模型整理名单。 */
@Composable
private fun DomainListDialog(title: String, initial: List<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial.joinToString("\n")) }
    InfinityConfirmDialog(
        title = title,
        message = stringResource(Res.string.settings_ia_domain_dialog_hint),
        confirmText = stringResource(Res.string.shared_btn_save),
        onConfirm = { onSave(text); onDismiss() },
        onCancel = onDismiss,
        modifier = Modifier.testTag("search_domains_dialog"),
        content = {
            InfinityTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(fontFamily = InfinityMonospace).forInput(),
                placeholder = { Text("example.com") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("search_domains_input"),
            )
        },
    )
}

/** 搜索引擎下拉菜单项；函数签名保留供既有无障碍测试复用。 */
@Composable
internal fun EngineOption(id: String, label: String, isSelected: Boolean, onClick: () -> Unit) {
    InfinityMenuItem(
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        text = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.testTag("search_engine_$id"),
    )
}

/** 搜索深度下拉菜单项；函数签名保留供既有无障碍测试复用。 */
@Composable
internal fun DepthChip(id: String, label: String, isSelected: Boolean, onClick: () -> Unit) {
    InfinityMenuItem(
        leadingIcon = {
            Icon(
                imageVector = if (id == "advanced") Icons.Rounded.AutoAwesome else Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        text = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.testTag("search_depth_$id"),
    )
}
