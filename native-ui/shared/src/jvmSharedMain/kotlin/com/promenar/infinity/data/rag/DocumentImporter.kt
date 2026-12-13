package com.promenar.infinity.data.rag

import java.io.File
import java.io.InputStream
import org.apache.poi.xwpf.usermodel.XWPFDocument

object DocumentImporter {

    data class WordResult(val paragraphs: List<String>, val rawText: String)

    /**
     * 从 Word (.docx) 文档提取纯文本。
     * 遍历段落提取文本，表格内容标记为 [TABLE]。
     */
    fun extractWord(file: File): String = extractWord { file.inputStream() }

    fun extractWord(openStream: () -> InputStream?): String {
        return try {
            val inputStream = openStream()
                ?: return "[Error] Cannot open Word document"

            inputStream.use { input -> XWPFDocument(input).use(::extractDocument) }
        } catch (error: Exception) {
            "[Error] Word 解析失败: ${error.message?.take(80)}"
        }
    }

    private fun extractDocument(document: XWPFDocument): String {
        val sb = StringBuilder()
        var inTable = false

        for (element in document.bodyElements) {
            when (element.elementType.name) {
                "PARAGRAPH" -> {
                    if (inTable) {
                        sb.appendLine()
                        inTable = false
                    }
                    val paragraph = element as org.apache.poi.xwpf.usermodel.XWPFParagraph
                    val text = paragraph.text.trim()
                    if (text.isNotBlank()) {
                        sb.appendLine(text)
                    }
                }
                "TABLE" -> {
                    inTable = true
                    val table = element as org.apache.poi.xwpf.usermodel.XWPFTable
                    sb.appendLine()
                    for (row in table.rows) {
                        val cells = row.tableCells.map { it.text.trim() }
                        sb.appendLine("[TABLE] ${cells.joinToString(" | ")}")
                    }
                }
            }
        }

        return if (sb.isEmpty()) {
            // 回退：直接调用 XWPFWordExtractor
            try {
                val extractor = org.apache.poi.xwpf.extractor.XWPFWordExtractor(document)
                extractor.text.ifBlank { "[Empty] Word 文档无可提取文本" }
            } catch (_: Exception) {
                "[Empty] Word 文档无可提取文本"
            }
        } else {
            sb.toString().trim()
        }
    }
}
