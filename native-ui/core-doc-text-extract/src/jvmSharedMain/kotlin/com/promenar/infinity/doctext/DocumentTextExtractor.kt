package com.promenar.infinity.doctext

import java.io.File
import java.io.IOException
import java.io.Writer
import java.nio.charset.CharacterCodingException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * 无 Room 耦合的文档抽字入口：直接接收 [File] 与字符预算 `maxChars`。
 *
 * - TXT / MD / CSV / TSV / JSON：BOM 与 UTF-8 / GB18030 流式严格解码；
 * - HTML / HTM：离线 jsoup 解析，节点与深度限流；
 * - PDF：平台 PDFBox 逐页写入，预算耗尽即中止；
 * - DOCX：纯 JDK 流式解析，内置 ZIP 炸弹与 XXE 防线；
 * - DOC：旧二进制格式不受支持，返回明确的另存为提示（误命名的 DOCX 仍按 DOCX 处理）。
 */
public class DocumentTextExtractor(
    private val limits: DocumentTextLimits = DocumentTextLimits(),
    private val pdfWriter: PdfPageTextWriter? = PdfTextExtractor,
) {
    private val docx = DocxTextExtractor(limits.docx)

    /** 在 IO 调度器上抽取正文；协程取消会在读取循环与 PDF 分页处生效。 */
    public suspend fun extract(file: File, maxChars: Int): DocumentTextResult = withContext(Dispatchers.IO) {
        val job = coroutineContext[Job]
        extractBlocking(file, maxChars) { job?.ensureActive() }
    }

    /** 与 [extract] 相同，但正文为空白时抛出 [DocumentTextError.EMPTY_CONTENT]。 */
    public suspend fun readText(file: File, maxChars: Int): String {
        val result = extract(file, maxChars)
        if (result.text.isBlank()) throw DocumentTextException(DocumentTextError.EMPTY_CONTENT, "资料没有可提取的正文")
        return result.text
    }

    /** 同步抽取；调用方负责切换到 IO 线程。[cancellation] 抛出取消异常即可中止。 */
    public fun extractBlocking(file: File, maxChars: Int, cancellation: () -> Unit = {}): DocumentTextResult {
        require(maxChars >= 0) { "maxChars 不能为负数" }
        if (!file.isFile) throw DocumentTextException(DocumentTextError.FILE_NOT_FOUND, "资料文件不存在或不是普通文件")
        val declared = DocumentTextFormat.fromFileName(file.name)
            ?: throw DocumentTextException(DocumentTextError.UNSUPPORTED_FORMAT, UNSUPPORTED_MESSAGE)
        val format = resolveFormat(file, declared)
        val budget = TextBudget(maxChars)
        when (format) {
            DocumentTextFormat.PLAIN_TEXT -> extractText(file, budget, cancellation)
            DocumentTextFormat.HTML -> extractHtml(file, budget, cancellation)
            DocumentTextFormat.PDF -> extractPdf(file, budget, cancellation)
            DocumentTextFormat.DOCX -> docx.extract(file, budget, cancellation)
            DocumentTextFormat.LEGACY_DOC -> throw legacyDoc()
        }
        val raw = budget.text()
        val text = when (format) {
            DocumentTextFormat.DOCX, DocumentTextFormat.PDF -> raw.trimEnd()
            else -> raw
        }
        return DocumentTextResult(text, format, budget.truncated)
    }

    private fun resolveFormat(file: File, declared: DocumentTextFormat): DocumentTextFormat {
        if (declared != DocumentTextFormat.DOCX && declared != DocumentTextFormat.LEGACY_DOC) return declared
        val magic = readMagic(file)
        return when {
            isZip(magic) -> DocumentTextFormat.DOCX
            declared == DocumentTextFormat.LEGACY_DOC -> throw legacyDoc()
            isOle2(magic) -> throw DocumentTextException(
                DocumentTextError.DOCX_INVALID,
                "该 DOCX 文件已加密或实为旧版 .doc 格式，请另存为未加密的 .docx 后重试",
            )
            else -> throw DocumentTextException(DocumentTextError.DOCX_INVALID, "不是有效的 DOCX 文档")
        }
    }

    private fun extractText(file: File, budget: TextBudget, cancellation: () -> Unit) {
        requireSourceSize(file, limits.maxTextSourceBytes, "文本")
        decoding {
            DocumentTextEncoding.open(file).use { reader ->
                val buffer = CharArray(8192)
                while (!budget.truncated) {
                    cancellation()
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (count > 0) budget.append(buffer, 0, count)
                }
            }
        }
    }

    private fun extractHtml(file: File, budget: TextBudget, cancellation: () -> Unit) {
        requireSourceSize(file, limits.maxHtmlSourceBytes, "HTML")
        val html = decoding {
            DocumentTextEncoding.open(file).use { reader ->
                val builder = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    cancellation()
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (builder.length.toLong() + count > limits.maxHtmlSourceBytes) throw sourceTooLarge("HTML", limits.maxHtmlSourceBytes)
                    builder.append(buffer, 0, count)
                }
                builder.toString()
            }
        }
        val text = try {
            OfflineHtmlTextExtractor.extract(html)
        } catch (error: IllegalArgumentException) {
            throw DocumentTextException(DocumentTextError.HTML_LIMIT_EXCEEDED, error.message ?: "HTML 结构超过安全阈值", error)
        }
        budget.append(text)
    }

    private fun extractPdf(file: File, budget: TextBudget, cancellation: () -> Unit) {
        requireSourceSize(file, limits.maxPdfSourceBytes, "PDF")
        val writer = pdfWriter ?: throw DocumentTextException(DocumentTextError.PDF_UNAVAILABLE, "当前平台未接入 PDF 文本提取")
        val sink = BudgetWriter(budget)
        val pages = try {
            writer.writePages(file, sink) {
                cancellation()
                budget.append('\n')
                !budget.truncated
            }
        } catch (_: BudgetExhausted) {
            return
        } catch (error: DocumentTextException) {
            throw error
        } catch (error: IOException) {
            throw DocumentTextException(DocumentTextError.PDF_INVALID, PDF_INVALID_MESSAGE, error)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RuntimeException) {
            throw DocumentTextException(DocumentTextError.PDF_INVALID, PDF_INVALID_MESSAGE, error)
        }
        if (!budget.truncated && sink.nonWhitespace < pages.toLong() * MIN_PDF_CHARS_PER_PAGE) {
            throw DocumentTextException(DocumentTextError.PDF_NO_TEXT_LAYER, "PDF 没有可提取的文字层，可能是扫描件")
        }
    }

    private fun requireSourceSize(file: File, maxBytes: Long, label: String) {
        if (file.length() > maxBytes) throw sourceTooLarge(label, maxBytes)
    }

    private inline fun <T> decoding(block: () -> T): T = try {
        block()
    } catch (error: CharacterCodingException) {
        throw DocumentTextException(DocumentTextError.TEXT_ENCODING_UNRECOGNIZED, "文本编码在读取期间发生变化或无法解码", error)
    }

    /** PDFBox 输出直接计入预算，避免先构造整页字符串；预算耗尽时以异常中止当前页。 */
    private class BudgetWriter(private val budget: TextBudget) : Writer() {
        var nonWhitespace: Long = 0
            private set

        override fun write(cbuf: CharArray, off: Int, len: Int) {
            if (len == 0) return
            for (index in off until off + len) if (!cbuf[index].isWhitespace()) nonWhitespace++
            budget.append(cbuf, off, len)
            if (budget.truncated) throw BudgetExhausted()
        }

        override fun flush() = Unit

        override fun close() = Unit
    }

    private class BudgetExhausted : IOException("正文已达到字符预算")

    private companion object {
        /** 平均每页少于该数量的非空白字符时判为没有文字层；短小的正常 PDF 照常抽取。 */
        const val MIN_PDF_CHARS_PER_PAGE = 3L
        const val UNSUPPORTED_MESSAGE = "暂不支持该文件类型，请使用 TXT、Markdown、CSV、TSV、JSON、HTML、PDF 或 DOCX"
        const val PDF_INVALID_MESSAGE = "PDF 文件无法读取，可能已损坏或设有打开密码"
        val ZIP_MAGIC = byteArrayOf(0x50, 0x4b, 0x03, 0x04)
        val OLE2_MAGIC = byteArrayOf(
            0xd0.toByte(), 0xcf.toByte(), 0x11, 0xe0.toByte(), 0xa1.toByte(), 0xb1.toByte(), 0x1a, 0xe1.toByte(),
        )

        fun legacyDoc() = DocumentTextException(
            DocumentTextError.LEGACY_DOC_UNSUPPORTED,
            "暂不支持旧版 Word（.doc）文件，请在 Word 或 WPS 中另存为 .docx 后重试",
        )

        fun sourceTooLarge(label: String, maxBytes: Long) = DocumentTextException(
            DocumentTextError.SOURCE_TOO_LARGE,
            "$label 文件超过 ${maxBytes.toMiB()} MiB 上限",
        )

        fun readMagic(file: File): ByteArray = file.inputStream().use { input ->
            val bytes = ByteArray(OLE2_MAGIC.size)
            var count = 0
            while (count < bytes.size) {
                val n = input.read(bytes, count, bytes.size - count)
                if (n <= 0) break
                count += n
            }
            bytes.copyOf(count)
        }

        fun isZip(magic: ByteArray): Boolean = magic.size >= ZIP_MAGIC.size &&
            ZIP_MAGIC.indices.all { magic[it] == ZIP_MAGIC[it] }

        fun isOle2(magic: ByteArray): Boolean = magic.size >= OLE2_MAGIC.size && magic.contentEquals(OLE2_MAGIC)
    }
}
