package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BROWSER_UNTRUSTED_NOTICE
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.domain.media.MediaOrigin
import com.promenar.infinity.domain.media.MediaPayload
import com.promenar.infinity.domain.media.WorkspaceMediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun interface BrowserScreenshotPublisher {
    suspend fun publish(sessionId: String, png: ByteArray): ToolResult

    suspend fun publish(sessionId: String, screenshot: BrowserScreenshot): ToolResult {
        val result = publish(sessionId, screenshot.png)
        return screenshot.note?.let { result.copy(content = "${result.content}\n$it") } ?: result
    }
}

/** 跨端工作区截图发布器：将截图写入会话工作区并返回标准不可信来源提示与媒体引用。 */
class DirectWorkspaceBrowserScreenshotPublisher(
    private val store: WorkspaceMediaStore,
) : BrowserScreenshotPublisher {
    override suspend fun publish(sessionId: String, png: ByteArray): ToolResult = withContext(Dispatchers.IO) {
        val ref = store.save(sessionId, MediaPayload.Bytes(png), MediaOrigin.FRAME, "image/png", "browser.png")
        ToolResult(
            id = "browser_screenshot",
            status = "success",
            content = "$BROWSER_UNTRUSTED_NOTICE\nPNG: ${ref.path}",
            media = listOf(ref),
        )
    }
}
