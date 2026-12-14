package com.promenar.infinity.domain.tool

import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.platform.defaultPlatformCapabilities
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object ToolExecutionPolicy {
    /**
     * 检查是否为不可审批、两档模式均硬拦截的毁灭性根目录破坏命令。
     * 返回非 null 表示必须直接拒绝执行且不得弹出审批卡。
     */
    fun catastrophicBlock(
        toolName: String,
        arguments: String = "{}",
        usesLinux: Boolean = false,
        appDataDir: String? = null,
    ): CommandSafetyDecision? {
        val args = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(arguments) as? kotlinx.serialization.json.JsonObject }.getOrNull()
            ?: return null
        return when (toolName) {
            "shell_exec" -> {
                val command = (args["command"] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
                ShellCommandSafetyClassifier.classifyShell(command, appDataDir = appDataDir, usesLinux = usesLinux)
                    .takeIf { it.verdict == CommandSafetyVerdict.BLOCKED_CATASTROPHIC }
            }
            "python_exec" -> {
                val code = (args["code"] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
                ShellCommandSafetyClassifier.classifyPython(code, appDataDir = appDataDir)
                    .takeIf { it.verdict == CommandSafetyVerdict.BLOCKED_CATASTROPHIC }
            }
            else -> null
        }
    }

    /**
     * 标记已被运行时路径门禁确定会硬拒绝的文件目标（例如加密密钥存储或关键运行时只读自诊断目录），
     * 跳过无意义的审批卡片，让工具立即返回明确的安全拒绝错误。
     */
    fun hardBlockedTarget(code: String): String =
        kotlinx.serialization.json.JsonArray(
            listOf(
                kotlinx.serialization.json.JsonPrimitive("hard_blocked"),
                kotlinx.serialization.json.JsonPrimitive(code),
            ),
        ).toString()

    fun isHardBlockedTarget(target: String?): Boolean = runCatching {
        val parts = kotlinx.serialization.json.Json.parseToJsonElement(target ?: return false) as? kotlinx.serialization.json.JsonArray
        (parts?.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)?.content == "hard_blocked"
    }.getOrDefault(false)

    fun requiresApproval(
        mode: ExecutionMode,
        toolName: String,
        risk: ToolRisk,
        arguments: String = "{}",
        resolvedTarget: String? = null,
        usesLinux: Boolean = false,
        isDesktop: Boolean = defaultPlatformCapabilities().isDesktop,
    ): Boolean = !isHardBlockedTarget(resolvedTarget) && (
        (toolName in setOf("browser_eval", "remote_mount_download") && mode == ExecutionMode.WORKSPACE) ||
            (mode == ExecutionMode.WORKSPACE && requestsUnrestrictedHost(toolName, arguments, isDesktop)) ||
            requiresNonGrantableApproval(toolName, risk, resolvedTarget) ||
            grantCategory(mode, toolName, risk, arguments, resolvedTarget, usesLinux, isDesktop) != null
        )

    fun grantCategory(
        mode: ExecutionMode,
        toolName: String,
        risk: ToolRisk,
        arguments: String = "{}",
        resolvedTarget: String? = null,
        usesLinux: Boolean = false,
        isDesktop: Boolean = defaultPlatformCapabilities().isDesktop,
    ): ApprovalGrantCategory? {
        if (isHardBlockedTarget(resolvedTarget)) return null
        // 页面脚本在风险审批档逐次确认，不受命令的限时授权影响。
        if (toolName in setOf("browser_eval", "remote_mount_download")) return null
        if (requestsUnrestrictedHost(toolName, arguments, isDesktop)) return null
        if (requiresNonGrantableApproval(toolName, risk, resolvedTarget)) return null
        val target = resolvedTarget ?: ToolExecutionTargets.extract(
            com.promenar.infinity.data.remote.protocol.ProtocolTool(
                function = com.promenar.infinity.data.remote.protocol.ProtocolToolFunction(toolName, "", "{}"),
            ), arguments,
        )
        return when {
            ToolExecutionTargets.requiresSkillsApproval(toolName, target) -> ApprovalGrantCategory.SKILLS
            mode != ExecutionMode.WORKSPACE -> null
            toolName == "delete_file" -> ApprovalGrantCategory.DELETE
            toolName == "shell_exec" -> shellGrantCategory(arguments, usesLinux)
            toolName == GitExecArguments.TOOL_NAME -> gitGrantCategory(arguments)
            CommandToolClassification.backendFor(toolName, usesLinux) != null -> ApprovalGrantCategory.COMMAND
            usesLinux && ToolExecutionTargets.isPathMutation(toolName) && isLinuxRootfsTarget(resolvedTarget) -> ApprovalGrantCategory.LINUX_ROOTFS
            !usesLinux && ToolExecutionTargets.isPathMutation(toolName) && isOutsideWorkspaceTarget(resolvedTarget) -> ApprovalGrantCategory.OUTSIDE_WORKSPACE
            else -> null
        }
    }

    private fun requestsUnrestrictedHost(toolName: String, arguments: String, isDesktop: Boolean): Boolean {
        if (!isDesktop || toolName != "shell_exec") return false
        val args = runCatching { Json.parseToJsonElement(arguments) as? JsonObject }.getOrNull()
        val sandbox = args?.get("sandbox_mode") as? JsonPrimitive
        return sandbox?.isString == true && sandbox.content == "unrestricted"
    }

    private fun shellGrantCategory(arguments: String, usesLinux: Boolean): ApprovalGrantCategory? {
        val args = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(arguments) as? kotlinx.serialization.json.JsonObject }.getOrNull()
        val command = (args?.get("command") as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
            ?: return ApprovalGrantCategory.COMMAND
        val decision = ShellCommandSafetyClassifier.classifyShell(command, usesLinux = usesLinux)
        return if (decision.verdict == CommandSafetyVerdict.SAFE_READ_ONLY) null else ApprovalGrantCategory.COMMAND
    }

    private fun gitGrantCategory(arguments: String): ApprovalGrantCategory? {
        val request = runCatching {
            GitExecArguments.parse(kotlinx.serialization.json.Json.parseToJsonElement(arguments) as kotlinx.serialization.json.JsonObject)
        }.getOrNull() ?: return ApprovalGrantCategory.COMMAND
        val readOnly = ShellCommandSafetyClassifier.classifyGitArguments(request.args).verdict == CommandSafetyVerdict.SAFE_READ_ONLY
        return if (readOnly) null else ApprovalGrantCategory.COMMAND
    }

    private fun requiresNonGrantableApproval(toolName: String, risk: ToolRisk, resolvedTarget: String?): Boolean =
        risk in setOf(ToolRisk.SCHEDULE, ToolRisk.ACCESS_GRANT, ToolRisk.AGENT_CONFIG) ||
            toolName in setOf("schedule_create", "request_knowledge_access") ||
            ToolArgumentApprovalRules.requiresNonGrantableApproval(toolName, resolvedTarget)

    private fun isLinuxRootfsTarget(target: String?): Boolean = metadataFlag(target, "linuxRootfs")

    private fun isOutsideWorkspaceTarget(target: String?): Boolean = metadataFlag(target, "outsideWorkspace")

    private fun metadataFlag(target: String?, key: String): Boolean = runCatching {
        val parts = kotlinx.serialization.json.Json.parseToJsonElement(target ?: return false) as? kotlinx.serialization.json.JsonArray
        val metadata = parts?.lastOrNull() as? kotlinx.serialization.json.JsonObject
        (metadata?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
    }.getOrDefault(false)
}
