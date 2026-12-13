package com.promenar.infinity.data.sync.protocol

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

internal object DesktopSyncQrCodec {
    fun encodeQrMatrix(payload: String, sizePx: Int = 256): Array<BooleanArray> {
        require(payload.isNotBlank()) { "二维码内容不能为空" }
        require(sizePx > 0) { "二维码尺寸必须大于零" }
        val matrix = try {
            QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 4,
            ))
        } catch (failure: WriterException) {
            throw IllegalArgumentException("无法生成同步二维码", failure)
        }
        require(matrix.width == sizePx && matrix.height == sizePx) { "二维码尺寸不足以容纳同步内容" }
        return Array(sizePx) { y -> BooleanArray(sizePx) { x -> matrix[x, y] } }
    }

    fun encodeQrMatrix(payload: SyncQrPayload, sizePx: Int = 256): Array<BooleanArray> =
        encodeQrMatrix(payload.encode(), sizePx)

    fun parse(payload: String): SyncQrPayload = SyncQrPayload.decode(payload)
}
