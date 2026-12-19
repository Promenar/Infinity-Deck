package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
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
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.desktop.DesktopVerificationSeeder
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.EventQueue
import java.io.File
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
class DesktopDirectoryAndPaletteUxTest {
    @TempDir lateinit var temp: File

    @Test
    fun `快速查找命令面板动效参数满足顶部锚定弹性进出规范`() {
        assertThat(DesktopCommandPaletteMotion.CardEnterMillis).isAtLeast(200)
        assertThat(DesktopCommandPaletteMotion.CardExitMillis).isLessThan(DesktopCommandPaletteMotion.CardEnterMillis)
        assertThat(DesktopCommandPaletteMotion.EnterInitialScale).isLessThan(0.96f)
        assertThat(DesktopCommandPaletteMotion.EnterOffsetYDp).isLessThan(0f)
        assertThat(DesktopCommandPaletteMotion.ExitOffsetYDp).isLessThan(0f)
    }

    @Test
    fun `对话侧栏顶栏常态显示标题与纯图标按钮，点击快速查找或筛选正确切换且开启新右键菜单管线`() {
        DesktopVerificationSeeder.seedAndRun(temp) { graph, seed ->
            var state by mutableStateOf(DesktopRootUiState())
            val scene = onUi {
                ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
                    CompositionLocalProvider(LocalDesktopReduceMotion provides true) {
                        DesktopAppRoot(
                            graph = graph,
                            uiState = state,
                            onUiStateChange = { state = it },
                            bypassOnboarding = true,
                            initialSessionId = seed.primarySessionId,
                        )
                    }
                }
            }
            fun nodes(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(nodes(it)) }
            }
            fun findNode(matches: (SemanticsNode) -> Boolean): SemanticsNode? = onUi {
                scene.render(System.nanoTime()).close()
                scene.semanticsOwners.asSequence().flatMap { nodes(it.unmergedRootSemanticsNode) }.firstOrNull(matches)
            }
            fun awaitNode(description: String, matches: (SemanticsNode) -> Boolean): SemanticsNode {
                val deadline = System.nanoTime() + 12_000_000_000L
                do {
                    val found = findNode(matches)
                    if (found != null) return found
                    Thread.sleep(20)
                } while (System.nanoTime() < deadline)
                error("未找到$description")
            }
            fun tagged(tag: String) = awaitNode(tag) { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            try {
                val titleNode = tagged("desktop_directory_title")
                assertThat(titleNode.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text).isNotEmpty()
                assertThat(ComposeFoundationFlags.isNewContextMenuEnabled).isTrue()

                // 常态顶栏不再渲染伪输入框，仅在点击筛选后展开真实筛选框。
                assertThat(findNode { it.config.getOrNull(SemanticsProperties.TestTag) == UiTags.HUB_SEARCH }).isNull()

                val quickOpenButton = tagged("desktop_quick_open")
                val quickOpenClickable = nodes(quickOpenButton).firstOrNull {
                    it.config.getOrNull(SemanticsActions.OnClick) != null
                } ?: quickOpenButton
                onUi { check(quickOpenClickable.config[SemanticsActions.OnClick].action?.invoke() == true) }
                assertThat(state.commandPaletteOpen).isTrue()
                tagged("desktop_commands")
                tagged("quick_result_chat:${seed.primarySessionId}")

                onUi { state = state.copy(commandPaletteOpen = false) }
                val filterButton = tagged("desktop_directory_filter")
                val filterClickable = nodes(filterButton).firstOrNull {
                    it.config.getOrNull(SemanticsActions.OnClick) != null
                } ?: filterButton
                onUi { check(filterClickable.config[SemanticsActions.OnClick].action?.invoke() == true) }
                tagged(UiTags.HUB_SEARCH)
            } finally {
                onUi { scene.close() }
            }
        }
    }

    private fun <T> onUi(action: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return result!!.getOrThrow()
    }
}
