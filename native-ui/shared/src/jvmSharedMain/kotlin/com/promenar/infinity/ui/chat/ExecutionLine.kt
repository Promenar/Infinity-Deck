package com.promenar.infinity.ui.chat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.chat.components.AgentActivityState
import com.promenar.infinity.ui.chat.components.fireTimeLabel
import com.promenar.infinity.ui.chat.components.triggerText
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ExecutionStatus.executionLabel() = stringResource(
    when (this) {
        ExecutionStatus.RUNNING -> Res.string.execution_running
        ExecutionStatus.DONE -> Res.string.execution_done
        ExecutionStatus.FAILED -> Res.string.execution_failed
        ExecutionStatus.TIMEOUT -> Res.string.execution_timeout
        ExecutionStatus.INTERRUPTED -> Res.string.execution_interrupted
        ExecutionStatus.STOPPED -> Res.string.execution_stopped
        ExecutionStatus.WAITING -> Res.string.execution_waiting
        ExecutionStatus.REJECTED -> Res.string.execution_rejected
        ExecutionStatus.SCHEDULED -> Res.string.execution_upcoming
        ExecutionStatus.PAUSED -> Res.string.execution_paused
        ExecutionStatus.CANCELLED -> Res.string.execution_cancelled
        ExecutionStatus.SKIPPED -> Res.string.execution_skipped
        ExecutionStatus.QUEUED -> Res.string.execution_queued
        ExecutionStatus.UNKNOWN -> Res.string.execution_unknown
    },
)

internal val executionClockFormat = DateTimeFormatter.ofPattern("HH:mm:ss")
private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

@Composable
internal fun ExecutionLine(
    entry: NumberedExecution, total: Int, open: Boolean, activity: AgentActivityState?,
    onLocate: (ExecutionRecord) -> Unit, onOpenLog: () -> Unit, toggle: () -> Unit,
) {
    val row = entry.record
    val colors = MaterialTheme.colorScheme
    val running = row.status == ExecutionStatus.RUNNING
    val (glyph, accent) = when {
        ExecutionFilter.ERRORS.accepts(row) -> Icons.Rounded.ErrorOutline to colors.error
        running -> Icons.Rounded.PlayArrow to colors.primary
        ExecutionFilter.PENDING.accepts(row) -> Icons.Rounded.HourglassEmpty to colors.tertiary
        row.isPlan -> Icons.Rounded.Schedule to colors.onSurfaceVariant
        ExecutionFilter.STOPPED.accepts(row) -> Icons.Rounded.Block to colors.onSurfaceVariant
        row.status == ExecutionStatus.DONE -> Icons.Rounded.Done to lerp(colors.primary, colors.onSurfaceVariant, .57f)
        else -> Icons.Rounded.HelpOutline to colors.onSurfaceVariant
    }
    val duration = if (rememberAnimationsEnabled()) 165 else 0
    val fill by animateColorAsState(
        when {
            open -> colors.primary.copy(.085f)
            running -> colors.primary.copy(.036f)
            else -> Color.Transparent
        }, tween(duration), label = "执行焦点",
    )
    val origin = when {
        row.isPlan -> stringResource(Res.string.execution_scheduled)
        row.timed -> ExecutionSource.TIMED.label()
        row.background -> ExecutionSource.BACKGROUND.label()
        else -> ExecutionSource.FOREGROUND.label()
    }
    val stamp = remember(row.start) {
        row.start.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
    }
    val mono = MaterialTheme.typography.labelSmall.copy(
        fontFamily = InfinityMonospace, fontSize = 11.sp, lineHeight = 16.sp,
        fontFeatureSettings = "tnum", fontWeight = FontWeight.Normal, letterSpacing = 0.sp,
    )
    val turn = row.turn
    val locate = stringResource(Res.string.execution_locate)
    val trigger = row.schedule?.let { triggerText(it.trigger) }
    val fontScale = LocalDensity.current.fontScale
    val indexFontSp = executionFixedFontSizeSp(fontScale = fontScale, baseSp = 11f, minSp = 8f)
    val turnFontSp = executionFixedFontSizeSp(
        fontScale = fontScale,
        baseSp = if ((turn ?: 0) >= 1000) 10f else 11f,
        minSp = 8f,
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(fill)) {
        Row(
            Modifier.fillMaxWidth().infinityPointerHand().clickable(
                role = Role.Button, onClick = toggle,
                onClickLabel = stringResource(if (open) Res.string.execution_collapse else Res.string.execution_expand),
            ).padding(start = 6.dp, top = 8.dp, bottom = 7.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.number.toString().padStart(2, '0'),
                Modifier.width((total.toString().length * 7 + 10).coerceIn(24, 60).dp),
                style = mono.copy(fontSize = indexFontSp.sp, color = if (running) colors.primary else colors.onSurfaceVariant),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfinityScrollingLine(Modifier.weight(1f).padding(end = 5.dp), fadeWidth = 12.dp) {
                        Text(row.title, maxLines = 1, softWrap = false, fontSize = 14.sp, lineHeight = 21.sp,
                            fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    }
                    Icon(glyph, null, Modifier.size(14.dp), tint = accent)
                    Text(row.status.executionLabel(), fontSize = 11.sp, lineHeight = 16.sp, color = accent,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    val command = row.command.takeIf { it.isNotBlank() && it != trigger }
                    if (trigger == null) {
                        Text(command.orEmpty(), softWrap = false, style = mono, lineHeight = 18.sp, maxLines = 1, color = colors.onSurfaceVariant)
                    } else {
                        InfinityMetaLine(listOfNotNull(trigger, command), style = mono.copy(lineHeight = 18.sp),
                            maxLines = 1, color = colors.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    InfinityScrollingLine(Modifier.weight(1f).padding(end = 4.dp), fadeWidth = 12.dp) {
                        InfinityMetaLine(
                            listOfNotNull(stamp?.let { executionClockFormat.format(it) }, origin, row.host, row.agent),
                            style = mono, maxLines = 1, color = colors.onSurfaceVariant,
                        )
                    }
                    ExecutionElapsed(row, if (running) colors.primary else colors.onSurfaceVariant)
                }
            }
            if (turn != null && row.userMessageId != null) {
                val turnLabel = stringResource(Res.string.execution_turn, turn)
                Column(
                    Modifier.padding(start = 6.dp).width(if (turn >= 10000) 52.dp else 39.dp)
                        .clip(RoundedCornerShape(9.dp)).background(colors.primary.copy(.073f)).infinityPointerHand()
                        .clickable(role = Role.Button, onClickLabel = "$locate $turnLabel") { onLocate(row) }
                        .padding(horizontal = 3.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        turn.toString().padStart(2, '0'),
                        style = mono.copy(
                            fontSize = turnFontSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 14.sp,
                            color = colors.primary,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(stringResource(Res.string.execution_turn_unit), fontSize = 10.sp, lineHeight = 12.sp,
                        color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        AnimatedVisibility(
            open, enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration)),
        ) {
            ExecutionDetails(row, activity, origin, stamp?.let { dateFormat.format(it) }, accent, onLocate, onOpenLog)
        }
    }
}

@Composable
private fun ExecutionElapsed(row: ExecutionRecord, color: Color) {
    val ticking = row.status == ExecutionStatus.RUNNING && row.start > 0
    var now by remember(row.start) { mutableLongStateOf(System.currentTimeMillis()) }
    if (ticking) LaunchedEffect(row.start) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val time = if (ticking) (now - row.start).coerceAtLeast(0) else row.duration ?: return
    Text(executionDuration(time), fontFamily = InfinityMonospace, fontSize = 11.sp, lineHeight = 16.sp,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExecutionDetails(
    row: ExecutionRecord, activity: AgentActivityState?, origin: String, stamp: String?,
    accent: Color, onLocate: (ExecutionRecord) -> Unit, onOpenLog: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalPlatformUiActions.current
    val running = row.status == ExecutionStatus.RUNNING
    val job = row.job?.takeIf { activity != null && it.sessionId == activity.access.sessionId && activity.access.jobs != null }
    val task = row.schedule?.takeIf { activity != null && it.sessionId == activity.access.sessionId && activity.access.schedules != null }
    val live = if (running && !row.background && row.liveKey != null) rememberRunningToolLiveState(row.liveKey) else null
    val stoppable = live?.snapshot?.let { it.stoppable && !it.stopRequested } == true
    val canStop = running && (job?.state?.isTerminal == false || stoppable)
    var stopping by remember(row.id, row.liveKey, job?.id, canStop) { mutableStateOf(false) }
    var copied by remember(row.command) { mutableStateOf(false) }
    if (copied) LaunchedEffect(Unit) { delay(1500); copied = false }
    Column(
        Modifier.fillMaxWidth().padding(start = 11.dp, end = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        val main = row.agent ?: stringResource(Res.string.execution_main)
        InfinityMetaLine(
            listOfNotNull(main, row.host, origin, row.schedule?.let { triggerText(it.trigger) }, stamp),
            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
        )
        if (row.command.isNotBlank()) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(colors.surface.copy(.8f)).padding(10.dp)) {
                SelectionContainer {
                    Text(row.command, fontFamily = InfinityMonospace, fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurface)
                }
            }
        }
        if (live != null) EmbeddedToolLiveOutput(live.snapshot)
        else if (activity != null && job != null && running && !job.state.isTerminal) activity.access.liveOutput(job)
        row.output?.takeIf { it.isNotBlank() }?.let { ExecutionOutput(it, ExecutionFilter.ERRORS.accepts(row), onOpenLog) }
        val exit = row.exitCode?.let { stringResource(Res.string.agent_jobs_exit_badge, it) }
        val next = row.schedule?.takeIf { it.enabled }?.nextFireAtMillis?.let {
            val now = activity?.nowMillis ?: System.currentTimeMillis()
            if (it <= now) stringResource(Res.string.agent_schedules_due)
            else stringResource(Res.string.agent_schedules_next, fireTimeLabel(it, now))
        }
        val status = if (live?.snapshot?.stopRequested == true) stringResource(Res.string.chat_tool_live_stopping)
            else row.status.executionLabel()
        InfinityMetaLine(
            listOfNotNull(exit, status, next), style = MaterialTheme.typography.labelMedium, color = accent,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val compact = InfinityButtonSize.Compact
            if (live != null && !live.snapshot.stopRequested) live.onMoveToBackground?.let { move ->
                InfinityButton(stringResource(Res.string.exec_steer_move_to_background), move, size = compact)
            }
            if (canStop) InfinityButton(stringResource(Res.string.chat_tool_live_stop), { stopping = true }, size = compact)
            if (task != null && activity != null) {
                InfinityButton(
                    stringResource(if (task.enabled) Res.string.execution_pause else Res.string.execution_resume),
                    { activity.onToggleSchedule(task.id, !task.enabled) }, size = compact,
                )
            }
            if (activity != null) job?.logWorkspacePath?.takeIf { it.isNotBlank() }?.let { path ->
                InfinityButton(
                    stringResource(Res.string.agent_jobs_open_log), { activity.access.onOpenLog(path) }, size = compact,
                )
            }
            if (row.command.isNotBlank() && !row.tool && !row.isPlan) {
                InfinityIconButton(
                    if (copied) Icons.Rounded.Done else Icons.Rounded.ContentCopy,
                    stringResource(if (copied) Res.string.execution_copied else Res.string.execution_copy),
                    { clipboard.copyToClipboard(row.command); copied = true }, size = InfinityIconButtonSize.Compact,
                )
            }
            if (row.userMessageId != null) {
                InfinityIconButton(
                    Icons.Rounded.MyLocation, stringResource(Res.string.execution_locate),
                    { onLocate(row) }, size = InfinityIconButtonSize.Compact,
                )
            }
        }
    }
    if (stopping && canStop) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.execution_stop_title), message = row.title,
            confirmText = stringResource(Res.string.chat_tool_live_stop), isDestructive = true,
            onCancel = { stopping = false },
            onConfirm = {
                stopping = false
                if (stoppable) live?.onStop?.invoke() else if (job != null) activity?.onStop?.invoke(job.id)
            },
        )
    }
}

@Composable
private fun ExecutionOutput(text: String, failed: Boolean, onOpenLog: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val duration = if (rememberAnimationsEnabled()) 165 else 0
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.onSurface.copy(.035f))) {
        Row(
            Modifier.fillMaxWidth().infinityPointerHand().clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(if (failed) Res.string.execution_error_output else Res.string.execution_output),
                Modifier.weight(1f), fontSize = 12.sp, color = colors.onSurfaceVariant,
            )
            InfinityIconButton(
                Icons.Rounded.OpenInFull, inspectorWords("查看日志", "View log"), onOpenLog,
                size = InfinityIconButtonSize.Compact,
            )
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                stringResource(if (expanded) Res.string.execution_collapse else Res.string.execution_expand),
                Modifier.size(16.dp), tint = colors.onSurfaceVariant,
            )
        }
        SelectionContainer {
            Text(
                if (expanded) text else text.trimEnd().substringAfterLast('\n'),
                Modifier.padding(start = 9.dp, end = 8.dp, bottom = 8.dp).animateContentSize(tween(duration)),
                fontSize = 11.sp, lineHeight = 16.sp, fontFamily = InfinityMonospace,
                color = if (failed) colors.error else colors.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
