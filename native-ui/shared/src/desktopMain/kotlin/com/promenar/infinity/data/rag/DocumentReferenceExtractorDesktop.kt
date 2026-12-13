package com.promenar.infinity.data.rag

import com.promenar.infinity.data.document.DesktopPdfExtractor
import com.promenar.infinity.platform.PlatformPdfExtractor
import java.io.InputStream
import java.io.Writer

internal actual fun defaultDocumentPdfExtractor(): PlatformPdfExtractor.Streaming? = DesktopPdfExtractor

internal actual fun writePdfPages(input: InputStream, output: Writer, pageCompleted: () -> Boolean): Int =
    DesktopPdfExtractor.writePages(input, output, pageCompleted)
