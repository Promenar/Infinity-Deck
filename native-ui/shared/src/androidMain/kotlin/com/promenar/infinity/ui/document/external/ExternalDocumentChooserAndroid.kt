package com.promenar.infinity.ui.document.external

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.MainActivity
import com.promenar.infinity.data.document.external.ExternalMarkdown
import java.io.OutputStream

/**
 * “用其它应用打开”的选择器不列出本应用：本应用的外部文档查看器不接收自己 FileProvider 的内容链接，
 * 应用内已有对应的查看入口。
 */
fun Intent.excludingOwnViewer(context: Context): Intent =
    putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))

@Composable
internal actual fun rememberExternalDocumentSaveAsAction(
    onTarget: ((() -> OutputStream?) -> Unit),
): (suggestedName: String) -> Unit {
    val context = LocalContext.current
    val currentOnTarget by rememberUpdatedState(onTarget)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExternalMarkdown.MARKDOWN_MIME)) { uri ->
        if (uri != null) {
            currentOnTarget { context.contentResolver.openOutputStream(uri, "wt") }
        }
    }
    return { suggestedName -> launcher.launch(suggestedName) }
}
