package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.domain.chat.DEFAULT_HISTORY_WINDOW_SIZE
import com.promenar.infinity.domain.chat.HistoryWindowState

object ChatHistoryWindowSlicer {
    data class Window(val messages: List<Message>, val state: HistoryWindowState)

    fun slice(
        allVisibleMessages: List<Message>,
        windowLimit: Int = DEFAULT_HISTORY_WINDOW_SIZE,
    ): Window {
        val total = allVisibleMessages.size
        val start = windowStart(allVisibleMessages, windowLimit)
        val messages = if (start == 0) allVisibleMessages else allVisibleMessages.subList(start, total)
        return Window(messages, HistoryWindowState(messages.size, total, hasOlder = start > 0))
    }

    fun ensureMessageIncluded(allVisibleMessages: List<Message>, currentLimit: Int, targetMessageId: String): Int {
        val start = windowStart(allVisibleMessages, currentLimit)
        if (start == 0) return currentLimit
        val target = allVisibleMessages.indexOfFirst { it.id == targetMessageId }
        if (target < 0 || target >= start) return currentLimit
        return allVisibleMessages.size - turnStart(allVisibleMessages, target)
    }

    private fun windowStart(messages: List<Message>, limit: Int): Int {
        val start = messages.size - limit.coerceIn(0, messages.size)
        return if (start == messages.size) start else turnStart(messages, start)
    }

    // 旧记录可能从助手链开始，且工具链中间可能插入用户角色的会话记录。
    private fun turnStart(messages: List<Message>, index: Int): Int {
        for (position in index downTo 1) {
            val message = messages[position]
            if (message.role == MessageRole.USER &&
                !SessionMessageStore.isTimelineRecord(message.name) &&
                !SessionMessageStore.isInternal(message.name)
            ) return position
        }
        return 0
    }
}
