package com.promenar.infinity.desktop.dragdrop

import com.promenar.infinity.ui.common.DesktopDropPreview
import com.promenar.infinity.ui.common.DesktopDropRegistry
import java.awt.Component
import java.awt.Container
import java.awt.EventQueue
import java.awt.Image
import java.awt.Window
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.util.UUID
import javax.imageio.ImageIO
import javax.swing.JFrame

/**
 * macOS / JVM 桌面窗口原生拖放桥接：
 * 将系统 Finder、桌面、浏览器及截图缩略图拖入事件统一解包为本地 [File] 列表并路由到当前激活工作区。
 */
object DesktopWindowDropTarget {
    private val URI_LIST_FLAVOR: DataFlavor? = runCatching {
        DataFlavor("text/uri-list;class=java.lang.String")
    }.getOrNull()

    private const val MAX_DROP_IMAGE_DIMENSION = 8192
    private const val DROP_IMAGE_STALE_MS = 24L * 60L * 60L * 1000L

    /** 为 [window] 绑定原生 [DropTarget] 与失焦保护，返回清理句柄供 `DisposableEffect` 卸载。 */
    fun attach(window: Window, registry: DesktopDropRegistry): AutoCloseable {
        val attachedTargets = mutableListOf<Pair<Component, DropTarget>>()
        val listener = object : DropTargetAdapter() {
            override fun dragEnter(dtde: DropTargetDragEvent) {
                handleDrag(dtde, registry)
            }

            override fun dragOver(dtde: DropTargetDragEvent) {
                handleDrag(dtde, registry)
            }

            override fun dragExit(dte: DropTargetEvent) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }

            override fun drop(dtde: DropTargetDropEvent) {
                if (!registry.hasActiveTarget() || !supportsAnyFlavor(dtde::isDataFlavorSupported)) {
                    dtde.rejectDrop()
                    EventQueue.invokeLater { registry.dispatchDragChanged(null) }
                    return
                }
                var handled = false
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY)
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

        val components = buildList {
            add(window)
            if (window is JFrame) {
                window.contentPane?.let { pane ->
                    add(pane)
                    collectChildComponents(pane, this, depth = 0)
                }
            }
        }.distinct()

        components.forEach { component ->
            runCatching {
                val target = DropTarget(component, DnDConstants.ACTION_COPY, listener, true)
                component.dropTarget = target
                attachedTargets += component to target
            }
        }

        val windowListener = object : WindowAdapter() {
            override fun windowDeactivated(e: WindowEvent?) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }

            override fun windowIconified(e: WindowEvent?) {
                EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            }
        }
        window.addWindowListener(windowListener)

        return AutoCloseable {
            window.removeWindowListener(windowListener)
            registry.dispatchDragChanged(null)
            attachedTargets.forEach { (component, target) ->
                runCatching {
                    target.removeDropTargetListener(listener)
                    if (component.dropTarget === target) {
                        component.dropTarget = null
                    }
                }
            }
            attachedTargets.clear()
        }
    }

    private fun collectChildComponents(container: Container, out: MutableList<Component>, depth: Int) {
        if (depth >= 3) return
        container.components.forEach { child ->
            out += child
            if (child is Container) {
                collectChildComponents(child, out, depth + 1)
            }
        }
    }

    private fun handleDrag(dtde: DropTargetDragEvent, registry: DesktopDropRegistry) {
        if (!registry.hasActiveTarget() || !supportsAnyFlavor(dtde::isDataFlavorSupported)) {
            dtde.rejectDrag()
            EventQueue.invokeLater { registry.dispatchDragChanged(null) }
            return
        }
        dtde.acceptDrag(DnDConstants.ACTION_COPY)
        val hasImage = runCatching { dtde.isDataFlavorSupported(DataFlavor.imageFlavor) }.getOrDefault(false)
        // macOS 上部分应用允许在 dragEnter/dragOver 阶段预读文件列表，浏览器等沙盒源则仅在 drop 时可读。
        val previewFiles = runCatching { extractFileListOnly(dtde.transferable) }.getOrNull()?.takeIf { it.isNotEmpty() }
        EventQueue.invokeLater {
            registry.dispatchDragChanged(DesktopDropPreview(files = previewFiles, hasImageFlavor = hasImage))
        }
    }

    private fun supportsAnyFlavor(check: (DataFlavor) -> Boolean): Boolean {
        if (runCatching { check(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) return true
        val uriFlavor = URI_LIST_FLAVOR
        if (uriFlavor != null && runCatching { check(uriFlavor) }.getOrDefault(false)) return true
        if (runCatching { check(DataFlavor.imageFlavor) }.getOrDefault(false)) return true
        return false
    }

    internal fun extractFileListOnly(transferable: Transferable): List<File> {
        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) }.getOrDefault(false)) {
            @Suppress("UNCHECKED_CAST")
            val rawList = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*> }.getOrNull()
            val files = rawList.orEmpty().filterIsInstance<File>()
            if (files.isNotEmpty()) return files
        }
        val uriFlavor = URI_LIST_FLAVOR
        if (uriFlavor != null && runCatching { transferable.isDataFlavorSupported(uriFlavor) }.getOrDefault(false)) {
            val rawUriList = runCatching { transferable.getTransferData(uriFlavor) as? String }.getOrNull()
            val parsed = parseUriListFiles(rawUriList.orEmpty())
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    internal fun extractDroppedFiles(transferable: Transferable): List<File> {
        val fileList = extractFileListOnly(transferable)
        if (fileList.isNotEmpty()) return fileList

        // 浏览器拖拽图片或 macOS 截图浮窗直接承载 AWT 位图时，落盘为隔离临时 PNG 以便复用既有图片管线。
        if (runCatching { transferable.isDataFlavorSupported(DataFlavor.imageFlavor) }.getOrDefault(false)) {
            val awtImage = runCatching { transferable.getTransferData(DataFlavor.imageFlavor) as? Image }.getOrNull()
                ?: return emptyList()
            val saved = saveDroppedImageToTempPng(awtImage)
            if (saved != null) return listOf(saved)
        }
        return emptyList()
    }

    internal fun parseUriListFiles(raw: String): List<File> = raw
        .lineSequence()
        .map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val uri = runCatching { URI(line) }.getOrNull() ?: return@mapNotNull null
            if (!uri.scheme.equals("file", ignoreCase = true) || uri.isOpaque) return@mapNotNull null
            runCatching { File(uri) }.getOrNull()
        }
        .toList()

    private fun saveDroppedImageToTempPng(awtImage: Image): File? = runCatching {
        val width = awtImage.getWidth(null)
        val height = awtImage.getHeight(null)
        if (width <= 0 || height <= 0 || width > MAX_DROP_IMAGE_DIMENSION || height > MAX_DROP_IMAGE_DIMENSION) {
            return@runCatching null
        }
        val buffered = if (awtImage is BufferedImage) {
            awtImage
        } else {
            BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { target ->
                val g = target.createGraphics()
                try {
                    g.drawImage(awtImage, 0, 0, null)
                } finally {
                    g.dispose()
                }
            }
        }
        val dir = File(System.getProperty("java.io.tmpdir"), "infinity-drop-images").apply { mkdirs() }
        pruneStaleTempImages(dir)
        val out = File(dir, "drop-${UUID.randomUUID()}.png")
        if (ImageIO.write(buffered, "png", out) && out.isFile && out.length() > 0L) out else null
    }.getOrNull()

    private fun pruneStaleTempImages(dir: File) {
        val cutoff = System.currentTimeMillis() - DROP_IMAGE_STALE_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() in 1L until cutoff) {
                runCatching { file.delete() }
            }
        }
    }
}
