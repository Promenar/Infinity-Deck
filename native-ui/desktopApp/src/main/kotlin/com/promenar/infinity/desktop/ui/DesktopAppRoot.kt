package com.promenar.infinity.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.service.MacSeatbeltTier
import com.promenar.infinity.desktop.terminal.DesktopTerminalController
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class DesktopRootUiState(
    val workspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val inspectorVisible: Boolean = true,
    val commandPaletteOpen: Boolean = false,
)

internal data class DesktopVerificationOverrides(
    val chat: DesktopChatVerificationOverlay? = null,
    val sync: DesktopSyncVerificationOverlay? = null,
)

@Composable
internal fun DesktopAppRoot(
    graph: DesktopAppGraph,
    uiState: DesktopRootUiState,
    onUiStateChange: (DesktopRootUiState) -> Unit,
    terminal: DesktopTerminalController? = null,
    terminalError: String? = null,
    onStartOrRestartTerminal: (MacSeatbeltTier) -> Unit = {},
    interactiveTerminal: Boolean = false,
    nativeSidebar: Boolean = false,
    fixedTime: Float? = null,
    verificationOverrides: DesktopVerificationOverrides? = null,
    onSidebarBounds: (Rect) -> Unit = {},
    onDragRegions: (String) -> Unit = {},
) {
    val settings by graph.settingsStore.state.collectAsState()
    val themePrefs = remember(settings) { settings.toThemePreferences() }
    val scope = rememberCoroutineScope()
    var noticeText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(noticeText) {
        if (noticeText != null) {
            delay(3600)
            noticeText = null
        }
    }

    InfinityTheme(
        darkTheme = settings.darkMode,
        preferences = themePrefs,
    ) {
        val scheme = MaterialTheme.colorScheme
        val reduce = LocalDesktopReduceMotion.current
        val density = LocalDensity.current.density

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (nativeSidebar && settings.frostedSidebar) Color.Transparent else scheme.background)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && uiState.commandPaletteOpen) {
                        onUiStateChange(uiState.copy(commandPaletteOpen = false))
                        true
                    } else false
                }
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInWindow()
                    val width = bounds.width / density
                    // 顶部 52pt 区域允许拖动窗口，红绿灯（0..88）及右侧操作区保留原生事件。
                    onDragRegions("0,0,$width,52|0,0,88,52;${(width - 420).coerceAtLeast(88f)},0,420,52")
                },
        ) {
            Row(Modifier.fillMaxSize()) {
                // 最左侧 68dp macOS 原生毛玻璃 NavigationRail（严格匹配 macos-desktop-v1.html）
                DesktopNavigationRail(
                    selectedWorkspace = uiState.workspace,
                    darkMode = settings.darkMode,
                    frosted = nativeSidebar && settings.frostedSidebar,
                    onSelectWorkspace = { ws ->
                        onUiStateChange(uiState.copy(workspace = ws, commandPaletteOpen = false))
                    },
                    onOpenCommands = {
                        onUiStateChange(uiState.copy(commandPaletteOpen = true))
                    },
                    onToggleDark = {
                        scope.launch { graph.settingsStore.setDarkMode(!settings.darkMode) }
                    },
                    modifier = Modifier
                        .width(68.dp)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            onSidebarBounds(
                                Rect(
                                    left = b.left / density,
                                    top = b.top / density,
                                    right = (b.left + b.width + 272f * density) / density,
                                    bottom = b.bottom / density,
                                ),
                            )
                        },
                )
                DesktopVerticalDivider()

                // 主工作区容器
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedContent(
                        targetState = uiState.workspace,
                        transitionSpec = {
                            if (reduce) EnterTransition.None togetherWith ExitTransition.None
                            else fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                        },
                    ) { workspace ->
                        when (workspace) {
                            DesktopWorkspace.CHAT -> DesktopChatWorkspace(
                                graph = graph,
                                inspectorVisible = uiState.inspectorVisible,
                                onToggleInspector = { onUiStateChange(uiState.copy(inspectorVisible = !uiState.inspectorVisible)) },
                                onOpenCommandPalette = { onUiStateChange(uiState.copy(commandPaletteOpen = true)) },
                                onShowNotice = { noticeText = it },
                                terminal = terminal,
                                terminalError = terminalError,
                                onStartOrRestartTerminal = onStartOrRestartTerminal,
                                interactiveTerminal = interactiveTerminal,
                                fixedTime = fixedTime,
                                verificationOverlay = verificationOverrides?.chat,
                            )

                            DesktopWorkspace.THEATER -> DesktopTheaterWorkspace(
                                graph = graph,
                                onShowNotice = { noticeText = it },
                            )

                            DesktopWorkspace.RECORDING -> DesktopRecordingWorkspace(
                                graph = graph,
                                onShowNotice = { noticeText = it },
                            )

                            DesktopWorkspace.SYNC -> DesktopSyncWorkspace(
                                graph = graph,
                                onShowNotice = { noticeText = it },
                                verificationOverlay = verificationOverrides?.sync,
                            )

                            DesktopWorkspace.SETTINGS -> DesktopSettingsWorkspace(
                                graph = graph,
                                onNavigateToSync = { onUiStateChange(uiState.copy(workspace = DesktopWorkspace.SYNC)) },
                                onShowNotice = { noticeText = it },
                            )
                        }
                    }
                }
            }

            // 全局提示胶囊（底部居中浮层）
            AnimatedVisibility(
                visible = noticeText != null,
                enter = if (reduce) EnterTransition.None else fadeIn(tween(140)),
                exit = if (reduce) ExitTransition.None else fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            ) {
                noticeText?.let { text ->
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), shape)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        DesktopOneLine(text, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // 全局 ⌘K 命令面板
            if (uiState.commandPaletteOpen) {
                DesktopCommandPaletteOverlay(
                    graph = graph,
                    onDismiss = { onUiStateChange(uiState.copy(commandPaletteOpen = false)) },
                    onSelectWorkspace = { ws ->
                        onUiStateChange(uiState.copy(workspace = ws, commandPaletteOpen = false))
                    },
                    onSelectChatSession = { sessionId ->
                        graph.chatService.selectSession(sessionId)
                        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false))
                    },
                    onSelectTheaterRoom = { roomId ->
                        scope.launch { graph.theaterService.selectRoom(roomId) }
                        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.THEATER, commandPaletteOpen = false))
                    },
                    onToggleDark = {
                        scope.launch { graph.settingsStore.setDarkMode(!settings.darkMode) }
                        onUiStateChange(uiState.copy(commandPaletteOpen = false))
                    },
                    onToggleInspector = {
                        onUiStateChange(uiState.copy(inspectorVisible = !uiState.inspectorVisible, commandPaletteOpen = false))
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopNavigationRail(
    selectedWorkspace: DesktopWorkspace,
    darkMode: Boolean,
    frosted: Boolean,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onOpenCommands: () -> Unit,
    onToggleDark: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (frosted) scheme.surfaceContainerLowest.copy(alpha = 0.55f) else scheme.surfaceContainerLowest

    Column(
        modifier = modifier
            .background(bg)
            .padding(top = 48.dp, bottom = 14.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DesktopBrandMark(Modifier.size(38.dp))
        Spacer(Modifier.height(4.dp))

        val primaryWorkspaces = listOf(
            DesktopWorkspace.CHAT to Icons.Rounded.ChatBubbleOutline,
            DesktopWorkspace.THEATER to Icons.Rounded.Theaters,
            DesktopWorkspace.RECORDING to Icons.Rounded.MicNone,
            DesktopWorkspace.SYNC to Icons.Rounded.Sync,
        )
        primaryWorkspaces.forEach { (ws, icon) ->
            RailItem(
                icon = icon,
                label = ws.label,
                selected = selectedWorkspace == ws,
                onClick = { onSelectWorkspace(ws) },
            )
        }

        Spacer(Modifier.weight(1f))

        DesktopIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = "快速跳转 ⌘K",
            size = 34.dp,
            onClick = onOpenCommands,
        )
        DesktopIconButton(
            icon = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = if (darkMode) "切换浅色云白" else "切换深色黑曜石",
            size = 34.dp,
            onClick = onToggleDark,
        )
        RailItem(
            icon = Icons.Rounded.Settings,
            label = DesktopWorkspace.SETTINGS.label,
            selected = selectedWorkspace == DesktopWorkspace.SETTINGS,
            onClick = { onSelectWorkspace(DesktopWorkspace.SETTINGS) },
        )
    }
}

@Composable
private fun RailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        selected -> scheme.primary.copy(alpha = 0.16f)
        hovered -> scheme.surfaceContainerHigh
        else -> Color.Transparent
    }
    val border = if (selected) scheme.primary.copy(alpha = 0.42f) else Color.Transparent
    val tint = if (selected) scheme.primary else scheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .hoverable(interaction)
            .semantics {
                this.selected = selected
                this.contentDescription = label
            }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        DesktopOneLine(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun DesktopCommandPaletteOverlay(
    graph: DesktopAppGraph,
    onDismiss: () -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onSelectChatSession: (String) -> Unit,
    onSelectTheaterRoom: (String) -> Unit,
    onToggleDark: () -> Unit,
    onToggleInspector: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sessions by graph.chatService.sessions.collectAsState()
    val rooms by graph.theaterService.rooms.collectAsState()
    var query by remember { mutableStateOf("") }

    val commands = remember(query, sessions, rooms) {
        val base = listOf(
            Triple("切换到：对话工作区", "⌘1") { onSelectWorkspace(DesktopWorkspace.CHAT) },
            Triple("切换到：剧场工作区", "⌘2") { onSelectWorkspace(DesktopWorkspace.THEATER) },
            Triple("切换到：离线录音工作区", "⌘3") { onSelectWorkspace(DesktopWorkspace.RECORDING) },
            Triple("切换到：跨设备同步工作区", "⌘4") { onSelectWorkspace(DesktopWorkspace.SYNC) },
            Triple("切换到：应用设置", "⌘5") { onSelectWorkspace(DesktopWorkspace.SETTINGS) },
            Triple("切换深色黑曜石 / 浅色云白主题", "⌘⇧D", onToggleDark),
            Triple("展开 / 收起右侧检视器", "⌘⌥I", onToggleInspector),
        )
        val sessionCmds = sessions.take(5).map { s ->
            Triple("会话 · ${s.title}", s.agentName) { onSelectChatSession(s.id) }
        }
        val roomCmds = rooms.take(5).map { r ->
            Triple("剧场房间 · ${r.title}", "${r.presentCount} 在场") { onSelectTheaterRoom(r.id) }
        }
        val all = base + sessionCmds + roomCmds
        if (query.isBlank()) all else all.filter { it.first.contains(query, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.scrim.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.TopCenter,
    ) {
        DesktopCard(
            modifier = Modifier
                .padding(top = 84.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {},
            tint = scheme.surfaceContainerLow,
            cornerRadius = 20.dp,
        ) {
            DesktopTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "快速跳转工作区、会话或剧场房间...",
                leadingIcon = Icons.Rounded.Search,
            )
            DesktopHairline()
            commands.take(9).forEach { (title, shortcut, action) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = action)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DesktopOneLine(title, Modifier.weight(1f))
                    DesktopBadge(shortcut, mono = true)
                }
            }
        }
    }
}
