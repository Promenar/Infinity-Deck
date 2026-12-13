package com.promenar.infinity.data.story.catalog

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val FRAME_RATE = 15
private const val CODEC_WAIT_US = 10_000L
private const val CODEC_STALL_NS = 10_000_000_000L

internal actual suspend fun encodeStoryAnimation(
    frames: StoryAnimationFrames,
    crop: NormalizedCropRect,
    width: Int,
    height: Int,
    startMs: Long,
    endMs: Long,
    destination: File,
) {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 3).coerceIn(250_000, 4_000_000))
        setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    try {
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val muxer = MediaMuxer(destination.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val durationUs = (endMs - startMs) * 1000L
            writeAnimationSamples(codec, muxer, frames, crop, width, height, startMs, durationUs)
        } finally {
            muxer.release()
        }
    } finally {
        codec.release()
    }
}

private suspend fun writeAnimationSamples(
    codec: MediaCodec, muxer: MediaMuxer, frames: StoryAnimationFrames,
    crop: NormalizedCropRect, width: Int, height: Int, startMs: Long, durationUs: Long,
) {
    val pixels = IntArray(width * height)
    val info = MediaCodec.BufferInfo()
    var frameNumber = 0L
    var inputDone = false
    var track = -1
    var lastProgress = System.nanoTime()
    while (true) {
        currentCoroutineContext().ensureActive()
        if (!inputDone) {
            val index = codec.dequeueInputBuffer(CODEC_WAIT_US)
            if (index >= 0) {
                val timestamp = frameNumber * 1_000_000L / FRAME_RATE
                if (timestamp >= durationUs) {
                    codec.queueInputBuffer(index, 0, 0, durationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputDone = true
                } else {
                    val bitmap = frames.at(startMs + timestamp / 1000L, crop, width, height)
                    try {
                        fillYuv(requireNotNull(codec.getInputImage(index)) { "编码器无法接收 YUV 图像" }, bitmap, pixels)
                    } finally {
                        bitmap.recycle()
                    }
                    codec.queueInputBuffer(index, 0, width * height * 3 / 2, timestamp, 0)
                    frameNumber++
                }
                lastProgress = System.nanoTime()
            }
        }
        when (val index = codec.dequeueOutputBuffer(info, CODEC_WAIT_US)) {
            MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                check(track < 0) { "视频编码格式重复变化" }
                track = muxer.addTrack(codec.outputFormat)
                muxer.start()
                lastProgress = System.nanoTime()
            }
            else -> if (index >= 0) {
                val ended = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                try {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        check(track >= 0) { "视频编码缺少输出轨道" }
                        val data = requireNotNull(codec.getOutputBuffer(index))
                        muxer.writeSampleData(track, data, info)
                    }
                } finally {
                    codec.releaseOutputBuffer(index, false)
                }
                if (ended) {
                    check(track >= 0) { "视频编码缺少输出轨道" }
                    info.set(0, 0, durationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    muxer.writeSampleData(track, ByteBuffer.allocateDirect(0), info)
                    muxer.stop()
                    return
                }
                lastProgress = System.nanoTime()
            }
        }
        check(System.nanoTime() - lastProgress < CODEC_STALL_NS) { "动画编码器等待超时" }
    }
}

private fun fillYuv(image: Image, bitmap: Bitmap, pixels: IntArray) {
    val width = bitmap.width
    val height = bitmap.height
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val (luma, chromaU, chromaV) = image.planes
    for (y in 0 until height step 2) {
        for (x in 0 until width step 2) {
            var reds = 0
            var greens = 0
            var blues = 0
            for (dy in 0..1) {
                for (dx in 0..1) {
                    val pixel = pixels[(y + dy) * width + x + dx]
                    val alpha = pixel ushr 24
                    val r = (pixel ushr 16 and 255) * alpha / 255
                    val g = (pixel ushr 8 and 255) * alpha / 255
                    val b = (pixel and 255) * alpha / 255
                    luma.write(x + dx, y + dy, ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16)
                    reds += r
                    greens += g
                    blues += b
                }
            }
            chromaU.write(x / 2, y / 2, ((-38 * reds - 74 * greens + 112 * blues + 512) shr 10) + 128)
            chromaV.write(x / 2, y / 2, ((112 * reds - 94 * greens - 18 * blues + 512) shr 10) + 128)
        }
    }
}

private fun Image.Plane.write(x: Int, y: Int, value: Int) {
    buffer.put(y * rowStride + x * pixelStride, value.coerceIn(0, 255).toByte())
}
