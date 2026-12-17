package com.promenar.infinity.data.generation

import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.protocol.ProtocolTool
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.ToolArgumentsValidation
import com.promenar.infinity.domain.tool.ToolArgumentsValidator
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.platform.defaultPlatformCapabilities
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal fun isDesktopHostShellRequest(tool: ProtocolTool, arguments: String): Boolean {
    if (!defaultPlatformCapabilities().isDesktop || !isBuiltinShell(tool)) return false
    val parsed = ToolArgumentsValidator().validate(arguments) as? ToolArgumentsValidation.Valid ?: return false
    return requestsUnrestricted(parsed.arguments)
}

internal fun requiresDesktopHostShellWorkspaceBinding(
    mode: ExecutionMode,
    tool: ProtocolTool,
    arguments: JsonObject,
    isDesktop: Boolean = defaultPlatformCapabilities().isDesktop,
): Boolean = isDesktop && mode == ExecutionMode.WORKSPACE && isBuiltinShell(tool) && requestsUnrestricted(arguments)

/** 持久化摘要绑定逻辑工作区和实际目录，不记录工作区标识及宿主路径。 */
internal suspend fun desktopHostShellApprovalTarget(session: Session, root: File): String? = withContext(Dispatchers.IO) {
    val identity = when {
        session.worktreeDirectory != null -> session.workspaceId?.takeIf(String::isNotBlank)?.let { "worktree:$it" }
        session.workspaceId != null -> session.workspaceId.takeIf(String::isNotBlank)?.let { "workspace:$it" }
        else -> session.workspaceRootUuid?.takeIf(String::isNotBlank)?.let { "private:$it" }
    } ?: return@withContext null
    try {
        val realPath = root.toPath().toRealPath()
        val node = Files.readAttributes(realPath, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (!node.isDirectory) return@withContext null
        val fileKey = node.fileKey()?.toString() ?: return@withContext null
        val source = JsonArray(listOf(session.id, identity, realPath.toString(), fileKey).map(::JsonPrimitive)).toString()
        TARGET_PREFIX + Sha256Utils.hash(source)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

internal fun isDesktopHostShellApprovalTarget(target: String?): Boolean =
    target != null && target.startsWith(TARGET_PREFIX) && TARGET_DIGEST.matches(target.removePrefix(TARGET_PREFIX))

internal fun desktopHostShellWorkspaceBindingFailure() = CommandToolResult(
    errorCode = "EXEC_HOST_APPROVAL_WORKSPACE_CHANGED",
    guidance = "宿主执行的工作区授权已失效，命令未启动。核对当前工作区后，可提交新的逐次审批。",
)

private fun isBuiltinShell(tool: ProtocolTool): Boolean =
    tool.sourceId == "builtin" && tool.mcpServerId == null && tool.function.name == "shell_exec"

private fun requestsUnrestricted(arguments: JsonObject): Boolean =
    (arguments["sandbox_mode"] as? JsonPrimitive)?.let { it.isString && it.content == "unrestricted" } == true

private const val TARGET_PREFIX = "macos-host-shell-workspace-v1:"
private val TARGET_DIGEST = Regex("[0-9a-f]{64}")
