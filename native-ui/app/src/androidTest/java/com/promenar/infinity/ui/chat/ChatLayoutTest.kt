package com.promenar.infinity.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.common.MarkdownText
import com.promenar.infinity.ui.theme.InfinityTheme
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test

class ChatLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun toolbarAndActionRailKeepFortyDpTargets() = checkToolbar(1f)

    @Test fun enlargedTextKeepsToolbarOnOneLineAndTruncatesModel() = checkToolbar(1.3f)

    @Test fun markdownCodeHeaderKeepsThirtySixDpHeight() {
        rule.setContent {
            InfinityTheme {
                Box(Modifier.width(371.dp)) {
                    MarkdownText("```kotlin\nval answer = 42\n```", onContentChange = {})
                }
            }
        }
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag("CHAT_MARKDOWN_CODE_HEADER", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        val header = rule.onNodeWithTag("CHAT_MARKDOWN_CODE_HEADER", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertThat(abs(header.height / rule.density.density - 36f)).isAtMost(0.5f)
        rule.onNodeWithTag("CHAT_MARKDOWN_CODE_BODY", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun checkToolbar(fontScale: Float) {
        var modelOpened = false
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                InfinityTheme {
                    // 与会话页一致：输入区距屏幕左右 12dp，右侧加号与发送键共用操作区。
                    Box(Modifier.padding(horizontal = 12.dp).width(387.dp)) {
                        ChatInputBar(
                            text = "请比较这两份报告。",
                            onTextChange = {}, onSend = {},
                            modelName = "这是一个应当单行截断的超长模型名称",
                            onModelClick = { modelOpened = true },
                        )
                    }
                }
            }
        }
        val toolbar = rule.onNodeWithTag("chat_composer_toolbar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val add = rule.onNodeWithTag(UiTags.CHAT_ADD_ATTACHMENT).assertHasClickAction().fetchSemanticsNode()
        val send = rule.onNodeWithTag(UiTags.CHAT_GENERATION_ACTION).assertHasClickAction().fetchSemanticsNode()
        val model = rule.onNodeWithTag(UiTags.CHAT_MODEL_SELECTOR).fetchSemanticsNode().boundsInRoot
        val token = rule.onNodeWithTag(UiTags.CHAT_TOKEN_INDICATOR).fetchSemanticsNode().boundsInRoot
        val density = rule.density.density
        for (bounds in listOf(toolbar, add.boundsInRoot, send.boundsInRoot, model, token)) {
            assertThat(abs(bounds.height / density - 40f)).isAtMost(0.5f)
        }
        // 两个按钮与操作区底板之间各留 3dp。单行时三边等距，大字撑高时仍贴底。
        val island = rule.onNodeWithTag(UiTags.CHAT_INPUT_BAR_SURFACE, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val topGap = (add.boundsInRoot.top - island.top) / density
        val endGap = (island.right - send.boundsInRoot.right) / density
        val bottomGap = (island.bottom - send.boundsInRoot.bottom) / density
        assertThat(bottomGap).isWithin(0.5f).of(11f)
        assertThat(endGap).isWithin(0.5f).of(bottomGap)
        if (fontScale == 1f) {
            assertThat(topGap).isWithin(0.5f).of(bottomGap)
        } else {
            assertThat(topGap).isAtLeast(bottomGap - 0.5f)
        }
        assertThat(abs(add.boundsInRoot.center.x - send.boundsInRoot.center.x) / density).isAtMost(0.5f)
        assertThat(abs(add.boundsInRoot.bottom - send.boundsInRoot.top) / density).isAtMost(0.5f)
        assertThat(abs(toolbar.center.y - send.boundsInRoot.center.y) / density).isAtMost(0.5f)
        // 模型胶囊高 32dp，在 40dp 触控区内垂直居中，左侧和底部可见间距相等。
        val modelBottom = island.bottom - model.center.y - 16f * density
        assertThat((model.left - island.left) / density).isWithin(0.75f).of(modelBottom / density)
        for (bounds in listOf(model, token)) {
            assertThat(abs(bounds.center.y - toolbar.center.y) / density).isAtMost(0.5f)
        }
        assertWithMessage("发送按钮可见宽度 ${send.boundsInRoot.width / density}dp")
            .that(abs(send.boundsInRoot.width / density - 40f)).isAtMost(0.5f)
        assertWithMessage("加号按钮可见宽度 ${add.boundsInRoot.width / density}dp")
            .that(abs(add.boundsInRoot.width / density - 40f)).isAtMost(0.5f)
        for (node in listOf(add, send)) {
            assertWithMessage("触控宽度 ${node.touchBoundsInRoot.width / density}dp")
                .that(node.touchBoundsInRoot.width / density).isAtLeast(48f - 0.5f)
            assertWithMessage("触控高度 ${node.touchBoundsInRoot.height / density}dp")
                .that(node.touchBoundsInRoot.height / density).isAtLeast(48f - 0.5f)
        }
        assertThat(model.right).isAtMost(token.left + 0.5f * density)
        assertThat(token.right).isAtMost(send.boundsInRoot.left)
        rule.onNodeWithTag(UiTags.CHAT_MODEL_SELECTOR).performClick()
        rule.runOnIdle { assertThat(modelOpened).isTrue() }
        rule.onNodeWithTag(UiTags.CHAT_TOKEN_INDICATOR).performClick()
        rule.onNodeWithTag("context_usage_compact_now").assertIsDisplayed()
    }

    @Test fun topBarShowsOnlyOneSingleLineTitleAndKeepsRenameAction() {
        var renamed = false
        val title = "会话标题很长也必须在同一行截断，不得显示智能体副标题"
        rule.setContent {
            InfinityTheme {
                Box(Modifier.width(411.dp)) {
                    ChatTopBar(title, {}, {}, {}, onClearHistory = {}, onRename = { renamed = true }, onDeleteSession = {})
                }
            }
        }
        val bar = rule.onNodeWithTag("chat_top_bar").fetchSemanticsNode().boundsInRoot
        val titleBounds = rule.onNodeWithTag("chat_top_title").fetchSemanticsNode().boundsInRoot
        val density = rule.density.density
        assertThat(abs(bar.height / density - 56f)).isAtMost(0.5f)
        assertThat(titleBounds.height / density).isAtMost(48f + 0.5f)
        rule.onAllNodesWithText(title).assertCountEquals(1)
        rule.onNodeWithTag("chat_top_title").performClick()
        rule.runOnIdle { assertThat(renamed).isTrue() }
    }

    @Test fun wideTopBarKeepsOnlyOptionsMenuWhileNarrowShowsPanelHubBesideMenu() {
        val resources = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.resources
        var wide by mutableStateOf(true)
        val entries = chatPanelHubEntries(ChatPanelHubSignals(), summary = { null }, onOpen = {})
        rule.setContent {
            InfinityTheme {
                Box(Modifier.width(if (wide) 814.dp else 411.dp)) {
                    ChatTopBar(
                        "会话", {}, {}, {}, onClearHistory = {}, onRename = {}, onDeleteSession = {},
                        panelHub = entries.takeUnless { wide },
                    )
                }
            }
        }
        rule.onNodeWithTag(UiTags.CHAT_OPTIONS).assertIsDisplayed()
        rule.onAllNodesWithTag(PanelHubTags.BUTTON).assertCountEquals(0)

        wide = false
        // 窄窗口顶栏是功能面板入口与选项菜单；功能面板不再出现在选项菜单里，运行模式只在状态行切换。
        rule.onNodeWithTag(PanelHubTags.BUTTON).assertIsDisplayed()
        val hub = rule.onNodeWithTag(PanelHubTags.BUTTON).getUnclippedBoundsInRoot()
        val options = rule.onNodeWithTag(UiTags.CHAT_OPTIONS).getUnclippedBoundsInRoot()
        assertThat(hub.right.value).isAtMost(options.left.value + 1f)
        rule.onNodeWithTag(UiTags.CHAT_OPTIONS).performClick()
        rule.onNodeWithTag(UiTags.CHAT_SESSION_SETTINGS).assertIsDisplayed()
        rule.onAllNodesWithTag(PanelHubTags.item(ChatPage.Explorer)).assertCountEquals(0)
        rule.onAllNodesWithText(resources.getString(com.promenar.infinity.R.string.run_mode_title), substring = true).assertCountEquals(0)
    }

    @Test fun panelHubListsEveryPanelWithUnusedAgentPanelsDisabledAtTheEnd() {
        val opened = mutableListOf<ChatPage>()
        val entries = chatPanelHubEntries(
            ChatPanelHubSignals(pendingApprovals = 2, hasStateBoard = true),
            summary = { null },
            onOpen = { opened += it },
        )
        rule.setContent {
            InfinityTheme {
                Box(Modifier.width(411.dp)) {
                    ChatTopBar("会话", {}, {}, {}, onClearHistory = {}, onRename = {}, onDeleteSession = {}, panelHub = entries)
                }
            }
        }
        rule.onNodeWithTag(PanelHubTags.BUTTON_PENDING, useUnmergedTree = true).assertExists()
        rule.onNodeWithTag(PanelHubTags.BUTTON).performClick()
        entries.forEach { rule.onNodeWithTag(PanelHubTags.item(it.page)).assertExists() }
        rule.onNodeWithTag(PanelHubTags.item(ChatPage.Canvas)).assertDoesNotExist()
        rule.onNodeWithTag(PanelHubTags.item(ChatPage.Explorer)).assertIsEnabled()
        rule.onNodeWithTag(PanelHubTags.item(ChatPage.Git)).performClick()
        rule.runOnIdle { assertThat(opened).containsExactly(ChatPage.Git) }
    }

    @Test fun inspectorHeaderActionsStayAboveOverviewAndExecutionTabs() {
        var collapsed = false
        var selected by mutableStateOf(ChatPage.Run)
        rule.setContent {
            InfinityTheme {
                ChatInspectorCard(
                    root = selected,
                    entries = chatPanelHubEntries(
                        ChatPanelHubSignals(generating = true, canvasCandidates = 2, browser = com.promenar.infinity.data.browser.BrowserMode.AGENT),
                        summary = { null },
                        onOpen = { selected = it },
                    ),
                    widened = false,
                    onToggleWiden = {},
                    onCollapse = { collapsed = true },
                    modifier = Modifier.width(360.dp).height(600.dp),
                    onLockTouch = {},
                ) {}
            }
        }
        val card = rule.onNodeWithTag(com.promenar.infinity.ui.common.InfinityPaneTags.INSPECTOR).getUnclippedBoundsInRoot()
        val collapse = rule.onNodeWithTag(ChatInspectorTags.COLLAPSE).getUnclippedBoundsInRoot()
        val widen = rule.onNodeWithTag(ChatInspectorTags.WIDEN).getUnclippedBoundsInRoot()
        val tab = rule.onNodeWithTag(ChatInspectorTags.tab(ChatPage.Run)).getUnclippedBoundsInRoot()
        val execution = rule.onNodeWithTag(ChatInspectorTags.tab(ChatPage.Execution)).getUnclippedBoundsInRoot()
        assertThat((collapse.top - card.top).value).isAtMost(8f)
        assertThat((card.right - collapse.right).value).isAtMost(8f)
        assertThat(widen.right.value).isAtMost(collapse.left.value)
        assertThat(abs((widen.top - collapse.top).value)).isAtMost(1f)
        assertThat((card.bottom - tab.bottom).value).isAtMost(8f)
        assertThat(tab.right.value).isAtMost(execution.left.value)
        assertThat(execution.top.value).isEqualTo(tab.top.value)
        assertThat(tab.top.value).isGreaterThan(collapse.bottom.value)
        rule.onNodeWithTag(ChatInspectorTags.tab(ChatPage.Execution)).performClick().assertIsSelected()
        rule.runOnIdle { assertThat(selected).isEqualTo(ChatPage.Execution) }
        rule.onNodeWithTag(ChatInspectorTags.COLLAPSE).performClick()
        assertThat(collapsed).isTrue()
    }
}
