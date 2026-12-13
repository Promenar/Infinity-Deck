package com.promenar.infinity.ui.document.external

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.data.document.external.ExternalMarkdown
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberExternalDocumentSaveAsAction(
    onTarget: ((() -> OutputStream?) -> Unit),
): (suggestedName: String) -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val currentOnTarget by rememberUpdatedState(onTarget)
    return remember(uiActions, scope) {
        { suggestedName: String ->
            scope.launch {
                val chosenPath = withContext(Dispatchers.IO) {
                    uiActions.saveFile(suggestedName = suggestedName, mimeType = ExternalMarkdown.MARKDOWN_MIME)
                }
                if (!chosenPath.isNullOrBlank()) {
                    currentOnTarget {
                        val file = File(chosenPath)
                        file.parentFile?.mkdirs()
                        FileOutputStream(file)
                    }
                }
            }
        }
    }
}
