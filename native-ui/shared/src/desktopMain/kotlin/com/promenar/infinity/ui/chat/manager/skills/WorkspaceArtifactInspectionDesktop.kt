package com.promenar.infinity.ui.chat.manager.skills

import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import kotlinx.serialization.json.JsonObject

internal actual fun inspectPlatformImage(bytes: ByteArray): JsonObject =
    MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
        val reader = ImageIO.getImageReaders(input).next()
        try {
            reader.setInput(input, true, true)
            val width = reader.getWidth(0)
            val height = reader.getHeight(0)
            if (!canDecodeInspectionImage(width, height)) return@use imageInspection(width, height, null)
            val image = reader.read(0)
            require(image.width == width && image.height == height)
            imageInspection(width, height, image.getRGB(0, 0, width, height, null, 0, width))
        } finally {
            reader.dispose()
        }
    }
