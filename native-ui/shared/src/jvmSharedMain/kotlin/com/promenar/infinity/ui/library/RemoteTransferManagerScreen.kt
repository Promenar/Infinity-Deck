package com.promenar.infinity.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.RemoteTransferState
import com.promenar.infinity.domain.storage.RemoteTransferSummary
import com.promenar.infinity.domain.storage.RemoteTransferTask
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.library_transfers_active_summary
import com.promenar.infinity.resources.library_transfers_idle_summary
import com.promenar.infinity.resources.library_transfers_paused_summary
import com.promenar.infinity.resources.sftp_transfers_action_abandon
import com.promenar.infinity.resources.sftp_transfers_action_cancel
import com.promenar.infinity.resources.sftp_transfers_action_clear_finished
import com.promenar.infinity.resources.sftp_transfers_action_copy_sha
import com.promenar.infinity.resources.sftp_transfers_action_pause
import com.promenar.infinity.resources.sftp_transfers_action_remove
import com.promenar.infinity.resources.sftp_transfers_action_resume
import com.promenar.infinity.resources.sftp_transfers_action_retry
import com.promenar.infinity.resources.sftp_transfers_empty
import com.promenar.infinity.resources.sftp_transfers_empty_filter
import com.promenar.infinity.resources.sftp_transfers_eta_minutes
import com.promenar.infinity.resources.sftp_transfers_eta_seconds
import com.promenar.infinity.resources.sftp_transfers_filter_active
import com.promenar.infinity.resources.sftp_transfers_filter_all
import com.promenar.infinity.resources.sftp_transfers_filter_completed
import com.promenar.infinity.resources.sftp_transfers_filter_failed
import com.promenar.infinity.resources.sftp_transfers_filter_paused
import com.promenar.infinity.resources.sftp_transfers_pause_all
import com.promenar.infinity.resources.sftp_transfers_paused_resumable
import com.promenar.infinity.resources.sftp_transfers_resume_all
import com.promenar.infinity.resources.sftp_transfers_sha_copied
import com.promenar.infinity.resources.sftp_transfers_state_caching
import com.promenar.infinity.resources.sftp_transfers_state_cancelled
import com.promenar.infinity.resources.sftp_transfers_state_cancelling
import com.promenar.infinity.resources.sftp_transfers_state_committing
import com.promenar.infinity.resources.sftp_transfers_state_downloading
import com.promenar.infinity.resources.sftp_transfers_state_failed
import com.promenar.infinity.resources.sftp_transfers_state_paused
import com.promenar.infinity.resources.sftp_transfers_state_pausing
import com.promenar.infinity.resources.sftp_transfers_state_preflight
import com.promenar.infinity.resources.sftp_transfers_state_queued
import com.promenar.infinity.resources.sftp_transfers_state_reconciling
import com.promenar.infinity.resources.sftp_transfers_state_succeeded_archive
import com.promenar.infinity.resources.sftp_transfers_state_succeeded_cache
import com.promenar.infinity.resources.sftp_transfers_state_succeeded_download
import com.promenar.infinity.resources.sftp_transfers_state_uploading
import com.promenar.infinity.resources.sftp_transfers_state_verifying
import com.promenar.infinity.resources.sftp_transfers_title
import com.promenar.infinity.resources.sftp_transfers_verifying_desc
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityFilterChip
import com.promenar.infinity.ui.common.InfinityLinearProgressIndicator
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.infinityPointerHand
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.common.resolveInfinityButtonSpec
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 传输管理页面的状态筛选维度。 */
internal enum class RemoteTransferFilter {
    ALL,
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED,
}

internal fun RemoteTransferState.isActiveTransfer(): Boolean = this in setOf(
    RemoteTransferState.QUEUED,
    RemoteTransferState.PREFLIGHT,
    RemoteTransferState.TRANSFERRING,
    RemoteTransferState.VERIFYING,
    RemoteTransferState.COMMITTING,
    RemoteTransferState.PAUSING,
    RemoteTransferState.CANCELLING,
    RemoteTransferState.RECONCILING,
)

internal fun RemoteTransferState.isFinishedTransfer(): Boolean = this in setOf(
    RemoteTransferState.SUCCEEDED,
    RemoteTransferState.FAILED,
    RemoteTransferState.CANCELLED,
)

internal fun filterRemoteTransfers(
    tasks: List<RemoteTransferTask>,
    filter: RemoteTransferFilter,
): List<RemoteTransferTask> = when (filter) {
    RemoteTransferFilter.ALL -> tasks
    RemoteTransferFilter.ACTIVE -> tasks.filter { it.state.isActiveTransfer() }
    RemoteTransferFilter.PAUSED -> tasks.filter { it.state == RemoteTransferState.PAUSED }
    RemoteTransferFilter.COMPLETED -> tasks.filter { it.state == RemoteTransferState.SUCCEEDED }
    RemoteTransferFilter.FAILED -> tasks.filter { it.state == RemoteTransferState.FAILED || it.state == RemoteTransferState.CANCELLED }
}

internal data class RemoteTransferFilterCounts(
    val all: Int,
    val active: Int,
    val paused: Int,
    val completed: Int,
    val failed: Int,
)

internal fun computeRemoteTransferFilterCounts(tasks: List<RemoteTransferTask>): RemoteTransferFilterCounts =
    RemoteTransferFilterCounts(
        all = tasks.size,
        active = tasks.count { it.state.isActiveTransfer() },
        paused = tasks.count { it.state == RemoteTransferState.PAUSED },
        completed = tasks.count { it.state == RemoteTransferState.SUCCEEDED },
        failed = tasks.count { it.state == RemoteTransferState.FAILED || it.state == RemoteTransferState.CANCELLED },
    )

internal fun transferProgressFraction(bytesTransferred: Long, bytesTotal: Long): Float? {
    if (bytesTotal <= 0L) return null
    return (bytesTransferred.toDouble() / bytesTotal.toDouble()).toFloat().coerceIn(0f, 1f)
}

internal fun formatTransferSpeed(bytesPerSecond: Long): String? =
    if (bytesPerSecond <= 0L) null else "${formatFileSize(bytesPerSecond)}/s"

internal fun shortSha256(sha: String): String =
    if (sha.length <= 16) sha else "${sha.take(8)}…${sha.takeLast(4)}"

/** 资料顶栏与远程浏览器顶栏共用的传输管理圆形图标按钮（含活跃数量角标）。 */
@Composable
internal fun RemoteTransferHeaderButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(Res.string.sftp_transfers_title)
    val spec = resolveInfinityButtonSpec(InfinityButtonVariant.Surface, enabled = true)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(InfinitySpacing.MinimumTouchTarget)
            .infinityPointerHand()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .testTag("library_header_transfers"),
        contentAlignment = Alignment.Center,
    ) {
        BadgedBox(
            badge = {
                if (activeCount > 0) {
                    Badge(containerColor = scheme.primary, contentColor = scheme.onPrimary) {
                        Text(activeCount.toString())
                    }
                }
            },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(spec.fill)
                    .then(
                        if (spec.borderWidth > 0.dp && spec.borderColor.alpha > 0f) {
                            Modifier.border(spec.borderWidth, spec.borderColor, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .pressFeedback(interaction, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    tint = spec.content,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/** 资料库内嵌的专用传输管理页面（宽屏双栏右列 & 窄屏单栏整页共用）。 */
@Composable
internal fun LibraryTransfersPage(
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
    controller: RemoteTransferController? = null,
) {
    val transferController = controller ?: resolveDefaultRemoteTransferController() ?: return
    val tasks by transferController.tasks.collectAsStateWithLifecycle()
    val summary by transferController.summary.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    val shaCopiedText = stringResource(Res.string.sftp_transfers_sha_copied)

    LibraryPageFrame(
        title = stringResource(Res.string.sftp_transfers_title),
        leading = leading,
        crumbs = crumbs,
        modifier = Modifier.testTag(LibraryTags.page("transfers")),
        meta = {
            val segments = transferHeaderMetaSegments(summary)
            if (segments.isNotEmpty()) {
                InfinityMetaLine(
                    segments = segments,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        actions = {
            when {
                summary.activeCount > 0 -> InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_pause_all),
                    icon = Icons.Rounded.Pause,
                    onClick = { scope.launch { transferController.pauseAll() } },
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                    modifier = Modifier.padding(end = InfinitySpacing.Small).testTag("transfers_pause_all"),
                )
                summary.pausedCount > 0 -> InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_resume_all),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { scope.launch { transferController.resumeAll() } },
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                    modifier = Modifier.padding(end = InfinitySpacing.Small).testTag("transfers_resume_all"),
                )
            }
        },
    ) { padding ->
        RemoteTransferManagerList(
            tasks = tasks,
            contentPadding = padding,
            onPause = { id -> scope.launch { transferController.pause(id) } },
            onResume = { id -> scope.launch { transferController.resume(id) } },
            onCancel = { id -> scope.launch { transferController.cancel(id) } },
            onRetry = { id -> scope.launch { transferController.retry(id) } },
            onRemove = { id -> scope.launch { transferController.remove(id) } },
            onCopySha = { sha ->
                uiActions.copyToClipboard(sha)
                noticeController?.show(InfinityNoticeSeverity.SUCCESS, shaCopiedText)
            },
            onClearFinished = { scope.launch { transferController.clearFinished() } },
        )
    }
}

@Composable
private fun transferHeaderMetaSegments(summary: RemoteTransferSummary): List<String> {
    val segments = mutableListOf<String>()
    if (summary.activeCount > 0) segments.add(stringResource(Res.string.library_transfers_active_summary, summary.activeCount))
    if (summary.pausedCount > 0) segments.add(stringResource(Res.string.library_transfers_paused_summary, summary.pausedCount))
    val speed = formatTransferSpeed(summary.aggregateBytesPerSecond)
    if (speed != null) segments.add(speed)
    if (segments.isEmpty()) segments.add(stringResource(Res.string.library_transfers_idle_summary))
    return segments
}

@Composable
internal fun RemoteTransferManagerList(
    tasks: List<RemoteTransferTask>,
    contentPadding: PaddingValues,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRemove: (String) -> Unit,
    onCopySha: (String) -> Unit,
    onClearFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(RemoteTransferFilter.ALL) }
    val counts = remember(tasks) { computeRemoteTransferFilterCounts(tasks) }
    val visible = remember(tasks, selectedFilter) { filterRemoteTransfers(tasks, selectedFilter) }
    val hasFinished = counts.completed > 0 || counts.failed > 0

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("remote_transfer_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        item(key = "filters") {
            InfinityTagScrollRow(spacing = 8.dp) {
                TransferFilterChipPill(
                    text = stringResource(Res.string.sftp_transfers_filter_all, counts.all),
                    selected = selectedFilter == RemoteTransferFilter.ALL,
                    onClick = { selectedFilter = RemoteTransferFilter.ALL },
                )
                TransferFilterChipPill(
                    text = stringResource(Res.string.sftp_transfers_filter_active, counts.active),
                    selected = selectedFilter == RemoteTransferFilter.ACTIVE,
                    onClick = { selectedFilter = RemoteTransferFilter.ACTIVE },
                )
                TransferFilterChipPill(
                    text = stringResource(Res.string.sftp_transfers_filter_paused, counts.paused),
                    selected = selectedFilter == RemoteTransferFilter.PAUSED,
                    onClick = { selectedFilter = RemoteTransferFilter.PAUSED },
                )
                TransferFilterChipPill(
                    text = stringResource(Res.string.sftp_transfers_filter_completed, counts.completed),
                    selected = selectedFilter == RemoteTransferFilter.COMPLETED,
                    onClick = { selectedFilter = RemoteTransferFilter.COMPLETED },
                )
                TransferFilterChipPill(
                    text = stringResource(Res.string.sftp_transfers_filter_failed, counts.failed),
                    selected = selectedFilter == RemoteTransferFilter.FAILED,
                    onClick = { selectedFilter = RemoteTransferFilter.FAILED },
                )
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty") {
                LibraryEmptyText(
                    stringResource(
                        if (tasks.isEmpty()) Res.string.sftp_transfers_empty else Res.string.sftp_transfers_empty_filter,
                    ),
                )
            }
        }
        items(visible, key = { it.id }) { task ->
            RemoteTransferTaskCard(
                task = task,
                onPause = { onPause(task.id) },
                onResume = { onResume(task.id) },
                onCancel = { onCancel(task.id) },
                onRetry = { onRetry(task.id) },
                onRemove = { onRemove(task.id) },
                onCopySha = { task.receipt?.sha256?.let(onCopySha) },
                modifier = Modifier.animateItem(),
            )
        }
        if (hasFinished) {
            item(key = "clear-finished") {
                Box(Modifier.fillMaxWidth().padding(vertical = InfinitySpacing.Small)) {
                    InfinityPillButton(
                        text = stringResource(Res.string.sftp_transfers_action_clear_finished),
                        icon = Icons.Rounded.CleaningServices,
                        onClick = onClearFinished,
                        tone = InfinityPillTone.NEUTRAL,
                        modifier = Modifier.fillMaxWidth().testTag("transfers_clear_finished"),
                    )
                }
            }
        }
    }
}

@Composable
private fun TransferFilterChipPill(text: String, selected: Boolean, onClick: () -> Unit) {
    InfinityFilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = CircleShape,
        showSelectedCheck = false,
    )
}

@Composable
private fun RemoteTransferTaskCard(
    task: RemoteTransferTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onCopySha: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors

    val (statusLabel, statusTone) = transferStatusPresentation(task)
    val directionIcon = when {
        task.state == RemoteTransferState.SUCCEEDED -> Icons.Rounded.CheckCircle
        task.state == RemoteTransferState.FAILED -> Icons.Rounded.ErrorOutline
        task.state == RemoteTransferState.VERIFYING -> Icons.Rounded.VerifiedUser
        task.direction == RemoteTransferDirection.UPLOAD -> Icons.Rounded.CloudUpload
        else -> Icons.Rounded.CloudDownload
    }
    val dark = domain.isDark
    val fillAlpha = if (dark) 0.11f else 0.07f
    val borderAlpha = if (dark) 0.28f else 0.24f
    val errorAccent = if (dark) domain.ragError else scheme.error
    // 语义图标徽章采用低饱和微染底 + 0.75dp 发丝线，避免实底警示/错误块刺眼。
    val (iconBg, iconBorder, iconTint) = when (statusTone) {
        ProductionTone.SUCCESS -> Triple(
            domain.success.copy(alpha = fillAlpha),
            domain.success.copy(alpha = borderAlpha),
            domain.success,
        )
        ProductionTone.WARNING -> Triple(
            domain.warning.copy(alpha = fillAlpha),
            domain.warning.copy(alpha = borderAlpha),
            domain.warning,
        )
        ProductionTone.ERROR -> Triple(
            errorAccent.copy(alpha = fillAlpha),
            errorAccent.copy(alpha = borderAlpha),
            errorAccent,
        )
        ProductionTone.INFO -> Triple(
            domain.info.copy(alpha = fillAlpha),
            domain.info.copy(alpha = borderAlpha),
            domain.info,
        )
        ProductionTone.NEUTRAL -> Triple(
            scheme.surfaceContainerHigh,
            scheme.outlineVariant.copy(alpha = 0.45f),
            scheme.onSurfaceVariant,
        )
    }
    val route = remember(task.sourceLabel, task.targetLabel, task.hostAlias, task.remoteFullPath) {
        val left = task.sourceLabel.ifBlank { task.mountVirtualPath }
        val right = task.targetLabel.ifBlank { "${task.hostAlias}:${task.remoteFullPath}" }
        "$left → $right"
    }
    val progress = transferProgressFraction(task.bytesTransferred, task.bytesTotal)
    val showProgressBar = task.state != RemoteTransferState.SUCCEEDED && task.state != RemoteTransferState.CANCELLED
    val progressColor = when (statusTone) {
        ProductionTone.ERROR -> errorAccent
        ProductionTone.WARNING -> domain.warning
        else -> scheme.primary
    }

    Surface(
        shape = InfinityShapeTokens.ListGroup,
        color = scheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().testTag("transfer_card_${task.id}"),
    ) {
        Column(
            modifier = Modifier.padding(InfinitySpacing.Large),
            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconBg)
                        .border(0.75.dp, iconBorder, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(directionIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfinityScrollingLine(Modifier.weight(1f)) {
                            Text(
                                text = task.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        ProductionStatusChip(statusLabel, statusTone)
                    }
                    InfinityScrollingLine(Modifier.fillMaxWidth(), alignEnd = true) {
                        Text(
                            text = route,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (showProgressBar) {
                if (progress != null) {
                    InfinityLinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = progressColor,
                    )
                } else if (task.state.isActiveTransfer()) {
                    InfinityLinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = progressColor,
                    )
                }
            }

            val inlineAction: (@Composable () -> Unit)? = when {
                task.state == RemoteTransferState.VERIFYING || task.state == RemoteTransferState.COMMITTING -> ({
                    InfinityButton(
                        text = stringResource(Res.string.sftp_transfers_action_cancel),
                        onClick = onCancel,
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Close,
                    )
                })
                task.state == RemoteTransferState.CANCELLED ||
                    (task.state == RemoteTransferState.SUCCEEDED && task.receipt == null) -> ({
                    InfinityButton(
                        text = stringResource(Res.string.sftp_transfers_action_remove),
                        onClick = onRemove,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.DeleteOutline,
                    )
                })
                task.state == RemoteTransferState.FAILED && !task.canResume -> ({
                    InfinityButton(
                        text = stringResource(Res.string.sftp_transfers_action_abandon),
                        onClick = onRemove,
                        variant = InfinityButtonVariant.DestructiveSurface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.DeleteOutline,
                    )
                })
                else -> null
            }

            val isFailed = task.state == RemoteTransferState.FAILED
            val detailSegments = transferDetailSegments(task)
            if (isFailed) {
                Surface(
                    shape = InfinityShapeTokens.Medium,
                    color = errorAccent.copy(alpha = fillAlpha),
                    contentColor = scheme.onSurface,
                    border = BorderStroke(0.75.dp, errorAccent.copy(alpha = borderAlpha)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = errorAccent,
                            modifier = Modifier.size(17.dp),
                        )
                        InfinityMetaLine(
                            segments = detailSegments,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface,
                            maxLines = 3,
                            modifier = Modifier.weight(1f),
                        )
                        inlineAction?.invoke()
                    }
                }
                if (inlineAction == null) {
                    TransferTaskActions(
                        task = task,
                        onPause = onPause,
                        onResume = onResume,
                        onCancel = onCancel,
                        onRetry = onRetry,
                        onRemove = onRemove,
                        onCopySha = onCopySha,
                    )
                }
            } else if (inlineAction != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Small),
                ) {
                    InfinityScrollingLine(Modifier.weight(1f)) {
                        InfinityMetaLine(
                            segments = detailSegments,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    inlineAction()
                }
            } else {
                InfinityScrollingLine(Modifier.fillMaxWidth()) {
                    InfinityMetaLine(
                        segments = detailSegments,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                TransferTaskActions(
                    task = task,
                    onPause = onPause,
                    onResume = onResume,
                    onCancel = onCancel,
                    onRetry = onRetry,
                    onRemove = onRemove,
                    onCopySha = onCopySha,
                )
            }
        }
    }
}

@Composable
private fun transferStatusPresentation(task: RemoteTransferTask): Pair<String, ProductionTone> = when (task.state) {
    RemoteTransferState.QUEUED -> stringResource(Res.string.sftp_transfers_state_queued) to ProductionTone.NEUTRAL
    RemoteTransferState.PREFLIGHT -> stringResource(Res.string.sftp_transfers_state_preflight) to ProductionTone.INFO
    RemoteTransferState.TRANSFERRING -> when (task.direction) {
        RemoteTransferDirection.UPLOAD -> stringResource(Res.string.sftp_transfers_state_uploading) to ProductionTone.INFO
        RemoteTransferDirection.DOWNLOAD -> stringResource(Res.string.sftp_transfers_state_downloading) to ProductionTone.INFO
        RemoteTransferDirection.PREVIEW_CACHE -> stringResource(Res.string.sftp_transfers_state_caching) to ProductionTone.INFO
    }
    RemoteTransferState.VERIFYING -> stringResource(Res.string.sftp_transfers_state_verifying) to ProductionTone.INFO
    RemoteTransferState.COMMITTING -> stringResource(Res.string.sftp_transfers_state_committing) to ProductionTone.INFO
    RemoteTransferState.PAUSING -> stringResource(Res.string.sftp_transfers_state_pausing) to ProductionTone.WARNING
    RemoteTransferState.PAUSED -> stringResource(Res.string.sftp_transfers_state_paused) to ProductionTone.WARNING
    RemoteTransferState.CANCELLING -> stringResource(Res.string.sftp_transfers_state_cancelling) to ProductionTone.WARNING
    RemoteTransferState.CANCELLED -> stringResource(Res.string.sftp_transfers_state_cancelled) to ProductionTone.NEUTRAL
    RemoteTransferState.SUCCEEDED -> when (task.direction) {
        RemoteTransferDirection.UPLOAD -> stringResource(Res.string.sftp_transfers_state_succeeded_archive) to ProductionTone.SUCCESS
        RemoteTransferDirection.DOWNLOAD -> stringResource(Res.string.sftp_transfers_state_succeeded_download) to ProductionTone.SUCCESS
        RemoteTransferDirection.PREVIEW_CACHE -> stringResource(Res.string.sftp_transfers_state_succeeded_cache) to ProductionTone.SUCCESS
    }
    RemoteTransferState.FAILED -> stringResource(Res.string.sftp_transfers_state_failed) to ProductionTone.ERROR
    RemoteTransferState.RECONCILING -> stringResource(Res.string.sftp_transfers_state_reconciling) to ProductionTone.INFO
}

@Composable
private fun transferDetailSegments(task: RemoteTransferTask): List<String> {
    val pct = transferProgressFraction(task.bytesTransferred, task.bytesTotal)?.let { "${(it * 100).toInt()}%" }
    val sizePart = if (task.bytesTotal > 0L) {
        "${formatFileSize(task.bytesTransferred)} / ${formatFileSize(task.bytesTotal)}" + (pct?.let { " ($it)" } ?: "")
    } else {
        null
    }
    val speedPart = formatTransferSpeed(task.bytesPerSecond)
    val etaSeconds = task.etaSeconds?.takeIf { it > 0L }
    val etaPart = if (etaSeconds != null) {
        if (etaSeconds < 60L) stringResource(Res.string.sftp_transfers_eta_seconds, etaSeconds.toInt())
        else stringResource(Res.string.sftp_transfers_eta_minutes, (etaSeconds / 60L).toInt(), (etaSeconds % 60L).toInt())
    } else {
        null
    }
    return when (task.state) {
        RemoteTransferState.VERIFYING -> listOfNotNull(
            sizePart,
            stringResource(Res.string.sftp_transfers_verifying_desc),
        )
        RemoteTransferState.PAUSED -> listOfNotNull(
            stringResource(Res.string.sftp_transfers_paused_resumable),
            sizePart,
        )
        RemoteTransferState.SUCCEEDED -> {
            val receipt = task.receipt
            listOfNotNull(
                formatFileSize(receipt?.sizeBytes ?: task.bytesTotal),
                receipt?.sha256?.let(::shortSha256),
            )
        }
        RemoteTransferState.FAILED -> listOfNotNull(
            task.errorMessage ?: task.errorCode,
            sizePart,
        )
        else -> listOfNotNull(sizePart, speedPart, etaPart)
            .ifEmpty { listOf(stringResource(Res.string.sftp_transfers_state_queued)) }
    }
}

@Composable
private fun TransferTaskActions(
    task: RemoteTransferTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onCopySha: () -> Unit,
) {
    when (task.state) {
        RemoteTransferState.QUEUED,
        RemoteTransferState.PREFLIGHT,
        RemoteTransferState.TRANSFERRING,
        RemoteTransferState.RECONCILING,
        -> InfinityPillRow(reverseWhenStacked = false) {
            InfinityPillButton(
                text = stringResource(Res.string.sftp_transfers_action_pause),
                icon = Icons.Rounded.Pause,
                onClick = onPause,
                tone = InfinityPillTone.NEUTRAL,
                compact = true,
            )
            InfinityPillButton(
                text = stringResource(Res.string.sftp_transfers_action_cancel),
                icon = Icons.Rounded.Close,
                onClick = onCancel,
                tone = InfinityPillTone.DANGER,
                compact = true,
            )
        }

        RemoteTransferState.PAUSED -> InfinityPillRow(reverseWhenStacked = true) {
            InfinityPillButton(
                text = stringResource(Res.string.sftp_transfers_action_cancel),
                icon = Icons.Rounded.Close,
                onClick = onCancel,
                tone = InfinityPillTone.DANGER,
                compact = true,
            )
            InfinityPillButton(
                text = stringResource(Res.string.sftp_transfers_action_resume),
                icon = Icons.Rounded.PlayArrow,
                onClick = onResume,
                tone = InfinityPillTone.PRIMARY,
                compact = true,
            )
        }

        RemoteTransferState.SUCCEEDED -> if (task.receipt != null) {
            InfinityPillRow(reverseWhenStacked = false) {
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_action_copy_sha),
                    icon = Icons.Rounded.ContentCopy,
                    onClick = onCopySha,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_action_remove),
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = onRemove,
                    tone = InfinityPillTone.NEUTRAL,
                    compact = true,
                )
            }
        }

        RemoteTransferState.FAILED -> if (task.canResume) {
            InfinityPillRow(reverseWhenStacked = true) {
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_action_abandon),
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = onRemove,
                    tone = InfinityPillTone.DANGER,
                    compact = true,
                )
                InfinityPillButton(
                    text = stringResource(Res.string.sftp_transfers_action_retry),
                    icon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    tone = InfinityPillTone.PRIMARY,
                    compact = true,
                )
            }
        }

        RemoteTransferState.VERIFYING,
        RemoteTransferState.COMMITTING,
        RemoteTransferState.CANCELLED,
        RemoteTransferState.PAUSING,
        RemoteTransferState.CANCELLING,
        -> Unit
    }
}
