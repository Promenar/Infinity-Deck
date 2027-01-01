package com.promenar.infinity.ui.canvas

import com.promenar.infinity.ui.common.InfinityNoticeSource
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.promenar.infinity.R
import com.promenar.infinity.data.artifact.ArtifactFileSnapshot
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.document.external.excludingOwnViewer
import com.promenar.infinity.ui.media.MediaFileActions
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformOpenArtifactExternally(): suspend (ArtifactFileSnapshot) -> Unit {
    val context = LocalContext.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(context, noticeController) {
        { snapshot -> openArtifactExternally(context, snapshot, noticeController) }
    }
}

/** 复制到分享缓存目录（文件名用产物原名），再以只读 content URI 交给其它应用；错误提示优先走顶部悬浮胶囊。 */
internal suspend fun openArtifactExternally(
    context: Context,
    snapshot: ArtifactFileSnapshot,
    noticeController: InfinityNoticeController? = null,
) {
    val uri = try {
        withContext(Dispatchers.IO) {
            MediaFileActions.cleanupShareCache(context.cacheDir)
            val directory = File(MediaFileActions.shareDirectory(context.cacheDir), UUID.randomUUID().toString()).apply { mkdirs() }
            val name = (snapshot.summary.fileName ?: snapshot.file.name)
                .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
                .take(120)
                .ifBlank { "artifact" }
            val copy = File(directory, name)
            snapshot.file.inputStream().use { input -> copy.outputStream().use { input.copyTo(it) } }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        val text = context.getString(R.string.artifact_file_load_error)
        if (noticeController != null) {
            noticeController.show(InfinityNoticeSeverity.ERROR, text, source = InfinityNoticeSource.FILES)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
        return
    }
    val mime = snapshot.summary.mimeType?.takeIf { it.contains('/') } ?: "application/octet-stream"
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        clipData = ClipData.newRawUri(snapshot.summary.title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(
            Intent.createChooser(view, null).excludingOwnViewer(context).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    } catch (_: ActivityNotFoundException) {
        val text = context.getString(R.string.artifact_no_app)
        if (noticeController != null) {
            noticeController.show(InfinityNoticeSeverity.WARNING, text, source = InfinityNoticeSource.FILES)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}
