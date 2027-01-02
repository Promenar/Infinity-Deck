package com.promenar.infinity.ui.chat.manager.skills

import android.graphics.BitmapFactory
import kotlinx.serialization.json.JsonObject

internal actual fun inspectPlatformImage(bytes: ByteArray): JsonObject {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    if (!canDecodeInspectionImage(width, height)) return imageInspection(width, height, null)
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    val pixels = try {
        require(bitmap.width == width && bitmap.height == height)
        IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
    } finally {
        bitmap.recycle()
    }
    return imageInspection(width, height, pixels)
}
