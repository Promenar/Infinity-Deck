package com.promenar.infinity.data.local.inference

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

internal actual object LocalMultimodalImageCodec {
    actual fun normalizeForMtmd(bytes: ByteArray, mimeType: String, maxDimension: Int): ByteArray? {
        if (bytes.isEmpty() || maxDimension <= 0) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            // 先采样解码限制内存，再按原图长宽比精确缩放。
            var sampleSize = 1
            while (longest.toLong() / sampleSize > maxDimension.toLong() * 2) sampleSize *= 2
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }) ?: return null
            try {
                if (isMtmdJpegOrPng(bytes) && longest <= maxDimension) return bytes
                val scale = minOf(1.0, maxDimension.toDouble() / longest)
                val width = (bounds.outWidth * scale).roundToInt().coerceAtLeast(1)
                val height = (bounds.outHeight * scale).roundToInt().coerceAtLeast(1)
                val rgb = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(rgb)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(decoded, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
                    ByteArrayOutputStream().use { output ->
                        if (rgb.compress(Bitmap.CompressFormat.JPEG, 90, output)) output.toByteArray() else null
                    }
                } finally {
                    rgb.recycle()
                }
            } finally {
                decoded.recycle()
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}
