package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_duration_hm
import com.promenar.infinity.resources.agent_duration_ms
import com.promenar.infinity.resources.agent_duration_s
import com.promenar.infinity.resources.agent_jobs_clear_confirm_message
import com.promenar.infinity.resources.agent_jobs_clear_confirm_message_with_running
import com.promenar.infinity.resources.agent_jobs_clear_confirm_title
import com.promenar.infinity.resources.agent_jobs_clear_finished
import com.promenar.infinity.resources.agent_jobs_empty
import com.promenar.infinity.resources.agent_jobs_exit_badge
import com.promenar.infinity.resources.agent_jobs_group_finished
import com.promenar.infinity.resources.agent_jobs_group_running
import com.promenar.infinity.resources.agent_jobs_limit_label
import com.promenar.infinity.resources.agent_jobs_limit_title
import com.promenar.infinity.resources.agent_jobs_log_empty
import com.promenar.infinity.resources.agent_jobs_log_failed
import com.promenar.infinity.resources.agent_jobs_log_loading
import com.promenar.infinity.resources.agent_jobs_log_reclaimed
import com.promenar.infinity.resources.agent_jobs_open_log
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
import com.promenar.infinity.resources.job_log_copy_action
import com.promenar.infinity.resources.job_log_empty_inline
import com.promenar.infinity.resources.job_log_ended_at
import com.promenar.infinity.resources.job_log_exit_code_short
import com.promenar.infinity.resources.job_log_expand_action
import com.promenar.infinity.resources.job_log_scope_full_compact
import com.promenar.infinity.resources.job_log_scope_tail_compact
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.agent_schedules_delete_body
import com.promenar.infinity.resources.agent_schedules_delete_confirm
import com.promenar.infinity.resources.agent_schedules_delete_title
import com.promenar.infinity.resources.agent_schedules_due
import com.promenar.infinity.resources.agent_schedules_empty
import com.promenar.infinity.resources.agent_schedules_enabled
import com.promenar.infinity.resources.agent_schedules_every_days
import com.promenar.infinity.resources.agent_schedules_every_hours
import com.promenar.infinity.resources.agent_schedules_every_minutes
import com.promenar.infinity.resources.agent_schedules_exact
import com.promenar.infinity.resources.agent_schedules_grant_exact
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
import com.promenar.infinity.resources.common_cancel
import com.promenar.infinity.resources.linux_runner_name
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
import com.promenar.infinity.ui.theme.InfinityMonospace
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.domain.jobs.BackgroundJobController
import com.promenar.infinity.domain.jobs.BackgroundJobLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.animateFloatAsState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.promenar.infinity.platform.formatPlatformShortFileSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.domain.jobs.SftpTransfer
import com.promenar.infinity.domain.jobs.SftpTransferDirection
import com.promenar.infinity.domain.jobs.SftpTransferFailure
import com.promenar.infinity.domain.schedule.ScheduleRunResult
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.schedule.ScheduledTask
import com.promenar.infinity.ui.common.ChannelLimitChip
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.rememberLastNonNull
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.HorizontalDivider
import com.promenar.infinity.ui.chat.chatCardBorderColor
import com.promenar.infinity.ui.chat.chatCardContainerColor
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.theme.InfinityIndication
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.theme.InfinityShapeTokens

// ─────────────────────────────── 后台任务面板 ───────────────────────────────

/**
 * 本会话的后台任务。Play 版在标题旁用一枚标签说明“仅前台运行”，不在列表里重复解释；
 * [liveOutput] 由宿主按任务的实时输出键渲染终端区。
 */
@Composable
internal fun BackgroundJobsContent(
    jobs: List<BackgroundJob>,
    nowMillis: Long,
    keepAliveAvailable: Boolean,
    onStop: (String) -> Unit,
    onOpenLog: (String) -> Unit,
    modifier: Modifier = Modifier,
    onClearFinished: (() -> Unit)? = null,
    liveOutput: @Composable (BackgroundJob) -> Unit = {},
    jobController: BackgroundJobController? = null,
    sessionId: String? = null,
) {
    val groups = remember(jobs) { backgroundJobGroups(jobs) }
    var expandedId by rememberSaveable { mutableStateOf(groups.running.firstOrNull()?.id) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    val toggle = { id: String -> expandedId = if (expandedId == id) null else id }
    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxWidth()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().testTag(UiTags.BACKGROUND_JOBS_SHEET),
        contentPadding = PaddingValues(start = InfinitySpacing.Medium, end = InfinitySpacing.Medium, bottom = InfinitySpacing.Large),
    ) {
        val limitChip: (@Composable () -> Unit)? = if (!keepAliveAvailable) {
            {
                JobLimitChip()
            }
        } else null
        if (jobs.isEmpty()) {
            if (limitChip != null) {
                item(key = "limit") {
                    Row(Modifier.fillMaxWidth().padding(top = InfinitySpacing.Small), horizontalArrangement = Arrangement.End) {
                        limitChip()
                    }
                }
            }
            item(key = "empty") { EmptyHint(Icons.Rounded.Terminal, stringResource(Res.string.agent_jobs_empty)) }
        }
        if (groups.running.isNotEmpty()) {
            val runningHasTitle = groups.running.any { !it.title.isNullOrBlank() }
            val runningHasTransfer = groups.running.any { it.transfer != null }
            item(key = "running_label") {
                JobGroupLabel(
                    text = stringResource(Res.string.agent_jobs_group_running, groups.running.size),
                    trailing = limitChip,
                )
            }
            items(groups.running, key = { it.id }) { job ->
                RunningJobCard(
                    job = job,
                    nowMillis = nowMillis,
                    expanded = expandedId == job.id,
                    onToggle = { toggle(job.id) },
                    onStop = { onStop(job.id) },
                    onOpenLog = job.logWorkspacePath?.let { path -> { onOpenLog(path) } },
                    liveOutput = { liveOutput(job) },
                    listHasTitle = runningHasTitle,
                    listHasTransfer = runningHasTransfer,
                    modifier = Modifier.padding(bottom = InfinitySpacing.Small),
                )
            }
        }
        if (groups.finished.isNotEmpty()) {
            item(key = "finished_label") {
                FinishedJobsGroupHeader(
                    finishedCount = groups.finished.size,
                    onClearFinished = onClearFinished?.let { { showClearConfirm = true } },
                    leadingTrailingChip = limitChip.takeIf { groups.running.isEmpty() },
                )
            }
            item(key = "finished") {
                FinishedJobGroup(groups.finished, nowMillis, expandedId, toggle, onOpenLog, jobController, sessionId)
            }
        }
    }
    InfinityVerticalScrollbar(listState = listState)
    }
    if (showClearConfirm && groups.finished.isNotEmpty() && onClearFinished != null) {
        ClearFinishedJobsDialog(groups.finished.size, groups.running.size, onClearFinished) { showClearConfirm = false }
    }
}

@Composable
internal fun FinishedJobGroup(
    jobs: List<BackgroundJob>,
    nowMillis: Long,
    expandedId: String?,
    onToggle: (String) -> Unit,
    onOpenLog: (String) -> Unit,
    jobController: BackgroundJobController?,
    sessionId: String?,
) {
    Surface(
        shape = JobGroupShape,
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, chatCardBorderColor()),
    ) {
        Column {
            jobs.forEachIndexed { index, job ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                androidx.compose.runtime.key(job.id) {
                    FinishedJobRow(
                        job = job,
                        nowMillis = nowMillis,
                        expanded = expandedId == job.id,
                        onToggle = { onToggle(job.id) },
                        onOpenLog = job.logWorkspacePath?.let { path -> { onOpenLog(path) } },
                        jobController = jobController,
                        sessionId = sessionId,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ClearFinishedJobsDialog(
    finished: Int,
    running: Int,
    onClearFinished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val message = if (running > 0) {
        stringResource(Res.string.agent_jobs_clear_confirm_message_with_running, finished, running)
    } else {
        stringResource(Res.string.agent_jobs_clear_confirm_message, finished)
    }
    InfinityConfirmDialog(
        title = stringResource(Res.string.agent_jobs_clear_confirm_title),
        message = message,
        confirmText = stringResource(Res.string.agent_jobs_clear_finished),
        onConfirm = {
            onDismiss()
            onClearFinished()
        },
        onCancel = onDismiss,
        isDestructive = true,
    )
}

@Composable
private fun FinishedJobsGroupHeader(
    finishedCount: Int,
    onClearFinished: (() -> Unit)?,
    leadingTrailingChip: (@Composable () -> Unit)? = null,
) {
    val showClear = onClearFinished != null && finishedCount > 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = InfinitySpacing.XSmall,
                top = if (showClear || leadingTrailingChip != null) InfinitySpacing.Small else InfinitySpacing.Medium,
                bottom = if (showClear || leadingTrailingChip != null) InfinitySpacing.XSmall else InfinitySpacing.Small,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Text(
            text = stringResource(Res.string.agent_jobs_group_finished, finishedCount),
            style = InfinityTypography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        leadingTrailingChip?.invoke()
        val heldClear = rememberLastNonNull(onClearFinished, key = "finished-jobs-clear")
        AnimatedVisibility(
            visible = showClear && heldClear != null,
            enter = expandHorizontally(tween(InfinityMotion.DurationShort)) + fadeIn(tween(InfinityMotion.DurationShort)),
            exit = shrinkHorizontally(tween(InfinityMotion.DurationShort)) + fadeOut(tween(InfinityMotion.DurationShort)),
        ) {
            heldClear?.let { clear ->
                ClearFinishedJobsButton(clear)
            }
        }
    }
}

@Composable
internal fun ClearFinishedJobsButton(clear: () -> Unit) {
    InfinityPillButton(
        text = stringResource(Res.string.agent_jobs_clear_finished),
        onClick = clear,
        tone = InfinityPillTone.NEUTRAL,
        icon = Icons.Rounded.DeleteOutline,
        compact = true,
        modifier = Modifier.testTag(UiTags.BACKGROUND_JOBS_CLEAR_FINISHED),
    )
}

@Composable
private fun JobGroupLabel(text: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = InfinitySpacing.XSmall, top = InfinitySpacing.Medium, bottom = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Text(
            text,
            style = InfinityTypography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** 运行中的任务：命令、执行环境与已运行时长，右侧停止与折叠箭头；展开即见命令与实时输出。 */
@Composable
internal fun RunningJobCard(
    job: BackgroundJob,
    nowMillis: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenLog: (() -> Unit)?,
    liveOutput: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listHasTitle: Boolean = false,
    listHasTransfer: Boolean = false,
) {
    val headerMinHeight = runningJobHeaderMinHeight(
        hasTitle = !job.title.isNullOrBlank() || listHasTitle,
        hasTransfer = job.transfer != null || listHasTransfer,
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(InfinityMotion.effectiveDurationShort),
        label = "running_job_chevron",
    )
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    Surface(
        shape = JobGroupShape,
        color = chatCardContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(0.5.dp, chatCardBorderColor()),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.testTag(UiTags.backgroundJob(job.id))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .infinityPointerHand()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(start = InfinitySpacing.Medium, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
                    .heightIn(min = headerMinHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfinityCircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(InfinitySpacing.Medium))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    JobLabel(job, showCommand = false, maxLines = 1)
                    val runningScheme = MaterialTheme.colorScheme
                    val runningRunner = jobRunnerLabel(job)
                    val runningStateText = jobStateText(job, nowMillis)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = runningScheme.onSurfaceVariant)) { append(runningRunner) }
                            withStyle(SpanStyle(color = runningScheme.outline)) { append(" · ") } // wrap-check: allow 单行多色状态摘要统一省略
                            withStyle(SpanStyle(color = runningScheme.primary)) { append(runningStateText) }
                        },
                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    job.transfer?.let { SftpTransferProgress(it, Modifier.padding(top = 2.dp), metaMaxLines = 1) }
                }
                Spacer(Modifier.width(InfinitySpacing.Small))
                InfinityIconButton(
                    onClick = onStop,
                    variant = InfinityIconButtonVariant.Outline,
                    size = InfinityIconButtonSize.Standard,
                    contentDescription = stringResource(Res.string.agent_jobs_stop),
                    modifier = Modifier.testTag(UiTags.backgroundJobStop(job.id)),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 2.dp, end = 4.dp)
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
            AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                Column(
                    Modifier.padding(
                        start = if (isDesktop) 34.dp else InfinitySpacing.Medium,
                        end = InfinitySpacing.Medium,
                        bottom = InfinitySpacing.Medium,
                    ),
                    verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
                ) {
                    if (!job.title.isNullOrBlank() && job.summary.isNotBlank() && job.summary != job.title) {
                        InlineJobCommandLine(job.summary)
                    }
                    liveOutput()
                    if (onOpenLog != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            InfinityPillButton(
                                text = stringResource(Res.string.job_log_expand_action),
                                onClick = onOpenLog,
                                icon = Icons.Rounded.OpenInFull,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 已结束的任务：双行清晰摘要（无实色顶右徽章），单击一步内联展开命令与限高日志框。 */
@Composable
private fun FinishedJobRow(
    job: BackgroundJob,
    nowMillis: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenLog: (() -> Unit)?,
    jobController: BackgroundJobController? = null,
    sessionId: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val isDesktop = LocalPlatformCapabilities.current.isDesktop
    val failedExit = job.state == BackgroundJobState.EXITED && job.exitCode != null && job.exitCode != 0
    val headerMinHeight = finishedJobHeaderMinHeight()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(InfinityMotion.effectiveDurationShort),
        label = "finished_job_chevron",
    )
    val endedLabel = job.endedAtMillis?.let { ended ->
        stringResource(Res.string.job_log_ended_at, formatJobEndedTimeLabel(ended, nowMillis))
    }
    val elapsed = ((job.endedAtMillis ?: nowMillis) - job.startedAtMillis).coerceAtLeast(0)
    val duration = if (isDesktop && elapsed < 10_000L) {
        val label = com.promenar.infinity.ui.chat.toolDurationText(elapsed)
        stringResource(label.resource, *label.args.toTypedArray())
    } else durationText(compactDuration(elapsed))
    val transferFailure = job.transfer?.failure

    Column(
        Modifier
            .fillMaxWidth()
            .testTag(UiTags.backgroundJob(job.id)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .infinityPointerHand()
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(start = InfinitySpacing.Medium, end = InfinitySpacing.Small, top = 10.dp, bottom = 10.dp)
                .heightIn(min = headerMinHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JobStateIcon(job, Modifier.size(18.dp))
            Spacer(Modifier.width(InfinitySpacing.Medium))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                JobLabel(job, maxLines = 1)
                val runnerText = jobRunnerLabel(job)
                val statusSegment: Pair<String, androidx.compose.ui.graphics.Color>? = when {
                    transferFailure != null -> sftpFailureLabel(transferFailure) to scheme.error
                    failedExit -> stringResource(Res.string.job_log_exit_code_short, job.exitCode ?: -1) to scheme.error
                    job.state != BackgroundJobState.EXITED -> jobStateText(job, nowMillis) to (
                        if (job.state == BackgroundJobState.TIMED_OUT || job.state == BackgroundJobState.FAILED) scheme.error else scheme.onSurfaceVariant
                        )
                    else -> null
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(runnerText) }
                        if (statusSegment != null) {
                            withStyle(SpanStyle(color = scheme.outline)) { append(" · ") } // wrap-check: allow 单行多色状态摘要统一省略
                            withStyle(SpanStyle(color = statusSegment.second)) { append(statusSegment.first) }
                        }
                        if (endedLabel != null) {
                            withStyle(SpanStyle(color = scheme.outline)) { append(" · ") } // wrap-check: allow 单行多色状态摘要统一省略
                            withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(endedLabel) }
                        }
                        if (job.state == BackgroundJobState.EXITED) {
                            withStyle(SpanStyle(color = scheme.outline)) { append(" · ") } // wrap-check: allow 单行多色状态摘要统一省略
                            withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append(duration) }
                        }
                    },
                    style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(InfinitySpacing.Small))
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(visible = expanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (isDesktop) 34.dp else InfinitySpacing.Medium,
                        end = InfinitySpacing.Medium,
                        bottom = InfinitySpacing.Medium,
                    ),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                if (!job.title.isNullOrBlank() && job.summary.isNotBlank() && job.summary != job.title) {
                    InlineJobCommandLine(job.summary)
                }
                val ref = job.logWorkspacePath
                if (jobController != null && sessionId != null && ref != null) {
                    InlineFinishedJobLogBox(
                        job = job,
                        endedLabel = endedLabel,
                        controller = jobController,
                        sessionId = sessionId,
                        reference = ref,
                        onOpenFull = onOpenLog,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                    ) {
                        InfinityMetaLine(
                            jobMetaSegments(job, nowMillis),
                            style = InfinityTypography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (onOpenLog != null) {
                            InfinityPillButton(
                                text = stringResource(Res.string.agent_jobs_open_log),
                                onClick = onOpenLog,
                                icon = Icons.Rounded.FolderOpen,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineJobCommandLine(command: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = InfinityShapeTokens.Small,
        color = scheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        SelectionContainer {
            Text(
                text = "$ $command",
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            )
        }
    }
}

/** 已结束任务的内联限高日志框：一步展开即读，无输出收敛为单行轻提示，绝不读秒。 */
@Composable
private fun InlineFinishedJobLogBox(
    job: BackgroundJob,
    endedLabel: String?,
    controller: BackgroundJobController,
    sessionId: String,
    reference: String,
    onOpenFull: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val uiActions = LocalPlatformUiActions.current
    var log by remember(sessionId, reference) { mutableStateOf<BackgroundJobLog?>(null) }
    var loading by remember(sessionId, reference) { mutableStateOf(true) }
    var failed by remember(sessionId, reference) { mutableStateOf(false) }
    var retryTick by remember(sessionId, reference) { mutableIntStateOf(0) }

    LaunchedEffect(sessionId, reference, retryTick) {
        loading = true
        failed = false
        try {
            log = withContext(Dispatchers.IO) { controller.readLog(sessionId, reference) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    val currentLog = log
    when {
        loading && currentLog == null -> {
            Surface(
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfinityCircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp)
                    Text(
                        text = stringResource(Res.string.agent_jobs_log_loading),
                        style = InfinityTypography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        failed && currentLog == null -> {
            Surface(
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.agent_jobs_log_failed),
                        style = InfinityTypography.labelSmall,
                        color = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityPillButton(
                        text = stringResource(Res.string.shared_btn_retry),
                        onClick = { retryTick++ },
                        icon = Icons.Rounded.Refresh,
                        compact = true,
                    )
                }
            }
        }
        currentLog != null && (currentLog.logReclaimed || currentLog.text.isBlank()) -> {
            val emptyText = stringResource(
                if (currentLog.logReclaimed) Res.string.agent_jobs_log_reclaimed else Res.string.job_log_empty_inline,
            )
            Surface(
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = listOfNotNull(emptyText, endedLabel).joinToString(" · "), // wrap-check: allow 单行紧凑空输出提示
                        style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    job.exitCode?.let { code ->
                        Text(
                            text = "exit $code",
                            style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
                            color = if (code != 0) scheme.error else scheme.outline,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        currentLog != null -> {
            val scopeText = if (currentLog.truncated) {
                stringResource(Res.string.job_log_scope_tail_compact, JOB_LOG_TAIL_CHARS)
            } else {
                stringResource(Res.string.job_log_scope_full_compact)
            }
            val metaText = listOfNotNull(scopeText, endedLabel).joinToString(" · ") // wrap-check: allow 单行紧凑日志元信息
            val logScroll = rememberScrollState()
            Surface(
                shape = InfinityShapeTokens.Medium,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = metaText,
                            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        InfinityPillButton(
                            text = stringResource(Res.string.job_log_copy_action),
                            onClick = { uiActions.copyToClipboard(currentLog.text) },
                            icon = Icons.Rounded.ContentCopy,
                            compact = true,
                        )
                        if (onOpenFull != null && shouldOfferExpandLogDialog(currentLog)) {
                            InfinityPillButton(
                                text = stringResource(Res.string.job_log_expand_action),
                                onClick = onOpenFull,
                                icon = Icons.Rounded.OpenInFull,
                                compact = true,
                            )
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.35f))
                    Box(Modifier.fillMaxWidth()) {
                        SelectionContainer {
                            Text(
                                text = currentLog.text,
                                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp, max = 200.dp)
                                    .verticalScroll(logScroll)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                        InfinityVerticalScrollbar(scrollState = logScroll)
                    }
                }
            }
        }
    }
}

/** 运行中任务卡标题区最小高度：同组任一任务带短标题或传输进度条时，兄弟卡同步拉齐。 */
@Composable
private fun runningJobHeaderMinHeight(hasTitle: Boolean, hasTransfer: Boolean): Dp = with(LocalDensity.current) {
    val labelHeight = InfinityTypography.bodyMedium.lineHeight.toDp() +
        if (hasTitle) InfinityTypography.labelSmall.lineHeight.toDp() else 0.dp
    val metaRowHeight = InfinityTypography.labelSmall.lineHeight.toDp() + 4.dp
    var height = labelHeight + 4.dp + metaRowHeight
    if (hasTransfer) {
        height += 6.dp + 4.dp + InfinitySpacing.XSmall + InfinityTypography.labelSmall.lineHeight.toDp()
    }
    maxOf(height, InfinitySpacing.MinimumTouchTarget)
}

/** 已结束任务标题区最小高度（不含上下各 10dp 内边距）：收起态统一为 48dp 标准单行高。 */
@Composable
private fun finishedJobHeaderMinHeight(): Dp = with(LocalDensity.current) {
    maxOf(
        InfinitySpacing.RowSingleLineHeight - 20.dp,
        InfinityTypography.bodyMedium.lineHeight.toDp(),
        InfinityTypography.labelSmall.lineHeight.toDp() + 4.dp,
    )
}

private val JobGroupShape = InfinityShapeTokens.Field

/**
 * 后台任务行标题区的最小高度（不含行上下 8dp 内边距）。列表各项等高：
 * 已结束 = 任务名 bodyMedium 一行 + 说明 labelSmall 一行（默认 20 + 16 = 36dp）；
 * 有运行中任务时不低于停止按钮的 48dp 触控高度；
 * 有运行中传输时再加 4dp 间距 + 4dp 进度条 + 4dp 间距 + 进度说明 labelSmall 一行（默认 64dp）。行高随字号实算。
 */
@Composable
private fun backgroundJobHeaderMinHeight(running: Boolean, transfer: Boolean): Dp = with(LocalDensity.current) {
    var height = InfinityTypography.bodyMedium.lineHeight.toDp() + InfinityTypography.labelSmall.lineHeight.toDp()
    if (transfer) height += InfinitySpacing.XSmall * 3 + 4.dp + InfinityTypography.labelSmall.lineHeight.toDp()
    if (running) height = maxOf(height, InfinitySpacing.MinimumTouchTarget)
    height
}

/**
 * [sessionTitle] 仅在跨会话列表中给出，追加在说明行末尾。
 * [listHasRunning]、[listHasTransfer] 由调用方按同列表全部任务给出：列表各项等高，
 * 有运行中任务（带停止按钮）或运行中传输（多一行进度）时，其余行的标题区也按同一高度排版。
 */
@Composable
internal fun BackgroundJobRow(
    job: BackgroundJob,
    nowMillis: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenLog: (() -> Unit)?,
    liveOutput: @Composable () -> Unit,
    sessionTitle: String? = null,
    listHasRunning: Boolean = false,
    listHasTransfer: Boolean = false,
) {
    val running = !job.state.isTerminal
    val headerMinHeight = backgroundJobHeaderMinHeight(
        running = running || listHasRunning,
        transfer = (running && job.transfer != null) || listHasTransfer,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(InfinityMotion.contentSizeSpec())
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
            .testTag(UiTags.backgroundJob(job.id)),
    ) {
        Row(Modifier.heightIn(min = headerMinHeight), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (running) InfinityCircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else JobStateIcon(job, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(InfinitySpacing.Medium))
            Column(Modifier.weight(1f)) {
                // 列表各项等高：任务名与进度说明各限一行。
                JobLabel(job, maxLines = 1)
                Text(
                    text = (jobMetaSegments(job, nowMillis) + listOfNotNull(sessionTitle)).joinToString(" · "),  // wrap-check: allow 单行显示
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
                    heldTransfer?.let { SftpTransferProgress(it, Modifier.padding(top = InfinitySpacing.XSmall), metaMaxLines = 1) }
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
        AnimatedVisibility(
            visible = expanded,
            enter = InfinityMotion.expandIn,
            exit = InfinityMotion.shrinkOut,
        ) {
            Column(
                modifier = Modifier.padding(start = 24.dp + InfinitySpacing.Medium, top = InfinitySpacing.Small, end = InfinitySpacing.Small),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
            ) {
                if (running) liveOutput()
                if (onOpenLog != null) {
                    InfinityPillButton(
                        text = stringResource(Res.string.agent_jobs_open_log),
                        onClick = onOpenLog,
                        icon = Icons.Rounded.FolderOpen,
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun JobStateIcon(job: BackgroundJob, modifier: Modifier) {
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
private fun jobMetaSegments(job: BackgroundJob, nowMillis: Long): List<String> =
    listOfNotNull(jobRunnerName(job), job.remoteHost, jobStateText(job, nowMillis)) + transferMetaSegments(job)

/** 已结束的传输：方向、本地范围、大小、中断原因或校验值前 12 位；运行中的进度由 [SftpTransferProgress] 显示。 */
@Composable
private fun transferMetaSegments(job: BackgroundJob): List<String> {
    val transfer = job.transfer ?: return emptyList()
    if (!job.state.isTerminal) return emptyList()
    val failureText = if (transfer.failure != null) sftpFailureLabel(transfer.failure) else null
    val verifiedSha = transfer.sha256?.takeIf { transfer.failure == null }
    val verifiedText = if (verifiedSha != null) stringResource(Res.string.sftp_transfer_verified, verifiedSha.take(12)) else null
    return listOfNotNull(
        sftpDirectionLabel(transfer.direction),
        sftpScopeLabel(transfer.localScope),
        formatPlatformShortFileSize(transfer.totalBytes ?: transfer.transferredBytes),
        failureText,
        verifiedText,
    )
}

/** 运行中的传输：确定进度条（总大小未知时为不定进度）加一行已传 / 总量、速度与剩余时间。 */
@Composable
private fun SftpTransferProgress(transfer: SftpTransfer, modifier: Modifier = Modifier, metaMaxLines: Int = 1) {
    val fraction = transfer.progressFraction()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
        if (fraction != null) InfinityLinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        else InfinityLinearProgressIndicator(Modifier.fillMaxWidth())
        val done = formatPlatformShortFileSize(transfer.transferredBytes)
        val totalBytes = transfer.totalBytes
        val bytesSegment = if (totalBytes != null) {
            stringResource(Res.string.sftp_transfer_bytes_of, done, formatPlatformShortFileSize(totalBytes))
        } else {
            done
        }
        val speedBps = transfer.bytesPerSecond?.takeIf { it > 0 }
        val speedSegment = if (speedBps != null) {
            stringResource(Res.string.sftp_transfer_speed, formatPlatformShortFileSize(speedBps))
        } else {
            null
        }
        val remainingMs = transfer.remainingMillis()
        val remainingSegment = if (remainingMs != null) {
            stringResource(Res.string.sftp_transfer_remaining, durationText(compactDuration(remainingMs)))
        } else {
            null
        }
        InfinityMetaLine(
            listOfNotNull(
                sftpDirectionLabel(transfer.direction),
                bytesSegment,
                speedSegment,
                remainingSegment,
            ),
            style = InfinityTypography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = metaMaxLines,
        )
    }
}

@Composable
private fun sftpDirectionLabel(direction: SftpTransferDirection): String = stringResource(
    when (direction) {
        SftpTransferDirection.UPLOAD -> Res.string.sftp_transfer_upload
        SftpTransferDirection.DOWNLOAD -> Res.string.sftp_transfer_download
    },
)

@Composable
private fun sftpScopeLabel(scope: String): String? = when (scope) {
    "workspace" -> stringResource(Res.string.sftp_transfer_scope_workspace)
    "linux" -> stringResource(Res.string.sftp_transfer_scope_linux)
    else -> null
}

@Composable
private fun sftpFailureLabel(failure: SftpTransferFailure): String = stringResource(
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

/** 运行环境标签；SSH 任务后接主机 ID，与本地任务在同一列表里区分。 */
@Composable
private fun jobRunnerLabel(job: BackgroundJob): String =
    listOfNotNull(jobRunnerName(job), job.remoteHost).joinToString(" · ")  // wrap-check: allow 单行小标签

@Composable
private fun jobRunnerName(job: BackgroundJob): String = stringResource(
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
private fun jobStateText(job: BackgroundJob, nowMillis: Long): String {
    val duration = durationText(compactDuration((job.endedAtMillis ?: nowMillis) - job.startedAtMillis))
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
private fun durationText(duration: CompactDuration): String = when {
    duration.hours > 0 -> stringResource(Res.string.agent_duration_hm, duration.hours, duration.minutes)
    duration.minutes > 0 -> stringResource(Res.string.agent_duration_ms, duration.minutes, duration.seconds)
    else -> stringResource(Res.string.agent_duration_s, duration.seconds)
}

// ─────────────────────────────── 定时任务面板 ───────────────────────────────

/**
 * 本会话的定时任务：名称、触发规则、下次触发与最近结果，开关暂停，删除前确认。
 * [exactAlarmAvailable] 为 false（Play）时标题旁显示“系统择时”标签；侧载版缺少精确闹钟授权且有任务
 * 请求精确触发时，标题旁显示一枚可点的授权标签（授权属于整个应用，不放进单个条目）。
 */
@Composable
internal fun ScheduledTasksContent(
    tasks: List<ScheduledTask>,
    nowMillis: Long,
    exactAlarmAvailable: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onGrantExact: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var deleting by remember { mutableStateOf<ScheduledTask?>(null) }
    val grantExact = onGrantExact?.takeIf { exactAlarmAvailable && tasks.any { it.exactRequested && !it.exactEffective } }
    val scheduleListState = rememberLazyListState()
    Box(modifier = modifier.fillMaxWidth()) {
    LazyColumn(state = scheduleListState, modifier = Modifier.fillMaxWidth().testTag(UiTags.SCHEDULED_TASKS_SHEET)) {
        item(key = "header") {
            SheetHeader(title = stringResource(Res.string.agent_schedules_title)) {
                if (grantExact != null) GrantExactChip(grantExact)
                if (!exactAlarmAvailable) {
                    ScheduleLimitChip()
                }
            }
        }
        if (tasks.isEmpty()) {
            item(key = "empty") { EmptyHint(Icons.Rounded.Schedule, stringResource(Res.string.agent_schedules_empty)) }
        }
        items(tasks, key = { it.id }) { task ->
            ScheduledTaskRow(
                task = task,
                nowMillis = nowMillis,
                onToggle = { onToggle(task.id, it) },
                onDelete = { deleting = task },
            )
        }
    }
    InfinityVerticalScrollbar(listState = scheduleListState)
    }
    deleting?.let { task ->
        DeleteScheduleDialog(task, onDelete) { deleting = null }
    }
}

@Composable
internal fun DeleteScheduleDialog(task: ScheduledTask, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    InfinityConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.agent_schedules_delete_title),
        message = stringResource(Res.string.agent_schedules_delete_body, task.name),
        confirmText = stringResource(Res.string.agent_schedules_delete_confirm),
        cancelText = stringResource(Res.string.common_cancel),
        onConfirm = { onDismiss(); onDelete(task.id) },
        onCancel = onDismiss,
        isDestructive = true,
    )
}

/** 定时任务行：三行文字固定行高，列表各项等高；精确闹钟授权属于整个应用，由列表标题或设置项提供。 */
@Composable
internal fun ScheduledTaskRow(
    task: ScheduledTask,
    nowMillis: Long,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    sessionTitle: String? = null,
) {
    val stateText = stringResource(if (task.enabled) Res.string.agent_schedules_enabled else Res.string.agent_schedules_paused)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = scheduledTaskRowMinHeight())
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Small, bottom = InfinitySpacing.Small)
            .testTag(UiTags.scheduledTask(task.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(task.name, style = InfinityTypography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = listOfNotNull(triggerText(task.trigger), sessionTitle).joinToString(" · "),  // wrap-check: allow 单行省略
                style = InfinityTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = scheduleStatus(task, nowMillis),
                    style = InfinityTypography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (task.exactEffective) SmallTag(stringResource(Res.string.agent_schedules_exact), MaterialTheme.colorScheme.secondaryContainer)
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

/**
 * 定时任务行最小高度。列表各项等高：上下内边距 8dp×2 + 名称 titleSmall + 2dp + 触发 labelMedium + 2dp
 * + 状态行（取“精确”标签高：labelSmall + 上下 2dp），默认 16 + 20 + 2 + 16 + 2 + 20 = 76dp。行高随字号实算。
 */
@Composable
private fun scheduledTaskRowMinHeight(): Dp = with(LocalDensity.current) {
    InfinitySpacing.Small * 2 + InfinityTypography.titleSmall.lineHeight.toDp() + 2.dp +
        InfinityTypography.labelMedium.lineHeight.toDp() + 2.dp + InfinityTypography.labelSmall.lineHeight.toDp() + 4.dp
}

/** 精确闹钟授权标签：放在定时任务列表标题旁，点按打开系统授权页；可点区域不小于最小触控尺寸。 */
@Composable
private fun GrantExactChip(onClick: () -> Unit) {
    val spec = resolveInfinityButtonSpec(
        variant = InfinityButtonVariant.AccentSurface,
        enabled = true,
        accentOverride = MaterialTheme.colorScheme.tertiary,
    )
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(spec.fill)
            .then(
                if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                    Modifier.border(spec.borderWidth, spec.borderColor, CircleShape)
                } else {
                    Modifier
                },
            )
            .infinityPointerHand()
            .clickable(
                interactionSource = interactionSource,
                indication = InfinityIndication,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.AlarmOff,
                contentDescription = null,
                tint = spec.content,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = stringResource(Res.string.agent_schedules_grant_exact),
                style = InfinityTypography.labelSmall,
                color = spec.content,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
internal fun triggerText(trigger: ScheduleTrigger): String = when (trigger) {
    is ScheduleTrigger.Once -> {
        val at = runCatching { LocalDateTime.parse(trigger.localDateTime) }.getOrNull()
        stringResource(
            Res.string.agent_schedules_trigger_once,
            at?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)) ?: trigger.localDateTime,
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
private fun scheduleStatus(task: ScheduledTask, nowMillis: Long): String {
    val next = task.nextFireAtMillis?.takeIf { task.enabled }?.let {
        if (it <= nowMillis) stringResource(Res.string.agent_schedules_due)
        else stringResource(Res.string.agent_schedules_next, fireTimeLabel(it, nowMillis))
    }
    val last = task.lastResult?.let {
        stringResource(
            when (it) {
                ScheduleRunResult.COMPLETED -> Res.string.agent_schedules_last_completed
                ScheduleRunResult.NEEDS_USER -> Res.string.agent_schedules_last_needs_user
                ScheduleRunResult.SKIPPED_BUSY -> Res.string.agent_schedules_last_skipped_busy
                ScheduleRunResult.SKIPPED_OTHER -> Res.string.agent_schedules_last_skipped
                ScheduleRunResult.FAILED -> Res.string.agent_schedules_last_failed
            },
        )
    }
    val runs = task.maxRuns?.let { stringResource(Res.string.agent_schedules_runs_of, task.runCount, it) }
    return listOfNotNull(next ?: if (!task.enabled) stringResource(Res.string.agent_schedules_paused) else null, last, runs).joinToString(" · ")  // wrap-check: allow 调用处为单行省略
}

@Composable
internal fun fireTimeLabel(fireAtMillis: Long, nowMillis: Long): String {
    val zoned = Instant.ofEpochMilli(fireAtMillis).atZone(ZoneId.systemDefault())
    val time = zoned.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    return when (fireDay(fireAtMillis, nowMillis)) {
        FireDay.TODAY -> time
        FireDay.TOMORROW -> stringResource(Res.string.agent_schedules_tomorrow, time)
        FireDay.LATER -> zoned.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }
}

// ─────────────────────────────── 共用片段 ───────────────────────────────

@Composable
private fun SheetHeader(title: String, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.Large, vertical = InfinitySpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        Text(title, style = InfinityTypography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
        trailing()
    }
}

@Composable
private fun EmptyHint(icon: ImageVector, text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(InfinitySpacing.XLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
        Text(text, style = InfinityTypography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SmallTag(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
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

/**
 * 任务名：有短标题时显示标题，[showCommand] 为 true 时在下方用小号等宽字补一行命令原文；
 * 没有标题时从左往右单行省略显示命令原文，保证同组任务行高一致。
 */
@Composable
private fun JobLabel(job: BackgroundJob, modifier: Modifier = Modifier, showCommand: Boolean = false, maxLines: Int = 1) {
    val title = job.title?.takeIf(String::isNotBlank)
    Column(modifier) {
        Text(
            text = title ?: job.summary,
            style = if (title != null) InfinityTypography.bodyMedium else InfinityTypography.bodyMedium.copy(fontFamily = InfinityMonospace),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (title != null && showCommand) {
            Text(
                text = job.summary,
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun JobLimitChip() {
    ChannelLimitChip(
        label = stringResource(Res.string.agent_jobs_limit_label),
        title = stringResource(Res.string.agent_jobs_limit_title),
        body = null,
        icon = Icons.Rounded.Visibility,
    )
}

@Composable
private fun ScheduleLimitChip() {
    ChannelLimitChip(
        label = stringResource(Res.string.agent_schedules_limit_label),
        title = stringResource(Res.string.agent_schedules_limit_title),
        body = stringResource(Res.string.agent_schedules_limit_body),
        icon = Icons.Rounded.Schedule,
    )
}

/** 单页任务同样保留渠道和闹钟权限入口。 */
@Composable
internal fun TaskCapabilityActions(state: AgentActivityState, schedules: Boolean, jobs: Boolean) {
    val access = state.access
    if (jobs && !access.keepAliveAvailable) JobLimitChip()
    if (schedules) {
        if (!access.exactAlarmAvailable) ScheduleLimitChip()
        else if (state.schedules.any { it.exactRequested && !it.exactEffective }) {
            access.onGrantExact?.let { GrantExactChip(it) }
        }
    }
}
