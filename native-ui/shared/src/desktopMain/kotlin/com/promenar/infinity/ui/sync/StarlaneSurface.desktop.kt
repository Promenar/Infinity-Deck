package com.promenar.infinity.ui.sync

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal actual class StarlaneSurface actual constructor(width: Int, height: Int) {
    private val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
    private val buffer = ByteArray(width * height * 4)
    private val words = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
    private val bitmap = Bitmap().apply { check(allocPixels(info)) }
    private val frame = bitmap.asComposeImageBitmap()

    actual fun upload(pixels: IntArray): ImageBitmap {
        words.rewind()
        words.put(pixels)
        check(bitmap.installPixels(info, buffer, info.width * 4))
        bitmap.notifyPixelsChanged()
        return frame
    }
}
