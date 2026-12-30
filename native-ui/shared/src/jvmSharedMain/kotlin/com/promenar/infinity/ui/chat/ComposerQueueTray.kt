package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_queue_attachment_only
import com.promenar.infinity.resources.chat_queue_collapse
import com.promenar.infinity.resources.chat_queue_edit
import com.promenar.infinity.resources.chat_queue_files_cd
import com.promenar.infinity.resources.chat_queue_item_cd
import com.promenar.infinity.resources.chat_queue_more_cd
import com.promenar.infinity.resources.chat_queue_move_front
import com.promenar.infinity.resources.chat_queue_paused_busy
import com.promenar.infinity.resources.chat_queue_paused_failed
import com.promenar.infinity.resources.chat_queue_paused_interrupted
import com.promenar.infinity.resources.chat_queue_paused_restored
import com.promenar.infinity.resources.chat_queue_paused_stopped
import com.promenar.infinity.resources.chat_queue_pending
import com.promenar.infinity.resources.chat_queue_remove
import com.promenar.infinity.resources.chat_queue_resume
import com.promenar.infinity.resources.chat_queue_show_all
import com.promenar.infinity.resources.chat_queue_steer
import com.promenar.infinity.resources.chat_queue_steer_cd
import com.promenar.infinity.resources.chat_queue_steering
import com.promenar.infinity.resources.chat_queue_steering_short
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityHapticEvent
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonSize
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMotion
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val QueuePreviewCount = 2

private val QueuedMessageUi.summary: String
    @Composable get() = remember(text) {
        text.lineSequence().map(String::trim).firstOrNull { it.isNotEmpty() }
    } ?: stringResource(Res.string.chat_queue_attachment_only)

/** 键盘或附件占用空间时先收至标题；较长队列先显示两条，再按需展开滚动。 */
@Composable
internal fun ComposerQueueTray(
    queue: ComposerQueueUiState,
    canEdit: Boolean,
    onSteer: (String) -> Unit,
    onEdit: (String) -> Unit,
    onMoveToFront: (String) -> Unit,
    onRemove: (String) -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val items = queue.items
    if (items.isEmpty()) return
    val preview = !compact && items.size > QueuePreviewCount
    var expanded by rememberSaveable(compact, preview) { mutableStateOf(!compact && !preview) }
    val folded = !expanded && !preview
    val animate = !LocalInspectionMode.current && rememberAnimationsEnabled()
    val move = if (animate) InfinityMotion.effectiveDurationMedium else 0
    val fade = if (animate) InfinityMotion.effectiveDurationShort else 0
    val scheme = MaterialTheme.colorScheme
    val accent = lerp(scheme.primary, scheme.tertiary, .38f)
    Column(
        modifier.fillMaxWidth().testTag(UiTags.CHAT_QUEUE_TRAY)
            .animateContentSize(tween(move, easing = InfinityMotion.EmphasizedDecelerate)),
    ) {
        AnimatedContent(
            targetState = queue.pauseReason,
            transitionSpec = {
                (fadeIn(tween(fade)) togetherWith fadeOut(tween(fade))).using(SizeTransform { _, _ -> tween(move) })
            },
            label = "排队状态",
        ) { reason ->
            val heading: @Composable () -> Unit = {
                QueueHeading(items, reason, expanded, folded, accent, move, onResume) { expanded = !expanded }
            }
            if (reason != null) {
                InfinityOpticalVeilContainer(
                    accent = scheme.tertiary,
                    modifier = Modifier.padding(start = 10.dp),
                    contentPadding = PaddingValues(start = 8.dp),
                ) { heading() }
            } else heading()
        }
        AnimatedContent(
            targetState = folded,
            transitionSpec = {
                (fadeIn(tween(fade)) togetherWith fadeOut(tween(fade))).using(SizeTransform { _, _ -> tween(0) })
            },
            label = "队列收展",
        ) { hidden ->
            if (hidden) {
                Spacer(Modifier.fillMaxWidth())
            } else {
                val shown = if (preview && !expanded) items.take(QueuePreviewCount) else items
                val scale = LocalDensity.current.fontScale
                val rowHeight = (24.dp * scale + 8.dp).coerceAtLeast(48.dp)
                val state = rememberLazyListState()
                // 移到最前或自动发送后，把新的队首带回视口。
                LaunchedEffect(shown.first().id) {
                    if (state.canScrollBackward) {
                        if (animate) state.animateScrollToItem(0) else state.scrollToItem(0)
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val narrow = maxWidth < 352.dp * scale
                    LazyColumn(
                        state = state,
                        modifier = Modifier.fillMaxWidth().heightIn(max = if (compact) 96.dp else 144.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        itemsIndexed(shown, key = { _, item -> item.id }) { index, item ->
                            val motion = if (!animate) Modifier else Modifier.animateItem(
                                fadeInSpec = tween(fade),
                                placementSpec = tween(move, easing = InfinityMotion.EmphasizedDecelerate),
                                fadeOutSpec = tween(fade),
                            )
                            QueuedMessageRow(
                                item = item, index = index, count = shown.size, rowHeight = rowHeight,
                                accent = accent, narrow = narrow, move = move, fade = fade, canEdit = canEdit,
                                onSteer = { onSteer(item.id) },
                                onEdit = { onEdit(item.id) },
                                onMoveToFront = { onMoveToFront(item.id) },
                                onRemove = { onRemove(item.id) },
                                modifier = motion,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun ComposerQueuePauseReason.labelRes(): StringResource = when (this) {
    ComposerQueuePauseReason.STOPPED -> Res.string.chat_queue_paused_stopped
    ComposerQueuePauseReason.FAILED -> Res.string.chat_queue_paused_failed
    ComposerQueuePauseReason.RESTORED -> Res.string.chat_queue_paused_restored
    ComposerQueuePauseReason.INTERRUPTED -> Res.string.chat_queue_paused_interrupted
    ComposerQueuePauseReason.BUSY -> Res.string.chat_queue_paused_busy
}

@Composable
private fun QueueHeading(
    items: List<QueuedMessageUi>,
    reason: ComposerQueuePauseReason?,
    expanded: Boolean,
    folded: Boolean,
    ink: Color,
    move: Int,
    onResume: () -> Unit,
    toggle: () -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    val scheme = MaterialTheme.colorScheme
    val paused = reason != null
    val accent = if (paused) scheme.tertiary else ink
    val turn by animateFloatAsState(
        if (expanded) 180f else 0f, tween(move, easing = InfinityMotion.EmphasizedDecelerate), label = "队列箭头",
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = if (paused) 0.dp else 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (paused) Icons.Rounded.PauseCircle else Icons.Rounded.Schedule, null, Modifier.size(16.dp), tint = accent)
        Spacer(Modifier.width(8.dp))
        InfinityScrollingLine(Modifier.weight(1f), fadeWidth = 12.dp) {
            Text(
                stringResource(reason?.labelRes() ?: Res.string.chat_queue_pending),
                color = if (paused) accent else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                items.size.toString(), color = accent, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
            )
            if (folded && !paused) {
                Spacer(Modifier.width(12.dp))
                Text(items.first().summary, color = scheme.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
            }
        }
        if (paused) {
            InfinityButton(
                text = stringResource(Res.string.chat_queue_resume),
                onClick = {
                    haptics.perform(InfinityHapticEvent.CONFIRM)
                    onResume()
                },
                size = InfinityButtonSize.Compact,
                variant = InfinityButtonVariant.AccentSurface, accentOverride = ink,
                modifier = Modifier.testTag(UiTags.CHAT_QUEUE_RESUME),
            )
        }
        InfinityIconButton(
            onClick = toggle, size = InfinityIconButtonSize.Compact,
            modifier = Modifier.testTag(UiTags.CHAT_QUEUE_EXPAND),
            contentDescription = if (expanded) stringResource(Res.string.chat_queue_collapse)
                else stringResource(Res.string.chat_queue_show_all, items.size),
        ) {
            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp).graphicsLayer { rotationZ = turn }, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QueuedMessageRow(
    item: QueuedMessageUi,
    index: Int,
    count: Int,
    rowHeight: Dp,
    accent: Color,
    narrow: Boolean,
    move: Int,
    fade: Int,
    canEdit: Boolean,
    onSteer: () -> Unit,
    onEdit: () -> Unit,
    onMoveToFront: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val summary = item.summary
    val description = stringResource(Res.string.chat_queue_item_cd, index + 1, summary)
    val surface by animateColorAsState(
        accent.copy(alpha = if (index == 0) .085f else 0f), tween(move), label = "队首底色",
    )
    Row(
        modifier.fillMaxWidth().height(rowHeight).background(surface, RoundedCornerShape(14.dp))
            .padding(start = 8.dp).testTag(UiTags.CHAT_QUEUE_ITEM_PREFIX + item.id),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QueueNode(accent, index, count, rowHeight, move)
        InfinityScrollingLine(
            Modifier.weight(1f).padding(end = 6.dp).semantics(mergeDescendants = true) {
                contentDescription = description
            }, fadeWidth = 14.dp,
        ) {
            Text(
                summary, color = scheme.onSurface, maxLines = 1, softWrap = false,
                style = if (index == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            )
        }
        if (item.imageCount > 0 || item.documentNames.isNotEmpty()) {
            QueueFiles(item.imageCount, item.documentNames.size, aggregate = narrow)
            Spacer(Modifier.width(8.dp))
        }
        QueueActions(item, index, accent, narrow, fade, canEdit, onSteer, onEdit, onMoveToFront, onRemove)
    }
}

@Composable
private fun QueueNode(accent: Color, index: Int, count: Int, height: Dp, move: Int) {
    val strength by animateFloatAsState(if (index == 0) 1f else 0f, tween(move), label = "队首节点")
    Canvas(Modifier.width(24.dp).height(height)) {
        val x = 8.dp.toPx()
        val y = size.height / 2
        val gap = (5f + 3f * strength).dp.toPx()
        val rail = accent.copy(alpha = .32f)
        if (index > 0) drawLine(rail, Offset(x, 0f), Offset(x, y - gap), 1.dp.toPx())
        if (index < count - 1) drawLine(rail, Offset(x, y + gap), Offset(x, size.height), 1.dp.toPx())
        drawCircle(accent.copy(alpha = .16f * strength), 7.dp.toPx(), Offset(x, y))
        drawCircle(accent.copy(alpha = .48f + .52f * strength), (2.4f + strength).dp.toPx(), Offset(x, y))
    }
}

@Composable
private fun QueueFiles(images: Int, documents: Int, aggregate: Boolean) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val description = stringResource(Res.string.chat_queue_files_cd, images, documents)
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val digits = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
        if (aggregate && images > 0 && documents > 0) {
            Icon(Icons.Rounded.AttachFile, null, Modifier.size(14.dp), tint = color)
            Text((images + documents).toString(), style = digits, color = color, maxLines = 1, softWrap = false)
        } else {
            if (images > 0) {
                Icon(Icons.Rounded.Image, null, Modifier.size(14.dp), tint = color)
                Text(images.toString(), style = digits, color = color, maxLines = 1, softWrap = false)
            }
            if (documents > 0) {
                Icon(Icons.Rounded.Description, null, Modifier.size(14.dp), tint = color)
                Text(documents.toString(), style = digits, color = color, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun QueueActions(
    item: QueuedMessageUi,
    index: Int,
    accent: Color,
    narrow: Boolean,
    fade: Int,
    canEdit: Boolean,
    onSteer: () -> Unit,
    onEdit: () -> Unit,
    onMoveToFront: () -> Unit,
    onRemove: () -> Unit,
) {
    val haptics = LocalInfinityHaptics.current
    AnimatedContent(
        item.steering, label = "插队状态", contentAlignment = Alignment.CenterEnd,
        transitionSpec = {
            (fadeIn(tween(fade)) togetherWith fadeOut(tween(fade))).using(SizeTransform { _, _ -> tween(fade) })
        },
    ) { steering ->
        if (!steering) {
            val steerDescription = stringResource(Res.string.chat_queue_steer_cd)
            InfinityButton(
                text = stringResource(Res.string.chat_queue_steer),
                size = InfinityButtonSize.Compact,
                variant = if (index == 0) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Subtle,
                accentOverride = accent,
                onClick = {
                    if (!item.steering) {
                        haptics.perform(InfinityHapticEvent.CONFIRM)
                        onSteer()
                    }
                },
                modifier = Modifier.testTag(UiTags.CHAT_QUEUE_STEER).semantics { contentDescription = steerDescription },
            )
        } else {
            val status = stringResource(Res.string.chat_queue_steering)
            Row(
                Modifier.padding(horizontal = 4.dp).semantics(mergeDescendants = true) { contentDescription = status },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!narrow) Icon(Icons.Rounded.Bolt, null, Modifier.size(16.dp), tint = accent)
                Text(
                    if (narrow) stringResource(Res.string.chat_queue_steering_short) else status,
                    color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                )
            }
        }
    }
    var menuOpen by remember(item.id) { mutableStateOf(false) }
    Box {
        ChatCompactIconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.testTag(UiTags.CHAT_QUEUE_MORE),
        ) {
            Icon(
                Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(Res.string.chat_queue_more_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        InfinityDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            QueueMenuItem(Icons.Rounded.Edit, stringResource(Res.string.chat_queue_edit), enabled = canEdit) {
                menuOpen = false
                if (canEdit) onEdit()
            }
            if (index > 0) {
                QueueMenuItem(Icons.Rounded.VerticalAlignTop, stringResource(Res.string.chat_queue_move_front)) {
                    menuOpen = false
                    onMoveToFront()
                }
            }
            QueueMenuItem(Icons.Rounded.Delete, stringResource(Res.string.chat_queue_remove), destructive = true) {
                menuOpen = false
                onRemove()
            }
        }
    }
}

@Composable
private fun QueueMenuItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    InfinityMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        enabled = enabled,
        destructive = destructive,
        onClick = onClick,
    )
}
