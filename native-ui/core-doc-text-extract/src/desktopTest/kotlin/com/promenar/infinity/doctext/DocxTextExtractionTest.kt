package com.promenar.infinity.doctext

import java.io.File
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DocxTextExtractionTest {
    @TempDir
    lateinit var directory: File

    private val extractor = DocumentTextExtractor()

    @Test
    fun `段落 制表符与换行按正文结构输出且忽略制表位定义`() {
        val file = docx(
            "paragraphs.docx",
            "<w:p><w:pPr><w:tabs><w:tab w:val=\"left\" w:pos=\"720\"/></w:tabs></w:pPr>" +
                "<w:r><w:t>第一段</w:t></w:r><w:r><w:tab/><w:t>制表</w:t></w:r></w:p>" +
                "<w:p><w:r><w:t>甲</w:t><w:br/><w:t>乙</w:t></w:r></w:p>",
        )
        val result = extractor.extractBlocking(file, 1_000)
        assertEquals(DocumentTextFormat.DOCX, result.format)
        assertEquals("第一段\t制表\n甲\n乙", result.text)
        assertFalse(result.truncated)
    }

    @Test
    fun `表格行内单元格以竖线分隔且单元格内多段落合并`() {
        val file = docx(
            "table.docx",
            paragraph("表前") +
                "<w:tbl>" +
                "<w:tr><w:tc>${paragraph("名称")}</w:tc><w:tc>${paragraph("值")}</w:tc></w:tr>" +
                "<w:tr><w:tc>${paragraph("温度")}${paragraph("室内")}</w:tc><w:tc>${paragraph("21")}</w:tc></w:tr>" +
                "</w:tbl>" +
                paragraph("表后"),
        )
        assertEquals("表前\n名称 | 值\n温度 室内 | 21\n表后", extractor.extractBlocking(file, 1_000).text)
    }

    @Test
    fun `XML 预定义实体与字符引用正确解码`() {
        val file = docx(
            "entities.docx",
            "<w:p><w:r><w:t xml:space=\"preserve\">A &amp; B &lt;C&gt; &#x4E2D;&#25991; &quot;引号&quot;</w:t></w:r></w:p>",
        )
        assertEquals("A & B <C> 中文 \"引号\"", extractor.extractBlocking(file, 1_000).text)
    }

    @Test
    fun `跳过删除文本 域代码与兼容副本`() {
        val file = docx(
            "revisions.docx",
            "<w:p><w:r><w:t>保留</w:t></w:r>" +
                "<w:del><w:r><w:delText>删除</w:delText></w:r></w:del>" +
                "<w:r><w:instrText>PAGE</w:instrText></w:r>" +
                "<mc:AlternateContent xmlns:mc=\"http://schemas.openxmlformats.org/markup-compatibility/2006\">" +
                "<mc:Choice Requires=\"wps\"><w:r><w:t>文本框</w:t></w:r></mc:Choice>" +
                "<mc:Fallback><w:r><w:t>文本框</w:t></w:r></mc:Fallback>" +
                "</mc:AlternateContent></w:p>",
        )
        assertEquals("保留文本框", extractor.extractBlocking(file, 1_000).text)
    }

    @Test
    fun `正文按字符预算截断`() {
        val file = docx("long.docx", paragraph("一二三四五六七八九十") + paragraph("后续段落"))
        val result = extractor.extractBlocking(file, 4)
        assertEquals("一二三四", result.text)
        assertTrue(result.truncated)
    }

    @Test
    fun `外部实体与 DTD 声明被拒绝且不泄露本地文件`() {
        val secret = directory.resolve("secret.txt").apply { writeText("SECRET-MARKER-91c2") }
        val xxe = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<!DOCTYPE w:document [<!ENTITY secret SYSTEM \"${secret.toURI()}\">]>" +
            "<w:document xmlns:w=\"$W_NS\"><w:body><w:p><w:r><w:t>&secret;</w:t></w:r></w:p></w:body></w:document>"
        val laughs = "<?xml version=\"1.0\"?><!DOCTYPE lolz [<!ENTITY lol \"lol\">" +
            "<!ENTITY lol2 \"&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;\">]>" +
            "<w:document xmlns:w=\"$W_NS\"><w:body><w:p><w:r><w:t>&lol2;</w:t></w:r></w:p></w:body></w:document>"
        // 用超过前置扫描窗口的注释把 DTD 推后，验证解析器层面的第二道防线。
        val padded = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><!--" + "x".repeat(70_000) + "-->" +
            "<!DOCTYPE w:document [<!ENTITY secret SYSTEM \"${secret.toURI()}\">]>" +
            "<w:document xmlns:w=\"$W_NS\"><w:body><w:p><w:r><w:t>&secret;</w:t></w:r></w:p></w:body></w:document>"
        for ((name, xml) in listOf("xxe.docx" to xxe, "laughs.docx" to laughs, "padded.docx" to padded)) {
            val file = writeZip(name, listOf(CONTENT_TYPES_ENTRY, "word/document.xml" to xml.toByteArray()))
            val error = assertThrows<DocumentTextException> { extractor.extractBlocking(file, 10_000) }
            assertEquals(DocumentTextError.DOCX_UNSAFE_XML, error.error, name)
            assertFalse(error.message.orEmpty().contains("SECRET-MARKER"), name)
        }
    }

    @Test
    fun `正文部件压缩比异常时按压缩炸弹拒绝`() {
        val bomb = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><w:document xmlns:w=\"$W_NS\"><w:body>" +
            " ".repeat(8 * 1024 * 1024) + "</w:body></w:document>"
        val file = writeZip("bomb.docx", listOf(CONTENT_TYPES_ENTRY, "word/document.xml" to bomb.toByteArray()))
        val error = assertThrows<DocumentTextException> { extractor.extractBlocking(file, 1_000) }
        assertEquals(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, error.error)
    }

    @Test
    fun `正文之前的高压缩比附件同样计量并拒绝`() {
        val file = docx(
            "media-bomb.docx",
            paragraph("正文"),
            before = listOf("word/media/zeros.bin" to ByteArray(16 * 1024 * 1024)),
        )
        val error = assertThrows<DocumentTextException> { extractor.extractBlocking(file, 1_000) }
        assertEquals(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, error.error)
    }

    @Test
    fun `条目数 单条目与总解压量超过上限时拒绝`() {
        val entries = DocumentTextExtractor(DocumentTextLimits(docx = DocxArchiveLimits(maxEntries = 3)))
        val many = docx("many.docx", paragraph("正文"), before = (1..4).map { "custom/item$it.xml" to "<a/>".toByteArray() })
        assertEquals(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, assertThrows<DocumentTextException> { entries.extractBlocking(many, 100) }.error)

        val perEntry = DocumentTextExtractor(DocumentTextLimits(docx = DocxArchiveLimits(maxEntryUncompressedBytes = 64 * 1024)))
        val bigEntry = docx("big-entry.docx", paragraph("正文"), before = listOf("word/media/noise.bin" to randomBytes(100 * 1024)))
        assertEquals(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, assertThrows<DocumentTextException> { perEntry.extractBlocking(bigEntry, 100) }.error)

        val total = DocumentTextExtractor(DocumentTextLimits(docx = DocxArchiveLimits(maxTotalUncompressedBytes = 128 * 1024)))
        val bigTotal = docx(
            "big-total.docx",
            paragraph("正文"),
            before = listOf("word/media/a.bin" to randomBytes(80 * 1024), "word/media/b.bin" to randomBytes(80 * 1024)),
        )
        assertEquals(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, assertThrows<DocumentTextException> { total.extractBlocking(bigTotal, 100) }.error)

        val source = DocumentTextExtractor(DocumentTextLimits(docx = DocxArchiveLimits(maxSourceBytes = 1024)))
        val bigSource = docx("big-source.docx", paragraph("正文"), before = listOf("word/media/noise.bin" to randomBytes(4 * 1024)))
        assertEquals(DocumentTextError.SOURCE_TOO_LARGE, assertThrows<DocumentTextException> { source.extractBlocking(bigSource, 100) }.error)
    }

    @Test
    fun `嵌套层级超过上限时拒绝`() {
        val limited = DocumentTextExtractor(DocumentTextLimits(docx = DocxArchiveLimits(maxXmlDepth = 8)))
        val nested = "<w:sdt>".repeat(20) + paragraph("深层") + "</w:sdt>".repeat(20)
        val file = docx("nested.docx", nested)
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { limited.extractBlocking(file, 100) }.error)
    }

    @Test
    fun `旧版 DOC 与伪装的 DOCX 给出明确提示`() {
        val ole2 = byteArrayOf(0xd0.toByte(), 0xcf.toByte(), 0x11, 0xe0.toByte(), 0xa1.toByte(), 0xb1.toByte(), 0x1a, 0xe1.toByte()) +
            ByteArray(512)
        val legacy = directory.resolve("legacy.doc").apply { writeBytes(ole2) }
        val legacyError = assertThrows<DocumentTextException> { extractor.extractBlocking(legacy, 100) }
        assertEquals(DocumentTextError.LEGACY_DOC_UNSUPPORTED, legacyError.error)
        assertTrue(legacyError.message.orEmpty().contains(".docx"))

        val disguised = directory.resolve("encrypted.docx").apply { writeBytes(ole2) }
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(disguised, 100) }.error)

        val plain = directory.resolve("plain.docx").apply { writeText("不是压缩包") }
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(plain, 100) }.error)

        val renamed = docx("renamed.doc", paragraph("误命名的新版文档"))
        val result = extractor.extractBlocking(renamed, 100)
        assertEquals(DocumentTextFormat.DOCX, result.format)
        assertEquals("误命名的新版文档", result.text)
    }

    @Test
    fun `缺少正文或内容类型清单以及损坏压缩包均判为无效`() {
        val noDocument = writeZip("no-document.docx", listOf(CONTENT_TYPES_ENTRY, "word/styles.xml" to "<a/>".toByteArray()))
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(noDocument, 100) }.error)

        val noTypes = docx("no-types.docx", paragraph("正文"), contentTypes = false)
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(noTypes, 100) }.error)

        val valid = docx("truncated.docx", paragraph(randomCjk(20_000)))
        val bytes = valid.readBytes()
        val truncated = directory.resolve("cut.docx").apply { writeBytes(bytes.copyOf(bytes.size / 2)) }
        assertEquals(DocumentTextError.DOCX_INVALID, assertThrows<DocumentTextException> { extractor.extractBlocking(truncated, 100_000) }.error)
    }

    private fun docx(
        name: String,
        body: String,
        before: List<Pair<String, ByteArray>> = emptyList(),
        contentTypes: Boolean = true,
    ): File {
        val entries = before +
            listOfNotNull(CONTENT_TYPES_ENTRY.takeIf { contentTypes }) +
            listOf("word/document.xml" to documentXml(body).toByteArray())
        return writeZip(name, entries)
    }

    private fun writeZip(name: String, entries: List<Pair<String, ByteArray>>): File {
        val file = directory.resolve(name)
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also { Random(size.toLong()).nextBytes(it) }

    /** 随机汉字压缩率低，截断点必然落在正文数据内部。 */
    private fun randomCjk(length: Int): String {
        val random = Random(7)
        return buildString(length) { repeat(length) { append((0x4e00 + random.nextInt(0x5000)).toChar()) } }
    }

    private fun paragraph(text: String) = "<w:p><w:r><w:t xml:space=\"preserve\">$text</w:t></w:r></w:p>"

    private fun documentXml(body: String) =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:document xmlns:w=\"$W_NS\"><w:body>$body</w:body></w:document>"

    private companion object {
        const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        val CONTENT_TYPES_ENTRY = "[Content_Types].xml" to (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/word/document.xml\" " +
                "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
                "</Types>"
            ).toByteArray()
    }
}
