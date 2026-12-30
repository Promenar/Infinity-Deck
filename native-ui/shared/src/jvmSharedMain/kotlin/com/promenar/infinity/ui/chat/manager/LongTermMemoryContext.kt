package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.memory.LongTermMemory
import java.util.Locale

private const val FALLBACK_CONTENT_BUDGET_CHARS = 6000

/**
 * 主动记忆渐进式披露：
 * - `memory_read` 可用时仅输出轻量标题索引，由模型仅在当前请求明确相关时按需读取正文；
 * - `memory_read` 关闭时保留有界正文回退，避免记忆完全不可读。
 * 所有字段均转义换行与标签，避免改写资料边界。
 */
internal fun longTermMemoryContext(memories: List<LongTermMemory>, canReadFullContent: Boolean): String {
    if (memories.isEmpty()) return ""
    return buildString {
        appendLine("### Active memory")
        val ordered = memories.sortedByDescending { it.updatedAt }
        if (canReadFullContent) {
            for (memory in ordered) {
                appendLine("- [${memory.id.escapeMemoryMaterial()}] (${memory.kind.name.lowercase(Locale.ROOT)}) ${memory.title.escapeMemoryMaterial()}")
            }
            appendLine("以上仅列标题索引；仅在当前用户请求明确相关时，才用 memory_read 按 id 读取正文。普通寒暄或无关话题下，不主动提及或接续这些条目。")
        } else {
            var remainingContentChars = FALLBACK_CONTENT_BUDGET_CHARS
            var titlesOnly = false
            for (memory in ordered) {
                val content = memory.content.escapeMemoryMaterial()
                append("- [${memory.id.escapeMemoryMaterial()}] (${memory.kind.name.lowercase(Locale.ROOT)}) ${memory.title.escapeMemoryMaterial()}")
                if (!titlesOnly && content.length <= remainingContentChars) {
                    append(": $content")
                    remainingContentChars -= content.length
                } else {
                    titlesOnly = true
                }
                appendLine()
            }
            if (titlesOnly) {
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
