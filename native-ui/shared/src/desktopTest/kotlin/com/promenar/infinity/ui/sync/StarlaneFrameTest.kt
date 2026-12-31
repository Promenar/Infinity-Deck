package com.promenar.infinity.ui.sync

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.promenar.infinity.data.sync.realtime.DeviceId
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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

    @Test fun offscreenDoubleBufferingAlternatesSlotsAndMatchesSyncDraw() {
        val asyncRenderer = StarlaneRenderer()
        val syncRenderer = StarlaneRenderer()
        val id = DeviceId("b".repeat(64))
        val poses = constellationLayout(400f, 220f, listOf(false, true))
        val peers = listOf(ConstellationPeer(id, "MacBook", true, LinkActivity.Sending))

        val spec1 = StarlaneFrameSpec(400f, 220f, 1f, poses, peers, true, listOf(1f, 1f), listOf(1f), 1.0f, true)
        val spec2 = spec1.copy(time = 1.033f)

        val frame1 = asyncRenderer.renderOffscreen(spec1)
        assertNotNull(frame1)
        assertEquals(1, asyncRenderer.nextWriteSlot)

        // 连续帧写入独立槽位并返回独立 ImageBitmap，避免主线程读取前缓冲与后台写入后缓冲发生竞争。
        val frame2 = asyncRenderer.renderOffscreen(spec2)
        assertNotNull(frame2)
        assertEquals(0, asyncRenderer.nextWriteSlot)
        assertNotSame(frame1, frame2)

        // 同参数再次调用直接命中缓存，不翻转双缓冲槽位。
        val cached = asyncRenderer.renderOffscreen(spec2)
        assertSame(frame2, cached)
        assertEquals(0, asyncRenderer.nextWriteSlot)

        // 离屏光栅像素与同步 draw() 路径逐像素完全一致。
        val syncTarget = ImageBitmap(400, 220)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(syncTarget), Size(400f, 220f)) {
            syncRenderer.draw(this, poses, peers, true, listOf(1f, 1f), listOf(1f), 1.0f, true)
        }
        val expectedPixels = IntArray(400 * 220).also { syncTarget.readPixels(it) }
        val offscreenPixels = IntArray(400 * 220).also { frame1!!.readPixels(it) }
        assertArrayEquals(expectedPixels, offscreenPixels)
    }
}
