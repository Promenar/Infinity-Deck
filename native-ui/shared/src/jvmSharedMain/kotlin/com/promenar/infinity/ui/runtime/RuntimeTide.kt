package com.promenar.infinity.ui.runtime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.usageColors
import kotlin.math.*

@Composable
internal fun RuntimeTide(d: RuntimeMeter, motion: Boolean, probe: Boolean = false, recorded: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val sub = c.onSurfaceVariant
    val warn = MaterialTheme.infinityDomainColors.warning
    val ink = if (d.warning) warn else MaterialTheme.usageColors.input
    val mono = MaterialTheme.typography.bodyMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum")
    var age by remember(d.id) { mutableIntStateOf(0) }
    val series = remember(d.trace) {
        List(30) { d.trace.getOrNull(d.trace.size - 30 + it)?.takeIf { v -> v.isFinite() && v >= 0f } }
    }
    val sample = series[29 - age]
    val value = if (age == 0) d.value else sample?.let {
        if (it == it.toInt().toFloat()) it.toInt().toString() else ((it * 10).roundToInt() / 10f).toString()
    } ?: "—"
    val scale = LocalDensity.current.fontScale
    val meterHeight = (192 + 114 * (scale - 1f).coerceAtLeast(0f)).dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(meterHeight).padding(vertical = 6.dp)) {
        val compact = maxWidth.value / scale < 252
        val stacked = compact || maxOf(d.running, d.waiting, d.attention) >= 1000
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(d.title, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 21.sp, color = c.onSurface,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                Text(d.state, color = if (d.live || d.warning) ink else sub, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (age > 0) "${age} 秒前" else d.label, Modifier.weight(1f), color = sub,
                    fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = if (age > 0) mono else MaterialTheme.typography.bodySmall)
                val sz = if (compact) 21 else 28
                Text(value, Modifier.alignByBaseline(), style = mono, color = c.onSurface, maxLines = 1, softWrap = false,
                    fontWeight = FontWeight.Medium, fontSize = sz.sp, lineHeight = (sz + 6).sp)
                if (d.unit.isNotEmpty()) Text(d.unit, Modifier.padding(start = 5.dp).alignByBaseline(),
                    style = mono, color = sub, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (series.all { it == null } && d.notes.isNotEmpty()) {
                MetricFacts(d, Modifier.fillMaxWidth().weight(1f))
            } else {
                key(d.id) {
                    TideGraph(series, age, motion, ink, Modifier.fillMaxWidth().weight(1f)) { age = it }
                }
                Box(Modifier.fillMaxWidth()) {
                    for (i in 0..3) {
                        val a = 30 - i * 10
                        Text(if (i == 3) (if (recorded) "结束" else "现在") else "−${a}s",
                            Modifier.align(androidx.compose.ui.BiasAlignment(i * 2f / 3f - 1f, 0f)),
                            style = mono, color = if (age == a) ink else sub, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
            if (!probe) Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("运行中" to d.running, "等待中" to d.waiting, "需处理" to d.attention).forEachIndexed { i, (label, n) ->
                    val tint = when {
                        i == 2 && n > 0 -> warn
                        i == 0 && n > 0 -> c.primary
                        else -> c.onSurface
                    }
                    @Composable fun Caption() = Text(label, color = sub, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    @Composable fun Count() = Text(n.toString(), style = mono, color = tint, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (stacked) Column(horizontalAlignment = Alignment.CenterHorizontally) { Caption(); Count() }
                    else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Caption()
                        Count()
                    }
                }
            }
        }
    }
}

// 固定 30 秒窗口。仅连续采样平移一格，切换对象、缺少历史或减少动态时直接定位。
@Composable
private fun TideGraph(
    series: List<Float?>, age: Int, motion: Boolean, ink: Color, modifier: Modifier, inspect: (Int) -> Unit,
) {
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val base = MaterialTheme.colorScheme.surface
    val prior = remember { arrayOf(series) }
    val old = remember(series) { prior[0] }
    SideEffect { prior[0] = series }
    val shift = motion && remember(series) { series != old && old.drop(1) == series.dropLast(1) && old.any { it != null } }
    val progress = remember(series, shift) { Animatable(if (shift) 0f else 1f) }
    LaunchedEffect(progress) { if (shift) progress.animateTo(1f, tween(350, easing = FastOutSlowInEasing)) }
    val selected = rememberUpdatedState(age)
    val data = remember(series, shift) { listOf(if (shift) old.first() else null) + series }
    val peak = remember(series) { series.filterNotNull().maxOrNull()?.takeIf { it > 0f } ?: 1f }
    val prev = remember(old) { old.filterNotNull().maxOrNull()?.takeIf { it > 0f } ?: 1f }
    val plot = remember(data, peak, prev, progress, ink, sub, base) {
        Modifier.drawWithCache {
            val t = 1.dp.toPx()
            val w = (size.width - 10*t).coerceAtLeast(1f)
            val dx = w / 30
            val bottom = size.height - 9*t
            val h = (bottom - 9*t).coerceAtLeast(t)
            val normPeak = peak.coerceAtLeast(Float.MIN_VALUE)
            val baseY = FloatArray(31) { i -> bottom - ((data[i] ?: 0f) / normPeak).coerceAtMost(3f) * h }
            val area = Brush.verticalGradient(listOf(ink.copy(.24f), ink.copy(.075f), ink.copy(.008f)), bottom-h, bottom)
            val edge = Brush.horizontalGradient(listOf(ink.copy(.55f), ink, lerp(ink, InfinityPureWhite, .15f)))
            val dotGlowRadius = 10 * t
            val dotGlow = Brush.radialGradient(listOf(ink.copy(.45f), ink.copy(0f)), Offset.Zero, dotGlowRadius)
            val groups = data.indices.filter { data[it] != null && data.getOrNull(it-1) == null }.map { first ->
                first..(first..30).takeWhile { data[it] != null }.last()
            }
            val singlePoints = groups.filter { it.first == it.last }.map { it.first }
            // 按段预建 13 层样条 Path（0 层为主潮峰，1..12 层为潮线分层）与填充面，平移动画期零重建且严格保持每段独立光栅化与绘制序。
            val groupPaths = groups.filter { it.first < it.last }.map { g ->
                val layers = Array(13) { Path() }
                val fill = Path()
                for (j in 0..12) {
                    val depth = j / 13f
                    val target = layers[j]
                    fun p(i: Int) = baseY[i] + (bottom - baseY[i]) * depth
                    val startX = g.first * dx
                    val startY = p(g.first)
                    target.moveTo(startX, startY)
                    if (j == 0) fill.moveTo(startX, startY)
                    for (i in g.first + 1..g.last) {
                        val a = p(i - 1)
                        val b = p(i)
                        val lo = min(a, b)
                        val hi = max(a, b)
                        val l = (a + (b - p(max(g.first, i - 2))) / 6f).coerceIn(lo, hi)
                        val r = (b - (p(min(g.last, i + 1)) - a) / 6f).coerceIn(lo, hi)
                        val x1 = (i - .67f) * dx
                        val x2 = (i - .33f) * dx
                        val x3 = i * dx
                        target.cubicTo(x1, l, x2, r, x3, b)
                        if (j == 0) fill.cubicTo(x1, l, x2, r, x3, b)
                    }
                    if (j == 0) {
                        fill.lineTo(g.last * dx, bottom)
                        fill.lineTo(startX, bottom)
                        fill.close()
                    }
                }
                TideGroupPaths(layers, fill)
            }
            val layerColors = Array(13) { j ->
                val depth = j / 13f
                ink.copy(.33f * (1f - depth) * (1f - depth))
            }
            val haloColor = ink.copy(.105f)
            val gridMajor = sub.copy(.14f)
            val tickMajor = sub.copy(.55f)
            val tickMinor = sub.copy(.3f)
            val hLineBase = sub.copy(.21f)
            val hLineMid = sub.copy(.10f)
            val cursorColor = ink.copy(.52f)
            val hair = Stroke(.62f*t)
            val halo = Stroke(5*t, cap = StrokeCap.Round)
            val line = Stroke(1.65f*t, cap = StrokeCap.Round)
            onDrawBehind {
                if (size.height < 20*t) return@onDrawBehind
                val ageNow = selected.value
                val u = if (ageNow > 0) 1f else progress.value
                val maxValue = (prev*(1-u) + peak*u).coerceAtLeast(Float.MIN_VALUE)
                val yScale = (normPeak / maxValue).coerceIn(0.33f, 3f)
                fun yAt(i: Int): Float = bottom - ((data[i] ?: 0f) / maxValue).coerceAtMost(3f) * h
                for (i in 0..30) {
                    val x = dx*i
                    if (i%10 == 0) drawLine(gridMajor, Offset(x,bottom-h), Offset(x,bottom), .55f*t)
                    val length = when { i%10 == 0 -> 6; i%5 == 0 -> 4; else -> 2 }
                    drawLine(if (length > 2) tickMajor else tickMinor, Offset(x,bottom+2*t), Offset(x,bottom+(2+length)*t), .75f*t)
                }
                for (i in 0..3) {
                    val py = bottom - h*i/3
                    drawLine(if (i == 0) hLineBase else hLineMid, Offset(0f,py), Offset(w,py), .6f*t)
                }
                // 沿用传输图的限幅三次插值与潮线分层，平移动画期间复用预建路径并按峰值比沿底线纯缩放。
                clipRect(left = (dx*u-2*t).coerceAtLeast(0f), right = w, bottom = bottom+2*t) {
                    translate(left = dx*(1-u)) {
                        if (groupPaths.isNotEmpty()) {
                            if (abs(yScale - 1f) < 1e-4f) {
                                for (gp in groupPaths) {
                                    drawTideLayers(gp.layers, gp.fill, haloColor, edge, area, layerColors, halo, line, hair)
                                }
                            } else {
                                scale(scaleX = 1f, scaleY = yScale, pivot = Offset(0f, bottom)) {
                                    for (gp in groupPaths) {
                                        drawTideLayers(gp.layers, gp.fill, haloColor, edge, area, layerColors, halo, line, hair)
                                    }
                                }
                            }
                        }
                        for (idx in singlePoints) {
                            drawCircle(ink, 1.9f * t, Offset(idx * dx, yAt(idx)))
                        }
                    }
                }
                val n = 30-ageNow
                val x = n*dx
                if (ageNow > 0 || data[n] != null)
                    drawLine(cursorColor,Offset(x,bottom-h-3*t),Offset(x,bottom+7*t),.85f*t)
                if (data[n] != null) {
                    val v = 1-u
                    val a = yAt(29)
                    val b = yAt(30)
                    val y28 = yAt(if (data[28] != null) 28 else 29)
                    val l = (a+(b-y28)/6).coerceIn(min(a,b),max(a,b))
                    val r = b-(b-a)/6
                    val py = if (u < 1f && data[29] != null) a*v*v*v+3*l*v*v*u+3*r*v*u*u+b*u*u*u else yAt(n)
                    val pt = Offset(x,py)
                    val alpha = if (data[29] == null) u else 1f
                    translate(left = pt.x, top = pt.y) {
                        drawCircle(brush = dotGlow, radius = dotGlowRadius, center = Offset.Zero, alpha = alpha)
                    }
                    drawCircle(base.copy(alpha),4.3f*t,pt)
                    drawCircle(ink.copy(alpha),3.65f*t,pt)
                    drawCircle(InfinityPureWhite.copy(alpha),1.65f*t,pt)
                }
            }
        }
    }
    Box(modifier.semantics { contentDescription = "近 30 秒，已采样 ${series.count { it != null }} 次" }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = (size.width - 10.dp.toPx()).coerceAtLeast(1f)
                fun pick(x: Float) = inspect(((1-x/w)*30).roundToInt().coerceIn(0,29))
                try {
                    pick(down.position.x)
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!e.pressed || e.isConsumed) break
                        val delta = e.position - down.position
                        if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                        if (abs(delta.x) > viewConfiguration.touchSlop) e.consume()
                        pick(e.position.x)
                    }
                } finally { inspect(0) }
            }
        }.then(plot))
}

private class TideGroupPaths(
    val layers: Array<Path>,
    val fill: Path,
)

private fun DrawScope.drawTideLayers(
    layerPaths: Array<Path>,
    fillPath: Path,
    haloColor: Color,
    edge: Brush,
    area: Brush,
    layerColors: Array<Color>,
    halo: Stroke,
    line: Stroke,
    hair: Stroke,
) {
    drawPath(layerPaths[0], haloColor, style = halo)
    drawPath(layerPaths[0], edge, style = line)
    drawPath(fillPath, area)
    for (j in 1..12) {
        drawPath(layerPaths[j], layerColors[j], style = hair)
    }
}

@Composable
private fun MetricFacts(meter: RuntimeMeter, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.Center) {
        meter.notes.take(2).forEach { (label, value) ->
            HorizontalDivider(thickness = .6.dp, color = colors.outlineVariant.copy(alpha = .54f))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Text(value, color = colors.onSurface, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
