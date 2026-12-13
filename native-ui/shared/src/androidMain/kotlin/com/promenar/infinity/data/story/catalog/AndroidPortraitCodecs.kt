package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal object AndroidPortraitImageCodec : StoryPortraitStore.ImageCodec {
    override fun normalize(bytes: ByteArray, maxEdge: Int): StoryPortraitStore.EncodedImage {
        val original = decode(bytes)
        try {
            val alpha = original.hasTransparentPixels()
            val scaled = original.limitEdge(maxEdge)
            return try {
                StoryPortraitStore.EncodedImage(scaled.encodePng(), scaled.width, scaled.height, alpha)
            } finally {
                if (scaled !== original) scaled.recycle()
            }
        } finally {
            original.recycle()
        }
    }

    override fun cropAvatar(bytes: ByteArray, centerXFraction: Float, centerYFraction: Float, cropScale: Float): ByteArray {
        val source = if (StoryPortraitContainer.detect(bytes).animation != null) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                StoryPortraitStore.validateDimensions(info.size.width, info.size.height)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else decode(bytes)
        try {
            val limit = minOf(source.width, source.height)
            val side = (limit.toFloat() / cropScale).roundToInt().coerceIn(1, limit)
            val left = (source.width * centerXFraction.coerceIn(0f, 1f) - side / 2f)
                .roundToInt().coerceIn(0, source.width - side)
            val top = (source.height * centerYFraction.coerceIn(0f, 1f) - side / 2f)
                .roundToInt().coerceIn(0, source.height - side)
            val diameter = minOf(512, side)
            val avatar = Bitmap.createBitmap(diameter, diameter, Bitmap.Config.ARGB_8888)
            return try {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val canvas = Canvas(avatar)
                val center = diameter / 2f
                canvas.drawCircle(center, center, center, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(source, Rect(left, top, left + side, top + side),
                    RectF(0f, 0f, diameter.toFloat(), diameter.toFloat()), paint)
                avatar.encodePng()
            } finally {
                avatar.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    private fun decode(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        StoryPortraitStore.validateDimensions(bounds.outWidth, bounds.outHeight)
        return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        })) { "立绘图片无法解码" }
    }
}

internal fun Bitmap.hasTransparentPixels(): Boolean {
    if (!hasAlpha()) return false
    val row = IntArray(width)
    for (y in 0 until height) {
        getPixels(row, 0, width, 0, y, width, 1)
        if (row.any { it ushr 24 != 255 }) return true
    }
    return false
}

internal object AndroidPortraitVideoInspector : StoryPortraitStore.VideoInspector {
    override fun inspect(file: File): StoryPortraitStore.VideoInspection {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            fun metadata(key: Int): Long = requireNotNull(retriever.extractMetadata(key)?.toLongOrNull()) {
                "循环视频缺少有效的尺寸或时长"
            }
            val duration = metadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            require(duration in 1..20_000L) { "循环视频须在 20 秒以内" }
            val width = metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val height = metadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            StoryPortraitStore.validateDimensions(width, height)
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
            val rotated = rotation == 90 || rotation == 270
            val displayWidth = if (rotated) height else width
            val displayHeight = if (rotated) width else height
            val (posterWidth, posterHeight) = fitDimensions(displayWidth, displayHeight, 1024)
            val frame = requireNotNull(retriever.getScaledFrameAtTime(
                0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, posterWidth, posterHeight,
            )) { "循环视频无法提取首帧" }
            return try {
                StoryPortraitStore.VideoInspection(displayWidth, displayHeight, duration, frame.encodePng())
            } finally {
                frame.recycle()
            }
        } finally {
            retriever.release()
        }
    }
}

private fun Bitmap.limitEdge(maxEdge: Int): Bitmap {
    if (maxOf(width, height) <= maxEdge) return this
    val (targetWidth, targetHeight) = fitDimensions(width, height, maxEdge)
    return Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
}

private fun fitDimensions(width: Int, height: Int, maxEdge: Int): Pair<Int, Int> {
    val scale = minOf(1.0, maxEdge.toDouble() / maxOf(width, height))
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

internal fun Bitmap.encodePng(): ByteArray = ByteArrayOutputStream().use { output ->
    check(compress(Bitmap.CompressFormat.PNG, 100, output)) { "立绘 PNG 编码失败" }
    output.toByteArray()
}

internal actual fun defaultStoryPortraitVideoInspector(): StoryPortraitStore.VideoInspector = AndroidPortraitVideoInspector

internal actual fun defaultStoryPortraitImageCodec(): StoryPortraitStore.ImageCodec = AndroidPortraitImageCodec
