package com.promenar.infinity.ui.chat

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.RoundedRingHaloCache
import com.promenar.infinity.ui.common.motion.clamp01
import com.promenar.infinity.ui.common.motion.createRoundedRingHaloShader
import com.promenar.infinity.ui.common.motion.draw
import com.promenar.infinity.ui.common.motion.skiaSigma
import com.promenar.infinity.ui.common.motion.updateRoundedRingHaloShader
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Android 浮岛外圈与描边可复用绘制状态：保留 API 33+ 原生 AGSL RuntimeShader 与贴边渐变缓存。 */
internal actual class ComposerOutlinePaints actual constructor(
    actual val inspection: Boolean,
) {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    var ringShader: Shader? = null
    var ringBrush: ShaderBrush? = null
    private var edgeShaderW = Float.NaN
    private var edgeShaderH = Float.NaN
    private var edgeShaderColorA = 0
    private var edgeShaderColorB = 0
    private var edgeShader: LinearGradient? = null

    fun edgeGradient(width: Float, height: Float, colorA: Int, colorB: Int): LinearGradient {
        val cached = edgeShader
        if (cached != null && edgeShaderW == width && edgeShaderH == height && edgeShaderColorA == colorA && edgeShaderColorB == colorB) {
            return cached
        }
        return LinearGradient(0f, 0f, width, height, colorA, colorB, Shader.TileMode.CLAMP).also {
            edgeShaderW = width
            edgeShaderH = height
            edgeShaderColorA = colorA
            edgeShaderColorB = colorB
            edgeShader = it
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
    if (alpha <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val blurPx = blur * density
    val strokePx = width * density
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !paints.inspection) {
        val shader = (paints.ringShader ?: createRoundedRingHaloShader().also {
            paints.ringShader = it
            paints.ringBrush = ShaderBrush(it)
        }) as RuntimeShader
        val brush = paints.ringBrush ?: ShaderBrush(shader).also { paints.ringBrush = it }
        val sigma = skiaSigma(blurPx).coerceAtLeast(0.5f)
        val pad = ceil(3.2f * sigma + strokePx * 0.5f).coerceAtLeast(4f)
        updateRoundedRingHaloShader(shader, size.width, size.height, alpha, blurPx, strokePx, cornerPx, colorA, colorB)
        drawRect(brush, topLeft = Offset(-pad, -pad), size = Size(size.width + pad * 2f, size.height + pad * 2f))
    } else {
        drawIntoCanvas { canvas ->
            RoundedRingHaloCache.draw(canvas.nativeCanvas, size.width, size.height, alpha, blurPx, strokePx, cornerPx, colorA, colorB)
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
    if (alpha <= 0.004f) return
    val paint = paints.stroke
    val inset = width * density / 2
    val argbA = colorA.toArgb()
    val argbB = colorB.toArgb()
    paint.shader = if (argbA == argbB) null else paints.edgeGradient(size.width, size.height, argbA, argbB)
    paint.color = argbA
    paint.alpha = (255 * clamp01(alpha)).roundToInt()
    paint.strokeWidth = width * density
    drawIntoCanvas {
        it.nativeCanvas.drawRoundRect(
            inset,
            inset,
            size.width - inset,
            size.height - inset,
            cornerPx - inset,
            cornerPx - inset,
            paint,
        )
    }
}

internal actual class ComposerLightsPlatformHooks actual constructor() {
    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val meshGlowRgb = IntArray(8)
    private val meshGlowRadiusBits = IntArray(8)
    private val meshGlowShaders = arrayOfNulls<RadialGradient>(8)
    private var meshGlowCount = 0
    private var meshGlowCursor = 0

    fun meshGlowShader(color: Color, radius: Float): RadialGradient {
        val rgb = color.toArgb() and 0x00FFFFFF
        val rBits = radius.toBits()
        for (i in 0 until meshGlowCount) {
            if (meshGlowRgb[i] == rgb && meshGlowRadiusBits[i] == rBits) {
                return meshGlowShaders[i]!!
            }
        }
        val shader = RadialGradient(
            0f,
            0f,
            radius,
            rgb or (0xFF shl 24),
            rgb,
            Shader.TileMode.CLAMP,
        )
        val slot = if (meshGlowCount < meshGlowShaders.size) {
            meshGlowCount++
        } else {
            val idx = meshGlowCursor
            meshGlowCursor = (meshGlowCursor + 1) % meshGlowShaders.size
            idx
        }
        meshGlowRgb[slot] = rgb
        meshGlowRadiusBits[slot] = rBits
        meshGlowShaders[slot] = shader
        return shader
    }
}

/** Android 兼容扩展：供既有单测验证网孔 RadialGradient 缓存复用。 */
internal fun ComposerLightsPainter.meshGlowShader(color: Color, radius: Float): RadialGradient =
    platform.meshGlowShader(color, radius)

internal actual fun drawMeshLedGlows(
    canvas: ComposeCanvas,
    radius: Float,
    glowBaseAlpha: Float,
    alpha: Float,
    warmColor: Color,
    palette: MotionPalette,
    p: ComposerLightsPainter,
) {
    val native = canvas.nativeCanvas
    val glowPaint = p.platform.glowPaint
    for (i in 0 until 6) {
        val level = p.ledLevel[i]
        if (level <= 0f) continue
        val color = if (p.ledWarm[i]) warmColor else palette.a
        glowPaint.shader = p.platform.meshGlowShader(color, radius)
        glowPaint.alpha = (clamp01(glowBaseAlpha * level * alpha) * 255f).roundToInt().coerceIn(0, 255)
        native.save()
        native.translate(p.ledX[i], p.ledY[i])
        native.drawCircle(0f, 0f, radius, glowPaint)
        native.restore()
    }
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
    val native = canvas.nativeCanvas
    val holePaint = p.platform.holePaint
    holePaint.blendMode = BlendMode.SRC_OVER
    holePaint.style = Paint.Style.STROKE
    holePaint.strokeCap = Paint.Cap.ROUND
    holePaint.strokeWidth = holeRadius * 2f
    for (i in 0 until 7) {
        val bucket = p.holes[i]
        if (bucket.isEmpty) continue
        val color = if (i >= 5) hotColor else holeColor
        holePaint.color = color.copy(alpha = clamp01((i + 0.5f) / 7 * (if (palette.dark) 0.95f else 0.85f) * alpha)).toArgb()
        native.drawPoints(bucket.data, 0, bucket.count * 2, holePaint)
    }
}

/** Android 兼容重载：保留原生 `android.graphics.Canvas` 入口供既有测试与预览调用。 */
internal fun drawScopeFrame(
    native: Canvas,
    k: Float,
    sx: Float,
    sy: Float,
    cols: Int,
    rows: Int,
    phase: GenerationMotionPhase,
    alpha: Float,
    t: Float,
    motion: GenerationMotion,
    palette: MotionPalette,
    p: ComposerLightsPainter,
    digits: Boolean,
    rest: Boolean = false,
    colors: List<Color> = palette.leds,
    drawOff: Boolean = true,
    stepReadouts: Boolean = true,
) = drawScopeFrame(
    canvas = ComposeCanvas(native),
    k = k,
    sx = sx,
    sy = sy,
    cols = cols,
    rows = rows,
    phase = phase,
    alpha = alpha,
    t = t,
    motion = motion,
    palette = palette,
    p = p,
    digits = digits,
    rest = rest,
    colors = colors,
    drawOff = drawOff,
    stepReadouts = stepReadouts,
)

/** Android 兼容重载：保留原生 `android.graphics.Canvas` 入口供既有测试与预览调用。 */
internal fun drawScopeGrid(
    native: Canvas,
    k: Float,
    sx: Float,
    sy: Float,
    cols: Int,
    rows: Int,
    palette: MotionPalette,
    p: ComposerLightsPainter,
    alpha: Float = 1f,
) = drawScopeGrid(
    canvas = ComposeCanvas(native),
    k = k,
    sx = sx,
    sy = sy,
    cols = cols,
    rows = rows,
    palette = palette,
    p = p,
    alpha = alpha,
)
