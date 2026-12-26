package com.promenar.infinity.ui.sync

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal actual class StarlaneSurface actual constructor(private val width: Int, private val height: Int) {
    private val buffers = Array(2) { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
    private val frames = buffers.map { it.asImageBitmap() }
    private var index = 0

    actual fun upload(pixels: IntArray): ImageBitmap {
        index = 1 - index
        buffers[index].setPixels(pixels, 0, width, 0, 0, width, height)
        return frames[index]
    }
}
