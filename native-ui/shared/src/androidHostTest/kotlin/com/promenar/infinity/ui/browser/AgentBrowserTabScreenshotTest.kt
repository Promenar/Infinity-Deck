package com.promenar.infinity.ui.browser

import android.app.Activity
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Binder
import android.view.PixelCopy
import android.view.View
import android.view.Window
import android.view.WindowManager
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserScreenshotMode
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import java.io.OutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@OptIn(ExperimentalCoroutinesApi::class)
class AgentBrowserTabScreenshotTest {
    @Test fun `全局可见矩形换算后与 WebView 和窗口分别求交`() {
        val rect = clipBrowserScreenshot(intArrayOf(36, 50), 400, 260, Rect(0, 10, 400, 260),
            intArrayOf(16, 30), Rect(0, 0, 210, 130))
        assertThat(rect).isEqualTo(Rect(36, 50, 210, 130))
        assertThat(clipBrowserScreenshot(intArrayOf(230, 50), 20, 20, Rect(230, 50, 250, 70),
            intArrayOf(0, 0), Rect(0, 0, 210, 130))).isNull()
    }

    @Test fun `位图等比缩放且任一边最多 2048 像素`() {
        assertThat(screenshotSize(4096, 1500)).isEqualTo(BrowserScreenshotSize(2048, 750, 0.5f))
        assertThat(screenshotSize(1, 4096)).isEqualTo(BrowserScreenshotSize(1, 2048, 0.5f))
        assertThat(screenshotSize(200, 600)).isEqualTo(BrowserScreenshotSize(200, 600, 1f))
    }

    @Test fun `宿主上下文可以解包且包装器环路安全退出`() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val first = MutableContextWrapper(activity)
        val second = MutableContextWrapper(first)
        assertThat(browserActivity(second)).isSameInstanceAs(activity)
        first.baseContext = second
        assertThat(browserActivity(second)).isNull()
    }

    @Test fun `窗口来源要求标签可见且与前景 Activity 共用根和令牌`() {
        val token = Binder()
        val decor = mockk<View> {
            every { isAttachedToWindow } returns true
            every { windowToken } returns token
            every { width } returns 500
            every { height } returns 400
            every { getLocationInWindow(any()) } answers { Unit }
            every { alpha } returns 1f
            every { matrix } returns android.graphics.Matrix()
            every { parent } returns null
        }
        val activityWindow = mockk<Window> {
            every { peekDecorView() } returns decor
            every { attributes } returns WindowManager.LayoutParams()
        }
        val host = mockk<Activity> {
            every { window } returns activityWindow
            every { isFinishing } returns false
            every { isDestroyed } returns false
        }
        val view = mockk<View> {
            every { isAttachedToWindow } returns true
            every { isShown } returns true
            every { hasWindowFocus() } returns true
            every { isHardwareAccelerated } returns true
            every { windowVisibility } returns View.VISIBLE
            every { windowToken } returns token
            every { rootView } returns decor
            every { alpha } returns 1f
            every { matrix } returns android.graphics.Matrix()
            every { parent } returns null
            every { width } returns 120
            every { height } returns 70
            every { getLocationInWindow(any()) } answers {
                firstArg<IntArray>().apply { this[0] = 20; this[1] = 10 }
                Unit
            }
            every { getGlobalVisibleRect(any()) } answers { firstArg<Rect>().set(20, 10, 110, 80); true }
        }
        assertThat(browserWindowCaptureSource(view, host, 3)?.rect).isEqualTo(Rect(20, 10, 110, 80))
        val viewport = BrowserComposeViewport()
        assertThat(browserWindowCaptureSource(view, host, 3, viewport)).isNull()
        viewport.update(Rect(20, 15, 80, 70))
        val clipped = browserWindowCaptureSource(view, host, 3, viewport)
        assertThat(clipped?.rect).isEqualTo(Rect(20, 15, 80, 70))
        viewport.update(null)
        viewport.update(Rect(20, 15, 80, 70))
        assertThat(browserWindowCaptureSource(view, host, 3, viewport)).isNotEqualTo(clipped)
        every { view.windowToken } returns Binder()
        assertThat(browserWindowCaptureSource(view, host, 3)).isNull()
        every { view.windowToken } returns token
        every { view.isShown } returns false
        assertThat(browserWindowCaptureSource(view, host, 3)).isNull()
        every { view.isShown } returns true
        every { host.isDestroyed } returns true
        assertThat(browserWindowCaptureSource(view, host, 3)).isNull()
    }

    @Test fun `离屏只绘制授权视图且无需等待窗口帧`() = runTest {
        val (view, _) = fixture()
        val driver = RecordingCapture()
        var draws = 0
        val ownView = object : View(view.context) {
            override fun draw(canvas: android.graphics.Canvas) { draws++ }
        }.apply { layout(0, 0, 90, 120) }
        val result = BrowserScreenshotCapture(driver).capture(ownView, { null }, {})
        assertThat(result.mode).isEqualTo(BrowserScreenshotMode.SOFTWARE)
        assertThat(result.note).contains("WebGL 与硬件加速视频画面可能缺失")
        assertThat(draws).isEqualTo(1)
        assertThat(driver.frames).isEqualTo(0)
        assertThat(driver.copies).isEmpty()
    }

    @Test fun `在屏先等帧再复制按裁剪范围分配的位图且无画面只重试一次`() = runTest {
        val (view, source) = fixture()
        val driver = RecordingCapture().apply {
            reply = { count, done -> done(if (count == 1) PixelCopy.ERROR_SOURCE_NO_DATA else PixelCopy.SUCCESS) }
        }
        val result = BrowserScreenshotCapture(driver).capture(view, { source }, {})
        assertThat(result.mode).isEqualTo(BrowserScreenshotMode.WINDOW)
        assertThat(result.png).isNotEmpty()
        assertThat(driver.events).containsExactly("帧", "复制", "帧", "复制").inOrder()
        assertThat(driver.sizes).containsExactly(2048 to 750, 2048 to 750)
        assertThat(driver.copies.all(Bitmap::isRecycled)).isTrue()

        driver.reply = { _, done -> done(PixelCopy.ERROR_SOURCE_NO_DATA) }
        val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { source }, {}) }.exceptionOrNull()
        assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_FAILED")
        assertThat(driver.copies).hasSize(4)
        assertThat(driver.copies.all(Bitmap::isRecycled)).isTrue()
    }

    @Test fun `等帧期间宿主代次变化不发起窗口复制`() = runTest {
        val (view, source) = fixture()
        var current = source
        val driver = RecordingCapture().apply { onFrame = { current = source.copy(generation = 2) } }
        val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { current }, {}) }.exceptionOrNull()
        assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_STALE")
        assertThat(driver.copies).isEmpty()
    }

    @Test fun `横幅滑入时只复制连续一帧稳定后的矩形`() = runTest {
        val (view, source) = fixture()
        val moving = source.copy(rect = Rect(12, 48, 4108, 1520), layoutGeneration = 1)
        val stable = moving.copy(rect = Rect(12, 84, 4108, 1520), layoutGeneration = 2)
        var current = source
        val driver = RecordingCapture().apply {
            onFrame = {
                current = when (frames) {
                    1 -> moving
                    2 -> stable
                    else -> current
                }
            }
        }

        val result = BrowserScreenshotCapture(driver).capture(view, { current }, {})

        assertThat(result.mode).isEqualTo(BrowserScreenshotMode.WINDOW)
        assertThat(driver.events).containsExactly("帧", "帧", "帧", "复制").inOrder()
        assertThat(driver.copySources).containsExactly(stable)
        assertThat(driver.copies.single().isRecycled).isTrue()
    }

    @Test fun `复制期间矩形变化时先回收旧帧再等布局稳定`() = runTest {
        val (view, source) = fixture()
        val moving = source.copy(rect = Rect(12, 48, 4108, 1520), layoutGeneration = 1)
        val stable = moving.copy(layoutGeneration = 2)
        var current = source
        val driver = RecordingCapture().apply {
            onFrame = {
                if (frames == 2) {
                    assertThat(copies.single().isRecycled).isTrue()
                    current = stable
                }
            }
            reply = { count, done ->
                if (count == 1) current = moving
                done(PixelCopy.SUCCESS)
            }
        }

        val result = BrowserScreenshotCapture(driver).capture(view, { current }, {})

        assertThat(result.mode).isEqualTo(BrowserScreenshotMode.WINDOW)
        assertThat(driver.events).containsExactly("帧", "复制", "帧", "帧", "复制").inOrder()
        assertThat(driver.copySources).containsExactly(source, stable).inOrder()
        assertThat(driver.copies.all(Bitmap::isRecycled)).isTrue()
    }

    @Test fun `布局重试与首次无画面重试共用预算且无画面最多重试一次`() = runTest {
        val (view, source) = fixture()
        var current = source
        val driver = RecordingCapture().apply {
            reply = { count, done ->
                if (count == 2) {
                    current = source.copy(layoutGeneration = 1)
                    done(PixelCopy.SUCCESS)
                } else {
                    done(PixelCopy.ERROR_SOURCE_NO_DATA)
                }
            }
        }

        val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { current }, {}) }.exceptionOrNull()

        assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_FAILED")
        assertThat(failure.message).contains("尚无可复制画面")
        assertThat(driver.events).containsExactly("帧", "复制", "帧", "复制", "帧", "复制").inOrder()
        assertThat(driver.copies.all(Bitmap::isRecycled)).isTrue()
    }

    @Test fun `持续布局变化到总时限仍未稳定时超时且回收旧帧`() = runTest {
        val (view, source) = fixture()
        var current = source
        val driver = RecordingCapture().apply {
            onFrame = {
                delay(400)
                if (frames > 1) current = current.copy(layoutGeneration = current.layoutGeneration + 1)
            }
            reply = { _, done ->
                current = current.copy(layoutGeneration = 1)
                done(PixelCopy.SUCCESS)
            }
        }

        val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { current }, {}) }.exceptionOrNull()

        assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_FAILED")
        assertThat(failure.message).contains("超时")
        assertThat(testScheduler.currentTime).isEqualTo(2_000L)
        assertThat(driver.copies.single().isRecycled).isTrue()
    }

    @Test fun `编码期间横幅收起时保留已稳定复制的画面`() = runTest {
        val (view, source) = fixture()
        var current = source
        val driver = RecordingCapture()
        val png = byteArrayOf(1, 2, 3)
        withEncoding({
            current = source.copy(rect = Rect(12, 0, 4108, 1520), layoutGeneration = 1)
            it.write(png)
        }) {
            val result = BrowserScreenshotCapture(driver).capture(view, { current }, {})
            assertThat(result.mode).isEqualTo(BrowserScreenshotMode.WINDOW)
            assertThat(result.png).isEqualTo(png)
        }
        assertThat(driver.copySources).containsExactly(source)
    }

    @Test fun `编码期间收起或换宿主时丢弃画面且回收位图`() = runTest {
        val (view, source) = fixture()
        for (lost in listOf(null, source.copy(generation = 2))) {
            var current: BrowserWindowCaptureSource? = source
            val driver = RecordingCapture()
            withEncoding({ current = lost }) {
                val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { current }, {}) }.exceptionOrNull()
                assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_STALE")
            }
            assertThat(driver.copySources).containsExactly(source)
        }
    }

    @Test fun `编码期间切页导致当前页检查失败时立即丢弃画面`() = runTest {
        val (view, source) = fixture()
        var switched = false
        val driver = RecordingCapture()
        withEncoding({ switched = true }) {
            val failure = runCatching {
                BrowserScreenshotCapture(driver).capture(view, { source }) {
                    if (switched) throw BrowserActionException("NO_PAGE", "页签已切换")
                }
            }.exceptionOrNull()
            assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_STALE")
        }
        assertThat(driver.copySources).containsExactly(source)
    }

    @Test fun `窗口复制期间收起页签丢弃结果并释放位图`() = runTest {
        val (view, source) = fixture()
        var current: BrowserWindowCaptureSource? = source
        val driver = RecordingCapture().apply { reply = { _, done -> current = null; done(PixelCopy.SUCCESS) } }
        val failure = runCatching { BrowserScreenshotCapture(driver).capture(view, { current }, {}) }.exceptionOrNull()
        assertThat((failure as BrowserActionException).code).isEqualTo("SCREENSHOT_STALE")
        assertThat(driver.copies.single().isRecycled).isTrue()
    }

    @Test fun `等帧与重试使用同一总时限并由迟到回调释放位图`() = runTest {
        val (view, source) = fixture()
        var late: ((Int) -> Unit)? = null
        val driver = RecordingCapture().apply {
            onFrame = { delay(800) }
            reply = { count, done -> if (count == 1) done(PixelCopy.ERROR_SOURCE_NO_DATA) else late = done }
        }
        val result = async {
            runCatching { BrowserScreenshotCapture(driver, 2_000).capture(view, { source }, {}) }
        }
        advanceUntilIdle()
        assertThat(testScheduler.currentTime).isEqualTo(2_000L)
        assertThat((result.await().exceptionOrNull() as BrowserActionException).message).contains("超时")
        assertThat(driver.copies[0].isRecycled).isTrue()
        assertThat(driver.copies[1].isRecycled).isFalse()
        checkNotNull(late)(PixelCopy.SUCCESS)
        assertThat(driver.copies[1].isRecycled).isTrue()
    }

    private fun fixture(): Pair<View, BrowserWindowCaptureSource> {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val view = View(activity)
        return view to BrowserWindowCaptureSource(activity.window, view, Binder(), 1, Rect(12, 20, 4108, 1520))
    }

    private suspend fun withEncoding(onEncode: (OutputStream) -> Unit, block: suspend () -> Unit) {
        val bitmap = mockk<Bitmap>(relaxUnitFun = true) {
            every { width } returns 2048
            every { height } returns 750
            every { compress(Bitmap.CompressFormat.PNG, 100, any()) } answers {
                onEncode(thirdArg())
                true
            }
        }
        mockkStatic(Bitmap::class)
        try {
            every { Bitmap.createBitmap(any<Int>(), any<Int>(), Bitmap.Config.ARGB_8888) } returns bitmap
            block()
        } finally {
            unmockkStatic(Bitmap::class)
        }
        verify(exactly = 1) { bitmap.recycle() }
    }

    private class RecordingCapture : BrowserWindowCapture {
        var frames = 0
        val events = mutableListOf<String>()
        val copies = mutableListOf<Bitmap>()
        val copySources = mutableListOf<BrowserWindowCaptureSource>()
        val sizes = mutableListOf<Pair<Int, Int>>()
        var onFrame: suspend () -> Unit = {}
        var reply: (Int, (Int) -> Unit) -> Unit = { _, done -> done(PixelCopy.SUCCESS) }

        override suspend fun awaitFrame(source: BrowserWindowCaptureSource) {
            frames++
            events += "帧"
            onFrame()
        }

        override fun request(source: BrowserWindowCaptureSource, bitmap: Bitmap, onResult: (Int) -> Unit) {
            events += "复制"
            copies += bitmap
            copySources += source
            sizes += bitmap.width to bitmap.height
            reply(copies.size, onResult)
        }
    }
}
