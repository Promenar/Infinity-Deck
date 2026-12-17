package com.promenar.infinity.ui.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.ui.common.InfinityInspectorResizeController
import com.promenar.infinity.ui.common.LocalInfinityInspectorLayout
import com.promenar.infinity.ui.common.LocalInfinityInspectorResize
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import org.junit.jupiter.api.Test

@OptIn(ExperimentalComposeUiApi::class)
class DesktopPlanInspectorTest {
    @Test
    fun `已完成计划重新进入仍可回看且暂停时保留当前步骤`() {
        val session = Session("task-inspector", "test", title = "计划展示")
        val layout = DesktopInspectorLayout()
        var continued = false
        var completed = false
        var generating by mutableStateOf(false)
        var plan by mutableStateOf(plan(6))
        ImageComposeScene(width = 1250, height = 860, density = Density(1f)) {
            CompositionLocalProvider(
                LocalDesktopReduceMotion provides true,
                LocalInspectorLayout provides layout,
                LocalInfinityInspectorLayout provides true,
                LocalInfinityInspectorResize provides InfinityInspectorResizeController(346) {},
            ) {
                InfinityTheme(darkTheme = true) {
                    ChatScreenContent(
                        state = ChatScreenState(
                            uiState = ChatUiState(session = session, isLoading = false, isGenerating = generating),
                            taskPanel = plan, inspectorPages = listOf(ChatPage.Run),
                        ),
                        actions = ChatScreenActions(
                            onTextChange = {}, onSend = { _, _ -> },
                            onContinueTask = { continued = true }, onCompleteTask = { completed = true },
                        ),
                    )
                }
            }
        }.use { scene ->
            var clock = 0L
            fun settle() {
                repeat(22) {
                    scene.render(clock).close()
                    clock += 32_000_000L
                }
            }
            fun find(tag: String): SemanticsNode? {
                fun visit(node: SemanticsNode): SemanticsNode? {
                    if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) return node
                    return node.children.firstNotNullOfOrNull(::visit)
                }
                return scene.semanticsOwners.firstNotNullOfOrNull { visit(it.unmergedRootSemanticsNode) }
            }
            fun click(tag: String) {
                check(find(tag)?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true) { tag }
                settle()
            }
            settle()
            assertThat(find("desktop_plan_steps")).isNull()
            click("task_fold_Plan")
            assertThat(find("desktop_plan_step_6")).isNotNull()
            assertThat(find("task_more_Plan")).isNull()
            plan = plan(3)
            settle()
            assertThat(find("desktop_plan_step_4")).isNotNull()
            click(UiTags.CHAT_TASK_CONTINUE)
            click(UiTags.CHAT_TASK_COMPLETE)
            assertThat(continued && completed).isTrue()
            generating = true
            settle()
            assertThat(find(UiTags.CHAT_TASK_CONTINUE)).isNull()
            assertThat(find("desktop_agent_status")).isNotNull()
            plan = plan(6)
            settle()
            assertThat(find("desktop_plan_steps")).isNotNull()
            generating = false
            settle()
            assertThat(find("desktop_agent_status")).isNull()
            assertThat(find("desktop_plan_steps")).isNull()
            click("lab_pin_Plan")
            generating = true
            settle()
            generating = false
            settle()
            assertThat(find("desktop_plan_step_6")).isNotNull()
            click("lab_pin_Plan")
            plan = plan(7, 12)
            settle()
            assertThat(find("desktop_plan_step_8")).isNotNull()
            assertThat(find("desktop_plan_step_1")).isNull()
            click("task_more_Plan")
            assertThat(find("desktop_plan_step_1")).isNotNull()
            click("task_more_Plan")
            assertThat(find("desktop_plan_step_1")).isNull()
        }
    }

    private fun plan(done: Int, total: Int = 6) = TaskPanelUiState(
        planId = "sample", title = "检查发布内容：保留完整的任务说明",
        currentStepTitle = if (done == total) "" else "步骤 ${done + 1}",
        currentStepId = if (done == total) "" else (done + 1).toString(),
        doneCount = done, totalCount = total, pendingCount = total - done,
        capsuleMode = TaskCapsuleMode.PENDING, shouldPulse = false,
        steps = (1..total).map { i ->
            TaskPanelStep(i.toString(), "步骤 $i", when {
                i <= done -> TaskPanelStepStatus.DONE
                i == done + 1 -> TaskPanelStepStatus.DOING
                else -> TaskPanelStepStatus.TODO
            }, 0, false)
        },
        isCompleted = done == total,
    )
}
