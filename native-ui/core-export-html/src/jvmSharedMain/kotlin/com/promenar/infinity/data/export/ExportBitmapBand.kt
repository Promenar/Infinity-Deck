package com.promenar.infinity.data.export

/** 平台位图条带：Android 为 `android.graphics.Bitmap`，桌面为包装 `BufferedImage` 的轻量类。 */
expect class LegacyExportBitmap

/** 把位图条带读成 ARGB 像素并释放位图；尺寸不匹配时抛出异常。 */
expect fun readLegacyExportBand(bitmap: LegacyExportBitmap, width: Int, rows: Int, pixels: IntArray)
