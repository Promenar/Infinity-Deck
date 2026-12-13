package com.promenar.infinity.data.document

import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.MimeTypes
import com.promenar.infinity.platform.PlatformPdfExtractor
import java.io.File
import java.io.IOException
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hslf.usermodel.HSLFTextShape
import org.apache.poi.hwpf.HWPFDocument
import org.apache.poi.hwpf.extractor.WordExtractor
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.WorkbookFactory
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xwpf.extractor.XWPFWordExtractor
import org.apache.poi.xwpf.usermodel.XWPFDocument

private object DesktopAttachmentPdfExtractor : PlatformPdfExtractor {
    override suspend fun extractText(file: File): String = withContext(Dispatchers.IO) {
        WkBridgeNative.load()
        WkBridgeNative.extractPdfText(file.path, MAX_OUTPUT)
            ?: throw IOException("PDF 不可读取、已加密或超过文本上限")
    }

    private const val MAX_OUTPUT = 2 * 1024 * 1024
}

/** 读取用户选定的本地文件，沿用会话附件的正文、摘要和预算合同。 */
class DesktopDocumentReader(
    private val pdf: PlatformPdfExtractor = DesktopAttachmentPdfExtractor,
    private val maxBytes: Int = MAX_CONTEXT_DOCUMENT_BYTES.toInt(),
) {
    init { require(maxBytes in 1 until Int.MAX_VALUE) }

    suspend fun read(file: File): DocumentReadResult = withContext(Dispatchers.IO) {
        fun rejected(reason: DocumentReadRejectReason) = DocumentReadResult.Rejected(reason)
        val mime = MimeTypes.fromFileName(file.name)
            ?: return@withContext rejected(DocumentReadRejectReason.UnsupportedDocument)
        try {
            val path = file.toPath()
            val before = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (!before.isRegularFile || before.isSymbolicLink) return@withContext rejected(DocumentReadRejectReason.ReadFailed)
            if (before.size() > maxBytes) return@withContext rejected(DocumentReadRejectReason.DocumentTooLarge)
            val bytes = FileChannel.open(path, READ, NOFOLLOW_LINKS).use {
                Channels.newInputStream(it).readNBytes(maxBytes + 1)
            }
            if (bytes.size > maxBytes) return@withContext rejected(DocumentReadRejectReason.DocumentTooLarge)
            if (bytes.isEmpty()) return@withContext rejected(DocumentReadRejectReason.EmptyDocument)
            val content = when (file.extension.lowercase()) {
                "pdf" -> {
                    val staged = Files.createTempFile("infinity-document-", ".pdf")
                    try {
                        Files.write(staged, bytes)
                        pdf.extractText(staged.toFile())
                    } finally { Files.deleteIfExists(staged) }
                }
                "doc" -> WordExtractor(HWPFDocument(bytes.inputStream())).use { it.text }
                "docx" -> XWPFWordExtractor(XWPFDocument(bytes.inputStream())).use { it.text }
                "xls", "xlsx" -> WorkbookFactory.create(bytes.inputStream()).use { workbook ->
                    val format = DataFormatter()
                    workbook.asSequence().flatMap { sheet ->
                        sequenceOf(sheet.sheetName) + sheet.asSequence().map { row ->
                            row.joinToString("\t") { format.formatCellValue(it) }
                        }
                    }.joinToString("\n")
                }
                "ppt" -> HSLFSlideShow(bytes.inputStream()).use { slides ->
                    slides.slides.flatMap { slide -> slide.shapes.filterIsInstance<HSLFTextShape>().map { it.text } }.joinToString("\n")
                }
                "pptx" -> XMLSlideShow(bytes.inputStream()).use { slides ->
                    slides.slides.flatMap { slide -> slide.shapes.filterIsInstance<XSLFTextShape>().map { it.text } }.joinToString("\n")
                }
                else -> {
                    if (!mime.startsWith("text/") && mime !in TEXT_APPLICATION_MIMES) {
                        return@withContext rejected(DocumentReadRejectReason.UnsupportedDocument)
                    }
                    DocumentTextDecoding.decode(bytes)
                }
            }
            if (content.isBlank()) return@withContext rejected(DocumentReadRejectReason.EmptyDocument)
            if (content.length > maxBytes) return@withContext rejected(DocumentReadRejectReason.DocumentTooLarge)
            if (DocumentTextDecoding.hasBinaryControlCharacters(content)) return@withContext rejected(DocumentReadRejectReason.BinaryContent)
            DocumentReadResult.Success(MessageDocumentAttachment(
                id = UUID.randomUUID().toString(), name = file.name, mimeType = mime, content = content,
                sizeBytes = bytes.size.toLong(), sha256 = Sha256Utils.hash(bytes),
                estimatedTokens = DocumentTokenEstimator.estimate(content),
            ))
        } catch (cancelled: CancellationException) { throw cancelled }
          catch (_: CharacterCodingException) { rejected(DocumentReadRejectReason.InvalidTextEncoding) }
          catch (_: Exception) { rejected(DocumentReadRejectReason.ReadFailed) }
    }

    private companion object {
        val TEXT_APPLICATION_MIMES = setOf("application/json", "application/xml", "application/yaml")
    }
}
