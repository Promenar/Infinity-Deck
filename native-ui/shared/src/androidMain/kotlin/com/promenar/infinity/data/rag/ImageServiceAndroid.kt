package com.promenar.infinity.data.rag

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.PlatformImageCodec
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal actual object RagImageCodec : PlatformImageCodec {
    override suspend fun decode(bytes: ByteArray): ImageBitmap =
        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "无法解码图片" }.asImageBitmap()

    actual suspend fun decode(input: InputStream): ImageBitmap =
        requireNotNull(BitmapFactory.decodeStream(input)) { "无法解码图片" }.asImageBitmap()

    override suspend fun encode(image: ImageBitmap, mimeType: String, quality: Int): ByteArray {
        val format = when (mimeType) {
            "image/jpeg" -> Bitmap.CompressFormat.JPEG
            "image/png" -> Bitmap.CompressFormat.PNG
            else -> error("不支持的图片编码：$mimeType")
        }
        return ByteArrayOutputStream().use { output ->
            check(image.asAndroidBitmap().compress(format, quality, output)) { "图片编码失败" }
            output.toByteArray()
        }
    }

    actual fun release(image: ImageBitmap) = image.asAndroidBitmap().recycle()
}

internal actual fun openRagImage(context: LegacyContext, uri: LegacyImageUri): InputStream? =
    context.contentResolver.openInputStream(uri)
