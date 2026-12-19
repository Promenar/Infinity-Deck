package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFormat

/** 纯文档导出的版式：分页快照（会话式多图 / A4 PDF）或不限页高（单张长图 / 加长页 PDF）。 */
enum class HtmlExportLayout { PAGED, UNBOUNDED }

/**
 * 与业务数据库无关的纯文档模型。所有文本字段均视为不可信输入，渲染时统一转义或经 Markdown AST 处理。
 *
 * @param metadata 标题下方的元数据行，例如“录制时间：…”。
 * @param bodyClasses 额外 body class（只允许 `[a-z0-9_-]`），例如 `recording-export`。
 */
data class StandaloneHtmlDocument(
    val title: String,
    val metadata: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sections: List<StandaloneHtmlSection> = emptyList(),
    val htmlLang: String = "zh-CN",
    val bodyClasses: Set<String> = emptySet(),
    val imageAlt: String = "图片",
)

/** 文档区块；每个区块渲染为带 [ExportHtmlFoundation.BOUNDARY_ATTRIBUTE] 的 `<section>`，长图优先在区块间断开。 */
sealed interface StandaloneHtmlSection {
    val heading: String?

    /** Markdown 正文，支持 GFM 表格、代码高亮、KaTeX、Mermaid、ECharts 与录音时间码链接。 */
    data class Markdown(override val heading: String?, val markdown: String) : StandaloneHtmlSection

    /** 纯文本段落，保留换行，不解析任何标记。 */
    data class PlainText(override val heading: String?, val paragraphs: List<String>) : StandaloneHtmlSection

    /** 逐字转写：按发言人分组的段落列表，每段带时间码胶囊。 */
    data class Transcript(override val heading: String?, val groups: List<TranscriptGroup>) : StandaloneHtmlSection
}

/** 同一发言人连续发言的一组段落；[speaker] 为空表示未区分说话人。 */
data class TranscriptGroup(val speaker: String?, val entries: List<TranscriptEntry>)

/** 单条转写段落；[timestamp] 为已格式化的时间码（如 `01:23` 或 `1:02:03`）。 */
data class TranscriptEntry(val timestamp: String, val text: String)

/**
 * 纯文档 HTML 渲染核心：把 [StandaloneHtmlDocument] 渲染为完全离线、可直接保存或交给平台快照渲染器的 HTML。
 *
 * - [SessionExportFormat.HTML]：可交互网页，图表与公式在打开时离线渲染；
 * - [SessionExportFormat.PDF] / [SessionExportFormat.PNG]：附加 `snapshot` 样式，[HtmlExportLayout.UNBOUNDED]
 *   时附加 `unbounded`，交给 `PlatformHtmlDocumentSnapshotRenderer` 输出文件。
 */
class StandaloneHtmlExportRenderer(private val assets: ExportAssets) {
    fun render(
        document: StandaloneHtmlDocument,
        format: SessionExportFormat,
        layout: HtmlExportLayout = HtmlExportLayout.PAGED,
    ): String {
        require(format == SessionExportFormat.HTML || format == SessionExportFormat.PDF || format == SessionExportFormat.PNG) {
            "纯文档 HTML 渲染只支持 HTML、PDF、PNG：$format"
        }
        val libraries = linkedSetOf<String>()
        val body = buildString {
            append("<header class=\"document-head\"><h1>${escapeExportHtml(document.title)}</h1>")
            document.metadata.filter(String::isNotBlank).forEach { append("<p>${escapeExportHtml(it)}</p>") }
            val tags = document.tags.map(String::trim).filter(String::isNotEmpty).distinct()
            if (tags.isNotEmpty()) {
                append("<ul class=\"export-tags\">")
                tags.forEach { append("<li>${escapeExportHtml(it)}</li>") }
                append("</ul>")
            }
            append("</header>")
            document.sections.forEach { section -> appendSection(section, libraries, document.imageAlt) }
        }
        return ExportHtmlFoundation.renderPage(
            assets = assets,
            title = document.title,
            body = body,
            htmlLang = document.htmlLang,
            bodyClass = bodyClass(format, layout, document.bodyClasses),
            libraries = libraries,
        )
    }

    private fun StringBuilder.appendSection(section: StandaloneHtmlSection, libraries: MutableSet<String>, imageAlt: String) {
        when (section) {
            is StandaloneHtmlSection.Markdown -> {
                if (section.markdown.isBlank()) return
                openSection(section.heading)
                append(ExportHtmlFoundation.markdownHtml(section.markdown, libraries, showImages = true, imageAlt = imageAlt))
            }
            is StandaloneHtmlSection.PlainText -> {
                val paragraphs = section.paragraphs.filter(String::isNotBlank)
                if (paragraphs.isEmpty()) return
                openSection(section.heading)
                paragraphs.forEach { append("<p class=\"plain-text\">${escapeExportHtml(it)}</p>") }
            }
            is StandaloneHtmlSection.Transcript -> {
                val groups = section.groups.filter { it.entries.isNotEmpty() }
                if (groups.isEmpty()) return
                openSection(section.heading)
                groups.forEach { group ->
                    append("<div class=\"speaker-group\" ${ExportHtmlFoundation.BOUNDARY_ATTRIBUTE}>")
                    group.speaker?.takeIf(String::isNotBlank)?.let { append("<h3 class=\"speaker\">${escapeExportHtml(it)}</h3>") }
                    append("<ul class=\"recording-segments\">")
                    group.entries.forEach { entry ->
                        append("<li><span class=\"seek-stamp\">${escapeExportHtml(entry.timestamp)}</span>")
                        append("<p>${escapeExportHtml(entry.text)}</p></li>")
                    }
                    append("</ul></div>")
                }
            }
        }
        append("</section>")
    }

    private fun StringBuilder.openSection(heading: String?) {
        append("<section class=\"export-section\" ${ExportHtmlFoundation.BOUNDARY_ATTRIBUTE}>")
        heading?.takeIf(String::isNotBlank)?.let { append("<h2>${escapeExportHtml(it)}</h2>") }
    }

    companion object {
        private val classToken = Regex("[a-z0-9_-]{1,40}")

        /** 计算 body class：快照格式附加 `snapshot`，A4 分页 PDF 附加 `pdf`，不限页高附加 `unbounded`。 */
        fun bodyClass(format: SessionExportFormat, layout: HtmlExportLayout, extra: Set<String> = emptySet()): String {
            val snapshot = format == SessionExportFormat.PDF || format == SessionExportFormat.PNG
            val classes = buildList {
                if (snapshot) add("snapshot")
                addAll(extra.filter { it.matches(classToken) })
                if (snapshot && layout == HtmlExportLayout.UNBOUNDED) add(ExportHtmlFoundation.UNBOUNDED_CLASS)
                if (format == SessionExportFormat.PDF && layout == HtmlExportLayout.PAGED) add("pdf")
            }
            return classes.distinct().joinToString(" ")
        }
    }
}
