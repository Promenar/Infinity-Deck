package com.promenar.infinity.data.local.inference

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

internal actual object LocalMultimodalImageCodec {
    actual fun normalizeForMtmd(bytes: ByteArray, mimeType: String, maxDimension: Int): ByteArray? {
        if (bytes.isEmpty() || maxDimension <= 0) return null
        return try {
            normalizeWithImageIo(bytes, maxDimension)
                ?: normalizeWithSkia(bytes, maxDimension)
                ?: normalizeHeicOnMac(bytes, mimeType, maxDimension)
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun normalizeWithImageIo(bytes: ByteArray, maxDimension: Int): ByteArray? {
        return try {
            val stream = ImageIO.createImageInputStream(bytes.inputStream()) ?: return null
            stream.use {
                val reader = ImageIO.getImageReaders(it).asSequence().firstOrNull() ?: return null
                try {
                    reader.setInput(it, true, true)
                    val width = reader.getWidth(0)
                    val height = reader.getHeight(0)
                    if (width <= 0 || height <= 0) return null
                    val longest = maxOf(width, height)
                    val sample = ceil(longest / (maxDimension * 2.0)).toInt().coerceAtLeast(1)
                    val params = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }
                    val decoded = reader.read(0, params) ?: return null
                    try {
                        if (isMtmdJpegOrPng(bytes) && longest <= maxDimension) return bytes
                        val scale = minOf(1.0, maxDimension.toDouble() / longest)
                        val rgb = BufferedImage(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1),
                            BufferedImage.TYPE_INT_RGB,
                        )
                        try {
                            val graphics = rgb.createGraphics()
                            try {
                                graphics.color = Color.WHITE
                                graphics.fillRect(0, 0, rgb.width, rgb.height)
                                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                                graphics.drawImage(decoded, 0, 0, rgb.width, rgb.height, null)
                            } finally {
                                graphics.dispose()
                            }
                            ByteArrayOutputStream().use { output ->
                                if (ImageIO.write(rgb, "jpeg", output)) output.toByteArray() else null
                            }
                        } finally {
                            rgb.flush()
                        }
                    } finally {
                        decoded.flush()
                    }
                } finally {
                    reader.dispose()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 复用桌面已有的 Skia 解码能力，补足标准 ImageIO 未注册的 WebP 等格式。 */
    private fun normalizeWithSkia(bytes: ByteArray, maxDimension: Int): ByteArray? {
        return try {
            SkiaImage.makeFromEncoded(bytes).use { image ->
                if (image.width <= 0 || image.height <= 0) return null
                val scale = minOf(1.0, maxDimension.toDouble() / maxOf(image.width, image.height))
                val width = (image.width * scale).roundToInt().coerceAtLeast(1)
                val height = (image.height * scale).roundToInt().coerceAtLeast(1)
                Surface.makeRasterN32Premul(width, height).use { surface ->
                    surface.canvas.clear(0xFFFFFFFF.toInt())
                    SkiaPaint().use { paint ->
                        surface.canvas.drawImageRect(
                            image,
                            SkiaRect.makeWH(image.width.toFloat(), image.height.toFloat()),
                            SkiaRect.makeWH(width.toFloat(), height.toFloat()),
                            SamplingMode.LINEAR,
                            paint,
                            false,
                        )
                    }
                    surface.makeImageSnapshot().use { snapshot ->
                        snapshot.encodeToData(EncodedImageFormat.JPEG, 90)?.use { it.bytes }
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** macOS 的 HEIC 由系统图像解码器完成转换，始终使用隔离临时文件。 */
    private fun normalizeHeicOnMac(bytes: ByteArray, mimeType: String, maxDimension: Int): ByteArray? {
        val heic = mimeType.substringBefore(';').lowercase() in setOf("image/heic", "image/heif") ||
            (bytes.size >= 12 && String(bytes, 4, 4, Charsets.US_ASCII) == "ftyp")
        if (!heic || !System.getProperty("os.name", "").startsWith("Mac", ignoreCase = true)) return null
        return runCatching {
            val directory = Files.createTempDirectory("mtmd-image-").toFile()
            try {
                val input = directory.resolve("input.heic").apply { writeBytes(bytes) }
                val output = directory.resolve("output.jpg")
                val process = ProcessBuilder(
                    "sips", "-Z", maxDimension.toString(), "-s", "format", "jpeg",
                    "-s", "formatOptions", "90", input.absolutePath, "--out", output.absolutePath,
                ).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start()
                try {
                    if (!process.waitFor(15, TimeUnit.SECONDS) || process.exitValue() != 0 || !output.isFile) return null
                    normalizeWithImageIo(output.readBytes(), maxDimension)
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            } finally {
                directory.deleteRecursively()
            }
        }.getOrNull()
    }
}
