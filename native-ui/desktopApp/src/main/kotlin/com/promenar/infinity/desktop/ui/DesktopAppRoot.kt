package com.promenar.infinity.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.sync.realtime.RealtimeSyncStatus
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.DesktopKeepAliveSnapshot
import com.promenar.infinity.desktop.shell.DesktopChatHubHost
import com.promenar.infinity.desktop.shell.DesktopFirstChatOnboardingEffect
import com.promenar.infinity.desktop.shell.DesktopFullPaneDestination
import com.promenar.infinity.desktop.shell.DesktopFullPaneOverlayHost
import com.promenar.infinity.desktop.shell.DesktopLibraryHost
import com.promenar.infinity.desktop.shell.DesktopOnboardingHost
import com.promenar.infinity.desktop.shell.DesktopRealtimeQrPairingDialog
import com.promenar.infinity.desktop.shell.DesktopRecordingHost
import com.promenar.infinity.desktop.shell.DesktopSettingsHost
import com.promenar.infinity.desktop.shell.DesktopTheaterHost
import com.promenar.infinity.desktop.shell.ProvideDesktopAppEnvironment
import com.promenar.infinity.desktop.shell.openDesktopLibraryMemoryRoot
import com.promenar.infinity.desktop.shell.parseDesktopFullPaneRoute
import com.promenar.infinity.desktop.shell.rememberDesktopCommandPaletteSnapshot
import com.promenar.infinity.desktop.shell.rememberDesktopThemePreferenceStore
import com.promenar.infinity.desktop.shell.resolveDesktopDarkTheme
import com.promenar.infinity.desktop.shell.toggleDesktopDarkTheme
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_cmd_empty
import com.promenar.infinity.resources.desktop_cmd_open_sync
import com.promenar.infinity.resources.desktop_cmd_placeholder
import com.promenar.infinity.resources.desktop_cmd_session_prefix
import com.promenar.infinity.resources.desktop_cmd_switch_to
import com.promenar.infinity.resources.desktop_cmd_theater_prefix
import com.promenar.infinity.resources.desktop_cmd_toggle_theme
import com.promenar.infinity.resources.desktop_library
import com.promenar.infinity.resources.desktop_menu_new_chat
import com.promenar.infinity.resources.desktop_rail_recording
import com.promenar.infinity.resources.desktop_rail_switch_dark
import com.promenar.infinity.resources.desktop_rail_switch_light
import com.promenar.infinity.resources.desktop_recording
import com.promenar.infinity.resources.desktop_settings
import com.promenar.infinity.resources.desktop_sync
import com.promenar.infinity.resources.desktop_theater
import com.promenar.infinity.ui.rememberMainTabsState
import com.promenar.infinity.ui.settings.DesktopActiveQuitDialog
import com.promenar.infinity.ui.sync.RealtimePairingDialogHost
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.desktopInfinityColorScheme
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource

private const val DESKTOP_NAV_RAIL_WIDTH_DP = 76f
private const val DESKTOP_DIVIDER_WIDTH_DP = 1f
private const val SHARED_HUB_LIST_WIDTH_DP = 296f
private const val SHARED_SETTINGS_LIST_WIDTH_DP = 320f
private const val SHARED_THEATER_LIST_WIDTH_DP = 300f

internal data class DesktopRootUiState(
    val workspace: DesktopWorkspace = DesktopWorkspace.CHAT,
    val commandPaletteOpen: Boolean = false,
)

/**
 * 依据当前工作区、冷启动引导状态与浮层状态计算 macOS 原生标题栏拖动热区（`drag|noDrag`）。
 *
 * 严格遵循“仅对非交互标题空白区放行拖动”的白名单策略：
 * - 永久保护左上角 76dp 导航轨与红绿灯（0..77pt）；
 * - 命令面板或整页覆盖层打开时彻底关闭拖动热区；
 * - 精准避开各共享生产栏顶部的操作按钮集群（新建对话 / 展开折叠 / 检视器 / 导演模式 / 添加资料 / 设置操作）。
 */
internal fun buildDesktopDragRegionsSpec(
    windowWidthDp: Float,
    workspace: DesktopWorkspace,
    commandPaletteOpen: Boolean,
    onboardingOpen: Boolean = false,
    fullPaneOverlayOpen: Boolean = false,
): String {
    if (windowWidthDp <= 0f || commandPaletteOpen || fullPaneOverlayOpen) return "|"

    val dragRects = mutableListOf<String>()
    fun addDrag(x: Float, y: Float, width: Float, height: Float) {
        if (width >= 24f && height >= 16f) {
            dragRects += String.format(Locale.US, "%.1f,%.1f,%.1f,%.1f", x, y, width, height)
        }
    }

    val railEnd = DESKTOP_NAV_RAIL_WIDTH_DP + DESKTOP_DIVIDER_WIDTH_DP // 77pt
    val noDrag = String.format(Locale.US, "0.0,0.0,%.1f,56.0", railEnd)

    if (onboardingOpen) {
        // 首次引导页保留顶部居中非交互拖动带，避开左上角红绿灯/返回键与右侧胶囊。
        val left = 160f
        val right = windowWidthDp - 160f
        addDrag(left, 0f, right - left, 44f)
        return "${dragRects.joinToString(";")}|$noDrag"
    }

    val twoPaneWidth = windowWidthDp - railEnd >= 700f
    // 窗口最顶缘 12pt 纯边框空白带位于所有页面 40dp 顶栏控件上方，可随时兜底拖动。
    addDrag(railEnd + 8f, 0f, windowWidthDp - railEnd - 16f, 12f)
    when (workspace) {
        DesktopWorkspace.CHAT -> {
            if (twoPaneWidth) {
                val listRight = railEnd + SHARED_HUB_LIST_WIDTH_DP
                val detailLeft = listRight + DESKTOP_DIVIDER_WIDTH_DP
                // 左侧列表顶栏承载搜索按钮、展开态搜索输入框与新建按钮，不做窗口拖动拦截；
                // 拖动热区落在右侧详情栏顶栏中央空白带（避开左侧折叠/标题与右侧更多按钮）。
                addDrag(detailLeft + 240f, 0f, (windowWidthDp - 140f) - (detailLeft + 240f), 44f)
            }
        }
        DesktopWorkspace.THEATER -> {
            if (twoPaneWidth) {
                val listRight = railEnd + SHARED_THEATER_LIST_WIDTH_DP
                val detailLeft = listRight + DESKTOP_DIVIDER_WIDTH_DP
                addDrag(detailLeft + 240f, 0f, (windowWidthDp - 260f) - (detailLeft + 240f), 44f)
            }
        }
        DesktopWorkspace.LIBRARY -> {
            if (twoPaneWidth) {
                val listRight = railEnd + SHARED_HUB_LIST_WIDTH_DP
                val detailLeft = listRight + DESKTOP_DIVIDER_WIDTH_DP
                addDrag(detailLeft + 240f, 0f, (windowWidthDp - 240f) - (detailLeft + 240f), 44f)
            }
        }
        DesktopWorkspace.SETTINGS,
        DesktopWorkspace.SYNC,
        -> {
            if (twoPaneWidth) {
                val listRight = railEnd + SHARED_SETTINGS_LIST_WIDTH_DP
                addDrag(railEnd + 96f, 0f, (listRight - 24f) - (railEnd + 96f), 44f)
                val detailLeft = listRight + DESKTOP_DIVIDER_WIDTH_DP
                addDrag(detailLeft + 220f, 0f, (windowWidthDp - 240f) - (detailLeft + 220f), 40f)
            }
        }
        DesktopWorkspace.RECORDING -> {
            addDrag(railEnd + 220f, 0f, (windowWidthDp - 96f) - (railEnd + 220f), 44f)
        }
    }

    return "${dragRects.joinToString(";")}|$noDrag"
}

/**
 * 判断冷启动是否应进入真实初始化向导：
 * - `forceOnboarding` 优先进入向导（供无头 `onboarding-dark.png` 截图验收）；
 * - `--verification-fixture` / 显式 `--workspace` 跳转可跳过向导直达目标工作区；
 * - 普通全新冷启动严格依据真实 [OnboardingStep] 决定。
 */
internal fun shouldShowDesktopOnboarding(
    step: OnboardingStep,
    bypassOnboarding: Boolean,
    forceOnboarding: Boolean,
    enteredFirstChat: Boolean,
): Boolean {
    if (forceOnboarding) return true
    if (bypassOnboarding) return false
    if (step == OnboardingStep.COMPLETED) return false
    if (step == OnboardingStep.FIRST_CHAT && enteredFirstChat) return false
    return true
}

@Composable
internal fun DesktopAppRoot(
    graph: DesktopAppGraph,
    uiState: DesktopRootUiState,
    onUiStateChange: (DesktopRootUiState) -> Unit,
    windowTitle: String? = null,
    nativeSidebar: Boolean = false,
    bypassOnboarding: Boolean = false,
    forceOnboarding: Boolean = false,
    initialSessionId: String? = null,
    initialTheaterRoomId: String? = null,
    createNewChatTrigger: Int = 0,
    toggleDarkTrigger: Int = 0,
    keepAliveSnapshot: StateFlow<DesktopKeepAliveSnapshot>? = null,
    externalOpenSessionRequest: Pair<String, Int>? = null,
    externalOpenSettingsRouteRequest: Pair<String, Int>? = null,
    showQuitDialog: Boolean = false,
    onDismissQuitDialog: () -> Unit = {},
    onHideToBackgroundFromQuit: () -> Unit = {},
    onConfirmQuit: () -> Unit = {},
    onSidebarBounds: (Rect) -> Unit = {},
    onDragRegions: (String) -> Unit = {},
    onThemeChromeChange: (dark: Boolean, baseColorArgb: Int) -> Unit = { _, _ -> },
    onOverlayActiveChange: (Boolean) -> Unit = {},
) {
    val themeStore = rememberDesktopThemePreferenceStore(graph)
    val themePrefs by themeStore.state.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveDesktopDarkTheme(themePrefs, systemDark)
    val desktopSettings by graph.settingsStore.state.collectAsState()
    val onboardingState by graph.onboardingStateStore.state.collectAsState()
    val realtimeSyncStatus by graph.realtimeSyncCoordinator.status.collectAsState()

    var enteredFirstChat by remember { mutableStateOf(false) }
    var syncTriggerHovered by remember { mutableStateOf(false) }
    var syncPopoverHovered by remember { mutableStateOf(false) }
    var syncPopoverVisible by remember { mutableStateOf(false) }
    var showRealtimeQrDialog by remember { mutableStateOf(false) }
    val showOnboarding = shouldShowDesktopOnboarding(
        step = onboardingState.step,
        bypassOnboarding = bypassOnboarding,
        forceOnboarding = forceOnboarding,
        enteredFirstChat = enteredFirstChat,
    )

    val mainTabsState = rememberMainTabsState()
    var fullPaneDestination by remember { mutableStateOf<DesktopFullPaneDestination?>(null) }
    var openSessionRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var openSessionSeq by remember { mutableIntStateOf(0) }
    var openTheaterRoomRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var openTheaterRoomSeq by remember { mutableIntStateOf(0) }
    var openSettingsRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var openSettingsRouteSeq by remember { mutableIntStateOf(0) }
    var incomingRecordingDocId by remember { mutableStateOf<String?>(null) }
    var incomingRecordingRev by remember { mutableIntStateOf(0) }
    var localNewChatSeq by remember { mutableIntStateOf(0) }
    var handledToggleDarkTrigger by remember { mutableIntStateOf(toggleDarkTrigger) }
    var handledExternalSessionSeq by remember { mutableIntStateOf(0) }
    var handledExternalSettingsSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(toggleDarkTrigger) {
        if (toggleDarkTrigger != handledToggleDarkTrigger) {
            handledToggleDarkTrigger = toggleDarkTrigger
            toggleDesktopDarkTheme(themeStore, isDark)
        }
    }

    // 同步共享主题色与深浅色至 macOS 原生窗口外观桥接。
    val baseColorArgb = remember(isDark, themePrefs) {
        desktopInfinityColorScheme(isDark, themePrefs).background.toArgb()
    }
    LaunchedEffect(isDark, baseColorArgb) {
        onThemeChromeChange(isDark, baseColorArgb)
    }

    LaunchedEffect(uiState.commandPaletteOpen, fullPaneDestination, showOnboarding) {
        onOverlayActiveChange(uiState.commandPaletteOpen || fullPaneDestination != null || showOnboarding)
    }

    val viewingCrossDeviceSyncInSettings = uiState.workspace == DesktopWorkspace.SETTINGS &&
        (mainTabsState.settingsStack.firstOrNull() ?: mainTabsState.settingsLastRoot) == NavDestinations.CROSS_DEVICE_SYNC

    LaunchedEffect(
        syncTriggerHovered,
        syncPopoverHovered,
        uiState.workspace,
        viewingCrossDeviceSyncInSettings,
        uiState.commandPaletteOpen,
        fullPaneDestination,
        showQuitDialog,
        showRealtimeQrDialog,
        realtimeSyncStatus.activePairing,
    ) {
        val blocked = uiState.workspace == DesktopWorkspace.SYNC ||
            viewingCrossDeviceSyncInSettings ||
            uiState.commandPaletteOpen ||
            fullPaneDestination != null ||
            showQuitDialog ||
            showRealtimeQrDialog ||
            realtimeSyncStatus.activePairing != null
        if (blocked) {
            syncPopoverVisible = false
        } else if (syncTriggerHovered || syncPopoverHovered) {
            syncPopoverVisible = true
        } else {
            delay(180L)
            syncPopoverVisible = false
        }
    }

    // 首次对话成功回复后自动推进冷启动检查点至 RECORDING_SETUP。
    DesktopFirstChatOnboardingEffect(graph)

    val openChatSession: (String) -> Unit = { sessionId ->
        fullPaneDestination = null
        openSessionSeq += 1
        openSessionRequest = sessionId to openSessionSeq
        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false))
    }

    val openTheaterRoom: (String) -> Unit = { roomId ->
        fullPaneDestination = null
        openTheaterRoomSeq += 1
        openTheaterRoomRequest = roomId to openTheaterRoomSeq
        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.THEATER, commandPaletteOpen = false))
    }

    val openRecordingWithDoc: (String?) -> Unit = { docId ->
        fullPaneDestination = null
        incomingRecordingDocId = docId
        incomingRecordingRev += 1
        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.RECORDING, commandPaletteOpen = false))
    }

    val dispatchSecondaryRoute: (String) -> Unit = { route ->
        val fullPane = parseDesktopFullPaneRoute(route)
        if (fullPane != null) {
            fullPaneDestination = fullPane
            onUiStateChange(uiState.copy(commandPaletteOpen = false))
        } else if (route.startsWith("chat_hero/")) {
            openChatSession(route.removePrefix("chat_hero/"))
        } else {
            fullPaneDestination = null
            if (route == NavDestinations.CROSS_DEVICE_SYNC && uiState.workspace != DesktopWorkspace.SETTINGS) {
                mainTabsState.settingsLastRoot = route
                mainTabsState.settingsStack = listOf(route)
            }
            openSettingsRouteSeq += 1
            openSettingsRouteRequest = route to openSettingsRouteSeq
            onUiStateChange(uiState.copy(workspace = DesktopWorkspace.SETTINGS, commandPaletteOpen = false))
        }
    }

    val openCrossDeviceSyncSettings: () -> Unit = {
        syncPopoverVisible = false
        dispatchSecondaryRoute(NavDestinations.CROSS_DEVICE_SYNC)
    }

    // 兼容菜单栏、命令参数等经 DesktopWorkspace.SYNC 触发的跳转，统一收口到「设置 → 跨设备同步」。
    LaunchedEffect(uiState.workspace) {
        if (uiState.workspace == DesktopWorkspace.SYNC) {
            openCrossDeviceSyncSettings()
        }
    }

    LaunchedEffect(externalOpenSessionRequest) {
        val (sessionId, seq) = externalOpenSessionRequest ?: return@LaunchedEffect
        if (seq != handledExternalSessionSeq && sessionId.isNotBlank()) {
            handledExternalSessionSeq = seq
            openChatSession(sessionId)
        }
    }
    LaunchedEffect(externalOpenSettingsRouteRequest) {
        val (route, seq) = externalOpenSettingsRouteRequest ?: return@LaunchedEffect
        if (seq != handledExternalSettingsSeq && route.isNotBlank()) {
            handledExternalSettingsSeq = seq
            dispatchSecondaryRoute(route)
        }
    }

    InfinityTheme(
        darkTheme = isDark,
        preferences = themePrefs,
    ) {
        ProvideDesktopAppEnvironment(
            graph = graph,
            themePreferenceStore = themeStore,
            windowTitle = windowTitle,
        ) {
            val scheme = MaterialTheme.colorScheme
            val reduce = LocalDesktopReduceMotion.current
            val density = LocalDensity.current.density
            var rootWidthDp by remember { mutableFloatStateOf(0f) }
            var railBoundsDp by remember { mutableStateOf(Rect.Zero) }

            LaunchedEffect(
                rootWidthDp,
                uiState.workspace,
                uiState.commandPaletteOpen,
                showOnboarding,
                fullPaneDestination,
            ) {
                if (rootWidthDp > 0f) {
                    onDragRegions(
                        buildDesktopDragRegionsSpec(
                            windowWidthDp = rootWidthDp,
                            workspace = uiState.workspace,
                            commandPaletteOpen = uiState.commandPaletteOpen,
                            onboardingOpen = showOnboarding,
                            fullPaneOverlayOpen = fullPaneDestination != null,
                        ),
                    )
                }
            }

            // 原生毛玻璃仅覆盖最左侧 76dp 导航轨，不渗入共享生产栏内容底色。
            LaunchedEffect(railBoundsDp, showOnboarding) {
                if (showOnboarding) {
                    onSidebarBounds(Rect.Zero)
                } else if (railBoundsDp.width > 0f && railBoundsDp.height > 0f) {
                    onSidebarBounds(railBoundsDp)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (nativeSidebar && desktopSettings.frostedSidebar && !showOnboarding) Color.Transparent else scheme.background)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                            when {
                                syncPopoverVisible -> {
                                    syncPopoverVisible = false
                                    true
                                }
                                uiState.commandPaletteOpen -> {
                                    onUiStateChange(uiState.copy(commandPaletteOpen = false))
                                    true
                                }
                                fullPaneDestination != null -> {
                                    fullPaneDestination = null
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
                    .onGloballyPositioned { coords ->
                        val width = coords.boundsInWindow().width / density
                        if (width > 0f && width != rootWidthDp) {
                            rootWidthDp = width
                        }
                    },
            ) {
                if (showOnboarding) {
                    DesktopOnboardingHost(
                        graph = graph,
                        onOpenFirstChat = { sessionId ->
                            enteredFirstChat = true
                            openChatSession(sessionId)
                        },
                        onCompleteToMain = {
                            enteredFirstChat = false
                            onUiStateChange(uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false))
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Row(Modifier.fillMaxSize()) {
                        DesktopNavigationRail(
                            selectedWorkspace = uiState.workspace,
                            darkMode = isDark,
                            frosted = nativeSidebar && desktopSettings.frostedSidebar,
                            realtimeSyncStatus = realtimeSyncStatus,
                            syncActive = viewingCrossDeviceSyncInSettings,
                            syncPopoverOpen = syncPopoverVisible,
                            onSyncHoverChanged = { syncTriggerHovered = it },
                            onSelectWorkspace = { ws ->
                                syncPopoverVisible = false
                                fullPaneDestination = null
                                if (ws == DesktopWorkspace.SYNC) {
                                    openCrossDeviceSyncSettings()
                                } else {
                                    onUiStateChange(uiState.copy(workspace = ws, commandPaletteOpen = false))
                                }
                            },
                            onOpenSync = openCrossDeviceSyncSettings,
                            onToggleDark = {
                                toggleDesktopDarkTheme(themeStore, isDark)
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

                        Box(Modifier.weight(1f).fillMaxHeight().background(scheme.background)) {
                            val activeOverlay = fullPaneDestination
                            val primaryWorkspaces = remember {
                                listOf(
                                    DesktopWorkspace.CHAT,
                                    DesktopWorkspace.THEATER,
                                    DesktopWorkspace.LIBRARY,
                                    DesktopWorkspace.SETTINGS,
                                )
                            }
                            var mountedPrimaryWorkspaces by remember {
                                mutableStateOf(
                                    if (uiState.workspace in primaryWorkspaces) setOf(uiState.workspace) else emptySet(),
                                )
                            }
                            if (uiState.workspace in primaryWorkspaces && uiState.workspace !in mountedPrimaryWorkspaces) {
                                mountedPrimaryWorkspaces = mountedPrimaryWorkspaces + uiState.workspace
                            }

                            // 四大核心工作区（对话/剧场/资料/设置）按首次访问懒挂载并常驻保活：
                            // 非活跃层保持组合与 ViewModel/滚动/草稿状态，但跳过布局放置以零绘制、零事件透传实现桌面秒切。
                            primaryWorkspaces.forEach { workspace ->
                                if (workspace in mountedPrimaryWorkspaces) {
                                    key(workspace) {
                                        val isActive = activeOverlay == null && uiState.workspace == workspace
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .zIndex(if (isActive) 1f else 0f)
                                                .layout { measurable, constraints ->
                                                    val placeable = measurable.measure(constraints)
                                                    layout(placeable.width, placeable.height) {
                                                        if (isActive) placeable.place(0, 0)
                                                    }
                                                },
                                        ) {
                                            when (workspace) {
                                                DesktopWorkspace.CHAT -> DesktopChatHubHost(
                                                    graph = graph,
                                                    mainTabsState = mainTabsState,
                                                    initialSessionId = initialSessionId,
                                                    openSessionRequest = openSessionRequest,
                                                    createNewChatTrigger = createNewChatTrigger + localNewChatSeq,
                                                    onOpenSettingsRoute = dispatchSecondaryRoute,
                                                    onOpenLibraryDocument = { docId, _ ->
                                                        fullPaneDestination = DesktopFullPaneDestination.LibraryDocument(docId)
                                                    },
                                                    onOpenKnowledgeGraph = { query ->
                                                        fullPaneDestination = DesktopFullPaneDestination.KnowledgeGraph(
                                                            query.takeIf { it.isNotBlank() },
                                                        )
                                                    },
                                                    onOpenRemotePage = { sessionId ->
                                                        fullPaneDestination = DesktopFullPaneDestination.RemotePage(sessionId)
                                                    },
                                                )

                                                DesktopWorkspace.THEATER -> DesktopTheaterHost(
                                                    graph = graph,
                                                    initialRoomId = initialTheaterRoomId,
                                                    selectedRoomRequest = openTheaterRoomRequest,
                                                    onOpenDefaultModels = {
                                                        dispatchSecondaryRoute(NavDestinations.DEFAULT_MODELS)
                                                    },
                                                )

                                                DesktopWorkspace.LIBRARY -> DesktopLibraryHost(
                                                    graph = graph,
                                                    mainTabsState = mainTabsState,
                                                    onNavigateToSecondary = dispatchSecondaryRoute,
                                                    onOpenSession = openChatSession,
                                                    onOpenRecording = openRecordingWithDoc,
                                                )

                                                DesktopWorkspace.SETTINGS -> DesktopSettingsHost(
                                                    graph = graph,
                                                    themePreferenceStore = themeStore,
                                                    mainTabsState = mainTabsState,
                                                    externalRouteRequest = openSettingsRouteRequest,
                                                    keepAliveSnapshot = keepAliveSnapshot,
                                                    onOpenSession = openChatSession,
                                                    onOpenLibraryMemory = {
                                                        openDesktopLibraryMemoryRoot(mainTabsState)
                                                        fullPaneDestination = null
                                                        onUiStateChange(uiState.copy(workspace = DesktopWorkspace.LIBRARY))
                                                    },
                                                    onOpenKnowledgeGraph = { query ->
                                                        fullPaneDestination = DesktopFullPaneDestination.KnowledgeGraph(query)
                                                    },
                                                    onOpenSshTerminal = { alias ->
                                                        fullPaneDestination = DesktopFullPaneDestination.SshTerminal(alias)
                                                    },
                                                )

                                                DesktopWorkspace.RECORDING,
                                                DesktopWorkspace.SYNC,
                                                -> Unit
                                            }
                                        }
                                    }
                                }
                            }

                            // 录音页持有音频采集硬件生命周期，仅在激活时挂载，退出即释放硬件资源。
                            if (activeOverlay == null && uiState.workspace == DesktopWorkspace.RECORDING) {
                                Box(Modifier.fillMaxSize().zIndex(2f).background(scheme.background)) {
                                    DesktopRecordingHost(
                                        graph = graph,
                                        incomingDocumentId = incomingRecordingDocId,
                                        incomingRevision = incomingRecordingRev,
                                        onBack = {
                                            onUiStateChange(uiState.copy(workspace = DesktopWorkspace.LIBRARY))
                                        },
                                        onOpenDefaultModels = {
                                            dispatchSecondaryRoute(NavDestinations.DEFAULT_MODELS)
                                        },
                                    )
                                }
                            }

                            if (activeOverlay != null) {
                                Box(Modifier.fillMaxSize().zIndex(3f).background(scheme.background)) {
                                    DesktopFullPaneOverlayHost(
                                        graph = graph,
                                        destination = activeOverlay,
                                        onBack = { fullPaneDestination = null },
                                        onOpenSettingsRoute = dispatchSecondaryRoute,
                                        onOpenSession = openChatSession,
                                        onOpenRecording = openRecordingWithDoc,
                                    )
                                }
                            }
                        }
                    }

                    DesktopRailSyncMonitorPopover(
                        visible = syncPopoverVisible,
                        coordinator = graph.realtimeSyncCoordinator,
                        darkTheme = isDark,
                        obsidian = isDark && scheme.background.luminance() < 0.01f,
                        onHoverChanged = { syncPopoverHovered = it },
                        onOpenQrPairing = {
                            syncPopoverVisible = false
                            showRealtimeQrDialog = true
                        },
                        onOpenFullSettings = openCrossDeviceSyncSettings,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 68.dp),
                    )

                    // 全局 ⌘K 命令面板（直读真实 Room 会话与剧场房间）
                    if (uiState.commandPaletteOpen) {
                        DesktopCommandPaletteOverlay(
                            graph = graph,
                            onDismiss = { onUiStateChange(uiState.copy(commandPaletteOpen = false)) },
                            onSelectWorkspace = { ws ->
                                fullPaneDestination = null
                                if (ws == DesktopWorkspace.SYNC) {
                                    openCrossDeviceSyncSettings()
                                } else {
                                    onUiStateChange(uiState.copy(workspace = ws, commandPaletteOpen = false))
                                }
                            },
                            onCreateNewChat = {
                                fullPaneDestination = null
                                localNewChatSeq += 1
                                onUiStateChange(uiState.copy(workspace = DesktopWorkspace.CHAT, commandPaletteOpen = false))
                            },
                            onSelectChatSession = openChatSession,
                            onSelectTheaterRoom = openTheaterRoom,
                            onToggleDark = {
                                toggleDesktopDarkTheme(themeStore, isDark)
                                onUiStateChange(uiState.copy(commandPaletteOpen = false))
                            },
                        )
                    }

                    if (showQuitDialog) {
                        val liveSnapshot = keepAliveSnapshot?.collectAsState()?.value ?: DesktopKeepAliveSnapshot()
                        DesktopActiveQuitDialog(
                            snapshot = liveSnapshot,
                            onDismiss = onDismissQuitDialog,
                            onHideToBackground = onHideToBackgroundFromQuit,
                            onConfirmQuit = onConfirmQuit,
                        )
                    }

                    if (showRealtimeQrDialog) {
                        DesktopRealtimeQrPairingDialog(
                            graph = graph,
                            onDismiss = { showRealtimeQrDialog = false },
                        )
                    }

                    RealtimePairingDialogHost(graph.realtimeSyncCoordinator)
                }
            }
        }
    }
}

@Composable
private fun DesktopNavigationRail(
    selectedWorkspace: DesktopWorkspace,
    darkMode: Boolean,
    frosted: Boolean,
    realtimeSyncStatus: RealtimeSyncStatus,
    syncActive: Boolean,
    syncPopoverOpen: Boolean,
    onSyncHoverChanged: (Boolean) -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onOpenSync: () -> Unit,
    onToggleDark: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (frosted) scheme.surfaceContainerLowest.copy(alpha = 0.55f) else scheme.surfaceContainerLowest

    Column(
        modifier = modifier
            .background(bg)
            .padding(top = 46.dp, bottom = 14.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1:1 对齐 Android MainTabScaffold.kt 四大一级主标签：对话 / 剧场 / 资料 / 设置
        val chatLabel = stringResource(Res.string.desktop_chat)
        val theaterLabel = stringResource(Res.string.desktop_theater)
        val libraryLabel = stringResource(Res.string.desktop_library)
        val settingsLabel = stringResource(Res.string.desktop_settings)
        val railRecordingLabel = stringResource(Res.string.desktop_rail_recording)
        val primaryTabs = listOf(
            Triple(
                DesktopWorkspace.CHAT,
                if (selectedWorkspace == DesktopWorkspace.CHAT) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                chatLabel,
            ),
            Triple(
                DesktopWorkspace.THEATER,
                Icons.Rounded.TheaterComedy,
                theaterLabel,
            ),
            Triple(
                DesktopWorkspace.LIBRARY,
                if (selectedWorkspace == DesktopWorkspace.LIBRARY) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                libraryLabel,
            ),
            Triple(
                DesktopWorkspace.SETTINGS,
                Icons.Rounded.Settings,
                settingsLabel,
            ),
        )
        primaryTabs.forEach { (ws, icon, label) ->
            val isSelected = selectedWorkspace == ws || (ws == DesktopWorkspace.SETTINGS && selectedWorkspace == DesktopWorkspace.SYNC)
            RailItem(
                icon = icon,
                label = label,
                selected = isSelected,
                onClick = { onSelectWorkspace(ws) },
            )
        }

        Spacer(Modifier.weight(1f))
        DesktopHairline(Modifier.padding(horizontal = 6.dp))

        // 下部快捷工具槽：离线录音（⌘5）+ 局域网实时同步悬停监控 + 深浅外观切换
        RailItem(
            icon = if (selectedWorkspace == DesktopWorkspace.RECORDING) Icons.Rounded.Mic else Icons.Rounded.MicNone,
            label = railRecordingLabel,
            selected = selectedWorkspace == DesktopWorkspace.RECORDING,
            onClick = { onSelectWorkspace(DesktopWorkspace.RECORDING) },
        )
        DesktopRailSyncButton(
            status = realtimeSyncStatus,
            active = syncActive,
            popoverOpen = syncPopoverOpen,
            railSurfaceColor = if (frosted) scheme.surfaceContainerLowest else bg,
            onHoverChanged = onSyncHoverChanged,
            onClick = onOpenSync,
        )
        DesktopIconButton(
            icon = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = stringResource(
                if (darkMode) Res.string.desktop_rail_switch_light else Res.string.desktop_rail_switch_dark,
            ),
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

@Composable
private fun DesktopCommandPaletteOverlay(
    graph: DesktopAppGraph,
    onDismiss: () -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onCreateNewChat: () -> Unit,
    onSelectChatSession: (String) -> Unit,
    onSelectTheaterRoom: (String) -> Unit,
    onToggleDark: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val snapshot = rememberDesktopCommandPaletteSnapshot(graph)
    var query by remember { mutableStateOf("") }
    val currentSelectWorkspace by rememberUpdatedState(onSelectWorkspace)
    val currentCreateNewChat by rememberUpdatedState(onCreateNewChat)
    val currentSelectChatSession by rememberUpdatedState(onSelectChatSession)
    val currentSelectTheaterRoom by rememberUpdatedState(onSelectTheaterRoom)
    val currentToggleDark by rememberUpdatedState(onToggleDark)

    val newChatText = stringResource(Res.string.desktop_menu_new_chat)
    val switchChatText = stringResource(Res.string.desktop_cmd_switch_to, stringResource(Res.string.desktop_chat))
    val switchTheaterText = stringResource(Res.string.desktop_cmd_switch_to, stringResource(Res.string.desktop_theater))
    val switchLibraryText = stringResource(Res.string.desktop_cmd_switch_to, stringResource(Res.string.desktop_library))
    val switchSettingsText = stringResource(Res.string.desktop_cmd_switch_to, stringResource(Res.string.desktop_settings))
    val switchRecordingText = stringResource(Res.string.desktop_cmd_switch_to, stringResource(Res.string.desktop_recording))
    val openSyncText = stringResource(Res.string.desktop_cmd_open_sync)
    val syncBadgeText = stringResource(Res.string.desktop_sync)
    val toggleThemeText = stringResource(Res.string.desktop_cmd_toggle_theme)
    val theaterBadgeText = stringResource(Res.string.desktop_theater)
    val sessionLabels = snapshot.sessions.take(5).map { s ->
        Triple(stringResource(Res.string.desktop_cmd_session_prefix, s.title), s.agentName) {
            currentSelectChatSession(s.id)
        }
    }
    val roomLabels = snapshot.theaterRooms.take(5).map { r ->
        Triple(stringResource(Res.string.desktop_cmd_theater_prefix, r.title), theaterBadgeText) {
            currentSelectTheaterRoom(r.id)
        }
    }

    val commands = remember(
        query,
        newChatText,
        switchChatText,
        switchTheaterText,
        switchLibraryText,
        switchSettingsText,
        switchRecordingText,
        openSyncText,
        syncBadgeText,
        toggleThemeText,
        sessionLabels,
        roomLabels,
    ) {
        val base = listOf(
            Triple(newChatText, "⌘N") { currentCreateNewChat() },
            Triple(switchChatText, "⌘1") { currentSelectWorkspace(DesktopWorkspace.CHAT) },
            Triple(switchTheaterText, "⌘2") { currentSelectWorkspace(DesktopWorkspace.THEATER) },
            Triple(switchLibraryText, "⌘3") { currentSelectWorkspace(DesktopWorkspace.LIBRARY) },
            Triple(switchSettingsText, "⌘4") { currentSelectWorkspace(DesktopWorkspace.SETTINGS) },
            Triple(switchRecordingText, "⌘5") { currentSelectWorkspace(DesktopWorkspace.RECORDING) },
            Triple(openSyncText, syncBadgeText) { currentSelectWorkspace(DesktopWorkspace.SYNC) },
            Triple(toggleThemeText, "⌘⇧D") { currentToggleDark() },
        )
        val all = base + sessionLabels + roomLabels
        if (query.isBlank()) all else all.filter { it.first.contains(query, ignoreCase = true) }
    }

    val cardClickInteraction = remember { MutableInteractionSource() }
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
                .clickable(
                    interactionSource = cardClickInteraction,
                    indication = null,
                    onClick = {},
                ),
            tint = scheme.surfaceContainerLow,
            cornerRadius = 20.dp,
        ) {
            DesktopTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(Res.string.desktop_cmd_placeholder),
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
                            text = stringResource(Res.string.desktop_cmd_empty),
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
