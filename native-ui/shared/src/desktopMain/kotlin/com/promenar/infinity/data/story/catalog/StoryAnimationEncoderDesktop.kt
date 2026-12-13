package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.jetbrains.skia.EncodedImageFormat

internal actual suspend fun encodeStoryAnimation(
    frames: StoryAnimationFrames,
    crop: NormalizedCropRect,
    width: Int,
    height: Int,
    startMs: Long,
    endMs: Long,
    destination: File,
) {
    throw UnsupportedOperationException("当前平台不支持剧场视频导出")
}

/** 裁切每个合成帧并保留帧延时。原生 Skia 提供 WebP 单帧编码，JDK 提供 GIF 容器写入。 */
internal suspend fun cropDesktopStoryAnimation(
    bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int, extension: String,
): ByteArray {
    require(bytes.size in 1..StoryPortraitStore.MAX_IMAGE_BYTES)
    decodeStoryAnimation(bytes, StoryPortraitContainer.detect(bytes)).use { frames ->
        val source = frames as SkikoStoryFrames
        val rect = crop.sourceRect(source.width, source.height)
        val (width, height) = storyImageSize(rect.width, rect.height, maxEdge)
        return when (extension) {
            "gif" -> encodeGif(source, crop, width, height)
            "webp" -> encodeWebp(source, crop, width, height)
            else -> throw IllegalArgumentException("动画输出须为 GIF 或 WebP")
        }.also { require(it.size <= StoryPortraitStore.MAX_IMAGE_BYTES) { "输出动画超过大小限制" } }
    }
}

private suspend fun encodeWebp(source: SkikoStoryFrames, crop: NormalizedCropRect, width: Int, height: Int): ByteArray {
    val payload = ByteArrayOutputStream()
    payload.chunk("VP8X", ByteArrayOutputStream().apply {
        little(0x12, 4)
        little(width - 1, 3)
        little(height - 1, 3)
    }.toByteArray())
    payload.chunk("ANIM", ByteArray(6))
    for ((index, delay) in source.durations.withIndex()) {
        currentCoroutineContext().ensureActive()
        val frame = source.frame(index, crop, width, height) { it.encoded(EncodedImageFormat.WEBP) }
        val body = ByteArrayOutputStream()
        body.write(ByteArray(6))
        body.little(width - 1, 3)
        body.little(height - 1, 3)
        body.little(delay, 3)
        body.write(2) // 整帧替换，避免前帧透过透明区域。
        val buffer = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN)
        var cursor = 12
        while (cursor < frame.size) {
            val tag = frame.decodeToString(cursor, cursor + 4)
            val length = buffer.getInt(cursor + 4)
            val total = 8 + length + (length and 1)
            if (tag in setOf("ALPH", "VP8 ", "VP8L")) body.write(frame, cursor, total)
            cursor += total
        }
        payload.chunk("ANMF", body.toByteArray())
        require(payload.size() + 12 <= StoryPortraitStore.MAX_IMAGE_BYTES) { "输出动画超过大小限制" }
    }
    return ByteArrayOutputStream().apply {
        write("RIFF".encodeToByteArray())
        little(payload.size() + 4, 4)
        write("WEBP".encodeToByteArray())
        payload.writeTo(this)
    }.toByteArray()
}

private fun ByteArrayOutputStream.little(value: Int, bytes: Int) {
    repeat(bytes) { write(value ushr (8 * it)) }
}

private fun ByteArrayOutputStream.chunk(tag: String, bytes: ByteArray) {
    write(tag.encodeToByteArray())
    little(bytes.size, 4)
    write(bytes)
    if (bytes.size and 1 != 0) write(0)
}

private suspend fun encodeGif(source: SkikoStoryFrames, crop: NormalizedCropRect, width: Int, height: Int): ByteArray {
    val writer = ImageIO.getImageWritersByFormatName("gif").next()
    val output = ByteArrayOutputStream()
    try {
        checkNotNull(ImageIO.createImageOutputStream(output)).use { stream ->
            writer.output = stream
            writer.prepareWriteSequence(null)
            for ((index, delay) in source.durations.withIndex()) {
                currentCoroutineContext().ensureActive()
                val image = source.frame(index, crop, width, height) {
                    ImageIO.read(it.encoded().inputStream())
                }
                val parameters = writer.defaultWriteParam
                val type = ImageTypeSpecifier.createFromRenderedImage(image)
                val metadata = writer.getDefaultImageMetadata(type, parameters)
                val name = metadata.nativeMetadataFormatName
                val root = metadata.getAsTree(name) as IIOMetadataNode
                val control = root.getElementsByTagName("GraphicControlExtension").item(0) as IIOMetadataNode
                control.setAttribute("disposalMethod", "restoreToBackgroundColor")
                control.setAttribute("delayTime", ((delay + 5) / 10).coerceIn(2, 65535).toString())
                if (index == 0) {
                    val extensions = IIOMetadataNode("ApplicationExtensions")
                    extensions.appendChild(IIOMetadataNode("ApplicationExtension").apply {
                        setAttribute("applicationID", "NETSCAPE")
                        setAttribute("authenticationCode", "2.0")
                        userObject = byteArrayOf(1, 0, 0)
                    })
                    root.appendChild(extensions)
                }
                metadata.setFromTree(name, root)
                writer.writeToSequence(IIOImage(image, null, metadata), parameters)
                require(stream.streamPosition <= StoryPortraitStore.MAX_IMAGE_BYTES) { "输出动画超过大小限制" }
            }
            writer.endWriteSequence()
        }
        return output.toByteArray()
    } finally {
        writer.dispose()
    }
}
