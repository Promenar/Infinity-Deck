package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.theme.InfinityPureWhite
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.promenar.infinity.domain.storage.TransferRate
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.theme.usageColors
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.math.*

internal fun transferRateParts(bytes: Long): Pair<String, String> {
    val value = bytes.coerceAtLeast(0)
    val level = when {
        value >= 1L shl 30 -> 3
        value >= 1L shl 20 || value == 0L -> 2
        value >= 1024 -> 1
        else -> 0
    }
    val units = listOf("B/s", "KB/s", "MB/s", "GB/s")
    val amount = value.toDouble() / (1L shl (10 * level))
    return String.format(Locale.ROOT, if (level == 0 || amount >= 100) "%.0f" else "%.1f", amount) to units[level]
}

@Composable
internal fun TransferRateChart(history: List<TransferRate>, wide: Boolean) {
    val colors = MaterialTheme.usageColors
    val scheme = MaterialTheme.colorScheme
    val now = history.lastOrNull()?.second
    var inspected by remember { mutableStateOf<Long?>(null) }
    val selected = history.find { it.second == inspected }
    val sample = selected ?: history.lastOrNull()
    val total = transferRateParts((sample?.down ?: 0) + (sample?.up ?: 0))
    val big = LocalDensity.current.fontScale > 1.15f
    val typography = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    @Composable fun Values() {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 24.dp)) {
                Text(
                    if (selected != null && now != null) stringResource(Res.string.transfer_stream_ago, (now - selected.second).toInt())
                    else stringResource(Res.string.transfer_stream_rate),
                    color = scheme.onSurfaceVariant, style = typography, fontSize = 13.sp,
                )
                if (selected != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(CircleShape).background(scheme.surfaceContainerHigh)
                        .clickable(role = Role.Button) { inspected = null }.padding(horizontal = 9.dp, vertical = 2.dp)) {
                        Text(stringResource(Res.string.transfer_stream_back), color = colors.input,
                            fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val size = if (big) 31 else if (wide) 49 else 43
                Text(total.first, color = scheme.onSurface, fontSize = size.sp, fontWeight = FontWeight.Medium,
                    letterSpacing = (-1.4).sp, lineHeight = (size + 7).sp, style = typography)
                Text(total.second, color = scheme.onSurfaceVariant, fontSize = 14.sp, style = typography,
                    modifier = Modifier.padding(top = 13.dp))
            }
        }
    }

    @Composable fun Rates() {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (down in listOf(true, false)) {
                val tint = if (down) colors.input else colors.output
                val (number, units) = transferRateParts((if (down) sample?.down else sample?.up) ?: 0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (down) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        stringResource(if (down) Res.string.transfer_stream_download else Res.string.transfer_stream_upload),
                        Modifier.size(16.dp), tint)
                    Text(" $number", color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = typography)
                    Text(" $units", color = scheme.onSurfaceVariant, fontSize = 11.sp, style = typography)
                }
            }
        }
    }

    @Composable fun Plot(modifier: Modifier) {
        Column(modifier) {
            val field = Modifier.fillMaxWidth().height(if (wide) 158.dp else 124.dp)
            if (history.none { it.down > 0 || it.up > 0 }) {
                Box(field.drawWithContent {
                    val y = size.height * .72f
                    drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width - 14.dp.toPx(), y), 1.dp.toPx())
                    drawContent()
                }, contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.transfer_stream_quiet), color = scheme.onSurfaceVariant, fontSize = 13.sp)
                }
            } else {
                RatePlot(history, selected?.second, { inspected = it }, field.padding(top = 10.dp))
            }
            val labels = listOf(stringResource(Res.string.transfer_stream_axis), "45", "30", "15",
                stringResource(Res.string.transfer_stream_now))
            Layout(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, end = 14.dp), content = {
                labels.forEach { Text(it, color = scheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, softWrap = false, style = typography) }
            }) { items, constraints ->
                val sizes = items.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
                val width = constraints.maxWidth
                layout(width, sizes.maxOf { it.height }) {
                    sizes.forEachIndexed { index, p ->
                        val x = (width * index.toFloat() / sizes.lastIndex - p.width / 2f).roundToInt()
                        p.place(x.coerceIn(0, width - p.width), 0)
                    }
                }
            }
        }
    }
    if (wide) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(204.dp)) { Values(); Spacer(Modifier.height(8.dp)); Rates() }
            Plot(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.padding(top = 6.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 270.dp * LocalDensity.current.fontScale) {
                    Column { Values(); Rates() }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) { Values(); Rates() }
                }
            }
            Plot(Modifier.fillMaxWidth())
        }
    }
}

internal fun transferSampleAt(fraction: Float, first: Long, last: Long): Long? {
    val time = last - ((1f - fraction) * 60).roundToInt().coerceIn(0, 60)
    if (time == last || first == last) return null
    return if (last - first == 59L) time.coerceAtLeast(first) else time.takeIf { it >= first }
}

/** 只在观测区间内绘线。横坐标锚定采样时间，拖动时复用路径，数据滚动后仍查看同一秒。 */
@Composable
private fun RatePlot(history: List<TransferRate>, selected: Long?, onInspect: (Long?) -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.transfer_stream_chart)
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val colors = MaterialTheme.usageColors
    val currentSelection = rememberUpdatedState(selected)
    val currentHistory = rememberUpdatedState(history)
    fun inspect(fraction: Float, tap: Boolean) {
        val points = currentHistory.value
        val time = transferSampleAt(fraction, points.first().second, points.last().second)
        onInspect(time.takeUnless { tap && it == currentSelection.value })
    }
    val chart = remember(history, colors, sub) {
        Modifier.drawWithCache {
            val peak = history.maxOf { max(it.down, it.up) }.coerceAtLeast(1)
            val t = 1.dp.toPx()
            val w = (size.width - 14 * t).coerceAtLeast(1f)
            val h = size.height - 12 * t
            val dx = w / 60f
            val start = 60 - history.lastIndex
            fun y(i: Int, down: Boolean): Float {
                val point = history[i - start]
                return 4 * t + h * (1f - (if (down) point.down else point.up).toFloat() / peak)
            }
            fun wave(down: Boolean, depth: Float): Path {
                fun point(i: Int): Float {
                    val f = (i + depth * (if (down) 1.5f else -1.8f)).coerceIn(start.toFloat(), 60f)
                    val j = f.toInt()
                    val base = y(j, down) + (y(min(60, j + 1), down) - y(j, down)) * (f - j)
                    return base + (h + 4 * t - base) * depth * .74f
                }
                return Path().apply {
                    moveTo(start * dx, point(start))
                    for (i in start + 1..60) {
                        val x = dx * i
                        val left = point(i - 1)
                        val right = point(i)
                        val lo = min(left, right)
                        val hi = max(left, right)
                        val a = left + (right - point(max(start, i - 2))) / 6
                        val b = right - (point(min(i + 1, 60)) - left) / 6
                        cubicTo(x - dx * .67f, a.coerceIn(lo, hi), x - dx * .33f, b.coerceIn(lo, hi), x, right)
                    }
                }
            }
            val sets = listOf(true, false).map { down ->
                if (history.none { (if (down) it.down else it.up) > 0L }) return@map null
                val main = wave(down, 0f)
                val fill = Path().apply { addPath(main); lineTo(w, h + 5 * t); lineTo(start * dx, h + 5 * t); close() }
                Triple(main, fill, List(24) { wave(down, (it + 1) / 24f) })
            }
            onDrawBehind {
                for (i in 0..60) {
                    val x = i * dx
                    if (i % 15 == 0) drawLine(sub.copy(.12f), Offset(x, 0f), Offset(x, h + 7 * t), .55f * t)
                    val tick = when { i % 15 == 0 -> 0; i % 5 == 0 -> 2; else -> 5 }
                    drawLine(sub.copy(if (i % 5 == 0) .64f else .3f), Offset(x, h + 7 * t), Offset(x, h + tick * t), .7f * t)
                }
                for (i in 0..3) drawLine(sub.copy(.105f), Offset(0f, 4 * t + i * h / 3), Offset(w, 4 * t + i * h / 3), .5f * t)
                val age = currentSelection.value?.let { history.last().second - it } ?: 0L
                val n = 60 - age.toInt().coerceIn(0, history.lastIndex)
                if (age > 0) drawLine(sub.copy(.7f), Offset(n * dx, 0f), Offset(n * dx, h + 4 * t), .8f * t)
                sets.forEachIndexed { k, set ->
                    val (line, fill, mesh) = set ?: return@forEachIndexed
                    val col = if (k == 0) colors.input else colors.output
                    drawPath(fill, Brush.verticalGradient(listOf(col.copy(.17f), col.copy(.09f), col.copy(0f))))
                    mesh.forEachIndexed { i, path -> drawPath(path, col.copy(.33f * (1 - i / 24f).pow(1.3f)), style = Stroke(.7f * t)) }
                    for (i in listOf(12, 6, 3)) drawPath(line, col.copy(if (i == 12) .035f else .082f), style = Stroke(i * t))
                    drawPath(line, Brush.horizontalGradient(listOf(col.copy(.65f), col, lerp(col, InfinityPureWhite, .22f))),
                        style = Stroke(1.55f * t, cap = StrokeCap.Round))
                    val pt = Offset(n * dx, y(n, k == 0))
                    drawCircle(Brush.radialGradient(listOf(col.copy(.46f), col.copy(0f)), pt, t * 12), t * 12, pt)
                    drawCircle(col, t * 3.8f, pt)
                    drawCircle(InfinityPureWhite, t * 1.85f, pt)
                }
            }
        }
    }
    Box(modifier.semantics { contentDescription = label }
        .pointerInput(Unit) { detectTapGestures { inspect(it.x / (size.width - 14.dp.toPx()).coerceAtLeast(1f), true) } }
        .pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
                inspect(change.position.x / (size.width - 14.dp.toPx()).coerceAtLeast(1f), false)
                change.consume()
            }
        }.then(chart))
}
