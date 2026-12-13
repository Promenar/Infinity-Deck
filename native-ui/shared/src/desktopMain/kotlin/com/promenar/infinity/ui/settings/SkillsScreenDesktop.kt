package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.promenar.infinity.platform.LocalPlatformUiActions
import kotlinx.coroutines.CancellationException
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
                val picked = try {
                    withContext(Dispatchers.IO) {
                        uiActions.pickFiles(
                            mimeTypes = listOf("application/zip", "text/markdown", "text/plain", "application/octet-stream"),
                            allowMultiple = false,
                        ).firstOrNull()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (err: Exception) {
                    viewModel.importFromStream(open = { throw err })
                    return@launch
                }
                if (picked != null && picked.pathOrUri.isNotBlank()) {
                    val file = resolveDesktopPickedFile(picked.pathOrUri)
                    if (file != null) {
                        viewModel.importFile(file)
                    } else {
                        viewModel.importFromStream(open = { null })
                    }
                }
            }
        }
    }
}
