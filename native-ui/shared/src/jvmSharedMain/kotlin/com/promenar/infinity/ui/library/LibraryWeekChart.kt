package com.promenar.infinity.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.library.LibraryDay
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.LocalPaneTransitioning
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityPresetColors
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val monthDay = DateTimeFormatter.ofPattern("MM.dd")

@Composable
internal fun LibraryWeekChart(
    week: List<LibraryDay>,
    selected: LocalDate?,
    wide: Boolean,
    onSelect: (LocalDate?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val chosen = week.indexOfFirst { it.date == selected }
    val picked = week.getOrNull(chosen)
    val highest = week.maxOfOrNull { it.count }
    val total = week.takeIf { it.isNotEmpty() }?.sumOf { it.count.toLong() }
    val weekly = stringResource(Res.string.library_metric_added_week)
    val daily = week.lastOrNull()?.let { stringResource(Res.string.library_metric_added_day, monthDay.format(it.date)) }
    val caption = if (picked == null) weekly else stringResource(Res.string.library_metric_added_day, monthDay.format(picked.date))
    val fullAmount = stringResource(Res.string.library_metric_count, total?.let(::libraryGrouped) ?: "–")
    val amount = if (picked == null) fullAmount else stringResource(Res.string.library_metric_count, libraryGrouped(picked.count))
    val peak = stringResource(Res.string.library_metric_peak, highest?.let(::libraryGrouped) ?: "–")
    val density = LocalDensity.current
    val axisSpace = with(density) { maxOf(26.dp, 16.sp.toDp() + 5.dp) }
    val plotHeight = if (wide) 118.dp else 47.dp
    val motion = rememberAnimationsEnabled()
    val highlight = rememberUpdatedState(if (picked == null) week.lastIndex else chosen)
    val plot = remember(week, colors) {
        Modifier.weekCurve(week, highlight, colors.primary, colors.outlineVariant, colors.surfaceContainerLowest)
    }
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val bodyMedium = MaterialTheme.typography.bodyMedium
    val titleStyle = remember(bodyMedium, colors.onSurfaceVariant, wide) {
        bodyMedium.copy(
            fontFeatureSettings = "tnum",
            color = colors.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            fontSize = if (wide) 15.sp else 13.sp,
        )
    }
    val emphasis = remember(colors.primary, wide) {
        SpanStyle(color = colors.primary, fontSize = if (wide) 18.sp else 14.sp, fontWeight = FontWeight.SemiBold)
    }
    fun title(label: String, number: String) = buildAnnotatedString {
        append(label)
        append("\u2002")
        withStyle(emphasis) { append(number) }
    }
    val displayTitle = remember(caption, amount, emphasis) { title(caption, amount) }
    val paneTransitioning = LocalPaneTransitioning.current
    val reservedCache = remember { LibraryWeekReservedCache() }
    val dayLabelsCache = remember { LibraryWeekDayLabelsCache() }
    Column(Modifier.fillMaxWidth().padding(horizontal = if (wide) 20.dp else 7.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp).heightIn(min = 30.dp)) {
            // 为整周和单日共同预留位置，切换日期时峰值不会突然挤到下一行；分栏过渡期复用旧测宽，停稳后按新宽复测。
            val available = (constraints.maxWidth - with(density) { 6.dp.roundToPx() }).coerceAtLeast(1)
            val mustMeasureReserved = reservedCache.value == null ||
                reservedCache.measurer !== measurer ||
                reservedCache.weekly != weekly ||
                reservedCache.daily != daily ||
                reservedCache.fullAmount != fullAmount ||
                reservedCache.titleStyle != titleStyle ||
                reservedCache.emphasis != emphasis ||
                reservedCache.density != density ||
                (!paneTransitioning && reservedCache.available != available)
            val reservedDp = if (mustMeasureReserved) {
                val measured = listOfNotNull(weekly, daily).map {
                    measurer.measure(title(it, fullAmount), titleStyle, constraints = Constraints(maxWidth = available)).size
                }
                val result = with(density) {
                    measured.maxOf { it.width }.toDp() to measured.maxOf { it.height }.toDp()
                }
                reservedCache.available = available
                reservedCache.measurer = measurer
                reservedCache.weekly = weekly
                reservedCache.daily = daily
                reservedCache.fullAmount = fullAmount
                reservedCache.titleStyle = titleStyle
                reservedCache.emphasis = emphasis
                reservedCache.density = density
                reservedCache.value = result
                result
            } else {
                reservedCache.value!!
            }
            val clampedMinWidth = reservedDp.first.coerceAtMost((maxWidth - 6.dp).coerceAtLeast(0.dp))
            FlowRow(
                Modifier.fillMaxWidth().align(Alignment.Center),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.padding(end = 6.dp).sizeIn(
                        minWidth = clampedMinWidth,
                        minHeight = reservedDp.second,
                    ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(displayTitle, style = titleStyle)
                }
                Text(
                    peak, color = colors.onSurfaceVariant,
                    style = bodyMedium, fontSize = 12.sp, lineHeight = 17.sp,
                )
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(plotHeight + axisSpace)) {
            if (week.isEmpty()) return@BoxWithConstraints
            Spacer(Modifier.fillMaxWidth().height(plotHeight).then(plot))
            val cellWidth = constraints.maxWidth / week.size
            val shortDates = maxWidth < 400.dp
            val style = remember(bodyMedium, wide) {
                bodyMedium.copy(
                    fontSize = if (wide) 12.sp else 11.sp,
                    lineHeight = 16.sp,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                )
            }
            val todayLabel = stringResource(Res.string.recording_today)
            val yesterdayLabel = stringResource(Res.string.recording_yesterday)
            val compactLabels = week.map { day ->
                stringResource(Res.string.library_metric_day, day.date.dayOfMonth.toString())
            }
            // 分栏过渡期跳过每帧 TextMeasurer 重复测量，仅在跨 shortDates 断点、数据变更或停稳时重新测量。
            val mustMeasureDays = dayLabelsCache.labels == null ||
                dayLabelsCache.shortDates != shortDates ||
                dayLabelsCache.week != week ||
                dayLabelsCache.todayLabel != todayLabel ||
                dayLabelsCache.yesterdayLabel != yesterdayLabel ||
                dayLabelsCache.compactLabels != compactLabels ||
                dayLabelsCache.style != style ||
                dayLabelsCache.measurer !== measurer ||
                (!paneTransitioning && dayLabelsCache.cellWidth != cellWidth)
            val dayLabels = if (mustMeasureDays) {
                week.mapIndexed { index, day ->
                    val compact = compactLabels[index]
                    val name = when (index) {
                        week.lastIndex -> todayLabel
                        week.lastIndex - 1 -> yesterdayLabel
                        else -> if (shortDates) compact else monthDay.format(day.date)
                    }
                    when {
                        measurer.measure(name, style = style, softWrap = false).size.width <= cellWidth -> name
                        name != compact && measurer.measure(compact, style = style, softWrap = false).size.width <= cellWidth -> compact
                        else -> day.date.dayOfMonth.toString()
                    }
                }.also { measured ->
                    dayLabelsCache.week = week
                    dayLabelsCache.shortDates = shortDates
                    dayLabelsCache.cellWidth = cellWidth
                    dayLabelsCache.todayLabel = todayLabel
                    dayLabelsCache.yesterdayLabel = yesterdayLabel
                    dayLabelsCache.compactLabels = compactLabels
                    dayLabelsCache.style = style
                    dayLabelsCache.measurer = measurer
                    dayLabelsCache.labels = measured
                }
            } else {
                dayLabelsCache.labels!!
            }
            Row(Modifier.fillMaxSize()) {
                week.forEachIndexed { index, day ->
                    val active = index == chosen
                    val color by animateColorAsState(
                        targetValue = if (active) colors.primary.copy(.09f) else Color.Transparent,
                        animationSpec = tween(if (motion) 170 else 0), label = "library-day",
                    )
                    val label = dayLabels[index]
                    val reading = stringResource(
                        Res.string.library_metric_day_details, day.date.toString(), libraryGrouped(day.count),
                    )
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .testTag("library_day_${day.date}")
                            .clip(RoundedCornerShape(10.dp)).background(color)
                            .clickable(role = Role.Button) { onSelect(if (active) null else day.date) }
                            .clearAndSetSemantics {
                                contentDescription = reading
                                this.selected = active
                            },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            label, style = style, maxLines = 1, softWrap = false,
                            color = if (index == highlight.value) colors.primary else colors.onSurfaceVariant,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/** 每个自然日占用一列。折线、填充和虚线在数据或尺寸变化时重建，选择只影响光标。 */
private fun Modifier.weekCurve(
    week: List<LibraryDay>,
    highlight: State<Int>,
    ink: Color,
    divider: Color,
    paper: Color,
) = drawWithCache {
    val max = (week.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val step = size.width / week.size
    val top = 9.dp.toPx()
    val baseline = size.height - 5.dp.toPx()
    val points = week.mapIndexed { index, day ->
        Offset(step * (index + .5f), baseline - (baseline - top) * day.count / max)
    }
    val line = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (index in 1..points.lastIndex) {
            val from = points[index - 1]
            val to = points[index]
            cubicTo(from.x + step * .42f, from.y, to.x - step * .42f, to.y, to.x, to.y)
        }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(points.last().x, baseline)
        lineTo(points.first().x, baseline)
        close()
    }
    val tint = lerp(ink, InfinityPresetColors[5], .50f)
    val shade = Brush.verticalGradient(listOf(tint.copy(.26f), ink.copy(.015f)), 0f, baseline)
    val gradation = Brush.horizontalGradient(listOf(ink, tint, ink))
    val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)
    val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
    onDrawBehind {
        repeat(3) { index ->
            val y = top + (baseline - top) * index / 2
            drawLine(
                divider.copy(.44f), Offset(step / 2, y), Offset(size.width - step / 2, y),
                .55.dp.toPx(), pathEffect = if (index == 2) null else dash,
            )
        }
        drawPath(area, shade)
        drawPath(line, gradation, style = stroke)
        points.forEachIndexed { index, point ->
            val active = index == highlight.value
            drawLine(
                if (active) ink.copy(.55f) else divider.copy(.6f),
                Offset(point.x, top), Offset(point.x, baseline), .62.dp.toPx(),
            )
            if (active) drawCircle(ink.copy(.16f), 8.dp.toPx(), point)
            drawCircle(ink, if (active) 4.dp.toPx() else 3.dp.toPx(), point)
            drawCircle(paper, if (active) 2.dp.toPx() else 1.7.dp.toPx(), point)
        }
    }
}

private class LibraryWeekReservedCache {
    var available: Int = -1
    var measurer: TextMeasurer? = null
    var weekly: String? = null
    var daily: String? = null
    var fullAmount: String? = null
    var titleStyle: TextStyle? = null
    var emphasis: SpanStyle? = null
    var density: Density? = null
    var value: Pair<Dp, Dp>? = null
}

private class LibraryWeekDayLabelsCache {
    var week: List<LibraryDay>? = null
    var shortDates: Boolean = false
    var cellWidth: Int = -1
    var todayLabel: String = ""
    var yesterdayLabel: String = ""
    var compactLabels: List<String>? = null
    var style: TextStyle? = null
    var measurer: TextMeasurer? = null
    var labels: List<String>? = null
}
