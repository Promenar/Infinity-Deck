package com.promenar.infinity.ui.rag

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.NoopPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.doc_editor_clipboard_label
import org.jetbrains.compose.resources.stringResource

/** Android NavGraph 兼容入口：自动经 [LocalContext] 装配 [DocEditorViewModel] 与系统剪贴板回退。 */
@Composable
fun DocEditorScreen(
    workspaceRootUuid: String,
    docId: String,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: DocEditorViewModel = viewModel(
        factory = DocEditorViewModel.factory(context.applicationContext as Application),
    )
    val platformUiActions = LocalPlatformUiActions.current
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val clipboardLabel = stringResource(Res.string.doc_editor_clipboard_label)
    DocEditorScreen(
        workspaceRootUuid = workspaceRootUuid,
        docId = docId,
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onCopyToClipboard = if (platformUiActions === NoopPlatformUiActions) {
            { content ->
                clipboard?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, content))
            }
        } else {
            null
        },
    )
}
