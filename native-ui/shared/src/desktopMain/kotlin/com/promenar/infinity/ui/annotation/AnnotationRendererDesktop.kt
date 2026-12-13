package com.promenar.infinity.ui.annotation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.promenar.infinity.domain.media.ImageAnnotationKind
import java.io.IOException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Path as SkiaPath
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

internal actual class AnnotationPlatformBitmap(val image: SkiaImage) {
    actual val width: Int get() = image.width
    actual val height: Int get() = image.height
    actual fun asComposeImageBitmap(): ImageBitmap = image.toComposeImageBitmap()
    actual fun encodePng(): ByteArray = image.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes }
        ?: throw IOException("无法编码 PNG 图层")
    actual fun release() {
        runCatching { image.close() }
    }
}

actual class AnnotationRenderer actual constructor() {
    private val stroke = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeCap = PaintStrokeCap.ROUND
        strokeJoin = PaintStrokeJoin.ROUND
    }
    private val fill = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.FILL
    }
    private val paperPaint = SkiaPaint().apply {
        isAntiAlias = false
        mode = PaintMode.FILL
        color = 0xFFFFFFFF.toInt()
    }
    private val textPaint = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.FILL
    }
    private val outlinePaint = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeJoin = PaintStrokeJoin.ROUND
    }
    private val clear = SkiaPaint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeCap = PaintStrokeCap.ROUND
        strokeJoin = PaintStrokeJoin.ROUND
        blendMode = BlendMode.CLEAR
    }
    private val typeface = FontMgr.default.matchFamilyStyle(null, FontStyle.BOLD)
        ?: FontMgr.default.matchFamilyStyle(null, FontStyle.NORMAL)
    private val font = Font(typeface, 16f)

    actual val measurer = LabelMeasurer { text, size ->
        font.size = size
        font.measureTextWidth(text)
    }

    internal actual fun drawStageOverlay(
        drawScope: DrawScope,
        board: AnnotationBoard,
        ops: List<BoardOp>,
        scale: Float,
        origin: Offset,
        drawnSize: Size,
        hasSourceImage: Boolean,
    ) {
        drawScope.drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = native.save()
            native.translate(origin.x, origin.y)
            native.clipRect(SkiaRect.makeWH(drawnSize.width, drawnSize.height))
            if (!hasSourceImage) {
                native.drawRect(SkiaRect.makeWH(drawnSize.width, drawnSize.height), paperPaint)
            }
            if (board.kind == ImageAnnotationKind.MASK) {
                drawMask(native, ops, scale, MaskTint, 128)
            } else {
                drawOps(native, ops, scale)
            }
            native.restoreToCount(saved)
        }
    }

    internal actual fun exportLayerPng(kind: ImageAnnotationKind, ops: List<BoardOp>, width: Int, height: Int): ByteArray {
        Surface.makeRasterN32Premul(width, height).use { surface ->
            val canvas = surface.canvas
            when (kind) {
                ImageAnnotationKind.MARKUP -> drawOps(canvas, ops, 1f)
                ImageAnnotationKind.SKETCH -> {
                    canvas.clear(0xFFFFFFFF.toInt())
                    drawOps(canvas, ops, 1f)
                }
                ImageAnnotationKind.MASK -> {
                    canvas.clear(0xFF000000.toInt())
                    Surface.makeRasterN32Premul(width, height).use { shapeSurface ->
                        drawMask(shapeSurface.canvas, ops, 1f, 0xFFFFFFFF.toInt(), 255)
                        shapeSurface.makeImageSnapshot().use { shapeImage ->
                            SkiaPaint().apply { blendMode = BlendMode.DST_OUT }.use { punch ->
                                canvas.drawImage(shapeImage, 0f, 0f, punch)
                            }
                        }
                    }
                }
            }
            surface.makeImageSnapshot().use { snapshot ->
                return snapshot.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes }
                    ?: throw IOException("无法导出标注图层 PNG")
            }
        }
    }

    internal actual fun exportPreviewPng(
        kind: ImageAnnotationKind,
        source: AnnotationPlatformBitmap?,
        ops: List<BoardOp>,
        width: Int,
        height: Int,
    ): ByteArray {
        val scale = min(1f, AnnotationPreviewMaxEdge.toFloat() / max(width, height))
        val outWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val outHeight = (height * scale).roundToInt().coerceAtLeast(1)
        Surface.makeRasterN32Premul(outWidth, outHeight).use { surface ->
            val canvas = surface.canvas
            if (source != null) {
                SkiaPaint().apply { isAntiAlias = true }.use { drawPaint ->
                    canvas.drawImageRect(
                        source.image,
                        SkiaRect.makeWH(source.width.toFloat(), source.height.toFloat()),
                        SkiaRect.makeWH(outWidth.toFloat(), outHeight.toFloat()),
                        SamplingMode.LINEAR,
                        drawPaint,
                        false,
                    )
                }
            } else {
                canvas.clear(0xFFFFFFFF.toInt())
            }
            if (kind == ImageAnnotationKind.MASK) {
                drawMask(canvas, ops, scale, MaskTint, 128)
            } else {
                drawOps(canvas, ops, scale)
            }
            surface.makeImageSnapshot().use { snapshot ->
                return snapshot.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes }
                    ?: throw IOException("无法导出标注预览 PNG")
            }
        }
    }

    private fun drawOps(canvas: SkiaCanvas, ops: List<BoardOp>, scale: Float) {
        ops.forEach { drawOp(canvas, it, scale) }
    }

    private fun drawOp(canvas: SkiaCanvas, op: BoardOp, scale: Float) {
        when (op) {
            is BoardOp.Pen -> {
                stroke.color = op.color
                stroke.strokeWidth = op.width * scale
                buildSmoothPath(op.points, scale).use { built -> canvas.drawPath(built, stroke) }
            }
            is BoardOp.Line -> {
                stroke.color = op.color
                stroke.strokeWidth = op.width * scale
                val ax = op.start.x * scale; val ay = op.start.y * scale
                val bx = op.end.x * scale; val by = op.end.y * scale
                canvas.drawLine(ax, ay, bx, by, stroke)
                if (op.arrow) {
                    val angle = atan2(by - ay, bx - ax)
                    val head = max(op.width * 4.2f, 14f) * scale
                    for (side in intArrayOf(-1, 1)) {
                        val a = angle + side * 0.5f
                        canvas.drawLine(bx, by, bx - head * cos(a), by - head * sin(a), stroke)
                    }
                }
            }
            is BoardOp.Box -> {
                stroke.color = op.color
                stroke.strokeWidth = op.width * scale
                canvas.drawRect(
                    SkiaRect.makeLTRB(
                        min(op.start.x, op.end.x) * scale,
                        min(op.start.y, op.end.y) * scale,
                        max(op.start.x, op.end.x) * scale,
                        max(op.start.y, op.end.y) * scale,
                    ),
                    stroke,
                )
            }
            is BoardOp.Label -> {
                val size = op.size * scale
                font.size = size
                val textWidth = font.measureTextWidth(op.text)
                val x = op.at.x * scale - textWidth / 2f
                val metrics = font.metrics
                val baseline = op.at.y * scale - (metrics.ascent + metrics.descent) / 2f
                if (op.outline) {
                    outlinePaint.strokeWidth = size * 0.18f
                    outlinePaint.color = if (isLightArgbColor(op.color)) 0xD9000000.toInt() else 0xF2FFFFFF.toInt()
                    canvas.drawString(op.text, x, baseline, font, outlinePaint)
                }
                textPaint.color = op.color
                canvas.drawString(op.text, x, baseline, font, textPaint)
            }
            is BoardOp.MaskStroke -> Unit
        }
    }

    private fun drawMask(canvas: SkiaCanvas, ops: List<BoardOp>, scale: Float, color: Int, alpha: Int) {
        val strokes = ops.filterIsInstance<BoardOp.MaskStroke>()
        if (strokes.isEmpty()) return
        fill.alpha = alpha
        val layer = canvas.saveLayer(null, fill)
        stroke.color = color
        strokes.forEach { s ->
            val paint = if (s.erase) clear else stroke
            paint.strokeWidth = s.width * scale
            buildSmoothPath(s.points, scale).use { built -> canvas.drawPath(built, paint) }
        }
        canvas.restoreToCount(layer)
        fill.alpha = 255
    }

    private fun buildSmoothPath(points: List<BoardPoint>, scale: Float): SkiaPath {
        PathBuilder().use { builder ->
            if (points.isEmpty()) return builder.detach()
            val first = points.first()
            builder.moveTo(first.x * scale, first.y * scale)
            if (points.size == 1) {
                builder.lineTo(first.x * scale + 0.01f, first.y * scale)
                return builder.detach()
            }
            for (i in 1 until points.size - 1) {
                val p = points[i]
                val next = points[i + 1]
                builder.quadTo(
                    p.x * scale,
                    p.y * scale,
                    (p.x + next.x) / 2f * scale,
                    (p.y + next.y) / 2f * scale,
                )
            }
            val last = points.last()
            builder.lineTo(last.x * scale, last.y * scale)
            return builder.detach()
        }
    }
}
