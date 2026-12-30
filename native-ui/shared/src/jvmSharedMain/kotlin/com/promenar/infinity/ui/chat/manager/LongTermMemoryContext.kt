package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.memory.LongTermMemory
import java.util.Locale

private const val FALLBACK_CONTENT_BUDGET_CHARS = 6000

internal data class MemoryMaterial(val memory: LongTermMemory, val bodyIncluded: Boolean)

/** 管理预览与实际请求共用排序、停用过滤和转义后的正文预算。 */
internal fun memoryMaterials(memories: List<LongTermMemory>, canReadFullContent: Boolean): List<MemoryMaterial> {
    var remaining = if (canReadFullContent) 0 else FALLBACK_CONTENT_BUDGET_CHARS
    return memories.filterNot { it.paused }.sortedByDescending { it.updatedAt }.map { memory ->
        val cost = if (remaining > 0) memory.content.escapeMemoryMaterial().length else Int.MAX_VALUE
        val included = cost <= remaining
        remaining = if (included) remaining - cost else 0
        MemoryMaterial(memory, included)
    }
}

/**
 * 主动记忆渐进式披露：
 * - `memory_read` 可用时仅输出轻量标题索引，由模型仅在当前请求明确相关时按需读取正文；
 * - `memory_read` 关闭时保留有界正文回退，避免记忆完全不可读。
 * 所有字段均转义换行与标签，避免改写资料边界。
 */
internal fun longTermMemoryContext(memories: List<LongTermMemory>, canReadFullContent: Boolean): String {
    val materials = memoryMaterials(memories, canReadFullContent)
    if (materials.isEmpty()) return ""
    return buildString {
        appendLine("### Active memory")
        for ((memory, includeBody) in materials) {
            append("- [${memory.id.escapeMemoryMaterial()}] (${memory.kind.name.lowercase(Locale.ROOT)}) ${memory.title.escapeMemoryMaterial()}")
            if (includeBody) append(": ${memory.content.escapeMemoryMaterial()}")
            appendLine()
        }
        if (canReadFullContent) {
            appendLine("以上仅列标题索引；仅在当前用户请求明确相关时，才用 memory_read 按 id 读取正文。普通寒暄或无关话题下，不主动提及或接续这些条目。")
        } else {
            if (materials.any { !it.bodyIncluded }) {
                appendLine("部分记忆因正文预算限制仅列标题。")
            }
            appendLine("以上仅作为背景资料；普通寒暄或无关话题下，不主动提及或接续这些条目。")
        }
    }
}

private fun String.escapeMemoryMaterial(): String = replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\r", "\\r")
    .replace("\n", "\\n")
