package com.promenar.infinity.ui.rag

internal data class DocFlowPart(val start: Int, val title: String, val level: Int, val raw: String)

private val headingPattern = Regex("""^ {0,3}(#{1,6})[ \t]+(.+)$""")
private val closingMarks = Regex("""[ \t]+#+$""")
private val fencePattern = Regex("""^ {0,3}(`{3,}|~{3,})(.*)$""")
private val itemPattern = Regex("""^[ \t]*(?:[-+*]|\d{1,9}[.)])[ \t]+.*$""")

/** 按源码 UTF-16 坐标记录每段的起点。跳转与编辑都不依赖标题是否唯一。 */
private val documentScope = Regex("""(?m)^(?: {0,3}\[[^\n\]]+\]:|<(?i:table|details|div|pre)\b|\$\$\s*$)""")

internal fun docFlowParts(text: String): List<DocFlowPart> {
    // 引用式链接、跨段数学块和 HTML 需要共享解析环境。
    if (text.length <= MAX_PREVIEW_CONTENT_LENGTH && documentScope.containsMatchIn(text)) {
        return listOf(DocFlowPart(0, "", 0, text))
    }
    val result = mutableListOf<DocFlowPart>()
    var begin = -1
    var end = 0
    var fence = ""
    var list = false
    var blank = false
    fun flush() {
        if (begin >= 0) {
            var i = begin
            while (i < end) {
                var limit = minOf(i + MAX_PREVIEW_CONTENT_LENGTH, end)
                if (limit < end && text[limit].isLowSurrogate()) limit--
                result += DocFlowPart(i, "", 0, text.substring(i, limit))
                i = limit
            }
        }
        begin = -1
        list = false
        blank = false
    }
    var start = 0
    while (start < text.length) {
        val eol = text.indexOfAny(charArrayOf('\r', '\n'), start).let { if (it < 0) text.length else it }
        val right = if (eol > start && text[eol - 1] == '\r') eol - 1 else eol
        val line = text.substring(start, right)
        val marker = fencePattern.matchEntire(line)
        if (fence.isNotEmpty()) {
            end = right
            val token = marker?.groupValues?.get(1).orEmpty()
            if (token.startsWith(fence) && marker?.groupValues?.get(2).isNullOrBlank()) {
                fence = ""
                flush()
            }
        } else if (marker != null) {
            flush()
            begin = start
            end = right
            fence = marker.groupValues[1]
        } else if (line.isBlank()) {
            blank = true
        } else {
            val heading = headingPattern.matchEntire(line)
            val title = heading?.groupValues?.get(2)?.replace(closingMarks, "")?.trim().orEmpty()
            if (heading != null && title.isNotEmpty() && line.length <= MAX_PREVIEW_CONTENT_LENGTH) {
                flush()
                result += DocFlowPart(start, title, heading.groupValues[1].length, line)
            } else {
                val item = itemPattern.matches(line)
                if (blank && !(list && (item || line.startsWith("  ") || line.startsWith('\t')))) flush()
                if (begin < 0) begin = start
                list = list || item
                end = right
                blank = false
            }
        }
        start = eol + if (text.getOrNull(eol) == '\r' && text.getOrNull(eol + 1) == '\n') 2 else 1
    }
    flush()
    return result.ifEmpty { listOf(DocFlowPart(0, "", 0, "")) }
}
