package com.promenar.infinity.ui.chat

import com.promenar.infinity.R
import com.promenar.infinity.domain.jobs.SftpTransferDirection
import com.promenar.infinity.domain.tool.CommandToolBackend
import com.promenar.infinity.domain.tool.CommandToolClassification
import com.promenar.infinity.domain.tool.ToolExecutionTargets

/** Android 兼容辅助：保留原有 `R.string.*` 资源 ID 映射供既有单测无感断言。 */
internal fun approvalKindLabel(toolName: String, executionTarget: String?): Int =
    if (sftpTransferDirection(toolName) != null) R.string.chat_approval_kind_file_transfer
    else if (com.promenar.infinity.domain.tool.RemoteMountOperation.fromTool(toolName) != null) R.string.remote_mount_approval_kind
    else if (toolName == "production_update" && com.promenar.infinity.data.production.ProductionLockApprovalPlanner.isLockTarget(executionTarget)) {
        R.string.production_lock_approval_where
    } else if (isComfyFixedOverride(toolName, executionTarget)) {
        R.string.comfy_override_approval_where
    } else if (isComfyManagementTool(toolName)) {
        R.string.comfy_management_approval_where
    } else when (CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget))) {
        CommandToolBackend.BUILTIN_SHELL, CommandToolBackend.BUILTIN_PYTHON -> R.string.chat_approval_kind_builtin_command
        CommandToolBackend.LINUX -> R.string.chat_approval_kind_linux_command
        CommandToolBackend.TERMUX -> R.string.chat_approval_kind_termux_command
        CommandToolBackend.SSH -> R.string.chat_approval_kind_ssh_command
        null -> R.string.chat_approval_kind_tool
    }

/** Android 兼容辅助：待本地化的类别说明（Android 资源 ID 与格式参数）。 */
internal data class ApprovalKindDetailText(val resId: Int, val args: List<Any> = emptyList())

/** Android 兼容辅助：保留原有 `R.string.*` 类别说明映射供既有单测无感断言。 */
internal fun approvalKindDetail(toolName: String, executionTarget: String?): ApprovalKindDetailText? {
    sftpTransferDirection(toolName)?.let { direction ->
        val host = sftpTransferHost(executionTarget) ?: return null
        val resId = if (direction == SftpTransferDirection.UPLOAD) R.string.chat_approval_kind_upload_detail
        else R.string.chat_approval_kind_download_detail
        return ApprovalKindDetailText(resId, listOf(host))
    }
    val resId = when (CommandToolClassification.backendFor(toolName, ToolExecutionTargets.runsInLinux(executionTarget))) {
        CommandToolBackend.BUILTIN_SHELL, CommandToolBackend.BUILTIN_PYTHON -> R.string.chat_approval_kind_builtin_command_detail
        CommandToolBackend.LINUX -> R.string.chat_approval_kind_linux_command_detail
        CommandToolBackend.TERMUX -> R.string.chat_approval_kind_termux_command_detail
        CommandToolBackend.SSH -> R.string.chat_approval_kind_ssh_command_detail
        null -> return null
    }
    return ApprovalKindDetailText(resId)
}
