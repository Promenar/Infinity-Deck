package com.promenar.infinity.data.subagent

import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.chat.manager.SystemPromptSections

internal actual fun subagentRuntimePrompt(modelId: String?, mode: ExecutionMode, runMode: SessionRunMode): String =
    SystemPromptSections.runtimeEnvironment(modelId, mode = mode, runMode = runMode) +
        "\n\n" + SystemPromptSections.permissions(mode, runMode = runMode)

internal actual fun subagentLinuxShellPointer(): String = SystemPromptSections.LINUX_SHELL_POINTER
