package com.promenar.infinity.doctext

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.Writer

public actual object PdfTextExtractor : PdfPageTextWriter {
    /** 载入 PDFBox 字体与编码资源；重复调用无副作用。 */
    public fun initialize(context: Context) {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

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
