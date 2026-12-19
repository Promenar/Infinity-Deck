package com.promenar.infinity.doctext

import java.io.File
import java.nio.charset.Charset
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DocumentTextExtractorTest {
    @TempDir
    lateinit var directory: File

    private val extractor = DocumentTextExtractor()

    @Test
    fun `按扩展名识别格式且大小写不敏感`() {
        assertEquals(DocumentTextFormat.PLAIN_TEXT, DocumentTextFormat.fromFileName("a.TXT"))
        assertEquals(DocumentTextFormat.PLAIN_TEXT, DocumentTextFormat.fromFileName("a.markdown"))
        assertEquals(DocumentTextFormat.PLAIN_TEXT, DocumentTextFormat.fromFileName("a.Json"))
        assertEquals(DocumentTextFormat.HTML, DocumentTextFormat.fromFileName("a.HTM"))
        assertEquals(DocumentTextFormat.PDF, DocumentTextFormat.fromFileName("a.pdf"))
        assertEquals(DocumentTextFormat.DOCX, DocumentTextFormat.fromFileName("a.docx"))
        assertEquals(DocumentTextFormat.LEGACY_DOC, DocumentTextFormat.fromFileName("a.doc"))
        assertNull(DocumentTextFormat.fromFileName("a.png"))
        assertNull(DocumentTextFormat.fromFileName("txt"))
    }

    @Test
    fun `纯文本支持 BOM UTF-8 GB18030 与 UTF-16`() {
        val text = "星海项目与光明园区"
        val cases = mapOf(
            "utf8.txt" to text.toByteArray(Charsets.UTF_8),
            "bom.md" to byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + text.toByteArray(Charsets.UTF_8),
            "gb.csv" to text.toByteArray(Charset.forName("GB18030")),
            "utf16le.tsv" to byteArrayOf(0xff.toByte(), 0xfe.toByte()) + text.toByteArray(Charsets.UTF_16LE),
            "utf16be.json" to text.toByteArray(Charsets.UTF_16),
        )
        cases.forEach { (name, bytes) ->
            val file = directory.resolve(name).apply { writeBytes(bytes) }
            val result = extractor.extractBlocking(file, 1_000)
            assertEquals(text, result.text, name)
            assertEquals(DocumentTextFormat.PLAIN_TEXT, result.format, name)
            assertFalse(result.truncated, name)
        }
    }

    @Test
    fun `纯文本按字符预算截断且不拆分代理对`() {
        val emoji = directory.resolve("emoji.txt").apply { writeText("ab😀cd") }
        val cut = extractor.extractBlocking(emoji, 3)
        assertEquals("ab", cut.text)
        assertTrue(cut.truncated)
        val exact = extractor.extractBlocking(emoji, 6)
        assertEquals("ab😀cd", exact.text)
        assertFalse(exact.truncated)

        val long = directory.resolve("long.txt").apply { writeText("甲".repeat(50_000)) }
        val bounded = extractor.extractBlocking(long, 10_001)
        assertEquals(10_001, bounded.text.length)
        assertTrue(bounded.truncated)

        val zero = extractor.extractBlocking(long, 0)
        assertEquals("", zero.text)
        assertTrue(zero.truncated)
    }

    @Test
    fun `二进制与非法字节序列失败关闭`() {
        val binary = directory.resolve("binary.txt").apply { writeText("文本\u0000后续") }
        val invalid = directory.resolve("invalid.txt").apply { writeBytes(byteArrayOf(0x61, 0xff.toByte(), 0x28)) }
        for (file in listOf(binary, invalid)) {
            val error = assertThrows<DocumentTextException> { extractor.extractBlocking(file, 100) }
            assertEquals(DocumentTextError.TEXT_ENCODING_UNRECOGNIZED, error.error, file.name)
        }
    }

    @Test
    fun `空白正文在 readText 中报告无正文`() {
        val empty = directory.resolve("empty.txt").apply { writeText(" \n") }
        assertEquals(" \n", runBlocking { extractor.extract(empty, 100) }.text)
        val error = assertThrows<DocumentTextException> { runBlocking { extractor.readText(empty, 100) } }
        assertEquals(DocumentTextError.EMPTY_CONTENT, error.error)
        val text = directory.resolve("terms.txt").apply { writeText("\uFEFF星海项目") }
        assertEquals("星海", runBlocking { extractor.readText(text, 2) })
    }

    @Test
    fun `HTML 离线提取保留结构并移除脚本与框架`() {
        val file = directory.resolve("article.HTML").apply {
            writeText(
                "<!doctype html><html><head><style>.secret{color:red}</style>" +
                    "<script>fetch('https://example.invalid')</script></head><body>" +
                    "<h1>标题 &amp; 中文</h1><p>第一段<strong>强调</strong></p>" +
                    "<ul><li>条目甲</li><li>条目乙</li></ul>" +
                    "<table><tr><th>名称</th><th>值</th></tr><tr><td>温度</td><td>21</td></tr></table>" +
                    "<iframe>远程框架隐藏正文</iframe><p>未闭合段落</body></html>",
            )
        }
        val result = extractor.extractBlocking(file, 10_000)
        assertEquals(DocumentTextFormat.HTML, result.format)
        assertFalse(result.truncated)
        for (expected in listOf("标题 & 中文", "第一段强调", "- 条目甲", "- 条目乙", "名称 | 值", "温度 | 21", "未闭合段落")) {
            assertTrue(result.text.contains(expected), expected)
        }
        for (hidden in listOf("fetch", "secret", "远程框架隐藏正文")) {
            assertFalse(result.text.contains(hidden), hidden)
        }

        val cut = extractor.extractBlocking(file, 4)
        assertEquals("标题 &", cut.text)
        assertTrue(cut.truncated)
    }

    @Test
    fun `HTML 支持 GB18030 并在超限时拒绝`() {
        val gb = directory.resolve("gb.htm").apply { writeBytes("<p>光明园区</p>".toByteArray(Charset.forName("GB18030"))) }
        assertEquals("光明园区", extractor.extractBlocking(gb, 100).text)

        val markup = directory.resolve("markup.html").apply { writeText("<i>".repeat(100_001)) }
        val markupError = assertThrows<DocumentTextException> { extractor.extractBlocking(markup, 100) }
        assertEquals(DocumentTextError.HTML_LIMIT_EXCEEDED, markupError.error)

        val small = DocumentTextExtractor(DocumentTextLimits(maxHtmlSourceBytes = 1024))
        val large = directory.resolve("large.html").apply { writeText("<p>" + "a".repeat(2048) + "</p>") }
        val sizeError = assertThrows<DocumentTextException> { small.extractBlocking(large, 100) }
        assertEquals(DocumentTextError.SOURCE_TOO_LARGE, sizeError.error)
    }

    @Test
    fun `不支持的类型与缺失文件给出明确错误`() {
        val image = directory.resolve("image.png").apply { writeText("文本") }
        assertEquals(DocumentTextError.UNSUPPORTED_FORMAT, assertThrows<DocumentTextException> { extractor.extractBlocking(image, 10) }.error)
        val missing = directory.resolve("missing.txt")
        assertEquals(DocumentTextError.FILE_NOT_FOUND, assertThrows<DocumentTextException> { extractor.extractBlocking(missing, 10) }.error)
        val folder = directory.resolve("folder.txt").apply { mkdir() }
        assertEquals(DocumentTextError.FILE_NOT_FOUND, assertThrows<DocumentTextException> { extractor.extractBlocking(folder, 10) }.error)
        assertThrows<IllegalArgumentException> { extractor.extractBlocking(image, -1) }
    }

    @Test
    fun `文本源文件超过体积上限时拒绝`() {
        val limited = DocumentTextExtractor(DocumentTextLimits(maxTextSourceBytes = 16))
        val file = directory.resolve("big.txt").apply { writeText("a".repeat(17)) }
        assertEquals(DocumentTextError.SOURCE_TOO_LARGE, assertThrows<DocumentTextException> { limited.extractBlocking(file, 100) }.error)
    }

    @Test
    fun `取消回调可中止读取循环`() {
        val file = directory.resolve("cancel.txt").apply { writeText("甲".repeat(10_000)) }
        assertThrows<java.util.concurrent.CancellationException> {
            extractor.extractBlocking(file, 100_000) { throw java.util.concurrent.CancellationException("已取消") }
        }
    }
}
