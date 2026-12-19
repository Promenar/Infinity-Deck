package com.promenar.infinity.data.export

import java.awt.image.BufferedImage

actual class LegacyExportBitmap(val image: BufferedImage)

actual fun readLegacyExportBand(bitmap: LegacyExportBitmap, width: Int, rows: Int, pixels: IntArray) {
    try {
        require(bitmap.image.width == width && bitmap.image.height == rows) { "PNG 条带尺寸不匹配" }
        bitmap.image.getRGB(0, 0, width, rows, pixels, 0, width)
    } finally { bitmap.image.flush() }
}
