package com.promenar.infinity.data.export

import com.promenar.infinity.desktop.nativebridge.WkBridgeDylibLoader
import com.promenar.infinity.domain.export.SessionExportFormat
import java.awt.EventQueue
import java.awt.Toolkit
import java.io.File
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * Apple Silicon macOS 上实测加载 `libwkbridge.dylib` 并输出录音文档 HTML / PDF / PNG；
 * 其它主机只校验接口契约（HTML 直写、格式拒绝、加载器主机检查）。
 */
class DesktopExportSnapshotRendererTest {
    @TempDir
    lateinit var temp: Path

    private val renderer = PlatformHtmlDocumentSnapshotRenderer()
    private val builder = RecordingHtmlDocumentBuilder(ExportOfflineAssets.desktop())

    private fun recording() = RecordingHtmlDocument(
        title = "季度访谈 & 评审",
        recordedAt = 1_000,
        durationMs = 125_000,
        exportedAt = 2_000,
        speakerCount = 2,
        modelSummary = "本地整理",
        tags = listOf("访谈", "Q4"),
        summaryMarkdown = "## 要点\n\n- 结论 \$E=mc^2\$\n\n|项目|数量|\n|---|---|\n|样本|2|\n\n```mermaid\nflowchart LR\n A --> B\n```",
        segments = (0 until 40).map { RecordingHtmlSegment.at(it * 3_000L, if (it % 3 == 0) "主持人" else "嘉宾", "第 $it 段转写内容。".repeat(4)) },
    )

    private fun requireAppleSilicon() {
        assumeTrue(WkBridgeDylibLoader.isSupportedHost)
        // 通过 AWT 启动 macOS AppKit 事件循环，WKWebView 回调依赖主线程运行循环。
        Toolkit.getDefaultToolkit()
        EventQueue.invokeAndWait {}
    }

    @Test fun `HTML格式在任何主机直接写出离线文件`() = runBlocking {
        val html = builder.build(recording(), SessionExportFormat.HTML)
        val files = renderer.renderDocument(html, temp.toFile(), "recording", SessionExportFormat.HTML)
        val file = files.single()
        assertEquals("recording.html", file.displayName)
        assertEquals("text/html", file.mimeType)
        assertEquals(html, file.file.readText())
        assertTrue(html.contains("data-export-library=\"katex\""))
        assertTrue(html.contains("data-export-library=\"mermaid\""))
    }

    @Test fun `不支持的格式被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { renderer.renderDocument("<html></html>", temp.toFile(), "x", SessionExportFormat.MARKDOWN) }
        }
    }

    @Test fun `非Apple Silicon主机加载原生桥给出明确错误`() {
        assumeFalse(WkBridgeDylibLoader.isSupportedHost)
        assertThrows(IllegalStateException::class.java) { WkBridgeDylibLoader.load() }
    }

    @Test fun `从注入目录或classpath资源加载libwkbridge`() {
        requireAppleSilicon()
        val located = WkBridgeDylibLoader.locate()
        assertTrue(located != null || javaClass.getResource(WkBridgeDylibLoader.RESOURCE_PATH) != null)
        WkBridgeDylibLoader.load()
        assertNotNull(WkBridgeDylibLoader.loadedLibrary)
    }

    @Test fun `不限页高PNG输出单张指定宽度长图`() = runBlocking {
        requireAppleSilicon()
        val html = builder.build(recording(), SessionExportFormat.PNG)
        val files = withTimeout(90_000) {
            renderer.renderDocument(html, temp.toFile(), "recording", SessionExportFormat.PNG, HtmlExportLayout.UNBOUNDED, 1440)
        }
        val file = files.single().file
        assertEquals("recording.png", file.name)
        assertArrayEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10), file.readBytes().copyOf(8))
        val image = ImageIO.read(file)
        assertEquals(1440, image.width)
        assertTrue(image.height > 2048, "长文档应跨越多个条带")
        assertEquals(0xffffffff.toInt(), image.getRGB(2, 2), "页边距应为白底")
    }

    @Test fun `不限页高PDF与分页PNG均可输出`() = runBlocking {
        requireAppleSilicon()
        val directory = temp.toFile()
        val pdf = withTimeout(90_000) {
            renderer.renderDocument(builder.build(recording(), SessionExportFormat.PDF), directory, "recording", SessionExportFormat.PDF)
        }.single()
        assertEquals("application/pdf", pdf.mimeType)
        assertTrue(pdf.file.readBytes().copyOf(5).decodeToString() == "%PDF-")
        assertTrue(directory.listFiles().orEmpty().none { it.name.startsWith("export-page-") }, "分页临时文件应被清理")

        val paged = withTimeout(90_000) {
            renderer.renderDocument(
                builder.build(recording(), SessionExportFormat.PNG, HtmlExportLayout.PAGED),
                File(directory, "paged").apply { mkdirs() },
                "recording",
                SessionExportFormat.PNG,
                HtmlExportLayout.PAGED,
            )
        }
        assertTrue(paged.isNotEmpty())
        paged.forEach { assertTrue(it.file.length() > 0) }
    }
}
