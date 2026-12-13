package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.model.ToolResult

actual interface LegacyBrowserScreenshotPublisher {
    suspend fun publish(sessionId: String, screenshot: BrowserScreenshot): ToolResult
}

internal actual suspend fun publishBrowserToolScreenshot(publisher: LegacyBrowserScreenshotPublisher, sessionId: String, screenshot: BrowserScreenshot) =
    publisher.publish(sessionId, screenshot)

internal actual fun browserTailnetProxyStatus(): Pair<Boolean, Boolean>? = null
