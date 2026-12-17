package com.promenar.infinity.ui.annotation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.promenar.infinity.R
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AnnotationHeaderInteractionTest {
    @get:Rule val rule = createComposeRule()
    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val close get() = rule.onNodeWithContentDescription(resources.getString(R.string.annotation_cd_close))

    private fun openBoard(onDismiss: () -> Unit, onExport: suspend () -> Unit = {}) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f)) {
                InfinityTheme {
                    ImageAnnotationEditor(
                        target = AnnotationTarget.Sketch(),
                        readWorkspaceImage = { error("空白草图无需读取文件") },
                        onExport = { onExport() },
                        onDismiss = onDismiss,
                    )
                }
            }
        }
        rule.waitUntil(8_000) { rule.onAllNodesWithTag(UiTags.ANNOTATION_STAGE).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun closeAndDoneFlankTheSizeChoices() {
        var dismissed = false
        openBoard(onDismiss = { dismissed = true })
        val exit = close.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val done = rule.onNodeWithTag(UiTags.ANNOTATION_DONE).assertIsDisplayed()
        val first = rule.onNodeWithText("1:1").assertIsDisplayed()
        val last = rule.onNodeWithText("9:16").assertIsDisplayed()
        assertTrue(exit.fetchSemanticsNode().boundsInRoot.right <= first.fetchSemanticsNode().boundsInRoot.left)
        assertTrue(done.fetchSemanticsNode().boundsInRoot.left >= last.fetchSemanticsNode().boundsInRoot.right)
        last.performClick().assertIsSelected()
        close.performClick()
        rule.runOnIdle { assertTrue(dismissed) }
    }

    @Test fun drawingRequiresConfirmationAndExportBlocksDismissal() {
        var dismissed = false
        val writing = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val written = CompletableDeferred<Unit>()
        openBoard(onDismiss = { dismissed = true }) {
            writing.complete(Unit)
            finish.await()
            written.complete(Unit)
        }
        rule.onNodeWithTag(UiTags.ANNOTATION_STAGE).performTouchInput {
            swipe(center, center + Offset(48f, 60f))
        }
        close.performClick()
        rule.onNodeWithText(resources.getString(R.string.annotation_discard_cancel)).performClick()
        rule.onNodeWithTag(UiTags.ANNOTATION_DONE).performClick()
        try {
            rule.waitUntil(8_000) { writing.isCompleted }
            close.assertIsNotEnabled()
            rule.runOnIdle { assertFalse(dismissed) }
        } finally {
            finish.complete(Unit)
        }
        rule.waitUntil(8_000) { written.isCompleted }
    }
}
