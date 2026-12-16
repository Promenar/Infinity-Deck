package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import org.junit.jupiter.api.Test

class DesktopWorkbenchPanelsTest {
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

    @Test fun `浮条按整窗中线计算且不穿过输入区`() {
        // 窗口高 900，上边留 72，下边留 172，条高 396，剩 260 可拖动。
        val lift = stripDefaultLift(260f, 100f)
        assertThat(72f + 260f * (1f - lift) + 198f).isWithin(.01f).of(450f)
        assertThat(stripDefaultLift(60f, 110f)).isEqualTo(0f)
        assertThat(stripDefaultLift(60f, -110f)).isEqualTo(1f)
        assertThat(stripDefaultLift(0f, 50f)).isEqualTo(0f)
    }

    @Test fun `命令回执显示退出码并只向结果页传入已返回的正文`() {
        val call = ExecutionStep("m", "tool_call", toolName = "shell_exec", toolArgs = "不在概览展示", toolCallId = "a")
        val result = ExecutionStep("r", "tool_result", toolName = "shell_exec", toolCallId = "a",
            content = """{"stdout":"done","exit_code":2}""")
        val row = ToolInvocationPresentation(listOf(call, result))
        assertThat(desktopCommandExit(row)).isEqualTo(2)
        val error = result.copy(type = "error",
            content = com.promenar.infinity.ui.chat.manager.ToolFailureSummary.format(result.content!!))
        val failed = ToolInvocationPresentation(listOf(call, error))
        assertThat(desktopCommandExit(failed)).isEqualTo(2)
        assertThat(desktopCommandOutput(failed)?.results).containsExactly("done")
        val tail = result.copy(content = """{"log_tail":"last","log_truncated":true}""")
        val log = ToolInvocationPresentation(listOf(call.copy(toolName = "job_wait"), tail))
        assertThat(desktopCommandOutput(log)?.results?.single()).contains("log_truncated")
        assertThat(desktopCommandOutput(row)?.arguments).isNull()
        assertThat(desktopCommandOutput(row)?.results).containsExactly("done")
        assertThat(desktopCommandOutput(ToolInvocationPresentation(listOf(call)))).isNull()
        assertThat(desktopCommandOutput(ToolInvocationPresentation(listOf(call.copy(toolName = "other"), result)))).isNull()
    }
}
