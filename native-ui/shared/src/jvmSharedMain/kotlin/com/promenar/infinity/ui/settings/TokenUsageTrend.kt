package com.promenar.infinity.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.repository.DailyTokenStats
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.theme.UsageColors
import com.promenar.infinity.ui.theme.usageColors
import org.jetbrains.compose.resources.stringResource
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val monthDay = DateTimeFormatter.ofPattern("MM/dd")

@Composable
internal fun TokenUsageTrend(trend: List<DailyTokenStats>, wide: Boolean) {
    val days = remember(trend) { usageTrendSlots(trend) }
    if (days.isEmpty()) return
    val colors = MaterialTheme.usageColors
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    val picked = days.indexOfFirst { it.date.toString() == selection }.takeIf { it >= 0 } ?: days.lastIndex
    val slot = days[picked]
    val row = slot.record
    val label = stringResource(Res.string.usage_missing)
    val selectedIndex = rememberUpdatedState(picked)
    val inspecting = LocalInspectionMode.current
    val plot = remember(days, colors, inspecting) {
        Modifier.tidePlot(days, colors, selectedIndex, cacheOffscreen = !inspecting)
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically) {
        UsageText(stringResource(Res.string.usage_seven), 14, weight = FontWeight.Medium)
        Row(
            Modifier.weight(1f).padding(start = 6.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
        ) {
            UsageText(monthDay.format(slot.date), 12, muted)
            Spacer(Modifier.width(8.dp))
            UsageText(
                row?.let { usageNumber(it.totalTokens) } ?: label, 13,
                if (row != null) colors.input else muted, FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false), fit = true,
            )
            if (row != null) UsageText(" " + stringResource(Res.string.token_tokens), 11, muted)
        }
    }
    // 纵向交给宿主列表。手指越过横向滑动阈值后再接管，保留轻点选日。
    Box(
        Modifier.fillMaxWidth().padding(top = 4.dp).height(if (wide) 174.dp else 147.dp)
            .then(plot).pointerInput(days) {
                awaitEachGesture {
                    val start = awaitFirstDown(requireUnconsumed = false)
                    fun locate(x: Float) {
                        val i = (x / size.width.coerceAtLeast(1) * days.size).toInt().coerceIn(days.indices)
                        selection = days[i].date.toString()
                    }
                    var dragging = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == start.id } ?: break
                        if (change.isConsumed) break
                        if (!change.pressed) {
                            locate(change.position.x)
                            break
                        }
                        val delta = change.position - start.position
                        if (!dragging && abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                        if (abs(delta.x) > viewConfiguration.touchSlop) dragging = true
                        if (dragging) {
                            locate(change.position.x)
                            change.consume()
                        }
                    }
                }
            },
    )
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        days.forEachIndexed { index, day ->
            val active = index == picked
            val date = monthDay.format(day.date)
            val entry = day.record
            val description = if (entry == null) "$date, $label" else stringResource(
                Res.string.usage_stack, date, usageNumber(entry.inputTokens), usageNumber(entry.outputTokens),
                usageRate(entry.cache.hitRate),
            )
            Box(
                Modifier.weight(1f).heightIn(min = 34.dp)
                    .selectable(active, role = Role.RadioButton) { selection = day.date.toString() }
                    .semantics(mergeDescendants = true) { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                UsageText(
                    day.date.toString().takeLast(2), 12,
                    when {
                        active -> colors.input
                        entry == null -> muted.copy(alpha = .65f)
                        else -> muted
                    },
                    if (active) FontWeight.Bold else FontWeight.Normal,
                    Modifier.background(if (active) colors.input.copy(.11f) else Color.Transparent, RoundedCornerShape(7.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
    }
    val input = row?.let { compactUsageCount(it.inputTokens) } ?: "—"
    val output = row?.let { compactUsageCount(it.outputTokens) } ?: "—"
    FlowRow(Modifier.fillMaxWidth().heightIn(min = 26.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        UsageLegend(stringResource(Res.string.token_input_label), input, colors.input)
        UsageLegend(stringResource(Res.string.token_output_label), output, colors.output)
        UsageLegend(stringResource(Res.string.usage_hit), usageRate(row?.cache?.hitRate), null)
    }
}

@Composable
private fun UsageLegend(name: String, value: String, tint: Color?) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (tint != null) Box(Modifier.size(6.dp).background(tint))
        UsageText(name, 11, MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, end = 5.dp))
        UsageText(value, 12, weight = FontWeight.Medium)
    }
}

/** 计算静态潮汐离屏层的录制尺寸与顶缘偏移，上下预留外发光安全边距避免底缘 5dp 描边光晕被裁切。 */
internal fun tidePlotLayerBounds(
    widthPx: Float,
    heightPx: Float,
    verticalPadPx: Float,
): Pair<IntSize, IntOffset> {
    val padY = ceil(verticalPadPx).toInt().coerceAtLeast(0)
    val recW = ceil(widthPx).toInt().coerceAtLeast(0)
    val recH = if (heightPx > 0f) ceil(heightPx).toInt() + padY * 2 else 0
    return IntSize(recW, recH) to IntOffset(0, -padY)
}

/** 静态背景层绘制（网格线 + 渐变填充 + 潮汐粒子 + 22 条三次贝塞尔曲线）；离屏缓存与直绘共用同一实现确保像素 100% 一致。 */
private fun DrawScope.drawTideStaticBackground(
    plotWidth: Float,
    top: Float,
    height: Float,
    hair: Float,
    dotRadiusPx: Float,
    glowStrokePx: Float,
    mainStrokePx: Float,
    fills: List<Pair<Path, Brush>>,
    points: List<Pair<Offset, Color>>,
    strokes: List<Pair<Path, Color>>,
    dividerColor: Color,
) {
    for (j in 0..4) {
        val py = top + height * j / 4
        drawLine(dividerColor.copy(alpha = if (j == 4) 1f else .7f), Offset(0f, py), Offset(plotWidth, py), hair)
    }
    for ((path, brush) in fills) drawPath(path, brush)
    for ((point, color) in points) drawCircle(color, dotRadiusPx, point)
    for ((path, tint) in strokes) {
        if (tint.alpha == 1f) drawPath(path, tint.copy(.12f), style = Stroke(glowStrokePx))
        drawPath(path, tint, style = Stroke(if (tint.alpha == 1f) mainStrokePx else hair))
    }
}

/** 上沿为总量，内沿为输入。丝线与两条边界按相同的三次曲线插值，缺日分段；静态背景层离屏缓存，选日仅重画轻量前景。 */
private fun Modifier.tidePlot(
    days: List<UsageDay>,
    colors: UsageColors,
    selected: State<Int>,
    cacheOffscreen: Boolean = true,
) = drawWithCache {
    val peak = days.maxOf { it.record?.totalTokens ?: 0L }.coerceAtLeast(1L)
    val plotWidth = size.width
    val step = plotWidth / days.size
    val top = 13.dp.toPx()
    val bottom = size.height - 1.dp.toPx()
    val height = bottom - top
    fun x(i: Int) = (i + .5f) * step
    fun y(value: Long) = bottom - height * (value.toDouble() / peak).toFloat()
    val total = days.map { y(it.record?.totalTokens ?: 0L) }
    val input = days.map { y(it.record?.inputTokens ?: 0L) }
    val strokes = mutableListOf<Pair<Path, Color>>()
    val fills = mutableListOf<Pair<Path, Brush>>()
    val points = mutableListOf<Pair<Offset, Color>>()
    val groups = mutableListOf<MutableList<Int>>()
    for (i in days.indices) {
        if (days[i].record == null) continue
        if (i == 0 || days[i - 1].record == null) groups.add(mutableListOf())
        groups.last().add(i)
    }
    fun curve(group: List<Int>, line: List<Float>) = Path().apply {
        moveTo(x(group.first()), line[group.first()])
        for (i in group.drop(1)) {
            val middle = (x(i - 1) + x(i)) / 2
            cubicTo(middle, line[i - 1], middle, line[i], x(i), line[i])
        }
    }
    val subdivisions = max(24, (step / 1.2.dp.toPx()).roundToInt())
    for (group in groups) {
        for ((line, tint) in listOf(total to colors.output, input to colors.input)) {
            val fill = curve(group, line)
            fill.lineTo(x(group.last()), bottom)
            fill.lineTo(x(group.first()), bottom)
            fill.close()
            fills += fill to Brush.verticalGradient(listOf(tint.copy(.28f), tint.copy(.075f), tint.copy(.008f)), top, bottom)
        }
        for (k in 1..15) {
            val strand = input.map { it + (bottom - it) * k / 16f }
            strokes += curve(group, strand) to colors.input.copy(.28f * (16 - k) / 16f)
        }
        for (k in 1..5) {
            strokes += curve(group, days.indices.map { total[it] + (input[it] - total[it]) * k / 6f }) to colors.output.copy(.24f)
        }
        strokes += curve(group, total) to colors.output
        strokes += curve(group, input) to colors.input
        for (i in group.drop(1)) {
            for (k in 0 until subdivisions) {
                val u = k.toFloat() / subdivisions
                val eased = u * u * (3 - 2 * u)
                val px = x(i - 1) + step * (u * 1.5f - u * u * 1.5f + u * u * u)
                val high = total[i - 1] * (1 - eased) + total[i] * eased
                val low = input[i - 1] * (1 - eased) + input[i] * eased
                if (low <= high) continue
                for (j in 1..4) {
                    val phase = (k * 13 + j * 31 + i * 19) % 23
                    val ratio = (j + phase / 23f) / 5f
                    val tint = lerp(colors.output, colors.input, ratio)
                    points += Offset(px, high + (low - high) * ratio) to tint.copy(.14f + phase / 80f)
                }
            }
        }
    }
    val hair = .55.dp.toPx()
    val dotRadiusPx = .46.dp.toPx()
    val glowStrokePx = 5.dp.toPx()
    val mainStrokePx = 1.55.dp.toPx()
    val radius = 4.dp.toPx()
    val halos = days.indices.map { i ->
        Brush.radialGradient(listOf(colors.input.copy(.32f), Color.Transparent), Offset(x(i), input[i]), radius * 4)
    }
    val (layerSize, layerTopLeft) = tidePlotLayerBounds(size.width, size.height, 3.dp.toPx())
    val staticLayer = if (cacheOffscreen && layerSize.width > 0 && layerSize.height > 0) {
        obtainGraphicsLayer().apply {
            // 显式开启 Offscreen 离屏合成，使 RenderThread 仅在数据/尺寸变化时栅格化一次 22 条曲线与数百粒子，
            // 选日拖拽与滚动重绘时只提交单次离屏纹理贴图，消除 RenderThread 36ms 尖峰。
            compositingStrategy = LayerCompositingStrategy.Offscreen
            topLeft = layerTopLeft
            record(
                density = this@drawWithCache,
                layoutDirection = layoutDirection,
                size = layerSize,
            ) {
                translate(top = -layerTopLeft.y.toFloat()) {
                    drawTideStaticBackground(
                        plotWidth = plotWidth,
                        top = top,
                        height = height,
                        hair = hair,
                        dotRadiusPx = dotRadiusPx,
                        glowStrokePx = glowStrokePx,
                        mainStrokePx = mainStrokePx,
                        fills = fills,
                        points = points,
                        strokes = strokes,
                        dividerColor = colors.divider,
                    )
                }
            }
        }
    } else {
        null
    }
    // 命中离屏缓存时不再由 onDrawBehind 闭包持有数百粒子与 Path 引用，降低常驻内存。
    val fallbackFills = if (staticLayer == null) fills else emptyList()
    val fallbackPoints = if (staticLayer == null) points else emptyList()
    val fallbackStrokes = if (staticLayer == null) strokes else emptyList()
    onDrawBehind {
        if (staticLayer != null) {
            drawLayer(staticLayer)
        } else {
            drawTideStaticBackground(
                plotWidth = plotWidth,
                top = top,
                height = height,
                hair = hair,
                dotRadiusPx = dotRadiusPx,
                glowStrokePx = glowStrokePx,
                mainStrokePx = mainStrokePx,
                fills = fallbackFills,
                points = fallbackPoints,
                strokes = fallbackStrokes,
                dividerColor = colors.divider,
            )
        }
        val i = selected.value
        for (group in groups) {
            if (group.size == 1 && group.first() != i) {
                val j = group.first()
                drawLine(colors.input, Offset(x(j), bottom), Offset(x(j), input[j]), radius)
                drawLine(colors.output, Offset(x(j), input[j]), Offset(x(j), total[j]), radius)
                drawCircle(colors.output, radius * .65f, Offset(x(j), total[j]))
            }
        }
        val center = x(i)
        drawLine(colors.input.copy(.5f), Offset(center, top * .4f), Offset(center, bottom), hair)
        if (days[i].record != null) {
            drawCircle(halos[i], radius * 4, Offset(center, input[i]))
            fun interval(start: Float, end: Float, tint: Color) {
                if (end <= start) return
                val pad = min((end - start) / 5, 1.dp.toPx())
                drawLine(tint, Offset(center, start + pad), Offset(center, end - pad), 2.6.dp.toPx())
                for (py in listOf(start, end)) {
                    drawLine(tint, Offset(center - radius, py), Offset(center + radius, py), 1.4.dp.toPx())
                }
            }
            interval(total[i], input[i], colors.output)
            interval(input[i], bottom, colors.input)
            if (total[i] == bottom) drawCircle(colors.input, radius * .65f, Offset(center, bottom))
        }
    }
}
