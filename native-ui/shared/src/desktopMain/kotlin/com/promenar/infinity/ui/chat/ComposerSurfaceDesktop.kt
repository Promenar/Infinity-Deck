package com.promenar.infinity.ui.chat

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.clamp01

internal actual fun Modifier.composerAmbientWash(
    state: ComposerGlowState,
    frosted: Boolean,
    palette: MotionPalette,
    motion: GenerationMotion,
    errorColor: Color,
    peak: Float,
): Modifier = drawWithCache {
    val rx = (size.width * 0.78f).coerceAtLeast(1f)
    val ry = maxOf(size.height * 0.95f, 56.dp.toPx())
    val colors = arrayOf(palette.a, palette.b, palette.approval, errorColor)
    val rimPad = 16.dp.toPx()
    val rimHeight = 1.5.dp.toPx()
    val rimEnd = (size.width - rimPad).coerceAtLeast(rimPad + 1f)
    val rimBrushes = if (frosted) {
        Array(colors.size) { index ->
            val peakCol = colors[index]
            Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.25f to Color.Transparent,
                    0.75f to peakCol,
                    1f to Color.Transparent,
                ),
                startX = rimPad,
                endX = rimEnd,
            )
        }
    } else {
        null
    }
    onDrawBehind {
        val gen = state.generating.value
        val error = state.error.value
        if (gen <= 0.004f && error <= 0.004f) return@onDrawBehind
        val anchor = composerWashAnchor(state.scopeCenter, size.width, size.height, density)
        val time = state.timeSeconds
        fun wash(index: Int, alpha: Float) {
            val clamped = clamp01(alpha)
            if (clamped <= 0.004f) return
            drawDesktopAmbientWashEllipse(
                color = colors[index],
                alpha = clamped,
                anchor = anchor,
                rx = rx,
                ry = ry,
            )
            if (rimBrushes != null && size.width > rimPad * 2f) {
                drawRect(
                    brush = rimBrushes[index],
                    topLeft = Offset(rimPad, 0f),
                    size = Size(size.width - rimPad * 2f, rimHeight),
                    alpha = clamp01(alpha * 1.45f),
                )
            }
        }
        if (gen > 0f) for (phase in GenerationMotionPhase.entries) {
            val weight = motion.weight(phase)
            if (weight <= 0.004f) continue
            wash(washColorIndex(phase), peak * gen * weight * washLevel(phase, time, state.act))
        }
        wash(3, peak * 1.3f * error)
    }
}

/**
 * 桌面端输入浮岛内部椭圆环境光绘制：先按浮岛边界裁剪，再对半径 `rx` 的径向圆做纵向缩放（`ry / rx`），
 * 确保压扁的是椭圆光晕本身而非矩形绘制区域，消除宽屏浮岛顶部运行栏处的上下硬截断色带。
 */
internal fun DrawScope.drawDesktopAmbientWashEllipse(
    color: Color,
    alpha: Float,
    anchor: Offset,
    rx: Float,
    ry: Float,
) {
    val clamped = clamp01(alpha)
    if (clamped <= 0.004f || rx <= 0f || ry <= 0f) return
    val radial = Brush.radialGradient(
        colors = listOf(color.copy(alpha = clamped), color.copy(alpha = 0f)),
        center = anchor,
        radius = rx,
    )
    clipRect {
        scale(scaleX = 1f, scaleY = ry / rx, pivot = anchor) {
            drawCircle(brush = radial, radius = rx, center = anchor)
        }
    }
}
