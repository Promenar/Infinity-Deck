package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.InfinityPureBlack

/**
 * 弹出菜单与浮层的透明阴影呼吸区（放置在 `graphicsLayer` 内、`Surface` 外）：
 * - 在 `0 < alpha < 1` 过渡期间确保离屏 `saveLayer` 完整容纳外扩阴影，彻底消除卡片边缘硬裁切与末帧阴影突现；
 * - 左右留白 16dp 与窗口最小安全边距对齐，Popup 贴边时不会被系统窗口边界强行推回；
 * - 顶部 12dp、底部 20dp 完整覆盖向下偏移的柔和扩散阴影。
 */
internal val InfinityPopupHaloStart: Dp = 16.dp
internal val InfinityPopupHaloEnd: Dp = 16.dp
internal val InfinityPopupHaloTop: Dp = 12.dp
internal val InfinityPopupHaloBottom: Dp = 20.dp

val InfinityPopupHaloPadding: PaddingValues = PaddingValues(
    start = InfinityPopupHaloStart,
    top = InfinityPopupHaloTop,
    end = InfinityPopupHaloEnd,
    bottom = InfinityPopupHaloBottom,
)

/** 呼吸区的像素尺寸，供 `PopupPositionProvider` 与自定义 `Layout` 反向补偿偏移，保持可见卡片位置丝毫不差。 */
data class InfinityPopupHaloPx(
    val start: Int = 0,
    val top: Int = 0,
    val end: Int = 0,
    val bottom: Int = 0,
) {
    val horizontal: Int get() = start + end
    val vertical: Int get() = top + bottom

    companion object {
        val Zero = InfinityPopupHaloPx()

        fun from(density: Density): InfinityPopupHaloPx = with(density) {
            InfinityPopupHaloPx(
                start = InfinityPopupHaloStart.roundToPx(),
                top = InfinityPopupHaloTop.roundToPx(),
                end = InfinityPopupHaloEnd.roundToPx(),
                bottom = InfinityPopupHaloBottom.roundToPx(),
            )
        }
    }
}

/**
 * 将外层呼吸区坐标系中的缩放锚点精确映射回内部可见卡片的四个角点，
 * 避免带呼吸区缩放时锚点漂移到卡片外的透明留白区域。
 */
internal fun resolvePopupHaloTransformOrigin(
    size: Size,
    density: Density,
    anchorRight: Boolean,
    anchorBottom: Boolean,
): TransformOrigin {
    if (size.width <= 0f || size.height <= 0f) {
        return TransformOrigin(if (anchorRight) 1f else 0f, if (anchorBottom) 1f else 0f)
    }
    val startPx = with(density) { InfinityPopupHaloStart.toPx() }
    val endPx = with(density) { InfinityPopupHaloEnd.toPx() }
    val topPx = with(density) { InfinityPopupHaloTop.toPx() }
    val bottomPx = with(density) { InfinityPopupHaloBottom.toPx() }
    val pivotX = if (anchorRight) (size.width - endPx) / size.width else startPx / size.width
    val pivotY = if (anchorBottom) (size.height - bottomPx) / size.height else topPx / size.height
    return TransformOrigin(
        pivotFractionX = pivotX.coerceIn(0f, 1f),
        pivotFractionY = pivotY.coerceIn(0f, 1f),
    )
}

/**
 * 全站弹出菜单与浮层统一双层 2D 阴影（Android / macOS Compose 跨端一致，不依赖系统 3D 光照阴影）：
 * 1. 紧贴接触影（radius = 3dp, y = 1dp）：保证浅色与深色底面上卡片轮廓清晰；
 * 2. 柔和扩散影（radius = 13dp, y = 5dp）：自然悬浮层次，且边界严格落在呼吸区内零裁切。
 */
fun Modifier.infinityPopupDropShadow(
    shape: Shape,
    dark: Boolean,
    obsidian: Boolean,
): Modifier {
    val contactAlpha = when {
        dark && obsidian -> 0.42f
        dark -> 0.34f
        else -> 0.08f
    }
    val ambientAlpha = when {
        dark && obsidian -> 0.52f
        dark -> 0.40f
        else -> 0.14f
    }
    return this
        .dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = 13.dp,
                color = InfinityPureBlack,
                spread = 0.dp,
                offset = DpOffset(0.dp, 5.dp),
                alpha = ambientAlpha,
            ),
        )
        .dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = 3.dp,
                color = InfinityPureBlack,
                spread = 0.dp,
                offset = DpOffset(0.dp, 1.dp),
                alpha = contactAlpha,
            ),
        )
}
