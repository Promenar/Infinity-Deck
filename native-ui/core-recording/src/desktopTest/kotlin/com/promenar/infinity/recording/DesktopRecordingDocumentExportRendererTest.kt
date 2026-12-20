package com.promenar.infinity.recording

import com.promenar.infinity.desktop.nativebridge.MacAudioArchiveBridge
import com.promenar.infinity.desktop.nativebridge.WkBridgeDylibLoader
import java.text.Normalizer
import com.promenar.infinity.doctext.PdfTextExtractor
import com.promenar.infinity.platform.DesktopPlatformAssets
import java.awt.EventQueue
import java.awt.Toolkit
import java.io.File
import java.io.RandomAccessFile
import java.io.StringWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * 验证桌面端 [DesktopRecordingDocumentExportRenderer] 与 [createDesktopRecordingExporter]：
 * - 任何主机校验离线 HTML 渲染（标题转义、元数据、KaTeX/Mermaid 离线脚本内联、说话人合并分组）与格式边界；
 * - Apple Silicon macOS 上通过 `WKWebView` + `PDFKit` 真渲染输出多页 PDF（校验页数与可检索文本层）、长图 PNG，
 *   并校验 `MD / TXT / HTML / PDF / PNG / WAV / M4A` 全格式导出闭环。
 */
class DesktopRecordingDocumentExportRendererTest {
    @TempDir
    lateinit var temp: Path

    private val renderer by lazy { DesktopRecordingDocumentExportRenderer(DesktopPlatformAssets()) }

    private fun sampleSession(segmentCount: Int = 48): RecordingSession = RecordingSession(
        id = "11111111-2222-4333-8444-555555555555",
        createdAt = 1_700_000_000_000L,
        title = "季度访谈 & 架构评审",
        phase = RecordingPhase.Finished,
        audioBytes = 144_000L * 32L,
        distinguishSpeakers = true,
        organized = buildString {
            appendLine("## 核心结论")
            appendLine()
            appendLine("- 能量关系满足 \$E=mc^2\$")
            appendLine()
            appendLine("| 指标 | 结果 |")
            appendLine("| --- | --- |")
            appendLine("| 导出格式 | 7 种全覆盖 |")
            appendLine()
            appendLine("```mermaid")
            appendLine("flowchart LR")
            appendLine("  Capture --> Export")
            appendLine("```")
        },
        organizedSource = RecordingOrganizeSource(
            cloud = false,
            provider = "Local",
            model = "Qwen3",
            completedAt = 1_700_000_100_000L,
        ),
        speakers = listOf(
            RecordingSpeaker(id = 0, name = "主持人"),
            RecordingSpeaker(id = 1, name = "架构师"),
        ),
        segments = (0 until segmentCount).map { index ->
            RecordingSegment(
                startMs = index * 3_000L,
                endMs = (index + 1) * 3_000L,
                text = "第 ${index + 1} 段架构评审讨论记录，核对跨端导出一致性与多页排版质量。".repeat(3),
                speakerId = index % 2,
            )
        },
    )

    private fun requireAppleSiliconWebKit() {
        assumeTrue(WkBridgeDylibLoader.isSupportedHost)
        // 启动 AWT/AppKit 主线程事件循环，保证离屏 WKWebView 回调可正常推进。
        Toolkit.getDefaultToolkit()
        EventQueue.invokeAndWait {}
    }

    @Test
    fun `桌面离线HTML渲染内联公式图表脚本并正确转义与分组`() {
        val exporter = RecordingExporter(cacheDir = { temp.toFile() }, documentRenderer = renderer)
        val content = exporter.buildDocument(
            session = sampleSession(segmentCount = 4),
            scope = RecordingExportScope.ORGANIZED_AND_RAW,
            nowEpochMs = 1_700_000_200_000L,
        )
        val html = renderer.renderHtml(content, RecordingExportFormat.HTML)

        assertTrue(html.contains("季度访谈 &amp; 架构评审"))
        assertTrue(html.contains("说话人数：2"))
        assertTrue(html.contains("整理模型：Local · Qwen3"))
        assertTrue(html.contains("data-export-library=\"katex\""))
        assertTrue(html.contains("data-export-library=\"mermaid\""))
        assertTrue(html.contains("主持人"))
        assertTrue(html.contains("架构师"))

        assertThrows(IllegalArgumentException::class.java) {
            renderer.renderHtml(content, RecordingExportFormat.WAV)
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                renderer.renderPages("<html></html>", temp.toFile(), "invalid", RecordingExportFormat.M4A, 1440)
            }
        }
    }

    @Test
    fun `macOS WKWebView真渲染输出多页可检索PDF与单张长图PNG`() = runBlocking {
        requireAppleSiliconWebKit()
        val workDir = temp.resolve("render-pages").toFile().apply { mkdirs() }
        val exporter = RecordingExporter(cacheDir = { temp.toFile() }, documentRenderer = renderer)
        val content = exporter.buildDocument(
            session = sampleSession(segmentCount = 48),
            scope = RecordingExportScope.ORGANIZED_AND_RAW,
            nowEpochMs = 1_700_000_200_000L,
        )
        val baseName = renderer.formatBaseName(content.title, content.createdAt)

        val pdfFiles = withTimeout(90_000) {
            val html = renderer.renderHtml(content, RecordingExportFormat.PDF)
            renderer.renderPages(html, workDir, baseName, RecordingExportFormat.PDF, 1440)
        }
        val pdf = pdfFiles.single()
        assertEquals("application/pdf", pdf.mimeType)
        assertTrue(pdf.file.isFile && pdf.file.length() > 1_024L)
        assertEquals("%PDF-", pdf.file.readBytes().copyOf(5).decodeToString())
        assertTrue(workDir.listFiles().orEmpty().none { it.name.startsWith("export-page-") }, "分页临时 PDF 应被清理")

        val extracted = StringWriter()
        val pageCount = PdfTextExtractor.writePages(pdf.file, extracted) { true }
        assertTrue(pageCount >= 2, "长篇录音文档应生成至少 2 页 PDF，实际页数：$pageCount")
        // macOS PingFang SC 导出 PDF 的 ToUnicode 映射会将部分部首字编为康熙部首（如 心 -> ⼼），先做 NFKC 规范化。
        val normalizedPdfText = Normalizer.normalize(extracted.toString(), Normalizer.Form.NFKC)
        assertTrue(normalizedPdfText.contains("核心结论"), "PDF 应保留可检索中文文本层")
        assertTrue(normalizedPdfText.contains("季度访谈 & 架构评审"), "PDF 应保留文档标题文本层")

        val pngFiles = withTimeout(90_000) {
            val html = renderer.renderHtml(content, RecordingExportFormat.PNG)
            renderer.renderPages(html, workDir, baseName, RecordingExportFormat.PNG, 1440)
        }
        val png = pngFiles.single()
        assertEquals("image/png", png.mimeType)
        assertArrayEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10), png.file.readBytes().copyOf(8))
        val image = ImageIO.read(png.file)
        assertEquals(1440, image.width)
        assertTrue(image.height > 2048, "长文档 PNG 应跨越多个渲染条带，实际高度：${image.height}")
    }

    @Test
    fun `桌面录音导出工厂支持文本网页文档与音频全格式导出`() = runBlocking {
        requireAppleSiliconWebKit()
        assumeTrue(MacAudioArchiveBridge.isAvailable)

        val root = temp.resolve("exporter-e2e").toFile().apply { mkdirs() }
        val store = RecordingStore(root.resolve("recordings"))
        val pcmSamples = ShortArray(16_000) { idx ->
            (3_000 * sin(2.0 * PI * 440.0 * idx / 16_000.0)).toInt().toShort()
        }
        val audioBytes = pcmSamples.size * 2L
        val session = sampleSession(segmentCount = 6).copy(
            audioBytes = audioBytes,
        )
        store.write(session)
        val wavFile = store.audio(session.id)
        wavFile.parentFile.mkdirs()
        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.setLength(RecordingStore.WAV_HEADER_BYTES + audioBytes)
            updateRecordingWavHeader(raf, audioBytes)
            raf.seek(RecordingStore.WAV_HEADER_BYTES.toLong())
            val pcmBuffer = ByteBuffer.allocate(pcmSamples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            pcmSamples.forEach(pcmBuffer::putShort)
            raf.write(pcmBuffer.array())
        }

        val exporter = createDesktopRecordingExporter(
            cacheDir = { root.resolve("cache") },
            assets = DesktopPlatformAssets(),
            store = store,
        )

        for (format in RecordingExportFormat.entries) {
            val result = withTimeout(90_000) {
                exporter.export(session, format, RecordingExportScope.ORGANIZED_AND_RAW)
            }
            val exported = result.files.single()
            assertTrue(exported.file.isFile && exported.file.length() > 0L, "格式 $format 导出文件为空")
            assertTrue(exported.displayName.endsWith(".${format.extension}"))
            assertEquals(format.mimeType, exported.mimeType)
            when (format) {
                RecordingExportFormat.WAV -> assertArrayEquals(wavFile.readBytes(), exported.file.readBytes())
                RecordingExportFormat.M4A -> {
                    val probe = MacAudioArchiveBridge.probeM4a(exported.file.absolutePath)
                    assertEquals(16_000L, probe[0])
                    assertEquals(1L, probe[1])
                    assertTrue(probe[2] > 0L)
                }
                RecordingExportFormat.PDF -> {
                    val pages = PdfTextExtractor.writePages(exported.file, StringWriter()) { true }
                    assertTrue(pages >= 1)
                }
                else -> Unit
            }
            exporter.release(result)
        }
    }
}
