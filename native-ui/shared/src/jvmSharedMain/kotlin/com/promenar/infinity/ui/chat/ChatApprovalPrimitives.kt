package com.promenar.infinity.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.branch.SessionMessageStore
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.domain.agentconfig.AgentConfigTools
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.agent_config_title_generic
import com.promenar.infinity.resources.chat_approval_title_delete_file
import com.promenar.infinity.resources.chat_approval_title_js
import com.promenar.infinity.resources.chat_approval_title_knowledge_access
import com.promenar.infinity.resources.chat_approval_title_mcp
import com.promenar.infinity.resources.chat_approval_title_python
import com.promenar.infinity.resources.chat_approval_title_required
import com.promenar.infinity.resources.chat_approval_title_ssh_host_delete
import com.promenar.infinity.resources.chat_approval_title_ssh_host_save
import com.promenar.infinity.resources.chat_approval_title_ssh_install_key
import com.promenar.infinity.resources.production_lock_approval_title
import com.promenar.infinity.resources.remote_mount_approval_title_archive
import com.promenar.infinity.resources.remote_mount_approval_title_delete
import com.promenar.infinity.resources.remote_mount_approval_title_download
import com.promenar.infinity.resources.remote_mount_approval_title_mkdir
import com.promenar.infinity.resources.remote_mount_approval_title_rename
import com.promenar.infinity.resources.theater_tool_admin
import com.promenar.infinity.resources.theater_tool_character
import com.promenar.infinity.resources.theater_tool_lorebook
import com.promenar.infinity.resources.theater_tool_media
import com.promenar.infinity.resources.theater_tool_persona
import com.promenar.infinity.resources.theater_tool_query
import com.promenar.infinity.resources.theater_tool_room
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.forReading
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.keepCjkTailTogether
import org.jetbrains.compose.resources.stringResource

/** 琥珀色小标签：风险类别、“等你批准”等需要留意但不是错误的状态。 */
@Composable
internal fun ApprovalTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.infinityDomainColors.onWarningContainer,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(MaterialTheme.infinityDomainColors.warningContainer, InfinityShapeTokens.Chip)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** 卡片标题：待批准时写成“需要批准：动作”；仅 MCP 泛化标题保留原始工具 ID。 */
@Composable
internal fun ApprovalCallTitle(
    name: String,
    pending: Boolean,
    titleOverride: String? = null,
    trailingBadge: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val title = titleOverride ?: resolveApprovalToolTitle(name)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (pending) stringResource(Res.string.chat_approval_title_required, title) else title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = if (trailingBadge != null) Modifier.weight(1f) else Modifier,
            )
            if (trailingBadge != null) {
                Spacer(Modifier.width(8.dp))
                trailingBadge()
            }
        }
        if (titleOverride == null && name.startsWith("mcp__")) {
            SelectionContainer {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InfinityMonospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 风险事实只占一行图标加文字，不使用整块红底。 */
@Composable
internal fun ApprovalRiskLine(text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 2.dp).size(14.dp),
        )
        Text(
            text.keepCjkTailTogether(),
            style = MaterialTheme.typography.bodySmall.forReading(),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** 只在会话记录中显示的会话消息条目与暂停标记。 */
internal val Message.isSessionTimelineRecord: Boolean
    get() = SessionMessageStore.isTimelineRecord(name)

@Composable
internal fun knownApprovalToolTitleOrNull(name: String): String? = when {
    name == "python_sandbox" || name == "python_exec" -> stringResource(Res.string.chat_approval_title_python)
    name == "exec_js" -> stringResource(Res.string.chat_approval_title_js)
    name == "ssh_host_save" -> stringResource(Res.string.chat_approval_title_ssh_host_save)
    name == "ssh_host_delete" -> stringResource(Res.string.chat_approval_title_ssh_host_delete)
    name == "ssh_host_install_key" -> stringResource(Res.string.chat_approval_title_ssh_install_key)
    name == "delete_file" -> stringResource(Res.string.chat_approval_title_delete_file)
    name.startsWith("mcp__") -> stringResource(Res.string.chat_approval_title_mcp)
    name == "request_knowledge_access" -> stringResource(Res.string.chat_approval_title_knowledge_access)
    name == AgentConfigTools.WRITE -> stringResource(Res.string.agent_config_title_generic)
    name == "production_update" -> stringResource(Res.string.production_lock_approval_title)
    name == "remote_mount_archive" -> stringResource(Res.string.remote_mount_approval_title_archive)
    name == "remote_mount_download" -> stringResource(Res.string.remote_mount_approval_title_download)
    name == "remote_mount_mkdir" -> stringResource(Res.string.remote_mount_approval_title_mkdir)
    name == "remote_mount_rename" -> stringResource(Res.string.remote_mount_approval_title_rename)
    name == "remote_mount_delete" -> stringResource(Res.string.remote_mount_approval_title_delete)
    name == "theater_query" -> stringResource(Res.string.theater_tool_query)
    name == "theater_character" -> stringResource(Res.string.theater_tool_character)
    name == "theater_persona" -> stringResource(Res.string.theater_tool_persona)
    name == "theater_lorebook" -> stringResource(Res.string.theater_tool_lorebook)
    name == "theater_room" -> stringResource(Res.string.theater_tool_room)
    name == "theater_media" -> stringResource(Res.string.theater_tool_media)
    name == "theater_admin" -> stringResource(Res.string.theater_tool_admin)
    else -> null
}

@Composable
internal expect fun resolveApprovalToolTitle(name: String): String
