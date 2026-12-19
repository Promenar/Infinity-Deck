package com.promenar.infinity.doctext

import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.XMLReader
import org.xml.sax.ext.LexicalHandler
import org.xml.sax.helpers.DefaultHandler

/**
 * 纯 JDK 的 DOCX 正文抽取：`ZipInputStream` 流式读取 `word/document.xml`，`SAXParser` 逐事件输出文字。
 *
 * - ZIP 炸弹防线：条目数、单条目解压字节、总解压字节与单条目压缩比；非正文条目同样计量后丢弃；
 * - XXE 防线：拒绝 DTD 声明、禁止外部实体与外部 DTD、实体解析器一律拒绝；
 * - 正文结构：`w:p` 换行、`w:tab` 制表、`w:br`/`w:cr` 换行、表格行内单元格以 ` | ` 分隔；
 *   跳过 `mc:Fallback` 兼容副本，避免文本框文字重复。
 */
internal class DocxTextExtractor(private val limits: DocxArchiveLimits) {

    fun extract(file: File, budget: TextBudget, cancellation: () -> Unit) {
        if (file.length() > limits.maxSourceBytes) {
            throw DocumentTextException(
                DocumentTextError.SOURCE_TOO_LARGE,
                "DOCX 文件超过 ${limits.maxSourceBytes.toMiB()} MiB 上限",
            )
        }
        val counters = ArchiveCounters()
        var documentParsed = false
        var contentTypesSeen = false
        try {
            CountingInputStream(FileInputStream(file)).use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        cancellation()
                        val entry = zip.nextEntry ?: break
                        counters.entries++
                        if (counters.entries > limits.maxEntries) {
                            throw archiveLimit("DOCX 条目数超过 ${limits.maxEntries} 个，疑似异常压缩包")
                        }
                        val guarded = GuardedEntryStream(zip, raw, limits, counters)
                        when (entry.name) {
                            DOCUMENT_PART -> {
                                if (documentParsed) throw invalid("DOCX 包含重复的正文部件")
                                documentParsed = true
                                if (parseDocument(guarded, budget, cancellation)) return
                            }
                            CONTENT_TYPES_PART -> contentTypesSeen = true
                        }
                        guarded.drain(cancellation)
                        if (documentParsed && contentTypesSeen) return
                    }
                }
            }
        } catch (error: DocumentTextException) {
            throw error
        } catch (error: ZipException) {
            throw invalid("DOCX 压缩包已损坏", error)
        } catch (error: EOFException) {
            throw invalid("DOCX 压缩包不完整", error)
        }
        if (!documentParsed) throw invalid("不是有效的 DOCX 文档：缺少正文部件")
        if (!contentTypesSeen) throw invalid("不是有效的 DOCX 文档：缺少内容类型清单")
    }

    /** 返回 true 表示正文已超过预算并提前停止解析。 */
    private fun parseDocument(input: InputStream, budget: TextBudget, cancellation: () -> Unit): Boolean {
        val handler = DocxBodyHandler(budget, limits.maxXmlDepth, cancellation)
        try {
            SecureXml.newReader(handler).parse(InputSource(DoctypeGuardInputStream(input)))
        } catch (error: SAXException) {
            if (budget.truncated) return true
            error.causes().firstOrNull { it is DocumentTextException }?.let { throw it }
            if (handler.unsafeXmlRejected || error.message.orEmpty().contains("DOCTYPE", ignoreCase = true)) {
                throw DocumentTextException(DocumentTextError.DOCX_UNSAFE_XML, UNSAFE_XML_MESSAGE, error)
            }
            throw invalid("DOCX 正文 XML 无效", error)
        } catch (error: DocumentTextException) {
            throw error
        } catch (error: ZipException) {
            throw error
        } catch (error: IOException) {
            // 非法字节序列等解析期 I/O 错误统一归为正文无效。
            throw invalid("DOCX 正文 XML 无效", error)
        }
        return budget.truncated
    }

    private class ArchiveCounters {
        var entries = 0
        var totalUncompressed = 0L
    }

    /** 统计实际从文件读出的压缩字节，用于估算单条目压缩比。 */
    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        var count: Long = 0
            private set

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) count++
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) count += n
            return n
        }

        override fun skip(n: Long): Long {
            val skipped = super.skip(n)
            if (skipped > 0) count += skipped
            return skipped
        }
    }

    /** 当前条目的计量视图；关闭时不关闭底层 ZIP 流。 */
    private class GuardedEntryStream(
        private val zip: InputStream,
        private val raw: CountingInputStream,
        private val limits: DocxArchiveLimits,
        private val counters: ArchiveCounters,
    ) : InputStream() {
        private val rawStart = raw.count
        private var entryBytes = 0L

        override fun read(): Int {
            val value = zip.read()
            if (value >= 0) account(1)
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = zip.read(b, off, len)
            if (n > 0) account(n)
            return n
        }

        override fun close() = Unit

        fun drain(cancellation: () -> Unit) {
            val buffer = ByteArray(16 * 1024)
            var rounds = 0
            while (read(buffer, 0, buffer.size) >= 0) {
                if ((++rounds and 0x3F) == 0) cancellation()
            }
        }

        private fun account(count: Int) {
            entryBytes += count
            counters.totalUncompressed += count
            if (entryBytes > limits.maxEntryUncompressedBytes) {
                throw archiveLimit("DOCX 单个部件解压后超过 ${limits.maxEntryUncompressedBytes.toMiB()} MiB 上限")
            }
            if (counters.totalUncompressed > limits.maxTotalUncompressedBytes) {
                throw archiveLimit("DOCX 解压总量超过 ${limits.maxTotalUncompressedBytes.toMiB()} MiB 上限")
            }
            if (entryBytes > limits.ratioGraceBytes) {
                val compressed = maxOf(1L, raw.count - rawStart)
                if (entryBytes / compressed > limits.maxCompressionRatio) {
                    throw archiveLimit("DOCX 压缩比异常，疑似压缩炸弹")
                }
            }
        }
    }

    /**
     * 在 SAX 解析前扫描正文开头，发现 DTD 或实体声明立即拒绝；
     * 解析器层面的禁用设置作为第二道防线，覆盖 UTF-16 等扫描不到的编码。
     */
    private class DoctypeGuardInputStream(input: InputStream) : FilterInputStream(input) {
        private val prefix = ByteArray(SCAN_LIMIT)
        private var prefixLength = 0

        override fun read(): Int {
            val value = super.read()
            if (value >= 0 && prefixLength < SCAN_LIMIT) {
                prefix[prefixLength++] = value.toByte()
                inspect(prefixLength - 1)
            }
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0 && prefixLength < SCAN_LIMIT) {
                val start = prefixLength
                val copied = minOf(n, SCAN_LIMIT - prefixLength)
                System.arraycopy(b, off, prefix, prefixLength, copied)
                prefixLength += copied
                inspect(start)
            }
            return n
        }

        override fun skip(n: Long): Long {
            // SAX 解析器不应跳过正文字节；为保证扫描完整，按读取实现跳过。
            var remaining = n
            val buffer = ByteArray(1024)
            while (remaining > 0) {
                val count = read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (count < 0) break
                remaining -= count
            }
            return n - remaining
        }

        private fun inspect(from: Int) {
            val first = maxOf(0, from - MAX_MARKER_LENGTH + 1)
            for (start in first until prefixLength) {
                if (matches(start, DOCTYPE_MARKER) || matches(start, ENTITY_MARKER)) {
                    throw DocumentTextException(DocumentTextError.DOCX_UNSAFE_XML, UNSAFE_XML_MESSAGE)
                }
            }
        }

        private fun matches(start: Int, marker: ByteArray): Boolean {
            if (start + marker.size > prefixLength) return false
            for (index in marker.indices) {
                val value = prefix[start + index].toInt() and 0xff
                val upper = if (value in 'a'.code..'z'.code) value - 32 else value
                if (upper != marker[index].toInt()) return false
            }
            return true
        }

        private companion object {
            const val SCAN_LIMIT = 64 * 1024
            val DOCTYPE_MARKER = "<!DOCTYPE".toByteArray(Charsets.US_ASCII)
            val ENTITY_MARKER = "<!ENTITY".toByteArray(Charsets.US_ASCII)
            val MAX_MARKER_LENGTH = maxOf(DOCTYPE_MARKER.size, ENTITY_MARKER.size)
        }
    }

    private object SecureXml {
        private const val FEATURE_DISALLOW_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl"
        private const val FEATURE_EXTERNAL_GENERAL = "http://xml.org/sax/features/external-general-entities"
        private const val FEATURE_EXTERNAL_PARAMETER = "http://xml.org/sax/features/external-parameter-entities"
        private const val FEATURE_LOAD_EXTERNAL_DTD = "http://apache.org/xml/features/nonvalidating/load-external-dtd"
        private const val PROPERTY_LEXICAL_HANDLER = "http://xml.org/sax/properties/lexical-handler"

        fun newReader(handler: DocxBodyHandler): XMLReader {
            val factory = SAXParserFactory.newInstance()
            factory.isNamespaceAware = true
            factory.isValidating = false
            // 各平台解析器支持的特性不同（Android 为 Expat），逐项尝试并保留其余防线。
            factory.trySet(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            factory.trySet(FEATURE_DISALLOW_DOCTYPE, true)
            factory.trySet(FEATURE_EXTERNAL_GENERAL, false)
            factory.trySet(FEATURE_EXTERNAL_PARAMETER, false)
            factory.trySet(FEATURE_LOAD_EXTERNAL_DTD, false)
            runCatching { factory.isXIncludeAware = false }
            val reader = factory.newSAXParser().xmlReader
            reader.trySet(FEATURE_DISALLOW_DOCTYPE, true)
            reader.trySet(FEATURE_EXTERNAL_GENERAL, false)
            reader.trySet(FEATURE_EXTERNAL_PARAMETER, false)
            reader.trySet(FEATURE_LOAD_EXTERNAL_DTD, false)
            reader.contentHandler = handler
            reader.errorHandler = handler
            reader.dtdHandler = handler
            reader.entityResolver = handler
            runCatching { reader.setProperty(PROPERTY_LEXICAL_HANDLER, handler) }
            return reader
        }

        private fun SAXParserFactory.trySet(name: String, value: Boolean) {
            runCatching { setFeature(name, value) }
        }

        private fun XMLReader.trySet(name: String, value: Boolean) {
            runCatching { setFeature(name, value) }
        }
    }

    private class StopParsing : SAXException("正文已达到字符预算")

    private class DocxBodyHandler(
        private val budget: TextBudget,
        private val maxDepth: Int,
        private val cancellation: () -> Unit,
    ) : DefaultHandler(), LexicalHandler {
        var unsafeXmlRejected: Boolean = false
            private set

        private val stack = ArrayDeque<String>()
        private val rowCells = ArrayDeque<Int>()
        private val cellParagraphs = ArrayDeque<Int>()
        private var inText = false
        private var skipDepth = 0
        private var events = 0

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
            if (stack.size >= maxDepth) throw SAXException("DOCX 正文嵌套层级超过上限")
            events++
            if ((events and 0x3FF) == 0) cancellation()
            if (skipDepth > 0 || (uri == MC_NAMESPACE && localName == "Fallback")) {
                skipDepth++
                stack.addLast(SKIPPED)
                return
            }
            val name = if (uri != null && uri in WORD_NAMESPACES) localName.orEmpty() else ""
            val parent = stack.lastOrNull()
            stack.addLast(name)
            when (name) {
                "t" -> inText = parent == "r"
                "tab" -> if (parent == "r") emit('\t')
                "br", "cr" -> if (parent == "r") emit('\n')
                "tr" -> rowCells.addLast(0)
                "tc" -> {
                    val index = rowCells.removeLastOrNull() ?: 0
                    if (index > 0) emit(CELL_SEPARATOR)
                    rowCells.addLast(index + 1)
                    cellParagraphs.addLast(0)
                }
                "p" -> if (cellParagraphs.isNotEmpty()) {
                    val count = cellParagraphs.removeLast()
                    if (count > 0) emit(' ')
                    cellParagraphs.addLast(count + 1)
                }
            }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val name = stack.removeLastOrNull() ?: return
            if (name == SKIPPED) {
                skipDepth--
                return
            }
            when (name) {
                "t" -> inText = false
                "p" -> if (cellParagraphs.isEmpty()) emit('\n')
                "tc" -> cellParagraphs.removeLastOrNull()
                "tr" -> {
                    rowCells.removeLastOrNull()
                    emit('\n')
                }
            }
        }

        override fun characters(ch: CharArray?, start: Int, length: Int) {
            if (ch == null || !inText || skipDepth > 0) return
            if (!budget.append(ch, start, length)) throw StopParsing()
        }

        override fun resolveEntity(publicId: String?, systemId: String?): InputSource? {
            unsafeXmlRejected = true
            throw SAXException(UNSAFE_XML_MESSAGE)
        }

        override fun startDTD(name: String?, publicId: String?, systemId: String?) {
            unsafeXmlRejected = true
            throw SAXException(UNSAFE_XML_MESSAGE)
        }

        override fun endDTD() = Unit

        override fun startEntity(name: String?) = Unit

        override fun endEntity(name: String?) = Unit

        override fun startCDATA() = Unit

        override fun endCDATA() = Unit

        override fun comment(ch: CharArray?, start: Int, length: Int) = Unit

        private fun emit(value: String) {
            if (!budget.append(value)) throw StopParsing()
        }

        private fun emit(value: Char) {
            if (!budget.append(value)) throw StopParsing()
        }
    }

    private companion object {
        const val DOCUMENT_PART = "word/document.xml"
        const val CONTENT_TYPES_PART = "[Content_Types].xml"
        const val MC_NAMESPACE = "http://schemas.openxmlformats.org/markup-compatibility/2006"
        const val SKIPPED = "#skipped"
        const val CELL_SEPARATOR = " | "
        const val UNSAFE_XML_MESSAGE = "DOCX 正文包含 DTD 或外部实体声明，已按安全策略拒绝"
        val WORD_NAMESPACES = setOf(
            "http://schemas.openxmlformats.org/wordprocessingml/2006/main",
            "http://purl.oclc.org/ooxml/wordprocessingml/main",
        )

        fun invalid(message: String, cause: Throwable? = null) =
            DocumentTextException(DocumentTextError.DOCX_INVALID, message, cause)

        fun archiveLimit(message: String) = DocumentTextException(DocumentTextError.ARCHIVE_LIMIT_EXCEEDED, message)

        fun Throwable.causes(): Sequence<Throwable> = generateSequence(this) { it.cause }.take(16)
    }
}
