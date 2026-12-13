package com.promenar.infinity.ui.document.external

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.R

@Composable
internal actual fun formatExternalDocumentSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal actual fun formatExternalDocumentRelativeTime(timestampMs: Long): String =
    DateUtils.getRelativeTimeSpanString(timestampMs).toString()

/** 外部文档通知对应的 Android 兼容提示文字（保留供 MainActivity 直接同步读取）。 */
fun ExternalDocumentNotice.message(context: Context): String = when (this) {
    is ExternalDocumentNotice.Saved -> context.getString(
        R.string.doc_viewer_saved,
        folderPath.split('/').lastOrNull(String::isNotBlank) ?: context.getString(R.string.doc_viewer_storage),
    )
    ExternalDocumentNotice.SaveFailed -> context.getString(R.string.doc_viewer_save_failed)
    ExternalDocumentNotice.SavedAs -> context.getString(R.string.doc_viewer_saved_as)
    ExternalDocumentNotice.SaveAsFailed -> context.getString(R.string.doc_viewer_save_failed)
    ExternalDocumentNotice.SendFailed -> context.getString(R.string.doc_viewer_send_failed)
    ExternalDocumentNotice.CreateSessionFailed -> context.getString(R.string.doc_viewer_create_session_failed)
}
