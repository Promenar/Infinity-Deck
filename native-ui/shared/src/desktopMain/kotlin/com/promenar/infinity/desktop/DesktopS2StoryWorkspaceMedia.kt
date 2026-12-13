package com.promenar.infinity.desktop

import com.promenar.infinity.data.story.agent.StoryWorkspaceMedia
import com.promenar.infinity.data.story.agent.StoryWorkspaceMediaProbe
import com.promenar.infinity.data.story.agent.theaterFailure
import com.promenar.infinity.data.story.agent.workspaceVirtualPath
import com.promenar.infinity.data.story.catalog.StoryPortraitContainer
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class DesktopS2StoryWorkspaceMedia(
    private val resolver: WorkspaceMediaResolver,
    private val stagingDirectory: File,
) : StoryWorkspaceMedia {
    override suspend fun <T> stage(
        sessionId: String,
        rawPath: String,
        use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T,
    ): T = withContext(Dispatchers.IO) {
        val available = resolver.resolve(sessionId, workspaceVirtualPath(rawPath)) as? MediaResolution.Available
            ?: theaterFailure("工作区媒体不可读")
        val max = StoryPortraitStore.MAX_VIDEO_BYTES
        val bytes = resolver.open(available).use { it.readNBytes(max + 1) }
        if (bytes.size > max) theaterFailure("工作区媒体超过大小限制")
        val format = StoryPortraitContainer.detect(bytes)
        if (format.video) theaterFailure("当前桌面制品未启用剧场视频立绘")
        require(bytes.size <= StoryPortraitStore.limitForExtension(format.extension)) { "媒体大小超出限制" }
        val animation = format.animation
        val probe = if (animation == null) {
            val image = decode(bytes)
            val hasAlpha = image.colorModel.hasAlpha() && (0 until image.height).any { y ->
                (0 until image.width).any { x -> image.getRGB(x, y) ushr 24 != 255 }
            }
            StoryWorkspaceMediaProbe(format.extension, image.width, image.height, null, hasAlpha, false, false, bytes.size)
        } else {
            StoryPortraitStore.validateDimensions(animation.width, animation.height)
            StoryWorkspaceMediaProbe(format.extension, animation.width, animation.height, animation.durationMs,
                animation.hasAlpha, false, true, bytes.size)
        }
        val file = File.createTempFile("theater-media-", ".tmp", stagingDirectory)
        try {
            file.writeBytes(bytes)
            use(file, bytes, probe)
        } finally {
            file.delete()
        }
    }

    override fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray {
        val source = decode(bytes)
        val left = floor(crop.left * source.width).toInt().coerceIn(0, source.width - 1)
        val top = floor(crop.top * source.height).toInt().coerceIn(0, source.height - 1)
        val width = ceil(crop.right * source.width).toInt().coerceIn(left + 1, source.width) - left
        val height = ceil(crop.bottom * source.height).toInt().coerceIn(top + 1, source.height) - top
        val scale = minOf(1.0, maxEdge.toDouble() / maxOf(width, height))
        val result = BufferedImage((width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
        val graphics = result.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.drawImage(source, 0, 0, result.width, result.height, left, top, left + width, top + height, null)
        } finally {
            graphics.dispose()
        }
        return ByteArrayOutputStream().use { output ->
            check(ImageIO.write(result, "png", output)) { "无法编码 PNG 图片" }
            output.toByteArray()
        }
    }

    private fun decode(bytes: ByteArray): BufferedImage =
        checkNotNull(ImageIO.createImageInputStream(ByteArrayInputStream(bytes))) { "无法读取图片" }.use { input ->
            val readers = ImageIO.getImageReaders(input)
            if (!readers.hasNext()) theaterFailure("桌面端无法解码该图片格式")
            val reader = readers.next()
            try {
                reader.setInput(input, true, true)
                StoryPortraitStore.validateDimensions(reader.getWidth(0), reader.getHeight(0))
                reader.read(0)
            } finally {
                reader.dispose()
            }
        }
}
