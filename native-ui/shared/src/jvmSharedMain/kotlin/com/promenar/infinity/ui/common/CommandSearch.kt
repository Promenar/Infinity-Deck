package com.promenar.infinity.ui.common

import androidx.compose.ui.graphics.vector.ImageVector

enum class QuickKind { Chat, Room, Panel, Action }

data class QuickItem(
    val id: String,
    val title: String,
    val hint: String,
    val kind: QuickKind,
    val aliases: String = "",
    val icon: ImageVector? = null,
    val excerpt: String = "",
    val updatedAt: Long = 0L,
)

/** 空输入只取少量历史。输入后先匹配完整目录，同分保持置顶和更新时间顺序。 */
fun searchCommands(items: List<QuickItem>, query: String): List<QuickItem> {
    val phrase = query.trim()
    if (phrase.isEmpty()) {
        var chats = 0
        var rooms = 0
        return items.filter {
            when (it.kind) {
                QuickKind.Chat -> ++chats <= 4
                QuickKind.Room -> ++rooms <= 3
                else -> true
            }
        }
    }
    val terms = phrase.split(commandSpaces)
    val buckets = Array(4) { mutableListOf<QuickItem>() }
    for (item in items) {
        if (!terms.all { part -> item.title.contains(part, true) ||
                item.hint.contains(part, true) || item.aliases.contains(part, true) ||
                item.excerpt.contains(part, true) }) continue
        val score = when {
            item.title.equals(phrase, true) || item.aliases.equals(phrase, true) -> 0
            item.title.startsWith(phrase, true) -> 1
            item.title.contains(phrase, true) -> 2
            else -> 3
        }
        buckets[score].add(item)
    }
    return buckets.flatMap { it }
}

fun nextCommandIndex(index: Int, delta: Int, size: Int): Int =
    if (size == 0) -1 else Math.floorMod(index + delta, size)

fun selectedCommandIndex(items: List<QuickItem>, id: String?): Int =
    if (items.isEmpty()) -1 else items.indexOfFirst { it.id == id }.coerceAtLeast(0)

/** 分组跟随首项命中顺序，保留各组内的相关度与原始身份。 */
internal fun groupedCommandMatches(items: List<QuickItem>, query: String): List<QuickItem> =
    searchCommands(items, query).groupBy { it.kind }.values.flatten()

internal val commandSpaces = Regex("\\s+")

/** 只为进入视口的行截取一段消息，检索仍覆盖完整的最近一条消息。 */
internal fun commandExcerpt(text: String, query: String): String {
    if (text.isBlank()) return ""
    val hit = if (query.isBlank()) 0 else query.trim().split(commandSpaces)
        .map { text.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
    var from = (hit - 4).coerceAtLeast(0)
    if (from > 0 && text[from].isLowSurrogate()) from--
    var end = (from + 160).coerceAtMost(text.length)
    if (text[end - 1].isHighSurrogate()) end--
    val snippet = text.substring(from, end).replace(commandSpaces, " ").trim()
    return (if (from > 0) "…" else "") + snippet + (if (end < text.length) "…" else "")
}
