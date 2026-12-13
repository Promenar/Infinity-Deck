package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable

/** Android 兼容重载：接受 `List<SkillInfo>` 供既有截图测试与设置路由直接复用。 */
@JvmName("BuiltinToolsSectionsLegacy")
@Composable
internal fun BuiltinToolsSections(
    tools: List<SkillInfo>,
    onToggle: (String) -> Unit,
    onConfigureSearch: () -> Unit,
) {
    BuiltinToolsSections(
        tools = tools.map { it.toBuiltinToolEntry() },
        onToggle = onToggle,
        onConfigureSearch = onConfigureSearch,
    )
}

/** Android 兼容重载：接受 `List<McpServerUiModel>` 供既有截图测试与设置路由直接复用。 */
@JvmName("McpServersSectionLegacy")
@Composable
internal fun McpServersSection(
    servers: List<McpServerUiModel>,
    expandedServerId: String?,
    onToggleExpand: (String) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onSync: (String) -> Unit,
    onAdd: () -> Unit,
) {
    McpServersSection(
        servers = servers.map { it.toMcpServerEntry() },
        expandedServerId = expandedServerId,
        onToggleExpand = onToggleExpand,
        onToggleEnabled = onToggleEnabled,
        onDelete = onDelete,
        onSync = onSync,
        onAdd = onAdd,
    )
}
