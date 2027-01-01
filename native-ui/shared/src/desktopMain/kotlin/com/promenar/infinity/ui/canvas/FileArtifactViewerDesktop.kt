package com.promenar.infinity.ui.canvas

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.data.artifact.ArtifactFileSnapshot
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.artifact_file_load_error
import com.promenar.infinity.resources.artifact_no_app
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import java.awt.Desktop
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

private const val DESKTOP_OPEN_TIMEOUT_MS = 10_000L

@Composable
internal actual fun rememberPlatformOpenArtifactExternally(): suspend (ArtifactFileSnapshot) -> Unit {
    val notice = LocalInfinityNoticeController.current
    return remember(notice) {
        { snapshot ->
            val file = snapshot.file
            if (!file.isFile) {
                notice?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.artifact_file_load_error), source = InfinityNoticeSource.FILES)
            } else {
                val opened = openFileOnDesktop(file)
                if (!opened) {
                    notice?.show(InfinityNoticeSeverity.WARNING, getString(Res.string.artifact_no_app), source = InfinityNoticeSource.FILES)
                }
            }
        }
    }
}

private suspend fun openFileOnDesktop(file: File): Boolean = withContext(Dispatchers.IO) {
    try {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(file)
            return@withContext true
        }
        val process = ProcessBuilder("/usr/bin/open", file.absolutePath)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DESKTOP_OPEN_TIMEOUT_MS)
        try {
            while (!process.waitFor(50L, TimeUnit.MILLISECONDS)) {
                currentCoroutineContext().ensureActive()
                if (System.nanoTime() >= deadline) {
                    process.destroyForcibly()
                    return@withContext false
                }
            }
            process.exitValue() == 0
        } catch (cancelled: CancellationException) {
            process.destroyForcibly()
            throw cancelled
        } catch (_: Exception) {
            process.destroyForcibly()
            false
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}
