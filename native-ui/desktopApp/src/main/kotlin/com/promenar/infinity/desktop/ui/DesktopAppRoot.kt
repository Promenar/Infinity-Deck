package com.promenar.infinity.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import com.promenar.infinity.ui.common.FrostedChromeRole
import com.promenar.infinity.ui.common.backdropSource
import com.promenar.infinity.ui.common.rememberBackdropSource
import com.promenar.infinity.ui.common.rememberFrostedChromeMaterial
import com.promenar.infinity.ui.chat.DesktopPanelShortcuts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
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
import com.promenar.infinity.ui.chat.LocalConversationForeground
import com.promenar.infinity.ui.common.LocalDesktopDropRegistry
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
import com.promenar.infinity.desktop.shell.ProvideDesktopWorkspaceVisibility
import com.promenar.infinity.desktop.shell.cycleDesktopThemeMode
import com.promenar.infinity.desktop.shell.isDesktopSettingsPaneRoot
import com.promenar.infinity.desktop.shell.openDesktopLibraryMemoryRoot
import com.promenar.infinity.desktop.shell.parseDesktopFullPaneRoute
import com.promenar.infinity.desktop.shell.rememberDesktopCommandPaletteSnapshot
import com.promenar.infinity.desktop.shell.rememberDesktopThemePreferenceStore
import com.promenar.infinity.desktop.shell.resolveDesktopDarkTheme
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.recording.LocalDesktopOpenRecordingSettings
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.desktop_chat
import com.promenar.infinity.resources.desktop_library
import com.promenar.infinity.resources.desktop_rail_recording
import com.promenar.infinity.resources.desktop_rail_switch_dark
import com.promenar.infinity.resources.desktop_rail_switch_light
import com.promenar.infinity.resources.desktop_rail_switch_system
import com.promenar.infinity.resources.desktop_rail_theme_dark
import com.promenar.infinity.resources.desktop_rail_theme_light
import com.promenar.infinity.resources.desktop_rail_theme_system
import com.promenar.infinity.resources.desktop_settings
import com.promenar.infinity.resources.desktop_theater
import com.promenar.infinity.ui.rememberMainTabsState
import com.promenar.infinity.ui.settings.DesktopActiveQuitDialog
import com.promenar.infinity.ui.sync.RealtimePairingDialogHost
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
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
        if (width >= 24f && height >= (if (workspace == DesktopWorkspace.CHAT) 12f else 16f)) {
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
    if (workspace != DesktopWorkspace.CHAT) addDrag(railEnd + 8f, 0f, windowWidthDp - railEnd - 16f, 12f)
    when (workspace) {
        DesktopWorkspace.CHAT -> {
            // 目录最宽 344dp。取标题顶边，给右侧面板的加宽、关闭按钮留出操作区。
            val start = railEnd + if (twoPaneWidth) 356f else 72f
            addDrag(start, 0f, windowWidthDp - 140f - start, 12f)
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
            if (twoPaneWidth) {
                val listRight = railEnd + SHARED_HUB_LIST_WIDTH_DP
                val detailLeft = listRight + DESKTOP_DIVIDER_WIDTH_DP
                addDrag(detailLeft + 260f, 0f, (windowWidthDp - 220f) - (detailLeft + 260f), 44f)
            }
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
    windowVisible: Boolean = true,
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
    var themeButtonHovered by remember { mutableStateOf(false) }
    var settingsButtonHovered by remember { mutableStateOf(false) }
    var showRealtimeQrDialog by remember { mutableStateOf(false) }
    val showOnboarding = shouldShowDesktopOnboarding(
        step = onboardingState.step,
        bypassOnboarding = bypassOnboarding,
        forceOnboarding = forceOnboarding,
        enteredFirstChat = enteredFirstChat,
    )

    val mainTabsState = rememberMainTabsState()
    val panelShortcuts = remember(graph) { DesktopPanelShortcuts() }
    val primaryWorkspaces = remember {
        listOf(
            DesktopWorkspace.CHAT,
            DesktopWorkspace.THEATER,
            DesktopWorkspace.LIBRARY,
            DesktopWorkspace.RECORDING,
            DesktopWorkspace.SETTINGS,
        )
    }
    var mountedPrimaryWorkspaces by remember { mutableStateOf(emptySet<DesktopWorkspace>()) }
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
            cycleDesktopThemeMode(themeStore)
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

    val viewingCrossDeviceSyncInSettings = uiState.workspace == DesktopWorkspace.SYNC ||
        (
            uiState.workspace == DesktopWorkspace.SETTINGS &&
                (mainTabsState.settingsStack.firstOrNull() ?: mainTabsState.settingsLastRoot) == NavDestinations.CROSS_DEVICE_SYNC
            )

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
            // 仅在设置工作区尚未首次挂载时预置首屏根路由，避免首次进页闪现默认提供商页；
            // 若设置工作区已在后台保活，禁止抢先覆写 settingsStack，交由 SettingsTwoPane.selectRoot 统一驱动左右双栏同步。
            if (DesktopWorkspace.SETTINGS !in mountedPrimaryWorkspaces && isDesktopSettingsPaneRoot(route)) {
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
            panelShortcuts = panelShortcuts,
            onOpenCommands = {
                syncPopoverVisible = false
                onUiStateChange(uiState.copy(commandPaletteOpen = true))
            },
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

            val windowFocused = LocalWindowInfo.current.isWindowFocused
            // 主窗口失焦仅暂停动画（LocalMotionPaused = true），保留 LocalWorkspaceVisible 以免误停录音回放或错位通知避让。
            ProvideDesktopWorkspaceVisibility(visible = windowVisible, motionPaused = !windowFocused) {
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
                                // 由快速查找处理，输入法组字期间保留按键给输入框。
                                uiState.commandPaletteOpen -> false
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
                    // 提前保活命令面板 Room 快照，点击快速查找或按 ⌘K 时首帧即有数据、零冷查阻塞。
                    val commandPaletteSnapshot = rememberDesktopCommandPaletteSnapshot(graph)
                    var paletteMounted by remember { mutableStateOf(uiState.commandPaletteOpen) }
                    val paletteGlass = rememberFrostedChromeMaterial(FrostedChromeRole.FLOATING_DRAWER)
                    val paletteSource = rememberBackdropSource(
                        paletteGlass.isFrosted && (uiState.commandPaletteOpen || paletteMounted),
                    )
                    Row(Modifier.fillMaxSize().backdropSource(paletteSource)) {
                        DesktopNavigationRail(
                            selectedWorkspace = uiState.workspace,
                            themeMode = themePrefs.mode,
                            frosted = nativeSidebar && desktopSettings.frostedSidebar,
                            realtimeSyncStatus = realtimeSyncStatus,
                            syncActive = viewingCrossDeviceSyncInSettings,
                            settingsActive = isDesktopRailSettingsActive(uiState.workspace, viewingCrossDeviceSyncInSettings),
                            syncPopoverOpen = syncPopoverVisible,
                            onSyncHoverChanged = { syncTriggerHovered = it },
                            onThemeHoverChanged = { themeButtonHovered = it },
                            onSettingsHoverChanged = { settingsButtonHovered = it },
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
                            onCycleThemeMode = {
                                cycleDesktopThemeMode(themeStore)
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
                            CompositionLocalProvider(
                                LocalDesktopOpenRecordingSettings provides {
                                    dispatchSecondaryRoute(NavDestinations.RECORDING_SETTINGS)
                                },
                            ) {
                            val activeOverlay = fullPaneDestination
                            val effectiveWorkspace = if (uiState.workspace == DesktopWorkspace.SYNC) {
                                DesktopWorkspace.SETTINGS
                            } else {
                                uiState.workspace
                            }
                            val focusManager = LocalFocusManager.current
                            LaunchedEffect(effectiveWorkspace, activeOverlay) {
                                focusManager.clearFocus(force = true)
                            }
                            if (uiState.workspace == DesktopWorkspace.SYNC &&
                                DesktopWorkspace.SETTINGS !in mountedPrimaryWorkspaces &&
                                mainTabsState.settingsLastRoot != NavDestinations.CROSS_DEVICE_SYNC
                            ) {
                                mainTabsState.settingsLastRoot = NavDestinations.CROSS_DEVICE_SYNC
                                mainTabsState.settingsStack = listOf(NavDestinations.CROSS_DEVICE_SYNC)
                            }
                            if (effectiveWorkspace in primaryWorkspaces && effectiveWorkspace !in mountedPrimaryWorkspaces) {
                                mountedPrimaryWorkspaces = mountedPrimaryWorkspaces + effectiveWorkspace
                            }

                            val rootDropRegistry = LocalDesktopDropRegistry.current
                            val topModalBlocksDrop = uiState.commandPaletteOpen ||
                                showQuitDialog ||
                                showRealtimeQrDialog ||
                                realtimeSyncStatus.activePairing != null

                            // 五大核心容器（对话/剧场/资料/录音/设置）按首次访问懒挂载并常驻保活：
                            // 非活跃层保持组合与 ViewModel/滚动/草稿状态，直接跳过测量与放置、暂停动效可见性并置空拖放注册表，
                            // 以零测量、零绘制、零帧循环空转、零事件透传且杜绝后台工作区劫持窗口拖放的方式实现桌面秒切；
                            // 录音页仅在实际采集期间持有麦克风，后台不可见时由宿主自动暂停回放。
                            primaryWorkspaces.forEach { workspace ->
                                if (workspace in mountedPrimaryWorkspaces) {
                                    key(workspace) {
                                        val isActive = windowVisible && activeOverlay == null && effectiveWorkspace == workspace
                                        ProvideDesktopWorkspaceVisibility(visible = isActive) {
                                            CompositionLocalProvider(
                                                LocalDesktopDropRegistry provides rootDropRegistry.takeIf { isActive && !topModalBlocksDrop },
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .zIndex(if (isActive) 1f else 0f)
                                                        .focusGroup()
                                                        .focusProperties { canFocus = isActive }
                                                        .layout { measurable, constraints ->
                                                            if (!isActive) return@layout layout(0, 0) {}
                                                            val placeable = measurable.measure(constraints)
                                                            layout(placeable.width, placeable.height) {
                                                                placeable.place(0, 0)
                                                            }
                                                        },
                                                ) {
                                                    when (workspace) {
                                                        DesktopWorkspace.CHAT -> CompositionLocalProvider(
                                                            LocalConversationForeground provides (isActive && !uiState.commandPaletteOpen),
                                                        ) {
                                                            DesktopChatHubHost(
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
                                                        }

                                                        DesktopWorkspace.THEATER -> DesktopTheaterHost(
                                                            graph = graph,
                                                            initialRoomId = initialTheaterRoomId,
                                                            selectedRoomRequest = openTheaterRoomRequest,
                                                            onOpenDefaultModels = {
                                                                dispatchSecondaryRoute(NavDestinations.DEFAULT_MODELS)
                                                            },
                                                            onOpenChatSession = openChatSession,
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

                                                        DesktopWorkspace.RECORDING -> DesktopRecordingHost(
                                                            graph = graph,
                                                            incomingDocumentId = incomingRecordingDocId,
                                                            incomingRevision = incomingRecordingRev,
                                                            onBack = {
                                                                onUiStateChange(uiState.copy(workspace = DesktopWorkspace.LIBRARY))
                                                            },
                                                            onOpenDefaultModels = {
                                                                dispatchSecondaryRoute(NavDestinations.DEFAULT_MODELS)
                                                            },
                                                            onOpenLocalModels = {
                                                                dispatchSecondaryRoute(NavDestinations.LOCAL_MODELS)
                                                            },
                                                        )

                                                        DesktopWorkspace.SYNC -> Unit
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (activeOverlay != null) {
                                CompositionLocalProvider(
                                    LocalDesktopDropRegistry provides rootDropRegistry.takeIf { !topModalBlocksDrop },
                                ) {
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

                    val railTooltipBlocked = syncPopoverVisible ||
                        uiState.commandPaletteOpen ||
                        fullPaneDestination != null ||
                        showQuitDialog ||
                        showRealtimeQrDialog ||
                        realtimeSyncStatus.activePairing != null
                    val themeTooltipLabel = when (themePrefs.mode) {
                        InfinityThemeMode.SYSTEM -> stringResource(Res.string.desktop_rail_theme_system)
                        InfinityThemeMode.LIGHT -> stringResource(Res.string.desktop_rail_theme_light)
                        InfinityThemeMode.DARK -> stringResource(Res.string.desktop_rail_theme_dark)
                    }
                    DesktopRailHoverTooltip(
                        visible = themeButtonHovered && !railTooltipBlocked,
                        label = themeTooltipLabel,
                        shortcut = "⌘⇧D",
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 72.dp, bottom = 58.dp)
                            .zIndex(30f),
                    )
                    DesktopRailHoverTooltip(
                        visible = settingsButtonHovered && !railTooltipBlocked,
                        label = stringResource(Res.string.desktop_settings),
                        shortcut = "⌘,",
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 72.dp, bottom = 16.dp)
                            .zIndex(30f),
                    )

                    // 全局 ⌘K 命令面板（外层保活 Room 快照 + 顶部居中锚定 220ms 丝滑进出场）
                    val session = mainTabsState.hubSessionId.takeIf {
                        uiState.workspace == DesktopWorkspace.CHAT && fullPaneDestination == null &&
                            mainTabsState.hubStack.size == 1
                    }
                    DesktopCommandPaletteHost(
                        open = uiState.commandPaletteOpen,
                        graph = graph,
                        snapshot = commandPaletteSnapshot,
                        session = session,
                        panels = panelShortcuts.panelsFor(session),
                        onOpenPanel = { id ->
                            if (panelShortcuts.open(session, id)) {
                                mainTabsState.hubDrawerOpen = false
                                onUiStateChange(uiState.copy(commandPaletteOpen = false))
                            }
                        },
                        glass = paletteGlass,
                        backdrop = paletteSource,
                        onMountedChange = { paletteMounted = it },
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
                            cycleDesktopThemeMode(themeStore)
                            onUiStateChange(uiState.copy(commandPaletteOpen = false))
                        },
                    )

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
}

/** 桌面端导航轨底部「设置」与「跨设备同步」按钮单点亮蓝互斥判定。 */
internal fun isDesktopRailSettingsActive(
    workspace: DesktopWorkspace,
    viewingCrossDeviceSyncInSettings: Boolean,
): Boolean = workspace == DesktopWorkspace.SETTINGS && !viewingCrossDeviceSyncInSettings

@Composable
private fun DesktopNavigationRail(
    selectedWorkspace: DesktopWorkspace,
    themeMode: InfinityThemeMode,
    frosted: Boolean,
    realtimeSyncStatus: RealtimeSyncStatus,
    syncActive: Boolean,
    settingsActive: Boolean,
    syncPopoverOpen: Boolean,
    onSyncHoverChanged: (Boolean) -> Unit,
    onThemeHoverChanged: (Boolean) -> Unit,
    onSettingsHoverChanged: (Boolean) -> Unit,
    onSelectWorkspace: (DesktopWorkspace) -> Unit,
    onOpenSync: () -> Unit,
    onCycleThemeMode: () -> Unit,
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
        // 上区 4 项业务工作区：对话 (⌘1) / 剧场 (⌘2) / 资料 (⌘3) / 录音 (⌘4)
        val chatLabel = stringResource(Res.string.desktop_chat)
        val theaterLabel = stringResource(Res.string.desktop_theater)
        val libraryLabel = stringResource(Res.string.desktop_library)
        val railRecordingLabel = stringResource(Res.string.desktop_rail_recording)
        val settingsLabel = stringResource(Res.string.desktop_settings)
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
                DesktopWorkspace.RECORDING,
                if (selectedWorkspace == DesktopWorkspace.RECORDING) Icons.Rounded.Mic else Icons.Rounded.MicNone,
                railRecordingLabel,
            ),
        )
        primaryTabs.forEach { (ws, icon, label) ->
            RailItem(
                icon = icon,
                label = label,
                selected = selectedWorkspace == ws,
                onClick = { onSelectWorkspace(ws) },
            )
        }

        Spacer(Modifier.weight(1f))
        DesktopHairline(Modifier.padding(horizontal = 6.dp))

        // 下区 3 项统一 34dp 系统与状态控件：跨设备同步 / 外观模式三态循环 / 设置 (⌘,)
        DesktopRailSyncButton(
            status = realtimeSyncStatus,
            active = syncActive,
            popoverOpen = syncPopoverOpen,
            railSurfaceColor = if (frosted) scheme.surfaceContainerLowest else bg,
            onHoverChanged = onSyncHoverChanged,
            onClick = onOpenSync,
        )
        val (themeIcon, themeCd) = when (themeMode) {
            InfinityThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto to
                "${stringResource(Res.string.desktop_rail_theme_system)} · ${stringResource(Res.string.desktop_rail_switch_light)}"
            InfinityThemeMode.LIGHT -> Icons.Rounded.LightMode to
                "${stringResource(Res.string.desktop_rail_theme_light)} · ${stringResource(Res.string.desktop_rail_switch_dark)}"
            InfinityThemeMode.DARK -> Icons.Rounded.DarkMode to
                "${stringResource(Res.string.desktop_rail_theme_dark)} · ${stringResource(Res.string.desktop_rail_switch_system)}"
        }
        DesktopIconButton(
            icon = themeIcon,
            contentDescription = themeCd,
            size = 34.dp,
            onHoverChanged = onThemeHoverChanged,
            onClick = onCycleThemeMode,
            modifier = Modifier.testTag("desktop_rail_theme_button"),
        )
        DesktopIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = settingsLabel,
            active = settingsActive,
            size = 34.dp,
            onHoverChanged = onSettingsHoverChanged,
            onClick = { onSelectWorkspace(DesktopWorkspace.SETTINGS) },
            modifier = Modifier.testTag("desktop_rail_settings_button"),
        )
    }
}

@Composable
private fun DesktopRailHoverTooltip(
    visible: Boolean,
    label: String,
    shortcut: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reduce = LocalDesktopReduceMotion.current
    val shape = RoundedCornerShape(8.dp)
    AnimatedVisibility(
        visible = visible,
        enter = if (reduce) EnterTransition.None else fadeIn(tween(110)),
        exit = if (reduce) ExitTransition.None else fadeOut(tween(90)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(scheme.surfaceContainerHighest)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), shape)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesktopOneLine(
                text = label,
                color = scheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
            )
            if (shortcut.isNotBlank()) {
                DesktopMono(
                    text = shortcut,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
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
