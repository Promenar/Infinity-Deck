package com.promenar.infinity.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp

/**
 * macOS / Desktop 极光扫描渐变：以纯 Compose 多平台色标相位偏移精确复现旋转光带，
 * 无 Skia 私有 API 依赖且与移动端旋转节律完全一致。
 */
internal actual class ComposerAuroraSweepCache actual constructor(
    private val center: Offset,
    private val colorA: Color,
    private val colorMid: Color,
    private val colorB: Color,
) {
    actual fun brush(waitPass: Boolean, rotationDegrees: Float): Brush {
        val endColor = if (waitPass) colorMid else colorB
        val shift = (rotationDegrees / 360f).mod(1f)
        return rotatedSweepBrush(center, colorA, endColor, shift)
    }

    private fun rotatedSweepBrush(center: Offset, start: Color, end: Color, shift: Float): Brush {
        val knots = floatArrayOf(0f, 70f / 360f, 130f / 360f, 190f / 360f, 1f)
        val colors = arrayOf(start.copy(alpha = 0f), start, end, end.copy(alpha = 0f), end.copy(alpha = 0f))

        fun sample(u: Float): Color {
            val wrapped = u.mod(1f)
            for (i in 0 until knots.lastIndex) {
                val a = knots[i]
                val b = knots[i + 1]
                if (wrapped in a..b) {
                    val span = (b - a).coerceAtLeast(1e-5f)
                    return lerp(colors[i], colors[i + 1], ((wrapped - a) / span).coerceIn(0f, 1f))
                }
            }
            return colors.last()
        }

        val boundaryColor = sample(-shift)
        val stops = mutableListOf(0f to boundaryColor)
        for (i in 0 until 4) {
            val shiftedPos = (knots[i] + shift).mod(1f)
            if (shiftedPos > 1e-4f && shiftedPos < 1f - 1e-4f) {
                stops += shiftedPos to colors[i]
            }
        }
        stops.sortBy { it.first }
        stops += 1f to boundaryColor
        return Brush.sweepGradient(colorStops = stops.toTypedArray(), center = center)
    }
}

/**
 * macOS / Desktop 外圈光晕：采用纯净多平台 Compose 分层光晕（[drawHaloRing]），
 * 空闲态完全零绘制无灰雾污渍，生成与错误态平滑呈现对应主题流光。
 */
internal actual class ComposerHaloRenderer(
    private val colorA: Color,
    private val errorColor: Color,
) {
    actual fun updateGeometry(center: Offset, size: Size, cornerPx: Float, density: Float) = Unit

    actual fun DrawScope.drawHalo(
        state: ComposerGlowState,
        generating: Float,
        error: Float,
        arcEnd: Color,
        reach: Float,
        cornerPx: Float,
        paints: ComposerOutlinePaints,
    ) {
        if (generating > 0.004f) {
            drawHaloRing(
                alpha = generating * 0.72f,
                blur = 14f,
                width = 8f,
                cornerPx = cornerPx,
                colorA = colorA,
                colorB = arcEnd,
                paints = paints,
            )
        }
        if (error > 0.004f) {
            drawHaloRing(
                alpha = error * 0.85f,
                blur = 14f,
                width = 9f,
                cornerPx = cornerPx,
                colorA = errorColor,
                colorB = errorColor,
                paints = paints,
            )
        }
    }
}

@Composable
internal actual fun rememberComposerHaloRenderer(
    colorA: Color,
    colorB: Color,
    errorColor: Color,
    dark: Boolean,
    inspection: Boolean,
    outerHalo: Boolean,
): ComposerHaloRenderer? = remember(colorA, errorColor, inspection, outerHalo) {
    if (!inspection && outerHalo) ComposerHaloRenderer(colorA, errorColor) else null
}
