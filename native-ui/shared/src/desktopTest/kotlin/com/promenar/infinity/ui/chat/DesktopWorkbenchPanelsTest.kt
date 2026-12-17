package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ExecutionStep
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.domain.jobs.BackgroundJob
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.jobs.BackgroundJobState
import com.promenar.infinity.ui.chat.components.RunDetailTab
import com.promenar.infinity.ui.chat.components.backgroundJobGroups
import org.junit.jupiter.api.Test

class DesktopWorkbenchPanelsTest {
    private fun job(id: String, exit: Int? = 0) = BackgroundJob(
        id, "s", BackgroundJobRunner.SHELL, "检查", if (exit == null) BackgroundJobState.RUNNING else BackgroundJobState.EXITED,
        exit, 0, if (exit == null) null else 738, 120, BackgroundJobExitAction.NONE, null, "job:$id",
    )

    @Test fun `同一命令完成后只在结束组显示一次且运行坞定位跟随`() {
        val active = backgroundJobGroups(listOf(job("a", null), job("b")))
        val before = desktopTaskBlocks(false, false, active, false, false)
        assertThat(before).containsExactly(DeckBlock.Running, DeckBlock.Finished).inOrder()
        assertThat(taskTarget(RunDetailTab.BACKGROUND, before)).isEqualTo(DeckBlock.Running)
        val done = desktopTaskBlocks(false, false, backgroundJobGroups(listOf(job("a"), job("b"))), false, false)
        assertThat(done).containsExactly(DeckBlock.Finished)
        assertThat(taskTarget(RunDetailTab.BACKGROUND, done)).isEqualTo(DeckBlock.Finished)
        assertThat(taskTarget(RunDetailTab.PLAN, done)).isNull()
        assertThat(taskTarget(RunDetailTab.BACKGROUND, listOf(DeckBlock.Schedules))).isEqualTo(DeckBlock.Schedules)
    }

    @Test fun `手动展开跟随作业标识而非排序位置`() {
        val expansion = JobExpansion()
        val active = backgroundJobGroups(listOf(job("a", null), job("b", null)))
        assertThat(expansion.current(active)).isEqualTo("a")
        expansion.toggle("b", active)
        val completed = backgroundJobGroups(listOf(job("b"), job("a", null)))
        assertThat(expansion.current(completed)).isEqualTo("b")
        expansion.toggle("b", completed)
        assertThat(expansion.current(completed)).isNull()
    }

    @Test fun `定时提醒不被旧作业截获且运行项优先`() {
        val histories = listOf(DeckBlock.Finished, DeckBlock.Schedules)
        assertThat(taskTarget(RunDetailTab.BACKGROUND, histories, enabledSchedules = true)).isEqualTo(DeckBlock.Schedules)
        assertThat(taskTarget(RunDetailTab.BACKGROUND, histories, enabledSchedules = false)).isEqualTo(DeckBlock.Finished)
        assertThat(taskTarget(RunDetailTab.BACKGROUND, listOf(DeckBlock.Running) + histories, enabledSchedules = true))
            .isEqualTo(DeckBlock.Running)
    }

    @Test fun `更多记录在固定后仍可见且完成时保留选中项`() {
        val prefs = DesktopPanelState()
        val expansion = JobExpansion()
        val active = backgroundJobGroups(listOf(job("a", null)))
        expansion.toggle("a", active)
        expansion.toggle("a", active)
        val finished = backgroundJobGroups((1..8).map { job(it.toString()) } + job("a"))
        assertThat(expansion.revealedCount(DeckBlock.Finished, finished)).isEqualTo(9)
        prefs.show(DeckBlock.Finished, 17)
        prefs.pin(DeckBlock.Finished)
        assertThat(prefs.shown(DeckBlock.Finished)).isEqualTo(17)
        assertThat(prefs.shown(DeckBlock.Running)).isEqualTo(0)
        prefs.show(DeckBlock.Finished, 0)
        expansion.collapseOutside(DeckBlock.Finished, finished, 5)
        assertThat(expansion.revealedCount(DeckBlock.Finished, finished)).isEqualTo(0)
    }

    @Test fun `空分组隐藏且可用项按单页顺序排列`() {
        val empty = backgroundJobGroups(emptyList())
        assertThat(desktopTaskBlocks(false, false, empty, false, false)).isEmpty()
        val all = desktopTaskBlocks(true, true, backgroundJobGroups(listOf(job("a", null), job("b"))), true, true)
        assertThat(all).containsExactlyElementsIn(DeckBlock.entries).inOrder()
    }

    @Test fun `八项结束记录仅有一组时完整显示且汇总包含折叠中的失败项`() {
        val jobs = (1..8).map { job(it.toString(), if (it == 7) 1 else 0) }
        assertThat(DeckBlock.Finished.previewCount(fixed = false, alone = true)).isAtLeast(8)
        assertThat(DeckBlock.Finished.previewCount(fixed = false, alone = false)).isLessThan(7)
        assertThat(jobs.count { it.requiresAttention() }).isEqualTo(1)
        assertThat(job("a").copy(state = BackgroundJobState.STOPPED).requiresAttention()).isFalse()
        assertThat(job("a").copy(state = BackgroundJobState.TIMED_OUT).requiresAttention()).isTrue()
    }

    @Test fun `子代理与命令分开且不受最新四十八条工具记录限制`() {
        val step = ExecutionStep("agent", "tool_call", toolName = "agent_task")
        val assistant = Message("m", MessageRole.ASSISTANT, "", executionSteps =
            listOf(step, step.copy(type = "tool_result")) + (1..50).map { step.copy(id = it.toString(), toolName = "shell_exec") })
        val question = Message("u", MessageRole.USER, "新一轮")
        assertThat(desktopAgentIds(listOf(assistant))).containsExactly("agent")
        assertThat(desktopAgentIds(listOf(assistant, question))).isEmpty()
    }

    @Test fun `桌面计划含六个步骤时不需要额外展开`() {
        for (fixed in listOf(false, true)) {
            assertThat(DeckBlock.Plan.previewCount(fixed, alone = false)).isEqualTo(6)
        }
        assertThat(planPreviewRange(12, -1, 6)).isEqualTo(6..11)
    }

    @Test fun `标题优先取目标短句且不截断网址和盘符`() {
        assertThat(desktopPlanTitle("验证各台设备的 SSH 访问：逐项核对主机名和连接结果")).isEqualTo("验证各台设备的 SSH 访问")
        assertThat(desktopPlanTitle("Verify local access: Check each host")).isEqualTo("Verify local access")
        assertThat(desktopPlanTitle("检查 https://example.test:8443")).isEqualTo("检查 https://example.test:8443")
        assertThat(desktopPlanTitle("C:\\work\\draft")).isEqualTo("C:\\work\\draft")
        assertThat(desktopPlanTitle("  处理草稿\n第二行说明")).isEqualTo("处理草稿")
        assertThat(desktopPlanTitle("  ")).isEmpty()
    }

    @Test fun `预览以叶子为单位保留其祖先并排除不可见分组`() {
        fun step(id: String, depth: Int = 0, group: Boolean = false) =
            TaskPanelStep(id, id, TaskPanelStepStatus.TODO, depth, group)
        val grouped = listOf(step("A", group = true), step("1", 1), step("B", group = true)) +
            listOf(step("nested", 1, true), step("2", 2), step("3", 2), step("4", 1),
                step("5", 1), step("6", 1), step("7", 1), step("8"))
        assertThat(desktopPlanWindow(grouped, "6", 6).map { it.id })
            .containsExactly("B", "nested", "3", "4", "5", "6", "7", "8").inOrder()
        assertThat(desktopPlanWindow(grouped, "1", 6).filterNot { it.isGroup }.map { it.id })
            .containsExactly("1", "2", "3", "4", "5", "6").inOrder()
        assertThat(desktopPlanWindow(grouped, null, Int.MAX_VALUE)).isEqualTo(grouped)
        assertThat(desktopPlanWindow(emptyList(), null, 6)).isEmpty()
    }

    @Test fun `长计划预览围绕当前步骤且两端不会越界`() {
        assertThat(planPreviewRange(0, -1, 5).isEmpty()).isTrue()
        assertThat(planPreviewRange(12, 8, 5)).isEqualTo(6..10)
        assertThat(planPreviewRange(12, 11, 5)).isEqualTo(7..11)
        assertThat(planPreviewRange(12, -1, 5)).isEqualTo(7..11)
        assertThat(planPreviewRange(3, 2, 5)).isEqualTo(0..2)
    }


    @Test fun `切换面板只允许一个固定区且会话隔离`() {
        val panels = DesktopPanelSessions()
        val a = panels.forSession("a")
        a.pin(DeckBlock.Plan)
        a.pin(DeckBlock.Running)
        assertThat(a.pinned).isEqualTo(DeckBlock.Running)
        assertThat(panels.forSession("b").pinned).isNull()
        assertThat(panels.forSession("a")).isSameInstanceAs(a)
        a.pin(DeckBlock.Running)
        assertThat(a.pinned).isNull()
    }

    @Test fun `浮条按整窗中线计算且不穿过输入区`() {
        // 窗口高 900，上边留 72，下边留 172，条高 396，剩 260 可拖动。
        val lift = stripDefaultLift(260f, 100f)
        assertThat(72f + 260f * (1f - lift) + 198f).isWithin(.01f).of(450f)
        assertThat(stripDefaultLift(60f, 110f)).isEqualTo(0f)
        assertThat(stripDefaultLift(60f, -110f)).isEqualTo(1f)
        assertThat(stripDefaultLift(0f, 50f)).isEqualTo(0f)
    }
}
