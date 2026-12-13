package com.promenar.infinity.ui.common.motion

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.ui.theme.InfinityPureWhite
import kotlin.math.roundToInt

/** 供尚未上浮的 Android 专属画笔（如 `PetPerchPainter`）继续读取底层 Android Bitmap。 */
internal val GaussianSprite.bitmap: Bitmap
    get() = image.asAndroidBitmap()

internal inline fun QuadList.drawRects(canvas: Canvas, paint: Paint) {
    val buf = data
    val total = count * 4
    var i = 0
    while (i < total) {
        canvas.drawRect(buf[i], buf[i + 1], buf[i + 2], buf[i + 3], paint)
        i += 4
    }
}

private class AndroidLedCompatScratch {
    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val dst = RectF()
}

private val androidLedScratch = ThreadLocal.withInitial { AndroidLedCompatScratch() }

/** 供尚未上浮的 Android 专属画笔（如 `ComposerGlowStyles`）与 `LedPainterTest` 直接复用原有原生 Canvas 入口。 */
internal fun LedBatch.draw(
    canvas: Canvas,
    palette: List<Color>,
    dark: Boolean,
    blur: Float,
    offColor: Color = Color.Transparent,
    whitenFrom: Int = 0,
    glowAlpha: Float = 0.8f,
    alpha: Float = 1f,
) {
    val scratch = androidLedScratch.get()!!
    val corePaint = scratch.corePaint
    val haloPaint = scratch.haloPaint
    val dst = scratch.dst
    if (offColor.alpha > 0f && !off.isEmpty) {
        corePaint.blendMode = BlendMode.SRC_OVER
        corePaint.color = offColor.copy(alpha = offColor.alpha * alpha).toArgb()
        off.drawRects(canvas, corePaint)
    }
    if (blur > 0f) {
        haloPaint.blendMode = if (dark) BlendMode.PLUS else BlendMode.SRC_OVER
        for (c in 0 until colors) {
            val baseRgb = palette[c].toArgb()
            for (l in glowFrom until levels) {
                val list = glows[c][l]
                if (list.isEmpty) continue
                val layerAlpha = clamp01((l + 1f) / levels * glowAlpha * alpha)
                haloPaint.alpha = (layerAlpha * 255f).roundToInt().coerceIn(0, 255)
                val data = list.data
                val totalFloats = list.count * 4
                var i = 0
                while (i < totalFloats) {
                    val cx = data[i]
                    val cy = data[i + 1]
                    val gw = data[i + 2]
                    val gh = data[i + 3]
                    val sprite = GaussianBoxSpriteCache.get(baseRgb, gw, gh, blur)
                    dst.set(cx - sprite.halfW, cy - sprite.halfH, cx + sprite.halfW, cy + sprite.halfH)
                    canvas.drawBitmap(sprite.bitmap, null, dst, haloPaint)
                    i += 4
                }
            }
        }
    }
    corePaint.blendMode = BlendMode.SRC_OVER
    for (c in 0 until colors) for (l in 0 until levels) {
        val list = core[c][l]
        if (list.isEmpty) continue
        val base = palette[c]
        val tint = if (dark && l >= whitenFrom) lerp(base, InfinityPureWhite, 0.3f) else base
        corePaint.color = tint.copy(alpha = clamp01((l + 1f) / levels * alpha)).toArgb()
        list.drawRects(canvas, corePaint)
    }
}

private val androidRingHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
private val androidRingHaloDst = RectF()

/** 供尚未上浮的 Android 专属画笔（如 `ComposerGlowStyles`）继续直接向 `android.graphics.Canvas` 绘制环带兜底。 */
internal fun RoundedRingHaloCache.draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    alpha: Float,
    blurPx: Float,
    strokeWidthPx: Float,
    cornerPx: Float,
    colorA: Color,
    colorB: Color,
) {
    if (alpha <= 0.004f || width <= 0f || height <= 0f) return
    val entry = getEntry(width, height, blurPx, strokeWidthPx, cornerPx, colorA, colorB)
    val pad = entry.padPx
    synchronized(androidRingHaloPaint) {
        androidRingHaloDst.set(-pad, -pad, width + pad, height + pad)
        androidRingHaloPaint.alpha = (clamp01(alpha) * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawBitmap(entry.image.asAndroidBitmap(), null, androidRingHaloDst, androidRingHaloPaint)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createRoundedRingHaloShader(): RuntimeShader = RuntimeShader(RoundedRingHaloAgsl)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun updateRoundedRingHaloShader(
    shader: RuntimeShader,
    width: Float,
    height: Float,
    alpha: Float,
    blurPx: Float,
    strokeWidthPx: Float,
    cornerPx: Float,
    colorA: Color,
    colorB: Color,
) {
    val sigma = skiaSigma(blurPx).coerceAtLeast(0.5f)
    shader.setFloatUniform("boxSize", width, height)
    shader.setFloatUniform("radius", cornerPx)
    shader.setFloatUniform("halfStroke", strokeWidthPx * 0.5f)
    shader.setFloatUniform("invS2", 1f / (1.4142135f * sigma))
    shader.setFloatUniform("ringAlpha", clamp01(alpha))
    shader.setColorUniform("colorA", colorA.toArgb())
    shader.setColorUniform("colorB", colorB.toArgb())
}
