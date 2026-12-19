package com.promenar.infinity.data.export

import android.graphics.Bitmap

actual typealias LegacyExportBitmap = Bitmap

actual fun readLegacyExportBand(bitmap: LegacyExportBitmap, width: Int, rows: Int, pixels: IntArray) {
    try {
        require(bitmap.width == width && bitmap.height == rows) { "PNG 条带尺寸不匹配" }
        bitmap.getPixels(pixels, 0, width, 0, 0, width, rows)
    } finally {
        bitmap.recycle()
    }
}
