package com.promenar.infinity.ui.chat

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import org.junit.Rule
import org.junit.Test

class ChatProviderSwitchSurfaceTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun selectingAnotherProviderModel_dispatchesStableCompositeId() {
        val first = model("provider-a::alpha", "Alpha", "Provider A")
        val second = model("provider-b::beta", "Beta", "Provider B")
        var selected: String? = null

        rule.setContent {
            InfinityTheme {
                ModelPanel(
                    selectedModelId = first.id,
                    onSelect = { selected = it },
                    allModels = listOf(first, second),
                )
            }
        }

        rule.onNodeWithTag(UiTags.CHAT_MODEL_LIST).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.chatModelOption(first.id)).assertIsSelected()
        rule.onNodeWithTag(UiTags.chatModelOption(second.id)).assertIsNotSelected()
        val firstRow = hasAnyAncestor(hasTestTag(UiTags.chatModelOption(first.id)))
        rule.onNode(hasText("Provider A") and firstRow, useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasContentDescription("8192", substring = true) and firstRow, useUnmergedTree = true).assertIsDisplayed()
        val secondRow = hasAnyAncestor(hasTestTag(UiTags.chatModelOption(second.id)))
        rule.onNode(hasText("Provider B") and secondRow, useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasContentDescription("8192", substring = true) and secondRow, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag(UiTags.chatModelOption(second.id)).performClick()
        rule.runOnIdle { assertThat(selected).isEqualTo(second.id) }
    }

    private fun model(id: String, name: String, provider: String) = ModelInfo(
        name = name,
        id = id,
        description = "E2E model",
        enabled = true,
        type = "chat",
        contextLength = 8192,
        capabilities = listOf("chat"),
        providerName = provider,
        providerId = id.substringBefore("::"),
    )
}
