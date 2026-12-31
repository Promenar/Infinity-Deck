package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole

internal class ChatDirectoryIndex(
    val turns: List<DirectoryTurn>,
    val numbers: Map<String, Int>,
    val indexById: Map<String, Int>,
    val lengths: List<Int>,
)

/** 使用执行记录的归属规则。只引用已提交的提问和回答，不拼接工具、保密数据或思考。 */
internal fun chatDirectoryIndex(messages: List<Message>): ChatDirectoryIndex {
    val owners = ExecutionTurns()
    val numbers = LinkedHashMap<String, Int>()
    val turns = ArrayList<DirectoryTurn>()
    val replies = ArrayList<MutableList<String>>()
    val byId = HashMap<String, Int>()
    val lengths = ArrayList<Int>()
    for (message in messages) {
        if (!message.isExecutionMessage()) continue
        val anchor = owners.accept(message) ?: continue
        val index = anchor.number - 1
        byId[message.id] = index
        when (message.role) {
            MessageRole.USER -> {
                val answers = mutableListOf<String>()
                replies.add(answers)
                turns.add(DirectoryTurn(message.id, message.content, answers))
                numbers[message.id] = anchor.number
                lengths.add(message.content.length)
            }
            MessageRole.ASSISTANT -> if (message.content.isNotEmpty()) {
                val text = stripToolArtifacts(message.content)
                if (text.isEmpty()) continue
                replies[index].add(text)
                lengths[index] = (lengths[index].toLong() + text.length).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            else -> Unit
        }
    }
    return ChatDirectoryIndex(turns, numbers, byId, lengths)
}

internal fun directoryTarget(key: String, keys: List<String>, leading: Int): Int? =
    keys.indexOf(key).takeIf { it >= 0 }?.plus(leading)

internal data class ReadingAnchor(val key: String, val scrollOffset: Int, val pendingKey: String? = null) {
    fun resolve(keys: List<String>, leading: Int, slots: List<DirectorySlot>): Pair<Int, Int>? {
        if (pendingKey != null) {
            slots.firstOrNull { it.item.key == pendingKey }?.let { return it.position to scrollOffset }
        }
        return directoryTarget(key, keys, leading)?.let { it to if (pendingKey == null) scrollOffset else 0 }
    }
}
internal data class DirectorySlot(val item: DirectoryPending, val position: Int)
