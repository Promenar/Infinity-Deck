package com.promenar.infinity.data.story.catalog

import java.awt.AlphaComposite
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.roundToInt

internal actual fun defaultStoryPortraitVideoInspector(): StoryPortraitStore.VideoInspector =
    StoryPortraitStore.VideoInspector { error("桌面端当前无法读取剧场视频立绘") }

internal actual fun defaultStoryPortraitImageCodec(): StoryPortraitStore.ImageCodec = DesktopPortraitImageCodec

internal actual fun encodeStoryAvatarImage(bytes: ByteArray): ByteArray = decodeImage(bytes).toPng()

private object DesktopPortraitImageCodec : StoryPortraitStore.ImageCodec {
    override fun normalize(bytes: ByteArray, maxEdge: Int): StoryPortraitStore.EncodedImage {
        val source = decodeImage(bytes)
        val scale = minOf(1.0, maxEdge.toDouble() / maxOf(source.width, source.height))
        val width = (source.width * scale).roundToInt().coerceAtLeast(1)
        val height = (source.height * scale).roundToInt().coerceAtLeast(1)
        val image = if (scale == 1.0) source else BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
            val graphics = createGraphics()
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                graphics.drawImage(source, 0, 0, width, height, null)
            } finally {
                graphics.dispose()
            }
        }
        val transparent = image.colorModel.hasAlpha() && (0 until height).any { y ->
            (0 until width).any { x -> image.getRGB(x, y) ushr 24 != 255 }
        }
        return StoryPortraitStore.EncodedImage(image.toPng(), width, height, transparent)
    }

    override fun cropAvatar(bytes: ByteArray, centerXFraction: Float, centerYFraction: Float, cropScale: Float): ByteArray {
        val source = decodeImage(bytes)
        val limit = minOf(source.width, source.height)
        val side = (limit / cropScale).roundToInt().coerceIn(1, limit)
        val left = (source.width * centerXFraction.coerceIn(0f, 1f) - side / 2f)
            .roundToInt().coerceIn(0, source.width - side)
        val top = (source.height * centerYFraction.coerceIn(0f, 1f) - side / 2f)
            .roundToInt().coerceIn(0, source.height - side)
        val diameter = minOf(512, side)
        val result = BufferedImage(diameter, diameter, BufferedImage.TYPE_INT_ARGB)
        val graphics = result.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.color = Color.WHITE
            graphics.fill(Ellipse2D.Double(0.0, 0.0, diameter.toDouble(), diameter.toDouble()))
            graphics.composite = AlphaComposite.SrcIn
            graphics.drawImage(source, 0, 0, diameter, diameter, left, top, left + side, top + side, null)
        } finally {
            graphics.dispose()
        }
        return result.toPng()
    }
}

private fun decodeImage(bytes: ByteArray): BufferedImage =
    checkNotNull(ImageIO.createImageInputStream(ByteArrayInputStream(bytes))) { "无法读取图片" }.use { input ->
        val readers = ImageIO.getImageReaders(input)
        require(readers.hasNext()) { "图片格式无法解码" }
        val reader = readers.next()
        try {
            reader.setInput(input, true, true)
            StoryPortraitStore.validateDimensions(reader.getWidth(0), reader.getHeight(0))
            reader.read(0)
        } finally {
            reader.dispose()
        }
    }

private fun BufferedImage.toPng(): ByteArray = ByteArrayOutputStream().use { output ->
    check(ImageIO.write(this, "png", output)) { "无法编码 PNG 图片" }
    output.toByteArray()
}
