package com.promenar.infinity.ui.startup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.common.InfinityOpticalVeilActionCue
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.file_cleanup_incomplete
import com.promenar.infinity.resources.run_mode_startup_action
import com.promenar.infinity.resources.run_mode_startup_banner_detail
import com.promenar.infinity.resources.run_mode_startup_banner_title
import com.promenar.infinity.resources.startup_issue_title_adoption
import com.promenar.infinity.resources.startup_issue_title_background
import com.promenar.infinity.resources.startup_issue_title_catalog
import com.promenar.infinity.resources.startup_issue_title_confirmations
import com.promenar.infinity.resources.startup_issue_title_data
import com.promenar.infinity.resources.startup_issue_title_file_operation
import com.promenar.infinity.resources.startup_issue_title_inventory
import com.promenar.infinity.resources.startup_issue_title_memory
import com.promenar.infinity.resources.startup_issue_title_schedules
import com.promenar.infinity.resources.startup_issue_title_session_delete
import com.promenar.infinity.resources.startup_issue_title_tool_ledger
import com.promenar.infinity.resources.startup_issue_title_vectors
import com.promenar.infinity.resources.startup_issues_abandon
import com.promenar.infinity.resources.startup_issues_abandon_message
import com.promenar.infinity.resources.startup_issues_abandon_short
import com.promenar.infinity.resources.startup_issues_abandon_title
import com.promenar.infinity.resources.startup_issues_banner_detail
import com.promenar.infinity.resources.startup_issues_banner_title
import com.promenar.infinity.resources.startup_issues_diagnose
import com.promenar.infinity.resources.startup_issues_diagnose_unavailable
import com.promenar.infinity.resources.startup_issues_export
import com.promenar.infinity.resources.startup_issues_export_failed
import com.promenar.infinity.resources.startup_issues_exported
import com.promenar.infinity.resources.startup_issues_failed
import com.promenar.infinity.resources.startup_issues_handle
import com.promenar.infinity.resources.startup_issues_intro
import com.promenar.infinity.resources.startup_issues_no_records
import com.promenar.infinity.resources.startup_issues_none
import com.promenar.infinity.resources.startup_issues_records
import com.promenar.infinity.resources.startup_issues_records_note
import com.promenar.infinity.resources.startup_issues_resolved
import com.promenar.infinity.resources.startup_issues_retry
import com.promenar.infinity.resources.startup_issues_session_paused_detail
import com.promenar.infinity.resources.startup_issues_session_paused_title
import com.promenar.infinity.resources.startup_issues_title
import com.promenar.infinity.resources.startup_issues_view
import com.promenar.infinity.startup.StartupIssue
import com.promenar.infinity.startup.StartupIssueAction
import com.promenar.infinity.startup.StartupIssueResolution
import com.promenar.infinity.startup.StartupIssueScope
import com.promenar.infinity.startup.StartupScopeKind
import com.promenar.infinity.startup.StartupStep
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityPillButton
import com.promenar.infinity.ui.common.InfinityPillRow
import com.promenar.infinity.ui.common.InfinityPillTone
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.MonospaceTextDialog
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityTypography
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

object StartupIssuesTags {
    const val LINUX_BANNER = "startup_linux_banner"
    const val BANNER = "startup_issues_banner"
    const val SESSION_BANNER = "startup_issues_session_banner"
    const val SHEET = "startup_issues_sheet"
    const val DIAGNOSE = "startup_issues_diagnose"
    const val EXPORT = "startup_issues_export"
    const val RECORDS = "startup_issues_records"
    fun issue(id: String) = "startup_issue_$id"
    fun action(id: String, action: StartupIssueAction) = "startup_issue_${id}_${action.name.lowercase()}"
}

/** 面板里一条问题的显示内容；范围名称只在本机界面使用。 */
data class StartupIssueRow(val issue: StartupIssue, val scopeName: String)

/** 当前会话或其工作区受启动问题影响时只读。 */
fun List<StartupIssue>.affectsSession(sessionId: String?, workspaceRootUuid: String?): Boolean = any { issue ->
    when (issue.scope.kind) {
        StartupScopeKind.SESSION -> sessionId != null && issue.scope.id == sessionId
        StartupScopeKind.WORKSPACE_ROOT -> workspaceRootUuid != null && issue.scope.id == workspaceRootUuid
        else -> false
    }
}

/** 问题标题按启动步骤给出，摘要是脱敏后的技术原因。 */
internal fun StartupStep.titleRes(): StringResource = when (this) {
    StartupStep.DUAL_DATABASE, StartupStep.BACKUP_RESTORE, StartupStep.WRITER_INITIALIZATION -> Res.string.startup_issue_title_data
    StartupStep.WORKSPACE_INVENTORY -> Res.string.startup_issue_title_inventory
    StartupStep.LEGACY_ADOPTION -> Res.string.startup_issue_title_adoption
    StartupStep.WORKSPACE_JOURNAL -> Res.string.startup_issue_title_file_operation
    StartupStep.SESSION_JOURNAL -> Res.string.startup_issue_title_session_delete
    StartupStep.TOMBSTONES -> Res.string.file_cleanup_incomplete
    StartupStep.TOOL_LEDGER -> Res.string.startup_issue_title_tool_ledger
    StartupStep.VECTOR_QUEUE -> Res.string.startup_issue_title_vectors
    StartupStep.BACKGROUND_JOBS -> Res.string.startup_issue_title_background
    StartupStep.HEADLESS_INTERACTIONS -> Res.string.startup_issue_title_confirmations
    StartupStep.SCHEDULED_TASKS -> Res.string.startup_issue_title_schedules
    StartupStep.MODEL_CATALOG -> Res.string.startup_issue_title_catalog
    StartupStep.MEMORY_CLEANUP -> Res.string.startup_issue_title_memory
}

/**
 * 技术原因里去掉开头的异常类名（如 `WorkspaceMutationRecoveryException: `），只留可读的说明；
 * 完整原文保留在诊断记录里。没有可读部分时原样返回。
 */
internal fun startupIssueReason(summary: String): String {
    val match = STARTUP_REASON_PREFIX.find(summary) ?: return summary.trim()
    return summary.substring(match.range.last + 1).trim().ifEmpty { summary.trim() }
}

private val STARTUP_REASON_PREFIX = Regex("""^\s*[A-Za-z_$][\w.$]*(Exception|Error)\s*:\s*""")

/** 会话列表顶部：有启动问题时照常进入应用，只提示受影响的范围。 */
@Composable
fun StartupIssuesBanner(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    StartupNotice(
        title = pluralStringResource(Res.plurals.startup_issues_banner_title, count, count),
        detail = stringResource(Res.string.startup_issues_banner_detail),
        actionLabel = stringResource(Res.string.startup_issues_view),
        icon = Icons.Rounded.WarningAmber,
        onClick = onOpen,
        modifier = modifier.testTag(StartupIssuesTags.BANNER),
    )
}

/** 会话列表顶部：本地 Linux 运行时不可用时提示受影响的 Linux 会话数，不阻止进入应用；不支持本地 Linux 运行时的平台自动隐藏。 */
@Composable
fun LinuxUnavailableBanner(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (!LocalPlatformCapabilities.current.supportsLocalLinuxRuntime) return
    StartupNotice(
        title = stringResource(Res.string.run_mode_startup_banner_title),
        detail = pluralStringResource(Res.plurals.run_mode_startup_banner_detail, count, count),
        actionLabel = stringResource(Res.string.run_mode_startup_action),
        icon = Icons.Rounded.WarningAmber,
        onClick = onOpen,
        modifier = modifier.testTag(StartupIssuesTags.LINUX_BANNER),
    )
}

/** 会话顶栏下方：该会话或其工作区暂停写入。 */
@Composable
fun StartupWritePausedBanner(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    StartupNotice(
        title = stringResource(Res.string.startup_issues_session_paused_title),
        detail = stringResource(Res.string.startup_issues_session_paused_detail),
        actionLabel = stringResource(Res.string.startup_issues_handle),
        icon = Icons.Rounded.Lock,
        onClick = onOpen,
        modifier = modifier.testTag(StartupIssuesTags.SESSION_BANNER),
    )
}

/** 内嵌于列表留白中的提醒雾带：光学左渐隐警示带，整条可点按进入处理。 */
@Composable
internal fun StartupNotice(
    title: String,
    detail: String?,
    actionLabel: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier,
    titleMaxLines: Int = 1,
) {
    val colors = MaterialTheme.colorScheme
    val accent = MaterialTheme.infinityDomainColors.warning
    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier
            .padding(horizontal = InfinitySpacing.ScreenHorizontal, vertical = InfinitySpacing.XSmall)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = InfinityTypography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = InfinityTypography.bodySmall.copy(fontSize = 12.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.padding(start = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfinityOpticalVeilActionCue(
                text = actionLabel,
                accent = accent,
                trailingIcon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            )
        }
    }
}

@Composable
private fun StartupIconBadge(icon: ImageVector, size: Dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(size).background(colors.tertiary.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.tertiary, modifier = Modifier.size(size * 0.56f))
    }
}

private fun StartupScopeKind.icon(): ImageVector = when (this) {
    StartupScopeKind.WORKSPACE_ROOT -> Icons.Rounded.FolderOpen
    StartupScopeKind.SESSION -> Icons.Rounded.ChatBubbleOutline
    StartupScopeKind.SUBSYSTEM -> Icons.Rounded.Memory
    StartupScopeKind.GLOBAL -> Icons.Rounded.Apps
}

/**
 * 启动问题面板：逐条列出问题与可用处置，底部是“让 Agent 诊断”、诊断记录与导出。
 * [busyIssueId] 非空时该条处置进行中，其余按钮照常可用；[messageIssueId] 指向的问题在条目内显示处置结果，
 * 否则 [message] 显示在列表下方。
 */
@Composable
fun StartupIssuesSheetContent(
    rows: List<StartupIssueRow>,
    busyIssueId: String?,
    message: String?,
    canDiagnose: Boolean,
    onAction: (StartupIssue, StartupIssueAction) -> Unit,
    onDiagnose: () -> Unit,
    onViewRecords: () -> Unit,
    onExport: () -> Unit,
    messageIssueId: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            // 水平留白由面板外壳给出。
            .padding(bottom = InfinitySpacing.Small)
            .testTag(StartupIssuesTags.SHEET),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.Large),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.Medium)) {
            StartupIconBadge(Icons.Rounded.WarningAmber, size = 40.dp)
            Text(
                stringResource(Res.string.startup_issues_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Text(stringResource(Res.string.startup_issues_intro), style = InfinityTypography.bodyMedium, color = colors.onSurfaceVariant)
        if (rows.isEmpty()) {
            Text(stringResource(Res.string.startup_issues_none), style = InfinityTypography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(InfinityShapeTokens.Large)
                    .background(colors.surfaceContainerHigh),
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = InfinitySpacing.Large))
                    StartupIssueItem(
                        row = row,
                        busy = busyIssueId == row.issue.id,
                        message = message?.takeIf { messageIssueId == row.issue.id },
                        onAction = onAction,
                    )
                }
            }
        }
        if (message != null && rows.none { it.issue.id == messageIssueId }) {
            Text(message, style = InfinityTypography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (rows.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall)) {
                InfinityButton(
                    text = stringResource(Res.string.startup_issues_diagnose),
                    onClick = onDiagnose,
                    variant = InfinityButtonVariant.Primary,
                    size = InfinityButtonSize.Large,
                    enabled = canDiagnose,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(StartupIssuesTags.DIAGNOSE),
                )
                if (!canDiagnose) {
                    Text(stringResource(Res.string.startup_issues_diagnose_unavailable), style = InfinityTypography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        InfinityPillRow(modifier = Modifier.fillMaxWidth(), reverseWhenStacked = false) {
            InfinityPillButton(
                text = stringResource(Res.string.startup_issues_records),
                onClick = onViewRecords,
                icon = Icons.AutoMirrored.Rounded.Article,
                modifier = Modifier.testTag(StartupIssuesTags.RECORDS),
            )
            InfinityPillButton(
                text = stringResource(Res.string.startup_issues_export),
                onClick = onExport,
                icon = Icons.Rounded.Download,
                modifier = Modifier.testTag(StartupIssuesTags.EXPORT),
            )
        }
    }
}

@Composable
private fun StartupIssueItem(
    row: StartupIssueRow,
    busy: Boolean,
    message: String?,
    onAction: (StartupIssue, StartupIssueAction) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val issue = row.issue
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = InfinitySpacing.Large, end = InfinitySpacing.Small, top = InfinitySpacing.Medium, bottom = InfinitySpacing.XSmall)
            .testTag(StartupIssuesTags.issue(issue.id)),
        verticalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall),
    ) {
        Text(
            stringResource(issue.step.titleRes()),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
            modifier = Modifier.padding(end = InfinitySpacing.Small),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(issue.scope.kind.icon(), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
            Text(row.scopeName, style = InfinityTypography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            startupIssueReason(issue.summary),
            style = InfinityTypography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(end = InfinitySpacing.Small),
        )
        if (message != null) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp, end = InfinitySpacing.Small),
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                Text(message, style = InfinityTypography.bodySmall, color = colors.error)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(InfinitySpacing.XSmall, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) {
                InfinityCircularProgressIndicator(Modifier.padding(end = InfinitySpacing.Medium).size(20.dp), strokeWidth = 2.dp)
            } else {
                if (StartupIssueAction.ABANDON in issue.actions) {
                    InfinityPillButton(
                        text = stringResource(Res.string.startup_issues_abandon_short),
                        onClick = { onAction(issue, StartupIssueAction.ABANDON) },
                        tone = InfinityPillTone.DANGER,
                        compact = true,
                        modifier = Modifier.testTag(StartupIssuesTags.action(issue.id, StartupIssueAction.ABANDON)),
                    )
                }
                if (StartupIssueAction.RETRY in issue.actions) {
                    InfinityPillButton(
                        text = stringResource(Res.string.startup_issues_retry),
                        onClick = { onAction(issue, StartupIssueAction.RETRY) },
                        tone = InfinityPillTone.PRIMARY,
                        icon = Icons.Rounded.Refresh,
                        compact = true,
                        modifier = Modifier.testTag(StartupIssuesTags.action(issue.id, StartupIssueAction.RETRY)),
                    )
                }
            }
        }
    }
}

/**
 * 跨平台有状态的启动问题面板：处置、放弃确认、诊断会话、诊断记录与导出都在这里完成。
 * [diagnosisAgentId] 给出诊断会话使用的助手；问题属于某个会话时优先用该会话的助手。
 */
@Composable
fun StartupIssuesSheet(
    issues: List<StartupIssue>,
    scopeDisplayName: (StartupIssueScope) -> String,
    onResolveIssue: suspend (issueId: String, action: StartupIssueAction, confirmed: Boolean) -> StartupIssueResolution,
    onDismiss: () -> Unit,
    diagnosisAgentId: (List<StartupIssue>) -> String?,
    onCreateDiagnosticSession: suspend (issueIds: List<String>, agentId: String) -> String,
    onOpenSession: (String) -> Unit,
    onExportDiagnostics: suspend (OutputStream) -> Unit = { output ->
        AppDiagnostics.export(output, issues.joinToString("\n") { it.id })
    },
    onExportWithPlatformPicker: (suspend () -> Boolean?)? = null,
) {
    val uiActions = LocalPlatformUiActions.current
    val scope = rememberCoroutineScope()
    var busyIssueId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIssueId by remember { mutableStateOf<String?>(null) }
    var confirmAbandon by remember { mutableStateOf<StartupIssue?>(null) }
    var records by remember { mutableStateOf<String?>(null) }
    val resolvedText = stringResource(Res.string.startup_issues_resolved)
    val failedText = stringResource(Res.string.startup_issues_failed)
    val exportedText = stringResource(Res.string.startup_issues_exported)
    val exportFailedText = stringResource(Res.string.startup_issues_export_failed)
    val noRecordsText = stringResource(Res.string.startup_issues_no_records)

    fun resolve(issue: StartupIssue, action: StartupIssueAction, confirmed: Boolean) {
        busyIssueId = issue.id
        scope.launch {
            val result = try {
                onResolveIssue(issue.id, action, confirmed)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                StartupIssueResolution.Failed(failedText)
            }
            busyIssueId = null
            messageIssueId = issue.id
            when (result) {
                StartupIssueResolution.ConfirmationRequired -> confirmAbandon = issue
                StartupIssueResolution.Resolved, StartupIssueResolution.NotFound -> message = resolvedText
                StartupIssueResolution.UnsupportedAction -> message = failedText
                // 条目里的原因已随处置结果更新，这里只给结论，不重复原因。
                is StartupIssueResolution.Failed -> message = failedText
            }
        }
    }

    fun exportDiagnostics() {
        scope.launch {
            val outcome = try {
                if (onExportWithPlatformPicker != null) {
                    onExportWithPlatformPicker()
                } else {
                    val destination = withContext(Dispatchers.IO) {
                        uiActions.saveFile(suggestedName = "infinity-diagnostics.txt", mimeType = "text/plain")
                    } ?: return@launch
                    withContext(Dispatchers.IO) {
                        File(destination).outputStream().use { onExportDiagnostics(it) }
                    }
                    true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (outcome == null) return@launch
            messageIssueId = null
            message = if (outcome) exportedText else exportFailedText
        }
    }

    InfinityBottomSheet(show = true, onDismiss = onDismiss, height = InfinitySheetHeight.Content) {
        val agentId = diagnosisAgentId(issues)
        StartupIssuesSheetContent(
            rows = issues.map { StartupIssueRow(it, scopeDisplayName(it.scope)) },
            busyIssueId = busyIssueId,
            message = message,
            messageIssueId = messageIssueId,
            canDiagnose = agentId != null,
            onAction = { issue, action ->
                if (action == StartupIssueAction.ABANDON) confirmAbandon = issue else resolve(issue, action, confirmed = false)
            },
            onDiagnose = {
                val id = agentId ?: return@StartupIssuesSheetContent
                scope.launch {
                    try {
                        val sessionId = onCreateDiagnosticSession(issues.map { it.id }, id)
                        onDismiss()
                        onOpenSession(sessionId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        messageIssueId = null
                        message = failedText
                    }
                }
            },
            onViewRecords = { scope.launch { records = AppDiagnostics.recent().ifBlank { noRecordsText } } },
            onExport = ::exportDiagnostics,
        )
    }
    confirmAbandon?.let { issue ->
        InfinityConfirmDialog(
            onDismissRequest = { confirmAbandon = null },
            title = stringResource(Res.string.startup_issues_abandon_title),
            message = stringResource(Res.string.startup_issues_abandon_message),
            confirmText = stringResource(Res.string.startup_issues_abandon),
            onConfirm = { confirmAbandon = null; resolve(issue, StartupIssueAction.ABANDON, confirmed = true) },
            onCancel = { confirmAbandon = null },
            isDestructive = true,
        )
    }
    records?.let { text -> DiagnosticRecordsDialog(text, onDismiss = { records = null }) }
}

/** 脱敏诊断记录全文，可选择复制。 */
@Composable
fun DiagnosticRecordsDialog(text: String, onDismiss: () -> Unit) = MonospaceTextDialog(
    title = stringResource(Res.string.startup_issues_records),
    message = stringResource(Res.string.startup_issues_records_note),
    text = text,
    onDismiss = onDismiss,
)
