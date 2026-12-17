package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.chat.components.BackgroundJobGroups
import com.promenar.infinity.ui.chat.components.RunDetailTab
import kotlinx.coroutines.runBlocking
import org.junit.Test

class WorkbenchContentTest {
    @Test fun `没有作业时保留有效的提醒目标并省略空分区`() {
        val blocks = taskPanelBlocks(
            plan = true, agents = false, jobs = BackgroundJobGroups(emptyList(), emptyList()),
            schedules = true, artifacts = true,
        )

        assertThat(blocks).containsExactly(DeckBlock.Plan, DeckBlock.Schedules, DeckBlock.Artifacts).inOrder()
        assertThat(taskTarget(RunDetailTab.BACKGROUND, blocks)).isEqualTo(DeckBlock.Schedules)
        assertThat(taskTarget(RunDetailTab.PLAN, blocks.drop(1))).isNull()
    }

    @Test fun `窄屏展示四个实际步骤并保留跨组标题`() {
        fun step(id: String, group: Boolean = false) =
            TaskPanelStep(id, id, TaskPanelStepStatus.TODO, if (group) 0 else 1, group)
        val rows = listOf(step("甲", true), step("1"), step("2"), step("3"),
            step("乙", true), step("4"), step("5"), step("6"))

        assertThat(planPreviewSteps(rows, "4", 4).map { it.id })
            .containsExactly("甲", "2", "3", "乙", "4", "5").inOrder()
        assertThat(planPreviewSteps(rows, null, 3).map { it.id })
            .containsExactly("乙", "4", "5", "6").inOrder()
        assertThat(planPreviewSteps(rows, "3", 0)).isEmpty()
        assertThat(planPreviewSteps(rows, "1", 6)).containsExactlyElementsIn(rows).inOrder()
    }

    @Test fun `预览末尾未选中的分组不应留下空标题`() {
        val rows = (1..3).flatMap { i ->
            listOf(
                TaskPanelStep("group$i", "分组 $i", TaskPanelStepStatus.TODO, 0, true),
                TaskPanelStep("leaf$i", "步骤 $i", TaskPanelStepStatus.TODO, 1, false),
            )
        }
        assertThat(planPreviewSteps(rows, "leaf1", 1).map { it.id })
            .containsExactly("group1", "leaf1").inOrder()
    }

    @Test fun `保留未分段的完整标题与路径`() {
        assertThat(shortPlanTitle("沿湖旅行手记：首页版式与交互")).isEqualTo("沿湖旅行手记")
        assertThat(shortPlanTitle("https://example.org/a:b")).isEqualTo("https://example.org/a:b")
    }

    @Test fun `历史消息引用和最新版本均可列出且过滤重复和无效版本`() {
        assertThat(pageVersions(2, 8, listOf(7, 2, 7, 0, -1))).containsExactly(2, 7, 8).inOrder()
        assertThat(pageVersions(1, null, emptyList())).containsExactly(1)
    }

    @Test fun `文件版本有缺口时不探测保留窗口以外的内容`() = runBlocking {
        val checked = mutableListOf<Int>()
        val retained = retainedFileVersions(30) {
            checked.add(it)
            it != 28
        }
        assertThat(checked).containsExactly(26, 27, 28, 29).inOrder()
        assertThat(retained).containsExactly(26, 27, 29).inOrder()
    }

    @Test fun `拖放仅在输入区仍存在且松手处位于实际范围时接收`() {
        val target = Rect(12f, 400f, 360f, 516f)
        val point = Offset(150f, 490f)
        assertThat(acceptDraftDrop(target, point)).isTrue()
        assertThat(acceptDraftDrop(target, Offset(150f, 516f))).isFalse()
        assertThat(acceptDraftDrop(null, point)).isFalse()
    }
}
