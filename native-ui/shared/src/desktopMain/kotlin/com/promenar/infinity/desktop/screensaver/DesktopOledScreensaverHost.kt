package com.promenar.infinity.desktop.screensaver

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.TaskRepository
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.shell.ProvideDesktopLocaleEnvironment
import com.promenar.infinity.desktop.shell.rememberDesktopThemePreferenceStore
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.common.InfinitySurfaceMood
import com.promenar.infinity.ui.common.LocalInfinitySurfaceMood
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.screensaver.DESKTOP_SCREENSAVER_WINDOW_TITLE
import com.promenar.infinity.ui.screensaver.DesktopScreensaverTargetPlan
import com.promenar.infinity.ui.screensaver.OledScreensaverContent
import com.promenar.infinity.ui.screensaver.OledScreensaverStatus
import com.promenar.infinity.ui.screensaver.ScreensaverPendingApprovalItem
import com.promenar.infinity.ui.screensaver.parseMacDisplaysSpec
import com.promenar.infinity.ui.screensaver.resolveDesktopScreensaverTargets
import com.promenar.infinity.ui.screensaver.resolveOledScreensaverStatus
import com.promenar.infinity.ui.screensaver.shouldAutoTriggerDesktopScreensaver
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.Color as AwtColor
import java.awt.EventQueue
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

/**
 * macOS 桌面端多屏 OLED 待机护屏宿主：
 * - 独立于主窗口挂载在应用作用域下，主窗口隐藏在后台时仍按系统级 HID 无操作时长自动触发，不受其他应用防息屏断言阻断；
 * - 主目标屏由 Compose 渲染 100% 同源的星尘时钟、品牌动画与实时智能体/待确认摘要，并经 AppKit 提升至 `NSScreenSaverWindowLevel`；
 * - 其余受保护副屏由原生零 GPU 消耗纯黑 `#000000` `NSWindow` 全屏熄灭；
 * - 仅在护屏可见时订阅智能体运行态、步骤与待确认项，关闭态零额外采集开销。
 */
@Composable
fun DesktopOledScreensaverHost(
    graph: DesktopAppGraph,
    autoIdleEnabled: Boolean,
    manualTriggerSeq: Int,
    nativeWakeSeq: Int,
    onFocusMainWindow: () -> Unit,
) {
    val themeStore = rememberDesktopThemePreferenceStore(graph)
    val themePrefs by themeStore.state.collectAsState()
    val prefs = themePrefs.oledScreensaver

    var activePlan by remember { mutableStateOf<DesktopScreensaverTargetPlan?>(null) }
    var manualTriggered by remember { mutableStateOf(false) }
    var sessionSeq by remember { mutableIntStateOf(0) }
    var handledManualSeq by remember { mutableIntStateOf(manualTriggerSeq) }
    var handledNativeWakeSeq by remember { mutableIntStateOf(nativeWakeSeq) }
    // 记录退出瞬间的系统空闲秒数，防止程序或通知触发退出后在空闲计时尚未清零前立刻重触发。
    var dismissedAtIdleSeconds by remember { mutableDoubleStateOf(-1.0) }
    var latestStatusHasPendingApproval by remember { mutableStateOf(false) }

    fun launchScreensaver(manual: Boolean) {
        val displays = parseMacDisplaysSpec(runCatching { MacChromeBridge.listDisplays() }.getOrDefault(""))
        val plan = resolveDesktopScreensaverTargets(
            displays = displays,
            scope = prefs.displayScope,
            fallbackToPrimaryWhenNoExternal = manual,
        ) ?: return
        manualTriggered = manual
        sessionSeq += 1
        activePlan = plan
    }

    fun dismissScreensaver(fromNativeMonitor: Boolean) {
        if (activePlan == null) return
        val shouldFocusMain = latestStatusHasPendingApproval
        activePlan = null
        manualTriggered = false
        latestStatusHasPendingApproval = false
        dismissedAtIdleSeconds = runCatching { MacChromeBridge.systemIdleSeconds() }.getOrDefault(0.0)
        if (!fromNativeMonitor) {
            runCatching {
                MacChromeBridge.exitScreensaverOverlay(restorePreviousApp = !shouldFocusMain)
            }
        }
        if (shouldFocusMain) {
            onFocusMainWindow()
        }
    }

    // 响应菜单栏「立即护屏」与设置页「立即护屏 → 进入」手动触发。
    LaunchedEffect(manualTriggerSeq) {
        if (manualTriggerSeq > handledManualSeq) {
            handledManualSeq = manualTriggerSeq
            launchScreensaver(manual = true)
        }
    }

    // 响应 AppKit 本地键鼠/防微震事件监听器发回的唤醒指令。
    LaunchedEffect(nativeWakeSeq) {
        if (nativeWakeSeq > handledNativeWakeSeq) {
            handledNativeWakeSeq = nativeWakeSeq
            dismissScreensaver(fromNativeMonitor = true)
        }
    }

    // 设置总开关关闭时，若当前是自动触发的护屏立即退出。
    LaunchedEffect(prefs.enabled, activePlan, manualTriggered) {
        if (activePlan != null && !manualTriggered && !prefs.enabled) {
            dismissScreensaver(fromNativeMonitor = false)
        }
    }

    // 无权限系统级 HID 空闲轮询：仅在用户启用待机屏保且当前未处于护屏态时以 1Hz 轻量检查。
    LaunchedEffect(autoIdleEnabled, prefs.enabled, prefs.normalizedIdleTimeoutMinutes, prefs.displayScope, activePlan) {
        if (!autoIdleEnabled || !prefs.enabled || activePlan != null) return@LaunchedEffect
        while (true) {
            val idle = runCatching { MacChromeBridge.systemIdleSeconds() }.getOrDefault(0.0)
            if (dismissedAtIdleSeconds >= 0.0) {
                if (idle < 5.0 || idle < dismissedAtIdleSeconds - 1.0) {
                    dismissedAtIdleSeconds = -1.0
                }
            }
            if (dismissedAtIdleSeconds < 0.0 &&
                shouldAutoTriggerDesktopScreensaver(prefs, systemIdleSeconds = idle, hasTargetDisplays = true)
            ) {
                val displays = parseMacDisplaysSpec(runCatching { MacChromeBridge.listDisplays() }.getOrDefault(""))
                val plan = resolveDesktopScreensaverTargets(
                    displays = displays,
                    scope = prefs.displayScope,
                    fallbackToPrimaryWhenNoExternal = false,
                )
                if (plan != null) {
                    manualTriggered = false
                    sessionSeq += 1
                    activePlan = plan
                    break
                }
            }
            delay(1_000L)
        }
    }

    val currentPlan = activePlan
    if (currentPlan != null) {
        val windowState = rememberWindowState(
            position = WindowPosition(0.dp, 0.dp),
            size = DpSize(
                currentPlan.primaryDisplay.width.dp.coerceAtLeast(640.dp),
                currentPlan.primaryDisplay.height.dp.coerceAtLeast(360.dp),
            ),
        )
        val reduceMotion = remember { runCatching { MacChromeBridge.systemReduceMotion() }.getOrDefault(false) }

        Window(
            onCloseRequest = { dismissScreensaver(fromNativeMonitor = false) },
            title = DESKTOP_SCREENSAVER_WINDOW_TITLE,
            undecorated = true,
            transparent = false,
            resizable = false,
            // 严禁传 alwaysOnTop = true：AWT 会将窗口层级降为 NSFloatingWindowLevel(3)，压在 macOS 菜单栏(24)下方；
            // 全屏层级由 MacChromeBridge.enterScreensaverOverlay 统一提升至 NSScreenSaverWindowLevel+1(1001)。
            alwaysOnTop = false,
            focusable = true,
            state = windowState,
            onKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown) {
                    dismissScreensaver(fromNativeMonitor = false)
                    true
                } else {
                    false
                }
            },
        ) {
            DisposableEffect(window, currentPlan, sessionSeq) {
                var disposed = false
                var elevated = false
                window.background = AwtColor.BLACK
                window.contentPane.background = AwtColor.BLACK
                val blackoutCsv = currentPlan.blackoutDisplayIndices.joinToString(",")
                fun elevateNativeOverlay() {
                    if (disposed || elevated) return
                    elevated = true
                    runCatching {
                        MacChromeBridge.enterScreensaverOverlay(
                            windowTitle = DESKTOP_SCREENSAVER_WINDOW_TITLE,
                            primaryDisplayIndex = currentPlan.primaryDisplay.index,
                            blackoutIndicesCsv = blackoutCsv,
                            hideCursor = true,
                        )
                    }
                }
                val openListener = object : WindowAdapter() {
                    override fun windowOpened(e: WindowEvent) = elevateNativeOverlay()
                }
                window.addWindowListener(openListener)
                EventQueue.invokeLater {
                    if (window.isShowing) elevateNativeOverlay()
                }
                onDispose {
                    disposed = true
                    window.removeWindowListener(openListener)
                    runCatching {
                        MacChromeBridge.exitScreensaverOverlay(restorePreviousApp = false)
                    }
                }
            }

            // 自动触发采用柔和 2.2s 淡入，避免暗室突兀跳亮；手动触发快速 260ms 响应。
            var fadeTarget by remember(sessionSeq) { mutableFloatStateOf(if (reduceMotion) 1f else 0f) }
            LaunchedEffect(sessionSeq) {
                fadeTarget = 1f
            }
            val fadeAlpha by animateFloatAsState(
                targetValue = fadeTarget,
                animationSpec = tween(
                    durationMillis = when {
                        reduceMotion -> 0
                        manualTriggered -> 260
                        else -> 2_200
                    },
                ),
                label = "desktop_oled_screensaver_fade",
            )

            val liveStatus = rememberDesktopLiveOledScreensaverStatus(graph)
            LaunchedEffect(liveStatus) {
                latestStatusHasPendingApproval = liveStatus is OledScreensaverStatus.PendingApproval
            }
            val (timeText, dateText) = rememberDesktopLiveClockTexts(graph)

            val screensaverTheme = remember(themePrefs.primaryColor, themePrefs.schemeStyle) {
                InfinityThemePreferences(
                    mode = InfinityThemeMode.DARK,
                    pureBlack = true,
                    colorSource = InfinityColorSource.INFINITY,
                    primaryColor = themePrefs.primaryColor,
                    schemeStyle = themePrefs.schemeStyle,
                )
            }
            InfinityTheme(preferences = screensaverTheme) {
                ProvideDesktopLocaleEnvironment(
                    localeController = graph.platformServices.localeController,
                    recreateSubtreeOnChange = false,
                ) {
                    CompositionLocalProvider(
                        LocalPlatformCapabilities provides defaultPlatformCapabilities(),
                        LocalInfinitySurfaceMood provides InfinitySurfaceMood.Obsidian,
                        LocalDesktopReduceMotion provides reduceMotion,
                        LocalMotionPaused provides false,
                    ) {
                        OledScreensaverContent(
                            timeText = timeText,
                            dateText = dateText,
                            showClock = prefs.showClock,
                            brightness = prefs.brightness,
                            status = liveStatus,
                            fadeAlpha = fadeAlpha,
                            onWake = { dismissScreensaver(fromNativeMonitor = false) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDesktopLiveClockTexts(graph: DesktopAppGraph): Pair<String, String> {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val toNextMinute = (60_000L - (current % 60_000L)).coerceIn(250L, 60_000L)
            delay(toNextMinute + 40L)
        }
    }
    val localeTag by graph.platformServices.localeController.languageTag.collectAsState()
    val locale = remember(localeTag) { graph.platformServices.localeController.currentLocale() }
    return remember(nowMs / 60_000L, locale) {
        val date = Date(nowMs)
        val timeFmt = SimpleDateFormat("HH:mm", locale)
        val datePattern = if (locale.language.equals("zh", ignoreCase = true)) {
            "M月d日 · E"
        } else {
            "MMM d · EEE"
        }
        val dateFmt = SimpleDateFormat(datePattern, locale)
        timeFmt.format(date) to dateFmt.format(date)
    }
}

/** 仅在桌面护屏可见时挂载的全局智能体、剧场与待确认聚合器。 */
@Composable
private fun rememberDesktopLiveOledScreensaverStatus(graph: DesktopAppGraph): OledScreensaverStatus {
    val generations by graph.generationCoordinator.sessions.collectAsState()
    val subagentRuns by graph.wave2S2.subagentLauncher.activeRuns.collectAsState()
    val scriptApprovals by graph.wave2S2.scriptApprovals.pending.collectAsState()
    val subagentApprovals by graph.wave2S2.subagentApprovals.pending.collectAsState()
    val askUserLedger = remember(graph) { AskUserLedgerRepository(graph.database) }
    val askUserPending by remember(askUserLedger) { askUserLedger.observeAllPending() }
        .collectAsState(initial = emptyList())
    val theaterLive by graph.theaterService.orchestrator.liveState.collectAsState()
    val chatState by graph.wave2S2.store.state.collectAsState()

    val primaryRunningSessionId = remember(generations) {
        generations.values
            .filter {
                it.phase in setOf(
                    GenerationPhase.QUEUED,
                    GenerationPhase.PREPARING,
                    GenerationPhase.BUILDING_CONTEXT,
                    GenerationPhase.CONNECTING,
                    GenerationPhase.THINKING,
                    GenerationPhase.STREAMING,
                    GenerationPhase.EXECUTING_TOOLS,
                    GenerationPhase.POST_PROCESSING,
                )
            }
            .maxByOrNull { it.startedAt }
            ?.sessionId
    }

    val taskRepository = remember(graph) { TaskRepository(graph.database.taskNodeDao(), graph.database) }
    val activeTaskSteps by remember(taskRepository, primaryRunningSessionId) {
        if (primaryRunningSessionId != null) {
            taskRepository.observeActiveTree(primaryRunningSessionId)
        } else {
            flowOf(emptyList<TaskStep>())
        }
    }.collectAsState(initial = emptyList())

    val sessionTitleLookup: (String) -> String = remember(chatState.sessions) {
        val byId = chatState.sessions.associateBy { it.id }
        val lookup: (String) -> String = { sessionId ->
            byId[sessionId]?.title?.takeIf(String::isNotBlank) ?: ""
        }
        lookup
    }

    val pendingApprovals = remember(scriptApprovals, subagentApprovals, askUserPending, sessionTitleLookup) {
        buildList {
            scriptApprovals.forEach { item ->
                add(
                    ScreensaverPendingApprovalItem(
                        sourceName = sessionTitleLookup(item.sessionId),
                        summary = item.target.ifBlank { item.toolName },
                    ),
                )
            }
            subagentApprovals.forEach { item ->
                add(
                    ScreensaverPendingApprovalItem(
                        sourceName = sessionTitleLookup(item.sessionId).ifBlank { item.subagentDescription },
                        summary = item.target ?: item.toolName,
                    ),
                )
            }
            askUserPending.forEach { item ->
                add(
                    ScreensaverPendingApprovalItem(
                        sourceName = sessionTitleLookup(item.sessionId),
                        summary = item.request.questions.firstOrNull()?.question.orEmpty(),
                    ),
                )
            }
        }
    }

    val activeSubagentCount = remember(subagentRuns) {
        subagentRuns.count { it.status.isActive }
    }
    val theaterActive = theaterLive.phase != StoryOrchestratorPhase.IDLE && !theaterLive.activeRunId.isNullOrBlank()
    val theaterTitle = if (theaterActive) theaterLive.activeRoomTitle else null
    val theaterSpeaker = if (theaterActive) theaterLive.activeSpeakerName else null

    return remember(
        generations,
        activeSubagentCount,
        pendingApprovals,
        theaterTitle,
        theaterSpeaker,
        sessionTitleLookup,
        primaryRunningSessionId,
        activeTaskSteps,
    ) {
        resolveOledScreensaverStatus(
            generations = generations,
            activeSubagentCount = activeSubagentCount,
            pendingApprovals = pendingApprovals,
            theaterActiveTitle = theaterTitle,
            theaterSpeakerName = theaterSpeaker,
            sessionName = sessionTitleLookup,
            taskStepsBySession = { sid -> if (sid == primaryRunningSessionId) activeTaskSteps else emptyList() },
        )
    }
}
