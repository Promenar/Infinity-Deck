package com.promenar.infinity.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsProperties
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.run_dock_pending_approvals
import com.promenar.infinity.resources.chat_execution_mode_pending_cd
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.promenar.infinity.data.model.TaskStep
import com.promenar.infinity.ui.chat.components.RunDetailContent
import com.promenar.infinity.ui.chat.components.RunDetailTab
import com.promenar.infinity.ui.chat.components.RunDockRow
import com.promenar.infinity.ui.chat.components.runDockState
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.Rule
import org.junit.Test

/** 运行坞：一句话读出当前步骤与进度，点按整行打开运行详情；待批准数交给盾牌，锁定触摸在顶栏。 */
class RunDockRowTest {
    @get:Rule val rule = createComposeRule()

    private val plan = requireNotNull(
        taskPanelUiState(
            listOf(
                TaskStep(id = "a", title = "列出工作区", status = "done", sortOrder = 0),
                TaskStep(id = "b", title = "查找 Markdown 文件", status = "doing", sortOrder = 1),
            ),
            isGenerating = true,
        ),
    )

    @Test
    fun readsCurrentStepAndOpensMatchingTab() {
        val opened = mutableListOf<RunDetailTab?>()
        rule.setContent {
            InfinityTheme {
                RunDockRow(
                    state = requireNotNull(runDockState(plan, true, 0, 1, 0, "进度", 3 * 60_000L)),
                    onOpen = { opened += it },
                )
            }
        }
        rule.onNodeWithTag(UiTags.CHAT_RUN_DOCK_MAIN)
            .assertContentDescriptionContains("查找 Markdown 文件", substring = true)
            .assertContentDescriptionContains("1/2", substring = true)
            .performClick()
        rule.onNodeWithTag(UiTags.CHAT_RUN_DOCK_JOBS, useUnmergedTree = true).assertExists()
        rule.onNodeWithTag(UiTags.CHAT_RUN_DOCK_SCOPE, useUnmergedTree = true).assertExists()
        // 状态面板入口已迁入顶栏功能面板入口，运行坞只有整行一个点按目标。
        rule.runOnIdle { assertThat(opened).containsExactly(null) }
    }

    @Test
    fun pendingApprovalsLeaveDockChipsInPlace() {
        lateinit var expectedLabel: String
        rule.setContent {
            InfinityTheme {
                expectedLabel = pluralStringResource(Res.plurals.run_dock_pending_approvals, 2, 2)
                RunDockRow(
                    state = requireNotNull(runDockState(plan, true, 2, 1, 0, "进度", null)),
                    onOpen = {},
                )
            }
        }
        val dockDescription = rule.onNodeWithTag(UiTags.CHAT_RUN_DOCK_MAIN)
            .assertContentDescriptionContains(expectedLabel, substring = true)
            .fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertThat(dockDescription).doesNotContain("1/2")
        rule.onNodeWithTag(UiTags.CHAT_RUN_DOCK_JOBS, useUnmergedTree = true).assertExists()
        rule.onNodeWithTag(UiTags.CHAT_TOUCH_LOCK_BUTTON).assertDoesNotExist()
    }

    @Test
    fun pendingShieldJumpsOnTapAndOpensMenuOnLongPress() {
        var jumps = 0
        lateinit var pending: String
        rule.setContent {
            InfinityTheme {
                pending = stringResource(Res.string.chat_execution_mode_pending_cd, 2)
                ExecutionModeButton(
                    com.promenar.infinity.ui.common.ExecutionMode.WORKSPACE,
                    onSelect = {},
                    pendingApprovals = 2,
                    onJumpToApproval = { jumps++ },
                )
            }
        }
        rule.onNodeWithTag(UiTags.CHAT_EXECUTION_MODE)
            .assertContentDescriptionContains(pending)
            .performClick()
        rule.runOnIdle { assertThat(jumps).isEqualTo(1) }
        rule.onNodeWithTag("${UiTags.CHAT_EXECUTION_MODE}_workspace").assertDoesNotExist()
        rule.onNodeWithTag(UiTags.CHAT_EXECUTION_MODE).performTouchInput { longClick() }
        rule.onNodeWithTag("${UiTags.CHAT_EXECUTION_MODE}_workspace").assertExists()
        rule.runOnIdle { assertThat(jumps).isEqualTo(1) }
    }

    @Test
    fun planFooterKeepsActionsWithoutRunStats() {
        val generating = androidx.compose.runtime.mutableStateOf(true)
        rule.setContent {
            InfinityTheme {
                Column {
                    RunDetailContent(
                        initialTab = RunDetailTab.PLAN,
                        plan = plan,
                        isGenerating = generating.value,
                        turnStartedAt = null,
                        activity = null,
                        stateBoard = null,
                        onDismiss = {},
                        onContinue = {},
                        onComplete = {},
                        onHidePlan = {},
                        onClearPlan = {},
                        onEditState = { _, _ -> null },
                        onRemoveState = { null },
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        nowMillis = 0L,
                    )
                }
            }
        }
        rule.onNodeWithTag(UiTags.CHAT_TASK_CONTINUE).assertDoesNotExist()
        rule.runOnIdle { generating.value = false }
        rule.onNodeWithTag(UiTags.CHAT_TASK_CONTINUE).assertExists()
    }
}
