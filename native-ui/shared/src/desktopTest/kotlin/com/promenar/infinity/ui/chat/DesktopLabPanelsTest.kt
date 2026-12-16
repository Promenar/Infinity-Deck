package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import org.junit.jupiter.api.Test

class DesktopLabPanelsTest {
    @Test fun `计划详情失效时恢复固定的后台区`() {
        val prefs = DesktopPanelState()
        prefs.pin(DeckBlock.Activity)
        val blocks = listOf(DeckBlock.Activity)
        val detail = validDetail(com.promenar.infinity.ui.chat.components.RunDetailTab.PLAN, blocks)
        assertThat(detail).isNull()
        assertThat(prefs.pinned).isIn(blocks)
        assertThat(validDetail(com.promenar.infinity.ui.chat.components.RunDetailTab.BACKGROUND, emptyList())).isNull()
    }

    @Test fun `切换面板只允许一个固定区且会话隔离`() {
        val panels = DesktopPanelSessions()
        val a = panels.forSession("a")
        a.pin(DeckBlock.Plan)
        a.pin(DeckBlock.Activity)
        assertThat(a.pinned).isEqualTo(DeckBlock.Activity)
        assertThat(panels.forSession("b").pinned).isNull()
        assertThat(panels.forSession("a")).isSameInstanceAs(a)
        a.pin(DeckBlock.Activity)
        assertThat(a.pinned).isNull()
    }

    @Test fun `仅提取最近一轮且结果回执不重复计数`() {
        val call = ExecutionStep("a", "tool_call", toolName = "shell_exec", toolCallId = "call")
        val receipt = ExecutionStep("b", "tool_result", toolName = "shell_exec", toolCallId = "call")
        val agent = ExecutionStep("c", "tool_call", toolName = "agent_task")
        val assistant = Message("m", MessageRole.ASSISTANT, "", executionSteps = listOf(call, receipt, agent))
        val question = Message("u", MessageRole.USER, "新一轮")
        val records = desktopInvocations(listOf(assistant, question, assistant))
        assertThat(records).hasSize(2)
        assertThat(records.first().complete).isTrue()
        assertThat(desktopInvocations(listOf(assistant, question))).isEmpty()
    }
}
