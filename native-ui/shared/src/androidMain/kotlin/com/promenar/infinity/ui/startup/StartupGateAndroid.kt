package com.promenar.infinity.ui.startup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.promenar.infinity.InfinityApplication
import kotlinx.coroutines.launch

/** Android 专属 [InfinityApplication] 门控绑定壳：装配启动状态流与文档导出选择器。 */
@Composable
fun StartupGate(
    app: InfinityApplication,
    readyContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val startupState by app.startupState.collectAsStateWithLifecycle()
    val blockedSummary by app.startupBlockedSummary.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val exportDiagnostics = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                // 阻断页没有可写的业务界面，导出失败只能留给用户重试。
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { app.exportStartupDiagnostics(it) }
                }
            }
        }
    }

    StartupGate(
        state = startupState,
        onRetry = app::retryStartupRecovery,
        onRecoverBothDatabases = app::startDualDatabaseRecovery,
        blockedDetail = blockedSummary,
        onExportDiagnostics = { exportDiagnostics.launch("infinity-diagnostics.txt") },
        readyContent = readyContent,
    )
}
