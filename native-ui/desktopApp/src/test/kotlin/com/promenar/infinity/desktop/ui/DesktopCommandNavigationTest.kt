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
import com.promenar.infinity.navigation.NavDestinations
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

    @Test fun `后台保活设置页在跨工作区深链切换至录音整理设置时左右双栏同步刷新`() {
        DesktopVerificationSeeder.seedAndRun(temp) { graph, seed ->
            var state by mutableStateOf(DesktopRootUiState(workspace = DesktopWorkspace.SYNC))
            var externalSettingsRequest by mutableStateOf<Pair<String, Int>?>(null)
            val scene = onUi {
                ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
                    CompositionLocalProvider(LocalDesktopReduceMotion provides true) {
                        DesktopAppRoot(
                            graph = graph,
                            uiState = state,
                            onUiStateChange = { state = it },
                            bypassOnboarding = true,
                            initialSessionId = seed.primarySessionId,
                            externalOpenSettingsRouteRequest = externalSettingsRequest,
                        )
                    }
                }
            }
            fun nodes(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
                yield(node)
                node.children.forEach { yieldAll(nodes(it)) }
            }
            fun allNodes(): List<SemanticsNode> = onUi {
                scene.render(System.nanoTime()).close()
                scene.semanticsOwners.asSequence().flatMap { nodes(it.unmergedRootSemanticsNode) }.toList()
            }
            fun awaitCondition(description: String, predicate: (List<SemanticsNode>) -> Boolean) {
                val deadline = System.nanoTime() + 12_000_000_000L
                do {
                    if (predicate(allNodes())) return
                    Thread.sleep(20)
                } while (System.nanoTime() < deadline)
                error("等待条件超时：$description")
            }
            fun hasTag(list: List<SemanticsNode>, tag: String): Boolean =
                list.any { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            try {
                // 1. 首次挂载设置工作区并停留在「跨设备同步」。
                awaitCondition("跨设备同步右栏挂载") { hasTag(it, "sync_mode_segmented") }

                // 2. 切往聊天工作区，使设置工作区转入后台保活。
                onUi { state = state.copy(workspace = DesktopWorkspace.CHAT) }
                awaitCondition("聊天工作区激活") { list ->
                    list.any {
                        it.boundsInRoot.left > 330f &&
                            it.config.getOrNull(SemanticsProperties.Text)?.any { s -> s.text == "macOS 单代码库总装验收" } == true
                    }
                }

                // 3. 模拟从录音工作台深链跳转「录音整理设置」：右栏必须实际切换至录音整理设置，绝不滞留跨设备同步。
                onUi { externalSettingsRequest = NavDestinations.RECORDING_SETTINGS to 1 }
                awaitCondition("录音整理设置右栏同步切换") { list ->
                    state.workspace == DesktopWorkspace.SETTINGS &&
                        hasTag(list, "recording_cloud_model_row") &&
                        !hasTag(list, "sync_mode_segmented")
                }

                // 4. 再次转入后台保活并深链切回「跨设备同步」，验证双栏往返切换同样完全同步。
                onUi { state = state.copy(workspace = DesktopWorkspace.CHAT) }
                awaitCondition("返回聊天工作区") { list ->
                    list.any {
                        it.boundsInRoot.left > 330f &&
                            it.config.getOrNull(SemanticsProperties.Text)?.any { s -> s.text == "macOS 单代码库总装验收" } == true
                    }
                }
                onUi { externalSettingsRequest = NavDestinations.CROSS_DEVICE_SYNC to 2 }
                awaitCondition("跨设备同步右栏往返同步切换") { list ->
                    state.workspace == DesktopWorkspace.SETTINGS &&
                        hasTag(list, "sync_mode_segmented") &&
                        !hasTag(list, "recording_cloud_model_row")
                }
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
