package com.promenar.infinity.ui.settings

import android.graphics.BitmapFactory
import java.io.File

internal actual fun platformAvatarDecodes(file: File): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (
        width <= 0 || height <= 0 ||
        width > AvatarStore.MAX_AVATAR_DIMENSION || height > AvatarStore.MAX_AVATAR_DIMENSION ||
        width.toLong() * height.toLong() > AvatarStore.MAX_AVATAR_PIXELS
    ) return false

    var sampleSize = 1
    while (maxOf(width, height) / sampleSize > AvatarStore.DECODE_PROBE_DIMENSION) {
        sampleSize *= 2
    }
    val probe = BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
    ) ?: return false
    return try {
        probe.width > 0 && probe.height > 0
    } finally {
        probe.recycle()
    }
}
