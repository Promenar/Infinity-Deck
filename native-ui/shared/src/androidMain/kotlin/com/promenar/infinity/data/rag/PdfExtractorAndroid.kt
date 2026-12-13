package com.promenar.infinity.data.rag

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import java.io.Writer

fun PdfExtractor.extract(context: Context, uri: Uri): Result<PdfExtractor.PdfResult> =
    extract { context.contentResolver.openInputStream(uri) }

internal actual fun writePdfPages(input: InputStream, output: Writer, pageCompleted: () -> Boolean): Int =
    PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly()).use { document ->
        val stripper = PDFTextStripper().apply { sortByPosition = true }
        for (page in 1..document.numberOfPages) {
            stripper.startPage = page
            stripper.endPage = page
            stripper.writeText(document, output)
            if (!pageCompleted()) break
        }
        document.numberOfPages
    }
