package com.promenar.infinity.ui.chat.components

import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_duration_hm
import com.promenar.infinity.resources.agent_duration_ms
import com.promenar.infinity.resources.agent_duration_s
import com.promenar.infinity.resources.agent_jobs_log_empty
import com.promenar.infinity.resources.agent_jobs_log_failed
import com.promenar.infinity.resources.agent_jobs_log_loading
import com.promenar.infinity.resources.agent_jobs_log_reclaimed
import com.promenar.infinity.resources.agent_jobs_log_title
import com.promenar.infinity.resources.agent_jobs_runner_python
import com.promenar.infinity.resources.agent_jobs_runner_shell
import com.promenar.infinity.resources.agent_jobs_runner_termux
import com.promenar.infinity.resources.common_btn_cancel
import com.promenar.infinity.resources.common_dismiss
import com.promenar.infinity.resources.job_log_ended_at
import com.promenar.infinity.resources.job_log_full_output
import com.promenar.infinity.resources.job_log_read_cancelled
import com.promenar.infinity.resources.job_log_reading_slow
import com.promenar.infinity.resources.job_log_refresh_failed
import com.promenar.infinity.resources.job_log_scope_full_compact
import com.promenar.infinity.resources.job_log_scope_tail_compact
import com.promenar.infinity.resources.job_log_status_exited_code
import com.promenar.infinity.resources.job_log_status_failed
import com.promenar.infinity.resources.job_log_status_finished
import com.promenar.infinity.resources.job_log_status_interrupted
import com.promenar.infinity.resources.job_log_status_live
import com.promenar.infinity.resources.job_log_status_stopped
import com.promenar.infinity.resources.job_log_status_timed_out
import com.promenar.infinity.resources.job_log_tail_limit
import com.promenar.infinity.resources.job_log_updated_just_now
import com.promenar.infinity.resources.job_log_updated_seconds_ago
import com.promenar.infinity.resources.linux_runner_name
import com.promenar.infinity.resources.shared_btn_copy
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.ssh_remote_runner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.promenar.infinity.platform.LocalPlatformUiActions
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.promenar.infinity.domain.jobs.BackgroundJobController
import com.promenar.infinity.domain.jobs.BackgroundJobState
import androidx.compose.ui.graphics.Color
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityVerticalScrollbar
import com.promenar.infinity.ui.common.obsidianTopGlint
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityObsidianDialogContainer
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG_JOB_LOG_DIALOG = "job_log_dialog"
private const val TAG_JOB_LOG_TEXT = "job_log_text"
private const val TAG_JOB_LOG_RETRY = "job_log_retry"
private const val TAG_JOB_LOG_CANCEL = "job_log_cancel"
private const val TAG_JOB_LOG_COPY = "job_log_copy"
private const val TAG_JOB_LOG_CLOSE = "job_log_close"

/**
 * 后台任务日志：按任务引用读取应用私有日志末尾，不扫描工作区。
 * 任务运行中且对话框可见（宿主处于前台）时每 [JOB_LOG_REFRESH_INTERVAL_MS] 刷新一次，关闭即停止；
 * 读取失败给出重试，首次读取过慢时给出取消，不会一直停在“正在读取”。
 */
@Composable
fun BackgroundJobLogDialog(
    controller: BackgroundJobController,
    sessionId: String,
    reference: String,
    onDismiss: () -> Unit,
) {
    val uiActions = LocalPlatformUiActions.current
    val jobs by remember(controller, sessionId) { controller.observe(sessionId) }.collectAsState(initial = null)
    val job = jobs?.firstOrNull { it.logWorkspacePath == reference }
    val running = job?.state == BackgroundJobState.RUNNING
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    var readState by remember(sessionId, reference) { mutableStateOf(JobLogReadState()) }
    var nowMillis by remember(sessionId, reference) { mutableLongStateOf(System.currentTimeMillis()) }
    val shouldTickClock = shouldTickJobLogClock(jobRunning = running, state = readState)
    LaunchedEffect(shouldTickClock) {
        if (!shouldTickClock) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    // 取消或失败会改变键并终止当前读取；重试清掉标记后循环重新开始。
    LaunchedEffect(sessionId, reference, running, visible, readState.cancelled, readState.failed) {
        if (!visible || readState.cancelled || readState.failed) return@LaunchedEffect
        while (true) {
            readState = readState.started(System.currentTimeMillis())
            readState = try {
                val log = withContext(Dispatchers.IO) { controller.readLog(sessionId, reference) }
                readState.succeeded(log, System.currentTimeMillis())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                readState.failedRead()
            }
            val next = jobLogRefreshDelayMillis(running, readState) ?: break
            delay(next)
        }
    }

    val phase = resolveJobLogPhase(readState, nowMillis)
    val name = jobLogDisplayName(job)
    val logText = readState.log?.text.orEmpty()
    val dark = MaterialTheme.infinityDomainColors.isDark
    val statusPill = resolveJobLogStatus(job)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .clip(InfinityShapes.extraLarge)
                .border(
                    1.dp,
                    if (dark) InfinityPureWhite.copy(alpha = 0.13f) else MaterialTheme.colorScheme.outlineVariant,
                    InfinityShapes.extraLarge,
                )
                .testTag(TAG_JOB_LOG_DIALOG),
            color = if (dark) InfinityObsidianDialogContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = InfinityShapes.extraLarge,
        ) {
            Column(
                modifier = Modifier
                    .obsidianTopGlint(
                        color = if (dark) InfinityPureWhite.copy(alpha = 0.14f) else Color.Transparent,
                        cornerRadius = 24.dp,
                    )
                    .fillMaxWidth()
                    .padding(InfinitySpacing.XLarge),
                verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = name ?: stringResource(Res.string.agent_jobs_log_title),
                        style = InfinityTypography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    JobLogMetaLine(
                        job = job,
                        status = statusPill,
                        state = readState,
                        running = running,
                        nowMillis = nowMillis,
                    )
                }
                val command = job?.takeIf { !it.title.isNullOrBlank() && it.summary.isNotBlank() && it.summary != it.title }?.summary
                if (command != null) {
                    Surface(
                        shape = InfinityShapeTokens.Small,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SelectionContainer {
                            Text(
                                text = "$ $command",
                                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                JobLogBody(
                    phase = phase,
                    text = logText,
                    logReclaimed = readState.log?.logReclaimed == true,
                    refreshFailed = phase == JobLogPhase.Content && readState.failed,
                    onRetry = { readState = readState.retried() },
                    onCancel = { readState = readState.cancelledRead() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small, Alignment.End),
                ) {
                    InfinityButton(
                        text = stringResource(Res.string.shared_btn_copy),
                        onClick = { uiActions.copyToClipboard(logText) },
                        variant = InfinityButtonVariant.Outline,
                        size = InfinityButtonSize.Standard,
                        enabled = logText.isNotEmpty(),
                        modifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(TAG_JOB_LOG_COPY),
                    )
                    InfinityButton(
                        text = stringResource(Res.string.common_dismiss),
                        onClick = onDismiss,
                        variant = InfinityButtonVariant.Primary,
                        size = InfinityButtonSize.Standard,
                        modifier = Modifier.heightIn(min = InfinitySpacing.MinimumTouchTarget).testTag(TAG_JOB_LOG_CLOSE),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JobLogMetaLine(
    job: BackgroundJob?,
    status: JobLogStatus?,
    state: JobLogReadState,
    running: Boolean,
    nowMillis: Long,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val runnerText = job?.let { j ->
        val base = stringResource(
            when (j.runner) {
                BackgroundJobRunner.SHELL, BackgroundJobRunner.IN_APP -> Res.string.agent_jobs_runner_shell
                BackgroundJobRunner.LINUX -> Res.string.linux_runner_name
                BackgroundJobRunner.PYTHON -> Res.string.agent_jobs_runner_python
                BackgroundJobRunner.TERMUX -> Res.string.agent_jobs_runner_termux
                BackgroundJobRunner.SSH -> Res.string.ssh_remote_runner
            },
        )
        listOfNotNull(base, j.remoteHost).joinToString(" · ") // wrap-check: allow 单行环境元信息
    }
    val endedAtText = if (!running) {
        job?.endedAtMillis?.let { ended ->
            stringResource(Res.string.job_log_ended_at, formatJobEndedTimeLabel(ended, nowMillis))
        }
    } else null
    val durationText = if (!running && job != null) {
        val d = compactDuration((job.endedAtMillis ?: nowMillis) - job.startedAtMillis)
        when {
            d.hours > 0 -> stringResource(Res.string.agent_duration_hm, d.hours, d.minutes)
            d.minutes > 0 -> stringResource(Res.string.agent_duration_ms, d.minutes, d.seconds)
            else -> stringResource(Res.string.agent_duration_s, d.seconds)
        }
    } else null
    val log = state.log
    val scope = if (log != null) {
        when {
            log.logReclaimed && log.text.isEmpty() -> null
            log.truncated -> stringResource(Res.string.job_log_scope_tail_compact, JOB_LOG_TAIL_CHARS)
            else -> stringResource(Res.string.job_log_scope_full_compact)
        }
    } else null
    val updated = if (running) {
        when (val seconds = jobLogSecondsSinceUpdate(state, nowMillis, jobRunning = true)) {
            null -> null
            0L -> stringResource(Res.string.job_log_updated_just_now)
            else -> pluralStringResource(Res.plurals.job_log_updated_seconds_ago, seconds.toIntClamped(), seconds)
        }
    } else null

    val trailingParts = listOfNotNull(runnerText, endedAtText, durationText, updated, scope)
    if (status == null && trailingParts.isEmpty()) return

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (status != null) {
            val (label, dotColor, textColor) = when (status) {
                JobLogStatus.Live -> Triple(stringResource(Res.string.job_log_status_live), domain.signalOn, domain.signalOn)
                is JobLogStatus.Exited -> Triple(
                    status.exitCode?.let { stringResource(Res.string.job_log_status_exited_code, it) }
                        ?: stringResource(Res.string.job_log_status_finished),
                    if (status.isFailure) scheme.error else domain.success,
                    if (status.isFailure) scheme.error else domain.success,
                )
                JobLogStatus.Stopped -> Triple(stringResource(Res.string.job_log_status_stopped), scheme.outline, scheme.onSurfaceVariant)
                JobLogStatus.TimedOut -> Triple(stringResource(Res.string.job_log_status_timed_out), scheme.error, scheme.error)
                JobLogStatus.Interrupted -> Triple(stringResource(Res.string.job_log_status_interrupted), scheme.outline, scheme.onSurfaceVariant)
                JobLogStatus.Failed -> Triple(stringResource(Res.string.job_log_status_failed), scheme.error, scheme.error)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(7.dp).background(dotColor, CircleShape))
                Text(
                    text = label,
                    style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        trailingParts.forEach { part ->
            Text(
                text = part,
                style = InfinityTypography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun Long.toIntClamped(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

@Composable
private fun JobLogBody(
    phase: JobLogPhase,
    text: String,
    logReclaimed: Boolean,
    refreshFailed: Boolean,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    val shape = InfinityShapeTokens.Medium
    val areaModifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
    when (phase) {
        JobLogPhase.Content -> Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
            val placeholder = stringResource(if (logReclaimed) Res.string.agent_jobs_log_reclaimed else Res.string.agent_jobs_log_empty)
            JobLogText(text = text.ifEmpty { placeholder }, modifier = areaModifier)
            if (refreshFailed) {
                JobLogStatusRow(
                    message = stringResource(Res.string.job_log_refresh_failed),
                    error = true,
                    actionLabel = stringResource(Res.string.shared_btn_retry),
                    actionIcon = Icons.Rounded.Refresh,
                    actionTag = TAG_JOB_LOG_RETRY,
                    onAction = onRetry,
                )
            }
        }
        JobLogPhase.Loading -> Box(areaModifier.heightIn(min = 96.dp).padding(InfinitySpacing.Medium), contentAlignment = Alignment.CenterStart) {
            JobLogStatusRow(message = stringResource(Res.string.agent_jobs_log_loading), progress = true)
        }
        JobLogPhase.SlowLoading -> Box(areaModifier.heightIn(min = 96.dp).padding(InfinitySpacing.Medium), contentAlignment = Alignment.CenterStart) {
            JobLogStatusRow(
                message = stringResource(Res.string.job_log_reading_slow),
                progress = true,
                actionLabel = stringResource(Res.string.common_btn_cancel),
                actionIcon = Icons.Rounded.Close,
                actionTag = TAG_JOB_LOG_CANCEL,
                onAction = onCancel,
            )
        }
        JobLogPhase.Failed, JobLogPhase.Cancelled -> Box(areaModifier.heightIn(min = 96.dp).padding(InfinitySpacing.Medium), contentAlignment = Alignment.CenterStart) {
            JobLogStatusRow(
                message = stringResource(if (phase == JobLogPhase.Failed) Res.string.agent_jobs_log_failed else Res.string.job_log_read_cancelled),
                error = phase == JobLogPhase.Failed,
                actionLabel = stringResource(Res.string.shared_btn_retry),
                actionIcon = Icons.Rounded.Refresh,
                actionTag = TAG_JOB_LOG_RETRY,
                onAction = onRetry,
            )
        }
    }
}

/** 等宽日志区：对话框外层不滚动，这里是唯一的纵向滚动容器；停在末尾时新输出到达自动贴底。 */
@Composable
private fun JobLogText(text: String, modifier: Modifier) {
    val scrollState = rememberScrollState()
    val slackPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    var followTail by remember { mutableStateOf(true) }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.collect { value ->
            if (scrollState.isScrollInProgress) followTail = shouldFollowLogTail(value, scrollState.maxValue, slackPx)
        }
    }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.maxValue }.collect { max -> if (followTail) scrollState.scrollTo(max) }
    }
    Box(modifier = modifier) {
        SelectionContainer {
            Text(
                text = text,
                style = InfinityTypography.labelSmall.copy(fontFamily = InfinityMonospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 380.dp)
                    .verticalScroll(scrollState)
                    .padding(InfinitySpacing.Medium)
                    .testTag(TAG_JOB_LOG_TEXT),
            )
        }
        InfinityVerticalScrollbar(scrollState = scrollState)
    }
}

@Composable
private fun JobLogStatusRow(
    message: String,
    error: Boolean = false,
    progress: Boolean = false,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    actionTag: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = if (error) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
    ) {
        if (progress) InfinityCircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text = message,
            style = InfinityTypography.bodySmall,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        // 行尾动作用图标按钮，文案作为读屏说明。
        if (actionLabel != null && actionIcon != null && onAction != null) {
            InfinityIconButton(
                onClick = onAction,
                variant = InfinityIconButtonVariant.Ghost,
                size = InfinityIconButtonSize.Standard,
                contentDescription = actionLabel,
                modifier = if (actionTag != null) Modifier.testTag(actionTag) else Modifier,
            ) {
                Icon(actionIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
