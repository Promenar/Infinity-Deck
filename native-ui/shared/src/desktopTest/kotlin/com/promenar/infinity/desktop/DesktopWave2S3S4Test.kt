package com.promenar.infinity.desktop

import com.promenar.infinity.data.canvas.FileCanvasStore
import com.promenar.infinity.data.document.DesktopDocumentReader
import com.promenar.infinity.data.document.DocumentReadResult
import com.promenar.infinity.data.export.ExportAssets
import com.promenar.infinity.data.export.ExportDocument
import com.promenar.infinity.data.export.ExportHtmlRenderer
import com.promenar.infinity.data.export.ExportMessage
import com.promenar.infinity.data.export.ExportTextRenderer
import com.promenar.infinity.data.git.GitInspectJson
import com.promenar.infinity.data.git.GitInspectResult
import com.promenar.infinity.data.git.GitStatus
import com.promenar.infinity.data.mediagen.comfy.ComfyConfiguration
import com.promenar.infinity.data.mediagen.comfy.ComfyHost
import com.promenar.infinity.data.mediagen.comfy.PreferenceComfyConfigurationStorage
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.PlatformPdfExtractor
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopWave2S3S4Test {
    @TempDir lateinit var temp: Path

    @Test
    fun externalDirectoryRejectsLinkEscapes() = runTest {
        val root = Files.createDirectory(temp.resolve("mount"))
        val outside = Files.createDirectory(temp.resolve("outside"))
        Files.writeString(outside.resolve("private.txt"), "目录外")
        val backend = DesktopExternalFolderBackend(root.toRealPath().toFile())
        backend.createDirectory("/notes")
        val initial = backend.write("/notes/one.md", "初稿".toByteArray(), createOnly = true)
        backend.write("/notes/one.md", "定稿".toByteArray(), expectedSha256 = initial.sha256)
        assertEquals("定稿", backend.read("/notes/one.md").decodeToString())
        assertEquals(listOf("one.md"), backend.list("/notes").map { it.name })

        Files.createSymbolicLink(root.resolve("escape"), outside)
        Files.createSymbolicLink(root.resolve("leaf"), outside.resolve("private.txt"))
        for (path in listOf("/escape/private.txt", "/leaf")) {
            assertTrue(runCatching { backend.read(path) }.exceptionOrNull() is ExternalFolderException)
            assertTrue(runCatching { backend.write(path, byteArrayOf(1)) }.exceptionOrNull() is ExternalFolderException)
        }
        assertFalse(backend.list("/").any { it.name in setOf("escape", "leaf") })
        assertEquals("目录外", Files.readString(outside.resolve("private.txt")))
    }

    @Test
    fun canvasVersionsSurviveReopen() = runTest {
        val directory = temp.resolve("canvas").toFile()
        val store = FileCanvasStore(directory)
        val original = store.create("session", "画布", "<h1>初稿</h1>", "message")
        store.update("session", original.metadata.id, html = "<h1>定稿</h1>", expectedVersion = 1)
        val reopened = FileCanvasStore(directory)
        assertEquals("<h1>初稿</h1>", reopened.read("session", original.metadata.id, 1)?.html)
        assertEquals("<h1>定稿</h1>", reopened.read("session", original.metadata.id)?.html)
    }

    @Test
    fun exportsPreserveTextAndEscapeHtml() {
        val document = ExportDocument("会话 <归档>", "desktop", 0, 0,
            listOf(ExportMessage("USER", 0, null, "正文 **标记**")))
        val text = ExportTextRenderer.render(document, SessionExportFormat.MARKDOWN, false)
        val html = ExportHtmlRenderer(ExportAssets { ByteArray(0) })
            .render(document, SessionExportFormat.HTML, false)
        assertTrue(text.contains("正文 **标记**"))
        assertTrue(html.contains("会话 &lt;归档&gt;"))
        assertTrue(html.contains("<strong>标记</strong>"))
    }

    @Test
    fun comfyConfigurationSurvivesNewPreferenceFactory() = runTest {
        val directory = temp.resolve("preferences").toFile()
        val storage = PreferenceComfyConfigurationStorage(DesktopKeyValueStoreFactory(directory).open("settings"))
        val configuration = ComfyConfiguration(hosts = listOf(ComfyHost("main", "工作流主机", "https://comfy.example")))
        storage.write(configuration)
        val reopened = PreferenceComfyConfigurationStorage(DesktopKeyValueStoreFactory(directory).open("settings"))
        assertEquals(configuration, reopened.read())
    }

    @Test
    fun gitInspectorParsesStatusWithoutALauncher() {
        val result = GitInspectJson.parseStatus(
            """{"version":1,"repository":true,"branch":"main","untracked":[{"path":"notes.md","change":"added"}]}""",
        )
        val status = (result as GitInspectResult.Success<GitStatus>).value
        assertEquals("main", status.branch)
        assertEquals("notes.md", status.untracked.entries.single().path)
    }

    @Test
    fun documentReaderUsesLocalTextAndPdfPort() = runTest {
        val md = Files.writeString(temp.resolve("notes.md"), "# 制作记录")
        val pdf = Files.writeString(temp.resolve("notes.pdf"), "%PDF-1.4")
        val reader = DesktopDocumentReader(object : PlatformPdfExtractor {
            override suspend fun extractText(file: java.io.File): String {
                assertEquals("%PDF-1.4", file.readText())
                return "PDF 正文"
            }
        })
        assertEquals("# 制作记录", (reader.read(md.toFile()) as DocumentReadResult.Success).attachment.content)
        assertEquals("PDF 正文", (reader.read(pdf.toFile()) as DocumentReadResult.Success).attachment.content)
    }

}
