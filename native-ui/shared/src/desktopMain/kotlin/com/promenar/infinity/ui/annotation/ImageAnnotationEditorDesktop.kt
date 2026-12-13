package com.promenar.infinity.ui.annotation

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.ui.avatar.AvatarOrientation
import java.io.File
import java.io.IOException
import java.net.URI
import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedOrigin
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

@Composable
internal actual fun rememberAnnotationPlatformImageLoader(): AnnotationPlatformImageLoader =
    DesktopAnnotationPlatformImageLoader

internal actual fun parseAnnotationImageUri(raw: String): LegacyImageUri =
    DesktopAnnotationFileUri(resolveDesktopAnnotationFile(raw))

private class DesktopAnnotationFileUri(
    override val file: File,
) : LegacyImageUri() {
    override fun toString(): String = file.toURI().toString()
    override fun equals(other: Any?): Boolean = other is LegacyImageUri && file.path == other.file.path
    override fun hashCode(): Int = file.path.hashCode()
}

private fun resolveDesktopAnnotationFile(raw: String): File =
    if (raw.startsWith("file:")) runCatching { File(URI(raw)) }.getOrElse { File(raw) } else File(raw)

private object DesktopAnnotationPlatformImageLoader : AnnotationPlatformImageLoader {
    override fun decodeWorkspace(bytes: ByteArray, maxPixels: Long): AnnotationPlatformBitmap =
        decodeDesktopAnnotationBitmap(bytes, maxPixels = maxPixels, maxEdge = null)

    override fun decodeComposer(uri: LegacyImageUri, maxEdge: Int): AnnotationPlatformBitmap {
        val bytes = uri.file.takeIf(File::isFile)?.readBytes() ?: throw IOException("无法读取图片文件")
        return decodeDesktopAnnotationBitmap(bytes, maxPixels = null, maxEdge = maxEdge)
    }
}

private fun decodeDesktopAnnotationBitmap(
    bytes: ByteArray,
    maxPixels: Long?,
    maxEdge: Int?,
): AnnotationPlatformBitmap {
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            val rawWidth = codec.width
            val rawHeight = codec.height
            if (rawWidth <= 0 || rawHeight <= 0) throw IOException("无法识别图片尺寸")
            if (maxPixels != null && rawWidth.toLong() * rawHeight.toLong() > maxPixels) {
                throw BoardImageTooLarge()
            }
            val orientation = encodedOriginToOrientation(codec.encodedOrigin)
            val displayWidth = if (orientation.swapsAxes) rawHeight else rawWidth
            val displayHeight = if (orientation.swapsAxes) rawWidth else rawHeight
            val scale = if (maxEdge != null && max(displayWidth, displayHeight) > maxEdge) {
                maxEdge.toFloat() / max(displayWidth, displayHeight)
            } else {
                1f
            }
            val targetWidth = (displayWidth * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (displayHeight * scale).roundToInt().coerceAtLeast(1)
            codec.readPixels().use { rawBitmap ->
                SkiaImage.makeFromBitmap(rawBitmap).use { rawImage ->
                    if (orientation == AvatarOrientation.IDENTITY && targetWidth == rawWidth && targetHeight == rawHeight) {
                        Surface.makeRasterN32Premul(rawWidth, rawHeight).use { surface ->
                            surface.canvas.drawImage(rawImage, 0f, 0f)
                            return AnnotationPlatformBitmap(surface.makeImageSnapshot())
                        }
                    }
                    Surface.makeRasterN32Premul(targetWidth, targetHeight).use { surface ->
                        val canvas = surface.canvas
                        val (ma, mb, mc, md) = orientation.matrix()
                        val sx = targetWidth.toFloat() / displayWidth
                        val sy = targetHeight.toFloat() / displayHeight
                        val a = ma * sx
                        val b = mb * sx
                        val c = mc * sy
                        val d = md * sy
                        val halfW = rawWidth / 2f
                        val halfH = rawHeight / 2f
                        val tx = targetWidth / 2f - (a * halfW + b * halfH)
                        val ty = targetHeight / 2f - (c * halfW + d * halfH)
                        canvas.save()
                        canvas.concat(Matrix33(a, b, tx, c, d, ty, 0f, 0f, 1f))
                        SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                            canvas.drawImageRect(
                                rawImage,
                                SkiaRect.makeWH(rawWidth.toFloat(), rawHeight.toFloat()),
                                SkiaRect.makeWH(rawWidth.toFloat(), rawHeight.toFloat()),
                                SamplingMode.LINEAR,
                                paint,
                                false,
                            )
                        }
                        canvas.restore()
                        return AnnotationPlatformBitmap(surface.makeImageSnapshot())
                    }
                }
            }
        }
    }
}

private fun encodedOriginToOrientation(origin: EncodedOrigin): AvatarOrientation = when (origin) {
    EncodedOrigin.TOP_RIGHT -> AvatarOrientation.fromExif(2)
    EncodedOrigin.BOTTOM_RIGHT -> AvatarOrientation.fromExif(3)
    EncodedOrigin.BOTTOM_LEFT -> AvatarOrientation.fromExif(4)
    EncodedOrigin.LEFT_TOP -> AvatarOrientation.fromExif(5)
    EncodedOrigin.RIGHT_TOP -> AvatarOrientation.fromExif(6)
    EncodedOrigin.RIGHT_BOTTOM -> AvatarOrientation.fromExif(7)
    EncodedOrigin.LEFT_BOTTOM -> AvatarOrientation.fromExif(8)
    else -> AvatarOrientation.IDENTITY
}
