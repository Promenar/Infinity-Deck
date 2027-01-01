package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole

private data class StripToolArtifactsCacheKey(
    val messageId: String,
    val length: Int,
    val contentHash: Int,
)

private class StripToolArtifactsCacheEntry(
    val raw: String,
    val stripped: String,
)

private object StripToolArtifactsCache {
    private const val MAX_ENTRIES = 512
    private val lock = Any()
    private val lru = object : LinkedHashMap<StripToolArtifactsCacheKey, StripToolArtifactsCacheEntry>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<StripToolArtifactsCacheKey, StripToolArtifactsCacheEntry>?): Boolean =
            size > MAX_ENTRIES
    }

    fun getOrStrip(messageId: String, content: String): String {
        val key = StripToolArtifactsCacheKey(messageId, content.length, content.hashCode())
        synchronized(lock) {
            lru[key]?.takeIf { it.raw == content }?.let { return it.stripped }
        }
        val stripped = stripToolArtifacts(content)
        synchronized(lock) {
            lru[key] = StripToolArtifactsCacheEntry(raw = content, stripped = stripped)
        }
        return stripped
    }
}

internal class ChatDirectoryIndex(
    val turns: List<DirectoryTurn>,
    val numbers: Map<String, Int>,
    val indexById: Map<String, Int>,
    val lengths: List<Int>,
    internal val answerIdsByTurn: List<List<String>> = emptyList(),
)

/** 使用执行记录的归属规则。只引用已提交的提问和回答，不拼接工具、保密数据或思考。 */
internal fun chatDirectoryIndex(messages: List<Message>): ChatDirectoryIndex {
    val owners = ExecutionTurns()
    val numbers = LinkedHashMap<String, Int>()
    val turns = ArrayList<DirectoryTurn>()
    val replies = ArrayList<MutableList<String>>()
    val replyIds = ArrayList<MutableList<String>>()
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
                replyIds.add(mutableListOf())
                turns.add(DirectoryTurn(message.id, message.content, answers))
                numbers[message.id] = anchor.number
                lengths.add(message.content.length)
            }
            MessageRole.ASSISTANT -> if (message.content.isNotEmpty()) {
                val text = StripToolArtifactsCache.getOrStrip(message.id, message.content)
                if (text.isEmpty()) continue
                replies[index].add(text)
                replyIds[index].add(message.id)
                lengths[index] = (lengths[index].toLong() + text.length).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            else -> Unit
        }
    }
    return ChatDirectoryIndex(turns, numbers, byId, lengths, replyIds)
}

/** 判定目录消息列表是否仅为原 ID 序列保持不变或纯粹在末尾追加（流式尾部增长）。 */
internal fun isDirectoryTailGrowthOnly(previousIds: List<String>, nextIds: List<String>): Boolean {
    if (nextIds.size < previousIds.size) return false
    for (i in previousIds.indices) {
        if (previousIds[i] != nextIds[i]) return false
    }
    return true
}

/**
 * 在 ID 集合收缩或变更时同步按剩余有效 ID 在 O(turns + answers) 内裁剪旧索引：
 * 移除已不存在的轮次与被替换/删除的回答正文，严格守住“替换中回答禁复用”契约，再等待后台重算原子替换。
 */
internal fun ChatDirectoryIndex.pruneToValidMessageIds(validIds: Set<String>): ChatDirectoryIndex {
    if (turns.isEmpty()) return this
    if (validIds.isEmpty()) return chatDirectoryIndex(emptyList())
    val nextTurns = ArrayList<DirectoryTurn>(turns.size)
    val nextNumbers = LinkedHashMap<String, Int>(turns.size)
    val nextLengths = ArrayList<Int>(turns.size)
    val nextAnswerIds = ArrayList<List<String>>(turns.size)
    val oldToNewTurn = HashMap<Int, Int>(turns.size)

    for (oldIdx in turns.indices) {
        val turn = turns[oldIdx]
        if (turn.key !in validIds) continue
        val newIdx = nextTurns.size
        oldToNewTurn[oldIdx] = newIdx
        val recordedAnswerIds = answerIdsByTurn.getOrNull(oldIdx)
        val keptAnswers: List<String>
        val keptAnswerIds: List<String>
        if (recordedAnswerIds != null && recordedAnswerIds.size == turn.answers.size) {
            val filteredAnswers = ArrayList<String>(turn.answers.size)
            val filteredIds = ArrayList<String>(recordedAnswerIds.size)
            for (j in turn.answers.indices) {
                val aid = recordedAnswerIds[j]
                if (aid in validIds) {
                    filteredAnswers.add(turn.answers[j])
                    filteredIds.add(aid)
                }
            }
            keptAnswers = filteredAnswers
            keptAnswerIds = filteredIds
        } else {
            // 缺少逐条回答 ID 归属时保守清空回答，绝不复用可能处于替换中的旧回答。
            keptAnswers = emptyList()
            keptAnswerIds = emptyList()
        }
        var turnLength = turn.question.length.toLong()
        for (answer in keptAnswers) {
            turnLength += answer.length
        }
        nextTurns.add(DirectoryTurn(turn.key, turn.question, keptAnswers))
        nextNumbers[turn.key] = newIdx + 1
        nextLengths.add(turnLength.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        nextAnswerIds.add(keptAnswerIds)
    }

    val nextById = HashMap<String, Int>(indexById.size)
    for ((id, oldIdx) in indexById) {
        if (id in validIds) {
            val mapped = oldToNewTurn[oldIdx]
            if (mapped != null) nextById[id] = mapped
        }
    }
    return ChatDirectoryIndex(nextTurns, nextNumbers, nextById, nextLengths, nextAnswerIds)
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
