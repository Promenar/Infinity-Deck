package com.promenar.infinity.platform

import java.awt.Desktop
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class DesktopPlatformUiActions(
    private val dialogTitle: String = "Infinity",
) : PlatformUiActions {
    private val headless get() = GraphicsEnvironment.isHeadless()

    override fun copyToClipboard(text: String) {
        if (!headless) runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
    }

    override fun readClipboardText(): String? = if (headless) null else runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
    }.getOrNull()

    override fun openExternalUrl(url: String): Boolean = desktopAction(Desktop.Action.BROWSE) { it.browse(URI(url)) }

    override fun revealInFileManager(path: String): Boolean {
        if (headless) return false
        val file = File(path).absoluteFile
        if (!file.exists()) return false
        return runCatching {
            val process = ProcessBuilder("/usr/bin/open", "-R", file.path).start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroy()
                false
            } else {
                process.exitValue() == 0
            }
        }.getOrDefault(false)
    }

    override fun pickFiles(mimeTypes: List<String>, allowMultiple: Boolean): List<PickedFile> =
        dialog(FileDialog.LOAD, multiple = allowMultiple, mimeTypes = mimeTypes).map {
            PickedFile(it.absolutePath, it.name, MimeTypes.fromFileName(it.name), it.length())
        }

    override fun pickDirectory(initialPath: String?): String? =
        dialog(FileDialog.LOAD, directory = true, initialPath = initialPath).firstOrNull()?.absolutePath

    override fun saveFile(suggestedName: String, mimeType: String?): String? =
        dialog(FileDialog.SAVE, suggestedName = File(suggestedName).name).firstOrNull()?.absolutePath

    override fun shareText(text: String, title: String?): Boolean {
        fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")
        return desktopAction(Desktop.Action.MAIL) {
            it.mail(URI("mailto:?subject=${encode(title.orEmpty())}&body=${encode(text)}"))
        }
    }

    private fun desktopAction(action: Desktop.Action, block: (Desktop) -> Unit): Boolean {
        if (headless || !Desktop.isDesktopSupported()) return false
        return runCatching {
            val desktop = Desktop.getDesktop()
            if (!desktop.isSupported(action)) false else {
                block(desktop)
                true
            }
        }.getOrDefault(false)
    }

    private fun dialog(
        mode: Int,
        multiple: Boolean = false,
        directory: Boolean = false,
        initialPath: String? = null,
        suggestedName: String? = null,
        mimeTypes: List<String> = emptyList(),
    ): List<File> {
        if (headless) return emptyList()
        return onEventThread {
            // macOS 原生目录选择开关是进程属性；所有操作在 EDT 串行并在退出时恢复。
            val property = "apple.awt.fileDialogForDirectories"
            val previous = System.getProperty(property)
            System.setProperty(property, directory.toString())
            val picker = FileDialog(null as Frame?, dialogTitle, mode)
            try {
                picker.isMultipleMode = multiple
                initialPath?.let { picker.directory = it }
                suggestedName?.let { picker.file = it }
                if (mimeTypes.isNotEmpty()) picker.setFilenameFilter { _, name ->
                    val mime = MimeTypes.fromFileName(name)
                    mimeTypes.any {
                        it == "*/*" || it == mime || (it.endsWith("/*") && mime?.startsWith(it.removeSuffix("*")) == true)
                    }
                }
                picker.isVisible = true
                picker.files.toList()
            } finally {
                picker.dispose()
                if (previous == null) System.clearProperty(property) else System.setProperty(property, previous)
            }
        }
    }

    private fun <T> onEventThread(block: () -> T): T {
        if (EventQueue.isDispatchThread()) return block()
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return requireNotNull(result).getOrThrow()
    }
}
