package com.promenar.infinity.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.network.AgentNetworkSnapshot
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_reach_approval_footer
import com.promenar.infinity.resources.agent_reach_backend_builtin_scope
import com.promenar.infinity.resources.agent_reach_backend_sandbox_scope
import com.promenar.infinity.resources.agent_reach_backend_ssh_scope
import com.promenar.infinity.resources.agent_reach_backend_termux_scope
import com.promenar.infinity.resources.agent_reach_backend_termux_scope_shared
import com.promenar.infinity.resources.agent_reach_list_separator
import com.promenar.infinity.resources.agent_reach_mount_access_commands
import com.promenar.infinity.resources.agent_reach_mount_access_files_only
import com.promenar.infinity.resources.agent_reach_mount_path
import com.promenar.infinity.resources.agent_reach_mount_saf
import com.promenar.infinity.resources.agent_reach_mount_unavailable
import com.promenar.infinity.resources.agent_reach_network_configured
import com.promenar.infinity.resources.agent_reach_network_configured_desc
import com.promenar.infinity.resources.agent_reach_network_details
import com.promenar.infinity.resources.agent_reach_network_direct
import com.promenar.infinity.resources.agent_reach_network_lan
import com.promenar.infinity.resources.agent_reach_network_public
import com.promenar.infinity.resources.agent_reach_path_session_desc
import com.promenar.infinity.resources.agent_reach_path_skills
import com.promenar.infinity.resources.agent_reach_path_skills_desc
import com.promenar.infinity.resources.agent_reach_path_workspace
import com.promenar.infinity.resources.agent_reach_path_workspace_desc
import com.promenar.infinity.resources.agent_reach_paths_footer_builtin
import com.promenar.infinity.resources.agent_reach_paths_footer_linux
import com.promenar.infinity.resources.agent_reach_permission_full_access
import com.promenar.infinity.resources.agent_reach_permission_workspace
import com.promenar.infinity.resources.agent_reach_run_mode_builtin
import com.promenar.infinity.resources.agent_reach_run_mode_linux
import com.promenar.infinity.resources.agent_reach_runner_builtin
import com.promenar.infinity.resources.agent_reach_runner_linux
import com.promenar.infinity.resources.agent_reach_runner_linux_scope
import com.promenar.infinity.resources.agent_reach_runner_sandbox
import com.promenar.infinity.resources.agent_reach_runner_ssh
import com.promenar.infinity.resources.agent_reach_runner_termux
import com.promenar.infinity.resources.agent_reach_runners_inactive
import com.promenar.infinity.resources.agent_reach_runners_linux_omits
import com.promenar.infinity.resources.agent_reach_runners_settings
import com.promenar.infinity.resources.agent_reach_section_approval
import com.promenar.infinity.resources.agent_reach_section_backends
import com.promenar.infinity.resources.agent_reach_section_network
import com.promenar.infinity.resources.agent_reach_section_paths
import com.promenar.infinity.resources.agent_reach_ssh_hosts
import com.promenar.infinity.resources.agent_reach_status_disabled
import com.promenar.infinity.resources.agent_reach_status_js_only
import com.promenar.infinity.resources.agent_reach_status_no_hosts
import com.promenar.infinity.resources.agent_reach_status_ready
import com.promenar.infinity.resources.agent_reach_status_shell_only
import com.promenar.infinity.resources.agent_reach_title
import com.promenar.infinity.resources.agent_reach_workspace_storage
import com.promenar.infinity.resources.agent_reach_workspace_unavailable
import com.promenar.infinity.resources.common_mode_full_access
import com.promenar.infinity.resources.common_mode_full_access_desc
import com.promenar.infinity.resources.common_mode_workspace
import com.promenar.infinity.resources.common_mode_workspace_desc
import com.promenar.infinity.resources.linux_reach_broken
import com.promenar.infinity.resources.linux_reach_installing
import com.promenar.infinity.resources.linux_reach_unavailable
import com.promenar.infinity.resources.network_tailnet_disabled
import com.promenar.infinity.resources.network_tailnet_missing
import com.promenar.infinity.resources.network_tailnet_offline
import com.promenar.infinity.resources.network_tailnet_running
import com.promenar.infinity.resources.network_tailnet_title
import com.promenar.infinity.resources.network_target_public
import com.promenar.infinity.resources.permanent_delete_command_footer
import com.promenar.infinity.resources.settings_status_loading
import com.promenar.infinity.resources.settings_termux_not_installed
import com.promenar.infinity.resources.settings_termux_permission_required
import com.promenar.infinity.resources.settings_termux_unsupported_version
import com.promenar.infinity.resources.ux2_unavailable_linux_environment_channel
import com.promenar.infinity.resources.workspace_missing_name
import com.promenar.infinity.resources.workspace_tag_backed_up
import com.promenar.infinity.resources.workspace_tag_not_backed_up
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal data class AgentReachActions(
    /** 所在页面无法跳转设置时为 null，Tailscale 行只显示状态。 */
    val onOpenTailscale: (() -> Unit)? = null,
    /** 非 null 时 Linux 行可点按，进入 Linux 环境页安装、修复或开关。 */
    val onOpenLinux: (() -> Unit)? = null,
    /** 非 null 时“未启用”一行带“设置”，打开 Termux 与 SSH 所在的工具设置。 */
    val onOpenToolSettings: (() -> Unit)? = null,
)

@Composable
internal expect fun rememberPlatformAgentReachViewModelFactory(sessionId: String): ViewModelProvider.Factory?

@Composable
internal expect fun rememberPlatformOpenLinuxAction(): (() -> Unit)?

internal expect fun platformHasDefaultNetworkAccessTable(): Boolean

@Composable
internal expect fun PlatformDefaultNetworkAccessTable(network: AgentNetworkSnapshot, mode: SessionRunMode)

/**
 * 会话的“智能体可达范围”面板；从工作区选择器进入时优先经 [AgentReachSheetBody] 单弹层切页承载，
 * 独立入口打开时以 [AgentReachSheet] 展示。
 */
@Composable
internal fun AgentReachSheet(
    sessionId: String,
    executionMode: String?,
    onDismiss: () -> Unit,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    workspaceKey: Any? = null,
    networkAccessSlot: (@Composable () -> Unit)? = null,
) {
    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.agent_reach_title),
        height = InfinitySheetHeight.Large,
    ) {
        AgentReachSheetBody(
            sessionId = sessionId,
            executionMode = executionMode,
            onNavigateAway = onDismiss,
            onOpenTailscaleSettings = onOpenTailscaleSettings,
            workspaceKey = workspaceKey,
            networkAccessSlot = networkAccessSlot,
        )
    }
}

/** 可达范围面板正文宿主：同时服务于独立 [AgentReachSheet] 与工作区选择器内的单弹层切页。 */
@Composable
internal fun AgentReachSheetBody(
    sessionId: String,
    executionMode: String?,
    onNavigateAway: () -> Unit,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    workspaceKey: Any? = null,
    networkAccessSlot: (@Composable () -> Unit)? = null,
) {
    val injectedFactory = LocalAgentReachViewModelFactory.current?.invoke(sessionId)
    val factory = injectedFactory ?: rememberPlatformAgentReachViewModelFactory(sessionId) ?: return
    val viewModel: AgentReachViewModel = viewModel(
        key = "agent-reach-$sessionId",
        factory = factory,
    )
    LaunchedEffect(viewModel, workspaceKey) { viewModel.refresh() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runMode by viewModel.runMode.collectAsStateWithLifecycle()
    val supportsLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val openLinux = if (supportsLinux) rememberPlatformOpenLinuxAction() else null
    AgentReachContent(
        state = state.copy(executionMode = ExecutionModeCodec.parseOrWorkspace(executionMode)),
        runMode = runMode,
        actions = AgentReachActions(
            onOpenTailscale = onOpenTailscaleSettings?.let { open -> { onNavigateAway(); open() } },
            onOpenLinux = openLinux?.let { open -> { onNavigateAway(); open() } },
        ),
        networkAccessSlot = networkAccessSlot,
    )
}

/**
 * 面板正文，按“当前是什么 → 文件在哪 → 谁能运行代码 → 什么时候问你 → 能连到哪里”的顺序排列，
 * 每一节只陈述当前会话的事实，与执行层规则一一对应。所有分区以同一个运行模式为准。
 */
@Composable
internal fun AgentReachContent(
    state: AgentReachState,
    actions: AgentReachActions,
    modifier: Modifier = Modifier,
    /** 会话保存的运行模式；未取得时按 Linux 环境是否接管 shell 推断。 */
    runMode: SessionRunMode? = null,
    /** “各工具明细”的初始展开状态；截图预览用来检查总表。 */
    networkDetailsExpanded: Boolean = false,
    /** 可选的网络访问明细槽位；为空时在支持默认明细的平台展示默认明细。 */
    networkAccessSlot: (@Composable () -> Unit)? = null,
) {
    val supportsLinux = LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val mode = if (supportsLinux) reachRunMode(runMode, state.backends) else SessionRunMode.BUILTIN
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = InfinitySpacing.XLarge)
            .testTag("agent_reach_content"),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.SectionGap),
    ) {
        SummaryCard(state, mode)
        PathSection(state, mode)
        RunnerSection(state, mode, actions)
        ApprovalSection(state)
        NetworkSection(state, actions, mode, networkDetailsExpanded, networkAccessSlot)
    }
}

/** 摘要卡：运行模式与权限模式两个小标签，下面是当前工作区、存放位置与是否进备份。切换在工作区选择器中进行。 */
@Composable
private fun SummaryCard(state: AgentReachState, mode: SessionRunMode) {
    val workspace = state.workspace
    InfinitySettingsGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Medium)
                .testTag("agent_reach_workspace"),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                ReachPill(
                    stringResource(if (mode == SessionRunMode.LINUX) Res.string.agent_reach_run_mode_linux else Res.string.agent_reach_run_mode_builtin),
                    Modifier.testTag("agent_reach_run_mode"),
                )
                ReachPill(
                    stringResource(
                        when (state.executionMode) {
                            ExecutionMode.WORKSPACE -> Res.string.agent_reach_permission_workspace
                            ExecutionMode.FULL_ACCESS -> Res.string.agent_reach_permission_full_access
                        },
                    ),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    InfinityScrollingLine(Modifier.fillMaxWidth()) {
                        Text(
                            text = when (workspace) {
                                SessionWorkspaceUi.Loading -> "…"
                                SessionWorkspaceUi.Private -> privateWorkspaceLabel()
                                is SessionWorkspaceUi.Directory -> workspace.name
                                is SessionWorkspaceUi.Unavailable -> workspace.name ?: stringResource(Res.string.workspace_missing_name)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    val traits = workspace.traits
                    val subtitle = when {
                        workspace is SessionWorkspaceUi.Unavailable -> workspace.reason.ifBlank { stringResource(Res.string.agent_reach_workspace_unavailable) }
                        traits != null -> stringResource(
                            Res.string.agent_reach_workspace_storage,
                            workspaceStorageLabel((workspace as? SessionWorkspaceUi.Directory)?.kind),
                            stringResource(if (traits.backedUp) Res.string.workspace_tag_backed_up else Res.string.workspace_tag_not_backed_up),
                        )
                        else -> null
                    }
                    if (subtitle != null) {
                        Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
                        if (workspace is SessionWorkspaceUi.Unavailable) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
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
internal fun ReachPill(label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = InfinitySpacing.Small + 2.dp, vertical = 2.dp),
        )
    }
}

/** 等宽路径标签，放在行的右侧；单行停靠尾段并支持渐隐横滑。 */
@Composable
private fun ReachPathChip(path: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        InfinityScrollingLine(
            alignEnd = true,
            fadeWidth = 14.dp,
            modifier = Modifier
                .semantics { contentDescription = path }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                path,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 面板的通用一行：主标题说含义，副行说范围；[path] 是右侧的等宽路径。
 * [onClick] 非 null 时整行可点并带箭头。
 */
@Composable
private fun ReachRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    /** 多段元数据副标题：非空时以 [InfinityMetaLine] 排版并取代 [subtitle]。 */
    subtitleSegments: List<String>? = null,
    icon: ImageVector? = null,
    path: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.38f)
            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
            .padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.RowTwoLineVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.width(InfinitySpacing.RowIconSize + InfinitySpacing.RowIconGap), contentAlignment = Alignment.CenterStart) {
                Icon(icon, null, Modifier.size(InfinitySpacing.RowIconSize), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
            }
            if (subtitleSegments != null) {
                Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        subtitleSegments,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            } else if (subtitle != null) {
                Spacer(Modifier.height(InfinitySpacing.RowTwoLineGap))
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (path != null) {
            Spacer(Modifier.width(InfinitySpacing.Medium))
            Box(Modifier.widthIn(max = 136.dp)) { ReachPathChip(path) }
        }
        if (trailing != null) {
            Spacer(Modifier.width(InfinitySpacing.Small))
            trailing()
        }
        if (onClick != null && trailing == null) {
            Spacer(Modifier.width(InfinitySpacing.Small))
            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 格式串中的参数用等宽字体显示。 */
@Composable
private fun monospaceArgument(template: StringResource, argument: String): AnnotatedString {
    val text = stringResource(template, argument)
    val start = text.indexOf(argument)
    return buildAnnotatedString {
        append(text)
        if (start >= 0) addStyle(SpanStyle(fontFamily = InfinityMonospace), start, start + argument.length)
    }
}

@Composable
private fun PathSection(state: AgentReachState, mode: SessionRunMode) {
    val linux = mode == SessionRunMode.LINUX && LocalPlatformCapabilities.current.supportsLocalLinuxRuntime
    val effectiveMode = if (linux) SessionRunMode.LINUX else SessionRunMode.BUILTIN
    InfinitySettingsSection(
        title = stringResource(Res.string.agent_reach_section_paths),
        linkedFooter = if (linux) AnnotatedString(stringResource(Res.string.agent_reach_paths_footer_linux))
        else monospaceArgument(Res.string.agent_reach_paths_footer_builtin, "\$INFINITY_WORKSPACE"),
    ) {
        reachPaths(effectiveMode, state.workspace, state.mounts).forEach { entry ->
            when (entry.kind) {
                ReachPathKind.WORKSPACE -> ReachRow(
                    title = stringResource(Res.string.agent_reach_path_workspace),
                    subtitle = stringResource(Res.string.agent_reach_path_workspace_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_workspace"),
                )
                ReachPathKind.SESSION -> ReachRow(
                    title = privateWorkspaceLabel(),
                    subtitle = stringResource(Res.string.agent_reach_path_session_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_session"),
                )
                ReachPathKind.MOUNT -> {
                    val mount = checkNotNull(entry.mount)
                    val attributes = listOfNotNull(
                        if (mount.knowledgeBase) null
                        else stringResource(if (mount.source == ReachMountSource.PATH) Res.string.agent_reach_mount_path else Res.string.agent_reach_mount_saf),
                        stringResource(if (mount.commandAccessible) Res.string.agent_reach_mount_access_commands else Res.string.agent_reach_mount_access_files_only),
                        if (mount.unavailable) stringResource(Res.string.agent_reach_mount_unavailable) else null,
                    )
                    ReachRow(
                        title = mount.alias,
                        subtitle = null,
                        subtitleSegments = attributes,
                        path = entry.path,
                        trailing = if (mount.knowledgeBase) ({
                            if (mount.readOnly) KnowledgeReadOnlyTag() else KnowledgeReadWriteTag()
                        }) else null,
                        modifier = Modifier.testTag("agent_reach_path_mount"),
                    )
                }
                ReachPathKind.SKILLS -> ReachRow(
                    title = stringResource(Res.string.agent_reach_path_skills),
                    subtitle = stringResource(Res.string.agent_reach_path_skills_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_skills"),
                )
            }
        }
    }
}

@Composable
private fun RunnerSection(state: AgentReachState, mode: SessionRunMode, actions: AgentReachActions) {
    val capabilities = LocalPlatformCapabilities.current
    val visibleBackends = state.backends.filter { backend ->
        when (backend.kind) {
            ReachBackendKind.LINUX -> capabilities.supportsLocalLinuxRuntime
            ReachBackendKind.TERMUX -> !capabilities.isDesktop
            else -> true
        }
    }
    val runners = reachRunners(mode, visibleBackends)
    val traits = state.workspace.traits
    InfinitySettingsSection(
        title = stringResource(Res.string.agent_reach_section_backends),
        footer = stringResource(Res.string.permanent_delete_command_footer),
    ) {
        runners.shown.forEach { backend ->
            val ready = backend.status == ReachBackendStatus.READY
            val (icon, title) = when (backend.kind) {
                ReachBackendKind.LINUX -> Icons.Rounded.Terminal to Res.string.agent_reach_runner_linux
                ReachBackendKind.BUILTIN -> Icons.Rounded.Terminal to Res.string.agent_reach_runner_builtin
                ReachBackendKind.SANDBOX -> Icons.Rounded.Code to Res.string.agent_reach_runner_sandbox
                ReachBackendKind.TERMUX -> Icons.Rounded.PhoneAndroid to Res.string.agent_reach_runner_termux
                ReachBackendKind.SSH -> Icons.Rounded.Dns to Res.string.agent_reach_runner_ssh
            }
            val scope = when (backend.kind) {
                ReachBackendKind.LINUX -> stringResource(Res.string.agent_reach_runner_linux_scope)
                ReachBackendKind.BUILTIN -> stringResource(Res.string.agent_reach_backend_builtin_scope)
                ReachBackendKind.SANDBOX -> stringResource(Res.string.agent_reach_backend_sandbox_scope)
                ReachBackendKind.TERMUX -> stringResource(
                    if (traits?.termuxVisible == true) Res.string.agent_reach_backend_termux_scope_shared else Res.string.agent_reach_backend_termux_scope,
                )
                ReachBackendKind.SSH -> stringResource(Res.string.agent_reach_backend_ssh_scope)
            }
            // 可用时说明作用范围；缺 Python 或带计数时与状态合成单行分段元数据；其它不可用状态只说状态。
            val subtitleSegments = when {
                ready && backend.count != null -> listOf(scope, backendStatusText(backend))
                backend.status == ReachBackendStatus.SHELL_ONLY || backend.status == ReachBackendStatus.JS_ONLY ->
                    listOf(scope, backendStatusText(backend))
                else -> null
            }
            val subtitle = when {
                subtitleSegments != null -> null
                ready -> scope
                else -> backendStatusText(backend)
            }
            // Linux 的安装、修复与开关都在环境页完成，行本身就是去处理的入口。
            val openLinux = actions.onOpenLinux.takeIf {
                capabilities.supportsLocalLinuxRuntime && backend.kind == ReachBackendKind.LINUX && !backend.status.isUnavailable()
            }
            ReachRow(
                title = stringResource(title),
                subtitle = subtitle,
                subtitleSegments = subtitleSegments,
                icon = icon,
                enabled = backend.status != ReachBackendStatus.DISABLED && !backend.status.isUnavailable(),
                onClick = openLinux,
                modifier = Modifier.testTag("agent_reach_backend_${backend.kind.name.lowercase()}"),
            )
        }
        if (runners.linuxOmitsBuiltins) {
            ReachNoteRow(stringResource(Res.string.agent_reach_runners_linux_omits), Modifier.testTag("agent_reach_runners_linux_omits"))
        }
        if (runners.inactive.isNotEmpty()) {
            val names = runners.inactive.map { kind ->
                stringResource(if (kind == ReachBackendKind.TERMUX) Res.string.agent_reach_runner_termux else Res.string.agent_reach_runner_ssh)
            }
            val openSettings = actions.onOpenToolSettings
            val settingsAction = if (openSettings != null) {
                stringResource(Res.string.agent_reach_runners_settings) to openSettings
            } else {
                null
            }
            ReachNoteRow(
                text = stringResource(Res.string.agent_reach_runners_inactive, names.joinToString(stringResource(Res.string.agent_reach_list_separator))),
                modifier = Modifier.testTag("agent_reach_runners_inactive"),
                action = settingsAction,
            )
        }
    }
}

/** 合并说明的一行：小号次要文字，可带行尾紧凑胶囊按钮。 */
@Composable
private fun ReachNoteRow(text: String, modifier: Modifier = Modifier, action: Pair<String, () -> Unit>? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = InfinitySpacing.MinimumTouchTarget)
            .padding(start = InfinitySpacing.RowHorizontal, end = if (action == null) InfinitySpacing.RowHorizontal else InfinitySpacing.XSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.forReading(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(vertical = InfinitySpacing.Small),
        )
        if (action != null) {
            InfinityPillButton(
                text = action.first,
                onClick = action.second,
                compact = true,
                modifier = Modifier.padding(start = InfinitySpacing.Small, end = InfinitySpacing.Small),
            )
        }
    }
}

@Composable
private fun backendStatusText(backend: ReachBackend): String = when (backend.status) {
    ReachBackendStatus.READY -> if (backend.kind == ReachBackendKind.SSH && backend.count != null) {
        pluralStringResource(Res.plurals.agent_reach_ssh_hosts, backend.count, backend.count)
    } else stringResource(Res.string.agent_reach_status_ready)
    ReachBackendStatus.SHELL_ONLY -> stringResource(Res.string.agent_reach_status_shell_only)
    ReachBackendStatus.JS_ONLY -> stringResource(Res.string.agent_reach_status_js_only)
    ReachBackendStatus.DISABLED -> stringResource(Res.string.agent_reach_status_disabled)
    ReachBackendStatus.NOT_INSTALLED -> stringResource(Res.string.settings_termux_not_installed)
    ReachBackendStatus.PERMISSION_REQUIRED -> stringResource(Res.string.settings_termux_permission_required)
    ReachBackendStatus.UNSUPPORTED_VERSION -> stringResource(Res.string.settings_termux_unsupported_version)
    ReachBackendStatus.NO_HOSTS -> stringResource(Res.string.agent_reach_status_no_hosts)
    ReachBackendStatus.LOADING -> stringResource(Res.string.settings_status_loading)
    ReachBackendStatus.INSTALLING -> stringResource(Res.string.linux_reach_installing)
    ReachBackendStatus.BROKEN -> stringResource(Res.string.linux_reach_broken)
    ReachBackendStatus.UNAVAILABLE -> stringResource(Res.string.linux_reach_unavailable)
    ReachBackendStatus.CHANNEL_UNAVAILABLE -> stringResource(Res.string.ux2_unavailable_linux_environment_channel)
}

private fun ReachBackendStatus.isUnavailable(): Boolean =
    this == ReachBackendStatus.UNAVAILABLE || this == ReachBackendStatus.CHANNEL_UNAVAILABLE

@Composable
private fun ApprovalSection(state: AgentReachState) {
    InfinitySettingsSection(
        title = stringResource(Res.string.agent_reach_section_approval),
        footer = stringResource(Res.string.agent_reach_approval_footer),
    ) {
        InfinitySettingsRowLayout(
            title = stringResource(
                when (state.executionMode) {
                    ExecutionMode.WORKSPACE -> Res.string.common_mode_workspace
                    ExecutionMode.FULL_ACCESS -> Res.string.common_mode_full_access
                },
            ),
            subtitle = stringResource(
                when (state.executionMode) {
                    ExecutionMode.WORKSPACE -> Res.string.common_mode_workspace_desc
                    ExecutionMode.FULL_ACCESS -> Res.string.common_mode_full_access_desc
                },
            ),
            icon = Icons.Rounded.VerifiedUser,
            modifier = Modifier.testTag("agent_reach_mode"),
        )
    }
}

@Composable
private fun reachTailnetSummarySegments(snapshot: AgentNetworkSnapshot): List<String> {
    val phase = stringResource(
        when {
            !snapshot.tailnetAvailable -> Res.string.network_tailnet_missing
            !snapshot.tailnetEnabled -> Res.string.network_tailnet_disabled
            !snapshot.tailnetRunning -> Res.string.network_tailnet_offline
            else -> Res.string.network_tailnet_running
        },
    )
    return listOf(phase)
}

/** 按目标分四行说明能连到哪里；原来的工具 × 目标总表收进默认折叠的“各工具明细”。 */
@Composable
private fun NetworkSection(
    state: AgentReachState,
    actions: AgentReachActions,
    mode: SessionRunMode,
    detailsInitiallyExpanded: Boolean,
    networkAccessSlot: (@Composable () -> Unit)?,
) {
    val capabilities = LocalPlatformCapabilities.current
    InfinitySettingsSection(title = stringResource(Res.string.agent_reach_section_network)) {
        val network = state.network
        if (network == null) {
            InfinitySettingsRowLayout(title = stringResource(Res.string.settings_status_loading))
            return@InfinitySettingsSection
        }
        ReachRow(
            title = stringResource(Res.string.network_target_public),
            subtitle = stringResource(Res.string.agent_reach_network_public),
            modifier = Modifier.testTag("agent_reach_network_public"),
        )
        ReachRow(
            title = stringResource(Res.string.agent_reach_network_lan),
            subtitle = stringResource(Res.string.agent_reach_network_direct),
            modifier = Modifier.testTag("agent_reach_network_lan"),
        )
        if (capabilities.supportsBuiltInTailscale || network.tailnetAvailable) {
            ReachRow(
                title = stringResource(Res.string.network_tailnet_title),
                subtitle = null,
                subtitleSegments = reachTailnetSummarySegments(network),
                onClick = actions.onOpenTailscale,
                modifier = Modifier.testTag("agent_reach_network_tailnet"),
            )
        }
        ReachRow(
            title = stringResource(Res.string.agent_reach_network_configured),
            subtitle = stringResource(Res.string.agent_reach_network_configured_desc),
            modifier = Modifier.testTag("agent_reach_network_configured"),
        )
        val hasDetails = networkAccessSlot != null || platformHasDefaultNetworkAccessTable()
        if (hasDetails) {
            var expanded by rememberSaveable { mutableStateOf(detailsInitiallyExpanded) }
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "agent_reach_network_details")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .heightIn(min = InfinitySpacing.RowSingleLineHeight)
                    .padding(horizontal = InfinitySpacing.RowHorizontal)
                    .testTag("agent_reach_network_details"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.agent_reach_network_details),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp).rotate(rotation), MaterialTheme.colorScheme.primary)
            }
            AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                if (networkAccessSlot != null) {
                    networkAccessSlot()
                } else {
                    PlatformDefaultNetworkAccessTable(network = network, mode = mode)
                }
            }
        }
    }
}
