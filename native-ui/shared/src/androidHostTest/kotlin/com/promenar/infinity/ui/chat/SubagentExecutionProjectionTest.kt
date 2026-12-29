package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import com.promenar.infinity.data.subagent.SubagentBatch
import com.promenar.infinity.data.subagent.SubagentEvent
import com.promenar.infinity.data.subagent.SubagentRun
import com.promenar.infinity.data.subagent.SubagentStatus
import com.promenar.infinity.data.subagent.SubagentToolProfile
import com.promenar.infinity.data.subagent.SubagentWait
import org.junit.Test

class SubagentExecutionProjectionTest {
    private val question = Message("q", MessageRole.USER, "查询")
    private val step = ExecutionStep("step", "tool_call", "agent_task", "{}", "call")
    private val request = Message("a", MessageRole.ASSISTANT, "", parentMessageId = question.id,
        executionSteps = listOf(step))
    private val run = SubagentRun(
        index = 0, id = "sa_abcdef", description = "检查目录", prompt = "privatePrompt",
        toolProfile = SubagentToolProfile.READ_ONLY, modelId = "m", maxSteps = 0, startedAt = 12,
        currentTool = "shell_exec", liveOutputKey = "subagent:step:0:c",
        events = listOf(SubagentEvent(SubagentEvent.Kind.TOOL_CALL, "privateArgument", "shell_exec", at = 14),
            SubagentEvent(SubagentEvent.Kind.TOOL_RESULT, "privateResult", "shell_exec", at = 15)),
    )
    private val batch = SubagentBatch("session", step.id, listOf(run))

    @Test fun `只订阅当前会话真实子代理调用步骤并与主会话使用同一轮次`() {
        val calls = request.copy(toolCalls = listOf(ToolCall("call", "agent_task", "{}")),
            executionSteps = listOf(step.copy(toolName = null), step.copy(id = "res_step", type = "tool_result")))
        val hidden = request.copy(id = "hidden", name = SessionMessageStore.WAKE_MESSAGE_NAME,
            executionSteps = listOf(step.copy(id = "hiddenStep")))
        val messages = listOf(question, hidden, question.copy(id = "q2"), calls)
        assertThat(executionBatchSteps(messages)).containsExactly("step")
        val rows = projectSubagentExecutions(messages, listOf(batch, batch.copy(stepId = "hiddenStep")), emptySet())
        assertThat(rows.single().turn).isEqualTo(1)
        assertThat(rows.single().userMessageId).isEqualTo("q")
    }

    @Test fun `事件没有调用标识时只按代理运行保存一条且不暴露载荷`() {
        val active = projectSubagentExecutions(listOf(question, request),
            listOf(batch.copy(wait = SubagentWait(10, 30))), setOf("subagent:step:0:c")).single()
        assertThat(active.status).isEqualTo(ExecutionStatus.RUNNING)
        assertThat(active.background).isFalse()
        assertThat(active.command).isEqualTo("shell_exec")
        assertThat(active.output).isNull()
        assertThat(active.toString()).doesNotContain("private")
        val ended = run.copy(status = SubagentStatus.COMPLETED, result = "privateResult", endedAt = 20)
        val done = projectSubagentExecutions(listOf(question, request),
            listOf(batch.copy(runs = listOf(ended))), emptySet()).single()
        assertThat(done.id).isEqualTo(active.id)
        assertThat(done.status).isEqualTo(ExecutionStatus.DONE)
        assertThat(done.duration).isEqualTo(8L)
        assertThat(done.liveKey).isNull()
        assertThat(done.exitCode).isNull()
        assertThat(done.toString()).doesNotContain("private")
    }

    @Test fun `历史代理按批次序号区分且缺少父轮时不误关联`() {
        val agents = listOf(run.copy(id = "", status = SubagentStatus.QUEUED),
            run.copy(id = "", index = 1, status = SubagentStatus.WAITING_APPROVAL, currentTool = "request_secret"))
        val rows = projectSubagentExecutions(listOf(request), listOf(batch.copy(runs = agents)), emptySet())
        assertThat(rows.map { it.id }.distinct()).hasSize(2)
        assertThat(rows.map { it.status }).containsExactly(ExecutionStatus.QUEUED, ExecutionStatus.WAITING)
        assertThat(rows.all { it.turn == null && it.userMessageId == null && it.liveKey == null }).isTrue()
        assertThat(rows.toString()).doesNotContain("request_secret")
    }
}
