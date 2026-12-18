package com.promenar.infinity.ui.common

import com.promenar.infinity.ui.theme.keepCjkTailTogether
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.prompt_editor_cd_heading
import com.promenar.infinity.resources.prompt_editor_cd_undo
import com.promenar.infinity.resources.prompt_editor_discard_confirm
import com.promenar.infinity.resources.prompt_editor_discard_message
import com.promenar.infinity.resources.prompt_editor_discard_title
import com.promenar.infinity.resources.prompt_editor_tab_edit
import com.promenar.infinity.resources.shared_btn_close
import com.promenar.infinity.resources.shared_error_generic
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.jetbrains.compose.resources.stringResource
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UnifiedPromptEditorE2ETest {
    @get:Rule
    val rule = createComposeRule()

    private val resources
        get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @Test
    fun wrappedMultilineEditingReachesIdleAndSavesExactText() {
        val before = "需要自动换行的提示词内容".repeat(40) + "\n第二行"
        val edited = before + "\n新增内容😀"
        var saved: String? = null
        rule.setContent {
            InfinityTheme {
                UnifiedPromptEditor(
                    show = true,
                    onDismiss = {},
                    onSave = { saved = it; Result.success(Unit) },
                    initialText = before,
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_INPUT).performTextReplacement(edited)
        rule.waitForIdle()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE).performClick()
        rule.runOnIdle { assertThat(saved).isEqualTo(edited) }
    }

    @Test
    fun saveClosesEditorAndActionsMeetAccessibleContract() {
        var show by mutableStateOf(true)
        var saved: String? = null
        lateinit var editTabLabel: String
        rule.setContent {
            InfinityTheme {
                editTabLabel = stringResource(Res.string.prompt_editor_tab_edit)
                UnifiedPromptEditor(
                    show = show,
                    onDismiss = { show = false },
                    onSave = {
                        saved = it
                        Result.success(Unit)
                    },
                    initialText = "before",
                )
            }
        }

        val save = rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE).assertHasClickAction()
        val bounds = save.fetchSemanticsNode().boundsInRoot
        val minimumPx = 48f * resources.displayMetrics.density
        assertTrue(bounds.width >= minimumPx)
        assertTrue(bounds.height >= minimumPx)

        rule.onNodeWithText(editTabLabel)
            .assertIsSelected()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))

        save.performClick()
        rule.runOnIdle { assertThat(saved).isEqualTo("before") }
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .assertDoesNotExist()
    }

    @Test
    fun dirtyCloseRequiresExplicitConfirmation() {
        var show by mutableStateOf(true)
        lateinit var closeLabel: String
        lateinit var discardTitle: String
        lateinit var discardMessage: String
        lateinit var discardConfirm: String
        rule.setContent {
            InfinityTheme {
                closeLabel = stringResource(Res.string.shared_btn_close)
                discardTitle = stringResource(Res.string.prompt_editor_discard_title)
                discardMessage = stringResource(Res.string.prompt_editor_discard_message)
                discardConfirm = stringResource(Res.string.prompt_editor_discard_confirm)
                UnifiedPromptEditor(
                    show = show,
                    onDismiss = { show = false },
                    onSave = { Result.success(Unit) },
                    initialText = "before",
                )
            }
        }

        rule.onNodeWithText("before").performTextReplacement("after")
        rule.onNodeWithContentDescription(closeLabel)
            .performClick()

        rule.onNodeWithText(discardTitle)
            .assertIsDisplayed()
        rule.onNodeWithText(discardMessage.keepCjkTailTogether())
            .assertIsDisplayed()
        rule.onNodeWithText(discardConfirm).performClick()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .assertDoesNotExist()
    }

    @Test
    fun longContentAtTwoTimesFontScaleKeepsSaveReachable() {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                InfinityTheme {
                    UnifiedPromptEditor(
                        show = true,
                        onDismiss = {},
                        onSave = { Result.success(Unit) },
                        initialText = (1..200).joinToString("\n") { "第 $it 行 long prompt content" },
                    )
                }
            }
        }

        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    @Test
    fun slowSavePreventsDuplicateSubmissionAndClosesOnlyAfterSuccess() {
        var show by mutableStateOf(true)
        var calls = 0
        var dismissals = 0
        val persistence = CompletableDeferred<Result<Unit>>()
        rule.setContent {
            InfinityTheme {
                UnifiedPromptEditor(
                    show = show,
                    onDismiss = {
                        dismissals++
                        show = false
                    },
                    onSave = {
                        calls++
                        persistence.await()
                    },
                    initialText = "slow",
                )
            }
        }

        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE).performClick()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE).performClick()
        rule.runOnIdle {
            assertThat(calls).isEqualTo(1)
            assertThat(dismissals).isEqualTo(0)
        }

        persistence.complete(Result.success(Unit))
        rule.waitForIdle()
        rule.runOnIdle {
            assertThat(calls).isEqualTo(1)
            assertThat(dismissals).isEqualTo(1)
        }
    }

    @Test
    fun failedSaveKeepsEditorAndEditedTextVisible() {
        var show by mutableStateOf(true)
        lateinit var genericErrorLabel: String
        rule.setContent {
            InfinityTheme {
                genericErrorLabel = stringResource(Res.string.shared_error_generic)
                UnifiedPromptEditor(
                    show = show,
                    onDismiss = { show = false },
                    onSave = { Result.failure(IllegalStateException("repository failed")) },
                    initialText = "before",
                )
            }
        }

        rule.onNodeWithText("before").performTextReplacement("after")
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .performClick()
        rule.waitForIdle()

        rule.onNodeWithText("after").assertIsDisplayed()
        rule.onNodeWithText(genericErrorLabel).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .assertIsDisplayed()
    }

    @Test
    fun closeDuringSaveCancelsPersistenceAndKeepsEditorOpen() {
        var show by mutableStateOf(true)
        var cancelled = false
        lateinit var closeLabel: String
        rule.setContent {
            InfinityTheme {
                closeLabel = stringResource(Res.string.shared_btn_close)
                UnifiedPromptEditor(
                    show = show,
                    onDismiss = { show = false },
                    onSave = {
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    },
                    initialText = "draft",
                )
            }
        }

        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .performClick()
        rule.onNodeWithContentDescription(closeLabel)
            .performClick()
        rule.waitForIdle()

        rule.runOnIdle { assertThat(cancelled).isTrue() }
        rule.onNodeWithText("draft").assertIsDisplayed()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_SAVE)
            .assertIsDisplayed()
    }

    @Test
    fun headingButtonFormatsCurrentLineAndUndoRestoresIt() {
        lateinit var headingCd: String
        lateinit var undoCd: String
        rule.setContent {
            InfinityTheme {
                headingCd = stringResource(Res.string.prompt_editor_cd_heading)
                undoCd = stringResource(Res.string.prompt_editor_cd_undo)
                UnifiedPromptEditor(
                    show = true,
                    onDismiss = {},
                    onSave = { Result.success(Unit) },
                    initialText = "规则",
                )
            }
        }

        rule.onNodeWithContentDescription(headingCd).performClick()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_INPUT).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("# 规则")))
        rule.onNodeWithContentDescription(undoCd).performClick()
        rule.onNodeWithTag(UiTags.PROMPT_EDITOR_INPUT).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("规则")))
    }
}
