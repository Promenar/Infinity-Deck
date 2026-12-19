package com.promenar.infinity.doctext

import java.io.File
import java.io.Writer
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper

public actual object PdfTextExtractor : PdfPageTextWriter {
    actual override fun writePages(file: File, output: Writer, pageCompleted: () -> Boolean): Int =
        PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            val pages = document.numberOfPages
            for (page in 1..pages) {
                stripper.startPage = page
                stripper.endPage = page
                stripper.writeText(document, output)
                if (!pageCompleted()) break
            }
            pages
        }
}
