package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File

internal class StoryAvatarStore(directory: File) : StoryAvatarFiles(directory)

internal actual fun encodeStoryAvatarImage(bytes: ByteArray): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192 &&
        bounds.outWidth.toLong() * bounds.outHeight <= 16_777_216) { "头像尺寸无效" }
    val options = BitmapFactory.Options().apply {
        inSampleSize = if (bounds.outWidth > 4096 || bounds.outHeight > 4096 ||
            bounds.outWidth.toLong() * bounds.outHeight > 8_388_608
        ) 2 else 1
    }
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "头像无法解码" }
    return try {
        ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "头像无法编码为 PNG" }
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
