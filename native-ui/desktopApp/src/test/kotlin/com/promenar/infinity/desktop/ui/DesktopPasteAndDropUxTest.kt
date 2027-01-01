package com.promenar.infinity.desktop.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.desktop.DesktopVerificationSeeder
import com.promenar.infinity.desktop.dragdrop.DesktopWindowDropTarget
import com.promenar.infinity.desktop.dragdrop.desktopWindowDragAndDropBridge
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.DesktopDropRegistry
import com.promenar.infinity.ui.common.LocalDesktopDropRegistry
import com.promenar.infinity.ui.common.RegisterDesktopDropTarget
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.awt.EventQueue
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
class DesktopPasteAndDropUxTest {
    @TempDir
    lateinit var temp: File

    @Test
    fun `真实桌面会话输入框右键粘贴系统剪贴板文本可正确写入输入框`() {
        if (java.awt.GraphicsEnvironment.isHeadless()) return
        withRestoredClipboard(StringSelection("系统剪贴板右键粘贴实测文本")) {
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
                try {
                    val inputNode = awaitTaggedNode(scene, UiTags.CHAT_INPUT)
                    rightClickAndClickPaste(scene, inputNode.boundsInRoot.center)
                    val updated = awaitNode(scene, "粘贴后的输入文本") { node ->
                        node.config.getOrNull(SemanticsProperties.TestTag) == UiTags.CHAT_INPUT &&
                            node.config.getOrNull(SemanticsProperties.EditableText)?.text?.contains("系统剪贴板右键粘贴实测文本") == true
                    }
                    assertThat(updated.config.getOrNull(SemanticsProperties.EditableText)?.text)
                        .contains("系统剪贴板右键粘贴实测文本")
                } finally {
                    onUi { scene.close() }
                }
            }
        }
    }

    @Test
    fun `真实桌面会话输入框右键粘贴系统剪贴板截图时粘贴保持可用并附加图片`() {
        if (java.awt.GraphicsEnvironment.isHeadless()) return
        val screenshot = BufferedImage(48, 36, BufferedImage.TYPE_INT_ARGB)
        val imageTransferable = object : Transferable {
            override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)
            override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor.equals(DataFlavor.imageFlavor)
            override fun getTransferData(flavor: DataFlavor): Any {
                if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
                return screenshot
            }
        }
        withRestoredClipboard(imageTransferable) {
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
                try {
                    val inputNode = awaitTaggedNode(scene, UiTags.CHAT_INPUT)
                    rightClickAndClickPaste(scene, inputNode.boundsInRoot.center)
                    // 粘贴图片成功后输入框上方出现附件缩略图角标。
                    val badge = awaitNode(scene, "图片粘贴后的附件缩略图") { node ->
                        node.config.getOrNull(SemanticsProperties.TestTag) == UiTags.chatImageAnnotationBadge(0)
                    }
                    assertThat(badge).isNotNull()
                } finally {
                    onUi { scene.close() }
                }
            }
        }
    }

    @Test
    fun `Compose根容器拖放桥接挂载到真实桌面根布局后正确路由拖放注册表`() {
        val registry = DesktopDropRegistry()
        var lastPreview: DesktopDropPreview? = null
        var dropped: List<File> = emptyList()
        val scene = onUi {
            ImageComposeScene(width = 480, height = 320, density = Density(1f)) {
                InfinityTheme {
                    CompositionLocalProvider(LocalDesktopDropRegistry provides registry) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .desktopWindowDragAndDropBridge(registry),
                        ) {
                            RegisterDesktopDropTarget(
                                enabled = true,
                                priority = 10,
                                onDragChanged = { lastPreview = it },
                                onDrop = { files ->
                                    dropped = files
                                    true
                                },
                            )
                        }
                    }
                }
            }
        }
        try {
            onUi { scene.render(System.nanoTime()).close() }
            assertThat(registry.hasActiveTarget()).isTrue()
            val sample = listOf(File("/tmp/cross-app-drop.png"))
            registry.dispatchDragChanged(DesktopDropPreview(files = sample, hasImageFlavor = true))
            assertThat(lastPreview?.files).isEqualTo(sample)
            assertThat(registry.dispatchDrop(sample)).isTrue()
            assertThat(dropped).isEqualTo(sample)
            assertThat(lastPreview).isNull()
        } finally {
            onUi { scene.close() }
        }
    }

    @Test
    fun `从剧场切回常规对话后拖入普通PNG仅命中对话且命令面板打开时屏蔽拖放`() {
        DesktopVerificationSeeder.seedAndRun(temp) { graph, seed ->
            val registry = DesktopDropRegistry()
            val plainPng = File(temp, "plain-screenshot.png").also { file ->
                ImageIO.write(BufferedImage(32, 24, BufferedImage.TYPE_INT_ARGB), "png", file)
            }
            var state by mutableStateOf(DesktopRootUiState(workspace = DesktopWorkspace.THEATER))
            val scene = onUi {
                ImageComposeScene(width = 1440, height = 900, density = Density(1f)) {
                    CompositionLocalProvider(
                        LocalDesktopReduceMotion provides true,
                        LocalDesktopDropRegistry provides registry,
                    ) {
                        DesktopAppRoot(
                            graph = graph,
                            uiState = state,
                            onUiStateChange = { state = it },
                            bypassOnboarding = true,
                            initialSessionId = seed.primarySessionId,
                            initialTheaterRoomId = seed.primaryTheaterRoomId,
                        )
                    }
                }
            }
            try {
                // 先在剧场完成挂载，确保剧场舞台（priority=15）进入桌面保活集合。
                awaitNode(scene, "剧场已注册拖放目标") { _ -> registry.hasActiveTarget() }
                // 切回常规对话工作区，后台保活的剧场必须立即注销，绝不劫持对话拖放。
                onUi { state = state.copy(workspace = DesktopWorkspace.CHAT) }
                awaitTaggedNode(scene, UiTags.CHAT_INPUT)
                assertThat(registry.hasActiveTarget()).isTrue()

                onUi {
                    registry.dispatchDragChanged(
                        DesktopDropPreview(files = listOf(plainPng), hasImageFlavor = true),
                    )
                    scene.render(System.nanoTime()).close()
                }
                val overlay = awaitTaggedNode(scene, "desktop_drop_overlay")
                val overlayTexts = onUi {
                    collectNodes(overlay).flatMap { node ->
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
                    }.toList()
                }
                assertThat(overlayTexts.any { it.contains("对话") || it.contains("纯会话") }).isTrue()
                assertThat(overlayTexts.any { it.contains("角色卡") || it.contains("文件夹路径") }).isFalse()

                onUi {
                    assertThat(registry.dispatchDrop(listOf(plainPng))).isTrue()
                    scene.render(System.nanoTime()).close()
                }
                // 拖入的普通 PNG 正常挂入对话输入框图片条，且不弹出剧场无角色卡文本块错误。
                val attachedImageRemoveButton = awaitNode(scene, "对话拖入普通PNG后的移除图片按钮") { node ->
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { desc ->
                        desc == "移除图片" ||
                            desc.startsWith("移除图片 ") ||
                            desc.equals("Remove image", ignoreCase = true) ||
                            desc.startsWith("Remove image ", ignoreCase = true)
                    }
                }
                assertThat(attachedImageRemoveButton).isNotNull()
                val allTexts = onUi {
                    scene.semanticsOwners.asSequence()
                        .flatMap { collectNodes(it.unmergedRootSemanticsNode) }
                        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().asSequence() }
                        .map { it.text }
                        .toList()
                }
                assertThat(allTexts.any { it.contains("没有可用的角色卡文本块") }).isFalse()

                // 打开 ⌘K 命令面板时屏蔽底层工作区拖放接收器。
                onUi {
                    state = state.copy(commandPaletteOpen = true)
                    scene.render(System.nanoTime()).close()
                }
                awaitNode(scene, "命令面板遮挡下注销拖放目标") { _ -> !registry.hasActiveTarget() }
            } finally {
                onUi { scene.close() }
            }
        }
    }

    private fun rightClickAndClickPaste(scene: ImageComposeScene, position: Offset) {
        onUi {
            scene.render(System.nanoTime()).close()
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = position,
                buttons = PointerButtons(isSecondaryPressed = true),
                button = PointerButton.Secondary,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = position,
                buttons = PointerButtons(),
                button = PointerButton.Secondary,
            )
            scene.render(System.nanoTime()).close()
        }
        val menuNode = awaitTaggedNode(scene, "desktop_text_context_menu")
        val clickablePaste = onUi {
            collectNodes(menuNode).firstOrNull { node ->
                node.config.getOrNull(SemanticsActions.OnClick) != null &&
                    collectNodes(node).any { child ->
                        child.config.getOrNull(SemanticsProperties.Text).orEmpty().any {
                            it.text == "粘贴" || it.text.equals("Paste", ignoreCase = true)
                        }
                    }
            }
        }
        assertThat(clickablePaste).isNotNull()
        assertThat(clickablePaste!!.config.getOrNull(SemanticsProperties.Disabled)).isNull()
        onUi {
            check(clickablePaste.config[SemanticsActions.OnClick].action?.invoke() == true)
            scene.render(System.nanoTime()).close()
        }
    }

    private fun collectNodes(node: SemanticsNode): Sequence<SemanticsNode> = sequence {
        yield(node)
        node.children.forEach { yieldAll(collectNodes(it)) }
    }

    private fun findNode(scene: ImageComposeScene, matches: (SemanticsNode) -> Boolean): SemanticsNode? = onUi {
        scene.render(System.nanoTime()).close()
        scene.semanticsOwners.asSequence().flatMap { collectNodes(it.unmergedRootSemanticsNode) }.firstOrNull(matches)
    }

    private fun awaitNode(scene: ImageComposeScene, description: String, matches: (SemanticsNode) -> Boolean): SemanticsNode {
        val deadline = System.nanoTime() + 12_000_000_000L
        do {
            val found = findNode(scene, matches)
            if (found != null) return found
            Thread.sleep(20)
        } while (System.nanoTime() < deadline)
        error("未找到$description")
    }

    private fun awaitTaggedNode(scene: ImageComposeScene, tag: String): SemanticsNode =
        awaitNode(scene, tag) { it.config.getOrNull(SemanticsProperties.TestTag) == tag }

    private fun withRestoredClipboard(replacement: Transferable, block: () -> Unit) {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        val previous = runCatching { clipboard.getContents(null) }.getOrNull()
        clipboard.setContents(replacement, null)
        try {
            block()
        } finally {
            if (previous != null) {
                runCatching { clipboard.setContents(previous, null) }
            }
        }
    }

    private fun <T> onUi(action: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return result!!.getOrThrow()
    }
}
