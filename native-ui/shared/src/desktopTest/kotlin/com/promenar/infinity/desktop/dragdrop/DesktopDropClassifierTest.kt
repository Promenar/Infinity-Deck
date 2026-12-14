package com.promenar.infinity.desktop.dragdrop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.document.DesktopRawAttachmentReader
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.data.document.MAX_RAW_WORKSPACE_ATTACHMENT_BYTES
import com.promenar.infinity.data.document.RawAttachmentReadResult
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files

class DesktopDropClassifierTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun `目录只贴规范路径并安全拼接现有草稿`() {
        val workspace = temp.newFolder("workspace")
        val inner = File(workspace, "my docs").apply { mkdir() }
        val external = temp.newFolder("external folder")
        val paths = classifyDesktopChatDrop(listOf(inner, external, workspace), workspace, true).folderPathsToPaste

        assertThat(paths).containsExactly("my docs", external.canonicalPath, ".").inOrder()
        assertThat(formatDroppedPathToken("src/App.kt")).isEqualTo("src/App.kt")
        assertThat(formatDroppedPathToken("a'b")).isEqualTo("'a'\\''b'")
        assertThat(formatDroppedPathToken("a\t\"b\"&[c]")).isEqualTo("'a\t\"b\"&[c]'")
        assertThat(formatDroppedPathToken("a" + '$' + "(b)")).isEqualTo("'a" + '$' + "(b)'")
        assertThat(appendDroppedPathsToDraft("", listOf("one", "my docs"))).isEqualTo("one 'my docs' ")
        assertThat(appendDroppedPathsToDraft("请读取", listOf("my docs"))).isEqualTo("请读取 'my docs' ")
        assertThat(appendDroppedPathsToDraft("请读取\n", listOf("my docs"))).isEqualTo("请读取\n'my docs' ")
        assertThat(appendDroppedPathsToDraft("已有草稿", emptyList())).isEqualTo("已有草稿")
    }

    @Test fun `工作区内文件随工具模式分流且图片始终进入图片条`() {
        val workspace = temp.newFolder("workspace")
        val source = file(workspace, "src/App.kt")
        val pdf = file(workspace, "report.pdf")
        val image = file(workspace, "shot.PNG")
        val external = file(temp.root, "notes.txt")
        val empty = temp.newFile("empty.txt")
        val missing = File(temp.root, "missing.pdf")
        val inputs = listOf(source, pdf, image, external, empty, missing)

        val tool = classifyDesktopChatDrop(inputs, workspace, true)
        assertThat(tool.workspaceFilePathsToPaste).containsExactly("src/App.kt", "report.pdf").inOrder()
        assertThat(tool.imageFiles).containsExactly(image)
        assertThat(tool.externalFiles).containsExactly(external)
        assertThat(tool.skippedCount).isEqualTo(2)

        val pure = classifyDesktopChatDrop(inputs, workspace, false)
        assertThat(pure.workspaceFilePathsToPaste).isEmpty()
        assertThat(pure.imageFiles).containsExactly(image)
        assertThat(pure.externalFiles).containsExactly(source, pdf, external).inOrder()
        val imageOverLimit = classifyDesktopChatDrop(listOf(image), workspace, true, maxImageBytes = 1)
        assertThat(imageOverLimit.imageFiles).isEmpty()
        assertThat(imageOverLimit.externalFiles).containsExactly(image)
    }

    @Test fun `指向相邻工作区外的符号链接不可生成工作区相对引用`() = runTest {
        val root = temp.newFolder("workspace")
        val sibling = temp.newFolder("workspace-neighbor")
        val outside = file(sibling, "outside.txt")
        val link = File(root, "link.txt")
        Files.createSymbolicLink(link.toPath(), outside.toPath())

        val drop = classifyDesktopChatDrop(listOf(link), root, true)
        assertThat(drop.workspaceFilePathsToPaste).isEmpty()
        assertThat(drop.externalFiles).containsExactly(link)
        assertThat(DesktopRawAttachmentReader().readRaw(link)).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed),
        )
    }

    @Test fun `外部文件超过 50 MiB 时只有工具模式改贴绝对路径`() = runTest {
        val big = temp.newFile("oversized.zip")
        RandomAccessFile(big, "rw").use { it.setLength(MAX_RAW_WORKSPACE_ATTACHMENT_BYTES + 1) }
        val tool = classifyDesktopChatDrop(listOf(big), null, true)
        assertThat(tool.oversizedExternalPathsToPaste).containsExactly(big.canonicalPath)
        assertThat(tool.externalFiles).isEmpty()
        val pure = classifyDesktopChatDrop(listOf(big), null, false)
        assertThat(pure.externalFiles).containsExactly(big)
        assertThat(pure.oversizedExternalPathsToPaste).isEmpty()
        assertThat(DesktopRawAttachmentReader().readRaw(big)).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.DocumentTooLarge),
        )
    }

    @Test fun `桌面原始读取保留文件字节和哈希并拒绝空文件和目录`() = runTest {
        val reader = DesktopRawAttachmentReader()
        val pdf = temp.newFile("report.data").apply { writeText("%PDF-1.7") }
        val original = pdf.readBytes()
        val payload = (reader.readRaw(pdf, original.size.toLong()) as RawAttachmentReadResult.Success).payload

        assertThat(payload.bytes.contentEquals(original)).isTrue()
        assertThat(payload.sizeBytes).isEqualTo(original.size.toLong())
        assertThat(payload.sha256).isEqualTo(Sha256Utils.hash(original))
        assertThat(payload.mimeType).isEqualTo("application/pdf")
        assertThat(reader.readRaw(temp.newFile("empty.bin"))).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.EmptyDocument),
        )
        assertThat(reader.readRaw(temp.root)).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed),
        )
        assertThat(reader.readRaw(File(temp.root, "missing.bin"))).isEqualTo(
            RawAttachmentReadResult.Rejected(DocumentReadRejectReason.ReadFailed),
        )
    }

    @Test fun `剧场大厅接收角色卡而编辑器接收立绘`() {
        val directory = temp.newFolder("story folder")
        val json = file(temp.root, "lore.JSON")
        val png = file(temp.root, "character.png")
        val jpg = file(temp.root, "portrait.jpg")
        val unsupported = file(temp.root, "script.md")
        val files = listOf(directory, json, png, jpg, unsupported)

        val hub = classifyDesktopTheaterDrop(files, acceptsPortraitDrop = false)
        assertThat(hub.characterOrLoreJsonFiles).containsExactly(json)
        assertThat(hub.characterCardPngFiles).containsExactly(png)
        assertThat(hub.portraitImageFiles).isEmpty()
        assertThat(hub.folderPathsToPaste).containsExactly(directory.canonicalPath)
        assertThat(hub.unsupportedCount).isEqualTo(2)

        val editor = classifyDesktopTheaterDrop(files, acceptsPortraitDrop = true)
        assertThat(editor.characterOrLoreJsonFiles).containsExactly(json)
        assertThat(editor.characterCardPngFiles).isEmpty()
        assertThat(editor.portraitImageFiles).containsExactly(png, jpg).inOrder()
        assertThat(editor.folderPathsToPaste).containsExactly(directory.canonicalPath)
        assertThat(editor.unsupportedCount).isEqualTo(1)
    }

    @Test fun `资料库递归排除隐藏条目并在 200 个常规文件时报告截断`() {
        val folder = temp.newFolder("library")
        val nested = File(folder, "nested").apply { mkdir() }
        repeat(201) { file(nested, "paper-$it.md") }
        file(nested, ".DS_Store")
        file(folder, ".secret/hidden.txt")
        val direct = file(temp.root, "direct.md")
        val hiddenDirect = file(temp.root, ".DS_Store")
        val hiddenFolder = temp.newFolder(".hidden-directory")
        file(hiddenFolder, "hidden.txt")

        val library = classifyDesktopLibraryDrop(listOf(folder, direct, hiddenDirect, hiddenFolder))

        assertThat(library.directoryCount).isEqualTo(1)
        assertThat(library.truncatedCount).isEqualTo(1)
        assertThat(library.importableFiles).hasSize(201)
        assertThat(library.importableFiles.count { it.parentFile == nested.canonicalFile }).isEqualTo(200)
        assertThat(library.importableFiles.last()).isEqualTo(direct)
    }

    private fun file(parent: File, relativePath: String): File = File(parent, relativePath).apply {
        parentFile.mkdirs()
        writeText("内容")
    }
}
