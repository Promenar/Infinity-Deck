package com.promenar.infinity.ui.linux.terminal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.linux.LinuxTerminalLocation
import com.promenar.infinity.domain.linux.LinuxUnavailableReason
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityFloatingActionButton
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityMarqueeLine
import com.promenar.infinity.ui.common.InfinityMarqueeText
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityPageLayout
import com.promenar.infinity.ui.common.InfinityRetryButton
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors

/**
 * 本地 Linux 终端页。
 *
 * @param request 非 null 时进入页面即新开一个会话（可带自动输入的命令）；null 时展示已有会话，没有会话则在 `/root` 新开一个。
 * @param onOpenEnvironment 环境未就绪时“前往 Linux 环境”按钮的回调。
 */
@Composable
fun LinuxTerminalScreen(
    request: LinuxTerminalRequest?,
    onBack: () -> Unit,
    onOpenEnvironment: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val viewModel: LinuxTerminalViewModel = viewModel(key = "linux-terminal", factory = LinuxTerminalViewModel.factory(app, request))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val bridge = rememberTerminalBridge()

    LinuxTerminalContent(
        state = state,
        atBottom = bridge.atBottom,
        onBack = onBack,
        onOpenEnvironment = onOpenEnvironment,
        onNewTerminal = viewModel::openNew,
        onRetry = viewModel::retryOpen,
        onSelect = viewModel::select,
        onClose = viewModel::close,
        onKey = viewModel::sendKey,
        onToggleCtrl = viewModel::toggleCtrl,
        onToggleAlt = viewModel::toggleAlt,
        onToggleKeyboard = { visible -> if (visible) bridge.hideKeyboard() else bridge.showKeyboard() },
        onScrollToBottom = bridge::scrollToBottom,
        onHardwareKey = bridge::redirectKey,
        shellPane = { sessionId, modifier ->
            LocalTerminalPane(
                sessionId = sessionId,
                terminals = viewModel.terminals,
                bridge = bridge,
                readControl = viewModel::consumeCtrl,
                readAlt = viewModel::consumeAlt,
                modifier = modifier,
            )
        },
    )
}

/**
 * 无状态界面。[shellPane] 渲染真实终端视图；截图预览中传入示例文本占位。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinuxTerminalContent(
    state: LinuxTerminalUiState,
    atBottom: Boolean,
    onBack: () -> Unit,
    onOpenEnvironment: () -> Unit,
    onNewTerminal: () -> Unit,
    onRetry: () -> Unit,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onKey: (TerminalExtraKey) -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleKeyboard: (visible: Boolean) -> Unit,
    onScrollToBottom: () -> Unit,
    shellPane: @Composable (sessionId: String, modifier: Modifier) -> Unit,
    imeVisible: Boolean = WindowInsets.isImeVisible,
    /** 终端页签打开时，页面其它控件持有焦点期间收到的硬件按键；返回 true 表示已转交终端。 */
    onHardwareKey: (android.view.KeyEvent) -> Boolean = { false },
) {
    val selected = state.selectedTab
    var confirmClose by remember { mutableStateOf<TerminalTab.Shell?>(null) }
    // 只读任务页签自己管理滚动位置；切换页签时重置。
    val jobScroll = remember(selected?.key) { ScrollState(0) }
    var jobFollow by remember(selected?.key) { mutableStateOf(true) }

    InfinityPageLayout(
        title = stringResource(R.string.linux_terminal_title),
        subtitle = terminalSubtitle(state),
        onBack = onBack,
        scrollable = false,
        // 终端区尽量占满：主体只留左右边距和很窄的上下留白，键盘弹出时按键行紧贴键盘。
        bodyPadding = PaddingValues(
            start = InfinitySpacing.ScreenHorizontal,
            end = InfinitySpacing.ScreenHorizontal,
            top = InfinitySpacing.XSmall,
            bottom = InfinitySpacing.Small,
        ),
        // 焦点落在页头按钮等控件上时，硬件按键（含回车）先交给终端，不会点中返回。
        modifier = Modifier
            .testTag(UiTags.LINUX_TERMINAL_SCREEN)
            .onPreviewKeyEvent { event -> selected is TerminalTab.Shell && onHardwareKey(event.nativeKeyEvent) },
        actions = {
            if (state.ready) {
                InfinityIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.linux_terminal_new),
                    onClick = onNewTerminal,
                    enabled = !state.opening,
                    modifier = Modifier.testTag(UiTags.LINUX_TERMINAL_NEW),
                )
                if (selected != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.linux_terminal_close),
                        onClick = {
                            if (selected is TerminalTab.Shell && selected.info.running) confirmClose = selected else onClose(selected.key)
                        },
                        modifier = Modifier.testTag(UiTags.LINUX_TERMINAL_CLOSE),
                    )
                }
            }
        },
    ) {
        if (!state.ready) {
            EnvironmentNotReady(state.runtime, onOpenEnvironment)
            return@InfinityPageLayout
        }
        TabsRow(state, onSelect)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = InfinitySpacing.Small),
        ) {
            when (selected) {
                is TerminalTab.Shell -> Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    shellPane(selected.info.id, Modifier.fillMaxSize().padding(InfinitySpacing.XSmall))
                }
                is TerminalTab.AgentJob -> JobOutputPane(
                    text = state.jobTails[selected.job.id]?.text,
                    scrollState = jobScroll,
                    follow = jobFollow,
                    onFollowChange = { jobFollow = it },
                    modifier = Modifier.fillMaxSize(),
                )
                null -> OpeningOrFailed(state.opening, state.openFailed, onRetry)
            }
            val showBottom = when (selected) {
                is TerminalTab.Shell -> !atBottom
                is TerminalTab.AgentJob -> !jobFollow
                null -> false
            }
            if (showBottom) {
                InfinityFloatingActionButton(
                    icon = Icons.Rounded.KeyboardDoubleArrowDown,
                    contentDescription = stringResource(R.string.linux_terminal_bottom),
                    onClick = {
                        if (selected is TerminalTab.AgentJob) jobFollow = true else onScrollToBottom()
                    },
                    primary = false,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(InfinitySpacing.Medium)
                        .size(InfinitySpacing.MinimumTouchTarget)
                        .testTag(UiTags.LINUX_TERMINAL_BOTTOM),
                )
            }
        }
        when (selected) {
            is TerminalTab.Shell -> {
                if (!selected.info.running) ExitedBanner(selected, onClose)
                ExtraKeys(
                    modifiers = state.modifiers,
                    enabled = selected.info.running,
                    imeVisible = imeVisible,
                    onKey = onKey,
                    onToggleCtrl = onToggleCtrl,
                    onToggleAlt = onToggleAlt,
                    onToggleKeyboard = { onToggleKeyboard(imeVisible) },
                )
            }
            is TerminalTab.AgentJob -> {
                JobStatusLine(selected, state.jobTails[selected.job.id]?.truncated == true)
            }
            null -> Unit
        }
    }

    confirmClose?.let { target ->
        InfinityConfirmDialog(
            title = stringResource(R.string.linux_terminal_close_title, target.info.ordinal),
            message = stringResource(R.string.linux_terminal_close_message),
            confirmText = stringResource(R.string.linux_terminal_close_confirm),
            onConfirm = {
                onClose(target.key)
                confirmClose = null
            },
            onCancel = { confirmClose = null },
            onDismissRequest = { confirmClose = null },
            isDestructive = true,
        )
    }
}

@Composable
private fun terminalSubtitle(state: LinuxTerminalUiState): String? {
    // 目录与发行版已由 shell 提示符给出；副标题只标出绑定的会话工作区。
    val workspaceSessionId = when (val tab = state.selectedTab) {
        is TerminalTab.Shell -> (tab.info.location as? LinuxTerminalLocation.SessionWorkspace)?.sessionId
        is TerminalTab.AgentJob -> tab.job.sessionId
        null -> null
    } ?: return null
    return stringResource(
        R.string.linux_terminal_subtitle_workspace,
        state.sessionTitles[workspaceSessionId] ?: stringResource(R.string.linux_terminal_workspace_untitled),
    )
}

@Composable
private fun TabsRow(state: LinuxTerminalUiState, onSelect: (String) -> Unit) {
    // 单个页签没有切换意义；新开第二个会话后才显示页签行。
    if (state.tabs.size < 2) return
    val segments = state.tabs.map { tab ->
        when (tab) {
            is TerminalTab.Shell -> InfinitySegment(
                value = tab.key,
                label = stringResource(if (tab.info.running) R.string.linux_terminal_tab else R.string.linux_terminal_tab_exited, tab.info.ordinal),
                tag = UiTags.linuxTerminalTab(tab.info.id),
            )
            is TerminalTab.AgentJob -> InfinitySegment(
                value = tab.key,
                label = stringResource(R.string.linux_terminal_job_tab, tab.ordinal),
                tag = UiTags.linuxTerminalJobTab(tab.job.id),
                leading = {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(
                                if (tab.job.state == BackgroundJobState.RUNNING) MaterialTheme.infinityDomainColors.warning
                                else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            ),
                    )
                },
            )
        }
    }
    InfinitySegmentedControl(
        segments = segments,
        selected = state.selectedTab?.key,
        onSelect = onSelect,
        compact = true,
        contentPadding = PaddingValues(bottom = InfinitySpacing.XSmall),
    )
}

@Composable
private fun OpeningOrFailed(opening: Boolean, failed: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium, Alignment.CenterVertically),
    ) {
        if (failed && !opening) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.linux_terminal_open_failed), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            InfinityRetryButton(
                onClick = onRetry,
                text = stringResource(R.string.linux_terminal_retry),
                modifier = Modifier.testTag(UiTags.LINUX_TERMINAL_RETRY),
            )
        } else {
            InfinityCircularProgressIndicator(modifier = Modifier.size(InfinitySpacing.XLarge))
            Text(stringResource(R.string.linux_terminal_opening), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ColumnScope.EnvironmentNotReady(runtime: LinuxRuntimeState?, onOpenEnvironment: () -> Unit) {
    val (title, description) = when (runtime) {
        null -> R.string.linux_terminal_state_checking to null
        is LinuxRuntimeState.NotInstalled -> R.string.linux_terminal_state_not_installed to null
        is LinuxRuntimeState.Installing -> R.string.linux_terminal_state_installing to null
        is LinuxRuntimeState.InstallInterrupted -> R.string.linux_terminal_state_interrupted to null
        is LinuxRuntimeState.Maintaining -> R.string.linux_terminal_state_maintaining to null
        is LinuxRuntimeState.Broken -> R.string.linux_terminal_state_broken to null
        is LinuxRuntimeState.Unavailable -> when (runtime.reason) {
            LinuxUnavailableReason.DISTRIBUTION -> R.string.linux_terminal_state_distribution to R.string.linux_terminal_state_distribution_desc
            LinuxUnavailableReason.UNSUPPORTED_ABI -> R.string.linux_terminal_state_abi to null
        }
        is LinuxRuntimeState.Ready -> R.string.linux_terminal_opening to null
    }
    val canOpenEnvironment = runtime != null && runtime !is LinuxRuntimeState.Unavailable
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().testTag(UiTags.LINUX_TERMINAL_EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium, Alignment.CenterVertically),
    ) {
        Icon(
            Icons.Rounded.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        description?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (canOpenEnvironment) {
            InfinityButton(
                text = stringResource(R.string.linux_terminal_open_environment),
                onClick = onOpenEnvironment,
                variant = InfinityButtonVariant.Primary,
                modifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(UiTags.LINUX_TERMINAL_OPEN_ENVIRONMENT),
            )
        }
    }
}

@Composable
private fun ExitedBanner(tab: TerminalTab.Shell, onClose: (String) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Small),
    ) {
        Row(
            modifier = Modifier.padding(start = InfinitySpacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tab.info.exitCode?.let { stringResource(R.string.linux_terminal_exited, it) }
                    ?: stringResource(R.string.linux_terminal_exited_unknown),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            InfinityIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.linux_terminal_close_confirm),
                onClick = { onClose(tab.key) },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun JobStatusLine(tab: TerminalTab.AgentJob, truncated: Boolean) {
    val job = tab.job
    val running = job.state == BackgroundJobState.RUNNING
    val status = when {
        running -> stringResource(R.string.linux_terminal_job_running, job.summary)
        job.exitCode != null -> stringResource(R.string.linux_terminal_job_ended, job.exitCode)
        else -> stringResource(R.string.linux_terminal_job_ended_unknown)
    }
    val modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.XSmall)
    // 运行中的命令摘要走 T1 慢速跑马灯；已结束状态保留静态展示。
    if (running) {
        if (truncated) {
            InfinityMarqueeLine(modifier = modifier) {
                InfinityMetaLine(
                    segments = listOf(status, stringResource(R.string.linux_terminal_job_truncated)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        } else {
            InfinityMarqueeText(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }
    } else if (truncated) {
        InfinityMetaLine(
            segments = listOf(status, stringResource(R.string.linux_terminal_job_truncated)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            modifier = modifier,
        )
    } else {
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
    }
}
