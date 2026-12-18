package com.promenar.infinity.ui.library

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.recording_entry
import com.promenar.infinity.ui.theme.InfinityTheme
import org.jetbrains.compose.resources.stringResource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryAddMenuTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun addMenuDismissesAndDispatchesExactlyTheSelectedAction() {
        val actions = mutableListOf<String>()
        lateinit var record: String
        val importFiles = rule.activity.getString(R.string.library_add_import)
        val note = rule.activity.getString(R.string.library_note_title)
        val add = rule.activity.getString(R.string.explorer_action_add_location)
        rule.setContent {
            InfinityTheme {
                record = stringResource(Res.string.recording_entry)
                LibraryAddMenu(
                    onRecord = { actions.add(record) },
                    onImport = { actions.add(importFiles) },
                    onNote = { actions.add(note) },
                )
            }
        }
        fun node(label: String) = rule.onNodeWithText(label)

        rule.onNodeWithContentDescription(add).performClick()
        node(record).assertIsDisplayed()
        node(importFiles).assertIsDisplayed()
        node(note).assertIsDisplayed()
        pressBack()
        node(record).assertDoesNotExist()
        rule.runOnIdle { assertEquals(emptyList<String>(), actions) }

        listOf(record, importFiles, note).forEach { action ->
            rule.onNodeWithContentDescription(add).performClick()
            node(action).performClick()
            node(action).assertDoesNotExist()
        }
        rule.runOnIdle { assertEquals(listOf(record, importFiles, note), actions) }
    }
}
