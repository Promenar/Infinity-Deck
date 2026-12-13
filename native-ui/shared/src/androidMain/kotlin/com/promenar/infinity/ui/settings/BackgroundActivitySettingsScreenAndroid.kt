package com.promenar.infinity.ui.settings

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.background.schedule.canScheduleExact
import com.promenar.infinity.background.schedule.exactAlarmPermissionIntent
import com.promenar.infinity.distribution.DistributionCapabilities
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private fun readAndroidBackgroundConditions(context: Context): BackgroundRunConditions {
    val appContext = context.applicationContext ?: context
    val powerManager = appContext.getSystemService(PowerManager::class.java)
    return BackgroundRunConditions(
        keepAliveAvailable = DistributionCapabilities.backgroundKeepAliveAvailable,
        exactAlarmAvailable = DistributionCapabilities.exactAlarmAvailable,
        exactAlarmGranted = canScheduleExact(appContext),
        batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) == true,
        notificationsAllowed = NotificationManagerCompat.from(appContext).areNotificationsEnabled(),
    )
}

/** Android NavGraph 入口薄壳：异步探测电池/精确闹钟/通知条件并委托跨端 [BackgroundActivitySettingsHost]。 */
@Composable
fun BackgroundActivitySettingsScreen(onBack: () -> Unit, onOpenSession: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val currentOnOpenSession by rememberUpdatedState(onOpenSession)
    var conditions by remember { mutableStateOf(BackgroundRunConditionsCache.initial()) }
    LifecycleResumeEffect(Unit) {
        // 仅在恢复前台时切到 IO 线程异步探测一次系统条件，消除组合期与恢复期双次同步 Binder IPC。
        val refreshJob = scope.launch {
            conditions = loadBackgroundRunConditions(reader = { readAndroidBackgroundConditions(app) })
        }
        onPauseOrDispose {
            refreshJob.cancel()
        }
    }
    val jobs by remember { app.backgroundJobController.observe(null) }.collectAsState(initial = emptyList())
    val schedules by remember { app.scheduledTaskController.observe(null) }.collectAsState(initial = emptyList())
    val titles by remember {
        app.database.sessionDao().observeAll().map { sessions -> sessions.associate { it.id to it.title } }
    }.collectAsState(initial = emptyMap())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val actions = remember(context, app, scope) {
        fun open(intent: Intent?) {
            intent ?: return
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        BackgroundActivitySettingsActions(
            onGrantExact = { open(exactAlarmPermissionIntent(context)) },
            onOpenBattery = { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            onOpenNotifications = {
                open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            },
            onStopJob = { id -> scope.launch { app.backgroundJobController.stop(id) } },
            onToggleSchedule = { id, enabled ->
                scope.launch { if (enabled) app.scheduledTaskController.resume(id) else app.scheduledTaskController.pause(id) }
            },
            onDeleteSchedule = { id -> scope.launch { app.scheduledTaskController.delete(id) } },
            onOpenSession = { sessionId -> currentOnOpenSession(sessionId) },
        )
    }
    BackgroundActivitySettingsHost(
        conditions = conditions,
        jobs = jobs,
        schedules = schedules,
        sessionTitles = titles,
        nowMillis = now,
        actions = actions,
        onBack = onBack,
    )
}
