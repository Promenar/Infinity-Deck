package com.promenar.infinity.desktop.ui

import androidx.compose.ui.graphics.vector.ImageVector

internal enum class QuickKind { Chat, Room, Panel, Action }

internal data class QuickItem(
    val id: String,
    val title: String,
    val hint: String,
    val kind: QuickKind,
    val aliases: String = "",
    val icon: ImageVector? = null,
)

/** 空输入只取少量历史。输入后先匹配完整目录，同分保持置顶和更新时间顺序。 */
internal fun searchCommands(items: List<QuickItem>, query: String): List<QuickItem> {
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
    val terms = phrase.split(Regex("\\s+"))
    val buckets = Array(4) { mutableListOf<QuickItem>() }
    for (item in items) {
        if (!terms.all { part -> item.title.contains(part, true) ||
                item.hint.contains(part, true) || item.aliases.contains(part, true) }) continue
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

internal fun nextCommandIndex(index: Int, delta: Int, size: Int): Int =
    if (size == 0) -1 else Math.floorMod(index + delta, size)

internal fun selectedCommandIndex(items: List<QuickItem>, id: String?): Int =
    if (items.isEmpty()) -1 else items.indexOfFirst { it.id == id }.coerceAtLeast(0)
