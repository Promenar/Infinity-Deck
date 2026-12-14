package com.promenar.infinity.data.document

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.FullContextDocumentFormatter
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.UserAttachmentModelContent
import com.promenar.infinity.data.model.WorkspaceDocumentReference
import com.promenar.infinity.data.model.formatAttachmentBytes
import com.promenar.infinity.infra.util.Sha256Utils
import org.junit.Test

class TieredWorkspaceAttachmentTest {
    private val session = Session("s1", "agent")
    private val reference = WorkspaceDocumentReference(
        "/session/attachments/test", 0, 0, sourceSessionId = session.id, isPrivate = true, linuxNamespace = false,
    )

    @Test fun `已保存的小文档保留当前轮正文并在历史轮提供行数和读取提示`() {
        val document = MessageDocumentAttachment(
            "text", "notes.txt", "text/plain", "第一行\n第二行", 19, "hash", 8,
            workspaceReference = reference.copy(lineCount = 2, estimatedTokens = 8), inlineInCurrentTurn = true,
        )

        val current = FullContextDocumentFormatter.appendToUserContent("", listOf(document), session, isCurrentTurn = true)
        val historical = FullContextDocumentFormatter.appendToUserContent("", listOf(document), session, isCurrentTurn = false)

        assertThat(current).contains("[INFINITY_DOCUMENT name=\"notes.txt\"")
        assertThat(current).contains(document.content)
        assertThat(historical).contains("文档已保存到上述工作区路径，共 2 行，估算大小 8 tokens。正文未放入上下文，请使用 read_file 分页或按行范围读取。")
        assertThat(historical).doesNotContain(document.content)
    }

    @Test fun `音视频和原始二进制以准确元数据和用途提示呈现`() {
        val cases = listOf(
            "demo.mp4" to "video/mp4", "track.mp3" to "audio/mpeg", "sample.png" to "image/png",
            "report.pdf" to "application/pdf", "archive.zip" to "application/zip",
        )
        for ((index, file) in cases.withIndex()) {
            val (name, mime) = file
            val document = MessageDocumentAttachment(
                "raw-$index", name, mime, "", 12_697, "hash-$index", 0, workspaceReference = reference,
            )
            val message = Message("user", MessageRole.USER, "", userDocuments = listOf(document))
            val formatted = UserAttachmentModelContent.format(message, session, isCurrentTurn = true).content

            assertThat(formatted).contains("name=\"$name\" path=\"${reference.path}\" type=\"$mime\" bytes=\"12697\"")
            assertThat(formatted).contains("类型 $mime，大小 12.4 KB")
            assertThat(formatted).contains("python_exec")
            assertThat(formatted).contains("shell_exec")
            assertThat(formatted).doesNotContain("共 0 行")
            assertThat(formatted).doesNotContain("[INFINITY_DOCUMENT ")
            if (mime.startsWith("application/")) {
                assertThat(formatted).contains("请使用 read_file 分页读取")
                assertThat(formatted).doesNotContain("view_media")
            } else {
                assertThat(formatted).contains("请使用 view_media 查看")
                assertThat(formatted).doesNotContain("read_file")
            }
            assertThat(UserAttachmentModelContent.summaryReferences(message, session)).contains(
                "- 文件 1：${reference.path}；用途：本条用户消息的工作区原始文件（$mime，12.4 KB），按类型使用 view_media / read_file / python_exec 处理。",
            )
        }
    }

    @Test fun `引用的名称路径和 MIME 属性经过转义且体积单位稳定`() {
        val document = MessageDocumentAttachment(
            "raw", "a&\".bin", "application/x-<demo>&\"", "", 840, "hash", 0,
            workspaceReference = reference.copy(path = "/session/a<&>.bin"),
        )
        val formatted = FullContextDocumentFormatter.appendToUserContent("", listOf(document), session)

        assertThat(formatted).contains("name=\"a&amp;&quot;.bin\" path=\"/session/a&lt;&amp;&gt;.bin\" type=\"application/x-&lt;demo&gt;&amp;&quot;\" bytes=\"840\"")
        assertThat(formatAttachmentBytes(840)).isEqualTo("840 B")
        assertThat(formatAttachmentBytes(3_984_589)).isEqualTo("3.8 MB")
        assertThat(formatAttachmentBytes(1_288_490_189)).isEqualTo("1.2 GB")
    }

    @Test fun `原始载荷按字节内容比较且 MIME 优先识别文件签名`() {
        val bytes = "%PDF-1.7".encodeToByteArray()
        val read = rawAttachmentResult("report.bin", bytes, bytes.size.toLong(), "text/plain")
            as RawAttachmentReadResult.Success
        val copy = read.payload.copy(bytes = bytes.copyOf())

        assertThat(read.payload).isEqualTo(copy)
        assertThat(read.payload.hashCode()).isEqualTo(copy.hashCode())
        assertThat(read.payload.mimeType).isEqualTo("application/pdf")
        assertThat(read.payload.sha256).isEqualTo(Sha256Utils.hash(bytes))
        assertThat(read.payload).isNotEqualTo(copy.copy(bytes = ByteArray(bytes.size)))
        assertThat(rawAttachmentResult("report.bin", bytes, bytes.size - 1L)).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.DocumentTooLarge),
        )
        assertThat(rawAttachmentResult("empty", byteArrayOf(), 1)).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.EmptyDocument),
        )
    }

    @Test fun `工作区原始文本统计识别跨缓冲区的 CRLF 并忽略 UTF8 BOM`() {
        val content = "a".repeat(8191) + "\r\n第二行\r末尾\n"
        val bytes = ("\uFEFF" + content).encodeToByteArray()

        assertThat(DocumentTextDecoding.countUtf8LinesAndTokens(bytes))
            .isEqualTo(content.lineSequence().count() to DocumentTokenEstimator.estimate(content))
        assertThat(DocumentTextDecoding.countUtf8LinesAndTokens("\uFEFF".encodeToByteArray())).isEqualTo(0 to 0)
        assertThat(DocumentTextDecoding.countUtf8LinesAndTokens(byteArrayOf(0, 10))).isEqualTo(0 to 0)
        assertThat(DocumentTextDecoding.countUtf8LinesAndTokens(byteArrayOf(-1))).isEqualTo(0 to 0)
    }
}
