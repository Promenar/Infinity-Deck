package com.promenar.infinity.ui.chat.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.domain.export.SessionExportEstimate
import com.promenar.infinity.domain.export.SessionExportFormat
import com.promenar.infinity.domain.export.SessionExportOptions
import com.promenar.infinity.domain.export.SessionExportResult
import com.promenar.infinity.domain.export.SessionExporter
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.session_export_failed
import com.promenar.infinity.resources.session_export_no_target
import com.promenar.infinity.resources.session_export_save_failed
import com.promenar.infinity.resources.session_export_saved
import com.promenar.infinity.resources.session_export_saved_files
import com.promenar.infinity.ui.chat.resolveDesktopChatFile
import com.promenar.infinity.ui.common.SnackbarType
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

actual abstract class ExportTarget {
    abstract val path: String
    actual abstract override fun toString(): String
}

private class DesktopExportTarget(override val path: String) : ExportTarget() {
    override fun toString(): String = path
    override fun equals(other: Any?): Boolean = other is ExportTarget && path == other.path
    override fun hashCode(): Int = path.hashCode()
}

/** 由桌面端 [com.promenar.infinity.ui.chat.DesktopChatRoute] 注入的真实会话导出服务。 */
internal val LocalDesktopSessionExporter = staticCompositionLocalOf<SessionExporter?> { null }

private object NoopDesktopSessionExporter : SessionExporter {
    override suspend fun estimate(
        sessionId: String,
        format: SessionExportFormat,
        options: SessionExportOptions,
    ): SessionExportEstimate = throw IOException("未注入桌面端导出服务")

    override suspend fun export(
        sessionId: String,
        format: SessionExportFormat,
        options: SessionExportOptions,
    ): SessionExportResult = throw IOException("未注入桌面端导出服务")

    override fun release(result: SessionExportResult) = Unit
}

internal object DesktopFileExportWriter : SessionExportTargetWriter {
    override suspend fun write(result: SessionExportResult, target: ExportTarget) = withContext(Dispatchers.IO) {
        val destination = resolveDesktopChatFile(target.path) ?: File(target.path)
        if (result.files.size == 1 && !destination.isDirectory) {
            destination.parentFile?.mkdirs()
            result.files.single().file.copyTo(destination, overwrite = true)
            return@withContext
        }
        if (!destination.exists() && !destination.mkdirs()) {
            throw IOException("无法创建导出目录 ${destination.path}")
        }
        result.files.forEach { file ->
            ensureActive()
            val outFile = File(destination, File(file.displayName).name)
            file.file.copyTo(outFile, overwrite = true)
        }
    }
}

@Composable
actual fun rememberSessionExportViewModel(sessionId: String): SessionExportViewModel {
    val exporter = LocalDesktopSessionExporter.current ?: NoopDesktopSessionExporter
    return viewModel(
        key = "session_export:$sessionId",
        factory = remember(sessionId, exporter) {
            viewModelFactory {
                initializer {
                    SessionExportViewModel(
                        sessionId = sessionId,
                        exporter = exporter,
                        writer = DesktopFileExportWriter,
                    )
                }
            }
        },
    )
}

@Composable
actual fun SessionExportHost(
    viewModel: SessionExportViewModel,
    show: Boolean,
    sessionTitle: String,
    messageCount: Int,
    onDismiss: () -> Unit,
    showFeedback: (String, SnackbarType) -> Unit,
) {
    val uiActions = LocalPlatformUiActions.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestShow by rememberUpdatedState(show)
    val latestDismiss by rememberUpdatedState(onDismiss)
    val latestFeedback by rememberUpdatedState(showFeedback)
    var lastSavedPath by remember(viewModel) { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel, uiActions) {
        viewModel.events.collect { event ->
            when (event) {
                is SessionExportEvent.PickSaveTarget -> {
                    val files = event.result.files
                    val picked = withContext(Dispatchers.IO) {
                        if (files.size == 1) {
                            val single = files.single()
                            uiActions.saveFile(suggestedName = single.displayName, mimeType = single.mimeType)
                        } else {
                            uiActions.pickDirectory()
                        }
                    }
                    lastSavedPath = picked
                    viewModel.onSaveTarget(picked?.let(::DesktopExportTarget))
                }
                is SessionExportEvent.Share -> {
                    val first = event.result.files.firstOrNull()
                    val revealed = first != null && withContext(Dispatchers.IO) {
                        uiActions.revealInFileManager(first.file.absolutePath)
                    }
                    if (revealed) {
                        if (latestShow) latestDismiss()
                    } else {
                        latestFeedback(getString(Res.string.session_export_no_target), SnackbarType.ERROR)
                    }
                }
                is SessionExportEvent.Saved -> {
                    val savedPath = lastSavedPath
                    lastSavedPath = null
                    if (savedPath != null) {
                        withContext(Dispatchers.IO) { uiActions.revealInFileManager(savedPath) }
                    }
                    if (latestShow) latestDismiss()
                    latestFeedback(
                        if (event.fileCount == 1) getString(Res.string.session_export_saved, event.displayName)
                        else getPluralString(Res.plurals.session_export_saved_files, event.fileCount, event.fileCount),
                        SnackbarType.SUCCESS,
                    )
                }
                SessionExportEvent.ExportFailed ->
                    latestFeedback(getString(Res.string.session_export_failed), SnackbarType.ERROR)
                SessionExportEvent.SaveFailed -> {
                    lastSavedPath = null
                    latestFeedback(getString(Res.string.session_export_save_failed), SnackbarType.ERROR)
                }
            }
        }
    }
    LaunchedEffect(show) { if (show) viewModel.refreshEstimate() }

    val actions = remember(viewModel) {
        SessionExportSheetActions(
            onFormat = viewModel::selectFormat,
            onOptions = viewModel::updateOptions,
            onSave = viewModel::save,
            onShare = viewModel::share,
            onCancel = viewModel::cancel,
        )
    }
    SessionExportSheet(
        show = show,
        sessionTitle = sessionTitle,
        messageCount = messageCount,
        state = state,
        actions = actions,
        onDismiss = {
            viewModel.cancel()
            onDismiss()
        },
    )
}
