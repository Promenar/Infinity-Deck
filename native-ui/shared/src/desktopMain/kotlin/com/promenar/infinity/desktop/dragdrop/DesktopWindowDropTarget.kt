package com.promenar.infinity.desktop.dragdrop

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.DesktopDropRegistry
import java.awt.Component
import java.awt.Container
import java.awt.EventQueue
import java.awt.Window
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.event.ContainerAdapter
import java.awt.event.ContainerEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.util.IdentityHashMap
import javax.swing.JFrame

/**
 * macOS / JVM 桌面窗口原生拖放桥接：
 * 1. 全深度遍历窗口与 Swing/AWT/SkiaLayer 子树并监听动态子组件挂载，统一以 `COPY | MOVE | LINK` 接管跨应用拖放；
 * 2. 同步提供 Compose 原生 `Modifier.desktopWindowDragAndDropBridge` 兜底，确保即便 `ComposeSceneMediator`
 *    的 `AwtDragAndDropManager` 接管某层容器，拖入事件仍直达同一套 [DesktopDropRegistry] 而绝不误拒；
 * 3. 委托 [DesktopTransferableExtractor] 兼容 Finder、浏览器、微信、截图与 `MultiResolutionImage` 等全量 macOS 拖拽源。
 */
object DesktopWindowDropTarget {
    private const val ACCEPTED_DROP_ACTIONS: Int =
        DnDConstants.ACTION_COPY_OR_MOVE or DnDConstants.ACTION_LINK

    internal fun resolveAcceptedDropAction(dropAction: Int, sourceActions: Int): Int {
        val masked = sourceActions and ACCEPTED_DROP_ACTIONS
        if (dropAction != DnDConstants.ACTION_NONE && (dropAction and ACCEPTED_DROP_ACTIONS) != 0) {
            return if ((masked and DnDConstants.ACTION_COPY) != 0) DnDConstants.ACTION_COPY else dropAction
        }
        return when {
            (masked and DnDConstants.ACTION_COPY) != 0 -> DnDConstants.ACTION_COPY
            (masked and DnDConstants.ACTION_MOVE) != 0 -> DnDConstants.ACTION_MOVE
            (masked and DnDConstants.ACTION_LINK) != 0 -> DnDConstants.ACTION_LINK
            else -> DnDConstants.ACTION_COPY
        }
    }

    /** 为 [window] 全子树绑定原生 [DropTarget]、动态子容器监听与失焦保护，返回清理句柄供 `DisposableEffect` 卸载。 */
    fun attach(window: Window, registry: DesktopDropRegistry): AutoCloseable {
        val attachedTargets = IdentityHashMap<Component, DropTarget>()
        val previousTargets = IdentityHashMap<Component, DropTarget?>()
        val watchedContainers = IdentityHashMap<Container, ContainerAdapter>()
        var disposed = false

        val listener = object : DropTargetAdapter() {
            override fun dragEnter(dtde: DropTargetDragEvent) {
                handleDrag(dtde, registry)
            }

            override fun dragOver(dtde: DropTargetDragEvent) {
                handleDrag(dtde, registry)
            }

            override fun dropActionChanged(dtde: DropTargetDragEvent) {
                handleDrag(dtde, registry)
            }

            override fun dragExit(dte: DropTargetEvent) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }

            override fun drop(dtde: DropTargetDropEvent) {
                val flavors = runCatching { dtde.currentDataFlavors }.getOrNull()
                if (!registry.hasActiveTarget() ||
                    !DesktopTransferableExtractor.supportsDropFlavorCheck(flavors, dtde::isDataFlavorSupported)
                ) {
                    dtde.rejectDrop()
                    EventQueue.invokeLater { registry.dispatchDragChanged(null) }
                    return
                }
                var handled = false
                try {
                    dtde.acceptDrop(resolveAcceptedDropAction(dtde.dropAction, dtde.sourceActions))
                    val files = extractDroppedFiles(dtde.transferable)
                    if (files.isNotEmpty()) {
                        handled = true
                        EventQueue.invokeLater { registry.dispatchDrop(files) }
                    } else {
                        EventQueue.invokeLater { registry.dispatchDragChanged(null) }
                    }
                } catch (_: Throwable) {
                    EventQueue.invokeLater { registry.dispatchDragChanged(null) }
                } finally {
                    runCatching { dtde.dropComplete(handled) }
                }
            }
        }

        fun attachComponentTree(root: Component) {
            if (disposed) return
            if (!attachedTargets.containsKey(root)) {
                runCatching {
                    val existing = root.dropTarget
                    previousTargets[root] = existing
                    val target = DropTarget(root, ACCEPTED_DROP_ACTIONS, listener, true)
                    root.dropTarget = target
                    attachedTargets[root] = target
                }
            }
            if (root is Container) {
                if (!watchedContainers.containsKey(root)) {
                    val containerListener = object : ContainerAdapter() {
                        override fun componentAdded(e: ContainerEvent) {
                            e.child?.let { child ->
                                EventQueue.invokeLater { attachComponentTree(child) }
                            }
                        }
                    }
                    root.addContainerListener(containerListener)
                    watchedContainers[root] = containerListener
                }
                root.components.forEach { child -> attachComponentTree(child) }
            }
        }

        fun reattachAll() {
            if (disposed) return
            attachComponentTree(window)
            if (window is JFrame) {
                window.rootPane?.let(::attachComponentTree)
                window.layeredPane?.let(::attachComponentTree)
                window.contentPane?.let(::attachComponentTree)
            }
        }

        reattachAll()

        val windowListener = object : WindowAdapter() {
            override fun windowOpened(e: WindowEvent?) {
                EventQueue.invokeLater { reattachAll() }
            }

            override fun windowActivated(e: WindowEvent?) {
                EventQueue.invokeLater { reattachAll() }
            }

            override fun windowDeactivated(e: WindowEvent?) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }

            override fun windowIconified(e: WindowEvent?) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }
        }
        window.addWindowListener(windowListener)

        return AutoCloseable {
            disposed = true
            window.removeWindowListener(windowListener)
            watchedContainers.forEach { (container, containerListener) ->
                runCatching { container.removeContainerListener(containerListener) }
            }
            watchedContainers.clear()
            registry.dispatchDragChanged(null)
            attachedTargets.forEach { (component, target) ->
                runCatching {
                    target.removeDropTargetListener(listener)
                    if (component.dropTarget === target) {
                        component.dropTarget = previousTargets[component]
                    }
                }
            }
            attachedTargets.clear()
            previousTargets.clear()
        }
    }

    private fun handleDrag(dtde: DropTargetDragEvent, registry: DesktopDropRegistry) {
        val flavors = runCatching { dtde.currentDataFlavors }.getOrNull()
        if (!registry.hasActiveTarget() ||
            !DesktopTransferableExtractor.supportsDropFlavorCheck(flavors, dtde::isDataFlavorSupported)
        ) {
            dtde.rejectDrag()
            EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            return
        }
        dtde.acceptDrag(resolveAcceptedDropAction(dtde.dropAction, dtde.sourceActions))
        val hasImage = DesktopTransferableExtractor.hasImageFlavor(flavors, dtde::isDataFlavorSupported)
        // macOS 上部分应用允许在 dragEnter/dragOver 阶段预读文件列表，浏览器等沙盒源则仅在 drop 时可读。
        val previewFiles = runCatching { extractFileListOnly(dtde.transferable) }.getOrNull()?.takeIf { it.isNotEmpty() }
        EventQueue.invokeLater {
            registry.dispatchDragChanged(DesktopDropPreview(files = previewFiles, hasImageFlavor = hasImage))
        }
    }

    internal fun extractFileListOnly(transferable: Transferable): List<File> =
        DesktopTransferableExtractor.extractFileListOnly(transferable)

    internal fun extractDroppedFiles(transferable: Transferable): List<File> =
        DesktopTransferableExtractor.extractDroppedFiles(transferable, tempDirName = "infinity-drop-images")

    internal fun parseUriListFiles(raw: String): List<File> =
        DesktopTransferableExtractor.parseUriListFiles(raw)

    @OptIn(ExperimentalComposeUiApi::class)
    internal fun supportsDragAndDropEvent(event: DragAndDropEvent): Boolean {
        val transferable = runCatching { event.awtTransferable }.getOrNull() ?: return false
        val flavors = runCatching { transferable.transferDataFlavors }.getOrNull()
        return DesktopTransferableExtractor.supportsDropFlavorCheck(flavors) { flavor ->
            runCatching { transferable.isDataFlavorSupported(flavor) }.getOrDefault(false)
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    internal fun previewFromDragAndDropEvent(event: DragAndDropEvent): DesktopDropPreview {
        val transferable = runCatching { event.awtTransferable }.getOrNull()
        val flavors = runCatching { transferable?.transferDataFlavors }.getOrNull()
        val hasImage = DesktopTransferableExtractor.hasImageFlavor(flavors) { flavor ->
            transferable != null && runCatching { transferable.isDataFlavorSupported(flavor) }.getOrDefault(false)
        }
        val previewFiles = transferable
            ?.let { t -> runCatching { extractFileListOnly(t) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
        return DesktopDropPreview(files = previewFiles, hasImageFlavor = hasImage)
    }
}

/**
 * Compose 根容器级 `Modifier.dragAndDropTarget` 兜底桥接：
 * 与窗口级 [DesktopWindowDropTarget] 共享同一 [DesktopDropRegistry]，防止 `ComposeSceneMediator` 的
 * `AwtDragAndDropManager` 在未匹配到 Compose 目标时调用 `rejectDrag()` 拦截跨应用拖入。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.desktopWindowDragAndDropBridge(
    registry: DesktopDropRegistry?,
): Modifier {
    if (registry == null) return this
    val target = remember(registry) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                registry.dispatchDragChanged(DesktopWindowDropTarget.previewFromDragAndDropEvent(event))
            }

            override fun onMoved(event: DragAndDropEvent) {
                registry.dispatchDragChanged(DesktopWindowDropTarget.previewFromDragAndDropEvent(event))
            }

            override fun onExited(event: DragAndDropEvent) {
                registry.dispatchDragChanged(null)
            }

            override fun onEnded(event: DragAndDropEvent) {
                registry.dispatchDragChanged(null)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val transferable = runCatching { event.awtTransferable }.getOrNull() ?: return false
                val files = DesktopWindowDropTarget.extractDroppedFiles(transferable)
                if (files.isEmpty()) {
                    registry.dispatchDragChanged(null)
                    return false
                }
                return registry.dispatchDrop(files)
            }
        }
    }
    return this.dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            registry.hasActiveTarget() && DesktopWindowDropTarget.supportsDragAndDropEvent(event)
        },
        target = target,
    )
}
