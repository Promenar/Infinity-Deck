package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.io.File
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformSkillImporter(viewModel: AgentSkillsViewModel): () -> Unit {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    return remember(uiActions, scope, viewModel) {
        {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    uiActions.pickFiles(
                        mimeTypes = listOf("application/zip", "text/markdown", "text/plain", "application/octet-stream"),
                        allowMultiple = false,
                    ).firstOrNull()
                }
                if (picked != null && picked.pathOrUri.isNotBlank()) {
                    val file = if (picked.pathOrUri.startsWith("file:")) File(URI(picked.pathOrUri)) else File(picked.pathOrUri)
                    viewModel.importFile(file)
                }
            }
        }
    }
}
