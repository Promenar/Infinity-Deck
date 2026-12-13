package com.promenar.infinity.ui.settings

import androidx.annotation.StringRes
import com.promenar.infinity.R

/** Android 兼容属性：保留 [BuiltinToolCategory.titleRes] 供旧调用方读取 `@StringRes Int`。 */
@get:StringRes
internal val BuiltinToolCategory.titleRes: Int
    get() = when (this) {
        BuiltinToolCategory.WEB -> R.string.tools_category_web
        BuiltinToolCategory.FILES -> R.string.tools_category_files
        BuiltinToolCategory.EXECUTION -> R.string.tools_category_execution
        BuiltinToolCategory.MEDIA -> R.string.tools_category_media
        BuiltinToolCategory.PLANNING -> R.string.tools_category_planning
        BuiltinToolCategory.OTHER -> R.string.tools_category_other
    }

/** Android 兼容归类重载：保留 `List<SkillInfo>.groupedByToolCategory()` 供既有测试与设置页调用。 */
@JvmName("groupedSkillInfoByToolCategory")
internal fun List<SkillInfo>.groupedByToolCategory(): List<Pair<BuiltinToolCategory, List<SkillInfo>>> {
    val groups = groupBy { builtinToolCategory(it.id) }
    return BuiltinToolCategory.entries.mapNotNull { category -> groups[category]?.let { category to it } }
}

internal fun SkillInfo.toBuiltinToolEntry(): BuiltinToolEntry = BuiltinToolEntry(
    id = id,
    name = name,
    description = description,
    enabled = enabled,
)

internal fun McpServerUiModel.toMcpServerEntry(): McpServerEntry = McpServerEntry(
    id = id,
    name = name,
    url = url,
    type = type,
    isConnected = isConnected,
    isEnabled = isEnabled,
    isDefault = isDefault,
    callIntervalMs = callIntervalMs,
    tools = tools,
    isSupported = isSupported,
    syncError = syncError,
)

internal fun McpConfigError.toMcpServerConfigError(): McpServerConfigError = when (this) {
    McpConfigError.INVALID_ENDPOINT -> McpServerConfigError.INVALID_ENDPOINT
    McpConfigError.BEARER_REQUIRED -> McpServerConfigError.BEARER_REQUIRED
    McpConfigError.SAVE_FAILED -> McpServerConfigError.SAVE_FAILED
}
