package com.promenar.infinity.doctext

import java.io.File
import java.io.Writer
import java.util.Random
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class PdfTextExtractionTest {
    @TempDir
    lateinit var directory: File

    private val extractor = DocumentTextExtractor()

    @Test
    fun `文字 PDF 正常抽取`() {
        val file = directory.resolve("text.pdf").also { textPdf(it, "A fictional document has enough readable text for extraction.") }
        val result = extractor.extractBlocking(file, 10_000)
        assertEquals(DocumentTextFormat.PDF, result.format)
        assertTrue(result.text.contains("fictional document"))
        assertFalse(result.truncated)
    }

    @Test
    fun `PDF 按字符预算在页内截断`() {
        val file = directory.resolve("pages.pdf").also {
            textPdf(it, "First page carries readable text.", "Second page carries readable text.", "Third page carries readable text.")
        }
        val result = extractor.extractBlocking(file, 20)
        assertTrue(result.truncated)
        assertTrue(result.text.length <= 20)
        assertTrue(result.text.startsWith("First"))
    }

    @Test
    fun `空白 PDF 识别为没有文字层`() {
        val file = directory.resolve("blank.pdf")
        PDDocument().use { document ->
            document.addPage(PDPage())
            document.save(file)
        }
        assertEquals(DocumentTextError.PDF_NO_TEXT_LAYER, assertThrows<DocumentTextException> { extractor.extractBlocking(file, 100) }.error)
    }

    @Test
    fun `损坏 PDF 返回无法读取`() {
        val file = directory.resolve("broken.pdf").apply { writeBytes(ByteArray(2048).also { Random(3).nextBytes(it) }) }
        assertEquals(DocumentTextError.PDF_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(file, 100) }.error)
    }

    @Test
    fun `注入的分页写入器在预算耗尽后立即停止`() {
        var pagesWritten = 0
        val writer = object : PdfPageTextWriter {
            override fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int {
                for (page in 1..1_000) {
                    pagesWritten++
                    output.write("第${page}页正文内容")
                    if (!pageCompleted()) break
                }
                return 1_000
            }
        }
        val file = directory.resolve("fake.pdf").apply { writeText("%PDF-1.4") }
        val result = DocumentTextExtractor(pdfWriter = writer).extractBlocking(file, 30)
        assertTrue(result.truncated)
        assertTrue(result.text.length <= 30)
        assertTrue(pagesWritten < 10)
    }

    @Test
    fun `未接入 PDF 实现与超限源文件给出明确错误`() {
        val file = directory.resolve("any.pdf").apply { writeText("%PDF-1.4") }
        assertEquals(
            DocumentTextError.PDF_UNAVAILABLE,
            assertThrows<DocumentTextException> { DocumentTextExtractor(pdfWriter = null).extractBlocking(file, 10) }.error,
        )
        val limited = DocumentTextExtractor(DocumentTextLimits(maxPdfSourceBytes = 4))
        assertEquals(DocumentTextError.SOURCE_TOO_LARGE, assertThrows<DocumentTextException> { limited.extractBlocking(file, 10) }.error)
    }

    private fun textPdf(file: File, vararg pages: String) {
        PDDocument().use { document ->
            pages.forEach { line ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(40f, 700f)
                    stream.showText(line)
                    stream.endText()
                }
            }
            document.save(file)
        }
    }
}
