package com.promenar.infinity.ui.settings

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.background.schedule.canScheduleExact
import com.promenar.infinity.background.schedule.exactAlarmPermissionIntent
import com.promenar.infinity.data.jobs.MAX_GLOBAL_RUNNING
import com.promenar.infinity.data.jobs.MAX_SESSION_RUNNING
import com.promenar.infinity.data.schedule.MAX_GLOBAL_SCHEDULES
import com.promenar.infinity.data.schedule.MAX_SESSION_SCHEDULES
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.ui.chat.components.BackgroundJobRow
import com.promenar.infinity.ui.chat.components.ScheduledTaskRow
import com.promenar.infinity.ui.common.ChannelLimitChip
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.theme.InfinitySpacing
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 影响后台任务与定时任务能否按时运行的条件；渠道能力来自构建配置，其余在页面恢复时异步读取。 */
internal data class BackgroundRunConditions(
    val keepAliveAvailable: Boolean,
    val exactAlarmAvailable: Boolean,
    val exactAlarmGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val notificationsAllowed: Boolean,
)

/**
 * 进程级缓存最近一次后台运行条件探测结果，避免打开页面首帧在主线程同步触发系统 Binder IPC。
 * 渠道能力始终取自编译期常量，不受缓存旧值影响。
 */
internal object BackgroundRunConditionsCache {
    @Volatile
    private var cached: BackgroundRunConditions? = null

    fun initial(): BackgroundRunConditions = cached?.copy(
        keepAliveAvailable = DistributionCapabilities.backgroundKeepAliveAvailable,
        exactAlarmAvailable = DistributionCapabilities.exactAlarmAvailable,
    ) ?: BackgroundRunConditions(
        keepAliveAvailable = DistributionCapabilities.backgroundKeepAliveAvailable,
        exactAlarmAvailable = DistributionCapabilities.exactAlarmAvailable,
        exactAlarmGranted = false,
        batteryUnrestricted = false,
        notificationsAllowed = false,
    )

    fun update(latest: BackgroundRunConditions) {
        cached = latest
    }

    @VisibleForTesting
    internal fun resetForTesting() {
        cached = null
    }
}

internal suspend fun loadBackgroundRunConditions(
    reader: () -> BackgroundRunConditions,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): BackgroundRunConditions = withContext(dispatcher) {
    val latest = reader()
    BackgroundRunConditionsCache.update(latest)
    latest
}

private fun readConditions(context: Context): BackgroundRunConditions {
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

@Immutable
internal class BackgroundActivitySettingsActions(
    val onGrantExact: () -> Unit = {},
    val onOpenBattery: () -> Unit = {},
    val onOpenNotifications: () -> Unit = {},
    val onStopJob: (String) -> Unit = {},
    val onToggleSchedule: (String, Boolean) -> Unit = { _, _ -> },
    val onDeleteSchedule: (String) -> Unit = {},
    val onOpenSession: (String) -> Unit = {},
)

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
            conditions = loadBackgroundRunConditions(reader = { readConditions(app) })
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
    val layoutDirection = LocalLayoutDirection.current
    InfinitySettingsPageLayout(
        title = stringResource(R.string.settings_background_title),
        onBack = onBack,
        topContentPadding = 0.dp,
    ) { padding ->
        BackgroundActivitySettingsContent(
            conditions = conditions,
            jobs = jobs,
            schedules = schedules,
            sessionTitles = titles,
            nowMillis = now,
            actions = actions,
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection),
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateEndPadding(layoutDirection),
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
        )
    }
}

private val GroupCardRadius = 20.dp
private val GroupCardShapeAll = RoundedCornerShape(GroupCardRadius)
private val GroupCardShapeTop = RoundedCornerShape(topStart = GroupCardRadius, topEnd = GroupCardRadius)
private val GroupCardShapeBottom = RoundedCornerShape(bottomStart = GroupCardRadius, bottomEnd = GroupCardRadius)
private val GroupCardShapeMiddle = RoundedCornerShape(0.dp)

internal fun lazyGroupCardShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> GroupCardShapeAll
    index == 0 -> GroupCardShapeTop
    index == count - 1 -> GroupCardShapeBottom
    else -> GroupCardShapeMiddle
}

/** 运行条件在上，跨会话的后台任务与定时任务在下；渠道差异只用行尾限制标签表达。 */
@Composable
internal fun BackgroundActivitySettingsContent(
    conditions: BackgroundRunConditions,
    jobs: List<BackgroundJob>,
    schedules: List<ScheduledTask>,
    sessionTitles: Map<String, String>,
    nowMillis: Long,
    actions: BackgroundActivitySettingsActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = 16.dp),
) {
    var deleting by remember { mutableStateOf<ScheduledTask?>(null) }
    val untitled = stringResource(R.string.settings_background_untitled_session)
    // 列表各项等高：按全部任务算出是否有运行中任务、运行中传输。
    val listHasRunning = remember(jobs) { jobs.any { !it.state.isTerminal } }
    val listHasTransfer = remember(jobs) { jobs.any { !it.state.isTerminal && it.transfer != null } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(BACKGROUND_SETTINGS_TAG),
        contentPadding = contentPadding,
    ) {
        item(key = "conditions", contentType = "conditions") {
            InfinitySettingsSection(stringResource(R.string.settings_background_conditions)) {
                // 锁定双行 64dp 等高：Play 与 Sideload 渠道四项高度严格一致。
                ProvideUniformRowHeight(twoLine = true) {
                    // 渠道能力不可更改，只读展示；Play 版用行尾限制标签说明差异，不再在副标题重复展开。
                    InfinitySettingsRowLayout(
                        icon = Icons.Rounded.WorkHistory,
                        title = stringResource(R.string.settings_background_keep_alive),
                        subtitle = if (conditions.keepAliveAvailable) {
                            stringResource(R.string.settings_background_keep_alive_on)
                        } else {
                            null
                        },
                        trailingContent = if (conditions.keepAliveAvailable) null else {
                            {
                                ChannelLimitChip(
                                    label = stringResource(R.string.agent_jobs_limit_label),
                                    title = stringResource(R.string.agent_jobs_limit_title),
                                    body = null,
                                    icon = Icons.Rounded.Visibility,
                                )
                            }
                        },
                    )
                    if (conditions.exactAlarmAvailable) {
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Alarm,
                            title = stringResource(R.string.settings_background_exact),
                            subtitle = stringResource(
                                if (conditions.exactAlarmGranted) R.string.settings_background_exact_granted else R.string.settings_background_exact_denied,
                            ),
                            onClick = actions.onGrantExact,
                            showChevron = true,
                        )
                    } else {
                        InfinitySettingsRowLayout(
                            icon = Icons.Rounded.Alarm,
                            title = stringResource(R.string.settings_background_exact),
                            subtitle = null,
                            trailingContent = {
                                ChannelLimitChip(
                                    label = stringResource(R.string.agent_schedules_limit_label),
                                    title = stringResource(R.string.agent_schedules_limit_title),
                                    body = stringResource(R.string.agent_schedules_limit_body),
                                    icon = Icons.Rounded.Schedule,
                                )
                            },
                        )
                    }
                    InfinitySettingsItem(
                        icon = Icons.Rounded.BatterySaver,
                        title = stringResource(R.string.settings_background_battery),
                        subtitle = stringResource(
                            if (conditions.batteryUnrestricted) R.string.settings_background_battery_unrestricted else R.string.settings_background_battery_restricted,
                        ),
                        onClick = actions.onOpenBattery,
                        showChevron = true,
                    )
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.settings_background_notifications),
                        subtitle = stringResource(
                            if (conditions.notificationsAllowed) R.string.settings_background_notifications_on else R.string.settings_background_notifications_off,
                        ),
                        onClick = actions.onOpenNotifications,
                        showChevron = true,
                    )
                }
            }
        }

        item(key = "jobs_header", contentType = "section_header") {
            LazySettingsSectionHeader(stringResource(R.string.agent_jobs_title))
        }
        if (jobs.isEmpty()) {
            item(key = "jobs_empty", contentType = "empty_row") {
                LazyGroupCardItem(index = 0, count = 1) {
                    EmptyRow(stringResource(R.string.settings_background_jobs_empty))
                }
            }
        } else {
            itemsIndexed(
                items = jobs,
                key = { _, job -> "job:${job.id}" },
                contentType = { _, _ -> "job" },
            ) { index, job ->
                LazyGroupCardItem(index = index, count = jobs.size) {
                    BackgroundJobRow(
                        job = job,
                        nowMillis = nowMillis,
                        expanded = false,
                        onToggle = { actions.onOpenSession(job.sessionId) },
                        onStop = { actions.onStopJob(job.id) },
                        onOpenLog = null,
                        liveOutput = {},
                        sessionTitle = sessionTitles[job.sessionId]?.takeIf(String::isNotBlank) ?: untitled,
                        listHasRunning = listHasRunning,
                        listHasTransfer = listHasTransfer,
                    )
                }
            }
        }
        item(key = "jobs_footer", contentType = "section_footer") {
            LazySettingsSectionFooter(
                text = stringResource(R.string.settings_background_jobs_footer, MAX_SESSION_RUNNING, MAX_GLOBAL_RUNNING),
            )
        }

        item(key = "schedules_header", contentType = "section_header") {
            LazySettingsSectionHeader(stringResource(R.string.agent_schedules_title))
        }
        if (schedules.isEmpty()) {
            item(key = "schedules_empty", contentType = "empty_row") {
                LazyGroupCardItem(index = 0, count = 1) {
                    EmptyRow(stringResource(R.string.settings_background_schedules_empty))
                }
            }
        } else {
            // 精确闹钟授权由本页上方的“精确闹钟”设置项提供，任务行保持等高。
            itemsIndexed(
                items = schedules,
                key = { _, task -> "schedule:${task.id}" },
                contentType = { _, _ -> "schedule" },
            ) { index, task ->
                LazyGroupCardItem(index = index, count = schedules.size) {
                    ScheduledTaskRow(
                        task = task,
                        nowMillis = nowMillis,
                        onToggle = { actions.onToggleSchedule(task.id, it) },
                        onDelete = { deleting = task },
                        sessionTitle = sessionTitles[task.sessionId]?.takeIf(String::isNotBlank) ?: untitled,
                    )
                }
            }
        }
        item(key = "schedules_footer", contentType = "section_footer") {
            LazySettingsSectionFooter(
                text = stringResource(R.string.settings_background_schedules_footer, MAX_SESSION_SCHEDULES, MAX_GLOBAL_SCHEDULES),
            )
        }
    }
    deleting?.let { task ->
        InfinityConfirmDialog(
            onDismissRequest = { deleting = null },
            title = stringResource(R.string.agent_schedules_delete_title),
            message = stringResource(R.string.agent_schedules_delete_body, task.name),
            confirmText = stringResource(R.string.agent_schedules_delete_confirm),
            cancelText = stringResource(android.R.string.cancel),
            onConfirm = { deleting = null; actions.onDeleteSchedule(task.id) },
            onCancel = { deleting = null },
            isDestructive = true,
        )
    }
}

@Composable
private fun LazySettingsSectionHeader(title: String) {
    SettingsSectionHeader(
        title = title,
        titleStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(
            start = InfinitySpacing.RowHorizontal,
            end = InfinitySpacing.RowHorizontal,
            bottom = InfinitySpacing.SectionHeaderBottom,
        ),
    )
}

@Composable
private fun LazySettingsSectionFooter(text: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.SectionGap)) {
        InfinityTypographicFootnote(
            text = text,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun LazyGroupCardItem(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    val chrome = LocalFrostedChromeMaterial.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = lazyGroupCardShape(index, count),
        color = chrome?.innerCard ?: MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ProvideGroupedPress(content = content)
    }
}

@Composable
private fun EmptyRow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = InfinitySpacing.RowHorizontal, vertical = InfinitySpacing.Medium),
    )
}

internal const val BACKGROUND_SETTINGS_TAG = "background_activity_settings"
