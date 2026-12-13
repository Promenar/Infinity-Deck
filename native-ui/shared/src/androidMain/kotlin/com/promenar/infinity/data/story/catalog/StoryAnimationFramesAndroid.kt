@file:Suppress("DEPRECATION")

package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.PorterDuff
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal actual interface StoryAnimationFrames : Closeable {
    fun at(timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int): Bitmap
}

internal actual fun decodeStoryAnimation(bytes: ByteArray, format: StoryPortraitContainer.Format): StoryAnimationFrames =
    if (format.extension == "gif") GifFrames(bytes)
    else WebpFrames(bytes, requireNotNull(format.animation))

private class GifFrames(bytes: ByteArray) : StoryAnimationFrames {
    private val movie = requireNotNull(Movie.decodeByteArray(bytes, 0, bytes.size)) { "GIF 帧无法解码" }
    private val frame = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(frame)
    private val clear = Paint().apply { blendMode = BlendMode.CLEAR }

    override fun at(timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int): Bitmap {
        movie.setTime(timeMs.coerceAtMost((movie.duration() - 1L).coerceAtLeast(0)).toInt())
        canvas.drawPaint(clear)
        movie.draw(canvas, 0f, 0f)
        return croppedBitmap(frame, crop, width, height)
    }

    override fun close() = frame.recycle()
}

private class WebpFrames(
    private val bytes: ByteArray,
    animation: StoryPortraitContainer.Animation,
) : StoryAnimationFrames {
    private val frame = Bitmap.createBitmap(animation.width, animation.height, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(frame)
    private val clear = Paint().apply { blendMode = BlendMode.CLEAR }
    private var background = 0
    private var cursor = 12
    private var frameEndsMs = 0L
    private var dispose: Frame? = null

    private data class Frame(
        val x: Int, val y: Int, val width: Int, val height: Int, val durationMs: Int,
        val flags: Int, val chunksStart: Int, val chunksEnd: Int,
    )

    override fun at(timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int): Bitmap {
        while (timeMs >= frameEndsMs && cursor < bytes.size) {
            val body = cursor + 8
            val length = bytes.le(cursor + 4, 4)
            when (bytes.decodeToString(cursor, cursor + 4)) {
                "ANIM" -> {
                    background = bytes.le(body, 4)
                    canvas.drawColor(background, PorterDuff.Mode.SRC)
                }
                "ANMF" -> {
                    val next = Frame(
                        2 * bytes.le(body, 3), 2 * bytes.le(body + 3, 3),
                        1 + bytes.le(body + 6, 3), 1 + bytes.le(body + 9, 3),
                        bytes.le(body + 12, 3).coerceAtLeast(1), bytes.le(body + 15, 1), body + 16, body + length,
                    )
                    draw(next)
                    frameEndsMs += next.durationMs
                }
            }
            cursor = body + length + (length and 1)
        }
        require(timeMs < frameEndsMs) { "WebP 动画缺少指定时间的帧" }
        return croppedBitmap(frame, crop, width, height)
    }

    private fun draw(next: Frame) {
        require(next.x + next.width <= frame.width && next.y + next.height <= frame.height) { "WebP 动画帧超出画布" }
        dispose?.let { region(it) { canvas.drawColor(background, PorterDuff.Mode.SRC) } }
        val encoded = encodedFrame(next)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(encoded, 0, encoded.size)) { "WebP 动画帧无法解码" }
        try {
            require(bitmap.width == next.width && bitmap.height == next.height) { "WebP 动画帧尺寸无效" }
            if (next.flags and 2 != 0) region(next) { canvas.drawPaint(clear) }
            canvas.drawBitmap(bitmap, next.x.toFloat(), next.y.toFloat(), null)
        } finally {
            bitmap.recycle()
        }
        dispose = next.takeIf { it.flags and 1 != 0 }
    }

    private inline fun region(region: Frame, draw: () -> Unit) {
        val saved = canvas.save()
        try {
            canvas.clipRect(region.x, region.y, region.x + region.width, region.y + region.height)
            draw()
        } finally {
            canvas.restoreToCount(saved)
        }
    }

    private fun encodedFrame(frame: Frame): ByteArray {
        val alpha = frame.chunksEnd - frame.chunksStart >= 8 &&
            bytes.decodeToString(frame.chunksStart, frame.chunksStart + 4) == "ALPH"
        val buffer = ByteBuffer.allocate(12 + (if (alpha) 18 else 0) + frame.chunksEnd - frame.chunksStart)
            .order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".encodeToByteArray()).putInt(buffer.capacity() - 8).put("WEBP".encodeToByteArray())
        if (alpha) {
            buffer.put("VP8X".encodeToByteArray()).putInt(10).putInt(0x10)
            for (size in listOf(frame.width - 1, frame.height - 1)) {
                buffer.put(size.toByte()).put((size ushr 8).toByte()).put((size ushr 16).toByte())
            }
        }
        buffer.put(bytes, frame.chunksStart, frame.chunksEnd - frame.chunksStart)
        return buffer.array()
    }

    override fun close() = frame.recycle()
}

private fun ByteArray.le(offset: Int, count: Int): Int =
    (0 until count).fold(0) { value, index -> value or ((this[offset + index].toInt() and 255) shl (index * 8)) }


internal actual fun storyAnimationFramePng(
    frames: StoryAnimationFrames, timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int,
): ByteArray {
    val bitmap = frames.at(timeMs, crop, width, height)
    return try {
        java.io.ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "无法编码动画帧" }
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
