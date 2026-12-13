package com.promenar.infinity.data.wallpaper

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

actual class LegacyWallpaperBitmap internal constructor(internal val image: BufferedImage)

internal actual fun legacyWallpaperAccess(context: LegacyContext): LegacyWallpaperAccess =
    LegacyWallpaperAccess(
        context.services.paths,
        DesktopWallpaperImageCodec,
        decodeUri = { uri, limit -> requireNotNull(DesktopWallpaperImageCodec.decode(uri.file, limit)) },
        decodeBitmap = { source, limit -> DesktopWallpaperImageCodec.scale(source.image, limit) },
    )

internal actual fun wallpaperUriScheme(uri: LegacyImageUri): String? = uri.file.toURI().scheme

internal object DesktopWallpaperImageCodec : WallpaperImageCodec {
    override fun decode(file: File, maxDimension: Int): WallpaperPixels? =
        readDesktopImage(file, MAX_PIXELS, MAX_DIMENSION)?.let { scale(it, maxDimension) }

    override fun encode(image: WallpaperPixels, format: WallpaperEncoding, quality: Int, output: OutputStream): Boolean {
        val bytes = ByteBuffer.allocate(image.argb.size * Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asIntBuffer().put(image.argb)
        val encodedFormat = when (format) {
            WallpaperEncoding.JPEG -> EncodedImageFormat.JPEG
            WallpaperEncoding.WEBP -> EncodedImageFormat.WEBP
        }
        Image.makeRaster(bgraInfo(image.width, image.height), bytes.array(), image.width * Int.SIZE_BYTES).use { raster ->
            val encoded = raster.encodeToData(encodedFormat, quality) ?: return false
            encoded.use { output.write(it.bytes) }
            return true
        }
    }

    fun scale(source: BufferedImage, maxDimension: Int): WallpaperPixels {
        val ratio = minOf(1.0, maxDimension.toDouble() / maxOf(source.width, source.height))
        val width = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (source.height * ratio).roundToInt().coerceAtLeast(1)
        val image = if (ratio == 1.0) source else BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
            val graphics = createGraphics()
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                graphics.drawImage(source, 0, 0, width, height, null)
            } finally {
                graphics.dispose()
            }
        }
        return WallpaperPixels(width, height, image.getRGB(0, 0, width, height, null, 0, width))
    }

    private const val MAX_PIXELS = 50_000_000L
    private const val MAX_DIMENSION = 16_384
}

internal fun readDesktopImage(file: File, maxPixels: Long, maxDimension: Int): BufferedImage? = runCatching {
    require(file.length() in 1L..(64L * 1024 * 1024))
    Data.makeFromBytes(file.readBytes()).use { data ->
        Codec.makeFromData(data).use { codec ->
            val width = codec.width
            val height = codec.height
            require(width in 1..maxDimension && height in 1..maxDimension && width.toLong() * height <= maxPixels)
            codec.readPixels().use { bitmap ->
                val bytes = requireNotNull(bitmap.readPixels(bgraInfo(width, height), width * Int.SIZE_BYTES, 0, 0))
                val argb = IntArray(width * height)
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(argb)
                BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
                    setRGB(0, 0, width, height, argb, 0, width)
                }
            }
        }
    }
}.getOrNull()

private fun bgraInfo(width: Int, height: Int) =
    ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
