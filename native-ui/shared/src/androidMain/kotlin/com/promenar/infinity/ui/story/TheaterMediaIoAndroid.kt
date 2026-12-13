package com.promenar.infinity.ui.story

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.ui.avatar.AvatarCropFiles
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_AVATAR_READ_BYTES = 32 * 1024 * 1024

internal fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull() ?: uri.lastPathSegment

internal suspend fun importPortraitFromUri(
    context: Context,
    catalog: StoryCatalogRepository,
    uri: Uri,
): StoryPortraitAsset = withContext(Dispatchers.IO) {
    val tempFile = File.createTempFile("theater-portrait-", ".tmp", context.cacheDir)
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            copyBoundedStreamToFile(
                input = input,
                destination = tempFile,
                maxBytes = StoryPortraitStore.MAX_VIDEO_BYTES.toLong(),
                tooLargeMessage = "立绘文件超出大小限制",
                emptyMessage = "立绘文件为空",
            )
        } ?: error("无法读取所选立绘文件")
        catalog.importPortraitAssetFromFile(tempFile, context.contentResolver.getType(uri))
    } finally {
        runCatching { tempFile.delete() }
    }
}

@Composable
internal actual fun rememberTheaterCroppedAvatarReader(): suspend (LegacyImageUri) -> ByteArray {
    val context = LocalContext.current
    return remember(context) {
        { croppedUri: LegacyImageUri ->
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(croppedUri)?.use { input ->
                        readBoundedStreamBytes(
                            input = input,
                            maxBytes = MAX_AVATAR_READ_BYTES,
                            tooLargeMessage = "头像文件超出大小限制",
                            emptyMessage = "头像文件为空",
                        )
                    } ?: error("无法读取裁切后的头像")
                } finally {
                    AvatarCropFiles.deleteIfOwned(context.cacheDir, croppedUri)
                }
            }
        }
    }
}

@Composable
internal actual fun rememberTheaterSingleFilePicker(
    mimeTypes: List<String>,
    maxBytes: Int,
    onPicked: (ByteArray) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)
    val mimeArray = remember(mimeTypes) { mimeTypes.toTypedArray() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        readBoundedStreamBytes(input = input, maxBytes = maxBytes)
                    } ?: error("无法读取文件")
                }
            }.onSuccess { bytes ->
                currentOnPicked(bytes)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                currentOnError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    return remember(launcher, mimeArray) {
        { launcher.launch(mimeArray) }
    }
}

@Composable
internal actual fun rememberTheaterFileExporter(
    mimeType: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
): (suggestedFileName: String, bytes: ByteArray) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        val bytes = pendingBytes ?: return@rememberLauncherForActivityResult
        pendingBytes = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入文件")
                }
            }.onSuccess {
                currentOnSuccess()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                currentOnError(err.message ?: err.javaClass.simpleName)
            }
        }
    }

    return remember(launcher) {
        { suggestedFileName, bytes ->
            pendingBytes = bytes
            launcher.launch(suggestedFileName)
        }
    }
}

@Composable
internal actual fun rememberTheaterBatchPortraitPicker(
    catalog: StoryCatalogRepository,
    allowVideo: Boolean,
    onLoadingChange: (Boolean) -> Unit,
    onImported: (List<TheaterImportedPortraitItem>) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnLoading by rememberUpdatedState(onLoadingChange)
    val currentOnImported by rememberUpdatedState(onImported)
    val currentOnError by rememberUpdatedState(onError)

    val handleUris: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                currentOnLoading(true)
                try {
                    val items = mutableListOf<TheaterImportedPortraitItem>()
                    for (uri in uris) {
                        val asset = runCatching {
                            importPortraitFromUri(context, catalog, uri)
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                            currentOnError(err.message ?: err.javaClass.simpleName)
                        }.getOrNull() ?: continue
                        items += TheaterImportedPortraitItem(
                            displayName = queryDisplayName(context, uri),
                            asset = asset,
                        )
                    }
                    if (items.isNotEmpty()) {
                        currentOnImported(items)
                    }
                } finally {
                    currentOnLoading(false)
                }
            }
        }
    }

    val openDocsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = handleUris,
    )
    val getImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
        onResult = handleUris,
    )

    return remember(allowVideo, openDocsLauncher, getImagesLauncher) {
        {
            if (allowVideo) {
                openDocsLauncher.launch(THEATER_PORTRAIT_MIME_TYPES)
            } else {
                getImagesLauncher.launch("image/*")
            }
        }
    }
}
