package com.promenar.infinity.desktop

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.schedule.ScheduledTask
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 桌面端后台运行态快照：供菜单栏托盘、防 App Nap 断言、设置页状态与退出确认弹窗共享。 */
data class DesktopKeepAliveSnapshot(
    val activeGenerations: Int = 0,
    val runningJobs: Int = 0,
    val pendingApprovals: Int = 0,
    val enabledSchedules: Int = 0,
    val isRecording: Boolean = false,
    val keepAliveAsserted: Boolean = false,
) {
    /** 存在正在执行中的对话、剧场、终端后台任务或录音。 */
    val hasActiveWork: Boolean
        get() = activeGenerations > 0 || runningJobs > 0 || isRecording

    /** 手动退出前是否应弹出活跃任务确认框。 */
    val shouldConfirmQuit: Boolean
        get() = hasActiveWork || pendingApprovals > 0

    /** 托盘状态等级：0 空闲、1 执行中（蓝色角标点）、2 等待审批（琥珀角标点）。 */
    val trayStatusLevel: Int
        get() = when {
            pendingApprovals > 0 -> MacChromeBridge.STATUS_APPROVAL
            hasActiveWork -> MacChromeBridge.STATUS_RUNNING
            else -> MacChromeBridge.STATUS_IDLE
        }
}

/** 来自菜单栏托盘、系统通知或原生护屏遮罩的宿主指令。 */
sealed interface DesktopHostCommand {
    data object StartScreensaver : DesktopHostCommand
    data object ScreensaverWake : DesktopHostCommand
    data object ShowWindow : DesktopHostCommand
    data object NewChat : DesktopHostCommand
    data object OpenBackgroundSettings : DesktopHostCommand
    data class OpenSession(val sessionId: String) : DesktopHostCommand
    data object RequestQuit : DesktopHostCommand
}

/** 面向单测可替换的原生保活与托盘端口。 */
interface DesktopNativeKeepAlivePort {
    fun setKeepAliveActive(active: Boolean, reason: String)
    fun updateStatusItem(
        statusLevel: Int,
        summary: String,
        metrics: String,
        screensaverLabel: String,
        showLabel: String,
        newChatLabel: String,
        backgroundLabel: String,
        quitLabel: String,
    )
    fun removeStatusItem()
    fun waitHostEvent(timeoutMs: Int): String?
    fun requestNotificationPermission()
    fun postNotification(identifier: String, title: String, body: String, sessionId: String)
    fun setLaunchAtLogin(enabled: Boolean): Boolean
    fun isLaunchAtLoginEnabled(): Boolean
}

object MacDesktopNativeKeepAlivePort : DesktopNativeKeepAlivePort {
    override fun setKeepAliveActive(active: Boolean, reason: String) =
        MacChromeBridge.setKeepAliveActive(active, reason)

    override fun updateStatusItem(
        statusLevel: Int,
        summary: String,
        metrics: String,
        screensaverLabel: String,
        showLabel: String,
        newChatLabel: String,
        backgroundLabel: String,
        quitLabel: String,
    ) = MacChromeBridge.updateStatusItem(
        statusLevel = statusLevel,
        summary = summary,
        metrics = metrics,
        screensaverLabel = screensaverLabel,
        showLabel = showLabel,
        newChatLabel = newChatLabel,
        backgroundLabel = backgroundLabel,
        quitLabel = quitLabel,
    )

    override fun removeStatusItem() = MacChromeBridge.removeStatusItem()

    override fun waitHostEvent(timeoutMs: Int): String? = MacChromeBridge.waitHostEvent(timeoutMs)

    override fun requestNotificationPermission() = MacChromeBridge.requestNotificationPermission()

    override fun postNotification(identifier: String, title: String, body: String, sessionId: String) =
        MacChromeBridge.postNotification(identifier, title, body, sessionId)

    override fun setLaunchAtLogin(enabled: Boolean): Boolean = MacChromeBridge.setLaunchAtLogin(enabled)

    override fun isLaunchAtLoginEnabled(): Boolean = MacChromeBridge.isLaunchAtLoginEnabled()
}

internal fun parseDesktopHostCommand(raw: String?): DesktopHostCommand? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return when {
        value == "screensaver_now" -> DesktopHostCommand.StartScreensaver
        value == "screensaver_wake" -> DesktopHostCommand.ScreensaverWake
        value == "show" -> DesktopHostCommand.ShowWindow
        value == "new_chat" -> DesktopHostCommand.NewChat
        value == "background" -> DesktopHostCommand.OpenBackgroundSettings
        value == "quit" -> DesktopHostCommand.RequestQuit
        value.startsWith("open_session:") -> {
            val sessionId = value.removePrefix("open_session:").trim()
            if (sessionId.isNotEmpty()) DesktopHostCommand.OpenSession(sessionId) else DesktopHostCommand.ShowWindow
        }
        else -> null
    }
}

internal fun computeKeepAliveSnapshot(
    sessions: Map<String, GenerationTaskSnapshot>,
    jobs: List<BackgroundJob>,
    enabledSchedules: Int,
    isRecording: Boolean,
    activeTheaterRuns: Int = 0,
): DesktopKeepAliveSnapshot {
    val activeGenerations = sessions.values.count { snapshot ->
        snapshot.phase != GenerationPhase.COMPLETED &&
            snapshot.phase != GenerationPhase.CANCELLED &&
            snapshot.phase != GenerationPhase.FAILED &&
            snapshot.phase != GenerationPhase.PERSISTENCE_FAILED &&
            snapshot.phase != GenerationPhase.WAITING_APPROVAL &&
            snapshot.phase != GenerationPhase.WAITING_INPUT
    } + activeTheaterRuns
    val pendingApprovals = sessions.values.count { snapshot ->
        snapshot.phase == GenerationPhase.WAITING_APPROVAL || snapshot.phase == GenerationPhase.WAITING_INPUT
    }
    val runningJobs = jobs.count { !it.state.isTerminal }
    val hasActive = activeGenerations > 0 || runningJobs > 0 || isRecording
    return DesktopKeepAliveSnapshot(
        activeGenerations = activeGenerations,
        runningJobs = runningJobs,
        pendingApprovals = pendingApprovals,
        enabledSchedules = enabledSchedules,
        isRecording = isRecording,
        keepAliveAsserted = hasActive,
    )
}

internal data class DesktopTrayMenuText(
    val summary: String,
    val metrics: String,
    val screensaverLabel: String,
    val showLabel: String,
    val newChatLabel: String,
    val backgroundLabel: String,
    val quitLabel: String,
)

internal fun formatDesktopTrayMenuText(
    snapshot: DesktopKeepAliveSnapshot,
    english: Boolean,
): DesktopTrayMenuText {
    val summary = when (snapshot.trayStatusLevel) {
        MacChromeBridge.STATUS_APPROVAL -> if (english) "Infinity Deck · Confirmation Needed" else "Infinity Deck · 等待确认"
        MacChromeBridge.STATUS_RUNNING -> if (english) "Infinity Deck · Running" else "Infinity Deck · 后台运行中"
        else -> if (english) "Infinity Deck · Ready" else "Infinity Deck · 后台待命"
    }
    val activeTotal = snapshot.activeGenerations + snapshot.runningJobs + if (snapshot.isRecording) 1 else 0
    val metricsParts = buildList {
        if (activeTotal > 0) {
            add(
                if (english) {
                    if (activeTotal == 1) "1 task running" else "$activeTotal tasks running"
                } else {
                    "$activeTotal 个任务运行中"
                },
            )
        }
        if (snapshot.pendingApprovals > 0) {
            add(
                if (english) {
                    "${snapshot.pendingApprovals} waiting for confirmation"
                } else {
                    "${snapshot.pendingApprovals} 项等待确认"
                },
            )
        }
    }
    return DesktopTrayMenuText(
        summary = summary,
        metrics = metricsParts.joinToString(" · "),
        screensaverLabel = if (english) "Start Screensaver" else "立即护屏",
        showLabel = if (english) "Show Main Window" else "显示主窗口",
        newChatLabel = if (english) "New Chat" else "新建对话",
        backgroundLabel = if (english) "Background & Schedules" else "后台与定时任务",
        quitLabel = if (english) "Quit Infinity Deck" else "退出 Infinity Deck",
    )
}

/**
 * macOS 桌面端 ADE 后台保活与通知区域总控：
 * - 独立于主窗口生命周期运行，关闭主窗口不中断任务；
 * - 实时聚合对话与剧场生成、后台任务、待审批、定时任务和录音状态，维护防 App Nap 断言与菜单栏图标角标；
 * - 主窗口隐藏时在任务完成或等待审批时推送 macOS 原生通知，点击通知直接定位对应会话。
 */
class DesktopKeepAliveController internal constructor(
    private val sessionsFlow: Flow<Map<String, GenerationTaskSnapshot>>,
    private val jobsFlow: Flow<List<BackgroundJob>>,
    private val schedulesFlow: Flow<List<ScheduledTask>>,
    private val recordingActiveFlow: Flow<Boolean>,
    private val languageTagFlow: Flow<String>,
    private val notificationsEnabled: () -> Boolean,
    private val port: DesktopNativeKeepAlivePort = MacDesktopNativeKeepAlivePort,
    private val enableNativeTray: Boolean = true,
    private val database: InfinityDatabase? = null,
    private val onWindowHiddenChanged: (Boolean) -> Unit = {},
    private val suppressGenericSessionNotification: (String) -> Boolean = { false },
) : Closeable {
    constructor(
        graph: DesktopAppGraph,
        port: DesktopNativeKeepAlivePort = MacDesktopNativeKeepAlivePort,
        enableNativeTray: Boolean = true,
    ) : this(
        sessionsFlow = graph.generationCoordinator.sessions,
        jobsFlow = graph.backgroundJobManager.observe(null),
        schedulesFlow = graph.scheduledTaskController.observe(null),
        recordingActiveFlow = graph.wave4StoryRecording.activity.map { it.hasActiveMutation }.distinctUntilChanged(),
        languageTagFlow = graph.platformServices.localeController.languageTag,
        notificationsEnabled = { graph.settingsStore.state.value.desktopNotificationsEnabled },
        port = port,
        enableNativeTray = enableNativeTray,
        database = graph.database,
        onWindowHiddenChanged = { graph.desktopWindowHidden.set(it) },
        suppressGenericSessionNotification = graph::isSystemTurnSuppressingGenericNotice,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val closed = AtomicBoolean(false)
    private val mutableSnapshot = MutableStateFlow(DesktopKeepAliveSnapshot())
    val snapshot: StateFlow<DesktopKeepAliveSnapshot> = mutableSnapshot.asStateFlow()

    private suspend fun activeTheaterRunCount(): Int = database?.storyRoomDao()?.getActiveRuns()?.size ?: 0

    /** 退出时回读剧场占用，覆盖写入数据库后托盘快照尚未更新的间隙。 */
    suspend fun shouldConfirmQuit(): Boolean {
        if (snapshot.value.shouldConfirmQuit) return true
        return try {
            activeTheaterRunCount() > 0 || snapshot.value.shouldConfirmQuit
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 无法确认剧场空闲时，仍交由用户确认退出。
            true
        }
    }

    // 使用缓冲 Channel 承接托盘与原生通知点击，防止窗口启动与订阅间隙丢弃宿主指令。
    private val commandChannel = Channel<DesktopHostCommand>(Channel.BUFFERED)
    val commands: Flow<DesktopHostCommand> = commandChannel.receiveAsFlow()

    @Volatile
    var windowHidden: Boolean = false
        set(value) {
            field = value
            onWindowHiddenChanged(value)
        }

    private var eventLoopJob: Job? = null
    private var monitorJob: Job? = null

    fun start() {
        if (closed.get() || monitorJob != null) return
        if (enableNativeTray) {
            runCatching { port.requestNotificationPermission() }
        }
        var lastAsserted: Boolean? = null
        var lastSessions: Map<String, GenerationTaskSnapshot> = emptyMap()
        var lastJobs: Map<String, BackgroundJob> = emptyMap()

        monitorJob = scope.launch {
            val activeTheaterRuns = database?.invalidationTracker?.createFlow("story_runs")
                ?.map { activeTheaterRunCount() }?.distinctUntilChanged() ?: flowOf(0)
            combine(
                combine(sessionsFlow, activeTheaterRuns) { sessions, theaterRuns -> sessions to theaterRuns },
                jobsFlow,
                schedulesFlow,
                recordingActiveFlow,
                languageTagFlow,
            ) { (sessions, theaterRuns), jobs, schedules, recordingActive, langTag ->
                val snap = computeKeepAliveSnapshot(
                    sessions = sessions,
                    jobs = jobs,
                    enabledSchedules = schedules.count { it.enabled },
                    isRecording = recordingActive,
                    activeTheaterRuns = theaterRuns,
                )
                Triple(snap, langTag.startsWith("en", ignoreCase = true), Pair(sessions, jobs))
            }.collect { (snap, english, raw) ->
                val (sessions, jobs) = raw
                mutableSnapshot.value = snap
                if (enableNativeTray) {
                    if (lastAsserted != snap.keepAliveAsserted) {
                        lastAsserted = snap.keepAliveAsserted
                        runCatching {
                            port.setKeepAliveActive(
                                active = snap.keepAliveAsserted,
                                reason = "Infinity Deck active generation or background jobs",
                            )
                        }
                    }
                    val menu = formatDesktopTrayMenuText(snap, english)
                    runCatching {
                        port.updateStatusItem(
                            statusLevel = snap.trayStatusLevel,
                            summary = menu.summary,
                            metrics = menu.metrics,
                            screensaverLabel = menu.screensaverLabel,
                            showLabel = menu.showLabel,
                            newChatLabel = menu.newChatLabel,
                            backgroundLabel = menu.backgroundLabel,
                            quitLabel = menu.quitLabel,
                        )
                    }
                    notifyTransitionsIfHidden(lastSessions, sessions, lastJobs, jobs, english)
                }
                lastSessions = sessions
                lastJobs = jobs.associateBy { it.id }
            }
        }

        if (enableNativeTray) {
            eventLoopJob = scope.launch {
                while (isActive && !closed.get()) {
                    val raw = runCatching { port.waitHostEvent(500) }.getOrNull()
                    val command = parseDesktopHostCommand(raw)
                    if (command != null) {
                        commandChannel.trySend(command)
                    }
                }
            }
        }
    }

    private fun notifyTransitionsIfHidden(
        previousSessions: Map<String, GenerationTaskSnapshot>,
        currentSessions: Map<String, GenerationTaskSnapshot>,
        previousJobs: Map<String, BackgroundJob>,
        currentJobs: List<BackgroundJob>,
        english: Boolean,
    ) {
        if (!windowHidden || !notificationsEnabled()) return
        currentSessions.forEach { (sessionId, current) ->
            if (suppressGenericSessionNotification(sessionId)) return@forEach
            val prev = previousSessions[sessionId]
            if (prev?.phase != current.phase) {
                val identifier = desktopSessionNotificationIdentifier(sessionId)
                when (current.phase) {
                    GenerationPhase.WAITING_APPROVAL -> port.postNotification(
                        identifier = identifier,
                        title = if (english) "Approval Required" else "需要确认工具执行",
                        body = if (english) "An agent action is waiting for your approval." else "有待确认的工具或宿主提权请求，点击立即审批",
                        sessionId = sessionId,
                    )
                    GenerationPhase.WAITING_INPUT -> port.postNotification(
                        identifier = identifier,
                        title = if (english) "Agent Needs Input" else "智能体等待你的回复",
                        body = if (english) "Click to return to the session." else "点击回到对应会话继续处理",
                        sessionId = sessionId,
                    )
                    GenerationPhase.COMPLETED -> if (prev != null) port.postNotification(
                        identifier = identifier,
                        title = if (english) "Response Ready" else "对话生成已完成",
                        body = if (english) "Click to view the completed reply." else "后台回复已就绪，点击查看结果",
                        sessionId = sessionId,
                    )
                    GenerationPhase.FAILED -> if (prev != null) port.postNotification(
                        identifier = identifier,
                        title = if (english) "Generation Failed" else "对话生成失败",
                        body = if (english) "Click to inspect error details." else "后台任务遇到错误，点击查看详情",
                        sessionId = sessionId,
                    )
                    else -> Unit
                }
            }
        }
        currentJobs.forEach { job ->
            val prev = previousJobs[job.id]
            if (prev != null && !prev.state.isTerminal && job.state.isTerminal) {
                val ok = job.state == BackgroundJobState.EXITED && job.exitCode == 0
                port.postNotification(
                    identifier = "job-${job.id}",
                    title = if (ok) {
                        if (english) "Background Job Finished" else "后台任务已完成"
                    } else {
                        if (english) "Background Job Ended" else "后台任务已结束"
                    },
                    body = job.summary.take(80),
                    sessionId = job.sessionId,
                )
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        monitorJob?.cancel()
        eventLoopJob?.cancel()
        if (enableNativeTray) {
            runCatching { port.setKeepAliveActive(false, "") }
            runCatching { port.removeStatusItem() }
        }
        commandChannel.close()
        scope.cancel()
    }
}
