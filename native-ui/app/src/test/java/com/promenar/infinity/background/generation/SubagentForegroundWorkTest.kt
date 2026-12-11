package com.promenar.infinity.background.generation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.subagent.SubagentRun
import com.promenar.infinity.data.subagent.SubagentStatus
import com.promenar.infinity.data.subagent.SubagentToolProfile
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot
import org.junit.Test

class SubagentForegroundWorkTest {
    @Test
    fun `父轮结束后活跃子代理仍保持前台服务`() {
        val completed = GenerationTaskSnapshot("task", "parent", "assistant", GenerationPhase.COMPLETED, 0, 1L)
        for (status in listOf(SubagentStatus.QUEUED, SubagentStatus.RUNNING, SubagentStatus.WAITING_APPROVAL, SubagentStatus.WRAPPING_UP)) {
            val state = reduceForegroundWork(mapOf("parent" to completed), listOf(run(status)))
            assertThat(state.isEmpty).isFalse()
            assertThat(state.generations).isEmpty()
            assertThat(state.subagentCount).isEqualTo(1)
        }
    }

    @Test
    fun `父会话暂停且子代理结束后才撤销前台服务`() {
        val paused = GenerationTaskSnapshot("task", "parent", "assistant", GenerationPhase.WAITING_INPUT, 0, 1L)
        val state = reduceForegroundWork(mapOf("parent" to paused), listOf(run(SubagentStatus.COMPLETED)))
        assertThat(state.isEmpty).isTrue()
    }

    @Test
    fun `六个子代理与会话生成分别计数`() {
        val snapshot = GenerationTaskSnapshot("task", "parent", "assistant", GenerationPhase.STREAMING, 0, 1L)
        val state = reduceForegroundWork(mapOf("parent" to snapshot), List(6) { run(SubagentStatus.RUNNING).copy(index = it) })
        assertThat(state.generations).containsExactly(snapshot)
        assertThat(state.subagentCount).isEqualTo(6)
    }

    @Test
    fun `剧场独占前台服务且停止后清空`() {
        val work = reduceForegroundWork(emptyMap(), emptyList(), TheaterForegroundWork("run", "房间"))
        assertThat(work.isEmpty).isFalse()
        assertThat(work.theater?.roomTitle).isEqualTo("房间")
        assertThat(reduceForegroundWork(emptyMap(), emptyList()).isEmpty).isTrue()
    }

    private fun run(status: SubagentStatus) = SubagentRun(
        index = 0, description = "任务", prompt = "任务", toolProfile = SubagentToolProfile.READ_ONLY,
        modelId = "model", maxSteps = 0, status = status, startedAt = 1L,
    )
}
