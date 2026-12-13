package com.promenar.infinity.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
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
import java.io.File
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DESKTOP_NAV_RAIL_WIDTH_DP = 76f
private const val DESKTOP_SIDEBAR_WIDTH_DP = 272f
private const val DESKTOP_DIVIDER_WIDTH_DP = 1f
private const val DESKTOP_CHAT_INSPECTOR_WIDTH_DP = 364f
private const val DESKTOP_THEATER_INSPECTOR_WIDTH_DP = 368f
private const val DESKTOP_RECORDING_INSPECTOR_WIDTH_DP = 336f

internal data class DesktopRootUiState(
    val workspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val chatSidebarVisible: Boolean = true,
    val inspectorVisible: Boolean = true,
    val commandPaletteOpen: Boolean = false,
)

internal data class DesktopVerificationOverrides(
    val chat: DesktopChatVerificationOverlay? = null,
    val sync: DesktopSyncVerificationOverlay? = null,
)

/**
 * 依据当前工作区与各栏折叠状态计算 macOS 原生标题栏拖动热区（`drag|noDrag`）。
 *
 * 严格采用“仅对非交互标题空白区放行拖动”的白名单策略，避免覆盖：
 * - 左上角红绿灯（0..77pt）；
 * - 左栏操作按钮（+ 新对话 / + 新建 / 开始录音）及首条列表项；
 * - 中栏侧栏折叠钮、置顶/删除/检视器开关、试演/导演模式、录音操作组及同步操作钮；
 * - 右栏检视器分段页签与工具栏。
 */
internal fun buildDesktopDragRegionsSpec(
    windowWidthDp: Float,
    workspace: DesktopWorkspace,
    chatSidebarVisible: Boolean,
    inspectorVisible: Boolean,
    commandPaletteOpen: Boolean,
): String {
    if (windowWidthDp <= 0f || commandPaletteOpen) return "|"

    val dragRects = mutableListOf<String>()
    fun addDrag(x: Float, y: Float, width: Float, height: Float) {
        if (width >= 24f && height >= 16f) {
            dragRects += String.format(Locale.US, "%.1f,%.1f,%.1f,%.1f", x, y, width, height)
        }
    }

    val railEnd = DESKTOP_NAV_RAIL_WIDTH_DP + DESKTOP_DIVIDER_WIDTH_DP // 77pt
    val sidebarRight = railEnd + DESKTOP_SIDEBAR_WIDTH_DP // 349pt
    val hasSidebar = workspace != DesktopWorkspace.CHAT || chatSidebarVisible

    // 1. 左栏顶部纯标题空白区（避开右侧主操作按钮及下方紧邻控件）
    if (hasSidebar) {
        when (workspace) {
            DesktopWorkspace.CHAT -> {
                // 避开 93..125pt（侧栏局部折叠后的展开钮位置）与右侧「+ 新对话」按钮（保留 145pt 右安全区）
                val left = 136f
                val right = sidebarRight - 145f
                addDrag(left, 0f, right - left, 48f)
            }
            DesktopWorkspace.THEATER -> {
                // 避开右侧「+ 新建」按钮与 56pt 下方分段控件
                val left = railEnd + 4f
                val right = sidebarRight - 144f
                addDrag(left, 0f, right - left, 48f)
            }
            DesktopWorkspace.RECORDING -> {
                // 避开右侧「开始录音 / 停止 00:00」按钮
                val left = railEnd + 4f
                val right = sidebarRight - 172f
                addDrag(left, 0f, right - left, 48f)
            }
            DesktopWorkspace.LIBRARY -> {
                // 资料左栏采用 56dp 无按钮顶栏
                val left = railEnd + 4f
                val right = sidebarRight - 6f
                addDrag(left, 0f, right - left, 52f)
            }
            DesktopWorkspace.SETTINGS, DesktopWorkspace.SYNC -> {
                // 首条分类卡片自 y=50pt 起排，高度限制在 42pt 留出 8pt 安全间隙
                val left = railEnd + 4f
                val right = sidebarRight - 6f
                addDrag(left, 0f, right - left, 42f)
            }
        }
    }

    // 2. 中栏顶栏标题空白区（按工作区精确扣除左右交互按钮集群，绝不触碰右栏页签）
    val midLeft = if (hasSidebar) sidebarRight + DESKTOP_DIVIDER_WIDTH_DP else railEnd
    val midRight = when (workspace) {
        DesktopWorkspace.CHAT -> if (inspectorVisible) windowWidthDp - DESKTOP_CHAT_INSPECTOR_WIDTH_DP else windowWidthDp
        DesktopWorkspace.THEATER -> windowWidthDp - (DESKTOP_THEATER_INSPECTOR_WIDTH_DP + DESKTOP_DIVIDER_WIDTH_DP)
        DesktopWorkspace.RECORDING -> windowWidthDp - (DESKTOP_RECORDING_INSPECTOR_WIDTH_DP + DESKTOP_DIVIDER_WIDTH_DP)
        DesktopWorkspace.LIBRARY, DesktopWorkspace.SETTINGS, DesktopWorkspace.SYNC -> windowWidthDp
    }
    val (midLeftReserve, midRightReserve) = when (workspace) {
        // 左侧留 68pt 避开侧栏折叠按钮（16..48pt）；右侧留 256pt 避开置顶/管理菜单/检视器开关
        DesktopWorkspace.CHAT -> 68f to 256f
        // 右侧留 256pt 避开「试演」「导演模式」按钮
        DesktopWorkspace.THEATER -> 8f to 256f
        // 右侧留 536pt 避开「播放 / 离线转写 / 导出文稿 / 生成纪要 / 删除」按钮组
        DesktopWorkspace.RECORDING -> 8f to 536f
        // 右侧留 300pt 避开资料顶栏操作按钮
        DesktopWorkspace.LIBRARY -> 8f to 300f
        // 右侧留 340pt 避开倒计时徽章与同步码按钮
        DesktopWorkspace.SYNC -> 8f to 340f
        // 右侧留 320pt 避开设置顶栏状态徽章与操作按钮
        DesktopWorkspace.SETTINGS -> 8f to 320f
    }
    val midDragStart = midLeft + midLeftReserve
    val midDragEnd = midRight - midRightReserve
    addDrag(midDragStart, 0f, midDragEnd - midDragStart, 54f)

    // 显式保留红绿灯与导航轨区域为不可拖动，作为双重安全底线
    val noDrag = String.format(Locale.US, "0.0,0.0,%.1f,56.0", railEnd)
    return "${dragRects.joinToString(";")}|$noDrag"
}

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
    libraryContent: (@Composable () -> Unit)? = null,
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
        var rootWidthDp by remember { mutableFloatStateOf(0f) }
        var railBoundsDp by remember { mutableStateOf(Rect.Zero) }
        val sidebarExpanded = uiState.workspace != DesktopWorkspace.CHAT || uiState.chatSidebarVisible

        LaunchedEffect(
            rootWidthDp,
            uiState.workspace,
            uiState.chatSidebarVisible,
            uiState.inspectorVisible,
            uiState.commandPaletteOpen,
        ) {
            if (rootWidthDp > 0f) {
                onDragRegions(
                    buildDesktopDragRegionsSpec(
                        windowWidthDp = rootWidthDp,
                        workspace = uiState.workspace,
                        chatSidebarVisible = uiState.chatSidebarVisible,
                        inspectorVisible = uiState.inspectorVisible,
                        commandPaletteOpen = uiState.commandPaletteOpen,
                    ),
                )
            }
        }

        // 动态收缩 macOS 原生侧栏毛玻璃矩形：侧栏折叠仅覆盖 76dp 导航轨，展开覆盖 76dp + 272dp，绝不渗入中栏阅读区。
        LaunchedEffect(railBoundsDp, sidebarExpanded) {
            if (railBoundsDp.width > 0f && railBoundsDp.height > 0f) {
                val materialWidth = if (sidebarExpanded) {
                    railBoundsDp.width + DESKTOP_SIDEBAR_WIDTH_DP
                } else {
                    railBoundsDp.width
                }
                onSidebarBounds(
                    Rect(
                        left = railBoundsDp.left,
                        top = railBoundsDp.top,
                        right = railBoundsDp.left + materialWidth,
                        bottom = railBoundsDp.bottom,
                    ),
                )
            }
        }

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
                    val width = coords.boundsInWindow().width / density
                    if (width > 0f && width != rootWidthDp) {
                        rootWidthDp = width
                    }
                },
        ) {
            Row(Modifier.fillMaxSize()) {
                // 最左侧 76dp macOS 原生毛玻璃 NavigationRail（左右各留 12pt 严格居中 52pt 三颗红绿灯）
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
                        .width(DESKTOP_NAV_RAIL_WIDTH_DP.dp)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            val next = Rect(
                                left = b.left / density,
                                top = b.top / density,
                                right = b.right / density,
                                bottom = b.bottom / density,
                            )
                            if (next != railBoundsDp) {
                                railBoundsDp = next
                            }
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

                            DesktopWorkspace.LIBRARY -> {
                                if (libraryContent != null) {
                                    libraryContent()
                                } else {
                                    DesktopLibraryRouteSlot(
                                        graph = graph,
                                        onOpenRecording = { onUiStateChange(uiState.copy(workspace = DesktopWorkspace.RECORDING)) },
                                        onOpenChat = { onUiStateChange(uiState.copy(workspace = DesktopWorkspace.CHAT)) },
                                        onOpenSync = { onUiStateChange(uiState.copy(workspace = DesktopWorkspace.SYNC)) },
                                        onShowNotice = { noticeText = it },
                                    )
                                }
                            }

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
                    onToggleChatSidebar = {
                        onUiStateChange(uiState.copy(chatSidebarVisible = !uiState.chatSidebarVisible, commandPaletteOpen = false))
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DesktopBrandMark(Modifier.size(38.dp))
        Spacer(Modifier.height(4.dp))

        // 严格对齐 Android MainTabScaffold.kt 四大一级主标签：对话 / 剧场 / 资料 / 设置
        val primaryTabs = listOf(
            Triple(
                DesktopWorkspace.CHAT,
                if (selectedWorkspace == DesktopWorkspace.CHAT) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                selectedWorkspace == DesktopWorkspace.CHAT,
            ),
            Triple(
                DesktopWorkspace.THEATER,
                Icons.Rounded.TheaterComedy,
                selectedWorkspace == DesktopWorkspace.THEATER,
            ),
            Triple(
                DesktopWorkspace.LIBRARY,
                if (selectedWorkspace == DesktopWorkspace.LIBRARY) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                selectedWorkspace == DesktopWorkspace.LIBRARY,
            ),
            Triple(
                DesktopWorkspace.SETTINGS,
                Icons.Rounded.Settings,
                selectedWorkspace == DesktopWorkspace.SETTINGS || selectedWorkspace == DesktopWorkspace.SYNC,
            ),
        )
        primaryTabs.forEach { (ws, icon, isSelected) ->
            RailItem(
                icon = icon,
                label = ws.label,
                selected = isSelected,
                onClick = { onSelectWorkspace(ws) },
            )
        }

        Spacer(Modifier.weight(1f))
        DesktopHairline(Modifier.padding(horizontal = 6.dp))

        // 下部快捷工具区：离线录音（⌘5）+ 命令面板（⌘K）+ 深浅外观切换
        RailItem(
            icon = if (selectedWorkspace == DesktopWorkspace.RECORDING) Icons.Rounded.Mic else Icons.Rounded.MicNone,
            label = DesktopWorkspace.RECORDING.label,
            selected = selectedWorkspace == DesktopWorkspace.RECORDING,
            onClick = { onSelectWorkspace(DesktopWorkspace.RECORDING) },
        )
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
    val reduce = LocalDesktopReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.96f else 1f,
        animationSpec = tween(durationMillis = if (reduce) 0 else if (pressed) 60 else 140),
        label = "desktopRailItemPressScale",
    )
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
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bg)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interaction)
            .semantics {
                this.selected = selected
                this.contentDescription = label
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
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

private data class LibrarySlotSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val librarySlotSections = listOf(
    LibrarySlotSection("概览", "本地工作区与资产入口", Icons.Rounded.Storage),
    LibrarySlotSection("问资料", "基于知识库检索回答", Icons.Rounded.AutoAwesome),
    LibrarySlotSection("知识文档", "索引集合与文件浏览", Icons.Rounded.Description),
    LibrarySlotSection("长期记忆", "跨会话记忆条目管理", Icons.Rounded.Psychology),
    LibrarySlotSection("知识图谱", "实体与关系网络视图", Icons.Rounded.Hub),
    LibrarySlotSection("对话片段", "收藏与摘录归档", Icons.Rounded.Bookmark),
)

/**
 * 「资料 (⌘3)」一级主标签标准路由槽位：
 * 对齐 Android `LibraryScreen` 双栏导航拓扑与 `DESIGN_SYSTEM.md` 原语，仅读取真实本地目录与服务计数，
 * 零伪造文档数据，并与「离线录音 (⌘5)」「对话」「跨设备同步与备份」直接互通。
 */
@Composable
private fun DesktopLibraryRouteSlot(
    graph: DesktopAppGraph,
    onOpenRecording: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSync: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val settings by graph.settingsStore.state.collectAsState()
    val sessions by graph.chatService.sessions.collectAsState()
    val recordingState by graph.recordingService.state.collectAsState()
    val rooms by graph.theaterService.rooms.collectAsState()
    var selectedSection by remember { mutableIntStateOf(0) }

    val workspaceDir = remember(settings.workspaceRootPath, graph.paths.workspacesDir) {
        settings.workspaceRootPath.takeIf { it.isNotBlank() }?.let { File(it) } ?: graph.paths.workspacesDir
    }
    val activeSection = librarySlotSections[selectedSection]

    Row(Modifier.fillMaxSize()) {
        // 1. 左栏（272dp）：资料分类导航
        Column(
            modifier = Modifier
                .width(DESKTOP_SIDEBAR_WIDTH_DP.dp)
                .fillMaxHeight()
                .background(scheme.surfaceContainerLowest.copy(alpha = if (settings.frostedSidebar) 0.72f else 1f)),
        ) {
            DesktopPaneHeader(title = "资料", horizontalPadding = 16.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DesktopListGroup {
                    librarySlotSections.forEachIndexed { idx, item ->
                        DesktopSettingsItem(
                            title = item.title,
                            subtitle = item.subtitle,
                            icon = item.icon,
                            selected = idx == selectedSection,
                            onClick = { selectedSection = idx },
                        )
                        if (idx < librarySlotSections.lastIndex) DesktopHairline()
                    }
                }
                DesktopSettingsSection(
                    title = "关联工具",
                    footer = "离线录音与跨设备资料同步均直接读写本机共享数据库。",
                ) {
                    DesktopSettingsItem(
                        title = "离线录音与纪要",
                        subtitle = "共 ${recordingState.recordings.size} 条本地录音",
                        icon = Icons.Rounded.MicNone,
                        showChevron = true,
                        onClick = onOpenRecording,
                    )
                    DesktopHairline()
                    DesktopSettingsItem(
                        title = "跨设备同步资料库",
                        subtitle = "局域网直连或离线加密归档",
                        icon = Icons.Rounded.Sync,
                        showChevron = true,
                        onClick = onOpenSync,
                    )
                }
            }
        }
        DesktopVerticalDivider()

        // 2. 右侧主舞台
        Column(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
            DesktopPaneHeader(
                title = activeSection.title,
                subtitle = activeSection.subtitle,
                horizontalPadding = 24.dp,
                trailing = {
                    DesktopButton(
                        label = "打开离线录音",
                        icon = Icons.Rounded.MicNone,
                        compact = true,
                        onClick = onOpenRecording,
                    )
                    DesktopButton(
                        label = "在 Finder 中打开",
                        icon = Icons.Rounded.FolderOpen,
                        tone = DesktopButtonTone.TONAL,
                        compact = true,
                        onClick = {
                            if (!DesktopHostDialogs.openInFinder(workspaceDir)) {
                                onShowNotice("工作区目录：${workspaceDir.absolutePath}")
                            }
                        },
                    )
                },
            )

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (selectedSection == 0) {
                        DesktopSettingsSection(
                            title = "本机工作区与数据概览",
                            footer = "所有会话、剧场、录音与资料索引共用同一本机数据目录，可通过跨设备同步与 Android 端双向互通。",
                        ) {
                            DesktopKeyValueRow(
                                label = "工作区根目录",
                                value = workspaceDir.absolutePath,
                                monoValue = true,
                            )
                            DesktopHairline()
                            DesktopValueRow(
                                title = "对话会话",
                                subtitle = "当前数据库中的全部会话记录",
                                value = "${sessions.size} 个",
                                icon = Icons.Rounded.ChatBubbleOutline,
                                onClick = onOpenChat,
                            )
                            DesktopHairline()
                            DesktopValueRow(
                                title = "离线录音与纪要",
                                subtitle = "本机音频与离线转写文稿",
                                value = "${recordingState.recordings.size} 条",
                                icon = Icons.Rounded.MicNone,
                                onClick = onOpenRecording,
                            )
                            DesktopHairline()
                            DesktopValueRow(
                                title = "剧场房间",
                                subtitle = "含角色档案、世界书与状态板",
                                value = "${rooms.size} 间",
                                icon = Icons.Rounded.TheaterComedy,
                                showChevron = false,
                            )
                        }
                        DesktopBanner(
                            title = "资料库持续完善中",
                            message = "可先通过跨设备同步从手机迁入已有知识库与记忆数据，或在本地工作区管理文件。",
                            tone = DesktopBannerTone.INFO,
                            actionLabel = "前往跨设备同步",
                            onAction = onOpenSync,
                        )
                    } else {
                        Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                            DesktopEmptyState(
                                icon = activeSection.icon,
                                title = activeSection.title,
                                description = "该分区即将开放完整检索与编辑功能，现可直接打开本地工作区目录或前往离线录音。",
                                primaryActionLabel = "打开本地工作区",
                                primaryActionIcon = Icons.Rounded.FolderOpen,
                                onPrimaryAction = {
                                    if (!DesktopHostDialogs.openInFinder(workspaceDir)) {
                                        onShowNotice("工作区目录：${workspaceDir.absolutePath}")
                                    }
                                },
                                secondaryActionLabel = "前往离线录音",
                                secondaryActionIcon = Icons.Rounded.MicNone,
                                onSecondaryAction = onOpenRecording,
                            )
                        }
                    }
                }
            }
        }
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
    onToggleChatSidebar: () -> Unit,
    onToggleInspector: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sessions by graph.chatService.sessions.collectAsState()
    val rooms by graph.theaterService.rooms.collectAsState()
    var query by remember { mutableStateOf("") }

    val commands = remember(query, sessions, rooms) {
        val base = listOf(
            Triple("切换到：对话", "⌘1") { onSelectWorkspace(DesktopWorkspace.CHAT) },
            Triple("切换到：剧场", "⌘2") { onSelectWorkspace(DesktopWorkspace.THEATER) },
            Triple("切换到：资料", "⌘3") { onSelectWorkspace(DesktopWorkspace.LIBRARY) },
            Triple("切换到：设置", "⌘4") { onSelectWorkspace(DesktopWorkspace.SETTINGS) },
            Triple("切换到：离线录音", "⌘5") { onSelectWorkspace(DesktopWorkspace.RECORDING) },
            Triple("打开：跨设备同步与备份", "设置") { onSelectWorkspace(DesktopWorkspace.SYNC) },
            Triple("切换深色黑曜石 / 浅色云白主题", "⌘⇧D", onToggleDark),
            Triple("展开 / 收起左侧会话栏", "⌘\\", onToggleChatSidebar),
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
                placeholder = "快速跳转工作区、同步、会话或剧场房间...",
                leadingIcon = Icons.Rounded.Search,
            )
            DesktopHairline()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (commands.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        DesktopOneLine(
                            text = "未找到匹配命令",
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    commands.take(12).forEach { (title, shortcut, action) ->
                        val interaction = remember { MutableInteractionSource() }
                        val hovered by interaction.collectIsHoveredAsState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (hovered) scheme.surfaceContainerHigh else Color.Transparent)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .hoverable(interaction)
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
    }
}
