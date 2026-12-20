package com.promenar.infinity.ui.library

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.rag.KgBatchExtraction
import com.promenar.infinity.data.rag.KgEntityResolutionStore
import com.promenar.infinity.domain.files.FileManagerServices
import com.promenar.infinity.domain.storage.RemoteTransferController
import com.promenar.infinity.recording.LibraryRecordingPlayback
import com.promenar.infinity.recording.resources.Res
import com.promenar.infinity.recording.resources.recording_play
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.files.LINUX_ROOT_LOCATION_ID
import com.promenar.infinity.ui.linux.files.linuxAbsolutePath
import com.promenar.infinity.ui.memory.LongTermMemoryViewModel
import com.promenar.infinity.ui.rag.KnowledgeGraphViewModel
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Android 端知识图谱动作宿主，直接委派到 [InfinityApplication]。 */
internal class AndroidLibraryKgActionsHost(
    private val app: InfinityApplication,
) : LibraryKgActionsHost {
    override val database: InfinityDatabase get() = app.database
    override fun createBatchExtraction(): KgBatchExtraction = app.kgBatchExtraction()
    override fun createEntityResolution(): KgEntityResolutionStore = app.kgEntityResolution()
    override fun kgModelId(): String? = app.kgModelId()
    override fun kgModelLabel(): String? = app.kgModelLabel()
    override fun kgRequestMaxOutputTokens(): Int = app.kgRequestMaxOutputTokens()
}

@Composable
internal actual fun formatLibraryRelativeMinuteTime(timeMs: Long, nowMs: Long): String =
    DateUtils.getRelativeTimeSpanString(timeMs, nowMs, DateUtils.MINUTE_IN_MILLIS).toString()

@Composable
internal actual fun formatLibraryDateTime(timeMs: Long): String =
    DateUtils.formatDateTime(LocalContext.current, timeMs, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME)

@Composable
internal actual fun formatLibraryFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal actual fun LibraryRecordingPlaybackButton(
    documentId: String,
    onOpenRecording: ((String?) -> Unit)?,
) {
    if (onOpenRecording == null) {
        LibraryRecordingPlayback(documentId)
        return
    }
    val context = LocalContext.current
    val controller = (context.applicationContext as? InfinityApplication)?.recordings ?: return
    val state by controller.state.collectAsStateWithLifecycle()
    if (state.sessions.none { it.id == documentId && it.durationMs > 0 }) return
    InfinityIconButton(
        icon = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(Res.string.recording_play),
        onClick = { onOpenRecording(documentId) },
    )
}

@Composable
internal actual fun rememberLibraryImportPicker(
    onPickedUris: (List<String>) -> Unit,
): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPickedUris)
    if (LocalActivityResultRegistryOwner.current == null) {
        return remember { {} }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        currentOnPicked(uris.map { it.toString() })
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("*/*")) }
    }
}

@Composable
internal actual fun rememberSftpUploadPicker(
    onPicked: (fileName: String, localFilePath: String) -> Unit,
    onFailed: (String?) -> Unit,
): (() -> Unit)? {
    if (LocalActivityResultRegistryOwner.current == null) return null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnFailed by rememberUpdatedState(onFailed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val picked = uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val (fileName, outFile) = withContext(Dispatchers.IO) {
                    val name = resolvePickedDocumentName(context, picked)
                    val stagingDir = File(context.cacheDir, "remote-upload-staging/${UUID.randomUUID()}")
                    check(stagingDir.mkdirs())
                    val out = File(stagingDir, name)
                    context.contentResolver.openInputStream(picked)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法打开所选文档")
                    name to out
                }
                currentOnPicked(fileName, outFile.absolutePath)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                currentOnFailed(error.message)
            }
        }
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("*/*")) }
    }
}

internal actual fun resolveLinuxHostAbsolutePath(locationId: String, relativePath: String): String? =
    if (locationId == LINUX_ROOT_LOCATION_ID) relativePath else linuxAbsolutePath(relativePath)

@Composable
internal actual fun resolveDefaultLibraryFileServices(): FileManagerServices? =
    (LocalContext.current.applicationContext as? InfinityApplication)?.fileManagerServices

@Composable
internal actual fun resolveDefaultLibraryKgHost(): LibraryKgActionsHost? {
    val app = LocalContext.current.applicationContext as? InfinityApplication
    return remember(app) { app?.let(::AndroidLibraryKgActionsHost) }
}

@Composable
internal actual fun resolveDefaultRemoteTransferController(): RemoteTransferController? =
    (LocalContext.current.applicationContext as? InfinityApplication)?.remoteTransferManager

@Composable
internal actual fun resolveDefaultClearRemotePreviewCache(): (suspend () -> Unit)? {
    val app = LocalContext.current.applicationContext as? InfinityApplication
    return remember(app) {
        if (app == null) null else suspend { app.remotePreviewCache.clear() }
    }
}

@Composable
internal actual fun resolveDefaultStartChatInWorkspace(): (suspend (workspaceId: String, title: String) -> String?)? {
    val app = LocalContext.current.applicationContext as? InfinityApplication
    return remember(app) {
        if (app == null) {
            null
        } else {
            val action: suspend (String, String) -> String? = { workspaceId, title ->
                withContext(Dispatchers.IO) {
                    val agent = app.database.agentDao().getAll()
                        .firstOrNull { it.id != "__system__" }
                        ?: return@withContext null
                    val sessionId = UUID.randomUUID().toString()
                    val session = Session(
                        id = sessionId,
                        agentId = agent.id,
                        title = title,
                        workspaceId = workspaceId,
                    )
                    app.sessionRepository.create(session)
                    sessionId
                }
            }
            action
        }
    }
}

@Composable
internal actual fun defaultLibraryMemoryViewModelFactory(): ViewModelProvider.Factory {
    val app = LocalContext.current.applicationContext as Application
    return remember(app) { LongTermMemoryViewModel.factory(app) }
}

@Composable
internal actual fun defaultLibraryKnowledgeGraphViewModelFactory(): ViewModelProvider.Factory {
    val app = LocalContext.current.applicationContext as Application
    return remember(app) { KnowledgeGraphViewModel.factory(app) }
}

private fun resolvePickedDocumentName(context: Context, uri: Uri): String {
    val display = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.trim()
    val raw = display?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "upload.bin"
    val sanitized = raw.map { if (it == '/' || it == '\\' || it.isISOControl()) '_' else it }.joinToString("").trim()
    return sanitized.takeUnless { it.isBlank() || it == "." || it == ".." || it.startsWith(".infinity-part-") }
        ?: "upload-${System.currentTimeMillis()}.bin"
}
