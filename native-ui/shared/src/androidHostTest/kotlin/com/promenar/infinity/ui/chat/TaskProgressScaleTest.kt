package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.TaskStep
import org.junit.Test

class TaskProgressScaleTest {
    private fun plan(vararg states: String) = taskPanelUiState(states.mapIndexed { i, status ->
        TaskStep(id = "s$i", status = status, sortOrder = i, title = "第 $i 项")
    }, true)!!

    @Test fun `拒绝空数据和互相矛盾的进度`() {
        val normal = plan("todo", "doing", "done")
        assertThat(taskScaleData(normal.copy(steps = emptyList()))).isNull()
        assertThat(taskScaleData(normal.copy(totalCount = 5))).isNull()
        assertThat(taskScaleData(normal.copy(doneCount = 2))).isNull()
        assertThat(taskScaleData(normal.copy(steps = normal.steps.map { it.copy(id = "重复") }))).isNull()
    }

    @Test fun `叶子顺序计数 不用完成数推断焦点 不把跳过当作成功`() {
        val sample = taskScaleData(plan("todo", "done", "dropped", "doing", "done"))!!
        assertThat(sample.focus).isEqualTo(3)
        assertThat(sample.skipped).isEqualTo(1)
        val ticks = taskScaleTicks(sample.leaves, 5, setOf("s0", "s1"))
        assertThat(ticks.map { it.done }).containsExactly(0, 1, 0, 0, 1).inOrder()
        assertThat(ticks.map { it.failed }).containsExactly(true, false, false, false, false).inOrder()
        assertThat(ticks[2].skipped).isTrue()
        assertThat(ticks[3].running).isTrue()
    }

    @Test fun `嵌套树只统计叶子并支持不等长分组`() {
        val tree = listOf(16, 24, 31, 9).mapIndexed { group, length ->
            TaskStep(id = "g$group", title = "组", children = listOf(
                TaskStep(id = "p$group", title = "子组", children = List(length) { i ->
                    TaskStep(id = "$group-$i", title = "重复标题", status = if (group < 2) "done" else "todo")
                })
            ))
        }
        val data = taskScaleData(taskPanelUiState(tree, true)!!)!!
        assertThat(data.groups.map { it.start }).containsExactly(0, 16, 40, 71).inOrder()
        assertThat(data.leaves).hasSize(80)
        assertThat(data.splitColumns(350f, 1f)).isEqualTo(4)
        assertThat(data.splitColumns(280f, 1.3f)).isEqualTo(2)
        assertThat(data.splitColumns(160f, 1.3f)).isEqualTo(0)
        assertThat(data.focus).isEqualTo(40)
        assertThat(data.groupAt(40)).isEqualTo(2)
        assertThat(data.groupAt(79)).isEqualTo(3)
    }

    @Test fun `聚合不遗漏项目并保留失败与执行中状态`() {
        val values = Array(1024) { if (it < 648) "done" else if (it == 648) "doing" else "todo" }
        val sample = taskScaleData(plan(*values))!!
        for (cap in listOf(1, 17, 85, 132, 1024, 2000)) {
            val ticks = taskScaleTicks(sample.leaves, cap, setOf("s1023"))
            assertThat(ticks).hasSize(minOf(cap, 1024))
            assertThat(ticks.sumOf { it.done }).isEqualTo(648)
            assertThat(ticks.sumOf { it.size }).isEqualTo(1024)
            assertThat(ticks.count { it.running }).isEqualTo(1)
            assertThat(ticks.last().failed).isTrue()
            assertThat(ticks.flatMap { it.start until it.start + it.size }).containsExactlyElementsIn(0..1023).inOrder()
        }
    }
}
