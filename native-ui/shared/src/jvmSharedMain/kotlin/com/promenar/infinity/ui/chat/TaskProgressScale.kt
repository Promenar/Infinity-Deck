package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.chat.TaskPanelStepStatus.*
import com.promenar.infinity.ui.chat.components.runPlanGroups
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.rememberOcclusionVisibility
import com.promenar.infinity.ui.common.motion.trackOcclusionVisibility
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityMonospace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.math.*

internal data class ScaleGroup(val name: String, val start: Int, val rows: List<TaskPanelStep>) {
    val done = rows.count { it.status == DONE }
}

internal class TaskScaleData(
    val leaves: List<TaskPanelStep>,
    val groups: List<ScaleGroup>,
    val focus: Int,
    val skipped: Int,
) {
    fun groupAt(position: Int): Int = groups.indexOfLast { it.start <= position }.coerceAtLeast(0)

    fun splitColumns(width: Float, fontScale: Float): Int {
        if (groups.size !in 2..4) return 0
        val minWidth = 74f * fontScale
        val cols = min(groups.size, ((width + 9f) / (minWidth + 9f)).toInt())
        if (cols < 2) return 0
        if (groups.chunked(cols).any { row ->
                val free = width - 9f * (row.size - 1) - minWidth * row.size
                val total = row.sumOf { it.rows.size }
                row.any { group -> minWidth + free * group.rows.size / total < group.rows.size * 2.4f }
            }) return 0
        return cols
    }
}

/** 只接收完整且能按稳定 ID 定位的快照。预览、摘要或拆分到一半的更新不推测进度。 */
internal fun taskScaleData(panel: TaskPanelUiState): TaskScaleData? {
    if (panel.totalCount <= 0 || panel.totalCount > panel.steps.size) return null
    val leaves = ArrayList<TaskPanelStep>(panel.totalCount)
    val groups = runPlanGroups(panel.steps).mapNotNull { group ->
        val rows = group.steps.filterNot { it.isGroup }
        if (rows.isEmpty()) return@mapNotNull null
        val start = leaves.size
        leaves.addAll(rows)
        ScaleGroup(group.title?.takeIf(String::isNotBlank) ?: panel.title, start, rows)
    }
    if (leaves.size != panel.totalCount || leaves.count { it.status == DONE } != panel.doneCount) return null
    val ids = HashSet<String>()
    if (leaves.any { it.id.isBlank() || !ids.add(it.id) }) return null
    val focus = leaves.indexOfFirst { it.id == panel.currentStepId }.takeIf { it >= 0 }
        ?: leaves.indexOfFirst { it.status == DOING }.takeIf { it >= 0 }
        ?: leaves.indexOfFirst { it.status == TODO }.takeIf { it >= 0 }
        ?: leaves.lastIndex
    return TaskScaleData(leaves, groups, focus, leaves.count { it.status == DROPPED })
}

internal data class TaskScaleTick(
    val start: Int, val size: Int, val done: Int, val running: Boolean, val failed: Boolean, val skipped: Boolean,
)

/** 聚合与点按共享半开区间。分桶边界使用长整型，避免六位数清单越界。 */
internal fun taskScaleTicks(rows: List<TaskPanelStep>, capacity: Int, failedIds: Set<String>): List<TaskScaleTick> {
    val count = min(rows.size, capacity.coerceAtLeast(1))
    return List(count) { i ->
        val start = (i.toLong() * rows.size / count).toInt()
        val end = ((i + 1L) * rows.size / count).toInt()
        var done = 0
        var running = false
        var failed = false
        var skipped = false
        for (j in start until end) {
            val row = rows[j]
            when {
                row.status == DONE -> done++
                row.status == DROPPED -> skipped = true
                row.id in failedIds -> failed = true
                row.status == DOING -> running = true
            }
        }
        TaskScaleTick(start, end - start, done, running, failed, skipped)
    }
}

private fun Int.groupedCount() = if (this < 1000) toString() else String.format(Locale.US, "%,d", this)

@Composable
internal fun TaskProgressScale(
    panel: TaskPanelUiState,
    active: Boolean,
    modifier: Modifier = Modifier,
    batch: Boolean = false,
    failedIds: Set<String> = emptySet(),
) {
    val data = remember(panel) { taskScaleData(panel) } ?: return
    val motion = rememberAnimationsEnabled() && !LocalInspectionMode.current
    val ms = if (motion) 185 else 0
    var selected by rememberSaveable(panel.planId, batch) { mutableStateOf<String?>(null) }
    var pinned by rememberSaveable(panel.planId, batch) { mutableStateOf<String?>(null) }
    val currentGroup = data.groupAt(data.focus)
    val pinnedIndex = pinned?.let { target -> data.leaves.indexOfFirst { it.id == target } } ?: -1
    val inspect = if (pinnedIndex < 0) currentGroup else data.groupAt(pinnedIndex)
    val selectedIndex = selected?.let { target -> data.leaves.indexOfFirst { it.id == target } } ?: -1
    val expanded = selectedIndex >= 0
    val running = active && !panel.isCompleted
    val colors = MaterialTheme.colorScheme
    fun toggle(index: Int) {
        selected = if (index == selectedIndex) null else data.leaves.getOrNull(index)?.id
    }
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val width = maxWidth.value
        val fontScale = LocalDensity.current.fontScale
        val available = width / fontScale
        val groups = data.groups
        val columns = data.splitColumns(width, fontScale)
        val minGroup = 74f * fontScale
        val split = columns > 0
        val folded = groups.size > 1 && !split
        val capacity = (width / 2.65f).toInt().coerceAtLeast(1)
        val title = stringResource(if (batch) Res.string.task_scale_batch else Res.string.run_detail_tab_plan)
        val amount = remember(panel.doneCount, panel.totalCount) {
            "${panel.doneCount.groupedCount()} / ${panel.totalCount.groupedCount()}"
        }
        val dropped = if (data.skipped > 0) stringResource(Res.string.task_scale_skip_count, data.skipped.groupedCount()) else ""
        val wide = available > 126 + (amount.length + dropped.length) * 9
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val action = stringResource(if (expanded) Res.string.common_cd_collapse else Res.string.common_cd_expand)
                InfinityButtonSurface(
                    onClick = { selected = if (expanded) null else data.leaves[data.focus].id },
                    variant = InfinityButtonVariant.Subtle,
                    minHeight = 30.dp,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                    modifier = Modifier.semantics { stateDescription = action },
                ) { ink ->
                    Icon(Icons.Rounded.Checklist, null, Modifier.size(16.dp), tint = ink)
                    Spacer(Modifier.width(5.dp))
                    Text(title, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(16.dp), tint = ink)
                }
                Text(panel.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
                if (wide) ScaleAmount(dropped, amount)
            }
            if (!wide) Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) { ScaleAmount(dropped, amount) }

            if (split) {
                groups.chunked(columns).forEach { sections ->
                    val free = (width - (sections.size - 1) * 9f - minGroup * sections.size).coerceAtLeast(0f)
                    val total = sections.sumOf { it.rows.size }
                    Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        sections.forEach { group ->
                            val basis = minGroup + free * group.rows.size / total
                            val ink = when {
                                group.rows.any { it.id in failedIds && it.status != DONE && it.status != DROPPED } -> colors.error
                                group === groups[currentGroup] && !panel.isCompleted -> colors.primary
                                else -> colors.onSurfaceVariant
                            }
                            Column(Modifier.weight(basis).clip(RoundedCornerShape(5.dp)).clickable { toggle(group.start) }) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(group.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = ink, style = MaterialTheme.typography.labelLarge)
                                    Text("${group.done}/${group.rows.size}", fontFamily = InfinityMonospace,
                                        color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                ScaleBars(group.rows, failedIds, group.rows.size, running, motion)
                            }
                        }
                    }
                }
            } else {
                ScaleBars(data.leaves, failedIds, capacity, running, motion) { index ->
                    if (folded) pinned = data.leaves[index].id else toggle(index)
                }
                val rate = scaleRate(data.leaves.size, capacity)
                if (folded) {
                    val group = groups[inspect]
                    if (rate.isNotEmpty() && available < 350f) ScaleCaption(rate)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        InfinityIconButton(Icons.Rounded.ChevronLeft, stringResource(Res.string.task_scale_previous),
                            { pinned = groups[inspect - 1].rows.first().id }, enabled = inspect > 0, size = InfinityIconButtonSize.Compact)
                        Text(group.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (inspect == currentGroup) colors.primary else colors.onSurface, style = MaterialTheme.typography.labelLarge)
                        InfinityIconButton(Icons.Rounded.ChevronRight, stringResource(Res.string.task_scale_next),
                            { pinned = groups[inspect + 1].rows.first().id }, enabled = inspect < groups.lastIndex, size = InfinityIconButtonSize.Compact)
                        AnimatedVisibility(
                            pinnedIndex >= 0, enter = fadeIn(tween(ms)), exit = fadeOut(tween(ms)),
                        ) {
                            InfinityIconButton(Icons.Rounded.MyLocation, stringResource(Res.string.task_scale_current),
                                { pinned = null }, size = InfinityIconButtonSize.Compact)
                        }
                        Spacer(Modifier.width(8.dp))
                        if (available >= 350f && rate.isNotEmpty()) ScaleCaption(rate + "  ")
                        ScaleCaption("${group.done.groupedCount()} / ${group.rows.size.groupedCount()}")
                    }
                    val localRate = scaleRate(group.rows.size, capacity)
                    if (localRate.isNotEmpty()) ScaleCaption(localRate)
                    Crossfade(inspect, animationSpec = tween(ms), label = "查看分组") { index ->
                        val unit = groups.getOrNull(index) ?: return@Crossfade
                        ScaleBars(unit.rows, failedIds, capacity, running, motion) { toggle(unit.start + it) }
                    }
                } else if (data.leaves.size <= 5 && data.leaves.all {
                    it.title.isNotBlank() && it.title.length * 15 < available / data.leaves.size
                }) {
                    Row(Modifier.fillMaxWidth()) {
                        data.leaves.forEach { step ->
                            Text(step.title, Modifier.weight(1f), textAlign = TextAlign.Center,
                                color = when {
                                    step.id in failedIds && step.status != DONE && step.status != DROPPED -> colors.error
                                    step.status == DOING -> colors.primary
                                    else -> colors.onSurfaceVariant
                                },
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    val description = when {
                        panel.currentStepId in failedIds || (panel.isCompleted && failedIds.isNotEmpty()) -> stringResource(Res.string.task_scale_failed)
                        panel.isCompleted -> stringResource(if (data.skipped > 0) Res.string.job_log_status_finished else Res.string.chat_task_step_done)
                        else -> panel.currentStepTitle
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScaleCaption(description, Modifier.weight(1f))
                        if (rate.isNotEmpty()) ScaleCaption(rate)
                    }
                }
            }
            AnimatedVisibility(expanded, enter = expandVertically(tween(ms)) + fadeIn(tween(ms)),
                exit = shrinkVertically(tween(ms)) + fadeOut(tween(ms))) {
                ScaleDetails(data, selectedIndex, failedIds, motion) { selected = null }
            }
        }
    }
}

@Composable
private fun RowScope.ScaleAmount(skipped: String, amount: String) {
    if (skipped.isNotEmpty()) ScaleCaption(skipped)
    BasicText(
        text = amount,
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = InfinityMonospace, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
        ),
        maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 14.sp, .5.sp),
    )
}

@Composable
private fun ScaleCaption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun scaleRate(total: Int, capacity: Int): String {
    if (total <= capacity) return ""
    val low = total / capacity
    val amount = if (total % capacity == 0) low.toString() else "$low–${low + 1}"
    return stringResource(Res.string.task_scale_per_mark, amount)
}

@Composable
private fun ScaleBars(
    rows: List<TaskPanelStep>,
    failedIds: Set<String>,
    capacity: Int,
    active: Boolean,
    motion: Boolean,
    onSelect: ((Int) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ticks = remember(rows, capacity, failedIds) { taskScaleTicks(rows, capacity, failedIds) }
    if (ticks.isEmpty()) return
    val smooth = rows.size <= 18 && rows.size == ticks.size
    val positions = if (smooth) rows.mapIndexed { index, step ->
        key(step.id) {
            animateFloatAsState((index + .5f) / rows.size, tween(if (motion) 235 else 0), label = "任务重排")
        }
    } else emptyList()
    val pulse = remember { Animatable(0f) }
    val visibility = rememberOcclusionVisibility()
    val workspaceVisible = LocalWorkspaceVisible.current && !LocalMotionPaused.current
    val highlight = active && motion && workspaceVisible && ticks.any { it.running && !it.failed }
    val pulseRunning = highlight && visibility.visible
    LaunchedEffect(pulseRunning) {
        if (!pulseRunning) {
            pulse.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(1640, easing = LinearEasing))
            delay(330)
        }
    }
    val glowCache = remember {
        object {
            var color: Color = Color.Unspecified
            var radius: Float = -1f
            var brush: Brush? = null

            fun get(ink: Color, r: Float): Brush {
                val existing = brush
                if (existing != null && color == ink && radius == r) return existing
                color = ink
                radius = r
                return Brush.radialGradient(
                    colors = listOf(ink, ink.copy(alpha = 0f)),
                    center = Offset.Zero,
                    radius = r,
                ).also { brush = it }
            }
        }
    }
    val firstOpen = ticks.indexOfFirst { it.done != it.size }.let { if (it < 0) ticks.size else it }
    val front = remember(ticks.size) { Animatable(firstOpen.toFloat()) }
    LaunchedEffect(firstOpen, motion, workspaceVisible) {
        if (!motion || !workspaceVisible || abs(firstOpen - front.value) > 12) front.snapTo(firstOpen.toFloat())
        else front.animateTo(firstOpen.toFloat(), tween(125))
    }

    val select by rememberUpdatedState(onSelect)
    val action = if (onSelect == null) Modifier else Modifier.pointerInput(ticks.size, rows.size) {
        detectTapGestures { point ->
            val i = (point.x / size.width.coerceAtLeast(1) * ticks.size).toInt().coerceIn(ticks.indices)
            select?.invoke(ticks[i].start)
        }
    }
    val done = remember(ticks) { ticks.sumOf { it.done }.groupedCount() }
    val summary = stringResource(Res.string.task_scale_progress, done, rows.size.groupedCount())
    val failed = if (ticks.any { it.failed }) stringResource(Res.string.task_scale_failed) else null
    val visibilityModifier = if (highlight) Modifier.trackOcclusionVisibility(visibility) else Modifier
    Canvas(
        Modifier.fillMaxWidth().height(24.dp).graphicsLayer().then(action)
            .then(visibilityModifier)
            .semantics {
                contentDescription = summary
                if (failed != null) stateDescription = failed
                if (onSelect != null) onClick { onSelect(0); true }
            },
    ) {
        val dx = size.width / ticks.size
        val weight = min(dx * .55f, if (ticks.size < 6) 7.dp.toPx() else 4.dp.toPx())
        val middle = size.height / 2
        fun mark(x: Float, h: Float, color: Color, stroke: Float = weight) {
            val dist = max(.01f, (size.height * h - stroke) / 2)
            drawLine(color, Offset(x, middle - dist), Offset(x, middle + dist), stroke, StrokeCap.Round)
        }
        if (smooth) {
            val n = (dx / 5.dp.toPx()).roundToInt().coerceAtLeast(1)
            val fine = colors.onSurface.copy(.115f)
            if (n > 2) for (i in ticks.indices) for (t in 1 until n) {
                val x = (i + t.toFloat() / n) * dx
                if (abs(x - (i + .5f) * dx) > weight * 1.3f) mark(x, if (t % 5 == 0) .16f else .094f, fine, 1.dp.toPx())
            }
            for (i in 1 until ticks.size) mark(i * dx, .28f, colors.onSurface.copy(.15f), 1.dp.toPx())
        }
        val amplitude = if (pulseRunning) sin(pulse.value * PI).toFloat().pow(4) else 0f
        val ink = colors.primary
        val neutral = colors.onSurface.copy(.145f)
        val radius = min(16.dp.toPx(), max(6.dp.toPx(), dx * 1.4f))
        var lit = false
        ticks.forEachIndexed { i, tick ->
            val x = if (smooth) positions[i].value * size.width else dx * (i + .5f)
            when {
                tick.failed -> mark(x, .94f, colors.error)
                tick.running -> {
                    if (!lit) {
                        val glow = glowCache.get(ink, radius)
                        translate(left = x, top = middle) {
                            drawCircle(glow, radius, Offset.Zero, alpha = .13f + .10f * amplitude)
                        }
                        lit = true
                    }
                    mark(x, .88f + .12f * amplitude, ink)
                }
                tick.skipped -> drawLine(
                    colors.onSurfaceVariant.copy(.7f),
                    Offset(x - weight * .35f, middle + 3.dp.toPx()),
                    Offset(x + weight * .35f, middle - 3.dp.toPx()),
                    weight * .7f, StrokeCap.Round,
                )
                tick.done > 0 -> {
                    val rise = if (i < firstOpen) (front.value - i).coerceIn(0f, 1f) else 1f
                    val fraction = tick.done.toFloat() / tick.size
                    mark(x, .26f + .46f * fraction * rise, ink.copy(.48f + .52f * fraction))
                }
                else -> mark(x, if (smooth) .38f else .26f, neutral)
            }
        }
    }
}

@Composable
private fun ScaleDetails(
    data: TaskScaleData,
    start: Int,
    failedIds: Set<String>,
    motion: Boolean,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val rows = data.leaves
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start.coerceIn(rows.indices))
    val scope = rememberCoroutineScope()
    LaunchedEffect(rows.getOrNull(start)?.id) {
        if (start in rows.indices) state.scrollToItem(start)
    }
    val top by remember { derivedStateOf { state.firstVisibleItemIndex } }
    val last by remember { derivedStateOf { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: state.firstVisibleItemIndex } }
    fun move(offset: Int) {
        val index = (top + offset * max(1, last - top)).coerceIn(rows.indices)
        scope.launch { if (motion) state.animateScrollToItem(index) else state.scrollToItem(index) }
    }
    Column(
        Modifier.padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(colors.primary.copy(.045f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val first = top.coerceIn(rows.indices) + 1
            val end = last.coerceIn(rows.indices) + 1
            ScaleCaption("$first–$end / ${rows.size.groupedCount()}", Modifier.weight(1f))
            InfinityIconButton(Icons.Rounded.KeyboardArrowUp, stringResource(Res.string.linux_file_hex_previous),
                { move(-1) }, enabled = state.canScrollBackward, size = InfinityIconButtonSize.Compact)
            InfinityIconButton(Icons.Rounded.KeyboardArrowDown, stringResource(Res.string.linux_file_hex_next),
                { move(1) }, enabled = state.canScrollForward, size = InfinityIconButtonSize.Compact)
            InfinityIconButton(Icons.Rounded.MyLocation, stringResource(Res.string.task_scale_current),
                { scope.launch { state.scrollToItem(data.focus) } }, size = InfinityIconButtonSize.Compact)
            InfinityIconButton(Icons.Rounded.Close, stringResource(Res.string.common_cd_collapse),
                onClose, size = InfinityIconButtonSize.Compact)
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 176.dp), state = state) {
            itemsIndexed(rows, key = { _, step -> step.id }) { index, step ->
                val failed = step.id in failedIds && step.status != DONE && step.status != DROPPED
                val ink = when {
                    failed -> colors.error
                    step.status == DOING -> colors.primary
                    step.status == DROPPED -> colors.onSurfaceVariant.copy(.76f)
                    else -> colors.onSurfaceVariant
                }
                val label = when {
                    failed -> Res.string.task_scale_failed
                    step.status == DONE -> Res.string.chat_task_step_done
                    step.status == DROPPED -> Res.string.execution_skipped
                    step.status == DOING -> Res.string.chat_task_step_doing
                    else -> Res.string.tool_card_plan_state_todo
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 35.dp).padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text((index + 1).toString().padStart(2, '0'), fontFamily = InfinityMonospace,
                        style = MaterialTheme.typography.labelMedium, color = ink)
                    Text(step.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = if (step.status == DONE) colors.onSurface else ink)
                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = ink)
                }
            }
        }
    }
}
