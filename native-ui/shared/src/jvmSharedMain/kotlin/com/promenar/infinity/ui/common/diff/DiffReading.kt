package com.promenar.infinity.ui.common.diff

/** 列表项：统一视图的一行、并排视图的一行，或一个尚未展开的折叠区段。 */
internal sealed interface DiffListItem {
    val key: String
    val contentType: Int

    data class Unified(val line: NumberedDiffLine, override val key: String) : DiffListItem {
        override val contentType: Int get() = 0
    }

    data class Paired(val row: SideBySideRow, override val key: String) : DiffListItem {
        override val contentType: Int get() = 1
    }

    data class Fold(val segmentIndex: Int, val hiddenCount: Int) : DiffListItem {
        override val key: String get() = "fold-$segmentIndex"
        override val contentType: Int get() = 2
    }

    /** 内容未保存的未变更区段（见 [OmittedDiffSegment]），不可展开。 */
    data class Omitted(val segmentIndex: Int, val lineCount: Int?) : DiffListItem {
        override val key: String get() = "omitted-$segmentIndex"
        override val contentType: Int get() = 3
    }
}

internal fun buildDiffItems(
    segments: List<DiffSegment>,
    pairedSegments: List<List<SideBySideRow>>?,
    expanded: Set<Int>,
): List<DiffListItem> = buildList {
    segments.forEachIndexed { segmentIndex, segment ->
        if (segment is DiffSegment.Folded) {
            add(DiffListItem.Fold(segmentIndex, segment.lines.size))
            if (segmentIndex !in expanded) return@forEachIndexed
        }
        when {
            segment is OmittedDiffSegment -> add(DiffListItem.Omitted(segmentIndex, segment.lineCount))
            pairedSegments != null -> pairedSegments[segmentIndex].forEachIndexed { index, row ->
                add(DiffListItem.Paired(row, "pair-$segmentIndex-$index"))
            }
            else -> segment.lines.forEachIndexed { index, line ->
                add(DiffListItem.Unified(line, "line-$segmentIndex-$index"))
            }
        }
    }
}

internal val DiffListItem.anchor: NumberedDiffLine?
    get() = when (this) {
        is DiffListItem.Unified -> line
        is DiffListItem.Paired -> row.new ?: row.old
        else -> null
    }

internal val DiffListItem.lineNumber: Int?
    get() = anchor?.let { it.newLineNumber ?: it.oldLineNumber }

internal fun List<DiffListItem>.changeStarts(): List<Int> = buildList {
    var editing = false
    this@changeStarts.forEachIndexed { index, item ->
        val changed = item.anchor?.kind?.let { it != DiffLineKind.CONTEXT } == true
        if (changed && !editing) add(index)
        editing = changed
    }
}

internal data class DiffSlice(val lines: List<NumberedDiffLine>, val before: Int?, val after: Int?)

/** 限定在单个实际区段内，优先展示连续修改最多的一处，同等长度时优先同时增删。 */
internal fun FileDiffContent.Lines.previewSlice(): DiffSlice? {
    var score = 0
    var bestSegment = -1
    var first = 0
    var end = 0
    segments.forEachIndexed { index, segment ->
        val block = segment.lines
        var i = 0
        while (i < block.size) {
            if (block[i].kind == DiffLineKind.CONTEXT) {
                i++
                continue
            }
            val start = i
            var mixed = false
            while (i < block.size && block[i].kind != DiffLineKind.CONTEXT) {
                if (block[i].kind != block[start].kind) mixed = true
                i++
            }
            val weight = minOf(8, i - start) * 2 + if (mixed) 1 else 0
            if (weight > score) {
                score = weight
                bestSegment = index
                first = (start - 1).coerceAtLeast(0)
                end = minOf(start + 8, i) + if (i < block.size && i - start <= 8) 1 else 0
            }
        }
    }
    if (bestSegment < 0) return null
    val block = segments[bestSegment].lines
    fun omitted(indices: IntRange, remainder: Int): Int? {
        var count = remainder.toLong()
        for (index in indices) {
            val segment = segments[index]
            count += if (segment is OmittedDiffSegment) segment.lineCount ?: return null else segment.lines.size
        }
        return count.takeIf { it <= Int.MAX_VALUE }?.toInt()
    }
    return DiffSlice(
        block.subList(first, end),
        omitted(0 until bestSegment, first),
        omitted(bestSegment + 1 until segments.size, block.size - end),
    )
}

internal fun List<NumberedDiffLine>.patchText(): String = joinToString("\n") {
    val prefix = when (it.kind) {
        DiffLineKind.CONTEXT -> " "
        DiffLineKind.ADDED -> "+"
        DiffLineKind.REMOVED -> "-"
    }
    prefix + it.content + if (it.missingFinalNewline) "\n\\ No newline at end of file" else ""
}

/** 缺失的上下文不补全，保留各已存区段的真实起始行号。 */
internal fun FileDiffContent.Lines.patchText(): String {
    if (hasCompleteSource) return lines.patchText()
    var old = 1
    var new = 1
    return buildList {
        for (segment in segments) {
            if (segment !is DiffSegment.Shown) continue
            val oldCount = segment.lines.count { it.oldLineNumber != null }
            val newCount = segment.lines.count { it.newLineNumber != null }
            val oldFirst = segment.lines.firstNotNullOfOrNull { it.oldLineNumber }
            val newFirst = segment.lines.firstNotNullOfOrNull { it.newLineNumber }
            // 纯新增或删除时，空侧的起点由另一侧与上个区段之间的公共间隔推算。
            val gap = oldFirst?.minus(old) ?: newFirst?.minus(new) ?: 0
            old = oldFirst ?: old + gap
            new = newFirst ?: new + gap
            val oldStart = if (oldCount == 0) old - 1 else old
            val newStart = if (newCount == 0) new - 1 else new
            add("@@ -$oldStart,$oldCount +$newStart,$newCount @@")
            add(segment.lines.patchText())
            old += oldCount
            new += newCount
        }
    }.joinToString("\n")
}
