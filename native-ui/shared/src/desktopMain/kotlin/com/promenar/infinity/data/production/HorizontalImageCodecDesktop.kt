package com.promenar.infinity.data.production

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

internal actual fun defaultHorizontalImageCodec(): HorizontalImageCodec = HorizontalImageCodec { parts ->
    require(parts.isNotEmpty() && parts.size <= 32) { "没有可合成的图片" }
    val images = parts.map { bytes -> ImageIO.read(bytes.inputStream()) ?: error("无法解码制作图片") }
    val width = images.fold(0) { sum, image -> Math.addExact(sum, image.width) }
    val height = images.maxOf { it.height }
    require(width <= 16_384 && width.toLong() * height <= 16_000_000L) { "合成图片超过尺寸上限" }
    val output = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val graphics = output.createGraphics()
    try {
        var left = 0
        for (image in images) {
            graphics.drawImage(image, left, 0, null)
            left += image.width
        }
        ByteArrayOutputStream().use { bytes ->
            check(ImageIO.write(output, "png", bytes)) { "无法编码制作图片" }
            bytes.toByteArray().also { require(it.size <= 16 * 1024 * 1024) }
        }
    } finally {
        graphics.dispose()
        output.flush()
        images.forEach(BufferedImage::flush)
    }
}
