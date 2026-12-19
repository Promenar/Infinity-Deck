package com.promenar.infinity.data.local.inference

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocalMultimodalImageCodecAndroidTest {
    private fun encoded(width: Int, height: Int, format: Bitmap.CompressFormat): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().also { check(bitmap.compress(format, 90, it)) }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `小PNG透传且WebP与超限图转换为兼容图像`() {
        val small = encoded(10, 20, Bitmap.CompressFormat.PNG)
        assertArrayEquals(small, LocalMultimodalImageCodec.normalizeForMtmd(small, "image/png", 40))
        for (format in listOf(Bitmap.CompressFormat.PNG, Bitmap.CompressFormat.WEBP_LOSSLESS)) {
            val source = encoded(160, 80, format)
            val result = requireNotNull(LocalMultimodalImageCodec.normalizeForMtmd(source, "image", 40))
            assertTrue(isMtmdJpegOrPng(result))
            val decoded = requireNotNull(BitmapFactory.decodeByteArray(result, 0, result.size))
            try {
                assertEquals(40, decoded.width)
                assertEquals(20, decoded.height)
            } finally {
                decoded.recycle()
            }
        }
        assertNull(LocalMultimodalImageCodec.normalizeForMtmd(byteArrayOf(1, 2), "image/png"))
    }
}
