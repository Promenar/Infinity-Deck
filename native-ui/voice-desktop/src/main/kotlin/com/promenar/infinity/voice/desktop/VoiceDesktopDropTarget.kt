package com.promenar.infinity.voice.desktop

import com.promenar.infinity.voice.mediaimport.ExternalAudioImportFormats
import com.promenar.infinity.voice.ui.VoiceAppCommand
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
import java.net.URI
import java.util.IdentityHashMap
import javax.swing.JFrame

/**
 * macOS 桌面窗口原生 Finder 音视频拖放桥接：
 * - 递归覆盖 `ComposeWindow`、`contentPane` 与底层 `SkiaLayer` 画布组件，确保拖入窗口任意区域均可响应；
 * - 严格按 [ExternalAudioImportFormats] 白名单过滤可解码音视频文件并剔除目录、不可读文件与重复路径；
 * - 释放鼠标后向应用命令流派发 [VoiceAppCommand.ImportExternalFile]。
 */
internal object VoiceDesktopDropTarget {
    private const val MAX_COMPONENT_DEPTH = 4

    private val URI_LIST_FLAVOR: DataFlavor? = runCatching {
        DataFlavor("text/uri-list;class=java.lang.String")
    }.getOrNull()

    /** 判断文件名是否属于受支持的外部音视频导入后缀（大小写不敏感）。 */
    fun isSupportedImportMediaFileName(fileName: String): Boolean =
        ExternalAudioImportFormats.isSupportedFileName(fileName)

    /**
     * 按 [ExternalAudioImportFormats] 过滤拖入候选文件列表，保持拖入顺序并按规范化路径去重。
     *
     * @param requireRegularFile 运行时真实拖放设为 `true` 以排除文件夹与不存在的路径；纯路径后缀单测可设为 `false`。
     */
    fun filterSupportedImportFiles(
        candidates: Iterable<File>,
        requireRegularFile: Boolean = true,
    ): List<File> {
        val seenPaths = linkedSetOf<String>()
        val accepted = mutableListOf<File>()
        for (candidate in candidates) {
            if (!isSupportedImportMediaFileName(candidate.name)) continue
            if (requireRegularFile && (!candidate.isFile || !candidate.canRead())) continue
            val normalizedKey = runCatching { candidate.canonicalPath }
                .getOrElse { candidate.absoluteFile.normalize().path }
            if (seenPaths.add(normalizedKey)) {
                accepted += candidate
            }
        }
        return accepted
    }

    /** 将拖入文件列表过滤并转换为 [VoiceAppCommand.ImportExternalFile] 指令序列。 */
    fun toImportCommands(
        candidates: Iterable<File>,
        requireRegularFile: Boolean = true,
    ): List<VoiceAppCommand.ImportExternalFile> =
        filterSupportedImportFiles(candidates, requireRegularFile = requireRegularFile).map { file ->
            VoiceAppCommand.ImportExternalFile(file = file, displayName = file.name)
        }

    /** 解析 RFC 2483 `text/uri-list` 拖放载荷中的本地 `file://` 路径。 */
    fun parseDroppedUriList(rawUriList: String): List<File> = rawUriList
        .lineSequence()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val uri = runCatching { URI(line) }.getOrNull() ?: return@mapNotNull null
            if (!uri.scheme.equals("file", ignoreCase = true) || uri.isOpaque) return@mapNotNull null
            runCatching { File(uri) }.getOrNull()
        }
        .toList()

    /** 从 AWT [Transferable] 提取拖入文件列表（优先 `javaFileListFlavor`，回退 `text/uri-list`）。 */
    fun extractTransferableFiles(transferable: Transferable): List<File> {
        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) {
            val rawList = runCatching {
                transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
            }.getOrNull()
            val files = rawList.orEmpty().filterIsInstance<File>()
            if (files.isNotEmpty()) return files
        }
        val uriFlavor = URI_LIST_FLAVOR
        if (uriFlavor != null && runCatching { transferable.isDataFlavorSupported(uriFlavor) }.getOrDefault(false)) {
            val rawText = runCatching { transferable.getTransferData(uriFlavor) as? String }.getOrNull()
            val parsed = parseDroppedUriList(rawText.orEmpty())
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    /** 将 Finder 音视频拖放目标挂载到 [window] 及其子组件树，返回幂等卸载句柄。 */
    fun attach(
        window: Window,
        onCommand: (VoiceAppCommand.ImportExternalFile) -> Unit,
        onDragActiveChanged: (Boolean) -> Unit = {},
    ): AutoCloseable {
        val attachedTargets = IdentityHashMap<Component, DropTarget>()
        val attachedContainers = IdentityHashMap<Container, ContainerAdapter>()
        var closed = false

        fun notifyDragActive(active: Boolean) {
            if (EventQueue.isDispatchThread()) {
                onDragActiveChanged(active)
            } else {
                EventQueue.invokeLater { onDragActiveChanged(active) }
            }
        }

        val dropListener = object : DropTargetAdapter() {
            override fun dragEnter(dtde: DropTargetDragEvent) = evaluateDrag(dtde)

            override fun dragOver(dtde: DropTargetDragEvent) = evaluateDrag(dtde)

            override fun dragExit(dte: DropTargetEvent) {
                notifyDragActive(false)
            }

            override fun drop(dtde: DropTargetDropEvent) {
                if (!supportsFileFlavor(dtde::isDataFlavorSupported)) {
                    dtde.rejectDrop()
                    notifyDragActive(false)
                    return
                }
                var handled = false
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY)
                    val rawFiles = extractTransferableFiles(dtde.transferable)
                    val commands = toImportCommands(rawFiles, requireRegularFile = true)
                    if (commands.isNotEmpty()) {
                        handled = true
                        EventQueue.invokeLater {
                            onDragActiveChanged(false)
                            commands.forEach(onCommand)
                        }
                    } else {
                        notifyDragActive(false)
                    }
                } catch (_: Throwable) {
                    notifyDragActive(false)
                } finally {
                    runCatching { dtde.dropComplete(handled) }
                }
            }

            private fun evaluateDrag(dtde: DropTargetDragEvent) {
                if (!supportsFileFlavor(dtde::isDataFlavorSupported)) {
                    dtde.rejectDrag()
                    notifyDragActive(false)
                    return
                }
                // Finder 通常允许在 dragOver 阶段预读文件列表；若已可读但无任何支持格式则直接拒绝光标。
                val previewFiles = runCatching { extractTransferableFiles(dtde.transferable) }.getOrNull()
                if (!previewFiles.isNullOrEmpty() &&
                    filterSupportedImportFiles(previewFiles, requireRegularFile = true).isEmpty()
                ) {
                    dtde.rejectDrag()
                    notifyDragActive(false)
                    return
                }
                dtde.acceptDrag(DnDConstants.ACTION_COPY)
                notifyDragActive(true)
            }
        }

        fun bindComponentTree(component: Component, depth: Int) {
            if (closed || depth > MAX_COMPONENT_DEPTH) return
            if (!attachedTargets.containsKey(component)) {
                runCatching {
                    val target = DropTarget(component, DnDConstants.ACTION_COPY, dropListener, true)
                    component.dropTarget = target
                    attachedTargets[component] = target
                }
            }
            if (component is Container && depth < MAX_COMPONENT_DEPTH) {
                if (!attachedContainers.containsKey(component)) {
                    val containerAdapter = object : ContainerAdapter() {
                        override fun componentAdded(event: ContainerEvent) {
                            event.child?.let { child -> bindComponentTree(child, depth + 1) }
                        }
                    }
                    component.addContainerListener(containerAdapter)
                    attachedContainers[component] = containerAdapter
                }
                component.components.forEach { child -> bindComponentTree(child, depth + 1) }
            }
        }

        bindComponentTree(window, depth = 0)
        if (window is JFrame) {
            window.contentPane?.let { pane -> bindComponentTree(pane, depth = 1) }
        }

        val windowListener = object : WindowAdapter() {
            override fun windowOpened(e: WindowEvent?) {
                bindComponentTree(window, depth = 0)
            }

            override fun windowDeactivated(e: WindowEvent?) {
                notifyDragActive(false)
            }

            override fun windowIconified(e: WindowEvent?) {
                notifyDragActive(false)
            }
        }
        window.addWindowListener(windowListener)

        return AutoCloseable {
            if (closed) return@AutoCloseable
            closed = true
            window.removeWindowListener(windowListener)
            notifyDragActive(false)
            attachedContainers.forEach { (container, listener) ->
                runCatching { container.removeContainerListener(listener) }
            }
            attachedContainers.clear()
            attachedTargets.forEach { (component, target) ->
                runCatching {
                    target.removeDropTargetListener(dropListener)
                    if (component.dropTarget === target) {
                        component.dropTarget = null
                    }
                }
            }
            attachedTargets.clear()
        }
    }

    private fun supportsFileFlavor(check: (DataFlavor) -> Boolean): Boolean {
        if (runCatching { check(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) return true
        val uriFlavor = URI_LIST_FLAVOR
        return uriFlavor != null && runCatching { check(uriFlavor) }.getOrDefault(false)
    }
}
