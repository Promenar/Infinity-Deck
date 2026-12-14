package com.promenar.infinity.data.generation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionOptions
import com.promenar.infinity.data.model.UserAttachmentModelContent
import com.promenar.infinity.data.model.WorkspaceDocumentReference
import com.promenar.infinity.data.remote.protocol.ImageInput
import com.promenar.infinity.data.remote.protocol.PromptRequest
import org.junit.Test

class PureChatAttachmentRetentionTest {
    private val session = Session("s1", "agent", options = SessionOptions(toolsEnabled = false))
    private val reference = WorkspaceDocumentReference(
        "/session/attachments/reference.txt", 1, 5,
        sourceSessionId = session.id, isPrivate = true, linuxNamespace = false,
    )
    private val document = MessageDocumentAttachment(
        "doc", "reference.txt", "text/plain", "历史参考正文", 18, "text-hash", 5,
        workspaceReference = reference, inlineInCurrentTurn = false,
    )

    @Test fun `纯会话的当轮和历史都保留图片及正文且忽略已失效的引用`() {
        val url = "data:image/png;base64,AA=="
        val foreign = reference.copy(sourceSessionId = "another-session")
        for (binding in listOf(reference, foreign)) {
            val message = Message(
                "user", MessageRole.USER, "输入",
                userImages = listOf(url),
                userImageReferences = listOf(binding),
                userDocuments = listOf(document.copy(workspaceReference = binding)),
            )
            for (isCurrentTurn in listOf(true, false)) {
                val formatted = UserAttachmentModelContent.format(message, session, isCurrentTurn)

                assertThat(formatted.imageUrls).containsExactly(ImageInput(url = url, base64 = "AA==", mimeType = "image/png"))
                assertThat(formatted.content).contains("[INFINITY_DOCUMENT name=\"reference.txt\"")
                assertThat(formatted.content).contains(document.content)
                assertThat(formatted.content).doesNotContain("view_media")
                assertThat(formatted.content).doesNotContain("read_file")
                assertThat(formatted.content).doesNotContain("引用已失效")
            }
            assertThat(UserAttachmentModelContent.summaryReferences(message, session)).isEmpty()
        }
    }

    @Test fun `纯会话的仅工作区附件说明工具限制并保留失效保护`() {
        val raw = document.copy(
            name = "demo.mp4", mimeType = "video/mp4", content = "", sizeBytes = 12_697,
            workspaceReference = reference.copy(path = "/session/attachments/demo.mp4", lineCount = 0),
        )
        val message = Message("user", MessageRole.USER, "输入", userDocuments = listOf(raw))
        val formatted = UserAttachmentModelContent.format(message, session, isCurrentTurn = false).content

        assertThat(formatted).contains("[INFINITY_WORKSPACE_DOCUMENT name=\"demo.mp4\" path=\"/session/attachments/demo.mp4\"]")
        assertThat(formatted).contains("当前会话未开启工具，无法读取该工作区文件（类型 video/mp4，大小 12.4 KB）")
        assertThat(formatted).doesNotContain("read_file")
        assertThat(formatted).doesNotContain("view_media")
        assertThat(UserAttachmentModelContent.summaryReferences(message, session)).isEmpty()

        val stale = UserAttachmentModelContent.format(
            message, session.copy(id = "another-session"), isCurrentTurn = false,
        ).content
        assertThat(stale).contains("文档的工作区引用已失效")
        assertThat(stale).doesNotContain("/session/attachments/demo.mp4")
    }

    @Test fun `纯会话预算将仍有正文的历史引用计为内联`() {
        val route = DraftBudgetContext(
            "provider::model", PromptRequest(model = "model", messages = emptyList()), PromptWindow(2_000, 256),
        )
        val inline = document.copy(content = "中".repeat(6_000), sizeBytes = 18_000)
        val raw = document.copy(id = "raw", content = "", workspaceReference = reference.copy(lineCount = 0))
        val budget = DraftDocumentBudgetEvaluator.evaluate(session, route, "输入", listOf(inline, raw))

        assertThat(budget.documents.map { it.inline }).containsExactly(true, false).inOrder()
        assertThat(budget.individuallyOversizedDocumentIds).containsExactly(inline.id)
        assertThat(budget.overflowDocumentIds).containsExactly(inline.id)
    }
}
