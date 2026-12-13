package com.promenar.infinity.data.story.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** 裁切坐标基于视频按容器方向显示的画面，先裁切，再镜像、顺时针旋转。 */
@OptIn(UnstableApi::class)
class Media3PortraitVideoCropper(context: Context) {
    private val appContext = context.applicationContext

    suspend fun export(
        source: File,
        crop: NormalizedCropRect,
        rotationDegrees: Int = 0,
        mirrored: Boolean = false,
        startMs: Long,
        endMs: Long,
        maxEdge: Int = 1080,
        destination: File,
    ): File = export(Uri.fromFile(source), crop, rotationDegrees, mirrored, startMs, endMs, maxEdge, destination)

    suspend fun export(
        source: Uri,
        crop: NormalizedCropRect,
        rotationDegrees: Int = 0,
        mirrored: Boolean = false,
        startMs: Long,
        endMs: Long,
        maxEdge: Int = 1080,
        destination: File,
    ): File = withContext(Dispatchers.IO) {
        require(startMs >= 0 && endMs > startMs && endMs - startMs <= 20_000L) { "视频裁剪时长须在 1 至 20000 毫秒之间" }
        val input = readVideoMetadata(appContext, source)
        require(endMs <= input.durationMs) { "视频裁剪区间超出源文件时长" }
        val (width, height) = videoCropSize(input.width, input.height, crop, rotationDegrees, maxEdge)
        val ndc = crop.toMedia3Ndc()
        require(ndc.leftNdc < ndc.rightNdc && ndc.bottomNdc < ndc.topNdc) { "视频裁切框过小" }
        val effects = buildList<Effect> {
            if (crop != NormalizedCropRect.FULL) add(Crop(ndc.leftNdc, ndc.rightNdc, ndc.bottomNdc, ndc.topNdc))
            if (mirrored) add(ScaleAndRotateTransformation.Builder().setScale(-1f, 1f).build())
            if (rotationDegrees != 0) add(ScaleAndRotateTransformation.Builder().setRotationDegrees(-rotationDegrees.toFloat()).build())
            add(Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_STRETCH_TO_FIT))
        }
        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs).setEndPositionMs(endMs).build()
        val item = EditedMediaItem.Builder(MediaItem.Builder().setUri(source).setClippingConfiguration(clipping).build())
            .setRemoveAudio(true).setEffects(Effects(emptyList(), effects)).build()
        publishCroppedVideo(destination, maxEdge, { readVideoMetadata(appContext, Uri.fromFile(it)) }) { temporary ->
            withContext(Dispatchers.Main.immediate) { transform(item, temporary) }
        }
    }

    private suspend fun transform(item: EditedMediaItem, output: File) {
        var transformer: Transformer? = null
        try {
            suspendCancellableCoroutine { continuation ->
                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        if (continuation.isActive) continuation.resumeWithException(IOException("视频裁切导出失败", exportException))
                    }
                }
                transformer = Transformer.Builder(appContext).setVideoMimeType(MimeTypes.VIDEO_H264)
                    .addListener(listener).build()
                transformer!!.start(item, output.absolutePath)
            }
        } finally {
            // Transformer 的启动与取消必须在同一个 Looper。
            transformer?.cancel()
        }
    }
}

internal fun readVideoMetadata(context: Context, source: Uri): StoryVideoMetadata =
    readVideoMetadata { it.setDataSource(context, source) }

internal actual fun readStoryVideoMetadata(file: File): StoryVideoMetadata =
    readVideoMetadata { it.setDataSource(file.absolutePath) }

private fun readVideoMetadata(setSource: (MediaMetadataRetriever) -> Unit): StoryVideoMetadata {
    val retriever = MediaMetadataRetriever()
    try {
        setSource(retriever)
        fun number(key: Int) = requireNotNull(retriever.extractMetadata(key)?.toLongOrNull()) { "无法识别视频尺寸或时长" }
        val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
        val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
        StoryPortraitStore.validateDimensions(width, height)
        val duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION)
        require(duration > 0) { "视频时长无效" }
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
        return if (rotation == "90" || rotation == "270") StoryVideoMetadata(height, width, duration)
        else StoryVideoMetadata(width, height, duration)
    } finally {
        retriever.release()
    }
}

internal fun croppedBitmap(source: Bitmap, crop: NormalizedCropRect, width: Int, height: Int): Bitmap {
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val scaleX = width / ((crop.right - crop.left) * source.width)
    val scaleY = height / ((crop.bottom - crop.top) * source.height)
    val bounds = RectF(
        -crop.left * source.width * scaleX, -crop.top * source.height * scaleY,
        (1f - crop.left) * source.width * scaleX, (1f - crop.top) * source.height * scaleY,
    )
    Canvas(output).drawBitmap(source, null, bounds, Paint(Paint.FILTER_BITMAP_FLAG))
    return output
}

internal fun decodeStoryImage(bytes: ByteArray): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
        StoryPortraitStore.validateDimensions(info.size.width, info.size.height)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

internal actual fun cropStoryImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray {
    val bitmap = decodeStoryImage(bytes)
    try {
        val width = (crop.right - crop.left) * bitmap.width
        val height = (crop.bottom - crop.top) * bitmap.height
        val scale = minOf(1f, maxEdge / maxOf(width, height))
        val output = croppedBitmap(bitmap, crop, (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1))
        return try {
            output.encodePng()
        } finally {
            output.recycle()
        }
    } finally {
        bitmap.recycle()
    }
}

internal suspend fun StoryCatalogRepository.exportAnimatedPortraitAsMp4(
    context: android.content.Context,
    source: File,
    crop: com.promenar.infinity.ui.avatar.NormalizedCropRect,
    startMs: Long,
    endMs: Long?,
    destination: File,
): File = StoryAnimatedMediaHelper(portraitStore).exportLoopMp4(
    context, source, crop, startMs, endMs, destination = destination,
)

suspend fun StoryAnimatedMediaHelper.exportLoopMp4(
    context: Context,
    source: File,
    crop: NormalizedCropRect,
    startMs: Long = 0,
    endMs: Long? = null,
    maxEdge: Int = 1080,
    destination: File,
): File = exportLoopMp4(
    source = source,
    crop = crop,
    startMs = startMs,
    endMs = endMs,
    maxEdge = maxEdge,
    destination = destination,
    inspectVideo = { readVideoMetadata(context, Uri.fromFile(it)) },
)


internal actual fun probeStoryImage(bytes: ByteArray): StoryImageMetadata {
    val bitmap = decodeStoryImage(bytes)
    return try {
        StoryImageMetadata(bitmap.width, bitmap.height, bitmap.hasTransparentPixels())
    } finally {
        bitmap.recycle()
    }
}
