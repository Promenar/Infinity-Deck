package com.promenar.infinity.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberFileManagerPlatformBridge(
    onImportUris: (List<String>) -> Unit,
): FileManagerPlatformBridge {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    return remember(uiActions, scope, onImportUris) {
        object : FileManagerPlatformBridge {
            override val importFromDevice: (() -> Unit)? =
                if (uiActions === NoopPlatformUiActions) {
                    null
                } else {
                    {
                        scope.launch {
                            val picked = withContext(Dispatchers.IO) { uiActions.pickFiles(allowMultiple = true) }
                            val uris = picked.mapNotNull { entry ->
                                val file = File(entry.pathOrUri).absoluteFile
                                if (file.isFile) file.toURI().toASCIIString() else null
                            }
                            if (uris.isNotEmpty()) onImportUris(uris)
                        }
                    }
                }

            override suspend fun openWith(uri: String, mimeType: String?, chooserTitle: String): Boolean =
                withContext(Dispatchers.IO) {
                    val file = resolveDesktopLocalFile(uri) ?: return@withContext false
                    openDesktopFile(file)
                }

            override suspend fun share(uris: List<Pair<String, String?>>, chooserTitle: String): Boolean =
                withContext(Dispatchers.IO) {
                    val files = uris.mapNotNull { (uri, _) -> resolveDesktopLocalFile(uri) }
                    if (files.isEmpty()) return@withContext false
                    if (uiActions.revealInFileManager(files.first().absolutePath)) return@withContext true
                    uiActions.copyToClipboard(files.joinToString("\n") { it.absolutePath })
                    true
                }

            override fun readClipboardText(): String? = uiActions.readClipboardText()

            override fun copyText(text: String) {
                uiActions.copyToClipboard(text)
            }
        }
    }
}

private fun resolveDesktopLocalFile(raw: String): File? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val file = if (trimmed.startsWith("file:", ignoreCase = true)) {
        runCatching { File(URI(trimmed)) }.getOrNull()
    } else {
        File(trimmed)
    }
    return file?.absoluteFile?.takeIf { it.exists() }
}

private fun openDesktopFile(file: File): Boolean {
    if (GraphicsEnvironment.isHeadless()) return false
    val target = file.absoluteFile
    if (!target.exists()) return false
    val openedByDesktop = runCatching {
        if (Desktop.isDesktopSupported()) {
            val desktop = Desktop.getDesktop()
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                desktop.open(target)
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)
    if (openedByDesktop) return true
    val openBinary = File("/usr/bin/open")
    if (!openBinary.canExecute()) return false
    return runCatching {
        val process = ProcessBuilder(openBinary.path, target.path)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            false
        } else {
            process.exitValue() == 0
        }
    }.getOrDefault(false)
}
