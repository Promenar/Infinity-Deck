package com.promenar.infinity.ui.screensaver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.platform.PlatformKeepScreenOnEffect
import com.promenar.infinity.ui.common.InfinityFullscreenDialog
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

/** 从 Android 电池状态广播解析当前供电来源（零额外权限）。 */
internal fun parseAndroidChargingSource(intent: Intent?): ChargingSource {
    if (intent == null) return ChargingSource.NONE
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    return when {
        (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> ChargingSource.WIRELESS
        (plugged and (BatteryManager.BATTERY_PLUGGED_AC or BatteryManager.BATTERY_PLUGGED_USB)) != 0 -> ChargingSource.WIRED
        else -> ChargingSource.NONE
    }
}

/**
 * Android 手机端前台 OLED 待机屏保宿主：
 * - 监听系统充电状态（有线/无线/断开）与 Activity 无操作计时；
 * - 仅在启用且满足触发条件（或手动预览）时保持屏幕常亮，不无故耗电；
 * - 任意触碰、返回键、离开前台、开启触摸锁或停止充电（自动触发态）均立即退出并恢复系统栏与窗口亮度；
 * - 仅在屏保可见时订阅全局智能体运行态、计划步骤与待确认项，屏保关闭时零额外采集开销。
 */
@Composable
internal fun OledScreensaverHost(
    app: InfinityApplication,
    prefs: OledScreensaverPreferences,
    lastInteractionElapsedMs: StateFlow<Long>,
    previewRequestSeq: StateFlow<Long>,
    onUserActivity: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var appResumed by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        appResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { source, _ ->
            appResumed = source.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    var chargingSource by remember {
        val sticky = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        mutableStateOf(parseAndroidChargingSource(sticky))
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                chargingSource = parseAndroidChargingSource(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initial = runCatching { context.registerReceiver(receiver, filter) }.getOrNull()
        chargingSource = parseAndroidChargingSource(initial)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val touchLockCount by ActiveTouchLockTracker.activeCount.collectAsStateWithLifecycle()
    val touchLockActive = touchLockCount > 0
    val lastInteraction by lastInteractionElapsedMs.collectAsStateWithLifecycle()
    val previewSeq by previewRequestSeq.collectAsStateWithLifecycle()

    var active by remember { mutableStateOf(false) }
    var manualPreview by remember { mutableStateOf(false) }
    var handledPreviewSeq by remember { mutableLongStateOf(previewSeq) }

    // 仅在启用且满足触发条件，或处于预览/活跃态时保持屏幕常亮。
    val keepScreenOn = shouldKeepScreenOnForScreensaver(
        prefs = prefs,
        charging = chargingSource,
        appInForeground = appResumed,
        activePreview = active || manualPreview,
    )
    PlatformKeepScreenOnEffect(enabled = keepScreenOn)

    // 设置页「立即预览」显式拉起。
    LaunchedEffect(previewSeq) {
        if (previewSeq > handledPreviewSeq) {
            handledPreviewSeq = previewSeq
            if (appResumed && !touchLockActive) {
                manualPreview = true
                active = true
            }
        }
    }

    // 自动退出判定（离开前台、触摸锁优先、设置关闭、或自动触发态下拔线/离开无线底座）。
    LaunchedEffect(active, manualPreview, prefs, chargingSource, appResumed, touchLockActive) {
        if (shouldAutoDismissScreensaver(active, manualPreview, prefs, chargingSource, appResumed, touchLockActive)) {
            active = false
            manualPreview = false
            onUserActivity()
        }
    }

    // 零轮询精确等待计时器：只在满足前提时按剩余毫秒睡眠一次，用户一触碰即自动取消重启。
    LaunchedEffect(prefs, chargingSource, appResumed, touchLockActive, active, lastInteraction) {
        if (active || !prefs.enabled || !appResumed || touchLockActive) return@LaunchedEffect
        if (!prefs.trigger.isSatisfiedBy(chargingSource)) return@LaunchedEffect
        val thresholdMs = prefs.normalizedIdleTimeoutMinutes * 60_000L
        while (true) {
            val elapsed = (SystemClock.elapsedRealtime() - lastInteraction).coerceAtLeast(0L)
            if (shouldAutoTriggerScreensaver(prefs, chargingSource, appResumed, touchLockActive, elapsed)) {
                manualPreview = false
                active = true
                break
            }
            val remaining = (thresholdMs - elapsed).coerceAtLeast(250L)
            delay(remaining)
        }
    }

    if (active) {
        val wake: () -> Unit = {
            if (active) {
                active = false
                manualPreview = false
                onUserActivity()
            }
        }
        InfinityFullscreenDialog(
            onDismissRequest = wake,
            systemBarColor = InfinityPureBlack,
        ) {
            OledScreensaverWindowEffect(brightness = prefs.brightness)
            val status = rememberLiveOledScreensaverStatus(app)
            val (timeText, dateText) = rememberLiveClockTexts()
            CompositionLocalProvider(LocalMotionPaused provides false) {
                OledScreensaverContent(
                    timeText = timeText,
                    dateText = dateText,
                    showClock = prefs.showClock,
                    brightness = prefs.brightness,
                    status = status,
                    onWake = wake,
                )
            }
        }
    }
}

/**
 * 屏保专属全屏窗口效果：
 * - 隐藏系统状态栏与导航栏（沉浸式粘性模式，边缘滑动临时呼出）；
 * - 覆写窗口低亮度并在退出时恢复原亮度；
 * - 保持屏幕常亮。
 */
@Composable
private fun OledScreensaverWindowEffect(brightness: OledScreensaverBrightness) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    val targetBrightness = brightness.toWindowBrightness()

    DisposableEffect(window, view, targetBrightness) {
        val previousAttrs = WindowManager.LayoutParams().apply { copyFrom(window.attributes) }
        val controller = WindowCompat.getInsetsController(window, view)
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        window.attributes = WindowManager.LayoutParams().apply {
            copyFrom(previousAttrs)
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            screenBrightness = targetBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }

        onDispose {
            controller.systemBarsBehavior = previousBehavior
            controller.show(WindowInsetsCompat.Type.systemBars())
            window.attributes = previousAttrs
        }
    }
}

/** 对齐到分钟边界刷新的实时时间与本地化日期文案。 */
@Composable
private fun rememberLiveClockTexts(): Pair<String, String> {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val toNextMinute = (60_000L - (current % 60_000L)).coerceIn(250L, 60_000L)
            delay(toNextMinute + 40L)
        }
    }
    val locale = Locale.getDefault()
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

/** 仅在屏保可见时挂载的全局智能体运行态与待确认项聚合器。 */
@Composable
private fun rememberLiveOledScreensaverStatus(app: InfinityApplication): OledScreensaverStatus {
    val generations by app.generationCoordinator.sessions.collectAsStateWithLifecycle()
    val subagentRuns by app.subagentLauncher.activeRuns.collectAsStateWithLifecycle()
    val scriptApprovals by app.scriptFileApprovals.pending.collectAsStateWithLifecycle()
    val subagentApprovals by app.subagentApprovalBroker.pending.collectAsStateWithLifecycle()
    val askUserPending by remember(app) { app.askUserLedger.observeAllPending() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val theaterLive by app.storyRoomOrchestrator.liveState.collectAsStateWithLifecycle()
    val chatState by app.chatStore.state.collectAsStateWithLifecycle()

    val primaryRunningSessionId = remember(generations) {
        generations.values
            .filter {
                it.phase in setOf(
                    com.promenar.infinity.domain.generation.GenerationPhase.QUEUED,
                    com.promenar.infinity.domain.generation.GenerationPhase.PREPARING,
                    com.promenar.infinity.domain.generation.GenerationPhase.BUILDING_CONTEXT,
                    com.promenar.infinity.domain.generation.GenerationPhase.CONNECTING,
                    com.promenar.infinity.domain.generation.GenerationPhase.THINKING,
                    com.promenar.infinity.domain.generation.GenerationPhase.STREAMING,
                    com.promenar.infinity.domain.generation.GenerationPhase.EXECUTING_TOOLS,
                    com.promenar.infinity.domain.generation.GenerationPhase.POST_PROCESSING,
                )
            }
            .maxByOrNull { it.startedAt }
            ?.sessionId
    }

    val activeTaskSteps by remember(app, primaryRunningSessionId) {
        if (primaryRunningSessionId != null) {
            app.taskRepository.observeActiveTree(primaryRunningSessionId)
        } else {
            flowOf(emptyList<TaskStep>())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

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
