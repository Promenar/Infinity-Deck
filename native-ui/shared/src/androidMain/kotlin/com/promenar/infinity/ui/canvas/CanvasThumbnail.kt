package com.promenar.infinity.ui.canvas

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** 缩略图的排版宽度：画布按手机宽度排版后整体缩小，卡片多窄都不会挤乱网页布局。 */
internal val CanvasThumbnailVirtualWidth = 400.dp

/** Compose Constraints 位打包安全上限，避免极窄或零宽瞬态时按反比放大出越界高度。 */
private const val MAX_CANVAS_THUMBNAIL_VIRTUAL_PX = 8_192

internal data class CanvasThumbnailMetrics(
    val frameWidth: Int,
    val frameHeight: Int,
    val virtualWidthPx: Int,
    val virtualHeightPx: Int,
    val scale: Float,
)

/**
 * 计算缩略图虚拟排版尺寸与等比缩放因子。
 * 折叠屏双侧栏与右侧检视器同时展开时，聊天区可能出现 0 宽或极窄过渡态；
 * 返回 null 表示当前帧无可绘制空间，直接跳过子项测量以避免 Constraints.fixed 溢出崩溃。
 */
internal fun resolveCanvasThumbnailMetrics(
    constraints: Constraints,
    virtualWidthPx: Int,
): CanvasThumbnailMetrics? {
    val safeVirtualWidth = virtualWidthPx.coerceIn(1, MAX_CANVAS_THUMBNAIL_VIRTUAL_PX)
    val frameWidth = (if (constraints.hasBoundedWidth) constraints.maxWidth else safeVirtualWidth)
        .coerceAtLeast(0)
    val frameHeight = (if (constraints.hasBoundedHeight) constraints.maxHeight else frameWidth * 10 / 16)
        .coerceAtLeast(0)
    if (frameWidth <= 0 || frameHeight <= 0) return null
    val scale = frameWidth.toFloat() / safeVirtualWidth.toFloat()
    val rawVirtualHeight = frameHeight.toFloat() / scale
    if (!rawVirtualHeight.isFinite() || rawVirtualHeight <= 0f) return null
    val virtualHeightPx = rawVirtualHeight.roundToInt().coerceIn(1, MAX_CANVAS_THUMBNAIL_VIRTUAL_PX)
    return CanvasThumbnailMetrics(
        frameWidth = frameWidth,
        frameHeight = frameHeight,
        virtualWidthPx = safeVirtualWidth,
        virtualHeightPx = virtualHeightPx,
        scale = scale,
    )
}

/**
 * 按固定虚拟宽度测量内容，再等比缩小到外框大小绘制。外框尺寸由 [modifier] 决定，
 * 虚拟高度随外框宽高比换算，内容超出外框的部分裁掉。
 */
@Composable
internal fun ScaledCanvasThumbnail(
    modifier: Modifier = Modifier,
    virtualWidth: Dp = CanvasThumbnailVirtualWidth,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.clipToBounds()) { measurables, constraints ->
        val metrics = resolveCanvasThumbnailMetrics(constraints, virtualWidth.roundToPx())
        if (metrics == null) {
            val emptyWidth = (if (constraints.hasBoundedWidth) constraints.maxWidth else 0)
                .coerceIn(constraints.minWidth, constraints.maxWidth)
            val emptyHeight = (if (constraints.hasBoundedHeight) constraints.maxHeight else 0)
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            return@Layout layout(emptyWidth, emptyHeight) {}
        }
        val placeables = measurables.map {
            it.measure(Constraints.fixed(metrics.virtualWidthPx, metrics.virtualHeightPx))
        }
        layout(metrics.frameWidth, metrics.frameHeight) {
            placeables.forEach { placeable ->
                placeable.placeWithLayer(0, 0) {
                    scaleX = metrics.scale
                    scaleY = metrics.scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }
}
