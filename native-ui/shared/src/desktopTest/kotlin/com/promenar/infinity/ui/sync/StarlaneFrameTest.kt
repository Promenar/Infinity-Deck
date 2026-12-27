package com.promenar.infinity.ui.sync

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.promenar.infinity.data.sync.realtime.DeviceId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

class StarlaneFrameTest {
    @Test fun sameClockStillHonorsActivityFocusAndGeometry() {
        val renderer = StarlaneRenderer()
        val id = DeviceId("a".repeat(64))
        fun render(
            activity: LinkActivity,
            focus: Float = 1f,
            width: Int = 400,
            density: Float = 1f,
        ): IntArray {
            val target = ImageBitmap(width, 220)
            val poses = constellationLayout(width.toFloat(), 220f, listOf(false, true))
            val peers = listOf(ConstellationPeer(id, "电脑", true, activity))
            CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(target), Size(width.toFloat(), 220f)) {
                renderer.draw(this, poses, peers, true, listOf(1f, focus), listOf(1f), 2f, false)
            }
            return IntArray(width * 220).also { target.readPixels(it) }
        }
        val online = render(LinkActivity.Online)
        assertTrue(online.contentEquals(render(LinkActivity.Online)))
        val sending = render(LinkActivity.Sending)
        assertFalse(online.contentEquals(sending))
        assertFalse(sending.contentEquals(render(LinkActivity.Sending, focus = .18f)))
        assertFalse(online.contentEquals(render(LinkActivity.Online, density = 2f)))
        render(LinkActivity.Online, width = 360)
        assertTrue(online.contentEquals(render(LinkActivity.Online)))
    }
}
