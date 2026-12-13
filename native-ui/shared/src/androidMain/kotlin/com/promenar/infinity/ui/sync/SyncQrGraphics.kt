package com.promenar.infinity.ui.sync

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** 无 GMS 离线二维码生成与 YUV 亮度平面解码工具。 */
internal object SyncQrGraphics {
    private const val DARK_MODULE_COLOR = 0xFF0E1014.toInt()
    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    fun renderQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) DARK_MODULE_COLOR else Color.WHITE
                }
            }
            createBitmap(width, height).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    /** 从 CameraX Y 平面紧凑数组解码二维码文本；同时兼容旋转 90/180/270 帧。 */
    fun decodeLumaQr(
        luma: ByteArray,
        width: Int,
        height: Int,
        reader: QRCodeReader = QRCodeReader(),
    ): String? {
        if (width <= 0 || height <= 0 || luma.size < width * height) return null
        val source = PlanarYUVLuminanceSource(
            luma,
            width,
            height,
            0,
            0,
            width,
            height,
            false,
        )
        return tryDecode(reader, source) ?: run {
            if (source.isRotateSupported) {
                tryDecode(reader, source.rotateCounterClockwise())
            } else {
                null
            }
        }
    }

    private fun tryDecode(reader: QRCodeReader, source: com.google.zxing.LuminanceSource): String? =
        try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), decodeHints).text
        } catch (_: ReaderException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } finally {
            reader.reset()
        }
}
