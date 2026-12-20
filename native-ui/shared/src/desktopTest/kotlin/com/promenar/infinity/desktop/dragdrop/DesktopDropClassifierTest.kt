package com.promenar.infinity.desktop.dragdrop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.document.DesktopRawAttachmentReader
import com.promenar.infinity.data.document.DocumentReadRejectReason
import com.promenar.infinity.data.document.MAX_RAW_WORKSPACE_ATTACHMENT_BYTES
import com.promenar.infinity.data.document.RawAttachmentReadResult
import com.promenar.infinity.data.story.interop.CardSpecVersion
import com.promenar.infinity.data.story.interop.ExportableCharacterCard
import com.promenar.infinity.data.story.interop.SillyTavernCardCodec
import com.promenar.infinity.data.story.interop.SillyTavernPngCodec
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import javax.imageio.ImageIO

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
        val json = temp.newFile("lore.JSON").apply { writeText("{}") }
        val cardPng = temp.newFile("character.png").apply {
            writeBytes(SillyTavernPngCodec.writeCardToPng(png(), ExportableCharacterCard("信使")))
        }
        val regularPng = temp.newFile("photo.PNG").apply { writeBytes(png()) }
        val jpg = temp.newFile("portrait.jpg").apply {
            check(ImageIO.write(BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "jpg", this))
        }
        val unsupported = file(temp.root, "script.md")
        val files = listOf(directory, json, cardPng, regularPng, jpg, unsupported)

        val hub = classifyDesktopTheaterDrop(files, acceptsPortraitDrop = false)
        assertThat(hub.characterOrLoreJsonFiles).containsExactly(json)
        assertThat(hub.characterCardPngFiles).containsExactly(cardPng)
        assertThat(hub.portraitImageFiles).isEmpty()
        assertThat(hub.regularImageFiles).containsExactly(regularPng, jpg).inOrder()
        assertThat(hub.folderPathsToPaste).containsExactly(directory.canonicalPath)
        assertThat(hub.unsupportedCount).isEqualTo(1)

        val editor = classifyDesktopTheaterDrop(files, acceptsPortraitDrop = true)
        assertThat(editor.characterOrLoreJsonFiles).containsExactly(json)
        assertThat(editor.characterCardPngFiles).isEmpty()
        assertThat(editor.portraitImageFiles).containsExactly(cardPng, regularPng, jpg).inOrder()
        assertThat(editor.regularImageFiles).isEmpty()
        assertThat(editor.folderPathsToPaste).containsExactly(directory.canonicalPath)
        assertThat(editor.unsupportedCount).isEqualTo(1)
    }

    @Test fun `PNG 角色卡探测支持三种文本块且只匹配完整关键字`() {
        val v3 = cardPayload(CardSpecVersion.V3)
        val v2 = cardPayload(CardSpecVersion.V2)
        val ccv3 = pngChunk("tEXt", "ccv3\u0000".toByteArray() + v3)
        val chara = pngChunk("tEXt", "chara\u0000".toByteArray() + v2)
        val compressed = pngChunk("zTXt", "ccv3\u0000\u0000".toByteArray() + deflate(v3))
        val international = pngChunk("iTXt", "chara\u0000\u0000\u0000\u0000\u0000".toByteArray() + v2)
        for ((index, chunk) in listOf(ccv3, chara, compressed, international).withIndex()) {
            val bytes = png(chunk)
            val file = temp.newFile("card-$index.png").apply { writeBytes(bytes) }
            assertThat(SillyTavernPngCodec.hasCharacterCardChunk(file)).isTrue()
            assertThat(SillyTavernPngCodec.hasCharacterCardChunk(ByteArrayInputStream(bytes))).isTrue()
        }
        val normal = temp.newFile("normal.png").apply { writeBytes(png()) }
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(normal)).isFalse()
        val unrelated = png(
            pngChunk("tEXt", "ccv3-extra\u0000chara".toByteArray()),
            pngChunk("tEXt", "Comment\u0000ccv3".toByteArray()),
        )
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(ByteArrayInputStream(unrelated))).isFalse()
    }

    @Test fun `PNG 角色卡探测拒绝无效文件截断和超限块`() {
        val invalid = file(temp.root, "invalid.png")
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(invalid)).isFalse()
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(File(temp.root, "missing.png"))).isFalse()
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(temp.root)).isFalse()
        val card = pngChunk("tEXt", "chara\u0000".toByteArray() + cardPayload(CardSpecVersion.V2))
        val truncated = pngPrefix() + pngBytes {
            writeInt(20)
            writeBytes("tEXt")
            writeBytes("chara")
        }
        val filler = pngChunk("tEXt", "Title\u0000".toByteArray())
        val oversized = pngPrefix() + pngBytes {
            writeInt(32 shl 20)
            writeBytes("tEXt")
            writeBytes("chara\u0000")
        }
        val tooManyChunks = png(*Array(2046) { filler }, card)
        for (bytes in listOf(truncated, oversized, tooManyChunks)) {
            assertThat(SillyTavernPngCodec.hasCharacterCardChunk(ByteArrayInputStream(bytes))).isFalse()
        }
        val unreadable = object : InputStream() {
            override fun read(): Int = throw IOException("读取失败")
        }
        assertThat(SillyTavernPngCodec.hasCharacterCardChunk(unreadable)).isFalse()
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

    private fun cardPayload(version: CardSpecVersion): ByteArray = Base64.getEncoder().encode(
        SillyTavernCardCodec.encode(ExportableCharacterCard("信使"), version).toByteArray(),
    )

    private fun png(vararg metadata: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(pngPrefix())
        metadata.forEach { write(it) }
        write(pngChunk("IEND", byteArrayOf()))
    }.toByteArray()

    private fun pngPrefix(): ByteArray = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10) +
        pngChunk("IHDR", pngBytes {
            writeInt(1)
            writeInt(1)
            write(byteArrayOf(8, 0, 0, 0, 0))
        }) + pngChunk("IDAT", deflate(byteArrayOf(0, 42)))

    private fun pngChunk(type: String, data: ByteArray): ByteArray = pngBytes {
        val checked = type.toByteArray(Charsets.US_ASCII) + data
        writeInt(data.size)
        write(checked)
        writeInt(CRC32().apply { update(checked) }.value.toInt())
    }

    private fun deflate(data: ByteArray): ByteArray = ByteArrayOutputStream().also { output ->
        DeflaterOutputStream(output).use { it.write(data) }
    }.toByteArray()

    private fun pngBytes(write: DataOutputStream.() -> Unit): ByteArray =
        ByteArrayOutputStream().also { DataOutputStream(it).use(write) }.toByteArray()
}
