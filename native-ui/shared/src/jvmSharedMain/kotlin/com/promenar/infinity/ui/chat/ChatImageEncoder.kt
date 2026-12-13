package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.media.annotation.ImageAnnotationPreviewCodec
import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * 把用户选择的图片降采样并编码为 JPEG data URL，作为视觉模型输入。
 *
 * [openStream] 每次调用都需返回一个新的输入流：先只读尺寸，再按尺寸选择采样率解码。
 * 无法打开、不是可解码图片或编码失败时返回 null。
 */
internal object ChatImageEncoder {
    const val MAX_DIMENSION_PX = 1568
    const val JPEG_QUALITY = 85

    /** 画板预览先剥离私有 `inAn` 块再解码：编辑状态不外发，部分解码器也不接受未知块。 */
    fun encodeAnnotatedPreview(png: ByteArray): String? =
        runCatching { ImageAnnotationPreviewCodec.strip(png) }.getOrNull()?.let { stripped ->
            encodeToDataUrl { ByteArrayInputStream(stripped) }
        }

    fun encodeToDataUrl(openStream: () -> InputStream?): String? =
        encodePlatformImageToDataUrl(openStream, MAX_DIMENSION_PX, JPEG_QUALITY)

    /** 取 2 的幂采样率，使解码后的长边不小于 [MAX_DIMENSION_PX] 的一半且尽量接近上限。 */
    fun sampleSizeFor(width: Int, height: Int): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= MAX_DIMENSION_PX) sample *= 2
        return sample
    }
}

internal expect fun encodePlatformImageToDataUrl(
    openStream: () -> InputStream?,
    maxDimensionPx: Int,
    jpegQuality: Int,
): String?
