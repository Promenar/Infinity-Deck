package com.promenar.infinity.ui.chat

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.Rule
import org.junit.Test

class ApprovalCardTagsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pendingApproval_exposesStableStateAndActionTags() {
        var approved = false
        var declined = false
        rule.setContent {
            InfinityTheme {
                ApprovalCard(
                    toolName = "write_file",
                    description = "test approval",
                    onApprove = { approved = true },
                    onDecline = { declined = true },
                )
            }
        }

        val fileEditTitle = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
            .getString(com.promenar.infinity.R.string.chat_step_file_edit_name)
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_CARD).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_REQUIRED).assertIsDisplayed()
        rule.onNodeWithText(fileEditTitle).assertIsDisplayed()
        rule.onNodeWithText("write_file").assertDoesNotExist()
        rule.onNodeWithText("Approve").assertIsDisplayed()
        rule.onNodeWithText("Reject").assertIsDisplayed()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_DECLINE).performClick()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_APPROVE).performClick()
        rule.runOnIdle {
            assertThat(declined).isTrue()
            assertThat(approved).isTrue()
        }
    }

    @Test
    fun exactQueueLabelsCurrentAndRemainingAndDisablesActionsInFlight() {
        rule.setContent {
            InfinityTheme {
                ApprovalCard(
                    toolName = "write_file",
                    description = "test approval",
                    calls = listOf(
                        ApprovalDisplayCall("write_file", "{path:a}", "file write"),
                        ApprovalDisplayCall("delete_file", "{path:b}", "delete"),
                    ),
                    enabled = false,
                )
            }
        }

        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val fileEditTitle = ctx.getString(com.promenar.infinity.R.string.chat_step_file_edit_name)
        val deleteFileTitle = ctx.getString(com.promenar.infinity.R.string.chat_approval_title_delete_file)
        rule.onNodeWithText("Current approval").assertDoesNotExist()
        rule.onNodeWithText("Up next: 1").assertIsDisplayed()
        rule.onNodeWithText("Approve current").assertIsDisplayed()
        rule.onNodeWithText("Reject current").assertIsDisplayed()
        rule.onNodeWithText(fileEditTitle).assertIsDisplayed()
        rule.onNodeWithText(deleteFileTitle).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_APPROVE).assertIsNotEnabled()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_DECLINE).assertIsNotEnabled()
        rule.onNodeWithContentDescription("Approve current write_file, risk file write, 1 remaining")
            .assertIsDisplayed()
    }

    @Test
    fun mcpAndUnknownCallsKeepTheirExactVisibleIds() {
        rule.setContent {
            InfinityTheme {
                ApprovalCard(
                    toolName = "mcp__files__remove", description = "Review the request",
                    calls = listOf(
                        ApprovalDisplayCall("mcp__files__remove", "{}", "External write"),
                        ApprovalDisplayCall("custom_unknown_tool", "{}", "Unknown risk"),
                    ),
                )
            }
        }
        rule.onNodeWithText("mcp__files__remove").assertIsDisplayed()
        rule.onNodeWithText("custom_unknown_tool").assertIsDisplayed()
    }

    @Test
    fun imageGenerationShowsMediaDirectoryInsteadOfUnknownTarget() {
        val unknown = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
            .getString(com.promenar.infinity.R.string.chat_approval_execution_target_unknown)
        rule.setContent {
            InfinityTheme {
                ApprovalCard(
                    toolName = "generate_image", description = "Review the request",
                    calls = listOf(ApprovalDisplayCall("generate_image", "{\"prompt\":\"apple\"}", "External write")),
                )
            }
        }
        rule.onNodeWithText("/media", substring = true).assertIsDisplayed()
        rule.onNodeWithText(unknown, substring = true).assertDoesNotExist()
    }

    @Test
    fun executedApproval_exposesExecutedStateWithoutActionTags() {
        rule.setContent {
            InfinityTheme {
                ApprovalCard(
                    toolName = "write_file",
                    description = "test approval",
                    isExecuted = true,
                )
            }
        }

        val fileEditTitle = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
            .getString(com.promenar.infinity.R.string.chat_step_file_edit_name)
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_CARD).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.CHAT_APPROVAL_EXECUTED).assertIsDisplayed()
        rule.onNodeWithText(fileEditTitle).assertIsDisplayed()
        rule.onAllNodesWithTag(UiTags.CHAT_APPROVAL_APPROVE).assertCountEquals(0)
        rule.onAllNodesWithTag(UiTags.CHAT_APPROVAL_DECLINE).assertCountEquals(0)
    }
}
