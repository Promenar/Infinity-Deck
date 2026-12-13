package com.promenar.infinity.ui.sync

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import kotlin.math.ceil

/** 跨平台二维码模块点阵（仅保留原生模块网格，由 Compose Canvas 按目标像素精确绘制）。 */
internal class SyncQrMatrix(
    val width: Int,
    val height: Int,
    private val modules: BooleanArray,
) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * width + x]
}

/** 无 GMS 离线二维码生成与 YUV 亮度平面解码工具（纯 ZXing + Compose Canvas，零 Android Bitmap 依赖）。 */
internal object SyncQrGraphics {
    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    /** 编码二维码原生模块矩阵，无额外边距（静区由外层容器控制）。 */
    fun encodeQrMatrix(content: String): SyncQrMatrix? {
        if (content.isBlank()) return null
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
            val width = matrix.width
            val height = matrix.height
            if (width <= 0 || height <= 0) return@runCatching null
            val modules = BooleanArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    modules[offset + x] = matrix.get(x, y)
                }
            }
            SyncQrMatrix(width = width, height = height, modules = modules)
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

    private fun tryDecode(reader: QRCodeReader, source: LuminanceSource): String? =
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

/** 跨平台 Compose Canvas 二维码绘制组件：按整数边界微重叠加粗，避免高分屏小数像素接缝。 */
@Composable
internal fun SyncQrCanvas(
    matrix: SyncQrMatrix,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        },
    ) {
        drawRect(color = InfinityPureWhite)
        if (matrix.width <= 0 || matrix.height <= 0) return@Canvas
        val cellW = size.width / matrix.width.toFloat()
        val cellH = size.height / matrix.height.toFloat()
        val rectSize = Size(ceil(cellW + 0.5f), ceil(cellH + 0.5f))
        for (y in 0 until matrix.height) {
            val top = y * cellH
            for (x in 0 until matrix.width) {
                if (matrix.isDark(x, y)) {
                    drawRect(
                        color = InfinityPureBlack,
                        topLeft = Offset(x * cellW, top),
                        size = rectSize,
                    )
                }
            }
        }
    }
}
