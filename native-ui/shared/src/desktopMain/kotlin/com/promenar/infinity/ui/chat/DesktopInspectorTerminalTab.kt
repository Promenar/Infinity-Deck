package com.promenar.infinity.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.nativebridge.MacPtySession
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalCanvas
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.desktop.terminal.DesktopTerminalKeys
import com.promenar.infinity.desktop.terminal.TerminalKey
import com.promenar.infinity.desktop.terminal.TerminalModifiers
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_clear
import com.promenar.infinity.resources.desktop_copy
import com.promenar.infinity.resources.linux_terminal_exited
import com.promenar.infinity.resources.linux_terminal_exited_unknown
import com.promenar.infinity.resources.linux_terminal_open_failed
import com.promenar.infinity.resources.linux_terminal_opening
import com.promenar.infinity.resources.linux_terminal_retry
import com.promenar.infinity.resources.linux_terminal_subtitle_workspace
import com.promenar.infinity.resources.linux_terminal_title
import com.promenar.infinity.resources.ssh_open_terminal
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private sealed interface DesktopInspectorTerminalState {
    data object Idle : DesktopInspectorTerminalState
    data object Starting : DesktopInspectorTerminalState
    data class Running(val controller: DesktopTerminalController) : DesktopInspectorTerminalState
    data class Failed(val message: String?) : DesktopInspectorTerminalState
}

private class DesktopTerminalLifecycleGuard {
    val disposed = AtomicBoolean(false)
    val generation = AtomicLong(0L)
}

/**
 * macOS 桌面端检视器第 8 页签（Terminal）：
 * - 初始未启动时仅展示干净空态与“打开终端”按钮，不输出任何硬编码示例命令行内容；
 * - 启动后直连真实 [MacPtySession]（绑定当前会话工作区目录并通过 `MacSeatbeltProfileBuilder` 沙箱执行；
 *   未绑定显式工作区回退至 `$HOME` 时自动降级为 [MacSeatbeltTier.READ_ONLY]，禁止放开主目录写入）
 *   以及 [DesktopTerminalController] / `DesktopTerminalBuffer` / [DesktopTerminalCanvas] / [DesktopTerminalKeys]；
 * - 支持真实交互键入、Ctrl+C 中断、清屏（Ctrl+L）、复制终端输出、重启会话与视口行列同步，并在销毁竞态下零泄漏回收 PTY 与子进程。
 */
@Composable
internal fun DesktopInspectorTerminalTab(
    workspaceDir: File? = null,
    workspaceLabel: String? = null,
    seatbeltTier: MacSeatbeltTier = MacSeatbeltTier.WORKSPACE_WRITE,
    modifier: Modifier = Modifier,
) {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val hasExplicitWorkspace = workspaceDir != null
    val resolvedDir = remember(workspaceDir?.path) {
        workspaceDir ?: File(System.getProperty("user.home"))
    }
    val effectiveSeatbeltTier = remember(hasExplicitWorkspace, seatbeltTier) {
        if (hasExplicitWorkspace) seatbeltTier else MacSeatbeltTier.READ_ONLY
    }
    val dirDisplayName = remember(resolvedDir.path, workspaceLabel) {
        workspaceLabel?.takeIf { it.isNotBlank() } ?: resolvedDir.name.ifBlank { resolvedDir.path }
    }

    val sessionScopeKey = remember(hasExplicitWorkspace, resolvedDir.path, effectiveSeatbeltTier) {
        "$hasExplicitWorkspace:${resolvedDir.path}:$effectiveSeatbeltTier"
    }
    val lifecycleGuard = remember(sessionScopeKey) { DesktopTerminalLifecycleGuard() }
    var state by remember(sessionScopeKey) { mutableStateOf<DesktopInspectorTerminalState>(DesktopInspectorTerminalState.Idle) }
    var activeController by remember(sessionScopeKey) { mutableStateOf<DesktopTerminalController?>(null) }

    fun releaseActiveController() {
        val current = activeController
        activeController = null
        if (current != null) {
            runCatching { current.close() }
        }
    }

    fun startOrRestartSession() {
        val generation = lifecycleGuard.generation.incrementAndGet()
        releaseActiveController()
        state = DesktopInspectorTerminalState.Starting
        scope.launch {
            var spawnedController: DesktopTerminalController? = null
            try {
                val spawned = withContext(Dispatchers.IO + NonCancellable) {
                    runCatching {
                        if (hasExplicitWorkspace && !resolvedDir.exists()) {
                            resolvedDir.mkdirs()
                        }
                        val session = MacPtySession.spawn(
                            argv = listOf("/bin/zsh", "-f"),
                            workspaceDir = resolvedDir,
                            cols = 80,
                            rows = 24,
                            tier = effectiveSeatbeltTier,
                        )
                        val controller = DesktopTerminalController(session = session, cols = 80, rows = 24)
                        if (lifecycleGuard.disposed.get() || lifecycleGuard.generation.get() != generation) {
                            runCatching { controller.close() }
                            null
                        } else {
                            controller
                        }
                    }
                }
                val ready = spawned.getOrNull()
                spawnedController = ready
                if (!isActive || lifecycleGuard.disposed.get() || lifecycleGuard.generation.get() != generation) {
                    ready?.let { runCatching { it.close() } }
                    spawnedController = null
                    return@launch
                }
                spawned.fold(
                    onSuccess = { controller ->
                        if (controller != null) {
                            activeController = controller
                            spawnedController = null
                            state = DesktopInspectorTerminalState.Running(controller)
                        }
                    },
                    onFailure = { error ->
                        state = DesktopInspectorTerminalState.Failed(error.message)
                    },
                )
            } catch (cancelled: CancellationException) {
                spawnedController?.let { runCatching { it.close() } }
                throw cancelled
            }
        }
    }

    DisposableEffect(lifecycleGuard) {
        onDispose {
            lifecycleGuard.disposed.set(true)
            lifecycleGuard.generation.incrementAndGet()
            releaseActiveController()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(ChatInspectorTags.TERMINAL_BODY),
    ) {
        when (val current = state) {
            DesktopInspectorTerminalState.Idle -> {
                DesktopTerminalEmptyState(
                    workspaceName = dirDisplayName,
                    workspacePath = resolvedDir.path,
                    onStart = ::startOrRestartSession,
                )
            }
            DesktopInspectorTerminalState.Starting -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = InfinitySpacing.XLarge),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    InfinityCircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.height(InfinitySpacing.Medium))
                    Text(
                        text = stringResource(Res.string.linux_terminal_opening),
                        style = InfinityTypography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            is DesktopInspectorTerminalState.Failed -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = InfinitySpacing.XLarge),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(InfinitySpacing.Medium))
                    Text(
                        text = stringResource(Res.string.linux_terminal_open_failed),
                        style = InfinityTypography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    val detail = current.message?.takeIf { it.isNotBlank() }
                    if (detail != null) {
                        Spacer(Modifier.height(InfinitySpacing.XSmall))
                        Text(
                            text = detail,
                            style = InfinityTypography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(InfinitySpacing.Large))
                    InfinityButton(
                        text = stringResource(Res.string.linux_terminal_retry),
                        onClick = ::startOrRestartSession,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_RESTART),
                    )
                }
            }
            is DesktopInspectorTerminalState.Running -> {
                DesktopTerminalActiveSession(
                    controller = current.controller,
                    workspaceName = dirDisplayName,
                    onCopyOutput = { uiActions.copyToClipboard(current.controller.copyText()) },
                    onRestart = ::startOrRestartSession,
                )
            }
        }
    }
}

@Composable
private fun DesktopTerminalEmptyState(
    workspaceName: String,
    workspacePath: String,
    onStart: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = InfinitySpacing.XLarge)
            .testTag(ChatInspectorTags.TERMINAL_EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.height(InfinitySpacing.Medium))
        Text(
            text = stringResource(Res.string.linux_terminal_title),
            style = InfinityTypography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(InfinitySpacing.XSmall))
        Text(
            text = stringResource(Res.string.linux_terminal_subtitle_workspace, workspaceName),
            style = InfinityTypography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(InfinitySpacing.XSmall))
        Surface(
            shape = InfinityShapeTokens.Chip,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            InfinityScrollingLine(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = workspacePath,
                    style = InfinityTypography.bodySmall.copy(fontFamily = InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Spacer(Modifier.height(InfinitySpacing.Large))
        InfinityButton(
            text = stringResource(Res.string.ssh_open_terminal),
            onClick = onStart,
            variant = InfinityButtonVariant.Primary,
            size = InfinityButtonSize.Standard,
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_START),
        )
    }
}

@Composable
private fun DesktopTerminalActiveSession(
    controller: DesktopTerminalController,
    workspaceName: String,
    onCopyOutput: () -> Unit,
    onRestart: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val alive by controller.isAlive.collectAsState()
    val title by controller.title.collectAsState()
    val exitCode by controller.exitCode.collectAsState()
    val failure by controller.failure.collectAsState()
    val headerLabel = title.takeIf { it.isNotBlank() }
        ?: stringResource(Res.string.linux_terminal_subtitle_workspace, workspaceName)

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (alive) domain.success else scheme.outline, CircleShape),
            )
            InfinityScrollingLine(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    text = headerLabel,
                    style = InfinityTypography.labelMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            InfinityPillButton(
                text = "Ctrl+C",
                onClick = {
                    val bytes = DesktopTerminalKeys.encode(TerminalKey.C, TerminalModifiers(ctrl = true))
                    if (bytes != null) controller.sendInput(bytes)
                },
                enabled = alive,
                compact = true,
                modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_CTRL_C),
            )
            InfinityIconButton(
                onClick = {
                    val bytes = DesktopTerminalKeys.encode(TerminalKey.L, TerminalModifiers(ctrl = true))
                    if (bytes != null) controller.sendInput(bytes)
                },
                enabled = alive,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.common_cd_clear),
                modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_CLEAR),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            InfinityIconButton(
                onClick = onCopyOutput,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.desktop_copy),
                modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_COPY),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
            InfinityIconButton(
                onClick = onRestart,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Compact,
                contentDescription = stringResource(Res.string.linux_terminal_retry),
                modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_RESTART),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        DesktopTerminalCanvas(
            controller = controller,
            accessibleName = stringResource(Res.string.linux_terminal_title),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag(ChatInspectorTags.TERMINAL_CANVAS),
        )
        if (!alive) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
            val statusText = when {
                !failure.isNullOrBlank() -> failure.orEmpty()
                exitCode != null -> stringResource(Res.string.linux_terminal_exited, exitCode ?: 0)
                else -> stringResource(Res.string.linux_terminal_exited_unknown)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = statusText,
                    style = InfinityTypography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                InfinityPillButton(
                    text = stringResource(Res.string.linux_terminal_retry),
                    onClick = onRestart,
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                    modifier = Modifier.testTag(ChatInspectorTags.TERMINAL_EXITED_RESTART),
                )
            }
        }
    }
}
