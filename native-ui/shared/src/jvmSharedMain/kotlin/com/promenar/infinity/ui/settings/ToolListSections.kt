package com.promenar.infinity.ui.settings

import com.promenar.infinity.ui.common.LocalSettingsObjectId
import com.promenar.infinity.ui.common.settingsObjectMark
import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.common_cd_config
import com.promenar.infinity.resources.common_cd_delete
import com.promenar.infinity.resources.common_cd_sync
import com.promenar.infinity.resources.desktop_mcp_chrome_hint_prefix
import com.promenar.infinity.resources.desktop_mcp_copy_url
import com.promenar.infinity.resources.desktop_mcp_preset_badge
import com.promenar.infinity.resources.desktop_mcp_stdio_badge
import com.promenar.infinity.resources.desktop_mcp_url_copied
import com.promenar.infinity.resources.settings_batch1_mcp_connected
import com.promenar.infinity.resources.settings_batch1_mcp_disconnected
import com.promenar.infinity.resources.settings_ia_knowledge_search_desc
import com.promenar.infinity.resources.settings_ia_knowledge_search_title
import com.promenar.infinity.resources.skills_add_mcp
import com.promenar.infinity.resources.skills_mcp_empty
import com.promenar.infinity.resources.skills_mcp_enabled
import com.promenar.infinity.resources.skills_mcp_legacy_unsupported
import com.promenar.infinity.resources.skills_mcp_sync_error
import com.promenar.infinity.resources.tools_section_mcp_servers
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityIconButtonVariant
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySwitch
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ProvideUniformRowHeight
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinitySpacing
import org.jetbrains.compose.resources.stringResource

/**
 * 内置工具按可见类别连续编号，说明写在工具行内。
 * 知识检索没有全局开关，是否提供由智能体的检索方式决定，在文件分组末尾以说明行列出（T1）。
 */
@Composable
internal fun BuiltinToolsSections(
    tools: List<BuiltinToolEntry>,
    onToggle: (String) -> Unit,
    onConfigureSearch: () -> Unit,
) {
    val grouped = tools.groupedByToolCategory().toMap()
    val categories = BuiltinToolCategory.entries.filter { it in grouped || it == BuiltinToolCategory.FILES }
    Column {
        categories.forEachIndexed { index, category ->
            InfinitySettingsSection(title = stringResource(category.titleResource), ordinal = index + 1) {
                // 统一 64dp 等高，确保无说明工具行与带说明工具行、知识检索信息行严格齐平。
                ProvideUniformRowHeight(twoLine = true) {
                    grouped[category].orEmpty().forEach { tool ->
                        BuiltinToolRow(
                            tool = tool,
                            onToggle = { onToggle(tool.id) },
                            onConfig = if (tool.id == "web_search") onConfigureSearch else null,
                        )
                    }
                    if (category == BuiltinToolCategory.FILES) KnowledgeSearchInfoRow()
                }
            }
        }
    }
}

@Composable
private fun KnowledgeSearchInfoRow() {
    InfinitySettingsRowLayout(
        icon = Icons.AutoMirrored.Rounded.LibraryBooks,
        title = stringResource(Res.string.settings_ia_knowledge_search_title),
        subtitle = stringResource(Res.string.settings_ia_knowledge_search_desc),
        subtitleMaxLines = 1,
        modifier = Modifier.testTag("builtin_tool:knowledge_search"),
    )
}

@Composable
private fun BuiltinToolRow(
    tool: BuiltinToolEntry,
    onToggle: () -> Unit,
    onConfig: (() -> Unit)?,
) {
    // 开关先在本地翻转，避免偏好写回前的闪烁。
    var enabled by remember(tool.id, tool.enabled) { mutableStateOf(tool.enabled) }
    InfinitySettingsItem(
        icon = builtinToolIcon(tool.id),
        title = tool.name,
        subtitle = tool.description.ifBlank { null },
        subtitleMaxLines = 1,
        onClick = { enabled = !enabled; onToggle() },
        modifier = Modifier.testTag("builtin_tool:${tool.id}"),
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onConfig != null) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(Res.string.common_cd_config),
                        onClick = onConfig,
                        variant = InfinityIconButtonVariant.Ghost,
                    )
                }
                InfinitySwitch(checked = enabled, onCheckedChange = { enabled = it; onToggle() })
            }
        },
    )
}

/** MCP 服务器列表：地址与连接状态写在行内，添加入口是分组末行。 */
@Composable
internal fun McpServersSection(
    servers: List<McpServerEntry>,
    expandedServerId: String?,
    onToggleExpand: (String) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onSync: (String) -> Unit,
    onAdd: () -> Unit,
) {
    InfinitySettingsSection(title = stringResource(Res.string.tools_section_mcp_servers), ordinal = 1) {
        if (servers.isEmpty()) {
            SkillsEmptyState(icon = Icons.Rounded.Hub, message = stringResource(Res.string.skills_mcp_empty))
        }
        servers.forEach { server ->
            McpServerRow(
                server = server,
                isExpanded = expandedServerId == server.id,
                onToggleExpand = { onToggleExpand(server.id) },
                onToggleEnabled = { onToggleEnabled(server.id, it) },
                onDelete = { onDelete(server.id) },
                onSync = { onSync(server.id) },
            )
        }
        InfinitySettingsItem(
            icon = Icons.Rounded.Add,
            title = stringResource(Res.string.skills_add_mcp),
            titleColor = MaterialTheme.colorScheme.primary,
            onClick = onAdd,
            modifier = Modifier.testTag("mcp_add_server"),
        )
    }
}

@Composable
internal fun McpServerRow(
    server: McpServerEntry,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onSync: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    val enabledLabel = stringResource(Res.string.skills_mcp_enabled)
    val syncError = server.syncError
    val isStdio = server.type.equals("stdio", ignoreCase = true)
    val status = when {
        !server.isSupported -> stringResource(Res.string.skills_mcp_legacy_unsupported)
        syncError != null -> stringResource(Res.string.skills_mcp_sync_error, syncError)
        server.isConnected -> stringResource(Res.string.settings_batch1_mcp_connected)
        else -> stringResource(Res.string.settings_batch1_mcp_disconnected)
    }
    val secondarySegment = server.subtitleHint ?: server.url
    val subtitleParts = buildList {
        add(status)
        if (server.isPreset) add(stringResource(Res.string.desktop_mcp_preset_badge))
        if (isStdio) add(stringResource(Res.string.desktop_mcp_stdio_badge))
        add(secondarySegment)
    }
    val copiedToast = stringResource(Res.string.desktop_mcp_url_copied)

    val compact = LocalSettingsObjectId.current != null
    Column(Modifier.fillMaxWidth().settingsObjectMark(server.id)) {
        InfinitySettingsItem(
            icon = if (isStdio) Icons.Rounded.Terminal else Icons.Rounded.Hub,
            title = server.name,
            // 状态放在前面：行尾有三个控件，单行渐隐横滑下先看到连接状态再看类型与地址。
            subtitleSegments = subtitleParts,
            singleLineTitle = true,
            subtitleMaxLines = 1,
            onClick = onToggleExpand,
            trailingContent = {
                if (!compact) Row(verticalAlignment = Alignment.CenterVertically) {
                    InfinityIconButton(
                        icon = Icons.Rounded.Sync,
                        contentDescription = stringResource(Res.string.common_cd_sync),
                        onClick = onSync,
                        enabled = server.isSupported && server.isEnabled,
                        variant = InfinityIconButtonVariant.Ghost,
                    )
                    InfinityIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = stringResource(Res.string.common_cd_delete),
                        onClick = onDelete,
                        variant = InfinityIconButtonVariant.Ghost,
                        tint = scheme.error,
                    )
                    InfinitySwitch(
                        checked = server.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.semantics { contentDescription = "${server.name}: $enabledLabel" },
                    )
                }
            },
        )
        val helperUrl = server.helperUrl
        if (!compact && helperUrl != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SkillTextStart, end = InfinitySpacing.RowHorizontal, bottom = 10.dp),
                shape = RoundedCornerShape(10.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.desktop_mcp_chrome_hint_prefix),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = helperUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    InfinityButton(
                        text = stringResource(Res.string.desktop_mcp_copy_url),
                        onClick = {
                            uiActions.copyToClipboard(helperUrl)
                            noticeController?.show(InfinityNoticeSeverity.INFO, copiedToast, source = InfinityNoticeSource.SETTINGS)
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                }
            }
        }
        if (server.tools.isNotEmpty()) {
            AnimatedVisibility(visible = isExpanded, enter = InfinityMotion.expandIn, exit = InfinityMotion.shrinkOut) {
                Column(
                    Modifier.fillMaxWidth().padding(start = SkillTextStart, end = InfinitySpacing.RowHorizontal, bottom = 12.dp),
                ) {
                    server.tools.forEach { tool ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Code,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                tool,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = InfinityMonospace),
                                color = scheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
