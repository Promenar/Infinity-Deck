package com.promenar.infinity.ui.startup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.startup.StartupIssue
import kotlinx.coroutines.CompletableDeferred

/** Android 兼容重载：从 [InfinityApplication] 读取启动问题状态并保留系统文档导出选择器。 */
@Composable
fun StartupIssuesSheet(
    onDismiss: () -> Unit,
    diagnosisAgentId: (List<StartupIssue>) -> String?,
    onOpenSession: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    val issues by app.startupIssues.collectAsState()
    var pendingExport by remember { mutableStateOf<CompletableDeferred<Uri?>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        pendingExport?.complete(uri)
        pendingExport = null
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingExport?.cancel()
            pendingExport = null
        }
    }

    StartupIssuesSheet(
        issues = issues,
        scopeDisplayName = { scope -> app.startupIssueManager.scopeDisplayName(scope) },
        onResolveIssue = { issueId, action, confirmed ->
            app.resolveStartupIssue(issueId, action, confirmed)
        },
        onDismiss = onDismiss,
        diagnosisAgentId = diagnosisAgentId,
        onCreateDiagnosticSession = { issueIds, agentId ->
            app.createDiagnosticSession(issueIds, agentId).id
        },
        onOpenSession = onOpenSession,
        onExportDiagnostics = { output -> app.exportStartupDiagnostics(output) },
        onExportWithPlatformPicker = {
            val deferred = CompletableDeferred<Uri?>()
            pendingExport?.cancel()
            pendingExport = deferred
            exportLauncher.launch("infinity-diagnostics.txt")
            val uri = deferred.await() ?: return@StartupIssuesSheet null
            checkNotNull(app.contentResolver.openOutputStream(uri)).use { app.exportStartupDiagnostics(it) }
            true
        },
    )
}
