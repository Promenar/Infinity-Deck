package com.promenar.infinity.ui.developer

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.devmode_adb_copy_cmd_title
import com.promenar.infinity.resources.devmode_diag_chooser
import com.promenar.infinity.resources.devmode_disabled
import com.promenar.infinity.resources.devmode_trace_chooser
import com.promenar.infinity.resources.devmode_trace_export_failed
import com.promenar.infinity.startup.diagnostics.SessionTraceExporter
import com.promenar.infinity.startup.diagnostics.TraceSessionSummary
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Android 导航兼容入口：装载最近会话轨迹清单，处理 ADB 调试桥开关与 FileProvider 诊断分享。 */
@Composable
fun DeveloperRoute(
    onNavigateBack: () -> Unit,
    onOpenVisualLab: () -> Unit,
) {
    val context = LocalContext.current
    val notices = LocalInfinityNoticeController.current
    val app = context.applicationContext as? InfinityApplication
    val store = remember(context) { DeveloperModeStore.get(context) }
    val adbBridgeEnabled by store.adbBridgeEnabled.collectAsState()
    val scope = rememberCoroutineScope()
    var traceSessions by remember { mutableStateOf<List<TraceSessionSummary>>(emptyList()) }
    var exporting by remember { mutableStateOf(false) }

    suspend fun loadTraceSessions(): List<TraceSessionSummary> = withContext(Dispatchers.IO) {
        if (app == null) return@withContext emptyList()
        app.database.withTransaction {
            SessionTraceExporter(
                app.database.sessionDao(),
                app.database.messageDao(),
                app.database.toolExecutionLedgerDao(),
            ).recentSessionSummaries(20)
        }
    }

    LaunchedEffect(app) {
        traceSessions = try {
            loadTraceSessions()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

    val traceChooserTitle = stringResource(Res.string.devmode_trace_chooser)
    val diagChooserTitle = stringResource(Res.string.devmode_diag_chooser)
    val disabledMessage = stringResource(Res.string.devmode_disabled)
    val traceExportFailedMessage = stringResource(Res.string.devmode_trace_export_failed)
    val copyAdbLabel = stringResource(Res.string.devmode_adb_copy_cmd_title)

    DeveloperScreen(
        onNavigateBack = onNavigateBack,
        onOpenVisualLab = onOpenVisualLab,
        onDisable = {
            store.setEnabled(false)
            notices?.show(InfinityNoticeSeverity.INFO, disabledMessage, source = InfinityNoticeSource.DEVELOPER)
            onNavigateBack()
        },
        packageName = context.packageName,
        adbBridgeEnabled = adbBridgeEnabled,
        onAdbBridgeToggle = store::setAdbBridgeEnabled,
        traceSessions = traceSessions,
        exporting = exporting,
        onRefreshTraceSessions = {
            scope.launch {
                traceSessions = try {
                    loadTraceSessions()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
            }
        },
        onExportSessionTrace = { sessionId ->
            if (!exporting) {
                exporting = true
                scope.launch {
                    try {
                        val file = InfinityLogger.prepareSessionTraceExport(context, sessionId)
                        if (file != null) {
                            shareDiagnosticJsonl(context, file, traceChooserTitle)
                        } else {
                            notices?.show(InfinityNoticeSeverity.ERROR, traceExportFailedMessage, source = InfinityNoticeSource.DEVELOPER)
                        }
                    } finally {
                        exporting = false
                    }
                }
            }
        },
        onExportGlobalDiagnostics = {
            if (!exporting) {
                exporting = true
                scope.launch {
                    try {
                        val file = InfinityLogger.prepareDiagnosticExport(context)
                        shareDiagnosticJsonl(context, file, diagChooserTitle)
                    } finally {
                        exporting = false
                    }
                }
            }
        },
        onFallbackNotify = { message ->
            notices?.show(InfinityNoticeSeverity.INFO, message, source = InfinityNoticeSource.DEVELOPER)
        },
        onCopyAdbCommands = { cmds ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(copyAdbLabel, cmds))
        },
    )
}

private fun shareDiagnosticJsonl(context: Context, file: File, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/x-ndjson"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
