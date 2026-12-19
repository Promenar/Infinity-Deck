package com.promenar.infinity.data.generation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.UserAttachmentModelContent
import com.promenar.infinity.data.model.WorkspaceDocumentReference
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import org.junit.Test

class HistoricalImageWindowTest {
    private val pictures = (1..5).map { "data:image/png;base64,image$it" }
    private val first = Message("first", MessageRole.USER, "第一轮", userImages = pictures.take(2),
        userImageReferences = listOf(WorkspaceDocumentReference("/session/attachments/first.png", 0, 0,
            sourceSessionId = "s", isPrivate = true, linuxNamespace = false),
            WorkspaceDocumentReference("/session/attachments/private.png", 0, 0,
                sourceSessionId = "wrong", isPrivate = true, linuxNamespace = false)))
    private val second = Message("second", MessageRole.USER, "第二轮", userImages = pictures.subList(2, 4))
    private val current = Message("current", MessageRole.USER, "第三轮", userImages = pictures.takeLast(1))

    private fun prompt(session: Session): PromptRequest = PromptRequest(
        messages = listOf(first, second, current).map { message ->
            val attachment = UserAttachmentModelContent.format(message, session, message == current, retainHistoricalImages = true)
            ProtocolMessage("user", attachment.content, imageUrls = attachment.imageUrls)
        }, model = "test",
    )

    @Test fun `历史图片跨轮按原下标逐张淘汰且文本与原消息保留`() {
        val session = Session("s", "agent", options = SessionOptions(toolsEnabled = false), messages = listOf(first, second, current))
        val full = prompt(session)
        val budget = 3L * ApproximateTokenEstimator.IMAGE_TOKENS + 512
        val fitted = HistoricalImageWindow.trim(session, full, budget, "local::test")
        assertThat(fitted.messages.flatMap { it.imageUrls.orEmpty() }.map { it.url })
            .containsExactlyElementsIn(pictures.drop(2)).inOrder()
        assertThat(fitted.messages.first().content).contains("第一轮")
        assertThat(fitted.messages.first().content).contains("历史图片 1")
        assertThat(fitted.messages.first().content).contains("历史图片 2")
        assertThat(fitted.messages.first().content).doesNotContain("view_media")
        assertThat(fitted.messages.last()).isEqualTo(full.messages.last())
        assertThat(session.messages.flatMap { it.userImages.orEmpty() }).containsExactlyElementsIn(pictures).inOrder()
        assertThat(full.messages.flatMap { it.imageUrls.orEmpty() }.map { it.url }).containsExactlyElementsIn(pictures).inOrder()
    }

    @Test fun `工具模式保留有效工作区引用且失效路径不进入请求`() {
        val session = Session("s", "agent", options = SessionOptions(toolsEnabled = true))
        val full = prompt(session)
        val fitted = HistoricalImageWindow.trim(session, full, 3L * ApproximateTokenEstimator.IMAGE_TOKENS + 512, "local::test")
        assertThat(fitted.messages.first().content).contains("[INFINITY_WORKSPACE_IMAGE index=\"1\" path=\"/session/attachments/first.png\"]")
        assertThat(fitted.messages.first().content).contains("view_media")
        assertThat(fitted.messages.first().content).contains("历史图片 2")
        assertThat(fitted.messages.first().content).doesNotContain("private.png")
        val minimum = HistoricalImageWindow.trim(session, full, 0, "local::test")
        assertThat(minimum.messages.flatMap { it.imageUrls.orEmpty() }.map { it.url }).containsExactly(pictures.last())
    }
}
