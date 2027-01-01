package com.promenar.infinity.ui.common.motion

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode as AndroidBlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ComposeShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader as AndroidShader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.nio.ByteBuffer
import kotlin.math.roundToInt

private class AndroidHaloDrawScratch {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val dst = RectF()
}

private class AndroidVerticesDrawScratch {
    val texturedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        alpha = 255
        isFilterBitmap = true
    }
    val coloredPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        alpha = 255
    }
}

private val androidHaloDrawScratch = ThreadLocal.withInitial { AndroidHaloDrawScratch() }
private val androidVerticesDrawScratch = ThreadLocal.withInitial { AndroidVerticesDrawScratch() }

private val isAndroidLayoutlibHost: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
    runCatching { Class.forName("com.android.layoutlib.bridge.Bridge") != null }.getOrDefault(false)
}

internal actual class PlatformAtlasTexture(
    actual val width: Int,
    actual val height: Int,
    internal val bitmap: Bitmap,
    internal val shader: BitmapShader,
)

internal actual fun createPlatformAtlasTexture(width: Int, height: Int, pixels: IntArray): PlatformAtlasTexture {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
    val shader = BitmapShader(bitmap, AndroidShader.TileMode.CLAMP, AndroidShader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { shader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR) }
    }
    return PlatformAtlasTexture(width, height, bitmap, shader)
}

internal actual fun isInspectionFallbackRenderer(): Boolean = isAndroidLayoutlibHost

internal actual fun ComposeCanvas.drawTexturedQuadVertices(
    atlas: PlatformAtlasTexture,
    vertexCount: Int,
    tierVertexCount: Int,
    positions: FloatArray,
    texCoords: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    indexCount: Int,
    additive: Boolean,
) {
    if (vertexCount <= 0 || indexCount <= 0) return
    val paint = androidVerticesDrawScratch.get()!!.texturedPaint
    paint.shader = atlas.shader
    paint.color = 0xFFFFFFFF.toInt()
    paint.alpha = 255
    paint.isFilterBitmap = true
    paint.blendMode = if (additive) AndroidBlendMode.PLUS else AndroidBlendMode.SRC_OVER
    nativeCanvas.drawVertices(
        Canvas.VertexMode.TRIANGLES,
        vertexCount * 2,
        positions,
        0,
        texCoords,
        0,
        colors,
        0,
        indices,
        0,
        indexCount,
        paint,
    )
    paint.shader = null
}

internal actual fun ComposeCanvas.drawColoredTrianglesVertices(
    vertexCount: Int,
    tierVertexCount: Int,
    positions: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    indexCount: Int,
    additive: Boolean,
) {
    if (vertexCount <= 0 || indexCount <= 0) return
    val paint = androidVerticesDrawScratch.get()!!.coloredPaint
    paint.shader = null
    paint.color = 0xFFFFFFFF.toInt()
    paint.alpha = 255
    paint.blendMode = if (additive) AndroidBlendMode.PLUS else AndroidBlendMode.SRC_OVER
    nativeCanvas.drawVertices(
        Canvas.VertexMode.TRIANGLES,
        vertexCount * 2,
        positions,
        0,
        null,
        0,
        colors,
        0,
        indices,
        0,
        indexCount,
        paint,
    )
}

internal actual fun createArgbImageBitmap(width: Int, height: Int, pixels: IntArray): ImageBitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }.asImageBitmap()

internal actual fun ComposeCanvas.drawGaussianSpriteHalo(
    sprite: GaussianSprite,
    cx: Float,
    cy: Float,
    layerAlpha: Float,
    dark: Boolean,
    fallbackPaint: ComposePaint,
) {
    val scratch = androidHaloDrawScratch.get()!!
    scratch.paint.blendMode = if (dark) AndroidBlendMode.PLUS else AndroidBlendMode.SRC_OVER
    scratch.paint.alpha = (layerAlpha * 255f).roundToInt().coerceIn(0, 255)
    scratch.dst.set(cx - sprite.halfW, cy - sprite.halfH, cx + sprite.halfW, cy + sprite.halfH)
    nativeCanvas.drawBitmap(sprite.image.asAndroidBitmap(), null, scratch.dst, scratch.paint)
}

internal actual fun createFrostedRenderEffect(radiusPx: Float, saturation: Float): RenderEffect {
    val saturate = ColorMatrix().apply { setSaturation(saturation) }
    return android.graphics.RenderEffect.createChainEffect(
        android.graphics.RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(saturate)),
        android.graphics.RenderEffect.createBlurEffect(radiusPx, radiusPx, AndroidShader.TileMode.CLAMP),
    ).asComposeRenderEffect()
}

internal actual fun createAmbientGrainMaskedShader(
    grain: ImageBitmap,
    color: Color,
    ox: Float,
    oy: Float,
    rx: Float,
    ry: Float,
): Shader? = runCatching {
    val argb = color.toArgb()
    val mid52 = color.copy(alpha = 0.52f).toArgb()
    val tail14 = color.copy(alpha = 0.14f).toArgb()
    val transparent = color.copy(alpha = 0f).toArgb()
    val radial = RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(argb, mid52, tail14, transparent),
        floatArrayOf(0f, 0.32f, 0.70f, 1f),
        AndroidShader.TileMode.CLAMP,
    )
    val matrix = Matrix().apply {
        setScale(rx, ry)
        postTranslate(ox, oy)
    }
    radial.setLocalMatrix(matrix)
    val grainShader = BitmapShader(
        grain.asAndroidBitmap(),
        AndroidShader.TileMode.REPEAT,
        AndroidShader.TileMode.REPEAT,
    )
    ComposeShader(grainShader, radial, PorterDuff.Mode.DST_IN)
}.getOrNull()

internal actual fun rasterizeWordmarkAlpha(
    wordmark: String,
    width: Int,
    height: Int,
    centerYDp: Float,
    maxTextSizeDp: Float,
    fitTextSize: (measure: (Float) -> Float, maxWidth: Float, maxSize: Float) -> Float,
): ByteArray {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, 500, false)
        letterSpacing = 0.12f
        textAlign = Paint.Align.CENTER
    }
    paint.textSize = fitTextSize(
        { size ->
            paint.textSize = size
            paint.measureText(wordmark)
        },
        width * 0.78f,
        maxTextSizeDp,
    )
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val metrics = paint.fontMetrics
    val baseline = centerYDp - (metrics.ascent + metrics.descent) / 2f
    Canvas(bitmap).drawText(wordmark, width / 2f, baseline, paint)
    val alpha = ByteArray(width * height)
    bitmap.copyPixelsToBuffer(ByteBuffer.wrap(alpha))
    bitmap.recycle()
    return alpha
}
