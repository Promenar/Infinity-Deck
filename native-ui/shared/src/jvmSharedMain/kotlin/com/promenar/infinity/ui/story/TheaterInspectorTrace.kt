package com.promenar.infinity.ui.story

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.story.orchestration.StoryChapterBookmarkItem
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.abs

private fun DrawScope.inspectorPin(at: Offset, tone: Color) {
    val halo = 7.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(tone.copy(alpha = 0.44f), Color.Transparent), at, halo), halo, at)
    drawCircle(tone, 2.6.dp.toPx(), at)
}

@Composable
internal fun InspectorMeter(
    label: String,
    value: String,
    target: Float,
    progress: () -> Float,
    tone: Color,
    track: Color,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.9f),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // 语义始终读出目标值，只有画布订阅动画帧。
        Canvas(Modifier.weight(1.2f).height(9.dp).progressSemantics(target)) {
            val stroke = 1.5.dp.toPx()
            val width = (size.width - stroke).coerceAtLeast(0f)
            val start = Offset(stroke / 2f, center.y)
            drawLine(track, start, start + Offset(width, 0f), stroke, StrokeCap.Round)
            drawLine(tone, start, start + Offset(progress() * width, 0f), stroke, StrokeCap.Round)
        }
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = tone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 创建时间从左至右，离开当前分支的节点上移，不推断具体分叉点。 */
@Composable
internal fun InspectorChapterThread(saves: List<StoryChapterBookmarkItem>, modifier: Modifier) {
    val ordered = remember(saves) { saves.sortedBy { it.createdAt }.takeLast(14) }
    if (ordered.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.primary
    val track = scheme.onSurface.copy(alpha = 0.2f)
    Canvas(modifier.height(18.dp)) {
        val x0 = 6.dp.toPx()
        val y = center.y + 2.dp.toPx()
        val stride = ((size.width - x0 * 2) / ordered.size).coerceIn(0f, 22.dp.toPx())
        drawLine(track, Offset(size.width - x0 - stride * ordered.size, y), Offset(size.width - x0, y), 1.dp.toPx())
        ordered.forEachIndexed { index, item ->
            val x = size.width - x0 - (ordered.lastIndex - index) * stride
            when {
                item.isCurrentHead -> inspectorPin(Offset(x, y), ink)
                item.isOnActiveBranch -> drawCircle(ink, 1.8.dp.toPx(), Offset(x, y))
                else -> {
                    val off = Offset(x, y - 6.dp.toPx())
                    drawLine(track, Offset(x, y), off, 1.dp.toPx())
                    drawCircle(ink.copy(alpha = 0.72f), 1.7.dp.toPx(), off, style = Stroke(0.8.dp.toPx()))
                }
            }
        }
    }
}

@Composable
internal fun InspectorLedgerSection(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val rule = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(
        modifier.fillMaxWidth().drawWithContent {
            drawLine(rule, Offset.Zero, Offset(size.width, 0f), 0.6.dp.toPx())
            drawContent()
        }.padding(vertical = 10.dp),
    ) {
        content()
    }
}

@Composable
internal fun InspectorLedgerNumber(number: Int, modifier: Modifier = Modifier) {
    Text(
        text = number.toString().padStart(2, '0'),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = InfinityMonospace, fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        softWrap = false,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
internal fun InspectorChronology(number: Int, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        InspectorLedgerNumber(number, Modifier.padding(top = 12.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
internal fun InspectorGraphArrow() {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.padding(horizontal = 6.dp).size(width = 21.dp, height = 12.dp)) {
        val start = Offset(0f, center.y)
        val end = Offset(size.width, center.y)
        val stroke = 1.dp.toPx()
        drawLine(ink, start, end, stroke)
        drawCircle(ink, 1.8.dp.toPx(), start)
        drawLine(ink, end, end - Offset(4.dp.toPx(), 3.dp.toPx()), stroke)
        drawLine(ink, end, end - Offset(4.dp.toPx(), -3.dp.toPx()), stroke)
    }
}

@Composable
internal fun InspectorMatrixMark(score: Int, tone: Color, modifier: Modifier) {
    Canvas(modifier.fillMaxWidth().height(5.dp).padding(horizontal = 4.dp)) {
        val endX = center.x + center.x * score.coerceIn(-100, 100) / 100f
        drawLine(tone.copy(alpha = 0.22f), Offset(0f, center.y), Offset(size.width, center.y), 0.7.dp.toPx())
        drawLine(tone, center, Offset(endX, center.y), 1.4.dp.toPx(), StrokeCap.Round)
        drawCircle(tone, 1.5.dp.toPx(), Offset(endX, center.y))
    }
}

/** 只连接已投影的关系，线宽表达该方向的强度。 */
@Composable
internal fun InspectorPairHeading(
    a: TheaterRelationActorOption,
    b: TheaterRelationActorOption,
    forward: StoryRelationEdge?,
    reverse: StoryRelationEdge?,
    badge: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    fun ink(score: Int?) = when {
        score == null -> Color.Transparent
        score >= 50 -> domain.success
        score >= 15 -> scheme.primary
        score <= -15 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TheaterActorAvatar(a.name, a.avatarPath, a.avatarColor, seed = a.id, size = 24.dp)
        Text(a.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (forward != null || reverse != null) {
            Canvas(Modifier.width(36.dp).height(24.dp)) {
                fun link(edge: StoryRelationEdge?, right: Boolean) {
                    if (edge == null) return
                    val color = ink(edge.attitude)
                    val sx = if (right) 0f else size.width
                    val dx = if (right) size.width else -size.width
                    val y = center.y + (if (right) -1f else 1f) * 3.dp.toPx()
                    val mid = y + (if (right) -1f else 1f) * 6.dp.toPx()
                    val path = Path().apply {
                        moveTo(sx, y)
                        cubicTo(sx + dx * 0.33f, mid, sx + dx * 0.66f, mid, sx + dx, y)
                    }
                    drawPath(path, color, style = Stroke((0.7f + abs(edge.attitude) * 0.013f).dp.toPx(), cap = StrokeCap.Round))
                    val arrow = Offset(sx + dx, y)
                    val a1 = Offset(sx + dx * 0.86f, y)
                    val a2 = Offset(sx + dx * 0.95f, mid + (y - mid) * 0.18f)
                    drawLine(color, arrow, a1, 1.2.dp.toPx(), StrokeCap.Round)
                    drawLine(color, arrow, a2, 1.2.dp.toPx(), StrokeCap.Round)
                }
                link(forward, true)
                link(reverse, false)
            }
        } else {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
        }
        TheaterActorAvatar(b.name, b.avatarPath, b.avatarColor, seed = b.id, size = 24.dp)
        Text(b.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        badge()
    }
}
