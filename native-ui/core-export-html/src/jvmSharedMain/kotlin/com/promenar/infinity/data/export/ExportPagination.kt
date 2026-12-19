package com.promenar.infinity.data.export

/**
 * 不限页高的 PDF 分页：超过标准页高的完整块（大图、宽表、长图表）合并为一张加长页，
 * 其余内容按 [splitExportPdfHeight] 的标准页高规则分页。
 */
fun splitUnboundedExportPdfHeight(height: Int, blocks: List<ExportSlice>, pageHeight: Int): List<ExportSlice> {
    require(height > 0 && pageHeight > 0)
    val visible = blocks.map { ExportSlice(it.top.coerceIn(0, height), it.bottom.coerceIn(0, height)) }.filter { it.height > 0 }
    val expanded = mutableListOf<ExportSlice>()
    visible.filter { it.height > pageHeight }.sortedBy { it.top }.forEach { slice ->
        val previous = expanded.lastOrNull()
        if (previous != null && slice.top < previous.bottom) {
            expanded[expanded.lastIndex] = previous.copy(bottom = maxOf(previous.bottom, slice.bottom))
        } else {
            expanded.add(slice)
        }
    }
    return buildList {
        var top = 0
        fun appendStandardPages(bottom: Int) {
            if (bottom <= top) return
            val contained = visible.filter { it.top >= top && it.bottom <= bottom }
                .map { ExportSlice(it.top - top, it.bottom - top) }
            addAll(splitExportPdfHeight(bottom - top, contained, pageHeight).map { ExportSlice(it.top + top, it.bottom + top) })
        }
        expanded.forEach { block ->
            appendStandardPages(block.top)
            add(block)
            top = block.bottom
        }
        appendStandardPages(height)
    }
}
