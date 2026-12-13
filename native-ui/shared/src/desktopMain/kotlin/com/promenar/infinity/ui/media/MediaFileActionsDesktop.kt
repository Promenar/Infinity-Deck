package com.promenar.infinity.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformMediaFileActions(environment: WorkspaceMediaEnvironment): MediaFileActions {
    val uiActions = LocalPlatformUiActions.current
    return remember(uiActions, environment) {
        MediaFileActions(
            DesktopMediaFileActionsPlatform(
                uiActions = uiActions,
                resolver = environment.resolver,
                sessionId = environment.sessionId,
            ),
        )
    }
}

/** 桌面端通过系统默认应用打开本地文件（优先 AWT Desktop.open，macOS 失败时回退 /usr/bin/open）。 */
internal fun openDesktopFileExternally(file: File): Boolean {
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

private class DesktopMediaFileActionsPlatform(
    private val uiActions: PlatformUiActions,
    private val resolver: WorkspaceMediaResolver,
    private val sessionId: String,
) : MediaFileActionsPlatform {
    override suspend fun save(available: MediaResolution.Available): MediaActionResult = withContext(Dispatchers.IO) {
        val suggested = mediaDisplayName(available.ref.path)
        val mime = available.ref.mimeType.takeIf { it.contains('/') }
        val targetPath = uiActions.saveFile(suggestedName = suggested, mimeType = mime)
            ?: return@withContext MediaActionResult.Cancelled
        val destination = File(targetPath)
        try {
            destination.parentFile?.mkdirs()
            openWorkspaceMediaSource(resolver, sessionId, available).use { input ->
                destination.outputStream().use { input.copyTo(it, MediaFileActions.COPY_BUFFER) }
            }
            MediaActionResult.Saved(destination.parent ?: destination.absolutePath)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            MediaActionResult.Failed(
                if (error is MediaSourceReadException) MediaActionFailure.READ_FAILED else MediaActionFailure.WRITE_FAILED,
                error.message,
            )
        }
    }

    override suspend fun share(available: MediaResolution.Available): MediaActionResult {
        val revealed = revealInFileManager(available)
        if (revealed is MediaActionResult.Launched) return revealed
        return copyPath(available)
    }

    override suspend fun openWith(available: MediaResolution.Available): MediaActionResult = withContext(Dispatchers.IO) {
        val file = materializeReadableFile(available)
            ?: return@withContext MediaActionResult.Failed(MediaActionFailure.READ_FAILED)
        if (openDesktopFileExternally(file)) {
            MediaActionResult.Launched
        } else {
            MediaActionResult.Failed(MediaActionFailure.NO_APP)
        }
    }

    override suspend fun revealInFileManager(available: MediaResolution.Available): MediaActionResult = withContext(Dispatchers.IO) {
        val file = materializeReadableFile(available)
            ?: return@withContext MediaActionResult.Failed(MediaActionFailure.READ_FAILED)
        if (uiActions.revealInFileManager(file.absolutePath)) {
            MediaActionResult.Launched
        } else {
            MediaActionResult.Failed(MediaActionFailure.NO_APP)
        }
    }

    override suspend fun copyPath(available: MediaResolution.Available): MediaActionResult {
        val path = (available.source as? MediaSource.LocalFile)?.file?.absolutePath ?: available.ref.path
        uiActions.copyToClipboard(path)
        return MediaActionResult.Copied(path)
    }

    private suspend fun materializeReadableFile(available: MediaResolution.Available): File? {
        val local = (available.source as? MediaSource.LocalFile)?.file
        if (local != null && local.isFile) return local
        return try {
            val cacheRoot = File(System.getProperty("java.io.tmpdir"))
            MediaFileActions.cleanupShareCache(cacheRoot)
            val directory = File(MediaFileActions.shareDirectory(cacheRoot), UUID.randomUUID().toString()).apply { mkdirs() }
            val copy = File(directory, MediaFileActions.safeFileName(mediaDisplayName(available.ref.path)))
            openWorkspaceMediaSource(resolver, sessionId, available).use { input ->
                copy.outputStream().use { input.copyTo(it, MediaFileActions.COPY_BUFFER) }
            }
            copy
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
    }
}
