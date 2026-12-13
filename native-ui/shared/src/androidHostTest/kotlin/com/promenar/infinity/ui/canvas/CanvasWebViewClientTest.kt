package com.promenar.infinity.ui.canvas

import android.webkit.WebView
import androidx.lifecycle.Lifecycle
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.renderer.RichContentPalette
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CanvasWebViewClientTest {

    private val darkPalette = RichContentPalette(
        background = "#131315",
        foreground = "#E4E1E6",
        surface = "#1F1F23",
        outline = "#918F9A",
        primary = "#C3C0FF",
        error = "#FFB4AB",
        codeBackground = "#1B1B1F",
        codeForeground = "#A8D5A2",
        isDark = true,
    )

    @Before
    fun setUp() {
        clearCanvasDocumentCacheForTesting()
    }

    @After
    fun tearDown() {
        clearCanvasDocumentCacheForTesting()
    }

    @Test
    fun `视觉首帧就绪回调等待postVisualState完成且对同一URL去重并忽略过期文档`() = runTest {
        val pendingVisualCallbacks = mutableListOf<Pair<Long, () -> Unit>>()
        val readyUrls = mutableListOf<String>()
        val startedUrls = mutableListOf<String>()
        val pageFinishedUrls = mutableListOf<String?>()
        val view = mockk<WebView>(relaxed = true)
        every { view.loadUrl(any()) } returns Unit

        val client = CanvasWebViewClient(
            onInsertText = {},
            onScreenLink = {},
            postVisualState = { _, requestId, onComplete ->
                pendingVisualCallbacks += requestId to onComplete
            },
        )
        client.onDocumentLoadStarted = { startedUrls += it }
        client.onVisualReadyListener = { readyUrls += it }
        client.onPageFinishedListener = { _, url -> pageFinishedUrls += url }

        val preparedV1 = prepareCanvasDocument("<h1>v1</h1>", darkPalette, bridgeEnabled = false)
        val urlV1 = client.loadPrepared(view, preparedV1)

        // 相同文档再次调用 loadPrepared 不应重复导航或触发重新加载。
        assertThat(client.loadPrepared(view, preparedV1)).isEqualTo(urlV1)
        assertThat(startedUrls).containsExactly(urlV1)
        verify(exactly = 1) { view.loadUrl(urlV1) }

        // 非当前主文档 URL 的 onPageFinished 不应触发视觉就绪。
        client.onPageFinished(view, "https://stale.invalid/index.html")
        assertThat(pendingVisualCallbacks).isEmpty()
        assertThat(readyUrls).isEmpty()

        // 当前主文档加载完成，应挂起视觉状态回调；完成前幕布保持遮挡，完成后触发一次就绪。
        client.onPageFinished(view, urlV1)
        assertThat(pageFinishedUrls).containsExactly("https://stale.invalid/index.html", urlV1).inOrder()
        assertThat(pendingVisualCallbacks).hasSize(1)
        assertThat(readyUrls).isEmpty()

        pendingVisualCallbacks.removeFirst().second.invoke()
        assertThat(readyUrls).containsExactly(urlV1)

        // 同一 URL 再次收到 onPageFinished 不应重复触发就绪回调。
        client.onPageFinished(view, urlV1)
        assertThat(pendingVisualCallbacks).isEmpty()
        assertThat(readyUrls).containsExactly(urlV1)

        // 切换至 v2 文档：旧 v1 迟到回调不可误触发，仅 v2 视觉回调生效。
        val preparedV2 = prepareCanvasDocument("<h1>v2</h1>", darkPalette, bridgeEnabled = false)
        val urlV2 = client.loadPrepared(view, preparedV2)
        assertThat(urlV2).isNotEqualTo(urlV1)
        assertThat(startedUrls).containsExactly(urlV1, urlV2).inOrder()

        client.onPageFinished(view, urlV2)
        assertThat(pendingVisualCallbacks).hasSize(1)
        pendingVisualCallbacks.removeFirst().second.invoke()
        assertThat(readyUrls).containsExactly(urlV1, urlV2).inOrder()
    }

    @Test
    fun `dispose或resetForBlank后异步迟到的视觉回调与onPageFinished均被安全抑制`() = runTest {
        val pendingVisualCallbacks = mutableListOf<() -> Unit>()
        val readyUrls = mutableListOf<String>()
        val pageFinishedUrls = mutableListOf<String?>()
        val view = mockk<WebView>(relaxed = true)

        val client = CanvasWebViewClient(
            onInsertText = {},
            onScreenLink = {},
            postVisualState = { _, _, onComplete -> pendingVisualCallbacks += onComplete },
        )
        client.onVisualReadyListener = { readyUrls += it }
        client.onPageFinishedListener = { _, url -> pageFinishedUrls += url }

        val prepared = prepareCanvasDocument("<p>hello</p>", darkPalette, bridgeEnabled = false)
        val url = client.loadPrepared(view, prepared)
        client.onPageFinished(view, url)
        assertThat(pendingVisualCallbacks).hasSize(1)

        // 销毁后即便 Chromium 迟到执行回调也不应通知上层。
        client.dispose()
        assertThat(client.currentUrl).isNull()
        pendingVisualCallbacks.removeFirst().invoke()
        client.onPageFinished(view, url)

        assertThat(readyUrls).isEmpty()
        assertThat(pageFinishedUrls).containsExactly(url)

        // resetForBlank 应清空当前文档引用和监听器。
        val reusableClient = CanvasWebViewClient(
            onInsertText = {},
            onScreenLink = {},
            postVisualState = { _, _, onComplete -> onComplete() },
        )
        reusableClient.onVisualReadyListener = { readyUrls += it }
        reusableClient.loadPrepared(view, prepared)
        assertThat(reusableClient.currentUrl).isNotNull()
        reusableClient.resetForBlank()
        assertThat(reusableClient.currentUrl).isNull()
        assertThat(reusableClient.onVisualReadyListener).isNull()
        assertThat(reusableClient.onPageFinishedListener).isNull()
        assertThat(reusableClient.onDocumentLoadStarted).isNull()
    }

    @Test
    fun `postVisualStateCallback异常时安全降级直接揭幕避免幕布卡死`() = runTest {
        val readyUrls = mutableListOf<String>()
        val view = mockk<WebView>(relaxed = true)
        val client = CanvasWebViewClient(
            onInsertText = {},
            onScreenLink = {},
            postVisualState = { _, _, _ -> throw UnsupportedOperationException("unavailable") },
        )
        client.onVisualReadyListener = { readyUrls += it }

        val prepared = prepareCanvasDocument("<p>fallback</p>", darkPalette, bridgeEnabled = false)
        val url = client.loadPrepared(view, prepared)
        client.onPageFinished(view, url)

        assertThat(readyUrls).containsExactly(url)
    }

    @Test
    fun `生命周期分发仅在退后台时暂停且在恢复前台时恢复`() {
        var pauses = 0
        var resumes = 0
        val onPause: () -> Unit = { pauses++ }
        val onResume: () -> Unit = { resumes++ }

        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_CREATE, onPause, onResume)
        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_START, onPause, onResume)
        assertThat(pauses).isEqualTo(0)
        assertThat(resumes).isEqualTo(0)

        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_RESUME, onPause, onResume)
        assertThat(resumes).isEqualTo(1)
        assertThat(pauses).isEqualTo(0)

        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_PAUSE, onPause, onResume)
        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_STOP, onPause, onResume)
        assertThat(pauses).isEqualTo(2)
        assertThat(resumes).isEqualTo(1)

        dispatchCanvasWebViewLifecycleEvent(Lifecycle.Event.ON_DESTROY, onPause, onResume)
        assertThat(pauses).isEqualTo(2)
        assertThat(resumes).isEqualTo(1)
    }
}
