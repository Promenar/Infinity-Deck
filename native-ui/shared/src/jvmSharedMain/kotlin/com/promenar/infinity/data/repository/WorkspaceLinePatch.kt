package com.promenar.infinity.data.repository

import com.promenar.infinity.domain.repository.PatchError
import com.promenar.infinity.domain.repository.PatchOperation

internal sealed interface WorkspaceLinePatchResult {
    data class Applied(val content: String) : WorkspaceLinePatchResult
    data class Rejected(val error: PatchError) : WorkspaceLinePatchResult
}

/** 所有操作均引用同一份原文，整批验证通过后才生成结果。 */
internal fun applyWorkspaceLinePatch(
    content: String,
    operations: List<PatchOperation>,
    fileUuid: String,
): WorkspaceLinePatchResult {
    val original = workspaceTextLines(content)
    val hasAnchors = operations.any { it.action == "replace_text" }
    // 既有行补丁统一输出 LF。含锚点的批次必须在原始字符上搜索，保留未改动的行分隔符。
    val source = if (hasAnchors) content else original.joinToString("\n")
    val starts = lineStarts(source, original)
    fun reject(code: String, message: String, index: Int, suggestion: String? = null) =
        WorkspaceLinePatchResult.Rejected(PatchError(
            code = code,
            message = message,
            operationIndex = index,
            fileUuid = fileUuid,
            totalLines = if (code == "INVALID_ACTION") null else original.size,
            suggestion = suggestion,
        ))

    fun outOfRange(operation: PatchOperation, index: Int) = reject(
        "LINE_OUT_OF_RANGE",
        "操作 ${operation.action} 超出文件行数（共 ${original.size} 行）。",
        index,
        "请先读取当前文件内容后重试。",
    )

    val edits = mutableListOf<OriginalTextEdit>()
    operations.forEachIndexed { index, operation ->
        val edit = when (operation.action) {
            "replace_lines", "delete_lines" -> {
                val first = operation.startLine
                val last = operation.endLine
                if (first == null || last == null || first < 1 || last < first || last > original.size) {
                    return outOfRange(operation, index)
                }
                val expected = operation.expectedContent
                if (expected != null) {
                    val selected = original.subList(first - 1, last)
                    if (selected.joinToString("\n") != expected) {
                        val actual = previewLines(selected)
                        val relocated = uniqueLineContext(original, expected)
                        return reject(
                            "CONTEXT_MISMATCH",
                            "patch 上下文与当前文件不一致。第 $first–$last 行的实际原文片段：\n$actual",
                            index,
                            if (relocated == null) "请重新读取文件后生成补丁。"
                            else "精确原文当前唯一位于${relocated.lineLabel()}，请使用该区间重试。",
                        )
                    }
                }
                val replacement = if (operation.action == "delete_lines") "" else lineReplacement(operation.newContent)
                OriginalTextEdit(starts[first - 1], starts[last], replacement, index, lineEdit = true)
            }
            "insert_after" -> {
                val after = operation.afterLine
                if (after == null || after !in 0..original.size) return outOfRange(operation, index)
                OriginalTextEdit(starts[after], starts[after], lineReplacement(operation.newContent), index, lineEdit = true)
            }
            "replace_text" -> {
                val expected = operation.expectedContent
                if (expected.isNullOrEmpty()) return reject("EMPTY_EXPECTED_CONTENT", "replace_text 必须提供非空的 expectedContent。", index)
                val replacement = operation.newContent
                    ?: return reject("MISSING_NEW_CONTENT", "replace_text 必须提供 newContent，删除时可传空字符串。", index)
                val first = operation.startLine ?: 1
                val last = operation.endLine ?: original.size
                if ((operation.startLine != null || operation.endLine != null) &&
                    (first < 1 || last < first || last > original.size)
                ) return outOfRange(operation, index)
                val from = starts[first - 1]
                val until = if (last == 0) 0 else starts[last - 1] + original[last - 1].length
                val matches = textMatches(source, expected, from, until)
                if (matches.isEmpty()) {
                    val outside = if (from > 0 || until < source.length) textMatches(source, expected, 0, source.length) else emptyList()
                    val searchRange = if (last == 0) "文件为空" else "已搜索${(first..last).lineLabel()}"
                    return reject(
                        "TEXT_NOT_FOUND", "expectedContent 精确匹配 0 处（$searchRange）。", index,
                        if (outside.isEmpty()) "请用 read_file 核对原文与换行。"
                        else "搜索范围外的候选：${matchLabels(outside, expected.length, starts)}。",
                    )
                }
                if (matches.size > 1) {
                    return reject(
                        "AMBIGUOUS_TEXT_MATCH", "expectedContent 匹配多处，候选：${matchLabels(matches, expected.length, starts)}。", index,
                        "请扩大 expectedContent 的上下文，或用 startLine / endLine 缩小搜索范围。",
                    )
                }
                val match = matches.single()
                OriginalTextEdit(match, match + expected.length, replacement, index, lineEdit = false)
            }
            else -> return reject("INVALID_ACTION", "未知的 patch 操作类型: ${operation.action}", index)
        }
        edits += edit
    }

    // 同起点的插入先于替换。所有行编辑覆盖原行及其后置分隔符，末行有一个虚拟分隔符。
    val ordered = edits.sortedWith(compareBy<OriginalTextEdit> { it.start }.thenBy { it.end })
    val output = StringBuilder()
    var cursor = 0
    var trailingSeparator = 0
    var previous: OriginalTextEdit? = null
    fun appendOriginal(until: Int) {
        if (until <= cursor) return
        output.append(source, cursor, minOf(until, source.length))
        trailingSeparator = when {
            until > source.length -> { output.append('\n'); 1 }
            starts.binarySearch(until) < 0 -> 0
            source[until - 1] == '\n' && until - cursor >= 2 && source[until - 2] == '\r' -> 2
            else -> 1
        }
    }
    for (edit in ordered) {
        val duplicateInsertion = edit.start == edit.end && previous?.let {
            it.start == it.end && it.start == edit.start
        } == true
        if (edit.start < cursor || duplicateInsertion) {
            return reject(
                "OVERLAPPING_OPERATIONS",
                if (duplicateInsertion) "同一坐标存在多个插入操作，已拒绝整批修改。" else "patch 操作坐标重叠，已拒绝整批修改。",
                edit.operationIndex,
                if (duplicateInsertion) null else "请合并重叠操作并基于同一原始文件坐标重试。",
            )
        }
        appendOriginal(edit.start)
        if (edit.replacement.isNotEmpty()) {
            output.append(edit.replacement)
            trailingSeparator = if (edit.lineEdit) 1 else 0
        }
        cursor = edit.end
        previous = edit
    }
    appendOriginal(starts.last())
    output.setLength(output.length - trailingSeparator)
    return WorkspaceLinePatchResult.Applied(output.toString())
}

/** 最后一个坐标位于虚拟末行分隔符之后。空文件的唯一坐标为 0。 */
private fun lineStarts(source: String, lines: List<String>): IntArray {
    val starts = IntArray(lines.size + 1)
    for (index in lines.indices) {
        val end = starts[index] + lines[index].length
        starts[index + 1] = if (end + 1 < source.length && source[end] == '\r' && source[end + 1] == '\n') end + 2 else end + 1
    }
    return starts
}

private fun lineReplacement(content: String?): String =
    workspaceTextLines(content.orEmpty()).joinToString("\n").let { if (content.isNullOrEmpty()) "" else "$it\n" }

private fun previewLines(lines: List<String>): String = buildString {
    val limit = 320
    for ((index, line) in lines.withIndex()) {
        if (index > 0 && length < limit) append('\n')
        val available = limit - length
        append(line, 0, minOf(line.length, available))
        if (line.length > available || (length == limit && index < lines.lastIndex)) {
            append('…')
            break
        }
    }
}

private fun uniqueLineContext(lines: List<String>, expected: String): IntRange? {
    val context = expected.split('\n')
    var match: IntRange? = null
    for (start in 0..lines.size - context.size) {
        if (lines.subList(start, start + context.size) != context) continue
        if (match != null) return null
        match = (start + 1)..(start + context.size)
    }
    return match
}

private const val MATCH_HINT_LIMIT = 5

private fun textMatches(source: String, expected: String, from: Int, until: Int): List<Int> = buildList {
    var next = from
    while (size <= MATCH_HINT_LIMIT && next <= until - expected.length) {
        val match = source.indexOf(expected, startIndex = next)
        if (match < 0 || match > until - expected.length) break
        add(match)
        next = match + 1
    }
}

private fun matchLabels(matches: List<Int>, length: Int, starts: IntArray): String =
    matches.take(MATCH_HINT_LIMIT).joinToString("、", postfix = if (matches.size > MATCH_HINT_LIMIT) "等" else "") { start ->
        (lineAt(starts, start)..lineAt(starts, start + length - 1)).lineLabel()
    }

private fun lineAt(starts: IntArray, offset: Int): Int {
    val index = starts.binarySearch(offset)
    return if (index >= 0) index + 1 else -index - 1
}

private fun IntRange.lineLabel(): String = if (first == last) "第 $first 行" else "第 $first–$last 行"

private data class OriginalTextEdit(
    val start: Int,
    val end: Int,
    val replacement: String,
    val operationIndex: Int,
    val lineEdit: Boolean,
)
