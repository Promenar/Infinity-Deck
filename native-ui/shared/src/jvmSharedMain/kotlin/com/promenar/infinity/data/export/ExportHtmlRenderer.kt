package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFormat

internal data class RecordingExportDocument(
    val title: String,
    val createdAt: Long,
    val exportedAt: Long,
    val durationMs: Long,
    val speakerCount: Int,
    val modelSummary: String?,
    val organizedMarkdown: String?,
    val rawSegments: List<RecordingExportSegment> = emptyList(),
)

internal data class RecordingExportSegment(val timestamp: String, val speaker: String?, val text: String)

/** 所有会话内容经 Markdown AST 或文本转义；底层页面骨架、样式与离线脚本由 `:core-export-html` 统一提供。 */
internal class ExportHtmlRenderer(private val assets: ExportAssets, private val labels: () -> ExportLabels = { ExportLabels() }) {
    fun render(doc: ExportDocument, format: SessionExportFormat, includeAttachments: Boolean): String {
        val libraries = linkedSetOf<String>()
        val labels = labels()
        val snapshot = format == SessionExportFormat.PDF || format == SessionExportFormat.PNG
        val showImages = snapshot || includeAttachments
        fun markdown(text: String, attachments: List<ExportAttachment>): String = markdownHtml(text, libraries, attachments, showImages, labels.imageAlt)
        val body = buildString {
            append("<header class=\"document-head\"><h1>${escapeExportHtml(doc.title)}</h1>")
            val meta = listOfNotNull(
                doc.model.takeIf { it.isNotBlank() }?.let { "${labels.model}：${exportModelName(it, doc)}" },
                "${labels.exportedAt}：${exportTimestamp(doc.exportedAt)}",
            ).joinToString(" · ")
            append("<p>${escapeExportHtml(meta)}</p></header>")
            if (doc.messages.isEmpty()) append("<p>${escapeExportHtml(labels.noMessages)}</p>")
            doc.messages.forEach { message ->
                append("<article class=\"message ${if (message.role == "USER") "user" else "assistant"}\">")
                append("<h2 class=\"message-head\">${escapeExportHtml(exportPresentationHeading(message, doc, labels))}</h2>")
                message.thinking?.let {
                    append("<details class=\"thinking\"${if (snapshot) " open" else ""}><summary>${escapeExportHtml(labels.thinking)}</summary>${markdown(it, message.attachments)}</details>")
                }
                append("<div class=\"body\">${markdown(message.body, message.attachments)}</div>")
                message.tools.forEach { tool -> append("<p class=\"tool\">${escapeExportHtml("${tool.name} · ${tool.status} · ${tool.summary}")}</p>") }
                if (!showImages && message.attachments.isNotEmpty()) {
                    append("<p class=\"attachments\">${escapeExportHtml(labels.attachments)}：${escapeExportHtml(message.attachments.joinToString("、") { it.name })}</p>")
                } else message.attachments.forEach { attachment ->
                    val name = escapeExportHtml(attachment.name)
                    when {
                        attachment.isImage && attachment.dataUri != null -> append("<figure><img src=\"${escapeExportHtml(attachment.dataUri)}\" alt=\"$name\"><figcaption>$name</figcaption></figure>")
                        attachment.text != null && !snapshot -> append("<details class=\"attachment\"><summary>$name (${escapeExportHtml(attachment.mimeType)})</summary><pre><code>${escapeExportHtml(attachment.text)}</code></pre></details>")
                        else -> append("<p class=\"attachments\">${escapeExportHtml(labels.attachments)}：$name${if (attachment.isImage && attachment.dataUri == null) escapeExportHtml(labels.unreadable) else ""}</p>")
                    }
                }
                append("</article>")
            }
        }
        val bodyClass = if (snapshot) "snapshot${if (format == SessionExportFormat.PDF) " pdf" else ""}" else ""
        return renderPage(doc.title, body, labels.htmlLang, bodyClass, libraries)
    }

    fun renderRecording(doc: RecordingExportDocument, format: SessionExportFormat): String {
        val libraries = linkedSetOf<String>()
        val snapshot = format == SessionExportFormat.PDF || format == SessionExportFormat.PNG
        val body = buildString {
            append("<header class=\"document-head\"><h1>${escapeExportHtml(doc.title)}</h1>")
            recordingExportMetadata(doc).forEach { append("<p>${escapeExportHtml(it)}</p>") }
            append("</header>")
            doc.organizedMarkdown?.takeIf(String::isNotBlank)?.let {
                append("<section><h2>整理稿</h2>")
                append(markdownHtml(it, libraries, emptyList(), showImages = true, imageAlt = labels().imageAlt))
                append("</section>")
            }
            if (doc.rawSegments.isNotEmpty()) {
                append("<section><h2>原始转写</h2><ul class=\"recording-segments\">")
                doc.rawSegments.forEach { segment ->
                    append("<li><span class=\"seek-stamp\">${escapeExportHtml(segment.timestamp)}</span>")
                    segment.speaker?.let { append(" <strong>${escapeExportHtml(it)}</strong>") }
                    append("<p>${escapeExportHtml(segment.text)}</p></li>")
                }
                append("</ul></section>")
            }
        }
        val bodyClass = if (snapshot) "snapshot recording-export unbounded" else "recording-export"
        return renderPage(doc.title, body, labels().htmlLang, bodyClass, libraries)
    }

    private fun renderPage(title: String, body: String, htmlLang: String, bodyClass: String, libraries: Set<String>): String =
        ExportHtmlFoundation.renderPage(assets, title, body, htmlLang, bodyClass, libraries)

    private fun markdownHtml(text: String, libraries: MutableSet<String>, attachments: List<ExportAttachment>, showImages: Boolean, imageAlt: String): String =
        ExportHtmlFoundation.markdownHtml(text, libraries, showImages, imageAlt) { destination ->
            attachments.find { it.source == destination || it.name == destination }?.dataUri
        }
}

internal fun recordingExportMetadata(doc: RecordingExportDocument): List<String> = listOfNotNull(
    "录制时间：${exportTimestamp(doc.createdAt)}",
    "时长：${com.promenar.infinity.recording.recordingTimestamp(doc.durationMs)}",
    "说话人数：${doc.speakerCount}",
    doc.modelSummary?.takeIf(String::isNotBlank)?.let { "整理模型：$it" },
    "导出时间：${exportTimestamp(doc.exportedAt)}",
)
