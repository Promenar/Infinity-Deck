package com.promenar.infinity.ui.library

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.storage.RemoteTransferDirection.*
import com.promenar.infinity.domain.storage.RemoteTransferState.*
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.usageColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

internal fun RemoteTransferTask.routeLabels(device: String, cache: String): Pair<String, String> {
    val remote = if (hostAlias.isBlank()) mountVirtualPath else "$hostAlias:$remoteFullPath"
    val source = sourceLabel.ifBlank { if (direction == UPLOAD) device else remote }
    val target = targetLabel.ifBlank {
        when (direction) {
            UPLOAD -> remote
            DOWNLOAD -> localTargetPath?.takeIf { it.isNotBlank() } ?: device
            PREVIEW_CACHE -> cache
        }
    }
    return source to target
}

private fun RemoteTransferTask.label(): StringResource = when (state) {
    QUEUED -> Res.string.sftp_transfers_state_queued
    PREFLIGHT -> Res.string.sftp_transfers_state_preflight
    TRANSFERRING -> when (direction) {
        UPLOAD -> Res.string.sftp_transfers_state_uploading
        DOWNLOAD -> Res.string.sftp_transfers_state_downloading
        PREVIEW_CACHE -> Res.string.sftp_transfers_state_caching
    }
    VERIFYING -> Res.string.transfer_stream_verified
    COMMITTING -> Res.string.sftp_transfers_state_committing
    PAUSING -> Res.string.sftp_transfers_state_pausing
    PAUSED -> Res.string.sftp_transfers_state_paused
    CANCELLING -> Res.string.sftp_transfers_state_cancelling
    CANCELLED -> Res.string.sftp_transfers_state_cancelled
    FAILED -> Res.string.transfer_stream_failed
    RECONCILING -> Res.string.sftp_transfers_state_reconciling
    SUCCEEDED -> when (direction) {
        UPLOAD -> Res.string.sftp_transfers_state_succeeded_archive
        DOWNLOAD -> Res.string.sftp_transfers_state_succeeded_download
        PREVIEW_CACHE -> Res.string.sftp_transfers_state_succeeded_cache
    }
}

private val RemoteTransferTask.symbol: ImageVector get() = when (state) {
    PAUSED, PAUSING -> Icons.Rounded.Pause
    FAILED -> Icons.Rounded.ErrorOutline
    VERIFYING, COMMITTING -> Icons.Rounded.VerifiedUser
    SUCCEEDED -> Icons.Rounded.Check
    CANCELLED, CANCELLING -> Icons.Rounded.Close
    QUEUED, PREFLIGHT, RECONCILING -> Icons.Rounded.Schedule
    TRANSFERRING -> if (direction == UPLOAD) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward
}

@Composable
private fun TransferButtons(task: RemoteTransferTask, execute: (TransferAction) -> Unit) {
    @Composable fun TaskButton(icon: ImageVector, label: StringResource, action: TransferOp, primary: Boolean = false) {
        InfinityIconButton(
            onClick = { execute(TransferAction(action, listOf(task))) },
            contentDescription = stringResource(label),
            variant = if (primary) InfinityIconButtonVariant.Surface else InfinityIconButtonVariant.Ghost,
            size = InfinityIconButtonSize.Compact,
        ) {
            Icon(icon, null, Modifier.size(17.dp),
                if (primary) MaterialTheme.usageColors.input else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(Modifier.width(96.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
        when (task.state) {
            QUEUED, PREFLIGHT, TRANSFERRING, PAUSED -> {
                if (task.state == PAUSED) TaskButton(Icons.Rounded.PlayArrow, Res.string.sftp_transfers_action_resume, TransferOp.Resume, true)
                else TaskButton(Icons.Rounded.Pause, Res.string.sftp_transfers_action_pause, TransferOp.Pause, true)
                TaskButton(Icons.Rounded.Close, Res.string.transfer_stream_cancel, TransferOp.Cancel)
            }
            VERIFYING -> TaskButton(Icons.Rounded.Close, Res.string.transfer_stream_cancel, TransferOp.Cancel)
            FAILED -> {
                if (task.canResume) TaskButton(Icons.Rounded.Refresh, Res.string.sftp_transfers_action_retry, TransferOp.Retry, true)
                TaskButton(Icons.Rounded.DeleteOutline, Res.string.sftp_transfers_action_abandon, TransferOp.Discard)
            }
            SUCCEEDED, CANCELLED -> {
                if (!task.receipt?.sha256.isNullOrBlank()) {
                    TaskButton(Icons.Rounded.ContentCopy, Res.string.sftp_transfers_action_copy_sha, TransferOp.Copy, true)
                }
                TaskButton(Icons.Rounded.DeleteOutline, Res.string.sftp_transfers_action_remove, TransferOp.Remove)
            }
            RECONCILING -> if (task.errorCode != null) {
                TaskButton(Icons.Rounded.Refresh, Res.string.transfer_stream_retry, TransferOp.Retry, true)
            }
            else -> Unit
        }
    }
}

@Composable
private fun TransferText(
    text: String, color: Color, modifier: Modifier = Modifier, size: Int = 12, strong: Boolean = false,
) {
    Text(text, modifier, color = color, fontSize = size.sp, lineHeight = (size + 4).sp,
        fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"))
}

@Composable
internal fun TransferTaskRow(
    task: RemoteTransferTask, expanded: Boolean, layout: TransferLayout,
    onExpand: () -> Unit, execute: (TransferAction) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val colors = MaterialTheme.usageColors
    val muted = scheme.onSurfaceVariant
    val state = task.state
    val color = when (state) {
        FAILED -> scheme.error
        PAUSED, PAUSING -> domain.warning
        VERIFYING, SUCCEEDED, COMMITTING -> domain.success
        TRANSFERRING -> if (task.direction == UPLOAD) colors.output else colors.input
        else -> muted
    }
    val progress = transferProgressFraction(task.bytesTransferred, task.bytesTotal)
    val showBar = progress != null && state in listOf(TRANSFERRING, VERIFYING, PAUSED, PAUSING, FAILED)
    val percentage = if (progress != null && showBar && state != VERIFYING) {
        String.format(Locale.ROOT, "  %.1f%%", progress * 100)
    } else ""
    val label = stringResource(task.label()) + percentage
    val (source, target) = task.routeLabels(
        stringResource(Res.string.transfer_stream_device), stringResource(Res.string.transfer_stream_cache),
    )
    val bytes = when {
        state == SUCCEEDED -> formatFileSize(task.receipt?.sizeBytes ?: task.bytesTotal)
        task.bytesTotal <= 0L -> stringResource(Res.string.transfer_stream_unknown)
        else -> formatFileSize(task.bytesTransferred) + " / " + formatFileSize(task.bytesTotal)
    }
    val eta = task.etaSeconds?.takeIf { state == TRANSFERRING && it in 1L..Int.MAX_VALUE.toLong() }?.let {
        if (it < 60) stringResource(Res.string.sftp_transfers_eta_seconds, it.toInt())
        else stringResource(Res.string.sftp_transfers_eta_minutes, (it / 60).toInt(), (it % 60).toInt())
    }
    val speed = if (state == TRANSFERRING) formatTransferSpeed(task.bytesPerSecond) else null
    val info = when (state) {
        VERIFYING -> stringResource(Res.string.sftp_transfers_verifying_desc)
        PAUSED -> if (task.canResume) stringResource(Res.string.transfer_stream_paused_note) else ""
        FAILED -> task.errorMessage ?: task.errorCode ?: stringResource(Res.string.transfer_stream_failure)
        RECONCILING -> task.errorMessage ?: task.errorCode.orEmpty()
        SUCCEEDED -> task.receipt?.sha256?.let { "SHA-256  " + shortSha256(it) }.orEmpty()
        else -> listOfNotNull(speed, eta).joinToString("  ·  ")
    }
    val wide = layout.wide
    val spread = layout.separation
    val gap = if (wide) (8f + 8f * spread).dp else 0.dp
    val large = LocalDensity.current.fontScale > 1.16f
    val motion = rememberAnimationsEnabled()
    val subColor = if (state == FAILED) color else muted

    @Composable fun Title(modifier: Modifier) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size((28f + 5f * spread).dp).background(color.copy(alpha = .105f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(task.symbol, null, Modifier.size(19.dp), color)
            }
            Spacer(Modifier.width((8f + 3f * spread).dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(task.fileName, Modifier.weight(1f, fill = false), color = scheme.onSurface, fontSize = 15.sp,
                        lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                        overflow = TextOverflow.MiddleEllipsis)
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null,
                        Modifier.padding(start = 3.dp).size(14.dp), muted)
                }
                Text("$source  →  $target", Modifier.padding(top = 3.dp), color = muted, fontSize = 12.sp,
                    lineHeight = 16.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.MiddleEllipsis)
            }
        }
    }

    @Composable fun Track() {
        // 文件传完、校验、提交和回执共用同一行高。没有进度的阶段保留轨道位置。
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (showBar) {
                InfinityLinearProgressIndicator({ progress }, Modifier.fillMaxSize().clip(CircleShape),
                    color = color, trackColor = scheme.outlineVariant.copy(alpha = .55f))
            }
        }
    }

    val expandLabel = stringResource(if (expanded) Res.string.transfer_stream_collapse else Res.string.transfer_stream_expand)
    Column(Modifier.fillMaxWidth().testTag("transfer_card_${task.id}").clip(RoundedCornerShape(10.dp))
        .background(if (expanded) colors.panel else Color.Transparent).infinityPointerHand()
        .clickable(role = Role.Button, onClickLabel = expandLabel, onClick = onExpand)
        .padding(vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap)) {
            Title(Modifier.weight(1.46f - .16f * spread))
            if (wide) {
                Column(Modifier.weight(1f)) {
                    val spacing = (2f + 3f * spread).dp
                    TransferText(label, color, strong = true)
                    Spacer(Modifier.height(spacing))
                    Track()
                    Spacer(Modifier.height(spacing))
                    if (spread < 1f) {
                        val line = if (state == SUCCEEDED && task.receipt != null) shortSha256(task.receipt.sha256)
                            else speed ?: info.ifBlank { " " }
                        Box(Modifier.fillMaxWidth().height((17f * (1f - spread)).dp)
                            .graphicsLayer { alpha = (1f - spread * 1.85f).coerceIn(0f, 1f) }) {
                            TransferText(line, subColor, Modifier.requiredHeight(15.dp), size = 11)
                        }
                    }
                    TransferText(bytes, muted, size = if (spread < .5f) 11 else 12)
                }
                val rateWidth = (124f + 44f * layout.extra).dp
                val slotWidth = (rateWidth + gap) * spread - gap
                if (slotWidth > 0.dp) {
                    // 先分出空隙，列宽足够后再显现数值，过渡中不向进度条绘制。
                    Box(Modifier.width(slotWidth).clipToBounds()) {
                        if (spread > .70f) Column(Modifier.fillMaxWidth()
                            .graphicsLayer(alpha = ((spread - .70f) / .30f).coerceIn(0f, 1f))) {
                            if (speed != null) {
                                TransferText(speed, color, size = 14, strong = true)
                                TransferText(eta.orEmpty(), muted)
                            } else if (state == SUCCEEDED && task.receipt != null) {
                                TransferText("SHA-256", muted)
                                TransferText(shortSha256(task.receipt.sha256), scheme.onSurface)
                            } else TransferText(info, subColor)
                        }
                    }
                }
            }
            if (!large) TransferButtons(task, execute)
        }
        if (!wide) {
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TransferText(label, color, Modifier.weight(1f), strong = true)
                TransferText(bytes, muted, Modifier.widthIn(max = if (large) 158.dp else 182.dp))
            }
            Spacer(Modifier.height(6.dp))
            Track()
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TransferText(info.ifBlank { " " }, subColor, Modifier.weight(1f))
                if (large) TransferButtons(task, execute)
            }
        }
        AnimatedVisibility(expanded,
            enter = if (motion) expandVertically(tween(210), expandFrom = Alignment.Top) + fadeIn() else EnterTransition.None,
            exit = if (motion) shrinkVertically(tween(180), shrinkTowards = Alignment.Top) + fadeOut() else ExitTransition.None) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceContainerHigh).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable fun Entry(name: String, value: String) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(name, Modifier.width(86.dp), color = muted, style = MaterialTheme.typography.bodySmall)
                        Text(value, Modifier.weight(1f), color = scheme.onSurface, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Entry(stringResource(Res.string.transfer_stream_file), task.fileName)
                Entry(stringResource(Res.string.transfer_stream_source), source)
                Entry(stringResource(Res.string.transfer_stream_target), target)
                Entry(stringResource(Res.string.transfer_stream_path), task.remoteFullPath)
                Entry(stringResource(Res.string.transfer_stream_bytes), bytes)
                Entry(stringResource(Res.string.transfer_stream_status), if (info.isBlank() || state == SUCCEEDED || speed != null)
                    label else "$label  ·  $info")
                if (speed != null) Entry(stringResource(Res.string.sync_transfer_metric_rate), info)
                task.receipt?.let { Entry("SHA-256", it.sha256) }
            }
        }
    }
}
