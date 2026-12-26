package com.promenar.infinity.ui.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StarlaneRasterTest {
    @Test fun overlappingChannelsSaturateIndependently() {
        val frame = StarlaneRaster(7, 7)
        frame.clear(0xff2407ea.toInt())
        frame.points(floatArrayOf(3.5f, 3.5f), 0xff00a9, 1f, 1.4f)
        assertEquals(0xffff07ff.toInt(), frame.pixels[24])
        frame.points(floatArrayOf(3.5f, 3.5f), 0x00fe00, 1f, 1.4f)
        assertEquals(-1, frame.pixels[24])
        frame.clear(0)
        frame.points(floatArrayOf(-.05f, -.05f, 7.01f, 7.01f), 0xffffff, .6f, 2f)
        assertEquals(0, frame.pixels[6])
        assertEquals(0, frame.pixels[42])
        assertTrue(frame.pixels[0] != 0 && frame.pixels.last() != 0)
    }

    @Test fun subpixelMovementCarriesLightAcrossTheBoundary() {
        val frame = StarlaneRaster(10, 10)
        fun sample(x: Float): Int {
            frame.clear(0)
            frame.points(floatArrayOf(x, 4.5f), 0xffffff, 1f, 1f)
            return frame.pixels[45] and 255
        }
        assertTrue(sample(4.7f) < sample(5.1f))
        assertTrue(sample(5.1f) < sample(5.5f))
    }
}
