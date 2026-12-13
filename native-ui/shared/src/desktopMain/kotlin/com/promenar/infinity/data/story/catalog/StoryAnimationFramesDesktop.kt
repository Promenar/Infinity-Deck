package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.Closeable
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image

internal actual interface StoryAnimationFrames : Closeable

internal actual fun decodeStoryAnimation(bytes: ByteArray, format: StoryPortraitContainer.Format): StoryAnimationFrames {
    val animation = requireNotNull(format.animation) { "输入须为 GIF 或动态 WebP" }
    StoryPortraitStore.validateDimensions(animation.width, animation.height)
    return Data.makeFromBytes(bytes).use { data ->
        val codec = Codec.makeFromData(data)
        try {
            require(codec.width == animation.width && codec.height == animation.height)
            SkikoStoryFrames(codec, format.extension)
        } catch (failure: Throwable) {
            codec.close()
            throw failure
        }
    }
}

internal actual fun storyAnimationFramePng(
    frames: StoryAnimationFrames, timeMs: Long, crop: NormalizedCropRect, width: Int, height: Int,
): ByteArray {
    val source = frames as SkikoStoryFrames
    return source.frame(source.indexAt(timeMs), crop, width, height) { it.encoded() }
}

internal class SkikoStoryFrames(private val codec: Codec, extension: String) : StoryAnimationFrames {
    val width = codec.width
    val height = codec.height
    private val info = codec.framesInfo
    val durations = info.map { frame ->
        if (extension == "gif" && frame.duration <= 10) 100 else frame.duration.coerceAtLeast(1)
    }
    private val ends = durations.runningFold(0L) { end, duration -> end + duration }.drop(1)

    init {
        require(info.isNotEmpty() && info.all { it.isFullyReceived }) { "动画帧不完整" }
    }

    fun indexAt(timeMs: Long): Int {
        require(timeMs in 0 until ends.last()) { "动画缺少指定时间的帧" }
        val index = ends.binarySearch(timeMs + 1)
        return if (index >= 0) index else -index - 1
    }

    fun <T> frame(index: Int, crop: NormalizedCropRect, width: Int, height: Int, render: (Image) -> T): T =
        Bitmap().use { bitmap ->
            check(bitmap.allocN32Pixels(this.width, this.height, false)) { "无法分配动画画布" }
            // 由 Skia 按帧依赖合成背景、覆盖与处置，支持按时间随机取帧。
            codec.readPixels(bitmap, index)
            Image.makeFromBitmap(bitmap).use { image ->
                image.drawStoryCrop(crop.sourceRect(image.width, image.height), width, height, useImage = render)
            }
        }

    override fun close() = codec.close()
}
