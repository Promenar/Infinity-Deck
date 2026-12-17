package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.domain.files.FileLocation
import com.promenar.infinity.domain.files.FileLocationCapabilities
import com.promenar.infinity.domain.files.FileLocationKind
import com.promenar.infinity.domain.files.FileItem
import com.promenar.infinity.domain.files.FileRef
import org.junit.Test

class TouchDraftTest {
    private fun entry(name: String, dir: Boolean = false) = FileItem(FileRef("current", "/$name"), name, dir, 16, 10)
    @Test fun `图片加入附件而目录仅引用执行路径`() {
        assertThat(draftSource(entry("photo.PNG"), true, "/workspace/photo.PNG")).isEqualTo(DraftSource.IMAGE)
        assertThat(draftSource(entry("photos", true), true, "/workspace/photos")).isEqualTo(DraftSource.PATH)
        assertThat(draftSource(entry("photos", true), true, null)).isNull()
    }
    @Test fun `小文档优先显示附件卡片并遵循原有大小与工具边界`() {
        assertThat(draftSource(entry("notes.md"), false, "/workspace/notes.md")).isEqualTo(DraftSource.DOCUMENT)
        assertThat(draftSource(entry("notes.md"), true, null)).isEqualTo(DraftSource.DOCUMENT)
        assertThat(draftSource(entry("notes.md"), true, "/workspace/notes.md")).isEqualTo(DraftSource.DOCUMENT)
        assertThat(draftSource(entry("notes.TXT"), true, "/workspace/notes.TXT")).isEqualTo(DraftSource.DOCUMENT)
        val big = entry("book.md").copy(sizeBytes = 65537)
        assertThat(draftSource(big, true, "/workspace/book.md")).isEqualTo(DraftSource.PATH)
        assertThat(draftSource(big, false, "/workspace/book.md")).isEqualTo(DraftSource.DOCUMENT)
        assertThat(draftSource(big.copy(sizeBytes = 2097152), false, "/workspace/book.md")).isNull()
        assertThat(draftSource(entry("clip.mov"), true, "/workspace/clip.mov")).isEqualTo(DraftSource.PATH)
    }
    @Test fun `跨目录路径不应拼入草稿`() {
        assertThat(draftSource(entry("../other.md"), true, "/other.md")).isNull()
    }

    @Test fun `产物定位只在授权位置内映射且忽略相似前缀`() {
        val main = FileLocation("main", FileLocationKind.SESSION_WORKSPACE, "项目",
            FileLocationCapabilities(true, true, false), builtinExecutionPath = "/workspace")
        val mount = main.copy(id = "external", builtinExecutionPath = "/workspace/ref")
        val roots = listOf(main, mount)
        val private = main.copy(id = "session", isSecondarySessionPrivate = true)
        val saf = mount.copy(kind = FileLocationKind.EXTERNAL_FOLDER, title = "资料", builtinExecutionPath = null)
        val project = listOf(main.copy(kind = FileLocationKind.PROJECT), private, saf)
        assertThat(artifactLocation("/session/a.md", project)).isEqualTo(FileRef("session", "/a.md"))
        assertThat(artifactLocation("/mnt/资料/a.md", project)).isEqualTo(FileRef("external", "/a.md"))
        assertThat(artifactLocation("/mnt/已卸载/a.md", project)).isNull()
        assertThat(artifactLocation("/mnt/资料/../a.md", project)).isNull()
        assertThat(artifactLocation("/workspace/ref/doc.md", roots)).isEqualTo(FileRef("external", "/doc.md"))
        assertThat(artifactLocation("/workspace/reference/doc.md", roots)).isEqualTo(FileRef("main", "/reference/doc.md"))
        assertThat(artifactLocation("/folder/doc.md", roots)).isEqualTo(FileRef("main", "/folder/doc.md"))
        assertThat(artifactLocation("../doc.md", roots)).isNull()
        assertThat(artifactLocation("content://external/doc.md", roots)).isNull()
        assertThat(artifactLocation("/workspace/ref/doc.md", listOf(main, mount.copy(accessLost = true)))).isNull()
    }

    @Test fun `清理过的历史版本不会重新进入选择器`() {
        assertThat(availableVersions(8, listOf(0, 6, 7, 7))).containsExactly(6, 7, 8).inOrder()
        assertThat(availableVersions(null, emptyList())).isEmpty()
    }

    @Test fun `混选时无法解码的文本可引用路径但不能绕过权限或读取错误`() {
        val reason = DocumentReadRejectReason.InvalidTextEncoding
        assertThat(rejectedDocumentPath(reason, true, "/workspace/bad.txt")).isEqualTo("/workspace/bad.txt")
        assertThat(rejectedDocumentPath(reason, false, "/workspace/bad.txt")).isNull()
        assertThat(rejectedDocumentPath(reason, true, null)).isNull()
        assertThat(rejectedDocumentPath(DocumentReadRejectReason.ReadFailed, true, "/workspace/bad.txt")).isNull()
    }
}
