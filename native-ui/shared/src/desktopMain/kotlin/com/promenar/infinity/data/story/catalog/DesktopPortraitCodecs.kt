package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

internal actual fun defaultStoryPortraitVideoInspector(): StoryPortraitStore.VideoInspector =
    StoryPortraitStore.VideoInspector { unsupportedStoryVideo() }

internal actual fun readStoryVideoMetadata(file: File): StoryVideoMetadata = unsupportedStoryVideo()

private fun unsupportedStoryVideo(): Nothing =
    throw UnsupportedOperationException("当前平台不支持读取剧场视频")

internal actual fun defaultStoryPortraitImageCodec(): StoryPortraitStore.ImageCodec = DesktopPortraitImageCodec

internal actual fun encodeStoryAvatarImage(bytes: ByteArray): ByteArray = withStoryImage(bytes) { it.encoded() }

internal actual fun probeStoryImage(bytes: ByteArray): StoryImageMetadata = withStoryImage(bytes) {
    StoryImageMetadata(it.width, it.height, it.hasTransparentPixels())
}

internal actual fun cropStoryImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray =
    withStoryImage(bytes) { image ->
        val bounds = crop.sourceRect(image.width, image.height)
        val (width, height) = storyImageSize(bounds.width, bounds.height, maxEdge)
        image.drawStoryCrop(bounds, width, height) { it.encoded() }
    }

private object DesktopPortraitImageCodec : StoryPortraitStore.ImageCodec {
    override fun normalize(bytes: ByteArray, maxEdge: Int): StoryPortraitStore.EncodedImage = withStoryImage(bytes) { image ->
        val (width, height) = storyImageSize(image.width.toFloat(), image.height.toFloat(), maxEdge)
        image.drawStoryCrop(Rect.makeWH(image.width.toFloat(), image.height.toFloat()), width, height) {
            StoryPortraitStore.EncodedImage(it.encoded(), width, height, it.hasTransparentPixels())
        }
    }

    override fun cropAvatar(bytes: ByteArray, centerXFraction: Float, centerYFraction: Float, cropScale: Float): ByteArray =
        withStoryImage(bytes) { source ->
            val limit = minOf(source.width, source.height)
            val side = (limit / cropScale).roundToInt().coerceIn(1, limit)
            val left = (source.width * centerXFraction.coerceIn(0f, 1f) - side / 2f)
                .roundToInt().coerceIn(0, source.width - side)
            val top = (source.height * centerYFraction.coerceIn(0f, 1f) - side / 2f)
                .roundToInt().coerceIn(0, source.height - side)
            val diameter = minOf(512, side)
            source.drawStoryCrop(
                Rect.makeXYWH(left.toFloat(), top.toFloat(), side.toFloat(), side.toFloat()), diameter, diameter,
                circle = true,
            ) { it.encoded() }
        }
}

internal fun storyImageSize(width: Float, height: Float, maxEdge: Int): Pair<Int, Int> {
    require(maxEdge > 0) { "最大边必须大于零" }
    val scale = minOf(1f, maxEdge / maxOf(width, height))
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

internal fun NormalizedCropRect.sourceRect(width: Int, height: Int): Rect =
    Rect.makeLTRB(left * width, top * height, right * width, bottom * height)

private inline fun <T> withStoryImage(bytes: ByteArray, useImage: (Image) -> T): T =
    Data.makeFromBytes(bytes).use { transfer ->
        Codec.makeFromData(transfer).use { codec ->
            StoryPortraitStore.validateDimensions(codec.width, codec.height)
            codec.readPixels().use { bitmap -> Image.makeFromBitmap(bitmap).use(useImage) }
        }
    }

internal fun Image.encoded(format: EncodedImageFormat = EncodedImageFormat.PNG): ByteArray =
    requireNotNull(encodeToData(format, 100)) { "无法编码剧场图片" }.use { it.bytes }

private fun Image.hasTransparentPixels(): Boolean = !isOpaque && Bitmap.makeFromImage(this).use { bitmap ->
    (0 until height).any { y -> (0 until width).any { x -> bitmap.getColor(x, y) ushr 24 != 255 } }
}

internal inline fun <T> Image.drawStoryCrop(
    source: Rect,
    width: Int,
    height: Int,
    circle: Boolean = false,
    useImage: (Image) -> T,
): T = Surface.makeRasterN32Premul(width, height).use { surface ->
    val canvas = surface.canvas
    canvas.clear(0)
    if (circle) {
        val center = width / 2f
        PathBuilder().use { builder ->
            builder.addCircle(center, center, center).detach().use { canvas.clipPath(it, true) }
        }
    }
    canvas.drawImageRect(this, source, Rect.makeWH(width.toFloat(), height.toFloat()), SamplingMode.LINEAR, null, true)
    surface.makeImageSnapshot().use(useImage)
}
