package com.promenar.infinity.data.export

import com.promenar.infinity.domain.export.SessionExportFormat
import java.util.Locale

/**
 * 录音转写文档的导出输入，字段与 `:core-recording` 的 `RecordingExportContent` 一一对应，额外支持标签。
 *
 * @param summaryMarkdown AI 整理稿 / 摘要 Markdown；为空或空白时不输出该区块。
 * @param segments 逐字转写段落，按时间顺序排列；相邻同一发言人的段落会合并为一组。
 */
data class RecordingHtmlDocument(
    val title: String,
    val recordedAt: Long,
    val durationMs: Long,
    val exportedAt: Long? = null,
    val speakerCount: Int? = null,
    val modelSummary: String? = null,
    val tags: List<String> = emptyList(),
    val summaryMarkdown: String? = null,
    val segments: List<RecordingHtmlSegment> = emptyList(),
)

/** 单条逐字转写；[timestamp] 为已格式化时间码，可用 [RecordingHtmlSegment.at] 从毫秒构建。 */
data class RecordingHtmlSegment(val timestamp: String, val speaker: String?, val text: String) {
    companion object {
        fun at(startMs: Long, speaker: String?, text: String): RecordingHtmlSegment =
            RecordingHtmlSegment(formatRecordingTimecode(startMs), speaker, text)
    }
}

/** 录音文档的界面文案，默认简体中文；宿主可按应用语言替换。 */
data class RecordingHtmlLabels(
    val recordedAt: String = "录制时间",
    val duration: String = "时长",
    val speakerCount: String = "说话人数",
    val model: String = "整理模型",
    val exportedAt: String = "导出时间",
    val summary: String = "整理稿",
    val transcript: String = "原始转写",
    val imageAlt: String = "附件图片",
    val htmlLang: String = "zh-CN",
)

/** 录音时间码：不足一小时为 `mm:ss`，否则为 `h:mm:ss`；负值按 0 处理。 */
fun formatRecordingTimecode(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    else String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}

/**
 * 录音转写文档 HTML 构建器：标题、录制时间、时长、说话人数、整理模型、导出时间、标签、
 * AI 整理稿 Markdown（含公式与图表离线渲染）以及按发言人分组的逐字转写与时间码。
 *
 * PDF 与 PNG 默认使用 [HtmlExportLayout.UNBOUNDED]，与 Android `ExportWebViewRenderer.renderUnbounded`
 * 和桌面 `DesktopExportSnapshotRenderer.renderUnbounded` 的 720 CSS 像素基准宽度匹配。
 */
class RecordingHtmlDocumentBuilder(
    assets: ExportAssets,
    private val labels: RecordingHtmlLabels = RecordingHtmlLabels(),
) {
    private val renderer = StandaloneHtmlExportRenderer(assets)

    fun build(
        document: RecordingHtmlDocument,
        format: SessionExportFormat,
        layout: HtmlExportLayout = HtmlExportLayout.UNBOUNDED,
    ): String = renderer.render(toStandalone(document), format, layout)

    /** 转为纯文档模型，便于宿主追加自定义区块后再渲染。 */
    fun toStandalone(document: RecordingHtmlDocument): StandaloneHtmlDocument = StandaloneHtmlDocument(
        title = document.title,
        metadata = metadata(document),
        tags = document.tags,
        sections = listOfNotNull(
            document.summaryMarkdown?.takeIf(String::isNotBlank)?.let { StandaloneHtmlSection.Markdown(labels.summary, it) },
            groupBySpeaker(document.segments).takeIf { it.isNotEmpty() }?.let { StandaloneHtmlSection.Transcript(labels.transcript, it) },
        ),
        htmlLang = labels.htmlLang,
        bodyClasses = setOf("recording-export"),
        imageAlt = labels.imageAlt,
    )

    /** 元数据行，顺序与纯文本 / Markdown 导出保持一致。 */
    fun metadata(document: RecordingHtmlDocument): List<String> = listOfNotNull(
        "${labels.recordedAt}：${exportTimestamp(document.recordedAt)}",
        "${labels.duration}：${formatRecordingTimecode(document.durationMs)}",
        document.speakerCount?.let { "${labels.speakerCount}：$it" },
        document.modelSummary?.takeIf(String::isNotBlank)?.let { "${labels.model}：$it" },
        document.exportedAt?.let { "${labels.exportedAt}：${exportTimestamp(it)}" },
    )

    companion object {
        /** 相邻且发言人相同的段落合并为一组；发言人名称两端空白不参与比较。 */
        fun groupBySpeaker(segments: List<RecordingHtmlSegment>): List<TranscriptGroup> {
            val groups = mutableListOf<Pair<String?, MutableList<TranscriptEntry>>>()
            segments.filter { it.text.isNotBlank() }.forEach { segment ->
                val speaker = segment.speaker?.trim()?.takeIf(String::isNotEmpty)
                val entry = TranscriptEntry(segment.timestamp, segment.text)
                val last = groups.lastOrNull()
                if (last != null && last.first == speaker) last.second += entry
                else groups += speaker to mutableListOf(entry)
            }
            return groups.map { (speaker, entries) -> TranscriptGroup(speaker, entries.toList()) }
        }
    }
}
