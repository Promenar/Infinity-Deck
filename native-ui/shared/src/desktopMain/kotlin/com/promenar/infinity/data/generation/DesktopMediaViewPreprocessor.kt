package com.promenar.infinity.data.generation

import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaViewMode
import com.promenar.infinity.domain.media.ViewedMedia
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.infra.util.Sha256Utils
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/** 按输入预算读取原始媒体，图片过大时采样解码并压缩。 */
internal class DesktopMediaViewPreprocessor(private val resolver: WorkspaceMediaResolver) : MediaViewPreprocessor {
    override suspend fun prepare(
        source: MediaResolution.Available, mode: MediaViewMode, timestamps: List<Double>, expectedSha256: String?,
    ): PreparedViewedMedia = withContext(Dispatchers.IO) {
        require(timestamps.isEmpty()) { "此桌面制品未提供视频关键帧提取。" }
        val ref = source.ref
        val original = resolver.open(source).use { input ->
            input.readNBytes(VIEW_MEDIA_MAX_BYTES + 1)
        }
        require(original.size <= VIEW_MEDIA_MAX_BYTES) { "媒体超出单次读取上限。" }
        val hash = Sha256Utils.hash(original)
        require(expectedSha256 == null || expectedSha256 == hash) { "媒体版本已改变，请重新查看。" }
        val part = if (ref.kind == MediaKind.IMAGE) prepareImage(original, ref.mimeType)
        else EncodedViewedMedia(ref.kind, ref.mimeType, original)
        PreparedViewedMedia(ViewedMedia(ref.copy(sha256 = hash), mode, timestamps), listOf(part))
    }

    private fun prepareImage(bytes: ByteArray, mime: String): EncodedViewedMedia {
        val stream = ImageIO.createImageInputStream(bytes.inputStream()) ?: error("无法打开图片。")
        stream.use {
            val readers = ImageIO.getImageReaders(it)
            require(readers.hasNext()) { "图片格式在桌面端不可解码。" }
            val reader = readers.next()
            try {
                reader.setInput(it, true, true)
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                if (maxOf(width, height) <= 2048 && bytes.size <= VIEW_MEDIA_MAX_IMAGE_BYTES) {
                    return EncodedViewedMedia(MediaKind.IMAGE, mime, bytes)
                }
                val factor = ceil(maxOf(width, height) / 1600.0).toInt().coerceAtLeast(1)
                val params = reader.defaultReadParam.apply { setSourceSubsampling(factor, factor, 0, 0) }
                val decoded = reader.read(0, params)
                val rgb = BufferedImage(decoded.width, decoded.height, BufferedImage.TYPE_INT_RGB)
                val graphics = rgb.createGraphics()
                try {
                    graphics.color = java.awt.Color.WHITE
                    graphics.fillRect(0, 0, rgb.width, rgb.height)
                    graphics.drawImage(decoded, 0, 0, null)
                } finally {
                    graphics.dispose()
                    decoded.flush()
                }
                return try {
                    val compressed = ByteArrayOutputStream().also { output -> check(ImageIO.write(rgb, "jpeg", output)) }.toByteArray()
                    require(compressed.size <= VIEW_MEDIA_MAX_IMAGE_BYTES) { "图片压缩后仍超过单次输入预算。" }
                    EncodedViewedMedia(MediaKind.IMAGE, "image/jpeg", compressed)
                } finally { rgb.flush() }
            } finally { reader.dispose() }
        }
    }
}
