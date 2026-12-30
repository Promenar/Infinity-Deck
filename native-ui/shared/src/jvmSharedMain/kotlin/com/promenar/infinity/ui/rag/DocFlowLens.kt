package com.promenar.infinity.ui.rag

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.doc_flow_read_chapters
import com.promenar.infinity.resources.doc_flow_read_paras
import com.promenar.infinity.resources.doc_flow_read_progress
import org.jetbrains.compose.resources.stringResource

/**
 * 同位置多个标题保留层级最高的一个。整层过密时只保留可区分的上层边界。
 * 返回值 0 是普通相对位置刻度，1 至 6 才表示对应标题层级。
 */
internal fun meterGrid(length: Int, heads: List<DocFlowPart>, slots: Int): IntArray {
    val grid = IntArray(slots + 1)
    if (length <= 0 || heads.isEmpty()) return grid
    for (heading in heads) {
        val i = (heading.start.toDouble() * slots / length).roundToInt().coerceIn(0, slots)
        if (grid[i] == 0 || heading.level < grid[i]) grid[i] = heading.level
    }
    var occupied = 0
    for (level in 1..6) {
        occupied += grid.count { it == level }
        if (occupied > slots * .75f) {
            for (i in grid.indices) if (grid[i] >= level) grid[i] = 0
            break
        }
    }
    return grid
}

/** 微调时每格移动一个真实目标。继续滑动逐渐加速，方便跨过落点附近的密集小节。 */
internal fun lensRank(origin: Int, dxDp: Float, count: Int): Float {
    val delta = dxDp / 14f
    val extra = (abs(delta) - 4f).coerceAtLeast(0f)
    return (origin + delta + sign(delta) * extra * extra * .14f).coerceIn(0f, max(0, count - 1).toFloat())
}

internal class LensState {
    var tracking by mutableStateOf(false)
        private set
    var active by mutableStateOf(false)
        private set
    var rank by mutableFloatStateOf(0f)
        private set
    var chapters by mutableStateOf(false)
        private set
    var count by mutableIntStateOf(0)
        private set
    var target by mutableIntStateOf(0)
        private set
    private var origin = 0

    internal fun begin() {
        tracking = true
        active = false
    }

    fun clear() {
        tracking = false
        active = false
    }

    fun preview(d: DocFlowState, fraction: Float) {
        val cursor = (fraction.coerceIn(0f, 1f) * d.raw.length).toInt()
        // 多章手稿逐章吸附。单章或稀疏标题手稿则逐段微调。
        chapters = d.heads.size >= 32
        count = if (chapters) d.heads.size else d.chunks.size
        if (count == 0) return
        origin = if (chapters) max(0, d.chapterAt(cursor)) else max(0, d.indexAt(cursor))
        tracking = true
        move(d, 0f)
        active = true
    }

    internal fun move(d: DocFlowState, dx: Float) {
        rank = lensRank(origin, dx, count)
        target = (if (chapters) d.heads else d.chunks).getOrNull(rank.roundToInt())?.start ?: 0
    }
}

private fun DocFlowState.seekPortion(fraction: Float) {
    val offset = (fraction.coerceIn(0f, 1f) * raw.length).toInt()
    val start = if (offset == 0) 0 else chunks.getOrNull(indexAt(offset))?.start ?: 0
    if (start != point) jump(start)
}

private fun Modifier.scrub(d: DocFlowState) = pointerInput(d, d.doc, d.form) {
    val lens = d.lens
    awaitEachGesture {
        val pressed = awaitFirstDown()
        if (pressed.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        val start = pressed.position
        val width = size.width.coerceAtLeast(1).toFloat()
        val previous = d.point
        val previousProgress = d.position
        val slop = viewConfiguration.touchSlop.coerceAtMost(7.dp.toPx())
        pressed.consume()
        lens.begin()
        var dragging = false
        var released = false
        var canceled = false
        var pos = start
        try {
            val direct = withTimeoutOrNull(460L) {
                while (!released && !dragging && !canceled) {
                    val event = awaitPointerEvent()
                    val p = event.changes.singleOrNull()
                    if (p == null || p.id != pressed.id || p.isConsumed) {
                        canceled = true
                        break
                    }
                    pos = p.position
                    released = !p.pressed
                    dragging = abs(pos.x - start.x) > slop
                    if (abs(pos.y - start.y) > 146.dp.toPx() || (!dragging && abs(pos.y - start.y) > slop * 2)) canceled = true
                    p.consume()
                }
                true
            }
            if (canceled || !lens.tracking) return@awaitEachGesture
            if (direct == null) lens.preview(d, start.x / width) else d.seekPortion(pos.x / width)
            while (!released && lens.tracking) {
                val p = awaitPointerEvent().changes.singleOrNull()
                if (p == null || p.id != pressed.id || p.isConsumed || abs(p.position.y - start.y) > 146.dp.toPx()) {
                    canceled = true
                    break
                }
                p.consume()
                released = !p.pressed
                if (lens.active) lens.move(d, (p.position.x - start.x) / density) else d.seekPortion(p.position.x / width)
            }
            if (lens.tracking) {
                if (canceled && !lens.active && d.point != previous) {
                    d.jump(previous)
                    d.position = previousProgress
                }
                if (!canceled && released && lens.active) d.jump(lens.target)
            }
        } finally {
            lens.clear()
        }
    }
}

@Composable
internal fun Meter(d: DocFlowState, mod: Modifier) {
    val c = scheme
    val lens = d.lens
    val progress = if (lens.active) lens.target.toFloat() / max(1, d.raw.length) else d.position
    val cursor by animateFloatAsState(progress, tween(if (lens.tracking) 0 else ms / 2), label = "阅读位置")
    val expanded by animateFloatAsState(if (lens.active) 1f else 0f, tween(ms), label = "标尺展开")
    val numericWidth = with(LocalDensity.current) { 34.sp.toDp() + 5.dp }
    val description = stringResource(Res.string.doc_flow_read_progress)
    Row(mod, verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val steps = max(8, (maxWidth.value / 4).toInt())
            val ticks = remember(d.heads, d.raw.length, steps) { meterGrid(d.raw.length, d.heads, steps) }
            val glow = c.primary.copy(alpha = .22f)
            Canvas(
                Modifier.fillMaxSize().semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                    setProgress {
                        d.seekPortion(it)
                        true
                    }
                }.scrub(d),
            ) {
                val y = size.height * .5f
                val space = 2.dp.toPx()
                val width = (size.width - 2 * space).coerceAtLeast(1f)
                val x = cursor * width + space
                val radius = (23f + 6f * expanded).dp.toPx()
                val center = Offset(x, y)
                drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center, radius), radius, center)
                for (i in ticks.indices) {
                    val level = ticks[i]
                    val u = i.toFloat() / steps
                    val t = u * width + space
                    val height = when {
                        level > 0 -> 11f - level * .95f
                        i % 5 == 0 -> 6f
                        else -> 3.3f
                    }
                    val h = (height * (1f + .22f * expanded * (1f - abs(t - x) / radius).coerceAtLeast(0f))).dp.toPx()
                    val color = if (u < cursor) c.primary else c.outline.copy(alpha = if (level > 0) .88f else .40f)
                    drawLine(color, Offset(t, y - h), Offset(t, y + h), 1.5.dp.toPx(), StrokeCap.Round)
                }
                val h = (11f + 2f * expanded).dp.toPx()
                drawLine(c.primary, Offset(x, y - h), Offset(x, y + h), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        Box(Modifier.width(numericWidth), contentAlignment = Alignment.CenterEnd) {
            Label((progress * 100).roundToInt().toString() + "%", size = 12, strong = true, ink = c.primary)
        }
    }
}

@Composable
internal fun LensOverlay(d: DocFlowState) {
    val lens = d.lens
    val duration = ms
    val origin = TransformOrigin(.5f, 1f)
    val spread by animateFloatAsState(if (lens.active) 1f else .55f, tween(duration), label = "局部放大")
    AnimatedVisibility(
        visible = lens.active,
        enter = fadeIn(tween(duration)) + scaleIn(tween(duration), initialScale = .87f, transformOrigin = origin),
        exit = fadeOut(tween(duration)) + scaleOut(tween(duration), targetScale = .92f, transformOrigin = origin),
    ) {
        val c = scheme
        val surface = RoundedCornerShape(21.dp)
        val n = (lens.rank.roundToInt() + 1).coerceAtMost(lens.count)
        val chapter = d.heads.getOrNull(d.chapterAt(lens.target))?.title ?: d.doc.title
        Column(
            Modifier.widthIn(max = 398.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)
                .shadow(12.dp, surface, ambientColor = c.primary, spotColor = c.primary.copy(.32f))
                .background(c.surface.copy(1f), surface).border(1.dp, c.outlineVariant.copy(.64f), surface)
                .padding(horizontal = 17.dp, vertical = 10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val passage = if (lens.chapters) chapter else d.chunks.getOrNull(n - 1)?.let {
                    it.title.ifEmpty { it.raw.take(58).trimStart('>', ' ', '*', '#').substringBefore('\n') }
                } ?: chapter
                Label(passage, Modifier.weight(1f), 14, true, c.onSurface)
                Spacer(Modifier.width(8.dp))
                val units = if (lens.chapters) Res.string.doc_flow_read_chapters else Res.string.doc_flow_read_paras
                Label(stringResource(units, n, lens.count), size = 12, strong = true, ink = c.primary)
            }
            Spacer(Modifier.height(5.dp))
            Canvas(Modifier.fillMaxWidth().height(36.dp)) {
                if (size.width <= 0f) return@Canvas
                val x = size.width / 2f
                val y = size.height / 2f
                val radius = 32.dp.toPx()
                val dx = (20 * spread).dp.toPx()
                val rank = lens.rank
                val center = Offset(x, y)
                val glow = Brush.radialGradient(listOf(c.primary.copy(.18f), Color.Transparent), center, radius)
                drawCircle(glow, radius, center)
                // 中心一格对应一个目标。只绘制可见槽位，边缘按距离渐隐。
                val nearest = rank.roundToInt()
                val half = ceil(x / dx).toInt() + 1
                val range = max(0, nearest - half)..min(lens.count - 1, nearest + half)
                for (i in range) {
                    val at = x + (i - rank) * dx
                    val lag = (abs(at - x) / x).coerceIn(0f, 1f)
                    val scale = 1f - lag * lag
                    val major = lens.chapters || d.chunks.getOrNull(i)?.level != 0
                    val h = ((if (major) 8f else 5f) + 3f * scale).dp.toPx()
                    val ink = if (i <= nearest) c.primary else c.outline
                    drawLine(ink.copy(alpha = .8f * scale), Offset(at, y - h), Offset(at, y + h), 2.dp.toPx(), StrokeCap.Round)
                    if (i < lens.count - 1) {
                        val mid = at + dx * .5f
                        drawLine(c.outline.copy(alpha = .33f * scale), Offset(mid, y - 3.dp.toPx()), Offset(mid, y + 3.dp.toPx()), 1.dp.toPx(), StrokeCap.Round)
                    }
                }
                drawLine(c.primary, Offset(x, 4.dp.toPx()), Offset(x, size.height - 4.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
