package com.promenar.infinity.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion

/** 移动键盘选区时只滚出被裁掉的部分，鼠标悬停不会推走当前行。 */
internal suspend fun LazyListState.revealCommand(index: Int) {
    val layout = layoutInfo
    val row = layout.visibleItemsInfo.firstOrNull { it.index == index }
    when {
        row == null || row.offset < layout.viewportStartOffset -> scrollToItem(index)
        row.offset + row.size > layout.viewportEndOffset ->
            scrollToItem(index, (row.size - layout.viewportEndOffset).coerceAtMost(0))
    }
}

@Composable
internal fun commandMotionMillis(): Int =
    if (LocalDesktopReduceMotion.current || LocalInspectionMode.current || !rememberAnimationsEnabled()) 0
    else InfinityMotion.effectiveDurationShort

@Composable
private fun marked(value: String, query: String): AnnotatedString {
    val ink = MaterialTheme.colorScheme.primary
    return remember(value, query, ink) {
        buildAnnotatedString {
            append(value)
            if (query.isNotBlank()) for (term in query.trim().split(commandSpaces)) {
                val start = value.indexOf(term, ignoreCase = true)
                if (start >= 0) addStyle(
                    SpanStyle(color = ink, fontWeight = FontWeight.Bold, background = ink.copy(.09f)),
                    start, start + term.length,
                )
            }
        }
    }
}

@Composable
internal fun CommandCandidateRow(
    title: String,
    subtitle: String,
    trailing: String,
    icon: ImageVector,
    query: String,
    active: Boolean,
    duration: Int,
    hover: () -> Unit,
    pick: () -> Unit,
    modifier: Modifier = Modifier,
    slash: Boolean = false,
    current: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val ink = c.primary
    val t = animateFloatAsState(if (active) 1f else 0f, tween(duration), label = "候选焦点")
    val onHover by rememberUpdatedState(hover)
    Row(
        modifier.fillMaxWidth().heightIn(min = if (subtitle.isEmpty()) 48.dp else 54.dp)
            .clip(RoundedCornerShape(8.dp))
            .drawWithContent {
                val mid = size.height * .5f
                drawLine(c.outlineVariant.copy(.23f), Offset(41.dp.toPx(), size.height - 1f),
                    Offset(size.width, size.height - 1f), 1f)
                val intensity = t.value
                if (intensity > 0f) {
                    drawRect(ink.copy(.12f * intensity))
                    val x = 2.dp.toPx()
                    drawLine(ink.copy(intensity), Offset(x, mid * .54f), Offset(x, mid * 1.46f),
                        2.dp.toPx(), StrokeCap.Round)
                }
                drawContent()
            }
            .infinityPointerHand(enabled)
            .pointerInput(enabled) {
                if (enabled) awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Move && e.changes.any { it.type == PointerType.Mouse }) onHover()
                    }
                }
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = pick)
            .semantics { selected = active }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), if (active || current) ink else c.onSurfaceVariant)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                marked(title, query), color = c.onSurface, maxLines = 1,
                overflow = if (slash) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (slash) InfinityMonospace else MaterialTheme.typography.bodyMedium.fontFamily,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = if (!slash && subtitle.isNotEmpty()) 15.sp else 14.sp,
                    lineHeight = 20.sp,
                ),
            )
            if (subtitle.isNotEmpty()) Text(
                marked(subtitle, query), style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant,
            )
        }
        if (current) Icon(Icons.Rounded.Check, null, Modifier.padding(start = 6.dp).size(14.dp), ink)
        if (trailing.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                marked(trailing, query), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = if (compact) 84.dp else 122.dp),
                style = if (slash) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                color = if (slash && active) ink else c.onSurfaceVariant,
            )
        }
    }
}
