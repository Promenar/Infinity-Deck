package com.promenar.infinity.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** DstIn 遮罩只取 alpha，颜色分量无意义；不是主题色。 */
private val OpaqueMask = Color.Transparent.copy(alpha = 1f)

/**
 * 滚动容器的上下渐隐边：内容可以继续向某个方向滚动时，该侧边缘淡出，代替生硬的平直裁切。
 * 由调用方按滚动状态传入 [top] / [bottom]，例如 `state.canScrollBackward`。
 */
fun Modifier.verticalFadingEdges(
    top: Boolean,
    bottom: Boolean = false,
    length: Dp = 24.dp,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = length.toPx().coerceAtMost(size.height / 2f)
        if (top && edge > 0f) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, OpaqueMask), startY = 0f, endY = edge),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottom && edge > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(OpaqueMask, Color.Transparent),
                    startY = size.height - edge,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - edge),
                size = Size(size.width, edge),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/** 横向渐隐边：[start] / [end] 为 true 的一侧淡出，用于单行横向滚动的文字。 */
fun Modifier.horizontalFadingEdges(
    start: Boolean,
    end: Boolean,
    length: Dp = 12.dp,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawHorizontalFadeMasks(start = start, end = end, length = length)
    }

/** 在绘制阶段读取 [ScrollState] 可滚动余量，确保首帧不会因 `maxValue == Int.MAX_VALUE` 误绘渐隐，且未溢出时不开离屏层。 */
fun Modifier.horizontalFadingEdges(
    state: ScrollState,
    length: Dp = 12.dp,
): Modifier = graphicsLayer {
    val overflows = state.maxValue in 1 until Int.MAX_VALUE
    compositingStrategy = if (overflows) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}.drawWithContent {
    drawContent()
    val overflows = state.maxValue in 1 until Int.MAX_VALUE
    if (!overflows) return@drawWithContent
    drawHorizontalFadeMasks(start = state.canScrollBackward, end = state.canScrollForward, length = length)
}

private fun DrawScope.drawHorizontalFadeMasks(
    start: Boolean,
    end: Boolean,
    length: Dp,
) {
    val edge = length.toPx().coerceAtMost(size.width / 4f)
    if (start && edge > 0f) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, OpaqueMask), startX = 0f, endX = edge),
            size = Size(edge, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
    if (end && edge > 0f) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(OpaqueMask, Color.Transparent), startX = size.width - edge, endX = size.width),
            topLeft = Offset(size.width - edge, 0f),
            size = Size(edge, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
}
