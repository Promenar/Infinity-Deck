package com.promenar.infinity.ui.chat.components

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.knowledge.KnowledgeAccessPreview
import com.promenar.infinity.data.storage.RealPathMountSupport
import com.promenar.infinity.distribution.DistributionCapabilities
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.ui.document.external.excludingOwnViewer
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun knowledgeMountOption(preview: KnowledgeAccessPreview): KnowledgeMountOption {
    if (!preview.allowed || preview.knowledgeBases.isEmpty()) return KnowledgeMountOption.Unavailable
    val pending = preview.knowledgeBases.filterNot { it.alreadyMounted }
    return if (pending.isEmpty()) KnowledgeMountOption.Mounted else KnowledgeMountOption.Available(pending.map { it.path })
}

@Composable
internal actual fun rememberExternalFoldersPlatformHost(
    sessionId: String?,
    mounts: List<ExternalMount>,
    primaryVolumeLabel: String,
    onSafReauthorize: (mountId: String, treeUri: String, flags: Int) -> Unit,
    onSafFormPicked: (treeUri: String, flags: Int, picked: PickedMountFolder) -> Unit,
    onSafPickFailed: () -> Unit,
    onSafPickerActiveChanged: (Boolean) -> Unit,
): ExternalFoldersPlatformHost {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionKey = sessionId.orEmpty()
    val app = context.applicationContext as? InfinityApplication
    val runMode = remember(app, sessionKey) {
        if (app == null || sessionKey.isBlank()) flowOf(null)
        else app.sessionRunModes.observe(sessionKey)
    }.collectAsState(initial = null).value?.mode
    val linuxSession = runMode == SessionRunMode.LINUX

    var knowledgePreview by remember { mutableStateOf<KnowledgeAccessPreview?>(null) }
    LaunchedEffect(app, sessionKey, mounts) {
        knowledgePreview = if (app == null || sessionKey.isBlank()) null else try {
            withContext(Dispatchers.IO) { app.knowledgeAccessPlanner.preview(sessionKey) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    var pendingFormPick by rememberSaveable { mutableStateOf(false) }
    var pendingMountId by rememberSaveable { mutableStateOf<String?>(null) }
    val currentOnReauthorize by rememberUpdatedState(onSafReauthorize)
    val currentOnFormPicked by rememberUpdatedState(onSafFormPicked)
    val currentOnPickFailed by rememberUpdatedState(onSafPickFailed)
    val currentOnPickerActive by rememberUpdatedState(onSafPickerActiveChanged)
    val currentPrimaryLabel by rememberUpdatedState(primaryVolumeLabel)

    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        currentOnPickerActive(false)
        val formPick = pendingFormPick
        val requestedMountId = pendingMountId
        pendingFormPick = false
        pendingMountId = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val resultIntent = result.data ?: return@rememberLauncherForActivityResult
        val treeUri = resultIntent.data ?: return@rememberLauncherForActivityResult
        if (requestedMountId != null) {
            currentOnReauthorize(requestedMountId, treeUri.toString(), resultIntent.flags)
        } else if (formPick) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) { describeSafTree(context, treeUri, currentPrimaryLabel) }
                currentOnFormPicked(treeUri.toString(), resultIntent.flags, picked)
            }
        }
    }

    val openAccessSettings: (() -> Unit)? =
        if (BuildConfig.ALL_FILES_ACCESS_AVAILABLE && DistributionCapabilities.allFilesAccessAvailable) {
            {
                try {
                    val intent = RealPathMountSupport.permissionIntent(context)
                    if (intent == null) currentOnPickFailed()
                    else context.startActivity(intent)
                } catch (_: Exception) {
                    currentOnPickFailed()
                }
            }
        } else null

    val knowledgeOption = knowledgePreview?.let(::knowledgeMountOption)
    return remember(context, app, sessionKey, linuxSession, knowledgeOption, openAccessSettings) {
        object : ExternalFoldersPlatformHost {
            override val linuxSession: Boolean = linuxSession
            override val knowledgeMount: KnowledgeMountOption? = knowledgeOption
            override val openAccessSettings: (() -> Unit)? = openAccessSettings
            override val supportsNativeDirectoryPicker: Boolean = false

            override fun hasRealPathPermission(): Boolean = RealPathMountSupport.hasPermission(context)

            override fun launchSafTreePicker(formPick: Boolean, requestedMountId: String?) {
                pendingFormPick = formPick
                pendingMountId = requestedMountId
                currentOnPickerActive(true)
                try {
                    treePicker.launch(
                        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                        ),
                    )
                } catch (_: Exception) {
                    currentOnPickerActive(false)
                    pendingFormPick = false
                    pendingMountId = null
                    currentOnPickFailed()
                }
            }

            override fun pickNativeDirectory(initialPath: String?): String? = null

            override suspend fun mountKnowledge() {
                val planner = app?.knowledgeAccessPlanner ?: return
                if (sessionKey.isBlank()) return
                withContext(Dispatchers.IO) {
                    planner.mount(planner.preview(sessionKey))
                }
            }

            override suspend fun openExternalFile(
                name: String,
                externalOpenTitle: String,
                read: suspend (maxBytes: Long) -> ByteArray,
            ) {
                val intent = prepareExternalFileOpen(context, name, read)
                context.startActivity(
                    Intent.createChooser(intent, externalOpenTitle)
                        .excludingOwnViewer(context)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }

            @Composable
            override fun ObserveResume(onResume: () -> Unit) {
                val lifecycleOwner = LocalLifecycleOwner.current
                val currentOnResume by rememberUpdatedState(onResume)
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) currentOnResume()
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
            }
        }
    }
}

/**
 * 系统授权文件夹的显示名与可读位置：名称取提供方给出的目录显示名，取不到时用文档 ID 末段；
 * 外部存储显示“内部存储/…”位置，其它提供方（如 Termux）显示提供方应用名。查询失败不阻断挂载。
 */
private fun describeSafTree(context: Context, treeUri: Uri, primaryVolumeLabel: String): PickedMountFolder {
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
    val displayName = documentId?.let { id ->
        runCatching {
            context.contentResolver.query(
                DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
    }?.takeIf(String::isNotBlank)
    val location = safTreeLocationLabel(treeUri.authority, documentId, primaryVolumeLabel)
        ?: runCatching {
            val packageManager = context.packageManager
            treeUri.authority?.let { packageManager.resolveContentProvider(it, 0) }
                ?.applicationInfo?.loadLabel(packageManager)?.toString()
        }.getOrNull()
    return PickedMountFolder(displayName ?: safTreeFallbackName(documentId) ?: treeUri.toString(), location)
}

/** 外部应用只获得私有快照的临时读权限，不暴露来源路径或写权限；[read] 由调用方经目录后端读取。 */
internal suspend fun prepareExternalFileOpen(
    context: Context,
    name: String,
    read: suspend (maxBytes: Long) -> ByteArray,
): Intent = withContext(Dispatchers.IO) {
    val bytes = read(EXTERNAL_OPEN_BYTES)
    check(bytes.size.toLong() <= EXTERNAL_OPEN_BYTES)
    val previewsRoot = File(context.filesDir, "external-folder-previews")
    check(previewsRoot.isDirectory || previewsRoot.mkdirs())
    val retained = previewsRoot.listFiles().orEmpty().sortedByDescending { it.lastModified() }
    retained.forEachIndexed { index, file ->
        if (index >= 3 || System.currentTimeMillis() - file.lastModified() > EXTERNAL_PREVIEW_RETENTION_MS) {
            file.deleteRecursively()
        }
    }
    val directory = File(previewsRoot, UUID.randomUUID().toString())
    check(directory.mkdir())
    val snapshot = File(directory, externalPreviewFileName(name))
    snapshot.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", snapshot)
    val extension = snapshot.extension.lowercase()
    val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        clipData = ClipData.newRawUri(name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
