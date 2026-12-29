package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ExecutionFiltersTest {
    private val done = ExecutionRecord("a", "检查报告", "cat report", ExecutionStatus.DONE, 90, turn = 3)
    private val child = done.copy(id = "b", turn = 4, agent = "助手", host = "Main", background = true, timed = true)
    private val failure = done.copy(id = "c", start = 40, tool = true, status = ExecutionStatus.TIMEOUT)
    private val plan = done.copy(id = "d", status = ExecutionStatus.PAUSED, turn = null)
    private val rows = listOf(done, child, failure, plan)

    @Test
    fun `定时触发参与结果和计划统计，计划不归前后台和工具`() {
        assertThat(rows.filter(ExecutionFilter.SCHEDULED::accepts)).containsExactly(child, plan)
        assertThat(rows.filter(ExecutionFilter.DONE::accepts)).containsExactly(done, child)
        assertThat(rows.filter(ExecutionSource.TIMED::accepts)).containsExactly(child)
        assertThat(rows.filter(ExecutionSource.COMMAND::accepts)).containsExactly(done, child)
        assertThat(rows.filter(ExecutionSource.TOOL::accepts)).containsExactly(failure)
        assertThat(rows.filter(ExecutionSource.FOREGROUND::accepts)).containsExactly(done, failure)
        assertThat(rows.filter(ExecutionSource.BACKGROUND::accepts)).containsExactly(child)
    }

    @Test
    fun `轮次来源与搜索取交集且不搜索输出正文`() {
        val scope = ExecutionScope(turn = 4, source = ExecutionSource.AGENT, query = "  main ")
        assertThat(rows.filter(scope::matches)).containsExactly(child)
        assertThat(rows.filter(scope.copy(turn = 3)::matches)).isEmpty()
        assertThat(rows.filter(scope.copy(query = "助手")::matches)).containsExactly(child)
        assertThat(rows.filter(ExecutionScope(query = "4")::matches)).containsExactly(child)
        assertThat(scope.matches(child.copy(host = null, output = "Main"))).isFalse()
    }

    @Test
    fun `流水号按时间生成，同刻稳定，切换排序和筛选保留原序号`() {
        val indexed = indexExecutions(rows)
        assertThat(indexed.map { it.record.id }).containsExactly("c", "a", "b", "d").inOrder()
        assertThat(indexed).isEqualTo(indexExecutions(rows.reversed()))
        val visible = indexed.asReversed().filter { ExecutionFilter.DONE.accepts(it.record) }
        assertThat(visible.map { it.number }).containsExactly(3, 2).inOrder()
    }

    @Test
    fun `异常待处理和终止分组互斥`() {
        fun statuses(filter: ExecutionFilter) = ExecutionStatus.entries.filter { filter.accepts(done.copy(status = it)) }
        assertThat(statuses(ExecutionFilter.ERRORS)).containsExactly(
            ExecutionStatus.TIMEOUT, ExecutionStatus.INTERRUPTED, ExecutionStatus.FAILED,
        )
        assertThat(statuses(ExecutionFilter.PENDING)).containsExactly(ExecutionStatus.WAITING, ExecutionStatus.QUEUED)
        assertThat(statuses(ExecutionFilter.STOPPED)).containsExactly(
            ExecutionStatus.STOPPED, ExecutionStatus.CANCELLED, ExecutionStatus.REJECTED, ExecutionStatus.SKIPPED,
        )
    }

    @Test
    fun `耗时跨分钟与小时不丢位`() {
        assertThat(executionDuration(123)).isEqualTo("123ms")
        assertThat(executionDuration(7_500)).isEqualTo("7.5s")
        assertThat(executionDuration(74_300)).isEqualTo("01:14")
        assertThat(executionDuration(3_679_100)).isEqualTo("1:01:19")
    }
}
