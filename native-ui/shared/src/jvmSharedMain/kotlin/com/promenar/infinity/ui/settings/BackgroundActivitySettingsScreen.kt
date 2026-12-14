package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.jobs.MAX_GLOBAL_RUNNING
import com.promenar.infinity.data.jobs.MAX_SESSION_RUNNING
import com.promenar.infinity.data.schedule.MAX_GLOBAL_SCHEDULES
import com.promenar.infinity.data.schedule.MAX_SESSION_SCHEDULES
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobController
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.jobs.SftpTransfer
import com.promenar.infinity.domain.jobs.SftpTransferDirection
import com.promenar.infinity.domain.jobs.SftpTransferFailure
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.domain.schedule.ScheduledTaskController
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.formatPlatformShortFileSize
import com.promenar.infinity.ui.chat.components.progressFraction
import com.promenar.infinity.ui.chat.components.remainingMillis
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_duration_hm
import com.promenar.infinity.resources.agent_duration_ms
import com.promenar.infinity.resources.agent_duration_s
import com.promenar.infinity.resources.agent_jobs_limit_label
import com.promenar.infinity.resources.agent_jobs_limit_title
import com.promenar.infinity.resources.agent_jobs_runner_python
import com.promenar.infinity.resources.agent_jobs_runner_shell
import com.promenar.infinity.resources.agent_jobs_runner_termux
import com.promenar.infinity.resources.agent_jobs_state_exited
import com.promenar.infinity.resources.agent_jobs_state_failed
import com.promenar.infinity.resources.agent_jobs_state_interrupted
import com.promenar.infinity.resources.agent_jobs_state_running
import com.promenar.infinity.resources.agent_jobs_state_stopped
import com.promenar.infinity.resources.agent_jobs_state_timed_out
import com.promenar.infinity.resources.agent_jobs_stop
import com.promenar.infinity.resources.agent_jobs_title
import com.promenar.infinity.resources.agent_schedules_delete_body
import com.promenar.infinity.resources.agent_schedules_delete_confirm
import com.promenar.infinity.resources.agent_schedules_delete_title
import com.promenar.infinity.resources.agent_schedules_due
import com.promenar.infinity.resources.agent_schedules_enabled
import com.promenar.infinity.resources.agent_schedules_every_days
import com.promenar.infinity.resources.agent_schedules_every_hours
import com.promenar.infinity.resources.agent_schedules_every_minutes
import com.promenar.infinity.resources.agent_schedules_exact
import com.promenar.infinity.resources.agent_schedules_last_completed
import com.promenar.infinity.resources.agent_schedules_last_failed
import com.promenar.infinity.resources.agent_schedules_last_needs_user
import com.promenar.infinity.resources.agent_schedules_last_skipped
import com.promenar.infinity.resources.agent_schedules_last_skipped_busy
import com.promenar.infinity.resources.agent_schedules_limit_body
import com.promenar.infinity.resources.agent_schedules_limit_label
import com.promenar.infinity.resources.agent_schedules_limit_title
import com.promenar.infinity.resources.agent_schedules_next
import com.promenar.infinity.resources.agent_schedules_paused
import com.promenar.infinity.resources.agent_schedules_runs_of
import com.promenar.infinity.resources.agent_schedules_title
import com.promenar.infinity.resources.agent_schedules_tomorrow
import com.promenar.infinity.resources.agent_schedules_trigger_cron
import com.promenar.infinity.resources.agent_schedules_trigger_once
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.linux_runner_name
import com.promenar.infinity.resources.settings_background_battery
import com.promenar.infinity.resources.settings_background_battery_restricted
import com.promenar.infinity.resources.settings_background_battery_unrestricted
import com.promenar.infinity.resources.settings_background_conditions
import com.promenar.infinity.resources.settings_background_exact
import com.promenar.infinity.resources.settings_background_exact_denied
import com.promenar.infinity.resources.settings_background_exact_granted
import com.promenar.infinity.resources.settings_background_jobs_empty
import com.promenar.infinity.resources.settings_background_jobs_footer
import com.promenar.infinity.resources.settings_background_keep_alive
import com.promenar.infinity.resources.settings_background_keep_alive_on
import com.promenar.infinity.resources.settings_background_notifications
import com.promenar.infinity.resources.settings_background_notifications_off
import com.promenar.infinity.resources.settings_background_notifications_on
import com.promenar.infinity.resources.settings_background_schedules_empty
import com.promenar.infinity.resources.settings_background_schedules_footer
import com.promenar.infinity.resources.settings_background_title
import com.promenar.infinity.resources.settings_background_untitled_session
import com.promenar.infinity.resources.sftp_transfer_bytes_of
import com.promenar.infinity.resources.sftp_transfer_download
import com.promenar.infinity.resources.sftp_transfer_failure_checksum
import com.promenar.infinity.resources.sftp_transfer_failure_conflict
import com.promenar.infinity.resources.sftp_transfer_failure_network
import com.promenar.infinity.resources.sftp_transfer_failure_no_space
import com.promenar.infinity.resources.sftp_transfer_failure_other
import com.promenar.infinity.resources.sftp_transfer_failure_stopped
import com.promenar.infinity.resources.sftp_transfer_failure_time_limit
import com.promenar.infinity.resources.sftp_transfer_remaining
import com.promenar.infinity.resources.sftp_transfer_scope_linux
import com.promenar.infinity.resources.sftp_transfer_scope_workspace
import com.promenar.infinity.resources.sftp_transfer_speed
import com.promenar.infinity.resources.sftp_transfer_upload
import com.promenar.infinity.resources.sftp_transfer_verified
import com.promenar.infinity.resources.ssh_remote_runner
import com.promenar.infinity.ui.chat.components.CompactDuration
import com.promenar.infinity.ui.chat.components.FireDay
import com.promenar.infinity.ui.chat.components.fireTimeLabel
import com.promenar.infinity.ui.chat.components.IntervalUnit
import com.promenar.infinity.ui.chat.components.compactDuration
import com.promenar.infinity.ui.chat.components.fireDay
import com.promenar.infinity.ui.chat.components.intervalUnit
import com.promenar.infinity.ui.common.ChannelLimitChip
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinityTypographicFootnote
import com.promenar.infinity.ui.common.LocalFrostedChromeMaterial
import com.promenar.infinity.ui.common.ProvideGroupedPress
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.rememberLastNonNull
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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

/** 跨平台后台活动与定时任务设置入口：直连 [BackgroundJobController] 与 [ScheduledTaskController]。 */
@Composable
fun BackgroundActivitySettingsScreen(
    backgroundJobController: BackgroundJobController,
    scheduledTaskController: ScheduledTaskController,
    sessionTitles: Flow<Map<String, String>>,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    desktopKeepAliveSlot: (@Composable () -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val currentOnOpenSession by rememberUpdatedState(onOpenSession)
    val jobs by remember(backgroundJobController) { backgroundJobController.observe(null) }.collectAsState(initial = emptyList())
    val schedules by remember(scheduledTaskController) { scheduledTaskController.observe(null) }.collectAsState(initial = emptyList())
    val titles by remember(sessionTitles) { sessionTitles }.collectAsState(initial = emptyMap())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val actions = remember(backgroundJobController, scheduledTaskController, scope) {
        BackgroundActivitySettingsActions(
            onStopJob = { id -> scope.launch { backgroundJobController.stop(id) } },
            onToggleSchedule = { id, enabled ->
                scope.launch { if (enabled) scheduledTaskController.resume(id) else scheduledTaskController.pause(id) }
            },
            onDeleteSchedule = { id -> scope.launch { scheduledTaskController.delete(id) } },
            onOpenSession = { sessionId -> currentOnOpenSession(sessionId) },
        )
    }
    BackgroundActivitySettingsHost(
        conditions = BackgroundRunConditionsCache.initial(),
        jobs = jobs,
        schedules = schedules,
        sessionTitles = titles,
        nowMillis = now,
        actions = actions,
        onBack = onBack,
        desktopKeepAliveSlot = desktopKeepAliveSlot,
    )
}

@Composable
internal fun BackgroundActivitySettingsHost(
    conditions: BackgroundRunConditions,
    jobs: List<BackgroundJob>,
    schedules: List<ScheduledTask>,
    sessionTitles: Map<String, String>,
    nowMillis: Long,
    actions: BackgroundActivitySettingsActions,
    onBack: () -> Unit,
    desktopKeepAliveSlot: (@Composable () -> Unit)? = null,
) {
    val layoutDirection = LocalLayoutDirection.current
    InfinitySettingsPageLayout(
        title = stringResource(Res.string.settings_background_title),
        onBack = onBack,
        topContentPadding = 0.dp,
    ) { padding ->
        BackgroundActivitySettingsContent(
            conditions = conditions,
            jobs = jobs,
            schedules = schedules,
            sessionTitles = sessionTitles,
            nowMillis = nowMillis,
            actions = actions,
            desktopKeepAliveSlot = desktopKeepAliveSlot,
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

/** 运行条件在上（经平台前台服务能力门控），跨会话的后台任务与定时任务在下；渠道差异只用行尾限制标签表达。 */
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
    desktopKeepAliveSlot: (@Composable () -> Unit)? = null,
) {
    val supportsAndroidForegroundService = LocalPlatformCapabilities.current.supportsAndroidForegroundService
    var deleting by remember { mutableStateOf<ScheduledTask?>(null) }
    val untitled = stringResource(Res.string.settings_background_untitled_session)
    // 列表各项等高：按全部任务算出是否有运行中任务、运行中传输。
    val listHasRunning = remember(jobs) { jobs.any { !it.state.isTerminal } }
    val listHasTransfer = remember(jobs) { jobs.any { !it.state.isTerminal && it.transfer != null } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(BACKGROUND_SETTINGS_TAG),
        contentPadding = contentPadding,
    ) {
        if (desktopKeepAliveSlot != null) {
            item(key = "desktop_keep_alive", contentType = "desktop_keep_alive") {
                desktopKeepAliveSlot()
            }
        }
        if (supportsAndroidForegroundService) {
            item(key = "conditions", contentType = "conditions") {
                InfinitySettingsSection(stringResource(Res.string.settings_background_conditions)) {
                    // 锁定双行 64dp 等高：Play 与 Sideload 渠道四项高度严格一致。
                    ProvideUniformRowHeight(twoLine = true) {
                        // 渠道能力不可更改，只读展示；Play 版用行尾限制标签说明差异，不再在副标题重复展开。
                        InfinitySettingsRowLayout(
                            icon = Icons.Rounded.WorkHistory,
                            title = stringResource(Res.string.settings_background_keep_alive),
                            subtitle = if (conditions.keepAliveAvailable) {
                                stringResource(Res.string.settings_background_keep_alive_on)
                            } else {
                                null
                            },
                            trailingContent = if (conditions.keepAliveAvailable) null else {
                                {
                                    ChannelLimitChip(
                                        label = stringResource(Res.string.agent_jobs_limit_label),
                                        title = stringResource(Res.string.agent_jobs_limit_title),
                                        body = null,
                                        icon = Icons.Rounded.Visibility,
                                    )
                                }
                            },
                        )
                        if (conditions.exactAlarmAvailable) {
                            InfinitySettingsItem(
                                icon = Icons.Rounded.Alarm,
                                title = stringResource(Res.string.settings_background_exact),
                                subtitle = stringResource(
                                    if (conditions.exactAlarmGranted) Res.string.settings_background_exact_granted
                                    else Res.string.settings_background_exact_denied,
                                ),
                                onClick = actions.onGrantExact,
                                showChevron = true,
                            )
                        } else {
                            InfinitySettingsRowLayout(
                                icon = Icons.Rounded.Alarm,
                                title = stringResource(Res.string.settings_background_exact),
                                subtitle = null,
                                trailingContent = {
                                    ChannelLimitChip(
                                        label = stringResource(Res.string.agent_schedules_limit_label),
                                        title = stringResource(Res.string.agent_schedules_limit_title),
                                        body = stringResource(Res.string.agent_schedules_limit_body),
                                        icon = Icons.Rounded.Schedule,
                                    )
                                },
                            )
                        }
                        InfinitySettingsItem(
                            icon = Icons.Rounded.BatterySaver,
                            title = stringResource(Res.string.settings_background_battery),
                            subtitle = stringResource(
                                if (conditions.batteryUnrestricted) Res.string.settings_background_battery_unrestricted
                                else Res.string.settings_background_battery_restricted,
                            ),
                            onClick = actions.onOpenBattery,
                            showChevron = true,
                        )
                        InfinitySettingsItem(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(Res.string.settings_background_notifications),
                            subtitle = stringResource(
                                if (conditions.notificationsAllowed) Res.string.settings_background_notifications_on
                                else Res.string.settings_background_notifications_off,
                            ),
                            onClick = actions.onOpenNotifications,
                            showChevron = true,
                        )
                    }
                }
            }
        }

        item(key = "jobs_header", contentType = "section_header") {
            LazySettingsSectionHeader(stringResource(Res.string.agent_jobs_title))
        }
        if (jobs.isEmpty()) {
            item(key = "jobs_empty", contentType = "empty_row") {
                LazyGroupCardItem(index = 0, count = 1) {
                    EmptyRow(stringResource(Res.string.settings_background_jobs_empty))
                }
            }
        } else {
            itemsIndexed(
                items = jobs,
                key = { _, job -> "job:${job.id}" },
                contentType = { _, _ -> "job" },
            ) { index, job ->
                LazyGroupCardItem(index = index, count = jobs.size) {
                    BackgroundSettingsJobRow(
                        job = job,
                        nowMillis = nowMillis,
                        onOpen = { actions.onOpenSession(job.sessionId) },
                        onStop = { actions.onStopJob(job.id) },
                        sessionTitle = sessionTitles[job.sessionId]?.takeIf(String::isNotBlank) ?: untitled,
                        listHasRunning = listHasRunning,
                        listHasTransfer = listHasTransfer,
                    )
                }
            }
        }
        item(key = "jobs_footer", contentType = "section_footer") {
            LazySettingsSectionFooter(
                text = stringResource(Res.string.settings_background_jobs_footer, MAX_SESSION_RUNNING, MAX_GLOBAL_RUNNING),
            )
        }

        item(key = "schedules_header", contentType = "section_header") {
            LazySettingsSectionHeader(stringResource(Res.string.agent_schedules_title))
        }
        if (schedules.isEmpty()) {
            item(key = "schedules_empty", contentType = "empty_row") {
                LazyGroupCardItem(index = 0, count = 1) {
                    EmptyRow(stringResource(Res.string.settings_background_schedules_empty))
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
                    BackgroundSettingsScheduledTaskRow(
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
                text = stringResource(Res.string.settings_background_schedules_footer, MAX_SESSION_SCHEDULES, MAX_GLOBAL_SCHEDULES),
            )
        }
    }
    val deletingTask = deleting
    if (deletingTask != null) {
        InfinityConfirmDialog(
            onDismissRequest = { deleting = null },
            title = stringResource(Res.string.agent_schedules_delete_title),
            message = stringResource(Res.string.agent_schedules_delete_body, deletingTask.name),
            confirmText = stringResource(Res.string.agent_schedules_delete_confirm),
            cancelText = stringResource(Res.string.common_btn_cancel),
            onConfirm = { deleting = null; actions.onDeleteSchedule(deletingTask.id) },
            onCancel = { deleting = null },
            isDestructive = true,
        )
    }
}

@Composable
private fun BackgroundSettingsJobRow(
    job: BackgroundJob,
    nowMillis: Long,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    sessionTitle: String?,
    listHasRunning: Boolean,
    listHasTransfer: Boolean,
) {
    val running = !job.state.isTerminal
    val headerMinHeight = backgroundSettingsJobHeaderMinHeight(
        running = running || listHasRunning,
        transfer = (running && job.transfer != null) || listHasTransfer,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
            .testTag(UiTags.backgroundJob(job.id)),
    ) {
        Row(Modifier.heightIn(min = headerMinHeight), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (running) InfinityCircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else BackgroundSettingsJobStateIcon(job, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(InfinitySpacing.Medium))
            Column(Modifier.weight(1f)) {
                val title = job.title?.takeIf(String::isNotBlank)
                Text(
                    text = title ?: job.summary,
                    style = if (title != null) InfinityTypography.bodyMedium else InfinityTypography.bodyMedium.copy(fontFamily = InfinityMonospace),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (backgroundSettingsJobMetaSegments(job, nowMillis) + listOfNotNull(sessionTitle)).joinToString(" · "), // wrap-check: allow 单行显示
                    style = InfinityTypography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val heldTransfer = rememberLastNonNull(job.transfer?.takeIf { running }, key = "job-transfer-${job.id}")
                AnimatedVisibility(
                    visible = running && job.transfer != null && heldTransfer != null,
                    enter = InfinityMotion.expandIn,
                    exit = InfinityMotion.shrinkOut,
                ) {
                    if (heldTransfer != null) {
                        BackgroundSettingsTransferProgress(
                            transfer = heldTransfer,
                            modifier = Modifier.padding(top = InfinitySpacing.XSmall),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = running,
                enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
                exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
            ) {
                InfinityIconButton(
                    onClick = onStop,
                    variant = InfinityIconButtonVariant.Surface,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.agent_jobs_stop),
                    modifier = Modifier.testTag(UiTags.backgroundJobStop(job.id)),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun BackgroundSettingsScheduledTaskRow(
    task: ScheduledTask,
    nowMillis: Long,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    sessionTitle: String?,
) {
    val stateText = stringResource(if (task.enabled) Res.string.agent_schedules_enabled else Res.string.agent_schedules_paused)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = backgroundSettingsScheduleRowMinHeight())
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
            .testTag(UiTags.scheduledTask(task.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(task.name, style = InfinityTypography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = listOfNotNull(backgroundSettingsTriggerText(task.trigger), sessionTitle).joinToString(" · "), // wrap-check: allow 单行省略
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = backgroundSettingsScheduleStatus(task, nowMillis),
                    style = InfinityTypography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (task.exactEffective) {
                    BackgroundSettingsSmallTag(
                        text = stringResource(Res.string.agent_schedules_exact),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    )
                }
            }
        }
        Switch(
            checked = task.enabled,
            onCheckedChange = onToggle,
            modifier = Modifier
                .semantics { stateDescription = stateText }
                .testTag(UiTags.scheduledTaskToggle(task.id)),
        )
        InfinityIconButton(
            onClick = onDelete,
            variant = InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Standard,
            contentDescription = stringResource(Res.string.agent_schedules_delete_title),
            modifier = Modifier.testTag(UiTags.scheduledTaskDelete(task.id)),
        ) {
            Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun backgroundSettingsJobHeaderMinHeight(running: Boolean, transfer: Boolean): Dp = with(LocalDensity.current) {
    var height = InfinityTypography.bodyMedium.lineHeight.toDp() + InfinityTypography.labelSmall.lineHeight.toDp()
    if (transfer) height += InfinitySpacing.XSmall * 3 + 4.dp + InfinityTypography.labelSmall.lineHeight.toDp()
    if (running) height = maxOf(height, InfinitySpacing.MinimumTouchTarget)
    height
}

@Composable
private fun backgroundSettingsScheduleRowMinHeight(): Dp = with(LocalDensity.current) {
    InfinitySpacing.Small * 2 + InfinityTypography.titleSmall.lineHeight.toDp() + 2.dp +
        InfinityTypography.labelMedium.lineHeight.toDp() + 2.dp + InfinityTypography.labelSmall.lineHeight.toDp() + 4.dp
}

@Composable
private fun BackgroundSettingsJobStateIcon(job: BackgroundJob, modifier: Modifier) {
    val ok = job.state == BackgroundJobState.EXITED && job.exitCode == 0
    val (icon, tint) = when {
        ok -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.primary
        job.state == BackgroundJobState.STOPPED || job.state == BackgroundJobState.INTERRUPTED ->
            Icons.Rounded.PauseCircle to MaterialTheme.colorScheme.onSurfaceVariant
        job.state == BackgroundJobState.TIMED_OUT -> Icons.Rounded.HourglassBottom to MaterialTheme.colorScheme.error
        job.state == BackgroundJobState.RUNNING -> Icons.Rounded.Terminal to MaterialTheme.colorScheme.onSurfaceVariant
        else -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier)
}

@Composable
private fun backgroundSettingsJobMetaSegments(job: BackgroundJob, nowMillis: Long): List<String> =
    listOfNotNull(backgroundSettingsJobRunnerName(job), job.remoteHost, backgroundSettingsJobStateText(job, nowMillis)) +
        backgroundSettingsTransferMetaSegments(job)

@Composable
private fun backgroundSettingsTransferMetaSegments(job: BackgroundJob): List<String> {
    val transfer = job.transfer ?: return emptyList()
    if (!job.state.isTerminal) return emptyList()
    val sizeBytes = transfer.totalBytes ?: transfer.transferredBytes
    val scopeLabel = backgroundSettingsSftpScopeLabel(transfer.localScope)
    val failure = transfer.failure
    val failureLabel = if (failure != null) backgroundSettingsSftpFailureLabel(failure) else null
    val sha = transfer.sha256?.takeIf { failure == null }
    val verifiedLabel = if (sha != null) stringResource(Res.string.sftp_transfer_verified, sha.take(12)) else null
    return listOfNotNull(
        backgroundSettingsSftpDirectionLabel(transfer.direction),
        scopeLabel,
        formatPlatformShortFileSize(sizeBytes),
        failureLabel,
        verifiedLabel,
    )
}

@Composable
private fun BackgroundSettingsTransferProgress(transfer: SftpTransfer, modifier: Modifier = Modifier) {
    val fraction = transfer.progressFraction()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
        if (fraction != null) InfinityLinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        else InfinityLinearProgressIndicator(Modifier.fillMaxWidth())
        val done = formatPlatformShortFileSize(transfer.transferredBytes)
        val total = transfer.totalBytes
        val bytesLabel = if (total != null) {
            stringResource(Res.string.sftp_transfer_bytes_of, done, formatPlatformShortFileSize(total))
        } else {
            done
        }
        val speed = transfer.bytesPerSecond?.takeIf { it > 0 }
        val speedLabel = if (speed != null) {
            stringResource(Res.string.sftp_transfer_speed, formatPlatformShortFileSize(speed))
        } else {
            null
        }
        val remaining = transfer.remainingMillis()
        val remainingLabel = if (remaining != null) {
            stringResource(Res.string.sftp_transfer_remaining, backgroundSettingsDurationText(compactDuration(remaining)))
        } else {
            null
        }
        InfinityMetaLine(
            listOfNotNull(
                backgroundSettingsSftpDirectionLabel(transfer.direction),
                bytesLabel,
                speedLabel,
                remainingLabel,
            ),
            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun backgroundSettingsSftpDirectionLabel(direction: SftpTransferDirection): String = stringResource(
    when (direction) {
        SftpTransferDirection.UPLOAD -> Res.string.sftp_transfer_upload
        SftpTransferDirection.DOWNLOAD -> Res.string.sftp_transfer_download
    },
)

@Composable
private fun backgroundSettingsSftpScopeLabel(scope: String): String? = when (scope) {
    "workspace" -> stringResource(Res.string.sftp_transfer_scope_workspace)
    "linux" -> stringResource(Res.string.sftp_transfer_scope_linux)
    else -> null
}

@Composable
private fun backgroundSettingsSftpFailureLabel(failure: SftpTransferFailure): String = stringResource(
    when (failure) {
        SftpTransferFailure.NETWORK -> Res.string.sftp_transfer_failure_network
        SftpTransferFailure.TIME_LIMIT -> Res.string.sftp_transfer_failure_time_limit
        SftpTransferFailure.STOPPED -> Res.string.sftp_transfer_failure_stopped
        SftpTransferFailure.CHECKSUM_MISMATCH -> Res.string.sftp_transfer_failure_checksum
        SftpTransferFailure.TARGET_CONFLICT -> Res.string.sftp_transfer_failure_conflict
        SftpTransferFailure.NO_SPACE -> Res.string.sftp_transfer_failure_no_space
        SftpTransferFailure.OTHER -> Res.string.sftp_transfer_failure_other
    },
)

@Composable
private fun backgroundSettingsJobRunnerName(job: BackgroundJob): String = stringResource(
    when (job.runner) {
        BackgroundJobRunner.SHELL -> Res.string.agent_jobs_runner_shell
        BackgroundJobRunner.LINUX -> Res.string.linux_runner_name
        BackgroundJobRunner.PYTHON -> Res.string.agent_jobs_runner_python
        BackgroundJobRunner.TERMUX -> Res.string.agent_jobs_runner_termux
        BackgroundJobRunner.SSH -> Res.string.ssh_remote_runner
        BackgroundJobRunner.IN_APP -> Res.string.agent_jobs_runner_shell
    },
)

@Composable
private fun backgroundSettingsJobStateText(job: BackgroundJob, nowMillis: Long): String {
    val duration = backgroundSettingsDurationText(compactDuration((job.endedAtMillis ?: nowMillis) - job.startedAtMillis))
    return when (job.state) {
        BackgroundJobState.RUNNING -> stringResource(Res.string.agent_jobs_state_running, duration)
        BackgroundJobState.EXITED -> stringResource(Res.string.agent_jobs_state_exited, job.exitCode ?: -1, duration)
        BackgroundJobState.STOPPED -> stringResource(Res.string.agent_jobs_state_stopped, duration)
        BackgroundJobState.TIMED_OUT -> stringResource(Res.string.agent_jobs_state_timed_out, duration)
        BackgroundJobState.INTERRUPTED -> stringResource(Res.string.agent_jobs_state_interrupted)
        BackgroundJobState.FAILED -> stringResource(Res.string.agent_jobs_state_failed)
    }
}

@Composable
private fun backgroundSettingsDurationText(duration: CompactDuration): String = when {
    duration.hours > 0 -> stringResource(Res.string.agent_duration_hm, duration.hours, duration.minutes)
    duration.minutes > 0 -> stringResource(Res.string.agent_duration_ms, duration.minutes, duration.seconds)
    else -> stringResource(Res.string.agent_duration_s, duration.seconds)
}

@Composable
private fun backgroundSettingsTriggerText(trigger: ScheduleTrigger): String = when (trigger) {
    is ScheduleTrigger.Once -> {
        val at = runCatching { LocalDateTime.parse(trigger.localDateTime) }.getOrNull()
        val locale = rememberAppDisplayLocale()
        stringResource(
            Res.string.agent_schedules_trigger_once,
            at?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
                ?: trigger.localDateTime,
        )
    }
    is ScheduleTrigger.Interval -> when (val unit = intervalUnit(trigger.everyMinutes)) {
        is IntervalUnit.Minutes -> pluralStringResource(Res.plurals.agent_schedules_every_minutes, unit.value, unit.value)
        is IntervalUnit.Hours -> pluralStringResource(Res.plurals.agent_schedules_every_hours, unit.value, unit.value)
        is IntervalUnit.Days -> pluralStringResource(Res.plurals.agent_schedules_every_days, unit.value, unit.value)
    }
    is ScheduleTrigger.Cron -> stringResource(Res.string.agent_schedules_trigger_cron, trigger.expression)
}

@Composable
private fun backgroundSettingsScheduleStatus(task: ScheduledTask, nowMillis: Long): String {
    val nextAt = task.nextFireAtMillis?.takeIf { task.enabled }
    val next = when {
        nextAt != null && nextAt <= nowMillis -> stringResource(Res.string.agent_schedules_due)
        nextAt != null -> stringResource(Res.string.agent_schedules_next, backgroundSettingsFireTimeLabel(nextAt, nowMillis))
        !task.enabled -> stringResource(Res.string.agent_schedules_paused)
        else -> null
    }
    val lastResult = task.lastResult
    val last = if (lastResult != null) {
        stringResource(
            when (lastResult) {
                ScheduleRunResult.COMPLETED -> Res.string.agent_schedules_last_completed
                ScheduleRunResult.NEEDS_USER -> Res.string.agent_schedules_last_needs_user
                ScheduleRunResult.SKIPPED_BUSY -> Res.string.agent_schedules_last_skipped_busy
                ScheduleRunResult.SKIPPED_OTHER -> Res.string.agent_schedules_last_skipped
                ScheduleRunResult.FAILED -> Res.string.agent_schedules_last_failed
            },
        )
    } else {
        null
    }
    val maxRuns = task.maxRuns
    val runs = if (maxRuns != null) stringResource(Res.string.agent_schedules_runs_of, task.runCount, maxRuns) else null
    return listOfNotNull(next, last, runs).joinToString(" · ") // wrap-check: allow 调用处为单行省略
}

@Composable
private fun backgroundSettingsFireTimeLabel(fireAtMillis: Long, nowMillis: Long): String =
    fireTimeLabel(fireAtMillis, nowMillis)

@Composable
private fun BackgroundSettingsSmallTag(
    text: String,
    color: Color,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(shape = CircleShape, color = color, contentColor = contentColor) {
        Text(
            text = text,
            style = InfinityTypography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
