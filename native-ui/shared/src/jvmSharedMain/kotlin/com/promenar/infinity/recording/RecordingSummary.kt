package com.promenar.infinity.recording

import kotlinx.serialization.Serializable

@Serializable
internal enum class RecordingLanguage(val label: String, val instruction: String, val shortLabel: String) {
    Chinese("简体中文", "简体中文", "中文"),
    English("English", "English", "EN"),
    Japanese("日本語", "日本語", "日本語");

    companion object {
        fun fromLocale(tag: String): RecordingLanguage = when (tag.substringBefore('-').substringBefore('_')) {
            "ja" -> Japanese
            "zh" -> Chinese
            else -> English
        }
    }
}

@Serializable
internal data class RecordingDraftBatch(val from: Int, val through: Int, val text: String)

@Serializable
internal data class RecordingSummaryPoint(val speakerId: Int?, val text: String, val sources: List<Long>)

@Serializable
internal data class RecordingSummaryProgress(
    val cursor: Int = 0,
    val points: List<RecordingSummaryPoint> = emptyList(),
    val actions: List<String> = emptyList(),
    val fingerprint: String,
    val overviewCursor: Int = 0,
    val overview: String = "",
    val speakerCursor: Int = 0,
)

internal fun RecordingSession.summaryFingerprint(glossary: String, route: String): String {
    val md = java.security.MessageDigest.getInstance("SHA-256")
    fun put(value: Any?) {
        val bytes = value.toString().toByteArray()
        md.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array())
        md.update(bytes)
    }
    put(route); put(glossary); put(outputLanguage); put(distinguishSpeakers)
    for (segment in segments) { put(segment.startMs); put(segment.endMs); put(segment.speakerId); put(segment.text) }
    for (speaker in speakers) { put(speaker.id); put(speaker.name) }
    return md.digest().joinToString("") { "%02x".format(it) }
}

internal data class RecordingSummaryLabels(
    val summary: String, val speakers: String, val discussion: String, val actions: String, val unnamed: String,
)

internal fun RecordingLanguage.labels() = when (this) {
    RecordingLanguage.Chinese -> RecordingSummaryLabels("摘要", "发言人观点", "讨论要点", "待办", "说话人")
    RecordingLanguage.English -> RecordingSummaryLabels("Summary", "Speakers", "Discussion points", "Next steps", "Speaker")
    RecordingLanguage.Japanese -> RecordingSummaryLabels("概要", "発言者ごとの要点", "議論の要点", "次の対応", "発言者")
}

private val LEADING_MARKDOWN_HEADING_REGEX = Regex("""^#{1,3}\s+\S""")
private val LEADING_REDUNDANT_SUMMARY_HEADING_REGEX = Regex("""^###\s+(?:摘要|Summary|概要)\s*$""")
private val MAJOR_MARKDOWN_HEADING_REGEX = Regex("""^#{1,2}\s+\S""")

/**
 * 综述正文自身已带一级至三级主标题时，不再外包一层 `### 摘要` 造成 H3 压 H1 的层级倒挂。
 */
internal fun recordingOverviewStartsWithHeading(overview: String): Boolean {
    val firstLine = overview.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart() ?: return false
    return LEADING_MARKDOWN_HEADING_REGEX.containsMatchIn(firstLine)
}

/**
 * 兼容展示历史已保存整理稿：若文档开头为 `### 摘要`（或英文/日文同义项）且紧随一级/二级主标题，
 * 渲染期直接去掉多余的 `### 摘要` 行，不修改用户本地磁盘原文件。
 */
internal fun normalizeLeadingRecordingSummaryHeading(markdown: String): String {
    val lines = markdown.lines()
    val firstNonBlank = lines.indexOfFirst { it.isNotBlank() }
    if (firstNonBlank < 0) return markdown
    if (!LEADING_REDUNDANT_SUMMARY_HEADING_REGEX.matches(lines[firstNonBlank].trim())) return markdown
    val nextNonBlank = ((firstNonBlank + 1) until lines.size).firstOrNull { lines[it].isNotBlank() } ?: return markdown
    if (!MAJOR_MARKDOWN_HEADING_REGEX.containsMatchIn(lines[nextNonBlank].trimStart())) return markdown
    return lines.drop(nextNonBlank).joinToString("\n")
}

internal fun renderRecordingSummary(
    item: RecordingSession,
    overview: String,
    points: List<RecordingSummaryPoint>,
    actions: List<String> = emptyList(),
): String = buildString {
    val labels = item.outputLanguage.labels()
    val trimmedOverview = overview.trim()
    if (recordingOverviewStartsWithHeading(trimmedOverview)) {
        append(trimmedOverview)
    } else {
        append("### ").append(labels.summary).append("\n\n").append(trimmedOverview)
    }
    val groups = points.filter { it.text.isNotBlank() }.groupBy { it.speakerId.takeIf { item.distinguishSpeakers } }
    for ((speaker, entries) in groups.filterKeys { it != null }.entries.withIndex()) {
        if (speaker == 0) append("\n\n### ").append(labels.speakers)
        val id = requireNotNull(entries.key)
        val name = item.speakerName(id) { "${labels.unnamed} $it" }
        append("\n\n**").append(name.replace("*", "＊").replace('\n', ' ')).append("**")
        for (entry in entries.value) appendRecordingPoint(entry)
    }
    groups[null]?.let { entries ->
        append("\n\n### ").append(labels.discussion)
        for (entry in entries) appendRecordingPoint(entry)
    }
    if (actions.isNotEmpty()) {
        append("\n\n### ").append(labels.actions)
        actions.forEach { append("\n\n- ").append(it.trim()) }
    }
}

private fun StringBuilder.appendRecordingPoint(point: RecordingSummaryPoint) {
    append("\n\n").append(point.text.trim())
}

private const val RECORDING_SEEK_LINK_PATTERN = """\[[^\]\n]+\]\(recording://seek/\d+\)"""
private val standaloneRecordingSeekLine = Regex("""\s*$RECORDING_SEEK_LINK_PATTERN(?:\s+$RECORDING_SEEK_LINK_PATTERN)*\s*""")

internal fun stripStandaloneRecordingSeekLines(markdown: String): String {
    val lines = markdown.lines()
    val fences = recordingMarkdownFences(lines).iterator()
    var fence = if (fences.hasNext()) fences.next() else null
    val kept = mutableListOf<String>()
    val pendingBlanks = mutableListOf<String>()
    var removedSeekLine = false
    for ((index, line) in lines.withIndex()) {
        while (fence?.end?.let { it < index } == true) fence = if (fences.hasNext()) fences.next() else null
        val insideFence = fence?.let { index >= it.start } == true
        if (!insideFence && standaloneRecordingSeekLine.matches(line)) {
            removedSeekLine = true
            continue
        }
        if (!insideFence && line.isBlank()) {
            pendingBlanks += line
            continue
        }
        // 只压缩删除时间戳行所影响的空行，保留正文和代码围栏原有的排版。
        if (kept.isNotEmpty()) {
            if (removedSeekLine && pendingBlanks.isNotEmpty()) kept += ""
            else kept.addAll(pendingBlanks)
        }
        pendingBlanks.clear()
        removedSeekLine = false
        kept += line
    }
    return kept.joinToString("\n")
}

internal fun recordingLanguageMatches(language: RecordingLanguage, text: String): Boolean {
    val cleaned = recordingNaturalLanguage(text)
    val letters = cleaned.ifBlank { text }.filter(Char::isLetter)
    if (letters.isEmpty()) return false
    val han = letters.count { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
    val kana = letters.count {
        Character.UnicodeScript.of(it.code) in setOf(Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA)
    }
    val cjk = han + kana
    val latin = letters.count { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
    return when (language) {
        RecordingLanguage.Chinese -> han >= 2 && han * 2 >= letters.length && kana == 0
        RecordingLanguage.English -> latin >= letters.length * .8
        RecordingLanguage.Japanese -> cjk >= 2 && cjk * 2 >= letters.length
    }
}

private val recordingInlineCode = Regex("""(`+)[^\n]*?\1""")
private val recordingBlockMath = Regex("""\$\$[\s\S]*?\$\$""")
private val recordingInlineMath = Regex("""(?<![\\$])\$(?!\$)[^$\n]+?\$""")
private val recordingLinkTarget = Regex("""\]\([^)\n]*\)""")

private fun recordingNaturalLanguage(text: String): String {
    val lines = text.lines()
    val prose = buildString {
        var from = 0
        for (fence in recordingMarkdownFences(lines)) {
            for (index in from until fence.start) appendLine(lines[index])
            from = fence.end?.plus(1) ?: lines.size
        }
        for (index in from until lines.size) appendLine(lines[index])
    }
    return recordingLinkTarget.replace(
        recordingInlineMath.replace(recordingBlockMath.replace(recordingInlineCode.replace(prose, " "), " "), " "), "]",
    )
}
