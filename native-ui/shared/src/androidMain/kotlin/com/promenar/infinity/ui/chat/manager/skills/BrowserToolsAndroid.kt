package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.tailnet.WebViewTailnetProxy

actual typealias LegacyBrowserScreenshotPublisher = com.promenar.infinity.ui.browser.BrowserScreenshotPublisher

internal actual suspend fun publishBrowserToolScreenshot(publisher: LegacyBrowserScreenshotPublisher, sessionId: String, screenshot: BrowserScreenshot) =
    publisher.publish(sessionId, screenshot)

internal actual fun browserTailnetProxyStatus() =
    WebViewTailnetProxy.installed?.let { it.active to it.supported }
