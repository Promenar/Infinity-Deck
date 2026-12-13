package com.promenar.infinity.ui.avatar

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.promenar.infinity.platform.LegacyImageUri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

actual typealias PlatformAvatarBitmap = Bitmap

internal actual fun PlatformAvatarBitmap.toComposeImageBitmap(): ImageBitmap = asImageBitmap()

internal actual fun PlatformAvatarBitmap.hasAlphaChannel(): Boolean = hasAlpha()

internal actual fun PlatformAvatarBitmap.release() {
    if (!isRecycled) recycle()
}

private val AvatarBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

internal actual fun DrawScope.drawAvatarTransformedBitmap(bitmap: ImageBitmap, transform: AvatarAffine) {
    val matrix = Matrix().apply { setValues(transform.toMatrixValues()) }
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawBitmap(bitmap.asAndroidBitmap(), matrix, AvatarBitmapPaint)
    }
}

internal actual fun avatarFileImageUri(file: File): LegacyImageUri = Uri.fromFile(file)

internal actual fun avatarParseImageUri(raw: String): LegacyImageUri = Uri.parse(raw)

internal actual fun avatarFileFromImageUri(uri: LegacyImageUri?): File? {
    if (uri?.scheme != "file") return null
    return uri.path?.let(::File)
}

internal actual object AvatarImageCodec {
    actual fun hasAlpha(source: AvatarSourceImage): Boolean = source.preview.hasAlpha()

    actual fun loadFile(file: File, cropAspectRatio: Float): AvatarSourceImage = loadFromStreams(
        uri = Uri.fromFile(file),
        cropAspectRatio = cropAspectRatio,
        openInput = { FileInputStream(file) },
    )

    actual fun exportFile(
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: File,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    ) {
        val sourceFile = avatarFileFromImageUri(source.uri)
        exportWithIO(
            source = source,
            state = state,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            preserveAlphaPng = preserveAlphaPng,
            openSourceInput = sourceFile?.let { file -> { FileInputStream(file) } },
            openDestinationOutput = {
                destination.parentFile?.mkdirs()
                FileOutputStream(destination)
            },
        )
    }

    fun load(resolver: ContentResolver, uri: Uri, cropAspectRatio: Float = 1f): AvatarSourceImage = loadFromStreams(
        uri = uri,
        cropAspectRatio = cropAspectRatio,
        openInput = { open(resolver, uri) },
    )

    /**
     * 按取景状态生成方形 JPEG 写入 [destination]。优先对裁剪区域做区域解码以保留原图细节，
     * 格式不支持区域解码时退回到显示位图。
     */
    fun export(resolver: ContentResolver, source: AvatarSourceImage, state: AvatarCropState, destination: Uri) =
        exportCropped(
            resolver = resolver,
            source = source,
            state = state,
            destination = destination,
            outputWidth = AvatarCropGeometry.OUTPUT_SIZE,
            outputHeight = AvatarCropGeometry.OUTPUT_SIZE,
            preserveAlphaPng = false,
        )

    fun exportCropped(
        resolver: ContentResolver,
        source: AvatarSourceImage,
        state: AvatarCropState,
        destination: Uri,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
    ) {
        exportWithIO(
            source = source,
            state = state,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            preserveAlphaPng = preserveAlphaPng,
            openSourceInput = { open(resolver, source.uri) },
            openDestinationOutput = { resolver.openOutputStream(destination, "wt") },
        )
    }

    private fun loadFromStreams(
        uri: Uri,
        cropAspectRatio: Float,
        openInput: () -> InputStream,
    ): AvatarSourceImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openInput().use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) throw IOException("无法识别图片尺寸")

        val exif = runCatching {
            openInput().use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val options = BitmapFactory.Options().apply {
            inSampleSize = AvatarSampling.forDisplay(width, height)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val preview = openInput().use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("无法解码图片")
        return AvatarSourceImage(
            uri = uri,
            geometry = AvatarCropGeometry(width, height, AvatarOrientation.fromExif(exif), cropAspectRatio),
            preview = preview,
        )
    }

    private fun exportWithIO(
        source: AvatarSourceImage,
        state: AvatarCropState,
        outputWidth: Int,
        outputHeight: Int,
        preserveAlphaPng: Boolean,
        openSourceInput: (() -> InputStream)?,
        openDestinationOutput: () -> OutputStream?,
    ) {
        require(outputWidth > 0 && outputHeight > 0) { "输出尺寸无效" }
        val geometry = source.geometry
        val region = geometry.sourceCropBounds(state)
        val decoded = openSourceInput?.let { decodeRegion(it, region, minOf(outputWidth, outputHeight)) }
        val (bitmap, transform) = if (decoded != null) {
            decoded to geometry.regionTransform(state, region, decoded.width, decoded.height, outputWidth.toFloat(), outputHeight)
        } else {
            val whole = AvatarPixelRect(0, 0, geometry.rawWidth, geometry.rawHeight)
            source.preview to geometry.regionTransform(state, whole, source.preview.width, source.preview.height, outputWidth.toFloat(), outputHeight)
        }
        val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        try {
            Canvas(output).apply {
                // JPEG 没有透明通道，透明区域按白底输出，避免变成黑色。
                if (!preserveAlphaPng) drawColor(Color.WHITE)
                drawBitmap(
                    bitmap,
                    Matrix().apply { setValues(transform.toMatrixValues()) },
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
            }
            val written = openDestinationOutput()?.use { stream ->
                val format = if (preserveAlphaPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                output.compress(format, AvatarCropGeometry.OUTPUT_JPEG_QUALITY, stream)
            } ?: false
            if (!written) throw IOException("无法写入头像文件")
        } finally {
            output.recycle()
            decoded?.recycle()
        }
    }

    private fun decodeRegion(
        openInput: () -> InputStream,
        region: AvatarPixelRect,
        targetSide: Int,
    ): Bitmap? = runCatching {
        openInput().use { stream ->
            val decoder = BitmapRegionDecoder.newInstance(stream) ?: return@use null
            try {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = AvatarSampling.forRegion(region.width, region.height, targetSide)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoder.decodeRegion(Rect(region.left, region.top, region.right, region.bottom), options)
            } finally {
                decoder.recycle()
            }
        }
    }.getOrNull()

    private fun open(resolver: ContentResolver, uri: Uri) =
        resolver.openInputStream(uri) ?: throw IOException("无法打开图片")
}
