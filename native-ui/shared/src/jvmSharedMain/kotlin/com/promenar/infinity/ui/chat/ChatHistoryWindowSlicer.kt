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
        knownTotalCount: Int? = null,
    ): Window {
        val loadedTotal = allVisibleMessages.size
        val start = windowStart(allVisibleMessages, windowLimit)
        val messages = if (start == 0) allVisibleMessages else allVisibleMessages.subList(start, loadedTotal)
        val effectiveTotal = maxOf(loadedTotal, knownTotalCount ?: loadedTotal)
        val hasOlder = start > 0 || effectiveTotal > messages.size
        return Window(messages, HistoryWindowState(messages.size, effectiveTotal, hasOlder = hasOlder))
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

/**
 * 复用上一次历史截窗结果引用：当底层可见消息列表引用（`===`）与长度及窗口上限均未变时，
 * 直接返回同一 [ChatHistoryWindowSlicer.Window] 实例，避免无关状态发射反复新建 `SubList`
 * 并在主线程触发 `Message.equals` 级联比对。
 */
internal class StableHistoryWindowSlicer {
    private val lock = Any()
    private var lastRawMessages: List<Message>? = null
    private var lastRawSize: Int = -1
    private var lastReplacingIds: Set<String> = emptySet()
    private var lastVisibleMessages: List<Message>? = null

    private var lastSliceInput: List<Message>? = null
    private var lastSliceInputSize: Int = -1
    private var lastWindowLimit: Int = -1
    private var lastKnownTotalCount: Int? = null
    private var lastWindow: ChatHistoryWindowSlicer.Window? = null

    fun visibleMessages(rawMessages: List<Message>, replacingIds: Set<String>): List<Message> = synchronized(lock) {
        if (replacingIds.isEmpty()) {
            lastRawMessages = rawMessages
            lastRawSize = rawMessages.size
            lastReplacingIds = emptySet()
            lastVisibleMessages = rawMessages
            return rawMessages
        }
        val cached = lastVisibleMessages
        if (cached != null &&
            lastRawMessages === rawMessages &&
            lastRawSize == rawMessages.size &&
            lastReplacingIds == replacingIds
        ) {
            return cached
        }
        val filtered = rawMessages.filterNot { it.id in replacingIds }
        lastRawMessages = rawMessages
        lastRawSize = rawMessages.size
        lastReplacingIds = replacingIds
        lastVisibleMessages = filtered
        filtered
    }

    fun slice(
        allVisibleMessages: List<Message>,
        windowLimit: Int = DEFAULT_HISTORY_WINDOW_SIZE,
        knownTotalCount: Int? = null,
    ): ChatHistoryWindowSlicer.Window = synchronized(lock) {
        val cached = lastWindow
        if (cached != null &&
            lastSliceInput === allVisibleMessages &&
            lastSliceInputSize == allVisibleMessages.size &&
            lastWindowLimit == windowLimit &&
            lastKnownTotalCount == knownTotalCount
        ) {
            return cached
        }
        val computed = ChatHistoryWindowSlicer.slice(allVisibleMessages, windowLimit, knownTotalCount)
        lastSliceInput = allVisibleMessages
        lastSliceInputSize = allVisibleMessages.size
        lastWindowLimit = windowLimit
        lastKnownTotalCount = knownTotalCount
        lastWindow = computed
        computed
    }
}
