package com.promenar.infinity.ui.avatar

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.promenar.infinity.platform.LegacyImageUri
import java.io.File
import java.io.IOException
import java.net.URI
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.EncodedOrigin
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

actual class PlatformAvatarBitmap internal constructor(
    internal val bitmap: SkiaBitmap,
    internal val hasAlpha: Boolean,
)

internal actual fun PlatformAvatarBitmap.toComposeImageBitmap(): ImageBitmap = bitmap.asComposeImageBitmap()

internal actual fun PlatformAvatarBitmap.hasAlphaChannel(): Boolean = hasAlpha

internal actual fun PlatformAvatarBitmap.release() {
    runCatching { bitmap.close() }
}

internal actual fun DrawScope.drawAvatarTransformedBitmap(bitmap: ImageBitmap, transform: AvatarAffine) {
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.concat(Matrix33(transform.a, transform.b, transform.tx, transform.c, transform.d, transform.ty, 0f, 0f, 1f))
        SkiaImage.makeFromBitmap(bitmap.asSkiaBitmap()).use { skiaImage ->
            SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                val rect = SkiaRect.makeWH(bitmap.width.toFloat(), bitmap.height.toFloat())
                native.drawImageRect(skiaImage, rect, rect, SamplingMode.LINEAR, paint, false)
            }
        }
        native.restore()
    }
}

private class DesktopAvatarFileUri(
    override val file: File,
) : LegacyImageUri() {
    override fun toString(): String = file.toURI().toString()
    override fun equals(other: Any?): Boolean = other is LegacyImageUri && file.path == other.file.path
    override fun hashCode(): Int = file.path.hashCode()
}

internal actual fun avatarFileImageUri(file: File): LegacyImageUri = DesktopAvatarFileUri(file)

internal actual fun avatarParseImageUri(raw: String): LegacyImageUri {
    val file = if (raw.startsWith("file:")) runCatching { File(URI(raw)) }.getOrElse { File(raw) } else File(raw)
    return DesktopAvatarFileUri(file)
}

internal actual fun avatarFileFromImageUri(uri: LegacyImageUri?): File? = uri?.file

internal actual object AvatarImageCodec {
    actual fun hasAlpha(source: AvatarSourceImage): Boolean = source.preview.hasAlphaChannel()

    actual fun loadFile(file: File, cropAspectRatio: Float): AvatarSourceImage {
        if (!file.isFile) throw IOException("无法打开图片")
        val bytes = file.readBytes()
        Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                val rawWidth = codec.width
                val rawHeight = codec.height
                if (rawWidth <= 0 || rawHeight <= 0) throw IOException("无法识别图片尺寸")
                val exif = encodedOriginToOrientation(codec.encodedOrigin)
                val hasAlpha = !codec.imageInfo.isOpaque
                val sample = AvatarSampling.forDisplay(rawWidth, rawHeight)
                val rawBitmap = codec.readPixels()
                val previewBitmap = if (sample <= 1) {
                    rawBitmap.setImmutable()
                    rawBitmap
                } else {
                    try {
                        val previewWidth = (rawWidth.toFloat() / sample).roundToInt().coerceAtLeast(1)
                        val previewHeight = (rawHeight.toFloat() / sample).roundToInt().coerceAtLeast(1)
                        SkiaImage.makeFromBitmap(rawBitmap).use { rawImage ->
                            Surface.makeRasterN32Premul(previewWidth, previewHeight).use { surface ->
                                SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                                    surface.canvas.drawImageRect(
                                        rawImage,
                                        SkiaRect.makeWH(rawWidth.toFloat(), rawHeight.toFloat()),
                                        SkiaRect.makeWH(previewWidth.toFloat(), previewHeight.toFloat()),
                                        SamplingMode.LINEAR,
                                        paint,
                                        false,
                                    )
                                }
                                surface.makeImageSnapshot().use { snapshot ->
                                    SkiaBitmap.makeFromImage(snapshot).apply { setImmutable() }
                                }
                            }
                        }
                    } finally {
                        rawBitmap.close()
                    }
                }
                return AvatarSourceImage(
                    uri = avatarFileImageUri(file),
                    geometry = AvatarCropGeometry(rawWidth, rawHeight, exif, cropAspectRatio),
                    preview = PlatformAvatarBitmap(previewBitmap, hasAlpha),
                )
            }
        }
    }

    actual fun exportFile(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: File,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    ) {
        require(outputWidth > 0 && outputHeight > 0) { "输出尺寸无效" }
        val geometry = source.geometry
        val fullBitmap = decodeFullSourceBitmap(avatarFileFromImageUri(source.uri))
        try {
            val activeBitmap = fullBitmap ?: source.preview.bitmap
            val whole = AvatarPixelRect(0, 0, geometry.rawWidth, geometry.rawHeight)
            val transform = geometry.regionTransform(
                state = state,
                region = whole,
                decodedWidth = activeBitmap.width,
                decodedHeight = activeBitmap.height,
                outputWidth = outputWidth.toFloat(),
                outputHeight = outputHeight,
            )
            Surface.makeRasterN32Premul(outputWidth, outputHeight).use { surface ->
                val canvas = surface.canvas
                // JPEG 没有透明通道，透明区域按白底输出，避免变成黑色。
                if (!preserveAlphaPng) canvas.clear(0xFFFFFFFF.toInt())
                canvas.save()
                canvas.concat(Matrix33(transform.a, transform.b, transform.tx, transform.c, transform.d, transform.ty, 0f, 0f, 1f))
                SkiaImage.makeFromBitmap(activeBitmap).use { skiaImage ->
                    SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                        val rect = SkiaRect.makeWH(activeBitmap.width.toFloat(), activeBitmap.height.toFloat())
                        canvas.drawImageRect(skiaImage, rect, rect, SamplingMode.LINEAR, paint, false)
                    }
                }
                canvas.restore()
                surface.makeImageSnapshot().use { snapshot ->
                    val format = if (preserveAlphaPng) EncodedImageFormat.PNG else EncodedImageFormat.JPEG
                    val encoded = snapshot.encodeToData(format, AvatarCropGeometry.OUTPUT_JPEG_QUALITY)
                        ?: throw IOException("无法写入头像文件")
                    encoded.use { data ->
                        destination.parentFile?.mkdirs()
                        destination.writeBytes(data.bytes)
                    }
                }
            }
        } finally {
            fullBitmap?.close()
        }
    }

    private fun decodeFullSourceBitmap(file: File?): SkiaBitmap? = runCatching {
        val existing = file?.takeIf(File::isFile) ?: return@runCatching null
        Data.makeFromBytes(existing.readBytes()).use { data ->
            Codec.makeFromData(data).use { codec ->
                codec.readPixels().apply { setImmutable() }
            }
        }
    }.getOrNull()
}

internal object DesktopAvatarImagePlatformIO : AvatarImagePlatformIO {
    override fun load(source: LegacyImageUri, cropAspectRatio: Float): AvatarSourceImage =
        AvatarImageCodec.loadFile(source.file, cropAspectRatio)

    override fun exportCropped(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: LegacyImageUri,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    ) {
        AvatarImageCodec.exportFile(
            source = source,
            state = state,
            destination = destination.file,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            preserveAlphaPng = preserveAlphaPng,
        )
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
