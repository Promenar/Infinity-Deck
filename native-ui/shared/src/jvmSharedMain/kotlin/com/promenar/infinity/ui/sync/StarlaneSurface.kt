package com.promenar.infinity.ui.sync

import androidx.compose.ui.graphics.ImageBitmap

/** 同尺寸的连续帧复用原生像素缓冲，避免每次星流变化都分配整幅图。 */
internal expect class StarlaneSurface(width: Int, height: Int) {
    fun upload(pixels: IntArray): ImageBitmap
}
