package com.promenar.infinity.data.rag

import com.promenar.infinity.platform.PlatformPdfExtractor
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.StringWriter
import java.io.Writer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal actual fun defaultDocumentPdfExtractor(): PlatformPdfExtractor.Streaming? = AndroidDocumentPdfExtractor

private object AndroidDocumentPdfExtractor : PlatformPdfExtractor.Streaming {
    override suspend fun extractText(file: File): String = withContext(Dispatchers.IO) {
        val output = StringWriter()
        writePages(file, output) { true }
        output.toString()
    }

    override fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int =
        PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            for (page in 1..document.numberOfPages) {
                stripper.startPage = page
                stripper.endPage = page
                stripper.writeText(document, output)
                if (!pageCompleted()) break
            }
            document.numberOfPages
        }
}
