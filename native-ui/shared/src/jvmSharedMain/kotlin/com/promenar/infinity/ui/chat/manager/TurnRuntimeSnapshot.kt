package com.promenar.infinity.ui.chat.manager

import kotlinx.serialization.Serializable

/** 随用户轮次同步的轻量环境快照。设备标识为公开指纹，工作区只保存状态和短名称。 */
@Serializable
data class TurnRuntimeSnapshot(
    val deviceId: String? = null,
    val deviceLabel: String,
    val platform: String,
    val runMode: String,
    val workspaceState: String? = null,
)

data class RuntimeHandoff(
    val previous: TurnRuntimeSnapshot,
    val current: TurnRuntimeSnapshot,
    val deviceChanged: Boolean,
    val platformChanged: Boolean,
    val runModeChanged: Boolean,
)

fun detectRuntimeHandoff(previous: TurnRuntimeSnapshot?, current: TurnRuntimeSnapshot?): RuntimeHandoff? {
    if (previous == null || current == null) return null
    val platformChanged = previous.platform != current.platform
    val runModeChanged = previous.runMode != current.runMode
    val deviceChanged = platformChanged || if (!previous.deviceId.isNullOrBlank() && !current.deviceId.isNullOrBlank()) {
        previous.deviceId != current.deviceId
    } else {
        !previous.deviceLabel.trim().equals(current.deviceLabel.trim(), ignoreCase = true)
    }
    if (!deviceChanged && !platformChanged && !runModeChanged) return null
    return RuntimeHandoff(previous, current, deviceChanged, platformChanged, runModeChanged)
}

internal fun cleanRuntimeLabel(label: String): String = label.filterNot { char ->
    char.isISOControl() || char in "<>" || char.category in runtimeLabelSeparators
}.trim().take(48).trimEnd { it.isWhitespace() || it.isHighSurrogate() }

private val runtimeLabelSeparators = setOf(CharCategory.FORMAT, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)

internal fun cleanRuntimeWorkspaceName(name: String?): String = name
    ?.takeIf { value -> value.none { it in "/\\:" } }
    ?.let(::cleanRuntimeLabel)
    .orEmpty()

internal fun StringBuilder.appendRuntimeHandoff(handoff: RuntimeHandoff) {
    appendLine("<runtime_handoff>")
    appendLine("上一轮在 ${handoff.previous.modelLabel()}，本轮在 ${handoff.current.modelLabel()}。")
    val workspaceState = handoff.current.workspaceState
    val name = cleanRuntimeWorkspaceName(workspaceState?.substringAfter(':', "")).ifEmpty { "未命名目录" }
    appendLine(when (workspaceState?.substringBefore(':')) {
        "private" -> "当前使用会话私有工作区。"
        "directory" -> "当前工作区为目录（$name）。"
        "unavailable" -> "当前工作区不可用（$name），涉及该目录的操作需要先确认本机工作区。"
        else -> "当前工作区以 Current Workspace 为准。"
    })
    appendLine("上一轮的绝对路径、Shell 工具链、沙箱边界、网络通道与 job_* 任务只适用于上一轮所在设备及运行环境。请按当前环境重新核实。")
    appendLine("</runtime_handoff>")
}

private fun TurnRuntimeSnapshot.modelLabel(): String {
    val platformName = when (platform) {
        "android", "macos" -> platform
        else -> "未知平台"
    }
    val modeName = when (runMode) {
        "linux", "builtin", "desktop_seatbelt" -> runMode
        else -> "未知模式"
    }
    return "${cleanRuntimeLabel(deviceLabel).ifEmpty { "未命名设备" }}（$platformName / $modeName）"
}
