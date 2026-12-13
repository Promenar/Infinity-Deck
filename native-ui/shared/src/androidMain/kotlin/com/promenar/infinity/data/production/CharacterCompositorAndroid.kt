package com.promenar.infinity.data.production

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import java.io.ByteArrayOutputStream

/** 按原始像素横向拼接，顶部对齐；空余区域透明，编码参数固定。 */
class AndroidHorizontalImageCodec : HorizontalImageCodec {
    override fun compose(parts: List<ByteArray>): ByteArray {
        require(parts.isNotEmpty() && parts.size <= 32)
        val bounds = parts.map { bytes -> BitmapFactory.Options().also { it.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) } }
        require(bounds.all { it.outWidth > 0 && it.outHeight > 0 }) { "INVALID_REFERENCE_IMAGE" }
        val width = bounds.sumOf { it.outWidth.toLong() }
        val height = bounds.maxOf { it.outHeight }
        require(width <= 16384 && width * height <= 16_000_000) { "REFERENCE_SHEET_TOO_LARGE" }
        val result = Bitmap.createBitmap(width.toInt(), height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            var left = 0
            parts.forEach { bytes ->
                val image = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                try { canvas.drawBitmap(image, left.toFloat(), 0f, null); left += image.width } finally { image.recycle() }
            }
            return ByteArrayOutputStream().use { output -> check(result.compress(Bitmap.CompressFormat.PNG, 100, output)); output.toByteArray().also { require(it.size <= 16 * 1024 * 1024) } }
        } finally { result.recycle() }
    }
}

internal actual fun defaultHorizontalImageCodec(): HorizontalImageCodec = AndroidHorizontalImageCodec()
