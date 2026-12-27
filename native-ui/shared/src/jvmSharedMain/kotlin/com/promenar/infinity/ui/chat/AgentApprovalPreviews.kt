package com.promenar.infinity.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.domain.jobs.BackgroundJobExitAction
import com.promenar.infinity.domain.jobs.SftpTransferDirection
import com.promenar.infinity.domain.schedule.ScheduleCalculation
import com.promenar.infinity.domain.schedule.ScheduleTrigger
import com.promenar.infinity.domain.schedule.previewScheduleTriggers
import com.promenar.infinity.domain.tool.RemoteMountOperation
import com.promenar.infinity.domain.tool.ToolExecutionTargets
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_jobs_limit_label
import com.promenar.infinity.resources.agent_jobs_limit_title
import com.promenar.infinity.resources.agent_schedules_every_days
import com.promenar.infinity.resources.agent_schedules_every_hours
import com.promenar.infinity.resources.agent_schedules_every_minutes
import com.promenar.infinity.resources.agent_schedules_exact
import com.promenar.infinity.resources.agent_schedules_limit_body
import com.promenar.infinity.resources.agent_schedules_limit_label
import com.promenar.infinity.resources.agent_schedules_limit_title
import com.promenar.infinity.resources.agent_schedules_tomorrow
import com.promenar.infinity.resources.agent_schedules_trigger_cron
import com.promenar.infinity.resources.agent_schedules_trigger_once
import com.promenar.infinity.resources.chat_approval_background_max_hours
import com.promenar.infinity.resources.chat_approval_background_max_minutes
import com.promenar.infinity.resources.chat_approval_background_on_exit_notify
import com.promenar.infinity.resources.chat_approval_background_on_exit_wake
import com.promenar.infinity.resources.chat_approval_background_run
import com.promenar.infinity.resources.remote_mount_approval_chip_no_overwrite
import com.promenar.infinity.resources.remote_mount_approval_chip_oneshot
import com.promenar.infinity.resources.remote_mount_approval_chip_overwrite
import com.promenar.infinity.resources.remote_mount_approval_chip_server_sha
import com.promenar.infinity.resources.remote_mount_approval_expected_sha
import com.promenar.infinity.resources.remote_mount_approval_file_size
import com.promenar.infinity.resources.remote_mount_approval_host
import com.promenar.infinity.resources.remote_mount_approval_local_source
import com.promenar.infinity.resources.remote_mount_approval_local_target
import com.promenar.infinity.resources.remote_mount_approval_remote_source
import com.promenar.infinity.resources.remote_mount_approval_remote_target
import com.promenar.infinity.resources.schedule_approval_exact_denied_body
import com.promenar.infinity.resources.schedule_approval_exact_denied_title
import com.promenar.infinity.resources.schedule_approval_in_days
import com.promenar.infinity.resources.schedule_approval_in_hours
import com.promenar.infinity.resources.schedule_approval_in_minutes
import com.promenar.infinity.resources.schedule_approval_invalid
import com.promenar.infinity.resources.schedule_approval_max_runs
import com.promenar.infinity.resources.schedule_approval_upcoming
import com.promenar.infinity.resources.sftp_remote_prop_host_value
import com.promenar.infinity.resources.sftp_transfer_download
import com.promenar.infinity.resources.sftp_transfer_from
import com.promenar.infinity.resources.sftp_transfer_remote
import com.promenar.infinity.resources.sftp_transfer_scope_linux
import com.promenar.infinity.resources.sftp_transfer_scope_workspace
import com.promenar.infinity.resources.sftp_transfer_to
import com.promenar.infinity.resources.sftp_transfer_upload
import com.promenar.infinity.ui.chat.components.FireDay
import com.promenar.infinity.ui.chat.components.IntervalUnit
import com.promenar.infinity.ui.chat.components.fireDay
import com.promenar.infinity.ui.chat.components.intervalUnit
import com.promenar.infinity.ui.common.ChannelLimitChip
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityTagScrollRow
import com.promenar.infinity.ui.files.formatFileSize
import com.promenar.infinity.ui.production.ProductionStatusChip
import com.promenar.infinity.ui.production.ProductionTone
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.breakableIdentifier
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 审批卡中 schedule_create 的结构化预览；与工具执行共用参数解析和渠道能力判断。 */
data class ScheduleApprovalPreview(
    val name: String,
    val prompt: String,
    val trigger: ScheduleTrigger,
    /** once 以 in_minutes 倒计时创建时的分钟数；审批卡按倒计时而非换算后的钟点描述触发方式。 */
    val countdownMinutes: Int? = null,
    val upcoming: List<Long>,
    /** 计算预览的时刻；“今天/明天”按它判断。 */
    val nowMillis: Long,
    val maxRuns: Int?,
    val exactRequested: Boolean,
    val exactEffective: Boolean,
    val exactAlarmAvailable: Boolean,
    /** 参数能解析但未通过校验：批准后工具会返回错误。 */
    val invalid: Boolean,
)

internal fun scheduleApprovalPreview(
    args: JsonObject,
    nowMillis: Long,
    zoneId: String,
    exactAlarmAvailable: Boolean,
    canScheduleExact: Boolean,
): ScheduleApprovalPreview? {
    val parsed = runCatching { ScheduleCalculation.parse(args, zoneId, nowMillis) }.getOrNull() ?: return null
    val upcoming = try {
        previewScheduleTriggers(args, nowMillis, zoneId, exactAlarmAvailable, canScheduleExact)
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
    return ScheduleApprovalPreview(
        name = parsed.name,
        prompt = parsed.prompt,
        trigger = parsed.trigger,
        countdownMinutes = (args["trigger"] as? JsonObject)?.get("in_minutes")
            ?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull }
            ?.takeIf { parsed.trigger is ScheduleTrigger.Once },
        upcoming = upcoming.orEmpty(),
        nowMillis = nowMillis,
        maxRuns = parsed.maxRuns,
        exactRequested = parsed.exactRequested,
        exactEffective = parsed.exactRequested && exactAlarmAvailable && canScheduleExact,
        exactAlarmAvailable = exactAlarmAvailable,
        invalid = upcoming == null,
    )
}

/** 命令类工具以 background:true 启动后台任务时的审批提示。 */
data class BackgroundRunPreview(
    val maxRuntimeMinutes: Int,
    val onExit: BackgroundJobExitAction,
    val keepAliveAvailable: Boolean,
)

/** sftp_upload / sftp_download 的审批摘要：方向、本地范围与路径、远端路径与是否允许覆盖；主机由执行目标给出。 */
data class SftpTransferApprovalPreview(
    val direction: SftpTransferDirection,
    val localScope: String,
    val localPath: String,
    val remotePath: String,
    val overwrite: Boolean,
)

internal fun sftpTransferDirection(toolName: String?): SftpTransferDirection? = when (toolName) {
    "sftp_upload" -> SftpTransferDirection.UPLOAD
    "sftp_download" -> SftpTransferDirection.DOWNLOAD
    else -> null
}

/** 传输授权目标中的主机别名：先取元数据 host，再取 `remote_path` / `ssh_host` 元组的第二项；取不到时为 null。仅用于显示。 */
internal fun sftpTransferHost(executionTarget: String?): String? = runCatching {
    val parts = Json.parseToJsonElement(executionTarget ?: return null) as? JsonArray ?: return null
    val metadataHost = ((parts.lastOrNull() as? JsonObject)?.get("host") as? JsonPrimitive)?.takeIf { it.isString }?.content
    val tupleHost = (parts.getOrNull(1) as? JsonPrimitive)?.takeIf {
        it.isString && (parts.firstOrNull() as? JsonPrimitive)?.content in setOf("remote_path", "ssh_host")
    }?.content
    metadataHost ?: tupleHost
}.getOrNull()?.takeIf(String::isNotBlank)?.let { ToolExecutionTargets.display(it, maxChars = 64) }

internal fun sftpTransferApprovalPreview(toolName: String, args: JsonObject): SftpTransferApprovalPreview? {
    val direction = sftpTransferDirection(toolName) ?: return null
    fun text(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
    val local = text("local_path") ?: return null
    val remote = text("remote_path") ?: return null
    val scope = text("local_scope")?.takeIf { it == "workspace" || it == "linux" } ?: "workspace"
    val overwrite = (args["overwrite"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true
    return SftpTransferApprovalPreview(direction, scope, local, remote, overwrite)
}

/** 传输审批块：先写源后写目标，路径用等宽小块完整显示，允许覆盖时另起一行提示。 */
@Composable
internal fun SftpTransferApprovalBlock(preview: SftpTransferApprovalPreview) {
    val upload = preview.direction == SftpTransferDirection.UPLOAD
    val localLabel = stringResource(
        if (preview.localScope == "linux") Res.string.sftp_transfer_scope_linux else Res.string.sftp_transfer_scope_workspace,
    )
    val remoteLabel = stringResource(Res.string.sftp_transfer_remote)
    Column(Modifier.testTag(UiTags.CHAT_APPROVAL_SFTP_TRANSFER), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                if (upload) Icons.Rounded.CloudUpload else Icons.Rounded.CloudDownload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                stringResource(if (upload) Res.string.sftp_transfer_upload else Res.string.sftp_transfer_download),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        val (fromLabel, fromPath, toLabel, toPath) = if (upload) {
            listOf(localLabel, preview.localPath, remoteLabel, preview.remotePath)
        } else {
            listOf(remoteLabel, preview.remotePath, localLabel, preview.localPath)
        }
        SftpPathLine(stringResource(Res.string.sftp_transfer_from, fromLabel), fromPath)
        SftpPathLine(stringResource(Res.string.sftp_transfer_to, toLabel), toPath)
    }
}

@Composable
private fun SftpPathLine(label: String, path: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, InfinityShapeTokens.Chip)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** `remote_mount_*` 内联审批动作类型（UI 公开模型，与域层 `RemoteMountOperation` 映射）。 */
enum class RemoteMountApprovalAction {
    ARCHIVE,
    DOWNLOAD,
    MKDIR,
    RENAME,
    DELETE,
}

/** `remote_mount_*` 工具的内联审批摘要（归档上传、按需下载、建目录、重命名、删除）。 */
data class RemoteMountApprovalPreview(
    val action: RemoteMountApprovalAction,
    val hostAlias: String?,
    val mountPath: String,
    val workspacePath: String? = null,
    val targetMountPath: String? = null,
    val bytesTotal: Long? = null,
    val expectedSha256: String? = null,
    val overwrite: Boolean = false,
)

internal fun remoteMountApprovalPreview(
    toolName: String,
    args: JsonObject,
    executionTarget: String? = null,
): RemoteMountApprovalPreview? {
    val action = when (RemoteMountOperation.fromTool(toolName)) {
        RemoteMountOperation.ARCHIVE -> RemoteMountApprovalAction.ARCHIVE
        RemoteMountOperation.DOWNLOAD -> RemoteMountApprovalAction.DOWNLOAD
        RemoteMountOperation.MKDIR -> RemoteMountApprovalAction.MKDIR
        RemoteMountOperation.RENAME -> RemoteMountApprovalAction.RENAME
        RemoteMountOperation.DELETE -> RemoteMountApprovalAction.DELETE
        RemoteMountOperation.STATUS, null -> return null
    }
    fun argText(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
    val meta = runCatching {
        val parts = Json.parseToJsonElement(executionTarget ?: return@runCatching null) as? JsonArray
        parts?.lastOrNull() as? JsonObject
    }.getOrNull()
    fun metaText(key: String) = (meta?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)
    val mountPath = argText("mount_path") ?: metaText("mountPath") ?: return null
    val host = metaText("host") ?: sftpTransferHost(executionTarget)
    val workspacePath = argText("workspace_path") ?: metaText("localPath")
    val targetMountPath = argText("target_mount_path") ?: metaText("targetMountPath")
    val expectedSha = argText("expected_source_sha256") ?: argText("expected_sha256") ?: metaText("expectedSha256")
    val bytesTotal = (meta?.get("bytes_total") as? JsonPrimitive)?.longOrNull
    val overwrite = (args["overwrite"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull == true
    return RemoteMountApprovalPreview(
        action = action,
        hostAlias = host,
        mountPath = mountPath,
        workspacePath = workspacePath,
        targetMountPath = targetMountPath,
        bytesTotal = bytesTotal,
        expectedSha256 = expectedSha,
        overwrite = overwrite,
    )
}

@Composable
internal fun RemoteMountApprovalBlock(preview: RemoteMountApprovalPreview) {
    val scheme = MaterialTheme.colorScheme
    val dark = MaterialTheme.infinityDomainColors.isDark
    Column(
        modifier = Modifier.fillMaxWidth().testTag("chat_approval_remote_mount"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = InfinityShapeTokens.Field,
            color = if (dark) LocalDeckSurfaces.current.dialogChip else scheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val host = preview.hostAlias
                if (host != null) {
                    RemoteMountApprovalRow(
                        label = stringResource(Res.string.remote_mount_approval_host),
                        value = stringResource(Res.string.sftp_remote_prop_host_value, host),
                    )
                }
                val workspacePath = preview.workspacePath
                val targetMountPath = preview.targetMountPath
                when (preview.action) {
                    RemoteMountApprovalAction.ARCHIVE -> {
                        if (workspacePath != null) {
                            RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_local_source), workspacePath, monospace = true)
                        }
                        RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_target), preview.mountPath, monospace = true)
                    }
                    RemoteMountApprovalAction.DOWNLOAD -> {
                        RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_source), preview.mountPath, monospace = true)
                        if (workspacePath != null) {
                            RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_local_target), workspacePath, monospace = true)
                        }
                    }
                    RemoteMountApprovalAction.MKDIR -> {
                        RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_target), preview.mountPath, monospace = true)
                    }
                    RemoteMountApprovalAction.RENAME -> {
                        RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_source), preview.mountPath, monospace = true)
                        if (targetMountPath != null) {
                            RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_target), targetMountPath, monospace = true)
                        }
                    }
                    RemoteMountApprovalAction.DELETE -> {
                        RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_remote_target), preview.mountPath, monospace = true)
                    }
                }
                val bytes = preview.bytesTotal?.takeIf { it >= 0L }
                if (bytes != null) {
                    RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_file_size), formatFileSize(bytes))
                }
                val sha = preview.expectedSha256
                if (sha != null) {
                    RemoteMountApprovalRow(stringResource(Res.string.remote_mount_approval_expected_sha), shortSha256Preview(sha), monospace = true)
                }
            }
        }
        InfinityTagScrollRow(spacing = 8.dp) {
            if (preview.action == RemoteMountApprovalAction.ARCHIVE) {
                ProductionStatusChip(stringResource(Res.string.remote_mount_approval_chip_no_overwrite), ProductionTone.SUCCESS)
                ProductionStatusChip(stringResource(Res.string.remote_mount_approval_chip_server_sha), ProductionTone.INFO)
            } else if (preview.action == RemoteMountApprovalAction.DOWNLOAD) {
                ProductionStatusChip(
                    text = stringResource(
                        if (preview.overwrite) Res.string.remote_mount_approval_chip_overwrite else Res.string.remote_mount_approval_chip_no_overwrite,
                    ),
                    tone = if (preview.overwrite) ProductionTone.WARNING else ProductionTone.SUCCESS,
                )
            } else {
                ProductionStatusChip(stringResource(Res.string.remote_mount_approval_chip_oneshot), ProductionTone.INFO)
                if (preview.expectedSha256 != null) {
                    ProductionStatusChip(stringResource(Res.string.remote_mount_approval_chip_server_sha), ProductionTone.SUCCESS)
                }
            }
        }
    }
}

@Composable
private fun RemoteMountApprovalRow(label: String, value: String, monospace: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp),
        )
        Text(
            text = if (monospace) value.breakableIdentifier() else value,
            style = if (monospace) MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace) else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

internal fun backgroundRunPreview(args: JsonObject, keepAliveAvailable: Boolean): BackgroundRunPreview? {
    if ((args["background"] as? JsonPrimitive)?.booleanOrNull != true) return null
    val minutes = (args["max_runtime_minutes"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
        ?.coerceIn(1, 1_440) ?: 120
    val onExit = (args["on_exit"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?.let { wire -> BackgroundJobExitAction.entries.firstOrNull { it.wireName == wire } }
        ?: BackgroundJobExitAction.NOTIFY
    return BackgroundRunPreview(minutes, onExit, keepAliveAvailable)
}

@Composable
internal fun ScheduleApprovalBlock(preview: ScheduleApprovalPreview) {
    Column(Modifier.testTag(UiTags.CHAT_APPROVAL_SCHEDULE), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(
                text = preview.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            when {
                preview.exactEffective -> ApprovalTag(stringResource(Res.string.agent_schedules_exact))
                preview.exactRequested && !preview.exactAlarmAvailable -> ChannelLimitChip(
                    label = stringResource(Res.string.agent_schedules_limit_label),
                    title = stringResource(Res.string.agent_schedules_limit_title),
                    body = stringResource(Res.string.agent_schedules_limit_body),
                    icon = Icons.Rounded.Schedule,
                )
                preview.exactRequested -> ChannelLimitChip(
                    label = stringResource(Res.string.agent_schedules_limit_label),
                    title = stringResource(Res.string.schedule_approval_exact_denied_title),
                    body = stringResource(Res.string.schedule_approval_exact_denied_body),
                    icon = Icons.Rounded.Schedule,
                )
            }
        }
        val countdown = preview.countdownMinutes
        val triggerSegment = if (countdown != null) countdownText(countdown) else approvalTriggerText(preview.trigger)
        val maxRuns = preview.maxRuns
        val maxRunsSegment = if (maxRuns != null) {
            pluralStringResource(Res.plurals.schedule_approval_max_runs, maxRuns, maxRuns)
        } else {
            null
        }
        InfinityMetaLine(
            segments = listOfNotNull(triggerSegment, maxRunsSegment),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // 提示是自然语言，按正文排版而非代码块。
        Text(
            text = preview.prompt,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, InfinityShapeTokens.Medium)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
        if (preview.upcoming.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.schedule_approval_upcoming),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfinityTagScrollRow(spacing = 6.dp) {
                    preview.upcoming.forEach { ApprovalTag(approvalFireTimeLabel(it, preview.nowMillis)) }
                }
            }
        }
        if (preview.invalid) ApprovalRiskLine(stringResource(Res.string.schedule_approval_invalid))
    }
}

@Composable
private fun countdownText(minutes: Int): String = when (val unit = intervalUnit(minutes)) {
    is IntervalUnit.Minutes -> pluralStringResource(Res.plurals.schedule_approval_in_minutes, unit.value, unit.value)
    is IntervalUnit.Hours -> pluralStringResource(Res.plurals.schedule_approval_in_hours, unit.value, unit.value)
    is IntervalUnit.Days -> pluralStringResource(Res.plurals.schedule_approval_in_days, unit.value, unit.value)
}

@Composable
private fun approvalTriggerText(trigger: ScheduleTrigger): String = when (trigger) {
    is ScheduleTrigger.Once -> {
        val at = runCatching { LocalDateTime.parse(trigger.localDateTime) }.getOrNull()
        stringResource(
            Res.string.agent_schedules_trigger_once,
            at?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)) ?: trigger.localDateTime,
        )
    }
    is ScheduleTrigger.Interval -> when (val unit = intervalUnit(trigger.everyMinutes)) {
        is IntervalUnit.Minutes -> pluralStringResource(Res.plurals.agent_schedules_every_minutes, unit.value, unit.value)
        is IntervalUnit.Hours -> pluralStringResource(Res.plurals.agent_schedules_every_hours, unit.value, unit.value)
        is IntervalUnit.Days -> pluralStringResource(Res.plurals.agent_schedules_every_days, unit.value, unit.value)
    }
    is ScheduleTrigger.Cron -> stringResource(Res.string.agent_schedules_trigger_cron, trigger.expression)
}

@Composable
private fun approvalFireTimeLabel(fireAtMillis: Long, nowMillis: Long): String {
    val zoned = Instant.ofEpochMilli(fireAtMillis).atZone(ZoneId.systemDefault())
    val time = zoned.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    return when (fireDay(fireAtMillis, nowMillis)) {
        FireDay.TODAY -> time
        FireDay.TOMORROW -> stringResource(Res.string.agent_schedules_tomorrow, time)
        FireDay.LATER -> zoned.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }
}

private fun shortSha256Preview(sha: String): String =
    if (sha.length <= 16) sha else "${sha.take(8)}…${sha.takeLast(4)}"

/** 命令正文下方的一行：后台运行、最长时长与结束后的动作；Play 版附带渠道限制说明。 */
@Composable
internal fun BackgroundRunLine(preview: BackgroundRunPreview) {
    Row(
        modifier = Modifier.testTag(UiTags.CHAT_APPROVAL_BACKGROUND),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.WorkHistory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        val minutes = preview.maxRuntimeMinutes
        val limit = if (minutes % 60 == 0) {
            pluralStringResource(Res.plurals.chat_approval_background_max_hours, minutes / 60, minutes / 60)
        } else {
            pluralStringResource(Res.plurals.chat_approval_background_max_minutes, minutes, minutes)
        }
        val exit = when (preview.onExit) {
            BackgroundJobExitAction.WAKE -> stringResource(Res.string.chat_approval_background_on_exit_wake)
            BackgroundJobExitAction.NOTIFY -> stringResource(Res.string.chat_approval_background_on_exit_notify)
            BackgroundJobExitAction.NONE -> null
        }
        InfinityMetaLine(
            segments = listOfNotNull(stringResource(Res.string.chat_approval_background_run), limit, exit),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!preview.keepAliveAvailable) {
            ChannelLimitChip(
                label = stringResource(Res.string.agent_jobs_limit_label),
                title = stringResource(Res.string.agent_jobs_limit_title),
                body = null,
                icon = Icons.Rounded.Visibility,
            )
        }
    }
}

@Composable
private fun ApprovalTag(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
