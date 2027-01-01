package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.domain.storage.RemoteTransferState.*
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.platformConfirmDialogProperties
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import com.promenar.infinity.ui.theme.usageColors
import kotlinx.coroutines.CancellationException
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


internal data class TransferLayout(val wide: Boolean, val separation: Float, val extra: Float)
internal enum class TransferOp { Pause, Resume, Cancel, Retry, Copy, Discard, Remove, Clear, PauseAll, ResumeAll }

internal data class TransferAction(val op: TransferOp, val targets: List<RemoteTransferTask> = emptyList())

internal fun transferClearTargets(tasks: List<RemoteTransferTask>, desktop: Boolean) =
    tasks.filter { it.state.isFinishedTransfer() && (!desktop || it.state != FAILED) }

@Composable
internal fun LibraryTransfersPage(
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
    controller: RemoteTransferController? = null,
) {
    val transfers = controller ?: resolveDefaultRemoteTransferController() ?: return
    val tasks by transfers.tasks.collectAsStateWithLifecycle()
    val history by transfers.traffic.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val ui = LocalPlatformUiActions.current
    val notices = LocalInfinityNoticeController.current
    val copied = stringResource(Res.string.sftp_transfers_sha_copied)
    val failed = stringResource(Res.string.transfer_stream_error)
    val changed = stringResource(Res.string.transfer_stream_changed)
    TransferPageContent(leading, crumbs, tasks, history) { action ->
        val target = action.targets.singleOrNull()
        scope.launch {
            try {
                val id = target?.id
                when (action.op) {
                    TransferOp.PauseAll -> transfers.pauseAll()
                    TransferOp.ResumeAll -> transfers.resumeAll()
                    TransferOp.Clear -> transfers.clearFinished(action.targets)
                    TransferOp.Copy -> target?.receipt?.sha256?.let {
                        ui.copyToClipboard(it)
                        notices?.show(InfinityNoticeSeverity.SUCCESS, copied, source = InfinityNoticeSource.TRANSFER)
                    }
                    else -> {
                        val latest = transfers.tasks.value.firstOrNull { it.id == id }
                        if (id == null || latest == null || latest.state != target.state ||
                            (latest.state.isFinishedTransfer() && latest != target)) {
                            notices?.show(InfinityNoticeSeverity.INFO, changed, source = InfinityNoticeSource.TRANSFER)
                            return@launch
                        }
                        when (action.op) {
                            TransferOp.Cancel -> transfers.cancel(id)
                            TransferOp.Pause -> transfers.pause(id)
                            TransferOp.Resume -> transfers.resume(id)
                            TransferOp.Retry -> transfers.retry(id)
                            TransferOp.Remove, TransferOp.Discard -> transfers.remove(id, target)
                            else -> Unit
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notices?.show(InfinityNoticeSeverity.ERROR, failed, source = InfinityNoticeSource.TRANSFER)
            }
        }
    }
}

@Composable
internal fun TransferPageContent(
    leading: LibraryLeading,
    crumbs: LibraryCrumbs?,
    tasks: List<RemoteTransferTask>,
    history: List<TransferRate>,
    onAction: (TransferAction) -> Unit,
) {
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val animate = rememberAnimationsEnabled()
    val counts = remember(tasks) { computeRemoteTransferFilterCounts(tasks) }
    val pause = tasks.any { it.state == TRANSFERRING || it.state == QUEUED || it.state == PREFLIGHT || it.state == VERIFYING }
    val batch = when {
        pause -> TransferOp.PauseAll
        counts.paused > 0 -> TransferOp.ResumeAll
        else -> null
    }
    var pending by remember { mutableStateOf<TransferAction?>(null) }
    val request: (TransferAction) -> Unit = { action ->
        when (action.op) {
            TransferOp.Clear, TransferOp.Discard, TransferOp.Cancel -> pending = action
            else -> onAction(action)
        }
    }
    // 确认内容与操作对象来自同一快照，队列刷新不改变弹窗中的文件或数量。
    pending?.let { action ->
        val label = stringResource(when (action.op) {
            TransferOp.Clear -> Res.string.transfer_stream_clear
            TransferOp.Cancel -> Res.string.transfer_stream_cancel
            else -> Res.string.sftp_transfers_action_abandon
        })
        val message = when (action.op) {
            TransferOp.Clear -> stringResource(if (desktop) Res.string.transfer_stream_clear_desktop else Res.string.transfer_stream_clear_local,
                action.targets.size)
            TransferOp.Cancel -> stringResource(Res.string.transfer_stream_cancel_body)
            else -> stringResource(Res.string.transfer_stream_discard_body)
        }
        InfinityConfirmDialog(
            title = label, message = message, isDestructive = true,
            confirmText = if (action.op == TransferOp.Clear) stringResource(Res.string.transfer_stream_clear_button) else label,
            onConfirm = { if (pending === action) { pending = null; onAction(action) } },
            onCancel = { pending = null },
            properties = if (LocalDesktopReduceMotion.current) platformConfirmDialogProperties(usePlatformDefaultWidth = false)
                else DialogProperties(usePlatformDefaultWidth = false),
        )
    }
    Column(Modifier.fillMaxSize().testTag(LibraryTags.page("transfers"))) {
        LibraryPageHeader(stringResource(Res.string.sftp_transfers_title), leading, crumbs, actions = {
            AnimatedContent(
                batch, transitionSpec = {
                    if (animate) fadeIn(tween(125, 85)) togetherWith fadeOut(tween(80))
                    else EnterTransition.None togetherWith ExitTransition.None
                },
                label = "transfer-batch",
            ) { action ->
                if (action != null) {
                    val stop = action == TransferOp.PauseAll
                    InfinityPillButton(
                        text = stringResource(if (stop) Res.string.sftp_transfers_pause_all else Res.string.sftp_transfers_resume_all),
                        onClick = { if (batch == action) request(TransferAction(action)) },
                        icon = if (stop) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        tone = if (stop) InfinityPillTone.NEUTRAL else InfinityPillTone.PRIMARY,
                        enabled = action == batch, compact = true,
                        modifier = Modifier.padding(end = 12.dp).testTag(if (stop) "transfers_pause_all" else "transfers_resume_all"),
                    )
                }
            }
        })
        TransferQueue(tasks, history, counts, desktop, request)
    }
}

@Composable
private fun TransferQueue(
    tasks: List<RemoteTransferTask>,
    history: List<TransferRate>,
    counts: RemoteTransferFilterCounts,
    desktop: Boolean,
    request: (TransferAction) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(RemoteTransferFilter.ALL) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    // 每一组保留独立的行标识，让旧组先退场，同一任务换组时不与原位置的文字叠印。
    val group = filter
    val visible = remember(tasks, group) { filterRemoteTransfers(tasks, group) }
    val total = counts.completed + if (desktop) tasks.count { it.state == CANCELLED } else counts.failed
    val clear = { request(TransferAction(TransferOp.Clear, transferClearTargets(tasks, desktop))) }
    val divider = MaterialTheme.usageColors.divider
    val motion = rememberAnimationsEnabled()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // 直接跟随工作区的可用宽度，不给行内各列叠加独立计时器。
        val scale = LocalDensity.current.fontScale
        val wide = maxWidth >= 446.dp && scale <= 1.16f
        val width = maxWidth.value / scale.coerceAtLeast(1f)
        val spread = if (wide) ((width - 464f) / 220f).coerceIn(0f, 1f) else 1f
        val extra = ((width - 790f) / 210f).coerceIn(0f, 1f)
        val side = if (wide) (12f + 12f * spread + 8f * extra).dp else 18.dp
        val short = !wide
        val compactFilters = short || width < 780f
        val segmentWidth = (maxWidth - side * 2 - 6.dp) / RemoteTransferFilter.entries.size
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            Modifier.widthIn(max = 1140.dp).fillMaxSize().testTag("remote_transfer_list"),
            contentPadding = PaddingValues(start = side, end = side, bottom = bottom + 32.dp),
        ) {
            if (tasks.isNotEmpty()) item("summary") { TransferRateChart(history, wide) }
            item("filters") {
                Row(
                    Modifier.fillMaxWidth().padding(top = if (tasks.isEmpty()) 0.dp else 12.dp, bottom = if (wide) 12.dp else 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                ) {
                    val segments = listOf(
                        InfinitySegment(RemoteTransferFilter.ALL, stringResource(Res.string.transfer_stream_all), count = counts.all),
                        InfinitySegment(RemoteTransferFilter.ACTIVE, stringResource(if (short) Res.string.transfer_stream_active_short else Res.string.transfer_stream_active), count = counts.active),
                        InfinitySegment(RemoteTransferFilter.PAUSED, stringResource(if (short) Res.string.transfer_stream_paused_short else Res.string.transfer_stream_paused), count = counts.paused),
                        InfinitySegment(RemoteTransferFilter.COMPLETED, stringResource(if (short) Res.string.transfer_stream_done_short else Res.string.transfer_stream_done), count = counts.completed),
                        InfinitySegment(RemoteTransferFilter.FAILED, stringResource(if (short) Res.string.transfer_stream_other_short else Res.string.transfer_stream_other), count = counts.failed),
                    )
                    val filters = if (wide) segments else fitTransferFilters(segments, segmentWidth)
                    key(compactFilters, wide) {
                        InfinitySegmentedControl(filters, filter, { filter = it; expanded = null },
                            modifier = Modifier.weight(1f, fill = !wide), compact = compactFilters,
                            fillWidth = !wide && tasks.size < 100)
                    }
                    if (wide) {
                        // 紧凑筛选栏低于图标的触控高度，保留操作位，清理后列表仍在原处。
                        Box(Modifier.size(InfinitySpacing.MinimumTouchTarget), contentAlignment = Alignment.Center) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = total > 0,
                                enter = if (motion) fadeIn(tween(150)) else EnterTransition.None,
                                exit = if (motion) fadeOut(tween(150)) else ExitTransition.None,
                            ) {
                                InfinityIconButton(
                                    Icons.Rounded.CleaningServices, stringResource(Res.string.transfer_stream_clear),
                                    clear, Modifier.testTag("transfers_clear_finished"), enabled = total > 0,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = divider, thickness = .65.dp)
            }
            if (visible.isEmpty()) item("empty:$group") {
                val fade = if (motion) Modifier.animateItem(fadeInSpec = tween(155, 95), placementSpec = null,
                    fadeOutSpec = tween(90)) else Modifier
                Column(fade.fillMaxWidth().padding(vertical = 74.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SwapVert, null, Modifier.size(46.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(if (tasks.isEmpty()) Res.string.sftp_transfers_empty else Res.string.sftp_transfers_empty_filter),
                        Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tasks.isNotEmpty()) InfinityPillButton(stringResource(Res.string.transfer_stream_see_all),
                        { filter = RemoteTransferFilter.ALL }, Modifier.padding(top = 10.dp), compact = true)
                }
            }
            items(visible, key = { "task:$group:" + it.id }) { task ->
                // 后续行只跟随测量高度，不额外执行位移动画。
                val fade = if (motion) Modifier.animateItem(fadeInSpec = tween(155, 95), placementSpec = null,
                    fadeOutSpec = tween(90)) else Modifier
                // 惰性列表重测时在当前行取约束，外层宽度与行宽可能相差一帧。
                BoxWithConstraints(fade.fillMaxWidth()) {
                    val inner = maxWidth.value / scale.coerceAtLeast(1f)
                    val rate = if (wide) ((inner - 440f) / 196f).coerceIn(0f, 1f) else 1f
                    val layout = TransferLayout(wide, rate, ((inner - 742f) / 194f).coerceIn(0f, 1f))
                    Column {
                        TransferTaskRow(task, task.id == expanded, layout,
                            onExpand = { expanded = if (expanded == task.id) null else task.id }, execute = request)
                        HorizontalDivider(color = divider, thickness = .65.dp)
                    }
                }
            }
            if (!wide && total > 0) item("clear:$group") {
                Box(Modifier.fillMaxWidth().padding(top = 16.dp)
                    .then(if (motion) Modifier.animateItem(fadeInSpec = tween(140, 120), placementSpec = null, fadeOutSpec = null) else Modifier),
                    contentAlignment = Alignment.Center) {
                    InfinityPillButton(stringResource(Res.string.transfer_stream_clear_count, total), clear,
                        modifier = Modifier.testTag("transfers_clear_finished"),
                        icon = Icons.Rounded.CleaningServices, compact = true)
                }
            }
        }
    }
}

/** 预留紧凑分段的左右内边距和文字间距，宽度不足时整组切换，读屏仍保留状态名称。 */
@Composable
private fun fitTransferFilters(
    segments: List<InfinitySegment<RemoteTransferFilter>>,
    segmentWidth: Dp,
): List<InfinitySegment<RemoteTransferFilter>> {
    val measure = rememberTextMeasurer(cacheSize = 16)
    val style = InfinityTypography.labelMedium
    val selected = style.copy(fontWeight = FontWeight.SemiBold)
    val space = with(LocalDensity.current) { (segmentWidth - 20.dp).roundToPx() }
    if (segments.all {
            measure.measure(it.label, selected).size.width + measure.measure(it.count.toString(), style).size.width <= space
        }) return segments
    return segments.map { item ->
        val icon = when (item.value) {
            RemoteTransferFilter.ALL -> Icons.Rounded.SwapVert
            RemoteTransferFilter.ACTIVE -> Icons.Rounded.PlayArrow
            RemoteTransferFilter.PAUSED -> Icons.Rounded.Pause
            RemoteTransferFilter.COMPLETED -> Icons.Rounded.Check
            RemoteTransferFilter.FAILED -> Icons.Rounded.ErrorOutline
        }
        InfinitySegment(item.value, item.count.toString(), leading = {
            Icon(icon, item.label, Modifier.size(16.dp))
        })
    }
}
