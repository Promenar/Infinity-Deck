package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BrowserActionException

internal const val BROWSER_SCREENSHOT_MAX_DIMENSION = 2048

internal data class BrowserScreenshotSize(val width: Int, val height: Int, val scale: Float)

internal fun screenshotSize(width: Int, height: Int): BrowserScreenshotSize {
    if (width <= 0 || height <= 0) throw BrowserActionException("SCREENSHOT_FAILED", "页面可见区域尺寸为空。")
    val scale = minOf(1f, BROWSER_SCREENSHOT_MAX_DIMENSION.toFloat() / maxOf(width, height))
    return BrowserScreenshotSize(
        width = (width * scale).toInt().coerceIn(1, BROWSER_SCREENSHOT_MAX_DIMENSION),
        height = (height * scale).toInt().coerceIn(1, BROWSER_SCREENSHOT_MAX_DIMENSION),
        scale = scale,
    )
}

internal fun staleBrowserScreenshot() =
    BrowserActionException("SCREENSHOT_STALE", "浏览器页签或可见区域已变化，请重试截图。")
