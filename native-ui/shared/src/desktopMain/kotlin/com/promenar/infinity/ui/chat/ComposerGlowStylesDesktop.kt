package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.clamp01

/**
 * macOS / Desktop 浮岛外圈与描边状态：采用纯净多平台 Compose 分层流光与梯度描边，
 * 空闲态零绘制无灰雾污渍，生成/聚焦态呈现与移动端一致的斜向渐变柔和呼吸光晕。
 */
internal actual class ComposerOutlinePaints actual constructor(
    actual val inspection: Boolean,
) {
    private var cachedWidth = Float.NaN
    private var cachedHeight = Float.NaN
    private var cachedColorA = 0
    private var cachedColorB = 0
    private var cachedBrush: Brush? = null

    fun edgeBrush(width: Float, height: Float, colorA: Color, colorB: Color): Brush {
        val argbA = colorA.toArgb()
        val argbB = colorB.toArgb()
        val existing = cachedBrush
        if (existing != null && cachedWidth == width && cachedHeight == height && cachedColorA == argbA && cachedColorB == argbB) {
            return existing
        }
        return Brush.linearGradient(
            colors = listOf(colorA, colorB),
            start = Offset.Zero,
            end = Offset(width, height),
        ).also {
            cachedWidth = width
            cachedHeight = height
            cachedColorA = argbA
            cachedColorB = argbB
            cachedBrush = it
        }
    }
}

internal actual fun DrawScope.drawHaloRing(
    alpha: Float,
    blur: Float,
    width: Float,
    cornerPx: Float,
    colorA: Color,
    colorB: Color,
    paints: ComposerOutlinePaints,
) {
    val clamped = clamp01(alpha)
    if (clamped <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val blurPx = blur * density
    val baseStrokePx = width * density
    val brush = if (colorA == colorB) null else paints.edgeBrush(size.width, size.height, colorA, colorB)
    // 三层同心柔和羽化描边，避免离线模糊贴图在 Retina 屏上的灰雾伪影，空闲态完全零绘制。
    val layers = arrayOf(
        floatArrayOf(0.55f, 0.22f),
        floatArrayOf(1.15f, 0.13f),
        floatArrayOf(1.85f, 0.06f),
    )
    for (layer in layers) {
        val spread = blurPx * layer[0]
        val layerAlpha = clamp01(clamped * layer[1])
        if (layerAlpha <= 0.002f) continue
        val strokeWidth = (baseStrokePx + spread * 0.7f).coerceAtLeast(1f)
        val expand = spread * 0.35f
        val topLeft = Offset(-expand, -expand)
        val rectSize = Size(size.width + expand * 2f, size.height + expand * 2f)
        val radius = CornerRadius(cornerPx + expand)
        if (brush != null) {
            drawRoundRect(
                brush = brush,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = radius,
                alpha = layerAlpha,
                style = Stroke(width = strokeWidth),
            )
        } else {
            drawRoundRect(
                color = colorA.copy(alpha = colorA.alpha * layerAlpha),
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = radius,
                style = Stroke(width = strokeWidth),
            )
        }
    }
}

internal actual fun DrawScope.drawEdgeStroke(
    alpha: Float,
    width: Float,
    cornerPx: Float,
    colorA: Color,
    colorB: Color,
    paints: ComposerOutlinePaints,
) {
    val clamped = clamp01(alpha)
    if (clamped <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val strokePx = width * density
    val inset = strokePx / 2f
    val rectSize = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f))
    val radius = CornerRadius((cornerPx - inset).coerceAtLeast(0f))
    if (colorA == colorB) {
        drawRoundRect(
            color = colorA.copy(alpha = colorA.alpha * clamped),
            topLeft = Offset(inset, inset),
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx),
        )
    } else {
        drawRoundRect(
            brush = paints.edgeBrush(size.width, size.height, colorA, colorB),
            topLeft = Offset(inset, inset),
            size = rectSize,
            cornerRadius = radius,
            alpha = clamped,
            style = Stroke(width = strokePx),
        )
    }
}

internal actual class ComposerLightsPlatformHooks actual constructor() {
    val glowPaint = Paint().apply { isAntiAlias = true }
    val holePaint = Paint().apply {
        isAntiAlias = true
        style = PaintingStyle.Fill
        strokeCap = StrokeCap.Round
        blendMode = BlendMode.SrcOver
    }
}

internal actual fun drawMeshLedGlows(
    canvas: ComposeCanvas,
    radius: Float,
    glowBaseAlpha: Float,
    alpha: Float,
    warmColor: Color,
    palette: MotionPalette,
    p: ComposerLightsPainter,
) {
    val paint = p.platform.glowPaint
    for (i in 0 until 6) {
        val level = p.ledLevel[i]
        if (level <= 0f) continue
        val color = if (p.ledWarm[i]) warmColor else palette.a
        val effectiveAlpha = clamp01(glowBaseAlpha * level * alpha)
        if (effectiveAlpha <= 0.002f) continue
        val center = Offset(p.ledX[i], p.ledY[i])
        paint.shader = RadialGradientShader(
            center = center,
            radius = radius,
            colors = listOf(color.copy(alpha = effectiveAlpha), color.copy(alpha = 0f)),
        )
        canvas.drawCircle(center, radius, paint)
    }
    paint.shader = null
}

internal actual fun drawMeshHoles(
    canvas: ComposeCanvas,
    holeRadius: Float,
    alpha: Float,
    holeColor: Color,
    hotColor: Color,
    palette: MotionPalette,
    p: ComposerLightsPainter,
) {
    val paint = p.platform.holePaint
    for (i in 0 until 7) {
        val bucket = p.holes[i]
        if (bucket.isEmpty) continue
        val color = if (i >= 5) hotColor else holeColor
        paint.color = color.copy(alpha = clamp01((i + 0.5f) / 7f * (if (palette.dark) 0.95f else 0.85f) * alpha))
        val data = bucket.data
        val total = bucket.count * 2
        var idx = 0
        while (idx + 1 < total) {
            canvas.drawCircle(Offset(data[idx], data[idx + 1]), holeRadius, paint)
            idx += 2
        }
    }
}
