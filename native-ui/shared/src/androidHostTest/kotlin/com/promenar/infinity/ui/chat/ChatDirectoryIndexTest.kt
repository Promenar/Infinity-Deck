package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import org.junit.Test

class ChatDirectoryIndexTest {
    @Test fun `按稳定问题编号归入延迟回答且不索引工具正文和思考`() {
        val messages = listOf(
            Message("head", MessageRole.SYSTEM, "规则"),
            Message("q1", MessageRole.USER, "第一题"),
            Message("q2", MessageRole.USER, "第二题"),
            Message("late", MessageRole.ASSISTANT, "迟到的第一题回答", parentMessageId = "q1", reasoning = "内部草稿"),
            Message("tool", MessageRole.TOOL, "内部回执", parentMessageId = "late"),
            Message("orphan", MessageRole.ASSISTANT, "脱离分支", parentMessageId = "lost"),
            Message("final", MessageRole.ASSISTANT, "答案"),
        )
        val index = chatDirectoryIndex(messages)
        assertThat(index.numbers).isEqualTo(numberTurns(messages))
        assertThat(index.turns.first().answers).containsExactly("迟到的第一题回答")
        assertThat(index.turns.last().answers).containsExactly("答案")
        assertThat(index.indexById["late"]).isEqualTo(0)
        assertThat(index.indexById["orphan"]).isNull()
        assertThat(index.lengths).containsExactly(11, 5).inOrder()
    }

    @Test fun `旧版内嵌工具参数不会进入目录或长度`() {
        val index = chatDirectoryIndex(listOf(
            Message("ask", MessageRole.USER, "问"),
            Message("a", MessageRole.ASSISTANT, "说明\n{\"tool_name\":\"request_secret\",\"arguments\":\"占位参数\"}"),
        ))
        assertThat(index.turns.single().answers).containsExactly("说明")
        assertThat(index.lengths.single()).isEqualTo(3)
        assertThat(searchDirectoryTurns(index.turns, "占位参数")).isEmpty()
    }

    @Test fun `待办随前置历史移动且撤回时回退原消息`() {
        val target = ReadingAnchor("a", 93, "ask:1")
        val queue = listOf(DirectorySlot(DirectoryPending("ask:1", "提问", 0), 99))
        assertThat(target.resolve(listOf("a"), 1, queue)).isEqualTo(99 to 93)
        assertThat(target.resolve(listOf("a"), 1, emptyList())).isEqualTo(1 to 0)
        assertThat(ReadingAnchor("a", 42).resolve(listOf("a"), 1, queue)).isEqualTo(1 to 42)
    }

    @Test fun `一千轮从窗口外定位并按问题主键找回原阅读项`() {
        val all = List(1000) { n -> listOf(
            Message("q$n", MessageRole.USER, "问题$n"),
            Message("a$n", MessageRole.ASSISTANT, "回答$n")
        ) }.flatten()
        val index = chatDirectoryIndex(all)
        val target = index.turns[36].key
        val end = ChatHistoryWindowSlicer.slice(all, 50)
        assertThat(end.messages.none { it.id == target }).isTrue()
        val expanded = ChatHistoryWindowSlicer.slice(all, ChatHistoryWindowSlicer.ensureMessageIncluded(all, 50, target))
        assertThat(expanded.messages.first().id).isEqualTo(target)
        val keys = expanded.messages.map { it.id }
        assertThat(directoryTarget(target, keys, 1)).isEqualTo(1)
        assertThat(directoryTarget("q999", keys, 1)).isEqualTo(keys.size - 1)
        assertThat(directoryTarget("removed", keys, 0)).isNull()
        assertThat(index.indexById["a999"]).isEqualTo(999)
    }
}
