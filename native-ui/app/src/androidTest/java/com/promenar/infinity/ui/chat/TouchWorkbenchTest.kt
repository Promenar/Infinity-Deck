package com.promenar.infinity.ui.chat

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.ui.common.LocalInfinityInspectorLayout
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.Rule
import org.junit.Test

class TouchWorkbenchTest {
    @get:Rule val rule = createComposeRule()

    private val session = Session("android-workbench", "test", title = "沿湖旅行手记首页")
    private val steps = listOf(
        "核对现有专题与素材", "整理封面和路线说明", "调整首屏标题与留白",
        "检查手机与平板布局", "检查链接和交互反馈", "导出网页及素材包",
    )
    private var done by mutableIntStateOf(3)
    private var count by mutableIntStateOf(6)
    private var running by mutableStateOf(true)
    private var wide by mutableStateOf(false)
    private var visible by mutableStateOf(true)
    private var continued = false

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalInfinityInspectorLayout provides wide) {
            InfinityTheme(darkTheme = true) {
                val plan = TaskPanelUiState(
                    planId = "sample", title = "沿湖旅行手记首页：调整首屏标题并检查移动版本",
                    currentStepTitle = steps.getOrNull(done).orEmpty(), currentStepId = (done + 1).toString(),
                    doneCount = done, totalCount = count, pendingCount = count - done,
                    capsuleMode = TaskCapsuleMode.PENDING, shouldPulse = false, isCompleted = done == count,
                    steps = (1..count).map { n ->
                        TaskPanelStep(n.toString(), steps.getOrNull(n - 1) ?: "检查项 $n", when {
                            n <= done -> TaskPanelStepStatus.DONE
                            n == done + 1 -> TaskPanelStepStatus.DOING
                            else -> TaskPanelStepStatus.TODO
                        }, 0, false)
                    },
                )
                ChatScreenContent(
                    state = ChatScreenState(
                        uiState = ChatUiState(session = session, isLoading = false, isGenerating = running),
                        taskPanel = plan, inspectorPages = if (visible) listOf(ChatPage.Run) else emptyList(),
                    ),
                    actions = ChatScreenActions(
                        onTextChange = {}, onSend = { _, _ -> },
                        onContinueTask = { continued = true },
                        onCompleteTask = { done = count },
                        onSetInspectorPages = { visible = it.isNotEmpty() },
                    ),
                )
            }
        }
    }

    private fun node(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true)

    @Test fun completedPlanStaysAvailableForReview() {
        show()
        node("task_fold_Plan").assertHeightIsAtLeast(48.dp)
        node("desktop_plan_info").assertWidthIsAtLeast(48.dp).performClick()
        node("desktop_plan_goal").assertExists()
        node("desktop_plan_info_close").performClick()
        rule.runOnIdle { done = 6 }
        node("desktop_plan_steps").assertExists()
        rule.runOnIdle { running = false }
        node("desktop_plan_steps").assertDoesNotExist()
        node("task_fold_Plan").performClick()
        node("desktop_plan_step_6").assertExists()
    }

    @Test fun longPlanCanExpandAndUserCanResumeOrComplete() {
        count = 12
        running = false
        show()
        node("desktop_plan_step_4").assertExists()
        node("desktop_plan_step_12").assertDoesNotExist()
        node("task_more_Plan").performScrollTo().performClick()
        node("desktop_plan_step_12").assertExists()
        node("task_more_Plan").performScrollTo().performClick()
        node(UiTags.CHAT_TASK_CONTINUE).performScrollTo().performClick()
        rule.runOnIdle { assertThat(continued).isTrue() }
        node(UiTags.CHAT_TASK_COMPLETE).performScrollTo().performClick()
        node("desktop_plan_steps").assertDoesNotExist()
    }
}
