package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.promenar.infinity.platform.LocalPlatformUiActions
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberPlatformBackupDocumentHandler(
    onExportTarget: (openStream: () -> OutputStream?) -> Unit,
    onExportCancelled: () -> Unit,
    onImportSource: (BackupDocumentSource) -> Unit,
): BackupDocumentHandler {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    val latestExportTarget by rememberUpdatedState(onExportTarget)
    val latestExportCancelled by rememberUpdatedState(onExportCancelled)
    val latestImportSource by rememberUpdatedState(onImportSource)

    return remember(uiActions, scope) {
        object : BackupDocumentHandler {
            override fun launchExport(suggestedName: String) {
                scope.launch {
                    val path = withContext(Dispatchers.IO) {
                        uiActions.saveFile(suggestedName, "application/octet-stream")
                    }
                    if (path.isNullOrBlank()) {
                        latestExportCancelled()
                    } else {
                        latestExportTarget {
                            val target = if (path.startsWith("file:")) File(URI(path)) else File(path)
                            target.parentFile?.mkdirs()
                            target.outputStream()
                        }
                    }
                }
            }

            override fun launchImport() {
                scope.launch {
                    val picked = withContext(Dispatchers.IO) {
                        uiActions.pickFiles(emptyList(), allowMultiple = false).firstOrNull()
                    }
                    if (picked != null && picked.pathOrUri.isNotBlank()) {
                        val file = if (picked.pathOrUri.startsWith("file:")) File(URI(picked.pathOrUri)) else File(picked.pathOrUri)
                        latestImportSource(
                            object : BackupDocumentSource {
                                override fun openInputStream(): InputStream? =
                                    file.takeIf { it.isFile }?.inputStream()
                            },
                        )
                    }
                }
            }
        }
    }
}
