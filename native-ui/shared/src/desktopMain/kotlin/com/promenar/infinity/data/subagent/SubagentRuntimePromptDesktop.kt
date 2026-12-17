package com.promenar.infinity.data.subagent

import com.promenar.infinity.AppBrand
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.model.effectiveForPlatform
import com.promenar.infinity.ui.chat.manager.SystemPromptSections

internal actual fun subagentRuntimePrompt(modelId: String?, mode: ExecutionMode, runMode: SessionRunMode): String {
    val effective = runMode.effectiveForPlatform() ?: SessionRunMode.BUILTIN
    require(effective == SessionRunMode.BUILTIN) { "桌面端尚未接入 Linux 子代理" }
    return buildString {
        appendLine("## Runtime Environment")
        appendLine("- 你是 ${AppBrand.DISPLAY_NAME} 的子代理，运行在 macOS。")
        modelId?.let { appendLine("- 当前模型：$it") }
        appendLine()
        append(SystemPromptSections.permissions(mode, runMode = effective, isDesktop = true))
    }
}

internal actual fun subagentLinuxShellPointer(): String = ""
