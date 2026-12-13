package com.promenar.infinity.data.rag

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.PlatformImageCodec
import java.io.InputStream
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

internal actual object RagImageCodec : PlatformImageCodec {
    override suspend fun decode(bytes: ByteArray): ImageBitmap = Image.makeFromEncoded(bytes).use {
        Bitmap.makeFromImage(it).asComposeImageBitmap()
    }

    actual suspend fun decode(input: InputStream): ImageBitmap = decode(input.readBytes())

    override suspend fun encode(image: ImageBitmap, mimeType: String, quality: Int): ByteArray {
        val format = when (mimeType) {
            "image/jpeg" -> EncodedImageFormat.JPEG
            "image/png" -> EncodedImageFormat.PNG
            else -> error("不支持的图片编码：$mimeType")
        }
        return Image.makeFromBitmap(image.asSkiaBitmap()).use { source ->
            checkNotNull(source.encodeToData(format, quality)) { "图片编码失败" }.use { it.bytes }
        }
    }

    actual fun release(image: ImageBitmap) = image.asSkiaBitmap().close()
}

internal actual fun openRagImage(context: LegacyContext, uri: LegacyImageUri): InputStream? =
    uri.file.inputStream()
