package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.nativeCanvas
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode as SkiaBlendMode
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix as SkiaColorMatrix
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader as SkiaShader
import org.jetbrains.skia.VertexMode

private class DesktopVerticesDrawScratch {
    val texturedPaint = SkiaPaint().apply {
        isAntiAlias = true
        color = 0xFFFFFFFF.toInt()
        alpha = 255
    }
    val coloredPaint = SkiaPaint().apply {
        isAntiAlias = true
        color = 0xFFFFFFFF.toInt()
        alpha = 255
    }
}

private val desktopVerticesDrawScratch = ThreadLocal.withInitial { DesktopVerticesDrawScratch() }

internal actual class PlatformAtlasTexture(
    actual val width: Int,
    actual val height: Int,
    internal val image: Image,
    internal val shader: SkiaShader,
)

internal actual fun createPlatformAtlasTexture(width: Int, height: Int, pixels: IntArray): PlatformAtlasTexture {
    val bytes = ByteArray(width * height * 4)
    var out = 0
    for (argb in pixels) {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * a + 127) / 255
        val g = (((argb ushr 8) and 0xFF) * a + 127) / 255
        val b = ((argb and 0xFF) * a + 127) / 255
        bytes[out++] = b.toByte()
        bytes[out++] = g.toByte()
        bytes[out++] = r.toByte()
        bytes[out++] = a.toByte()
    }
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
    val image = Image.makeRaster(info, bytes, width * 4)
    // 显式调用 4 参数重载传入 SamplingMode.LINEAR，避免 3 参数重载默认 NEAREST 退化为马赛克。
    val shader = image.makeShader(
        FilterTileMode.CLAMP,
        FilterTileMode.CLAMP,
        SamplingMode.LINEAR,
        Matrix33.IDENTITY,
    )
    return PlatformAtlasTexture(width, height, image, shader)
}

internal actual fun isInspectionFallbackRenderer(): Boolean = false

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
    // Desktop Skiko 无 indexCount 切片参数：将未用尾部顶点清零为退化零面积三角形，绝不写改只读静态 indices。
    if (vertexCount < tierVertexCount) {
        positions.fill(0f, vertexCount * 2, tierVertexCount * 2)
        colors.fill(0, vertexCount, tierVertexCount)
    }
    val paint = desktopVerticesDrawScratch.get()!!.texturedPaint
    paint.shader = atlas.shader
    paint.color = 0xFFFFFFFF.toInt()
    paint.alpha = 255
    paint.blendMode = if (additive) SkiaBlendMode.PLUS else SkiaBlendMode.SRC_OVER
    nativeCanvas.drawVertices(
        VertexMode.TRIANGLES,
        positions,
        colors,
        texCoords,
        indices,
        SkiaBlendMode.MODULATE,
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
    if (vertexCount < tierVertexCount) {
        positions.fill(0f, vertexCount * 2, tierVertexCount * 2)
        colors.fill(0, vertexCount, tierVertexCount)
    }
    val paint = desktopVerticesDrawScratch.get()!!.coloredPaint
    paint.shader = null
    paint.color = 0xFFFFFFFF.toInt()
    paint.alpha = 255
    paint.blendMode = if (additive) SkiaBlendMode.PLUS else SkiaBlendMode.SRC_OVER
    nativeCanvas.drawVertices(
        VertexMode.TRIANGLES,
        positions,
        colors,
        null,
        indices,
        SkiaBlendMode.MODULATE,
        paint,
    )
}

internal actual fun ComposeCanvas.drawGaussianSpriteHalo(
    sprite: GaussianSprite,
    cx: Float,
    cy: Float,
    layerAlpha: Float,
    dark: Boolean,
    fallbackPaint: ComposePaint,
) {
    fallbackPaint.blendMode = if (dark) ComposeBlendMode.Plus else ComposeBlendMode.SrcOver
    fallbackPaint.alpha = layerAlpha.coerceIn(0f, 1f)
    drawImage(sprite.image, Offset(cx - sprite.halfW, cy - sprite.halfH), fallbackPaint)
}

internal actual fun createArgbImageBitmap(width: Int, height: Int, pixels: IntArray): ImageBitmap {
    val bytes = ByteArray(width * height * 4)
    var out = 0
    for (argb in pixels) {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * a + 127) / 255
        val g = (((argb ushr 8) and 0xFF) * a + 127) / 255
        val b = ((argb and 0xFF) * a + 127) / 255
        bytes[out++] = b.toByte()
        bytes[out++] = g.toByte()
        bytes[out++] = r.toByte()
        bytes[out++] = a.toByte()
    }
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap().apply {
        allocPixels(info)
        installPixels(info, bytes, width * 4)
        setImmutable()
    }
    return bitmap.asComposeImageBitmap()
}

internal actual fun createFrostedRenderEffect(radiusPx: Float, saturation: Float): RenderEffect {
    val sigma = skiaSigma(radiusPx).coerceAtLeast(0.5f)
    val satValues = ComposeColorMatrix().apply { setToSaturation(saturation) }.values
    val colorFilter = ImageFilter.makeColorFilter(
        ColorFilter.makeMatrix(SkiaColorMatrix(satValues)),
        null,
        null,
    )
    val blur = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP, null, null)
    return ImageFilter.makeCompose(colorFilter, blur).asComposeRenderEffect()
}

internal actual fun createAmbientGrainMaskedShader(
    grain: ImageBitmap,
    color: Color,
    ox: Float,
    oy: Float,
    rx: Float,
    ry: Float,
): Shader? = runCatching {
    val c0 = Color4f(color.red, color.green, color.blue, color.alpha)
    val c1 = Color4f(color.red, color.green, color.blue, 0.52f)
    val c2 = Color4f(color.red, color.green, color.blue, 0.14f)
    val c3 = Color4f(color.red, color.green, color.blue, 0f)
    val localMatrix = Matrix33.makeTranslate(ox, oy).makeConcat(Matrix33.makeScale(rx, ry))
    val radial = SkiaShader.makeRadialGradient(
        0f,
        0f,
        1f,
        Gradient(
            Gradient.Colors(
                arrayOf(c0, c1, c2, c3),
                floatArrayOf(0f, 0.32f, 0.70f, 1f),
                FilterTileMode.CLAMP,
                null,
            ),
        ),
        localMatrix,
    )
    val grainImage = Image.makeFromBitmap(grain.asSkiaBitmap())
    val grainShader = grainImage.makeShader(FilterTileMode.REPEAT, FilterTileMode.REPEAT, Matrix33.IDENTITY)
    SkiaShader.makeBlend(SkiaBlendMode.DST_IN, grainShader, radial).asComposeShader()
}.getOrNull()

internal actual fun rasterizeWordmarkAlpha(
    wordmark: String,
    width: Int,
    height: Int,
    centerYDp: Float,
    maxTextSizeDp: Float,
    fitTextSize: (measure: (Float) -> Float, maxWidth: Float, maxSize: Float) -> Float,
): ByteArray {
    if (width <= 0 || height <= 0 || wordmark.isEmpty()) return ByteArray((width * height).coerceAtLeast(0))
    val mediumStyle = FontStyle(500, 5, org.jetbrains.skia.FontSlant.UPRIGHT)
    val typeface = FontMgr.default.matchFamilyStyle("Helvetica Neue", mediumStyle)
        ?: FontMgr.default.matchFamilyStyle("Arial", mediumStyle)
        ?: FontMgr.default.matchFamilyStyle("SF Pro Display", mediumStyle)
        ?: FontMgr.default.matchFamilyStyle(null, mediumStyle)
        ?: FontMgr.default.matchFamilyStyle(null, FontStyle.NORMAL)
    val font = Font(typeface, maxTextSizeDp)
    val paint = SkiaPaint().apply {
        isAntiAlias = true
        color = 0xFFFFFFFF.toInt()
    }
    val info = ImageInfo.makeN32Premul(width, height)
    val bitmap = Bitmap()
    try {
        val letterSpacingEm = 0.12f
        fun measureSpaced(size: Float): Float {
            font.size = size
            val extra = letterSpacingEm * size * (wordmark.length - 1).coerceAtLeast(0)
            return font.measureTextWidth(wordmark) + extra
        }
        val fitted = fitTextSize(::measureSpaced, width * 0.78f, maxTextSizeDp)
        font.size = fitted
        if (!bitmap.allocPixels(info)) return ByteArray(width * height)
        val metrics = font.metrics
        val baseline = centerYDp - (metrics.ascent + metrics.descent) / 2f
        val totalWidth = measureSpaced(fitted)
        var x = width / 2f - totalWidth / 2f
        val extraStep = letterSpacingEm * fitted
        val canvas = SkiaCanvas(bitmap)
        try {
            canvas.clear(0)
            for (ch in wordmark) {
                val glyph = ch.toString()
                canvas.drawString(glyph, x, baseline, font, paint)
                x += font.measureTextWidth(glyph) + extraStep
            }
        } finally {
            canvas.close()
        }
        val rgba = bitmap.readPixels(info, width * 4, 0, 0) ?: return ByteArray(width * height)
        val alpha = ByteArray(width * height)
        var src = 3
        for (i in alpha.indices) {
            alpha[i] = rgba[src]
            src += 4
        }
        return alpha
    } finally {
        bitmap.close()
        paint.close()
        font.close()
        typeface?.close()
    }
}
