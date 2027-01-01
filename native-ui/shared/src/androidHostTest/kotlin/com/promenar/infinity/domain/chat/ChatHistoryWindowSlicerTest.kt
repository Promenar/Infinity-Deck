package com.promenar.infinity.domain.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.ui.chat.ChatHistoryWindowSlicer
import org.junit.Test

class ChatHistoryWindowSlicerTest {
    private fun message(id: String, role: MessageRole, name: String? = null) =
        Message(id = id, role = role, content = id, name = name, createdAt = 1)

    @Test
    fun `短会话直接返回原列表`() {
        val messages = listOf(message("user", MessageRole.USER), message("reply", MessageRole.ASSISTANT))

        val result = ChatHistoryWindowSlicer.slice(messages)

        assertThat(result.messages).isSameInstanceAs(messages)
        assertThat(result.state).isEqualTo(HistoryWindowState(loadedCount = 2, totalCount = 2))
    }

    @Test
    fun `尾部切点在工具结果时回退至用户消息并包含完整工具回合`() {
        val old = List(100) { message("old-$it", MessageRole.USER) }
        val turn = listOf(
            message("request", MessageRole.USER),
            message("call", MessageRole.ASSISTANT).copy(toolCalls = listOf(ToolCall("tool", "read", "{}"))),
            message("record", MessageRole.USER, SessionMessageStore.SENT_MESSAGE_NAME),
            message("result", MessageRole.TOOL).copy(toolCallId = "tool"),
            message("answer", MessageRole.ASSISTANT),
        )
        val recent = List(57) { message("recent-$it", MessageRole.USER) }
        val messages = old + turn + recent

        val result = ChatHistoryWindowSlicer.slice(messages)

        assertThat(result.messages).containsExactlyElementsIn(turn + recent).inOrder()
        assertThat(result.state).isEqualTo(HistoryWindowState(62, 162, hasOlder = true))
        assertThat(result.state.remainingCount).isEqualTo(100)
        assertThat(ChatHistoryWindowSlicer.ensureMessageIncluded(messages, 20, "result")).isEqualTo(62)
        assertThat(ChatHistoryWindowSlicer.ensureMessageIncluded(messages, 60, "call")).isEqualTo(60)
        assertThat(ChatHistoryWindowSlicer.ensureMessageIncluded(messages, 60, "absent")).isEqualTo(60)
    }

    @Test
    fun `旧会话开头缺少用户消息时保留完整助手工具链`() {
        val messages = listOf(
            message("call", MessageRole.ASSISTANT),
            message("result", MessageRole.TOOL),
            message("answer", MessageRole.ASSISTANT),
        ) + List(59) { message("recent-$it", MessageRole.USER) }

        assertThat(ChatHistoryWindowSlicer.slice(messages).messages).isSameInstanceAs(messages)
        assertThat(ChatHistoryWindowSlicer.ensureMessageIncluded(messages, 1, "result")).isEqualTo(messages.size)
    }

    @Test
    fun `StableHistoryWindowSlicer 在底层列表引用与窗口上限不变时复用同一切片实例`() {
        val slicer = com.promenar.infinity.ui.chat.StableHistoryWindowSlicer()
        val messages = List(120) { message("m-$it", MessageRole.USER) }

        val first = slicer.slice(messages, windowLimit = 60)
        val second = slicer.slice(messages, windowLimit = 60)
        assertThat(first.state.hasOlder).isTrue()
        assertThat(second).isSameInstanceAs(first)
        assertThat(second.messages).isSameInstanceAs(first.messages)

        val expanded = slicer.slice(messages, windowLimit = 80)
        assertThat(expanded).isNotSameInstanceAs(first)
        assertThat(expanded.messages.size).isEqualTo(80)

        val filteredFirst = slicer.visibleMessages(messages, setOf("m-119"))
        val filteredSecond = slicer.visibleMessages(messages, setOf("m-119"))
        assertThat(filteredSecond).isSameInstanceAs(filteredFirst)
        assertThat(filteredFirst.size).isEqualTo(119)
        assertThat(slicer.visibleMessages(messages, emptySet())).isSameInstanceAs(messages)
    }

    @Test
    fun `传入knownTotalCount时部分窗口准确报告hasOlder且缓存键区分总数变化`() {
        val tail = List(60) { message("m-${90 + it}", MessageRole.USER) }
        val sliced = ChatHistoryWindowSlicer.slice(tail, windowLimit = 60, knownTotalCount = 150)
        assertThat(sliced.messages).isSameInstanceAs(tail)
        assertThat(sliced.state).isEqualTo(HistoryWindowState(loadedCount = 60, totalCount = 150, hasOlder = true))
        assertThat(sliced.state.remainingCount).isEqualTo(90)

        val stable = com.promenar.infinity.ui.chat.StableHistoryWindowSlicer()
        val cached1 = stable.slice(tail, windowLimit = 60, knownTotalCount = 150)
        val cached2 = stable.slice(tail, windowLimit = 60, knownTotalCount = 150)
        assertThat(cached2).isSameInstanceAs(cached1)

        val updatedTotal = stable.slice(tail, windowLimit = 60, knownTotalCount = null)
        assertThat(updatedTotal).isNotSameInstanceAs(cached1)
        assertThat(updatedTotal.state).isEqualTo(HistoryWindowState(loadedCount = 60, totalCount = 60, hasOlder = false))
    }
}
