package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.domain.ask.AskUserLimits
import org.junit.Test

class FlowTraceTest {
    private fun call(i: Int, tool: String = "read_file", task: String? = null) =
        ExecutionStep("call$i", "tool_call", tool, toolCallId = "t$i", timestamp = i.toLong(), taskStepId = task)
    private fun done(i: Int) = ExecutionStep("res$i", "tool_result", "read_file", toolCallId = "t$i", timestamp = i.toLong()+1)

    @Test
    fun `相邻思考和工具连线但不跨正文和待回答卡片`() {
        val thought = PipelineStep.Thinking("计划")
        val tool = PipelineStep.ToolExec(listOf(call(1)), false)
        val ask = PipelineStep.ToolExec(listOf(call(2, AskUserLimits.TOOL_NAME)), false)
        val items = listOf(thought, tool, PipelineStep.Content("正文"), thought, ask, thought)
        assertThat(flowTracePosition(items, 0)).isEqualTo(FlowTracePosition(false, true))
        assertThat(flowTracePosition(items, 1)).isEqualTo(FlowTracePosition(true, false))
        assertThat(flowTracePosition(items, 3)).isEqualTo(FlowTracePosition(false, false))
        assertThat(flowTracePosition(items, 5)).isEqualTo(FlowTracePosition(false, false))
    }

    @Test
    fun `历史合并保留所有回执并按调用归属整理乱序结果`() {
        val steps = (1..7).map { call(it) } + (7 downTo 1).map { done(it) }
        val groups = flowTraceGroups(steps, recent = 3)
        assertThat(groups).hasSize(4)
        assertThat(groups.flatten()).containsExactlyElementsIn(steps)
        assertThat(groups.last().map { it.id }).containsExactly(call(7).id, done(7).id)
    }

    @Test
    fun `工具批次与并行未完成调用保持原组`() {
        for (steps in listOf(listOf(call(1), call(2)), listOf(call(1), done(1), call(2, "write_file")))) {
            assertThat(flowTraceGroups(steps, recent = 3)).containsExactly(steps)
        }
    }

    @Test
    fun `明确属于不同计划项的工具保留节点但断开连线`() {
        assertThat(flowTraceConnected(listOf(call(1, task = "a")), listOf(call(2, task = "b")))).isFalse()
        assertThat(flowTraceConnected(listOf(call(1)), listOf(call(2)))).isTrue()
    }
}
