package com.promenar.infinity.ui.developer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.devmode_adb_bridge_desc
import com.promenar.infinity.resources.devmode_adb_bridge_title
import com.promenar.infinity.resources.devmode_adb_copy_cmd_copied
import com.promenar.infinity.resources.devmode_adb_copy_cmd_desc
import com.promenar.infinity.resources.devmode_adb_copy_cmd_title
import com.promenar.infinity.resources.devmode_diag_chooser
import com.promenar.infinity.resources.devmode_diag_pack_seg_scope
import com.promenar.infinity.resources.devmode_diag_pack_seg_size
import com.promenar.infinity.resources.devmode_diag_pack_seg_snapshot
import com.promenar.infinity.resources.devmode_diag_pack_title
import com.promenar.infinity.resources.devmode_disabled
import com.promenar.infinity.resources.devmode_section_diagnostics
import com.promenar.infinity.resources.devmode_section_mode
import com.promenar.infinity.resources.devmode_section_tools
import com.promenar.infinity.resources.devmode_title
import com.promenar.infinity.resources.devmode_toggle_desc
import com.promenar.infinity.resources.devmode_toggle_title
import com.promenar.infinity.resources.devmode_trace_calls_count
import com.promenar.infinity.resources.devmode_trace_cancel
import com.promenar.infinity.resources.devmode_trace_chooser
import com.promenar.infinity.resources.devmode_trace_empty
import com.promenar.infinity.resources.devmode_trace_export_failed
import com.promenar.infinity.resources.devmode_trace_share
import com.promenar.infinity.resources.devmode_trace_sheet_title
import com.promenar.infinity.resources.devmode_trace_title
import com.promenar.infinity.resources.lab_entry_desc
import com.promenar.infinity.resources.lab_title
import com.promenar.infinity.resources.startup_issues_export_failed
import com.promenar.infinity.resources.startup_issues_exported
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import com.promenar.infinity.startup.diagnostics.DiagnosticTraceMode
import com.promenar.infinity.startup.diagnostics.SessionTraceExporter
import com.promenar.infinity.startup.diagnostics.TraceSessionSummary
import com.promenar.infinity.startup.diagnostics.diagnosticBuildFields
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val TAG = "DeveloperScreen"
private const val NDJSON_MIME_TYPE = "application/x-ndjson"

/**
 * 跨平台开发者入口：装载最近会话轨迹，桌面端通过 [LocalPlatformUiActions.saveFile] 导出脱敏 NDJSON 诊断轨迹。
 */
@Composable
fun DeveloperRoute(
    store: DeveloperModeStore,
    database: InfinityDatabase?,
    onNavigateBack: () -> Unit,
    onOpenVisualLab: () -> Unit,
    packageName: String = "com.promenar.infinity",
    startupIssuesSummary: () -> String = { "" },
) {
    val adbBridgeEnabled by store.adbBridgeEnabled.collectAsState()
    val noticeController = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()
    var traceSessions by remember { mutableStateOf<List<TraceSessionSummary>>(emptyList()) }
    var exporting by remember { mutableStateOf(false) }

    val disabledNotice = stringResource(Res.string.devmode_disabled)

    suspend fun loadTraceSessions(): List<TraceSessionSummary> = withContext(Dispatchers.IO) {
        val db = database ?: return@withContext emptyList()
        db.runInDatabaseTransaction {
            SessionTraceExporter(
                sessions = db.sessionDao(),
                messages = db.messageDao(),
                ledger = db.toolExecutionLedgerDao(),
                mode = DiagnosticTraceMode.STRICT_SHAREABLE,
            ).recentSessionSummaries(20)
        }
    }

    suspend fun buildRedactedNdjson(sessionId: String?): String? = withContext(Dispatchers.IO) {
        if (sessionId != null) {
            val db = database ?: return@withContext null
            val lines = SessionTraceExporter(
                sessions = db.sessionDao(),
                messages = db.messageDao(),
                ledger = db.toolExecutionLedgerDao(),
                mode = DiagnosticTraceMode.STRICT_SHAREABLE,
                snapshotTransaction = { read -> db.runInDatabaseTransaction { read() } },
            ).export(sessionId)
            return@withContext lines
                ?.takeIf { it.isNotEmpty() }
                ?.joinToString(separator = "\n", postfix = "\n")
        }
        buildGlobalDiagnosticsNdjson(startupIssuesSummary())
    }

    LaunchedEffect(database) {
        traceSessions = try {
            loadTraceSessions()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

    DeveloperScreen(
        onNavigateBack = onNavigateBack,
        onOpenVisualLab = onOpenVisualLab,
        onDisable = {
            store.setEnabled(false)
            noticeController?.show(InfinityNoticeSeverity.INFO, disabledNotice)
            onNavigateBack()
        },
        packageName = packageName,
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
        onExportDesktopNdjson = { targetSessionId ->
            if (exporting) return@DeveloperScreen null
            exporting = true
            try {
                buildRedactedNdjson(targetSessionId)
            } finally {
                exporting = false
            }
        },
    )
}

/** 构造可分享的脱敏全局诊断 NDJSON 内容（零凭据、零私密正文）。 */
internal suspend fun buildGlobalDiagnosticsNdjson(issueSummary: String): String = withContext(Dispatchers.IO) {
    val events = AppDiagnostics.readRecentEvents(limit = 500)
    buildString {
        appendLine(
            buildJsonObject {
                put("event", "app.build")
                diagnosticBuildFields().forEach { (key, value) -> put(key, value) }
            }.toString(),
        )
        for (record in events) {
            appendLine(record.toJsonLine())
        }
        appendLine(
            buildJsonObject {
                put("event", "app.startup_summary")
                put("summary", DiagnosticRedactor.sanitizeIssueSummary(issueSummary))
            }.toString(),
        )
    }
}

/**
 * 开发者页：版本号连点解锁后出现在设置首页。
 * 提供视觉实验室、会话执行轨迹 Trace JSONL 导出、全局运行诊断包导出、开发者总开关；
 * Android 端显示 Release ADB 调试桥控制，桌面端隐藏 ADB 专属项并提供一键导出脱敏 NDJSON 诊断轨迹按钮。
 */
@Composable
fun DeveloperScreen(
    onNavigateBack: () -> Unit,
    onOpenVisualLab: () -> Unit,
    onDisable: () -> Unit,
    packageName: String = "com.promenar.infinity",
    adbBridgeEnabled: Boolean = true,
    onAdbBridgeToggle: (Boolean) -> Unit = {},
    traceSessions: List<TraceSessionSummary> = emptyList(),
    exporting: Boolean = false,
    onRefreshTraceSessions: () -> Unit = {},
    onExportSessionTrace: (String) -> Unit = {},
    onExportGlobalDiagnostics: () -> Unit = {},
    initialTraceSheetOpen: Boolean = false,
    onFallbackNotify: ((String) -> Unit)? = null,
    onCopyAdbCommands: ((String) -> Unit)? = null,
    onExportDesktopNdjson: (suspend (sessionId: String?) -> String?)? = null,
) {
    val capabilities = LocalPlatformCapabilities.current
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    val scope = rememberCoroutineScope()

    var traceSheetOpen by remember { mutableStateOf(initialTraceSheetOpen) }
    var selectedSessionId by remember(traceSessions) { mutableStateOf(traceSessions.firstOrNull()?.sessionId) }
    var desktopSaving by remember { mutableStateOf(false) }

    val exportedMsg = stringResource(Res.string.startup_issues_exported)
    val exportFailedMsg = stringResource(Res.string.startup_issues_export_failed)
    val traceEmptyFailedMsg = stringResource(Res.string.devmode_trace_export_failed)
    val effectiveExporting = exporting || desktopSaving

    fun notify(message: String, severity: InfinityNoticeSeverity = InfinityNoticeSeverity.INFO) {
        if (noticeController != null) {
            noticeController.show(severity = severity, message = message)
        } else {
            onFallbackNotify?.invoke(message)
        }
    }

    fun exportDesktopNdjsonToFile(sessionId: String?, suggestedName: String) {
        if (effectiveExporting) return
        val producer = onExportDesktopNdjson
        if (producer == null) {
            if (sessionId != null) onExportSessionTrace(sessionId) else onExportGlobalDiagnostics()
            return
        }
        desktopSaving = true
        scope.launch {
            try {
                val ndjson = producer(sessionId)
                if (ndjson.isNullOrBlank()) {
                    notify(traceEmptyFailedMsg, InfinityNoticeSeverity.WARNING)
                    return@launch
                }
                val destination = withContext(Dispatchers.IO) {
                    uiActions.saveFile(suggestedName = suggestedName, mimeType = NDJSON_MIME_TYPE)
                } ?: return@launch
                withContext(Dispatchers.IO) {
                    File(destination).writeText(ndjson, Charsets.UTF_8)
                }
                notify(exportedMsg, InfinityNoticeSeverity.SUCCESS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError(TAG, error)
                notify(exportFailedMsg, InfinityNoticeSeverity.ERROR)
            } finally {
                desktopSaving = false
            }
        }
    }

    val latest = traceSessions.firstOrNull()
    val traceSummarySegments = if (latest == null) {
        listOf("Trace JSONL", stringResource(Res.string.devmode_trace_empty))
    } else {
        listOfNotNull(
            "Trace JSONL",
            latest.title,
            latest.runMode,
            pluralStringResource(Res.plurals.devmode_trace_calls_count, latest.toolCallCount, latest.toolCallCount),
        )
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.devmode_title),
        onBack = onNavigateBack,
        modifier = Modifier.testTag("developer_root"),
    ) { contentPadding ->
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            ) {
                InfinitySettingsSection(title = stringResource(Res.string.devmode_section_tools)) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Science,
                        title = stringResource(Res.string.lab_title),
                        subtitle = stringResource(Res.string.lab_entry_desc),
                        onClick = onOpenVisualLab,
                        showChevron = true,
                        modifier = Modifier.testTag("developer_visual_lab"),
                    )
                }

                InfinitySettingsSection(title = stringResource(Res.string.devmode_section_diagnostics)) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.Timeline,
                        title = stringResource(Res.string.devmode_trace_title),
                        subtitleSegments = traceSummarySegments,
                        enabled = !effectiveExporting && traceSessions.isNotEmpty(),
                        onClick = {
                            onRefreshTraceSessions()
                            selectedSessionId = selectedSessionId?.takeIf { id -> traceSessions.any { it.sessionId == id } }
                                ?: traceSessions.firstOrNull()?.sessionId
                            traceSheetOpen = true
                        },
                        showChevron = true,
                        modifier = Modifier.testTag("developer_export_trace"),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    InfinitySettingsItem(
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(Res.string.devmode_diag_pack_title),
                        subtitleSegments = listOf(
                            stringResource(Res.string.devmode_diag_pack_seg_snapshot),
                            stringResource(Res.string.devmode_diag_pack_seg_size),
                            stringResource(Res.string.devmode_diag_pack_seg_scope),
                        ),
                        enabled = !effectiveExporting,
                        onClick = {
                            if (capabilities.isDesktop && onExportDesktopNdjson != null) {
                                exportDesktopNdjsonToFile(sessionId = null, suggestedName = "infinity-diagnostics.ndjson")
                            } else {
                                onExportGlobalDiagnostics()
                            }
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        modifier = Modifier.testTag("developer_export_global"),
                    )
                    if (capabilities.isDesktop) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        val quickExportLabel = if (latest != null) {
                            "${stringResource(Res.string.devmode_trace_chooser)} (NDJSON)"
                        } else {
                            "${stringResource(Res.string.devmode_diag_chooser)} (NDJSON)"
                        }
                        val quickExportFileName = if (latest != null) {
                            "infinity-session-trace.ndjson"
                        } else {
                            "infinity-diagnostics.ndjson"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            InfinityButton(
                                text = quickExportLabel,
                                onClick = {
                                    exportDesktopNdjsonToFile(
                                        sessionId = latest?.sessionId,
                                        suggestedName = quickExportFileName,
                                    )
                                },
                                variant = InfinityButtonVariant.Primary,
                                size = InfinityButtonSize.Default,
                                enabled = !effectiveExporting,
                                icon = Icons.Rounded.FileDownload,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("developer_export_ndjson"),
                            )
                        }
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        SettingsToggle(
                            title = stringResource(Res.string.devmode_adb_bridge_title),
                            description = stringResource(Res.string.devmode_adb_bridge_desc),
                            checked = adbBridgeEnabled,
                            onCheckedChange = onAdbBridgeToggle,
                            icon = Icons.Rounded.Terminal,
                            modifier = Modifier.testTag("developer_adb_bridge_toggle"),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        val copyAdbLabel = stringResource(Res.string.devmode_adb_copy_cmd_title)
                        val copiedAdbToast = stringResource(Res.string.devmode_adb_copy_cmd_copied)
                        InfinitySettingsItem(
                            icon = Icons.Rounded.ContentCopy,
                            title = copyAdbLabel,
                            subtitle = stringResource(Res.string.devmode_adb_copy_cmd_desc),
                            onClick = {
                                val cmds = listOf(
                                    "adb shell dumpsys activity provider $packageName/.startup.diagnostics.DiagnosticDumpProvider --recent --since 0",
                                    "adb shell dumpsys activity provider $packageName/.startup.diagnostics.DiagnosticDumpProvider --trace latest",
                                ).joinToString("\n")
                                if (onCopyAdbCommands != null) {
                                    onCopyAdbCommands(cmds)
                                } else {
                                    uiActions.copyToClipboard(cmds)
                                }
                                notify(copiedAdbToast, InfinityNoticeSeverity.INFO)
                            },
                            modifier = Modifier.testTag("developer_adb_copy_cmd"),
                        )
                    }
                }

                InfinitySettingsSection(title = stringResource(Res.string.devmode_section_mode)) {
                    SettingsToggle(
                        title = stringResource(Res.string.devmode_toggle_title),
                        description = stringResource(Res.string.devmode_toggle_desc),
                        checked = true,
                        onCheckedChange = { if (!it) onDisable() },
                        icon = Icons.Rounded.DeveloperMode,
                        modifier = Modifier.testTag("developer_mode_toggle"),
                    )
                }
            }
        }
    }

    InfinityBottomSheet(
        show = traceSheetOpen,
        onDismiss = { traceSheetOpen = false },
        title = stringResource(Res.string.devmode_trace_sheet_title),
        height = InfinitySheetHeight.Content,
    ) {
        TraceSessionPickerContent(
            sessions = traceSessions,
            selectedSessionId = selectedSessionId,
            formatDate = { updatedAt -> PlatformFormatters.formatDateTime(updatedAt) },
            onSelect = { selectedSessionId = it },
            onDismiss = { traceSheetOpen = false },
            onConfirm = { id ->
                traceSheetOpen = false
                if (capabilities.isDesktop && onExportDesktopNdjson != null) {
                    exportDesktopNdjsonToFile(sessionId = id, suggestedName = "infinity-session-trace.ndjson")
                } else {
                    onExportSessionTrace(id)
                }
            },
        )
    }
}

@Composable
internal fun TraceSessionPickerContent(
    sessions: List<TraceSessionSummary>,
    selectedSessionId: String?,
    formatDate: (Long) -> String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = InfinitySpacing.Large),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium),
    ) {
        if (sessions.isEmpty()) {
            Text(
                text = stringResource(Res.string.devmode_trace_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.Medium),
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = InfinitySpacing.Medium)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                sessions.forEachIndexed { index, summary ->
                    val selected = summary.sessionId == selectedSessionId
                    val segments = listOfNotNull(
                        summary.runMode,
                        formatDate(summary.updatedAt),
                        pluralStringResource(Res.plurals.devmode_trace_calls_count, summary.toolCallCount, summary.toolCallCount),
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = InfinitySpacing.RowTwoLineHeight)
                            .clip(InfinityShapeTokens.Medium)
                            .semantics { this.selected = selected }
                            .clickable(role = Role.RadioButton) { onSelect(summary.sessionId) },
                        shape = InfinityShapeTokens.Medium,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(InfinitySpacing.RowTwoLineGap, Alignment.CenterVertically),
                        ) {
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                Text(
                                    text = summary.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            InfinityScrollingLine(Modifier.fillMaxWidth()) {
                                InfinityMetaLine(
                                    segments = segments,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (index < sessions.lastIndex && !selected) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    }
                }
            }
        }
        InfinityPillRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = InfinitySpacing.ScreenHorizontal),
            spacing = 10.dp,
        ) {
            InfinityPillButton(
                text = stringResource(Res.string.devmode_trace_cancel),
                onClick = onDismiss,
            )
            InfinityPillButton(
                text = stringResource(Res.string.devmode_trace_share),
                onClick = { selectedSessionId?.let(onConfirm) },
                tone = InfinityPillTone.PRIMARY,
                enabled = selectedSessionId != null,
            )
        }
    }
}
