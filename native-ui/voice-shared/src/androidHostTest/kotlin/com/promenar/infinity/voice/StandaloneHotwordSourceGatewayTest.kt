package com.promenar.infinity.voice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.doctext.DocumentTextError
import com.promenar.infinity.doctext.DocumentTextException
import com.promenar.infinity.doctext.PdfTextExtractor
import com.promenar.infinity.voice.hotword.StandaloneHotwordSourceGateway
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StandaloneHotwordSourceGatewayTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val tempDir: Path
        get() = tempFolder.root.toPath()

    private val gateway = StandaloneHotwordSourceGateway()

    @Before
    fun setUpPdfBoxAssets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PdfTextExtractor.initialize(context)
    }

    @Test
    fun `支持 TXT、Markdown、HTML、DOCX 与 PDF 热词参考文档读取并执行字符上限截断`() = runTest {
        // 1. TXT（含 UTF-8 与 CRLF 换行）
        val txtFile = tempDir.resolve("glossary.txt").toFile().apply {
            writeText("星海引擎 = xing hai\r\n无界录音终端", Charsets.UTF_8)
        }
        val txtText = gateway.readText(txtFile)
        assertThat(txtText).contains("星海引擎 = xing hai")
        assertThat(txtText).contains("无界录音终端")
        assertThat(txtText).doesNotContain("\u0000")

        // 2. Markdown
        val mdFile = tempDir.resolve("terms.md").toFile().apply {
            writeText("# 专有名词表\n- **SenseVoice**：二遍精修模型\n- **Pyannote**：说话人分割", Charsets.UTF_8)
        }
        val mdText = gateway.readText(mdFile)
        assertThat(mdText).contains("SenseVoice")
        assertThat(mdText).contains("Pyannote")

        // 3. HTML
        val htmlFile = tempDir.resolve("speakers.html").toFile().apply {
            writeText(
                """
                <!DOCTYPE html>
                <html><head><title>嘉宾名单</title><script>var secret='ignore';</script></head>
                <body><h1>技术峰会</h1><p>主讲人：林知远、苏晚晴</p></body></html>
                """.trimIndent(),
                Charsets.UTF_8,
            )
        }
        val htmlText = gateway.readText(htmlFile)
        assertThat(htmlText).contains("技术峰会")
        assertThat(htmlText).contains("林知远")
        assertThat(htmlText).doesNotContain("var secret")

        // 4. DOCX（零 Apache POI，纯 JDK ZIP + XML 流式提取）
        val docxFile = writeMinimalDocx(
            target = tempDir.resolve("agenda.docx").toFile(),
            paragraphs = listOf("产品评审纪要", "核心词汇：Infinity Voice、局域网同步、声纹加密"),
        )
        val docxText = gateway.readText(docxFile)
        assertThat(docxText).contains("产品评审纪要")
        assertThat(docxText).contains("Infinity Voice")
        assertThat(docxText).contains("声纹加密")

        // 5. PDF（标准 PDF 1.4 文本流提取）
        val pdfFile = tempDir.resolve("hotwords.pdf").toFile().apply {
            writeBytes(buildMinimalPdf14WithAsciiText("InfinityVoice Hotword Glossary SherpaOnnx"))
        }
        val pdfText = gateway.readText(pdfFile)
        assertThat(pdfText).contains("InfinityVoice")
        assertThat(pdfText).contains("SherpaOnnx")

        // 6. 安全字符硬上限保护
        val cappedGateway = StandaloneHotwordSourceGateway(hardMaxChars = 12)
        val cappedResult = cappedGateway.extract(mdFile, maxChars = 500)
        assertThat(cappedResult.truncated).isTrue()
        assertThat(cappedResult.text.length).isAtMost(12)
    }

    @Test
    fun `明确拒绝旧版二进制 doc 文件与伪装成 docx 的 OLE2 文档并返回可读提示`() = runTest {
        val ole2Header = byteArrayOf(
            0xd0.toByte(), 0xcf.toByte(), 0x11, 0xe0.toByte(),
            0xa1.toByte(), 0xb1.toByte(), 0x1a, 0xe1.toByte(),
            0x00, 0x01, 0x02, 0x03,
        )
        val legacyDoc = tempDir.resolve("legacy-glossary.doc").toFile().apply {
            writeBytes(ole2Header)
        }
        assertThat(gateway.isSupportedFileName(legacyDoc.name)).isFalse()
        assertThat(gateway.isSupportedFileName("modern.docx")).isTrue()

        val docError = assertThrows(DocumentTextException::class.java) {
            kotlinx.coroutines.runBlocking { gateway.readText(legacyDoc) }
        }
        assertThat(docError.error).isEqualTo(DocumentTextError.LEGACY_DOC_UNSUPPORTED)
        assertThat(docError.message).contains(".docx")

        val disguisedDocx = tempDir.resolve("disguised.docx").toFile().apply {
            writeBytes(ole2Header)
        }
        val disguisedError = assertThrows(DocumentTextException::class.java) {
            kotlinx.coroutines.runBlocking { gateway.readText(disguisedDocx) }
        }
        assertThat(disguisedError.error).isEqualTo(DocumentTextError.DOCX_INVALID)
        assertThat(disguisedError.message).contains(".docx")
    }

    private fun writeMinimalDocx(target: File, paragraphs: List<String>): File {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()
        val bodyXml = paragraphs.joinToString("") { text ->
            "<w:p><w:r><w:t>$text</w:t></w:r></w:p>"
        }
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>$bodyXml</w:body>
            </w:document>
        """.trimIndent()

        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.encodeToByteArray())
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.encodeToByteArray())
            zip.closeEntry()
        }
        return target
    }

    private fun buildMinimalPdf14WithAsciiText(text: String): ByteArray {
        val escaped = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val contentStream = "BT /F1 14 Tf 48 720 Td ($escaped) Tj ET"
        val contentBytes = contentStream.toByteArray(Charsets.US_ASCII)

        val out = ByteArrayOutputStream()
        fun writeAscii(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))

        writeAscii("%PDF-1.4\n")
        val offsets = IntArray(6)

        offsets[1] = out.size()
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        offsets[2] = out.size()
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")

        offsets[3] = out.size()
        writeAscii(
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] " +
                "/Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>\nendobj\n",
        )

        offsets[4] = out.size()
        writeAscii("4 0 obj\n<< /Length ${contentBytes.size} >>\nstream\n")
        out.write(contentBytes)
        writeAscii("\nendstream\nendobj\n")

        offsets[5] = out.size()
        writeAscii("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

        val xrefOffset = out.size()
        writeAscii("xref\n0 6\n")
        writeAscii("0000000000 65535 f \n")
        for (index in 1..5) {
            writeAscii("%010d 00000 n \n".format(offsets[index]))
        }
        writeAscii("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return out.toByteArray()
    }
}
