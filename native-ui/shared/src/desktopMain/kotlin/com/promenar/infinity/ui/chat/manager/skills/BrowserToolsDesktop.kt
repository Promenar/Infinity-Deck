package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.browser.BROWSER_UNTRUSTED_NOTICE
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.generation.MediaViewRequest
import com.promenar.infinity.data.generation.MediaViewTarget
import com.promenar.infinity.data.generation.WorkspaceMediaViewer
import com.promenar.infinity.data.model.ToolResult
import com.promenar.infinity.domain.media.MediaOrigin
import com.promenar.infinity.domain.media.MediaPayload
import com.promenar.infinity.domain.media.WorkspaceMediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual interface LegacyBrowserScreenshotPublisher {
    suspend fun publish(sessionId: String, screenshot: BrowserScreenshot): ToolResult
}

/** 桌面端工作区截图发布器：将 PNG 写入会话工作区，并经 `view_media` 链路向当前模型注入视觉内容。 */
class DesktopWorkspaceBrowserScreenshotPublisher(
    private val store: WorkspaceMediaStore,
    private val viewer: WorkspaceMediaViewer,
    private val target: suspend (String) -> MediaViewTarget,
) : LegacyBrowserScreenshotPublisher {
    override suspend fun publish(sessionId: String, screenshot: BrowserScreenshot): ToolResult =
        withContext(Dispatchers.IO) {
            val ref = store.save(
                sessionId = sessionId,
                payload = MediaPayload.Bytes(screenshot.png),
                origin = MediaOrigin.FRAME,
                mimeTypeHint = "image/png",
                suggestedName = "browser.png",
            )
            val viewed = viewer.view(sessionId, MediaViewRequest(listOf(ref.path)), target(sessionId))
            val baseContent = "$BROWSER_UNTRUSTED_NOTICE\nPNG: ${ref.path}\n${viewed.content}"
            val fullContent = screenshot.note?.let { "$baseContent\n$it" } ?: baseContent
            viewed.copy(
                id = "browser_screenshot",
                status = if (viewed.status == "success" && viewed.viewedMedia.isNullOrEmpty()) "error" else viewed.status,
                media = listOf(ref),
                content = fullContent,
            )
        }
}

internal actual suspend fun publishBrowserToolScreenshot(publisher: LegacyBrowserScreenshotPublisher, sessionId: String, screenshot: BrowserScreenshot) =
    publisher.publish(sessionId, screenshot)

internal actual fun browserTailnetProxyStatus(): Pair<Boolean, Boolean>? = null
