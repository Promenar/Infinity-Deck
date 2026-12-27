package com.promenar.infinity.ui.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

class StarlaneStampTest {
    @Test fun matchesReferenceAtEdgesAndAcrossTintChanges() {
        val w = 28
        val h = 24
        val result = StarlaneRaster(w, h)
        val expected = IntArray(w * h) { 0xff0e5687.toInt() }
        result.clear(expected[0])
        val samples = FloatArray(128) {
            val bin = it / 2
            if (it % 2 == 0) (bin % 4 * 6 + 3 + (bin % 8) / 8f) else (bin / 8 * 3 + (bin / 8) / 8f)
        }
        for (d in listOf(.88f, 2.125f, 6f, 13.25f)) {
            for ((color, alpha) in listOf(0x256eee to .012f, 0x256eee to .012f, 0xeb1199 to .38f, 0xaf0380 to .003f)) {
                result.points(samples, color, alpha, d)
                val radius = (d * 32).roundToInt() / 64f
                for (j in samples.indices step 2) {
                    val x0 = (floor(samples[j] * 8) + .5f) / 8
                    val y0 = (floor(samples[j + 1] * 8) + .5f) / 8
                    for (i in expected.indices) {
                        val x = i % w + .5f - x0
                        val y = i / w + .5f - y0
                        val a = ((radius + .5f - sqrt(x * x + y * y)) * 255).roundToInt().coerceIn(0, 255)
                        var rgb = expected[i] and -0x1000000
                        for (shift in 0..16 step 8) {
                            val add = (((color ushr shift) and 255) * (alpha / 255) * a + .5f).toInt()
                            rgb = rgb or (((expected[i] ushr shift and 255) + add).coerceAtMost(255) shl shift)
                        }
                        expected[i] = rgb
                    }
                }
                assertArrayEquals(expected, result.pixels)
            }
        }
    }

    @Test fun transparentSamplesDoNotRetainBrushes() {
        val frame = StarlaneRaster(24, 24)
        repeat(70) { frame.points(floatArrayOf(10f, 10f), 0, .003f, it / 4f + 3f) }
        assertEquals(0, frame.cachedBrushCount)
        repeat(70) { frame.points(floatArrayOf(10f, 10f), 0xabcdef, .9f, it / 4f + 3f) }
        check(frame.cachedBrushCount <= 64)
    }
}
