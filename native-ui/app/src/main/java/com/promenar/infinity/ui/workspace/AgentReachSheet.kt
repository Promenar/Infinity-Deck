package com.promenar.infinity.ui.workspace

import android.app.Application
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.R
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.ExecutionModeCodec
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.settings.NetworkAccessRows
import com.promenar.infinity.ui.settings.NetworkRunMode
import com.promenar.infinity.ui.settings.tailnetSummarySegments
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.common.InfinityMetaLine

internal data class AgentReachActions(
    /** 所在页面无法跳转设置时为 null，Tailscale 行只显示状态。 */
    val onOpenTailscale: (() -> Unit)? = null,
    /** 非 null 时 Linux 行可点按，进入 Linux 环境页安装、修复或开关。 */
    val onOpenLinux: (() -> Unit)? = null,
    /** 非 null 时“未启用”一行带“设置”，打开 Termux 与 SSH 所在的工具设置。 */
    val onOpenToolSettings: (() -> Unit)? = null,
)

/**
 * 会话的“智能体可达范围”面板，从工作区选择器顶部的链接打开；[executionMode] 为会话保存的执行模式原值。
 * [workspaceKey] 变化（切换了工作区）时重新解析工作区。
 */
@Composable
internal fun AgentReachSheet(
    sessionId: String,
    executionMode: String?,
    onDismiss: () -> Unit,
    onOpenTailscaleSettings: (() -> Unit)? = null,
    workspaceKey: Any? = null,
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: AgentReachViewModel = viewModel(
        key = "agent-reach-$sessionId",
        factory = AgentReachViewModel.factory(application, sessionId),
    )
    LaunchedEffect(viewModel, workspaceKey) { viewModel.refresh() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runMode by viewModel.runMode.collectAsStateWithLifecycle()
    val linuxNavigation = com.promenar.infinity.ui.linux.LocalLinuxNavigation.current
    InfinityBottomSheet(
        show = true,
        onDismiss = onDismiss,
        title = stringResource(R.string.agent_reach_title),
        height = InfinitySheetHeight.Large,
    ) {
        AgentReachContent(
            state = state.copy(executionMode = ExecutionModeCodec.parseOrWorkspace(executionMode)),
            runMode = runMode,
            actions = AgentReachActions(
                onOpenTailscale = onOpenTailscaleSettings?.let { open -> { onDismiss(); open() } },
                onOpenLinux = linuxNavigation?.let { navigation -> { onDismiss(); navigation.openEnvironment() } },
            ),
        )
    }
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
) {
    val mode = reachRunMode(runMode, state.backends)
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
        NetworkSection(state, actions, mode, networkDetailsExpanded)
    }
}

internal fun SessionRunMode.toNetworkRunMode(): NetworkRunMode = when (this) {
    SessionRunMode.LINUX -> NetworkRunMode.LINUX
    SessionRunMode.BUILTIN -> NetworkRunMode.BUILTIN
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
                    stringResource(if (mode == SessionRunMode.LINUX) R.string.agent_reach_run_mode_linux else R.string.agent_reach_run_mode_builtin),
                    Modifier.testTag("agent_reach_run_mode"),
                )
                ReachPill(
                    stringResource(
                        when (state.executionMode) {
                            ExecutionMode.WORKSPACE -> R.string.agent_reach_permission_workspace
                            ExecutionMode.FULL_ACCESS -> R.string.agent_reach_permission_full_access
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
                                is SessionWorkspaceUi.Unavailable -> workspace.name ?: stringResource(R.string.workspace_missing_name)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    val traits = workspace.traits
                    val subtitle = when (workspace) {
                        is SessionWorkspaceUi.Unavailable -> workspace.reason.ifBlank { stringResource(R.string.agent_reach_workspace_unavailable) }
                        else -> traits?.let {
                            stringResource(
                                R.string.agent_reach_workspace_storage,
                                workspaceStorageLabel((workspace as? SessionWorkspaceUi.Directory)?.kind),
                                stringResource(if (it.backedUp) R.string.workspace_tag_backed_up else R.string.workspace_tag_not_backed_up),
                            )
                        }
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
private fun monospaceArgument(template: Int, argument: String): AnnotatedString {
    val text = stringResource(template, argument)
    val start = text.indexOf(argument)
    return buildAnnotatedString {
        append(text)
        if (start >= 0) addStyle(SpanStyle(fontFamily = InfinityMonospace), start, start + argument.length)
    }
}

@Composable
private fun PathSection(state: AgentReachState, mode: SessionRunMode) {
    val linux = mode == SessionRunMode.LINUX
    InfinitySettingsSection(
        title = stringResource(R.string.agent_reach_section_paths),
        linkedFooter = if (linux) AnnotatedString(stringResource(R.string.agent_reach_paths_footer_linux))
        else monospaceArgument(R.string.agent_reach_paths_footer_builtin, "\$INFINITY_WORKSPACE"),
    ) {
        reachPaths(mode, state.workspace, state.mounts).forEach { entry ->
            when (entry.kind) {
                ReachPathKind.WORKSPACE -> ReachRow(
                    title = stringResource(R.string.agent_reach_path_workspace),
                    subtitle = stringResource(R.string.agent_reach_path_workspace_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_workspace"),
                )
                ReachPathKind.SESSION -> ReachRow(
                    title = privateWorkspaceLabel(),
                    subtitle = stringResource(R.string.agent_reach_path_session_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_session"),
                )
                ReachPathKind.MOUNT -> {
                    val mount = checkNotNull(entry.mount)
                    val attributes = listOfNotNull(
                        if (mount.knowledgeBase) null
                        else stringResource(if (mount.source == ReachMountSource.PATH) R.string.agent_reach_mount_path else R.string.agent_reach_mount_saf),
                        stringResource(if (mount.commandAccessible) R.string.agent_reach_mount_access_commands else R.string.agent_reach_mount_access_files_only),
                        if (mount.unavailable) stringResource(R.string.agent_reach_mount_unavailable) else null,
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
                    title = stringResource(R.string.agent_reach_path_skills),
                    subtitle = stringResource(R.string.agent_reach_path_skills_desc),
                    path = entry.path,
                    modifier = Modifier.testTag("agent_reach_path_skills"),
                )
            }
        }
    }
}

@Composable
private fun RunnerSection(state: AgentReachState, mode: SessionRunMode, actions: AgentReachActions) {
    val runners = reachRunners(mode, state.backends)
    val traits = state.workspace.traits
    InfinitySettingsSection(
        title = stringResource(R.string.agent_reach_section_backends),
        footer = stringResource(R.string.permanent_delete_command_footer),
    ) {
        runners.shown.forEach { backend ->
            val ready = backend.status == ReachBackendStatus.READY
            val (icon, title) = when (backend.kind) {
                ReachBackendKind.LINUX -> Icons.Rounded.Terminal to R.string.agent_reach_runner_linux
                ReachBackendKind.BUILTIN -> Icons.Rounded.Terminal to R.string.agent_reach_runner_builtin
                ReachBackendKind.SANDBOX -> Icons.Rounded.Code to R.string.agent_reach_runner_sandbox
                ReachBackendKind.TERMUX -> Icons.Rounded.PhoneAndroid to R.string.agent_reach_runner_termux
                ReachBackendKind.SSH -> Icons.Rounded.Dns to R.string.agent_reach_runner_ssh
            }
            val scope = when (backend.kind) {
                ReachBackendKind.LINUX -> stringResource(R.string.agent_reach_runner_linux_scope)
                ReachBackendKind.BUILTIN -> stringResource(R.string.agent_reach_backend_builtin_scope)
                ReachBackendKind.SANDBOX -> stringResource(R.string.agent_reach_backend_sandbox_scope)
                ReachBackendKind.TERMUX -> stringResource(
                    if (traits?.termuxVisible == true) R.string.agent_reach_backend_termux_scope_shared else R.string.agent_reach_backend_termux_scope,
                )
                ReachBackendKind.SSH -> stringResource(R.string.agent_reach_backend_ssh_scope)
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
            val openLinux = actions.onOpenLinux.takeIf { backend.kind == ReachBackendKind.LINUX && !backend.status.isUnavailable() }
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
            ReachNoteRow(stringResource(R.string.agent_reach_runners_linux_omits), Modifier.testTag("agent_reach_runners_linux_omits"))
        }
        if (runners.inactive.isNotEmpty()) {
            val names = runners.inactive.map { kind ->
                stringResource(if (kind == ReachBackendKind.TERMUX) R.string.agent_reach_runner_termux else R.string.agent_reach_runner_ssh)
            }
            ReachNoteRow(
                text = stringResource(R.string.agent_reach_runners_inactive, names.joinToString(stringResource(R.string.agent_reach_list_separator))),
                modifier = Modifier.testTag("agent_reach_runners_inactive"),
                action = actions.onOpenToolSettings?.let { open -> stringResource(R.string.agent_reach_runners_settings) to open },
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
        pluralStringResource(R.plurals.agent_reach_ssh_hosts, backend.count, backend.count)
    } else stringResource(R.string.agent_reach_status_ready)
    ReachBackendStatus.SHELL_ONLY -> stringResource(R.string.agent_reach_status_shell_only)
    ReachBackendStatus.JS_ONLY -> stringResource(R.string.agent_reach_status_js_only)
    ReachBackendStatus.DISABLED -> stringResource(R.string.agent_reach_status_disabled)
    ReachBackendStatus.NOT_INSTALLED -> stringResource(R.string.settings_termux_not_installed)
    ReachBackendStatus.PERMISSION_REQUIRED -> stringResource(R.string.settings_termux_permission_required)
    ReachBackendStatus.UNSUPPORTED_VERSION -> stringResource(R.string.settings_termux_unsupported_version)
    ReachBackendStatus.NO_HOSTS -> stringResource(R.string.agent_reach_status_no_hosts)
    ReachBackendStatus.LOADING -> stringResource(R.string.settings_status_loading)
    ReachBackendStatus.INSTALLING -> stringResource(R.string.linux_reach_installing)
    ReachBackendStatus.BROKEN -> stringResource(R.string.linux_reach_broken)
    ReachBackendStatus.UNAVAILABLE -> stringResource(R.string.linux_reach_unavailable)
    ReachBackendStatus.CHANNEL_UNAVAILABLE -> stringResource(R.string.ux2_unavailable_linux_environment_channel)
}

private fun ReachBackendStatus.isUnavailable(): Boolean =
    this == ReachBackendStatus.UNAVAILABLE || this == ReachBackendStatus.CHANNEL_UNAVAILABLE

@Composable
private fun ApprovalSection(state: AgentReachState) {
    InfinitySettingsSection(
        title = stringResource(R.string.agent_reach_section_approval),
        footer = stringResource(R.string.agent_reach_approval_footer),
    ) {
        InfinitySettingsRowLayout(
            title = stringResource(
                when (state.executionMode) {
                    ExecutionMode.WORKSPACE -> R.string.common_mode_workspace
                    ExecutionMode.FULL_ACCESS -> R.string.common_mode_full_access
                },
            ),
            subtitle = stringResource(
                when (state.executionMode) {
                    ExecutionMode.WORKSPACE -> R.string.common_mode_workspace_desc
                    ExecutionMode.FULL_ACCESS -> R.string.common_mode_full_access_desc
                },
            ),
            icon = Icons.Rounded.VerifiedUser,
            subtitleMaxLines = 3,
            modifier = Modifier.testTag("agent_reach_mode"),
        )
    }
}

/** 按目标分四行说明能连到哪里；原来的工具 × 目标总表收进默认折叠的“各工具明细”。 */
@Composable
private fun NetworkSection(state: AgentReachState, actions: AgentReachActions, mode: SessionRunMode, detailsInitiallyExpanded: Boolean) {
    InfinitySettingsSection(title = stringResource(R.string.agent_reach_section_network)) {
        val network = state.network
        if (network == null) {
            InfinitySettingsRowLayout(title = stringResource(R.string.settings_status_loading))
            return@InfinitySettingsSection
        }
        ReachRow(
            title = stringResource(R.string.network_target_public),
            subtitle = stringResource(R.string.agent_reach_network_public),
            modifier = Modifier.testTag("agent_reach_network_public"),
        )
        ReachRow(
            title = stringResource(R.string.agent_reach_network_lan),
            subtitle = stringResource(R.string.agent_reach_network_direct),
            modifier = Modifier.testTag("agent_reach_network_lan"),
        )
        ReachRow(
            title = stringResource(R.string.network_tailnet_title),
            subtitle = null,
            subtitleSegments = tailnetSummarySegments(network),
            onClick = actions.onOpenTailscale,
            modifier = Modifier.testTag("agent_reach_network_tailnet"),
        )
        ReachRow(
            title = stringResource(R.string.agent_reach_network_configured),
            subtitle = stringResource(R.string.agent_reach_network_configured_desc),
            modifier = Modifier.testTag("agent_reach_network_configured"),
        )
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
                stringResource(R.string.agent_reach_network_details),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp).rotate(rotation), MaterialTheme.colorScheme.primary)
        }
        AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            NetworkAccessRows(network, runMode = mode.toNetworkRunMode())
        }
    }
}
