package com.promenar.infinity.desktop.ui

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
import com.promenar.infinity.desktop.DesktopVerificationSeeder
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.EventQueue
import java.io.File
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalComposeUiApi::class)
class DesktopCommandNavigationTest {
    @TempDir lateinit var temp: File

    @Test fun `助手编辑页退回后将跳转交给重新挂载的会话栏`() {
        DesktopVerificationSeeder.seedAndRun(temp) { graph, seed ->
            var state by mutableStateOf(DesktopRootUiState())
            val scene = onUi {
                ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
                    CompositionLocalProvider(LocalDesktopReduceMotion provides true) {
                        DesktopAppRoot(graph, state, { state = it },
                            bypassOnboarding = true, initialSessionId = seed.primarySessionId)
                    }
                }
            }
            fun nodes(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(nodes(it)) }
            }
            fun awaitNode(description: String, matches: (SemanticsNode) -> Boolean): SemanticsNode {
                val deadline = System.nanoTime() + 12_000_000_000L
                do {
                    val found = onUi {
                        scene.render(System.nanoTime()).close()
                        scene.semanticsOwners.asSequence().flatMap { nodes(it.unmergedRootSemanticsNode) }
                            .firstOrNull(matches)
                    }
                    if (found != null) return found
                    Thread.sleep(20)
                } while (System.nanoTime() < deadline)
                error("未找到$description")
            }
            fun tagged(tag: String) = awaitNode(tag) { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            fun title(text: String) = awaitNode(text) {
                // 左侧目录始终保留两条记录，只校验对话区标题。
                it.boundsInRoot.left > 330f && it.config.getOrNull(SemanticsProperties.Text)?.any { s -> s.text == text } == true
            }
            try {
                title("macOS 单代码库总装验收")
                val agent = tagged("hub_agent_card:agent-desktop-architect")
                onUi { check(agent.config[SemanticsActions.CustomActions][1].action()) }
                // 等待整个会话目录退出组合，再模拟菜单发出的快速查找请求。
                tagged("agent_edit_avatar_row")
                onUi { state = state.copy(commandPaletteOpen = true) }
                val result = tagged("quick_result_chat:session-desktop-verify-release")
                onUi { check(result.config[SemanticsActions.OnClick].action?.invoke() == true) }
                title("桌面端外观与交互核对清单")
                check(!state.commandPaletteOpen)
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
