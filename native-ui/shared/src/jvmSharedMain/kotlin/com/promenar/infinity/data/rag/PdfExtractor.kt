package com.promenar.infinity.data.rag

import java.io.File
import java.io.InputStream
import java.io.StringWriter
import java.io.Writer
import kotlinx.coroutines.CancellationException

object PdfExtractor {
    data class PdfResult(val pageCount: Int, val text: String)

    fun extract(file: File): Result<PdfResult> = extractPages { output ->
        val platformPdf = requireNotNull(defaultDocumentPdfExtractor()) { "当前平台无法提取 PDF" }
        platformPdf.writePages(file, output) { true }
    }

    /** 流由本方法关闭，包括解析失败的情况。 */
    fun extract(openStream: () -> InputStream?): Result<PdfResult> = extractPages { output ->
        val input = openStream() ?: error("Cannot open PDF file")
        input.use { writePdfPages(it, output) { true } }
    }

    private fun extractPages(write: (Writer) -> Int): Result<PdfResult> = try {
        val output = StringWriter()
        val pageCount = write(output)
        val text = output.toString()
        check(text.isNotBlank()) { "PDF 可能为扫描件，无可提取文本层" }
        Result.success(PdfResult(pageCount, text))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
}

internal expect fun writePdfPages(input: InputStream, output: Writer, pageCompleted: () -> Boolean): Int
