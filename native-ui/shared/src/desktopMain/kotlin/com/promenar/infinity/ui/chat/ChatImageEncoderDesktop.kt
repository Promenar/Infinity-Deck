package com.promenar.infinity.ui.chat

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Base64
import kotlin.math.roundToInt
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

private const val MAX_DESKTOP_IMAGE_ENCODE_BYTES = 50L * 1024L * 1024L

private fun readBoundedDesktopImageBytes(input: InputStream, maxBytes: Long): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

internal actual fun encodePlatformImageToDataUrl(
    openStream: () -> InputStream?,
    maxDimensionPx: Int,
    jpegQuality: Int,
): String? {
    return try {
    val bytes = openStream()?.use { readBoundedDesktopImageBytes(it, MAX_DESKTOP_IMAGE_ENCODE_BYTES) } ?: return null
    if (bytes.isEmpty()) return null
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            val rawWidth = codec.width
            val rawHeight = codec.height
            if (rawWidth <= 0 || rawHeight <= 0) return null
            val sample = ChatImageEncoder.sampleSizeFor(rawWidth, rawHeight).coerceAtLeast(1)
            val targetWidth = (rawWidth.toFloat() / sample).roundToInt().coerceAtLeast(1)
            val targetHeight = (rawHeight.toFloat() / sample).roundToInt().coerceAtLeast(1)
            val bitmap = codec.readPixels()
            try {
                bitmap.setImmutable()
                SkiaImage.makeFromBitmap(bitmap).use { sourceImage ->
                    Surface.makeRasterN32Premul(targetWidth, targetHeight).use { surface ->
                        val canvas = surface.canvas
                        // JPEG 不含透明通道，透明像素按纯白铺底，避免黑底。
                        canvas.clear(0xFFFFFFFF.toInt())
                        SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                            canvas.drawImageRect(
                                sourceImage,
                                SkiaRect.makeWH(rawWidth.toFloat(), rawHeight.toFloat()),
                                SkiaRect.makeWH(targetWidth.toFloat(), targetHeight.toFloat()),
                                SamplingMode.LINEAR,
                                paint,
                                false,
                            )
                        }
                        surface.makeImageSnapshot().use { snapshot ->
                            snapshot.encodeToData(EncodedImageFormat.JPEG, jpegQuality)?.use { encoded ->
                                val encodedBytes = encoded.bytes
                                if (encodedBytes.isNotEmpty()) {
                                    "data:image/jpeg;base64,${Base64.getEncoder().encodeToString(encodedBytes)}"
                                } else {
                                    null
                                }
                            }
                        }
                    }
                }
            } finally {
                bitmap.close()
            }
        }
    }
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    null
}
}
