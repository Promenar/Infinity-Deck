package com.promenar.infinity.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** 流弦的决策节点。导线只贯穿本次决策，队列内的其他请求保持各自的边界。 */
@Composable
internal fun DecisionFlowLayout(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val largeType = LocalDensity.current.fontScale > 1.15f
    val diameter = if (largeType) 26.dp else 32.dp
    Row(
        modifier.fillMaxWidth().drawWithCache {
            val center = diameter.toPx() / 2
            val x = if (layoutDirection == LayoutDirection.Ltr) center else size.width - center
            val y = diameter.toPx() + 4.dp.toPx()
            val stroke = .85.dp.toPx()
            val wire = Brush.verticalGradient(listOf(accent.copy(alpha = .42f), accent.copy(alpha = .03f)))
            onDrawBehind {
                if (size.height > y) drawLine(wire, Offset(x, y), Offset(x, size.height), stroke)
            }
        },
        horizontalArrangement = Arrangement.spacedBy(if (largeType) 6.dp else 10.dp),
    ) {
        Box(
            Modifier.size(diameter)
                .background(accent.copy(alpha = .09f), CircleShape)
                .border(.75.dp, accent.copy(alpha = .24f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(if (largeType) 16.dp else 18.dp), tint = accent)
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.weight(1f)) { content() }
        }
    }
}

/** 收放检视器时只改变摆放方式，保留输入焦点、草稿、预览和菜单的组合身份。 */
@Composable
internal fun DecisionFlowColumns(
    lead: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    allowSplit: Boolean = true,
) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Column { lead() }
            Column { actions() }
        },
    ) { children, bounds ->
        val split = allowSplit && bounds.hasBoundedWidth &&
            bounds.maxWidth >= (588.dp * fontScale.coerceAtLeast(1f)).roundToPx()
        val gap = if (split) 24.dp.roundToPx() else 4.dp.roundToPx()
        val columnWidth = if (split) (bounds.maxWidth - gap) / 2 else bounds.maxWidth
        val left = children[0].measure(Constraints.fixedWidth(columnWidth))
        val right = children[1].measure(Constraints.fixedWidth(if (split) bounds.maxWidth - columnWidth - gap else columnWidth))
        val height = if (split) maxOf(left.height, right.height) else left.height + gap + right.height
        layout(bounds.maxWidth, height) {
            left.placeRelative(0, 0)
            right.placeRelative(
                if (split) columnWidth + gap else 0,
                if (split) (height - right.height) / 2 else left.height + gap,
            )
        }
    }
}
