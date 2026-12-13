package com.promenar.infinity.ui.annotation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.promenar.infinity.domain.media.ImageAnnotationKind

/** 选区在画板与预览图里的显示色，导出蒙版时不使用。 */
const val MaskTint: Int = 0xFFFF5A8C.toInt()

/** 预览图长边上限，与发送时的图片重编码上限一致。 */
const val AnnotationPreviewMaxEdge = 1568

/** 跨平台画板源图句柄，封装 Android Bitmap 或桌面 Skia Image。 */
internal expect class AnnotationPlatformBitmap {
    val width: Int
    val height: Int
    fun asComposeImageBitmap(): ImageBitmap
    fun encodePng(): ByteArray
    fun release()
}

/**
 * 同一套绘制同时用于屏幕显示与原始像素导出，保证所见即所得。
 * Android 与桌面端分别经由原生画布和 Skia 离屏表面执行，共享同一套画板数据与几何约定。
 */
expect class AnnotationRenderer() {
    val measurer: LabelMeasurer

    internal fun drawStageOverlay(
        drawScope: DrawScope,
        board: AnnotationBoard,
        ops: List<BoardOp>,
        scale: Float,
        origin: Offset,
        drawnSize: Size,
        hasSourceImage: Boolean,
    )

    /** 按原始像素导出图层 PNG：标注为透明底；选区为涂抹处透明、其余不透明黑；草图为白底。 */
    internal fun exportLayerPng(kind: ImageAnnotationKind, ops: List<BoardOp>, width: Int, height: Int): ByteArray

    /** 给对话模型看的合成预览 PNG：原图＋标注或半透明选区，草图即草图；长边不超过 [AnnotationPreviewMaxEdge]。 */
    internal fun exportPreviewPng(
        kind: ImageAnnotationKind,
        source: AnnotationPlatformBitmap?,
        ops: List<BoardOp>,
        width: Int,
        height: Int,
    ): ByteArray
}

internal fun isLightArgbColor(color: Int): Boolean {
    val r = (color ushr 16) and 0xFF
    val g = (color ushr 8) and 0xFF
    val b = color and 0xFF
    return 0.299 * r + 0.587 * g + 0.114 * b > 150
}
