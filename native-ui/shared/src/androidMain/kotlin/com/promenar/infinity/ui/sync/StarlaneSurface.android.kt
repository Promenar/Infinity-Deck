package com.promenar.infinity.ui.sync

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal actual class StarlaneSurface actual constructor(private val width: Int, private val height: Int) {
    // 外层 StarlaneRenderer 已维护双缓冲 StarlaneSurface，每槽仅需持有一张位图避免 4 倍内存占用。
    private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val frame = bitmap.asImageBitmap()

    actual fun upload(pixels: IntArray): ImageBitmap {
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return frame
    }
}
