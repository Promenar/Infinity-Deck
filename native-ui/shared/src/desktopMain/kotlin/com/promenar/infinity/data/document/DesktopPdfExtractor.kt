package com.promenar.infinity.data.document

import com.promenar.infinity.platform.PlatformPdfExtractor
import java.io.File
import java.io.InputStream
import java.io.StringWriter
import java.io.Writer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper

object DesktopPdfExtractor : PlatformPdfExtractor.Streaming {
    override suspend fun extractText(file: File): String = withContext(Dispatchers.IO) {
        val output = StringWriter()
        writePages(file, output) {
            ensureActive()
            true
        }
        output.toString()
    }

    override fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int =
        PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { writePages(it, output, pageCompleted) }

    /** 调用方负责关闭输入流。 */
    fun writePages(input: InputStream, output: Writer, pageCompleted: () -> Boolean): Int =
        PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly()).use { writePages(it, output, pageCompleted) }

    private fun writePages(document: PDDocument, output: Writer, pageCompleted: () -> Boolean): Int {
        val stripper = PDFTextStripper().apply { sortByPosition = true }
        for (page in 1..document.numberOfPages) {
            stripper.startPage = page
            stripper.endPage = page
            stripper.writeText(document, output)
            if (!pageCompleted()) break
        }
        return document.numberOfPages
    }
}
