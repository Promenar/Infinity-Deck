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
import java.nio.file.Files
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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

internal data class StoryVideoMetadata(val width: Int, val height: Int, val durationMs: Long)

internal fun readVideoMetadata(context: Context, source: Uri): StoryVideoMetadata {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, source)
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

internal fun videoCropSize(
    width: Int, height: Int, crop: NormalizedCropRect, rotationDegrees: Int, maxEdge: Int,
): Pair<Int, Int> {
    require(rotationDegrees in setOf(0, 90, 180, 270) && maxEdge in 2..1080) { "视频旋转角度或最大边无效" }
    val w = width.toDouble() * (crop.right - crop.left)
    val h = height.toDouble() * (crop.bottom - crop.top)
    val scale = minOf(1.0, (maxEdge and -2) / maxOf(w, h))
    fun even(edge: Double) = ((edge * scale / 2).toInt() * 2).coerceAtLeast(2)
    return if (rotationDegrees % 180 == 0) even(w) to even(h) else even(h) to even(w)
}

internal suspend fun publishCroppedVideo(
    destination: File,
    maxEdge: Int,
    metadata: (File) -> StoryVideoMetadata,
    encode: suspend (File) -> Unit,
): File {
    val outputPath = destination.toPath().toAbsolutePath()
    require(!Files.exists(outputPath, java.nio.file.LinkOption.NOFOLLOW_LINKS)) { "视频输出目标已存在" }
    val temporary = Files.createTempFile(outputPath.parent, ".story-crop-", ".mp4").toFile()
    try {
        encode(temporary)
        require(temporary.length() in 1..StoryPortraitStore.MAX_VIDEO_BYTES.toLong()) { "输出视频为空或超过 24 MB" }
        val output = metadata(temporary)
        require(output.durationMs in 1..20_000L && output.width % 2 == 0 && output.height % 2 == 0 &&
            maxOf(output.width, output.height) <= maxEdge) {
            "输出视频时长或编码尺寸无效"
        }
        Files.move(temporary.toPath(), outputPath)
        return destination
    } finally {
        withContext(NonCancellable) { Files.deleteIfExists(temporary.toPath()) }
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

internal fun cropStoryImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray {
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

class StoryAnimatedMediaHelper(private val portraits: StoryPortraitStore) {
    suspend fun importWithCover(
        source: File,
        crop: NormalizedCropRect,
        coverBytes: ByteArray? = null,
    ): StoryPortraitAsset {
        val (bytes, cover) = withContext(Dispatchers.IO) {
            val bytes = readStoryMedia(source, StoryPortraitStore.MAX_IMAGE_BYTES)
            require(StoryPortraitContainer.detect(bytes).animation != null) { "输入须为 GIF 或动态 WebP" }
            bytes to (coverBytes ?: cropStoryImage(bytes, crop, 1024))
        }
        return portraits.importAsset(bytes, cover)
    }

    suspend fun exportLoopMp4(
        context: Context,
        source: File,
        crop: NormalizedCropRect,
        startMs: Long = 0,
        endMs: Long? = null,
        maxEdge: Int = 1080,
        destination: File,
    ): File = withContext(Dispatchers.IO) {
        val bytes = readStoryMedia(source, StoryPortraitStore.MAX_IMAGE_BYTES)
        val format = StoryPortraitContainer.detect(bytes)
        val animation = requireNotNull(format.animation) { "输入须为 GIF 或动态 WebP" }
        StoryPortraitStore.validateDimensions(animation.width, animation.height)
        val end = endMs ?: minOf(animation.durationMs, startMs.coerceAtMost(Long.MAX_VALUE - 20_000L) + 20_000L)
        require(startMs >= 0 && end > startMs && end <= animation.durationMs && end - startMs <= 20_000L) {
            "动图裁剪区间无效，单次导出最长 20 秒"
        }
        val (width, height) = videoCropSize(animation.width, animation.height, crop, 0, maxEdge)
        try {
            publishCroppedVideo(destination, maxEdge, { readVideoMetadata(context, Uri.fromFile(it)) }) { temporary ->
                decodeStoryAnimation(bytes, format).use { frames ->
                    encodeStoryAnimation(frames, crop, width, height, startMs, end, temporary)
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            throw IOException("动图无法导出为静音 MP4，请检查输入帧和设备 H.264 编码支持", failure)
        }
    }
}

internal fun readStoryMedia(file: File, limit: Int): ByteArray {
    val path = file.toPath()
    require(Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) { "媒体输入不是普通文件" }
    val size = Files.size(path)
    require(size in 1..limit.toLong()) { "媒体文件为空或超出大小限制" }
    return Files.newInputStream(path, java.nio.file.LinkOption.NOFOLLOW_LINKS).use { input ->
        ByteArray(size.toInt()).also { bytes ->
            java.io.DataInputStream(input).readFully(bytes)
            require(input.read() < 0) { "媒体文件在读取期间变化" }
        }
    }
}

internal suspend fun StoryCatalogRepository.importAnimatedPortraitWithCover(
    source: File,
    crop: com.promenar.infinity.ui.avatar.NormalizedCropRect,
): StoryPortraitAsset = StoryAnimatedMediaHelper(portraitStore).importWithCover(source, crop)

internal suspend fun StoryCatalogRepository.exportAnimatedPortraitAsMp4(
    context: android.content.Context,
    source: File,
    crop: com.promenar.infinity.ui.avatar.NormalizedCropRect,
    startMs: Long,
    endMs: Long?,
    destination: File,
): File = StoryAnimatedMediaHelper(portraitStore).exportLoopMp4(
    context = context,
    source = source,
    crop = crop,
    startMs = startMs,
    endMs = endMs,
    destination = destination,
)
