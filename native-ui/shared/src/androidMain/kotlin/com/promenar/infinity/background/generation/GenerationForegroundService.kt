package com.promenar.infinity.background.generation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.app.NotificationCompat
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.MainActivity
import com.promenar.infinity.R
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.subagent.SubagentRun
import com.promenar.infinity.domain.generation.CancellationReason
import com.promenar.infinity.domain.generation.GenerationCoordinator
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GenerationForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: InfinityApplication
    private lateinit var notificationFactory: GenerationNotificationFactory
    private var coordinator: GenerationCoordinator? = null
    private var failureReporter: ForegroundServiceFailureReporter? = null
    private var observerJob: Job? = null
    private var trackedTaskId: String? = null
    private var trackedSubagents = false
    private var trackedTheater: TheaterForegroundWork? = null
    private var theaterWakeJob: Job? = null
    private var subagentCount = 0
    private var latestStartId: Int = 0
    private val notificationThrottle = GenerationNotificationThrottle()
    private var pendingNotification: Job? = null
    private var latestWork: ForegroundWorkState? = null

    override fun onCreate() {
        super.onCreate()
        app = application as InfinityApplication
        notificationFactory = GenerationNotificationFactory(this, app.appIntentRouter) { id -> app.chatStore.getSession(id)?.title }
        failureReporter = app.generationForegroundController as? ForegroundServiceFailureReporter
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        when (intent?.action) {
            ACTION_TRACK -> if (promoteForCommand()) handleTrack(intent) else Unit
            ACTION_TRACK_SUBAGENTS -> if (promoteForCommand(subagents = true)) handleTrackSubagents() else Unit
            ACTION_TRACK_THEATER -> if (promoteForCommand(theater = true)) handleTrackTheater() else Unit
            ACTION_STOP -> handleStop(intent)
            ACTION_STOP_THEATER -> handleStopTheater(intent)
            else -> when {
                trackedTheater != null -> Unit
                else -> if (trackedTaskId == null && !trackedSubagents) stopSelfResult(startId) else Unit
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        coordinator?.cancelForPolicy(GenerationRuntimePolicy.BACKGROUND_ALLOWED, CancellationReason.TIMEOUT)
        val runId = trackedTheater?.runId
        if (runId != null && app.startupState.value == BackupStartupState.Ready) {
            serviceScope.launch(start = CoroutineStart.UNDISPATCHED) { app.storyRoomOrchestrator.cancelActiveRunIfCurrent(runId) }
        }
        stopUnconditionally()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleTrack(intent: Intent) {
        if (app.startupState.value != BackupStartupState.Ready) {
            stopUnconditionally()
            return
        }
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)?.takeIf(String::isNotBlank)
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf(String::isNotBlank)
        val assistantMessageId = intent.getStringExtra(EXTRA_ASSISTANT_MESSAGE_ID).orEmpty()
        if (taskId == null || sessionId == null) {
            stopUnconditionally()
            return
        }
        val activeCoordinator = app.generationCoordinator
        coordinator = activeCoordinator
        val initial = GenerationTaskSnapshot(
            taskId = taskId,
            sessionId = sessionId,
            assistantMessageId = assistantMessageId,
            phase = GenerationPhase.PREPARING,
            generatedChars = 0,
            startedAt = intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis()),
        )
        trackedTaskId = taskId
        if (!startImmediately(initial)) return
        observeWork(activeCoordinator)
    }

    private fun handleTrackSubagents() {
        if (app.startupState.value != BackupStartupState.Ready) {
            stopUnconditionally()
            return
        }
        val activeCoordinator = app.generationCoordinator
        coordinator = activeCoordinator
        subagentCount = app.subagentLauncher.activeRuns.value.count { it.status.isActive }
        trackedSubagents = subagentCount > 0
        observeWork(activeCoordinator)
    }

    private fun handleTrackTheater() {
        if (app.startupState.value != BackupStartupState.Ready) {
            stopUnconditionally()
            return
        }
        val activeCoordinator = app.generationCoordinator
        coordinator = activeCoordinator
        updateTheaterWork(theaterForegroundWork(app.storyRoomOrchestrator.liveState.value))
        observeWork(activeCoordinator)
    }

    private fun handleStopTheater(intent: Intent) {
        if (app.startupState.value != BackupStartupState.Ready) {
            stopUnconditionally()
            return
        }
        val runId = intent.getStringExtra(EXTRA_THEATER_RUN_ID)?.takeIf(String::isNotBlank) ?: return
        serviceScope.launch { app.storyRoomOrchestrator.cancelActiveRunIfCurrent(runId) }
        if (observerJob == null) stopSelfResult(latestStartId)
    }

    private fun observeWork(activeCoordinator: GenerationCoordinator) {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            val generationWork = combine(activeCoordinator.sessions, app.subagentLauncher.activeRuns) { snapshots, runs ->
                snapshots to runs
            }
            val theaterWork = app.storyRoomOrchestrator.liveState
                .map(::theaterForegroundWork)
                .distinctUntilChanged()
            combine(generationWork, theaterWork) { (snapshots, runs), theater ->
                reduceForegroundWork(snapshots, runs, theater)
            }
                .collect { work ->
                    trackedTaskId = work.generations.lastOrNull()?.taskId
                    subagentCount = work.subagentCount
                    trackedSubagents = subagentCount > 0
                    updateTheaterWork(work.theater)
                    if (work.isEmpty) stopTracking(null)
                    else scheduleNotification(work)
                }
        }
    }

    private fun updateTheaterWork(theater: TheaterForegroundWork?) {
        trackedTheater = theater
        if (theater == null) {
            theaterWakeJob?.cancel()
            theaterWakeJob = null
            return
        }
        if (theaterWakeJob?.isActive == true) return
        theaterWakeJob = serviceScope.launch {
            try {
                val lock = getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Infinity Deck:theater-generation")
                    .apply { setReferenceCounted(false) }
                try {
                    while (isActive) {
                        lock.acquire(THEATER_WAKE_TIMEOUT_MS)
                        delay(THEATER_WAKE_RENEW_MS)
                    }
                } finally {
                    if (lock.isHeld) lock.release()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: RuntimeException) {
                InfinityLogger.log("[GenerationForeground] 剧场唤醒锁不可用：${error.javaClass.simpleName}")
            }
        }
    }

    /** 每个 token 都会刷新快照；按 [GenerationNotificationThrottle] 合并纯进度变化，等待结束后补发最新状态。 */
    private fun scheduleNotification(work: ForegroundWorkState) {
        latestWork = work
        val key = work.notificationKey()
        val wait = notificationThrottle.delayFor(key, SystemClock.elapsedRealtime())
        if (wait == 0L) {
            pendingNotification?.cancel()
            pendingNotification = null
            sendNotification(work)
            return
        }
        if (pendingNotification?.isActive == true) return
        pendingNotification = serviceScope.launch {
            delay(wait)
            pendingNotification = null
            latestWork?.takeUnless { it.isEmpty }?.let(::sendNotification)
        }
    }

    private fun sendNotification(work: ForegroundWorkState) {
        notificationThrottle.markSent(work.notificationKey(), SystemClock.elapsedRealtime())
        updateNotification(work.generations)
    }

    private fun handleStop(intent: Intent) {
        if (app.startupState.value != BackupStartupState.Ready) {
            stopUnconditionally()
            return
        }
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)?.takeIf(String::isNotBlank)
        if (intent.getBooleanExtra(EXTRA_STOP_ALL, false)) {
            val snapshots = coordinator?.sessions?.value.orEmpty().values.toList()
            coordinator?.cancelAll(CancellationReason.USER)
            if (trackedTheater != null) return
            if (snapshots.isEmpty() && !trackedSubagents) stopTracking(null)
            return
        }
        if (trackedTheater != null && trackedTaskId == null) {
            if (taskId != null && coordinator?.sessions?.value?.values?.any { it.taskId == taskId } == true) {
                coordinator?.cancel(taskId, CancellationReason.USER)
            }
            return
        }
        if (taskId == null) {
            if (trackedTaskId == null && !trackedSubagents) stopSelfResult(latestStartId)
            return
        }
        if (trackedTaskId == null) {
            if (!trackedSubagents) stopSelfResult(latestStartId)
            return
        }
        if (coordinator?.sessions?.value?.values?.none { it.taskId == taskId } != false) return
        coordinator?.cancel(taskId, CancellationReason.USER)
    }

    private fun promoteForCommand(subagents: Boolean = false, theater: Boolean = false): Boolean = try {
        ensureStartingChannel()
        ServiceCompat.startForeground(
            this,
            GenerationNotificationFactory.NOTIFICATION_ID,
            startingNotification(subagents, theater),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        true
    } catch (_: RuntimeException) {
        stopUnconditionally()
        false
    }

    private fun ensureStartingChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(GenerationNotificationFactory.CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                GenerationNotificationFactory.CHANNEL_ID,
                getString(R.string.generation_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.generation_notification_channel_description)
                setShowBadge(false)
            },
        )
    }

    private fun startingNotification(subagents: Boolean, theater: Boolean): Notification =
        NotificationCompat.Builder(this, GenerationNotificationFactory.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(when {
                theater -> R.string.generation_notification_theater_title
                subagents -> R.string.bg_subagent_notification_title
                else -> R.string.generation_notification_title
            }))
            .setContentText(getString(if (subagents) R.string.bg_subagent_notification_starting else R.string.generation_notification_preparing))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    private fun startImmediately(snapshot: GenerationTaskSnapshot): Boolean = try {
        ServiceCompat.startForeground(
            this,
            GenerationNotificationFactory.NOTIFICATION_ID,
            notificationFactory.create(snapshot),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        true
    } catch (_: RuntimeException) {
        handlePromotionFailure(snapshot.taskId)
        false
    }

    private fun updateNotification(snapshots: List<GenerationTaskSnapshot>) {
        val taskId = trackedTaskId
        val theater = trackedTheater
        if (taskId == null && !trackedSubagents && theater == null) return
        val notification = try {
            val primary = when {
                subagentCount > 0 -> subagentNotification(snapshots)
                snapshots.isNotEmpty() -> notificationFactory.create(snapshots)
                else -> null
            }
            if (theater == null) checkNotNull(primary) else theaterNotification(theater, primary)
        } catch (_: RuntimeException) {
            if (taskId != null) handlePromotionFailure(taskId) else stopUnconditionally()
            return
        }
        try {
            getSystemService(NotificationManager::class.java).notify(
                GenerationNotificationFactory.NOTIFICATION_ID,
                notification,
            )
        } catch (_: SecurityException) {
            // Android 13+ 拒绝通知权限不影响已启动的前台生成任务。
        } catch (_: RuntimeException) {
            if (taskId != null) handlePromotionFailure(taskId) else stopUnconditionally()
        }
    }

    private fun theaterNotification(work: TheaterForegroundWork, primary: Notification?): Notification {
        val stop = Intent(this, GenerationForegroundService::class.java).apply {
            action = ACTION_STOP_THEATER
            data = Uri.Builder().scheme("infinity").authority("theater-run").appendPath(work.runId).build()
            putExtra(EXTRA_THEATER_RUN_ID, work.runId)
        }
        val builder = if (primary != null) NotificationCompat.Builder(this, primary) else {
            val open = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            NotificationCompat.Builder(this, GenerationNotificationFactory.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.generation_notification_theater_title))
                .setContentText(work.roomTitle)
                .setContentIntent(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE))
                .setProgress(0, 0, true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        }
        return builder.addAction(
            0, getString(if (primary == null) R.string.generation_notification_stop else R.string.generation_notification_stop_theater),
            PendingIntent.getService(this, 0, stop, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT),
        ).build()
    }

    private fun subagentNotification(snapshots: List<GenerationTaskSnapshot>): Notification {
        val generationCount = snapshots.size
        val content = if (generationCount > 0) {
            getString(R.string.bg_subagent_notification_with_generations, subagentCount, generationCount)
        } else {
            resources.getQuantityString(R.plurals.bg_subagent_notification_running, subagentCount, subagentCount)
        }
        val openIntent = snapshots.lastOrNull()?.let(notificationFactory::openIntent)
            ?: Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        val open = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, GenerationNotificationFactory.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.bg_subagent_notification_title))
            .setContentText(content)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply {
                if (generationCount > 0) addAction(
                    0, getString(R.string.bg_subagent_notification_stop_generations),
                    PendingIntent.getService(
                        this@GenerationForegroundService, 0, notificationFactory.stopAllIntent(),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT,
                    ),
                )
            }
            .build()
    }

    private fun handlePromotionFailure(taskId: String) {
        if (trackedTaskId != taskId) return
        val affected = coordinator?.sessions?.value?.values.orEmpty()
            .filter { it.runtimePolicy == GenerationRuntimePolicy.BACKGROUND_ALLOWED }
        affected.forEach { snapshot ->
            failureReporter?.reportFailure(snapshot.taskId, ForegroundServiceFailureOutcome.GENERATION_STOPPED)
        }
        coordinator?.cancelForPolicy(GenerationRuntimePolicy.BACKGROUND_ALLOWED, CancellationReason.BACKGROUND_UNAVAILABLE)
        stopUnconditionally()
    }

    private fun stopTracking(expectedTaskId: String?) {
        if (expectedTaskId != null && trackedTaskId != expectedTaskId) return
        observerJob?.cancel()
        observerJob = null
        cancelPendingNotification()
        trackedTaskId = null
        trackedSubagents = false
        updateTheaterWork(null)
        subagentCount = 0
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelfResult(latestStartId)
    }

    private fun stopUnconditionally() {
        observerJob?.cancel()
        observerJob = null
        cancelPendingNotification()
        trackedTaskId = null
        trackedSubagents = false
        updateTheaterWork(null)
        subagentCount = 0
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cancelPendingNotification() {
        pendingNotification?.cancel()
        pendingNotification = null
        latestWork = null
        notificationThrottle.reset()
    }

    companion object {
        const val ACTION_TRACK = "com.promenar.infinity.generation.TRACK"
        const val ACTION_TRACK_SUBAGENTS = "com.promenar.infinity.generation.TRACK_SUBAGENTS"
        const val ACTION_TRACK_THEATER = "com.promenar.infinity.generation.TRACK_THEATER"
        const val ACTION_STOP_THEATER = "com.promenar.infinity.generation.STOP_THEATER"
        const val ACTION_STOP = "com.promenar.infinity.generation.STOP"
        private const val EXTRA_THEATER_RUN_ID = "theater_run_id"
        private const val THEATER_WAKE_TIMEOUT_MS = 10 * 60 * 1_000L
        private const val THEATER_WAKE_RENEW_MS = 9 * 60 * 1_000L
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_ASSISTANT_MESSAGE_ID = "assistant_message_id"
        const val EXTRA_STARTED_AT = "started_at"
        const val EXTRA_STOP_ALL = "stop_all"

        fun trackSubagentsIntent(context: Context) =
            Intent(context, GenerationForegroundService::class.java).apply { action = ACTION_TRACK_SUBAGENTS }

        fun trackTheaterIntent(context: Context) =
            Intent(context, GenerationForegroundService::class.java).apply { action = ACTION_TRACK_THEATER }

        fun trackIntent(context: Context, snapshot: GenerationTaskSnapshot) =
            Intent(context, GenerationForegroundService::class.java).apply {
                action = ACTION_TRACK
                putExtra(EXTRA_TASK_ID, snapshot.taskId)
                putExtra(EXTRA_SESSION_ID, snapshot.sessionId)
                putExtra(EXTRA_ASSISTANT_MESSAGE_ID, snapshot.assistantMessageId)
                putExtra(EXTRA_STARTED_AT, snapshot.startedAt)
            }
    }
}

internal data class ForegroundWorkState(
    val generations: List<GenerationTaskSnapshot>,
    val subagentCount: Int,
    val theater: TheaterForegroundWork? = null,
) {
    val isEmpty: Boolean get() = generations.isEmpty() && subagentCount == 0 && theater == null
}

internal data class TheaterForegroundWork(val runId: String, val roomTitle: String?)

internal fun theaterForegroundWork(live: StoryOrchestratorLiveState): TheaterForegroundWork? =
    live.activeRunId?.let { TheaterForegroundWork(it, live.activeRoomTitle) }

internal fun reduceForegroundWork(
    sessions: Map<String, GenerationTaskSnapshot>,
    activeRuns: List<SubagentRun>,
    theater: TheaterForegroundWork? = null,
): ForegroundWorkState {
    val generations = when (val decision = reduceGenerationForeground(sessions)) {
        is GenerationForegroundDecision.Update -> listOf(decision.snapshot)
        is GenerationForegroundDecision.UpdateMany -> decision.snapshots
        is GenerationForegroundDecision.Stop -> emptyList()
    }
    return ForegroundWorkState(generations, activeRuns.count { it.status.isActive }, theater)
}
