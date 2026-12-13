package com.promenar.infinity.ui.media

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.ui.document.external.excludingOwnViewer
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android 兼容构造：保留原有接 Context 的媒体文件操作入口。 */
fun MediaFileActions(
    context: Context,
    resolver: WorkspaceMediaResolver,
    sessionId: String,
): MediaFileActions = MediaFileActions(AndroidMediaFileActionsPlatform(context, resolver, sessionId))

fun MediaFileActions.Companion.shareDirectory(context: Context): File =
    shareDirectory(context.cacheDir)

fun MediaFileActions.Companion.cleanupShareCache(
    context: Context,
    maxAgeMs: Long = SHARE_MAX_AGE_MS,
) {
    cleanupShareCache(context.cacheDir, maxAgeMs)
}

@Composable
internal actual fun rememberPlatformMediaFileActions(environment: WorkspaceMediaEnvironment): MediaFileActions {
    val context = LocalContext.current
    return remember(context, environment) {
        MediaFileActions(context, environment.resolver, environment.sessionId)
    }
}

private class AndroidMediaFileActionsPlatform(
    private val context: Context,
    private val resolver: WorkspaceMediaResolver,
    private val sessionId: String,
) : MediaFileActionsPlatform {
    private val appContext = context.applicationContext ?: context

    override suspend fun save(available: MediaResolution.Available): MediaActionResult = withContext(Dispatchers.IO) {
        val ref = available.ref
        val target = mediaSaveTarget(ref.kind, ref.mimeType)
        val collection = when (target.collection) {
            MediaSaveCollection.PICTURES -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            MediaSaveCollection.MOVIES -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            MediaSaveCollection.DOWNLOADS -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, mediaDisplayName(ref.path))
            put(MediaStore.MediaColumns.MIME_TYPE, target.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, target.relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val contentResolver = appContext.contentResolver
        val uri = runCatching { contentResolver.insert(collection, values) }.getOrNull()
            ?: return@withContext MediaActionResult.Failed(MediaActionFailure.WRITE_FAILED)
        try {
            openWorkspaceMediaSource(resolver, sessionId, available).use { input ->
                val output = contentResolver.openOutputStream(uri) ?: throw IOException("无法写入媒体库")
                output.use { input.copyTo(it, MediaFileActions.COPY_BUFFER) }
            }
            contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            MediaActionResult.Saved(target.relativePath)
        } catch (error: Throwable) {
            runCatching { contentResolver.delete(uri, null, null) }
            if (error is CancellationException) throw error
            MediaActionResult.Failed(
                if (error is MediaSourceReadException) MediaActionFailure.READ_FAILED else MediaActionFailure.WRITE_FAILED,
                error.message,
            )
        }
    }

    override suspend fun share(available: MediaResolution.Available): MediaActionResult {
        val uri = shareableUri(available) ?: return MediaActionResult.Failed(MediaActionFailure.READ_FAILED)
        val mime = available.ref.mimeType.takeIf { it.contains('/') } ?: GENERIC_MEDIA_MIME
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(mediaDisplayName(available.ref.path), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launch(Intent.createChooser(send, null))
    }

    override suspend fun openWith(available: MediaResolution.Available): MediaActionResult {
        val uri = shareableUri(available) ?: return MediaActionResult.Failed(MediaActionFailure.READ_FAILED)
        val mime = available.ref.mimeType.takeIf { it.contains('/') } ?: GENERIC_MEDIA_MIME
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            clipData = ClipData.newRawUri(mediaDisplayName(available.ref.path), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launch(Intent.createChooser(view, null).excludingOwnViewer(context))
    }

    override suspend fun revealInFileManager(available: MediaResolution.Available): MediaActionResult =
        openWith(available)

    override suspend fun copyPath(available: MediaResolution.Available): MediaActionResult {
        val text = (available.source as? MediaSource.LocalFile)?.file?.absolutePath ?: available.ref.path
        val clipboard = appContext.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(mediaDisplayName(available.ref.path), text))
        return MediaActionResult.Copied(text)
    }

    private fun launch(intent: Intent): MediaActionResult = try {
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        MediaActionResult.Launched
    } catch (_: ActivityNotFoundException) {
        MediaActionResult.Failed(MediaActionFailure.NO_APP)
    }

    /** FileProvider 可覆盖时直接生成 content URI，否则复制到缓存分享子目录。 */
    private suspend fun shareableUri(available: MediaResolution.Available): Uri? = withContext(Dispatchers.IO) {
        val authority = "${appContext.packageName}.fileprovider"
        val shareRoot = MediaFileActions.shareDirectory(appContext)
        val roots = listOf(appContext.filesDir, shareRoot, File(appContext.cacheDir, "legacy-attachment-preview"))
        runCatching {
            when (val route = mediaShareRoute(available.source, roots)) {
                is MediaShareRoute.Direct -> FileProvider.getUriForFile(appContext, authority, route.file)
                MediaShareRoute.CopyToCache -> {
                    MediaFileActions.cleanupShareCache(appContext)
                    val directory = File(shareRoot, UUID.randomUUID().toString()).apply { mkdirs() }
                    val copy = File(directory, MediaFileActions.safeFileName(mediaDisplayName(available.ref.path)))
                    openWorkspaceMediaSource(resolver, sessionId, available).use { input ->
                        copy.outputStream().use { input.copyTo(it, MediaFileActions.COPY_BUFFER) }
                    }
                    FileProvider.getUriForFile(appContext, authority, copy)
                }
            }
        }.getOrNull()
    }
}
