package com.promenar.infinity.ui.chat.manager.skills

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.promenar.infinity.infra.util.Sha256Utils
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class WorkspaceArtifactInspectionDesktopTest {
    @Test fun `真实编码图片报告尺寸及二维码摘要且拒绝截断数据`() = runBlocking {
        val text = "infinity-example-42"
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 300, 256)
        val image = BufferedImage(300, 256, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until image.width) {
            for (y in 0 until image.height) image.setRGB(x, y, if (matrix[x, y]) 0 else -1)
        }
        for (format in listOf("png", "jpeg")) {
            val bytes = ByteArrayOutputStream().also { check(ImageIO.write(image, format, it)) }.toByteArray()
            val result = inspectArtifact(bytes, "image.$format")
            assertEquals("300", result["width"].toString())
            assertEquals("256", result["height"].toString())
            assertEquals(Sha256Utils.hash(text), result.getValue("qrTextSha256").jsonPrimitive.content)
            assertFalse(result.toString().contains(text))
            assertEquals(inspectionStatus("unverified"), inspectArtifact(bytes.copyOf(bytes.size - 1), "image.$format"))
        }
    }
}
