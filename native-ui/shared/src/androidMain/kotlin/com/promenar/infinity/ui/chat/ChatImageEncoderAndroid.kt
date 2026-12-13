package com.promenar.infinity.ui.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal actual fun encodePlatformImageToDataUrl(
    openStream: () -> InputStream?,
    maxDimensionPx: Int,
    jpegQuality: Int,
): String? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // 只读尺寸时 decodeStream 按设计返回 null，可读与否以解析出的宽高为准。
    openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: Unit
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = ChatImageEncoder.sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }?.let { bitmap ->
            val output = ByteArrayOutputStream()
            val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, output)
            bitmap.recycle()
            if (compressed && output.size() > 0) {
                "data:image/jpeg;base64,${Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)}"
            } else {
                null
            }
        }
    } else {
        null
    }
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    null
}
