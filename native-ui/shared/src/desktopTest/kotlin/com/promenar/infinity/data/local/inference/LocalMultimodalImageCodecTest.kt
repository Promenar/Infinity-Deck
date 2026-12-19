package com.promenar.infinity.data.local.inference

import com.promenar.infinity.data.remote.protocol.ImageInput
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test

class LocalMultimodalImageCodecTest {
    @Test
    fun `文件数据地址与纯Base64解码且拒绝远程地址`() {
        val bytes = byteArrayOf(1, 2, 3)
        val encoded = Base64.getEncoder().encodeToString(bytes)
        val file = File.createTempFile("image-input", ".png")
        try {
            file.writeBytes(bytes)
            assertArrayEquals(bytes, decodeImageInputBytes(ImageInput(base64 = encoded)))
            assertArrayEquals(bytes, decodeImageInputBytes(ImageInput(url = "data:image/png;base64,$encoded")))
            assertArrayEquals(bytes, decodeImageInputBytes(ImageInput(url = file.toURI().toString())))
            assertNull(decodeImageInputBytes(ImageInput(url = "https://example.invalid/image.png")))
            assertNull(decodeImageInputBytes(ImageInput(base64 = "not base64!")))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `小PNG直接透传且超限图像和BMP归一化`() {
        fun encoded(width: Int, height: Int, format: String): ByteArray {
            val bitmap = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
            return ByteArrayOutputStream().also { check(ImageIO.write(bitmap, format, it)) }.toByteArray()
        }
        val small = encoded(30, 20, "png")
        assertArrayEquals(small, LocalMultimodalImageCodec.normalizeForMtmd(small, "image/png", 50))
        for (format in listOf("png", "bmp")) {
            val large = encoded(160, 80, format)
            val normalized = requireNotNull(LocalMultimodalImageCodec.normalizeForMtmd(large, "image/$format", 50))
            val image = ImageIO.read(normalized.inputStream())
            assertEquals(50, image.width)
            assertEquals(25, image.height)
            assertTrue(isMtmdJpegOrPng(normalized))
        }
        assertNull(LocalMultimodalImageCodec.normalizeForMtmd(byteArrayOf(1, 2), "image/png"))
    }
}
