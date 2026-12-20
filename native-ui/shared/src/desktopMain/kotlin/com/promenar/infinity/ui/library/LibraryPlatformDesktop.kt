package com.promenar.infinity.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_play
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.memory.factory
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import com.promenar.infinity.ui.rag.factory
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import java.io.File
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun formatLibraryRelativeMinuteTime(timeMs: Long, nowMs: Long): String =
    PlatformFormatters.formatRelativeTime(timeMs, nowMs, rememberAppDisplayLocale())

@Composable
internal actual fun formatLibraryDateTime(timeMs: Long): String =
    PlatformFormatters.formatDateTime(timeMs, rememberAppDisplayLocale())

@Composable
internal actual fun formatLibraryFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)

@Composable
internal actual fun LibraryRecordingPlaybackButton(
    documentId: String,
    onOpenRecording: ((String?) -> Unit)?,
) {
    val runtime = LocalDesktopLibraryRuntime.current ?: return
    val callback = onOpenRecording ?: return
    val state by runtime.graph.recordingRuntime.controller.state.collectAsStateWithLifecycle()
    if (state.sessions.none { it.id == documentId && it.durationMs > 0 }) return
    InfinityIconButton(
        icon = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(Res.string.recording_play),
        onClick = { callback(documentId) },
    )
}

@Composable
internal actual fun rememberLibraryImportPicker(
    onPickedUris: (List<String>) -> Unit,
): () -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPickedUris)
    return remember(uiActions, scope) {
        {
            scope.launch {
                val uris = try {
                    withContext(Dispatchers.IO) {
                        uiActions.pickFiles(allowMultiple = true).mapNotNull { picked ->
                            toLocalFileUri(picked.pathOrUri)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                if (uris.isNotEmpty()) currentOnPicked(uris)
            }
        }
    }
}

@Composable
internal actual fun rememberSftpUploadPicker(
    onPicked: (fileName: String, localFilePath: String) -> Unit,
    onFailed: (String?) -> Unit,
): (() -> Unit)? {
    val uiActions = LocalPlatformUiActions.current
    if (uiActions === NoopPlatformUiActions) return null
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnFailed by rememberUpdatedState(onFailed)
    return remember(uiActions, scope) {
        {
            scope.launch {
                try {
                    val picked = withContext(Dispatchers.IO) {
                        uiActions.pickFiles(allowMultiple = false).firstOrNull()
                    } ?: return@launch
                    val localFile = withContext(Dispatchers.IO) {
                        resolveLocalPickedFile(picked.pathOrUri)
                    } ?: error("所选本地文件不可访问")
                    val name = picked.displayName.ifBlank { localFile.name }
                    currentOnPicked(name, localFile.absolutePath)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    currentOnFailed(error.message)
                }
            }
        }
    }
}

internal actual fun resolveLinuxHostAbsolutePath(locationId: String, relativePath: String): String? = null

@Composable
internal actual fun resolveDefaultLibraryFileServices(): FileManagerServices? =
    LocalDesktopLibraryRuntime.current?.fileManagerServices

@Composable
internal actual fun resolveDefaultLibraryKgHost(): LibraryKgActionsHost? =
    LocalDesktopLibraryRuntime.current?.kgActionsHost

@Composable
internal actual fun resolveDefaultRemoteTransferController(): RemoteTransferController? =
    LocalDesktopLibraryRuntime.current?.remoteTransferController

@Composable
internal actual fun resolveDefaultClearRemotePreviewCache(): (suspend () -> Unit)? {
    val runtime = LocalDesktopLibraryRuntime.current
    return remember(runtime) {
        if (runtime == null) null else suspend { runtime.remotePreviewCache.clear() }
    }
}

@Composable
internal actual fun resolveDefaultStartChatInWorkspace(): (suspend (workspaceId: String, title: String) -> String?)? {
    val runtime = LocalDesktopLibraryRuntime.current
    return remember(runtime) {
        if (runtime == null) {
            null
        } else {
            val action: suspend (String, String) -> String? = { workspaceId, title ->
                runtime.startChatInWorkspace(workspaceId, title)
            }
            action
        }
    }
}

@Composable
internal actual fun defaultLibraryMemoryViewModelFactory(): ViewModelProvider.Factory {
    val runtime = LocalDesktopLibraryRuntime.current ?: error("桌面资料库运行环境未就绪")
    return remember(runtime) {
        LongTermMemoryViewModel.factory(
            runtime = runtime.graph.wave3,
            database = runtime.graph.database,
            preferences = runtime.graph.preferences,
        )
    }
}

@Composable
internal actual fun defaultLibraryKnowledgeGraphViewModelFactory(): ViewModelProvider.Factory {
    val runtime = LocalDesktopLibraryRuntime.current ?: error("桌面资料库运行环境未就绪")
    return remember(runtime) {
        KnowledgeGraphViewModel.factory(
            runtime = runtime.graph.wave3,
            database = runtime.graph.database,
        )
    }
}

private fun resolveLocalPickedFile(raw: String): File? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val file = if (trimmed.startsWith("file:", ignoreCase = true)) {
        runCatching {
            val uri = URI(trimmed)
            if (uri.isOpaque || !uri.scheme.equals("file", ignoreCase = true) || uri.authority != null) {
                null
            } else {
                File(uri)
            }
        }.getOrNull()
    } else {
        File(trimmed)
    } ?: return null
    return file.takeIf { it.isFile }
}

private fun toLocalFileUri(raw: String): String? {
    val file = resolveLocalPickedFile(raw) ?: return null
    return file.toPath().toAbsolutePath().normalize().toUri().toASCIIString()
}
