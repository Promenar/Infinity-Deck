package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class StoryVideoMetadata(val width: Int, val height: Int, val durationMs: Long)
internal data class StoryImageMetadata(val width: Int, val height: Int, val hasAlpha: Boolean)

internal expect fun readStoryVideoMetadata(file: File): StoryVideoMetadata
internal expect fun probeStoryImage(bytes: ByteArray): StoryImageMetadata
internal expect fun cropStoryImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray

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
        source: File,
        crop: NormalizedCropRect,
        startMs: Long = 0,
        endMs: Long? = null,
        maxEdge: Int = 1080,
        destination: File,
    ): File = exportLoopMp4(source, crop, startMs, endMs, maxEdge, destination, ::readStoryVideoMetadata)

    internal suspend fun exportLoopMp4(
        source: File,
        crop: NormalizedCropRect,
        startMs: Long = 0,
        endMs: Long? = null,
        maxEdge: Int = 1080,
        destination: File,
        inspectVideo: (File) -> StoryVideoMetadata,
    ): File = withContext(Dispatchers.IO) {
        if (!defaultPlatformCapabilities().supportsVideoEditingFfmpeg) throw UnsupportedOperationException("当前平台不支持剧场视频导出")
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
            publishCroppedVideo(destination, maxEdge, inspectVideo) { temporary ->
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
