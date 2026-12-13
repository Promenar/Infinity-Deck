package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserScreenshotMode
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.ui.renderer.DesktopWkEmbeddedClient
import com.promenar.infinity.ui.renderer.scaleSkiaPngMaxDimension
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 桌面端 WebKit 截图捕获器：优先从已挂载的内嵌 WKWebView 抓帧，离屏时从离屏 WKWebView 抓帧，并统一限幅至 2048px。 */
internal class DesktopBrowserScreenshotCapture {
    suspend fun capture(
        embedded: DesktopWkEmbeddedClient?,
        offscreen: WkOffscreenClient?,
        widthPt: Double,
        heightPt: Double,
        attachedVisible: Boolean,
        requireCurrent: () -> Unit,
    ): BrowserScreenshot {
        fun verifyCurrent() {
            try {
                requireCurrent()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                throw staleBrowserScreenshot().apply { initCause(failure) }
            }
        }

        verifyCurrent()
        val safeW = widthPt.coerceIn(1.0, 4096.0)
        val safeH = heightPt.coerceIn(1.0, 4096.0)
        val rawPng = try {
            when {
                embedded != null -> embedded.snapshot(0.0, 0.0, safeW, safeH).png
                offscreen != null -> offscreen.snapshot(0.0, 0.0, safeW, safeH).png
                else -> throw BrowserActionException("NO_PAGE", "当前标签尚未初始化浏览器视图。")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: BrowserActionException) {
            throw failure
        } catch (failure: Throwable) {
            throw BrowserActionException("SCREENSHOT_FAILED", "桌面浏览器截图失败：${failure.message.orEmpty()}")
        }
        val scaledPng = withContext(Dispatchers.IO) {
            scaleSkiaPngMaxDimension(rawPng, BROWSER_SCREENSHOT_MAX_DIMENSION)
        }
        verifyCurrent()
        val mode = if (embedded != null && attachedVisible) BrowserScreenshotMode.WINDOW else BrowserScreenshotMode.SOFTWARE
        return BrowserScreenshot(scaledPng, mode)
    }
}
