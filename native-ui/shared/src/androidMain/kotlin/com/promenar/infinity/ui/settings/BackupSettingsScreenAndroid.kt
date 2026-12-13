package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.InputStream
import java.io.OutputStream

/** Android NavGraph 入口薄壳：装配 [BackupViewModel] 后委托跨端备份页。 */
@Composable
fun BackupSettingsScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: BackupViewModel = viewModel(
        factory = BackupViewModel.factory(context.applicationContext as Application),
    )
    BackupSettingsScreen(onNavigateBack = onNavigateBack, viewModel = viewModel)
}

@Composable
internal actual fun rememberPlatformBackupDocumentHandler(
    onExportTarget: (openStream: () -> OutputStream?) -> Unit,
    onExportCancelled: () -> Unit,
    onImportSource: (BackupDocumentSource) -> Unit,
): BackupDocumentHandler {
    val context = LocalContext.current
    val latestExportTarget by rememberUpdatedState(onExportTarget)
    val latestExportCancelled by rememberUpdatedState(onExportCancelled)
    val latestImportSource by rememberUpdatedState(onImportSource)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) {
            latestExportCancelled()
        } else {
            latestExportTarget { context.contentResolver.openOutputStream(uri) }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            latestImportSource(
                object : BackupDocumentSource {
                    override fun openInputStream(): InputStream? = context.contentResolver.openInputStream(uri)
                },
            )
        }
    }

    return remember(exportLauncher, importLauncher) {
        object : BackupDocumentHandler {
            override fun launchExport(suggestedName: String) {
                exportLauncher.launch(suggestedName)
            }

            override fun launchImport() {
                importLauncher.launch("*/*")
            }
        }
    }
}
