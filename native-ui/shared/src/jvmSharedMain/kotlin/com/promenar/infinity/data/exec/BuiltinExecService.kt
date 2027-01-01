package com.promenar.infinity.data.exec

import com.promenar.infinity.data.secret.SecretCapture
import com.promenar.infinity.data.repository.WorkspaceChangeReport
import com.promenar.infinity.data.repository.isGitInternalWorkspacePath
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.GitExecArguments
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private const val MAX_WARNING_PATHS = 20

interface BuiltinExecService {
    val pipAvailable: Boolean
    val builtinPtyAvailable: Boolean get() = false

    suspend fun runModeForSession(sessionId: String?): SessionRunMode?

    suspend fun runGit(
        workspaceRootUuid: String,
        sessionId: String,
        arguments: GitExecArguments,
        expectedMode: SessionRunMode,
        live: ToolLiveOutputSink = ToolLiveOutputSink.None,
        attachment: CommandAttachment? = null,
    ): CommandToolResult

    suspend fun runShell(
        workspaceRootUuid: String,
        sessionId: String?,
        command: String,
        stdin: String?,
        timeoutSeconds: Int,
        live: ToolLiveOutputSink = ToolLiveOutputSink.None,
        expectedMode: SessionRunMode? = null,
        attachment: CommandAttachment? = null,
        capture: SecretCapture? = null,
    ): CommandToolResult

    suspend fun runShell(
        workspaceRootUuid: String,
        sessionId: String?,
        command: String,
        stdin: String?,
        timeoutSeconds: Int,
        live: ToolLiveOutputSink = ToolLiveOutputSink.None,
        expectedMode: SessionRunMode? = null,
        attachment: CommandAttachment? = null,
        capture: SecretCapture? = null,
        sandboxMode: String? = null,
        escalationReason: String? = null,
    ): CommandToolResult = runShell(
        workspaceRootUuid, sessionId, command, stdin, timeoutSeconds, live, expectedMode, attachment, capture,
    )

    suspend fun runPython(
        workspaceRootUuid: String,
        sessionId: String?,
        code: String,
        stdin: String?,
        timeoutSeconds: Int,
        live: ToolLiveOutputSink = ToolLiveOutputSink.None,
        expectedMode: SessionRunMode? = null,
        capture: SecretCapture? = null,
        attachment: CommandAttachment? = null,
    ): CommandToolResult

    suspend fun prepareBackgroundCommand(
        kind: com.promenar.infinity.domain.jobs.BackgroundJobRunner,
        source: String,
        stdin: String?,
        location: com.promenar.infinity.data.jobs.BackgroundJobLocation,
        minutes: Int,
        sessionId: String? = null,
    ): com.promenar.infinity.data.jobs.PreparedBackgroundCommand

    companion object {
        const val MAX_TIMEOUT_SECONDS = 600
        const val MAX_LISTED_PATHS = 200
        /** 低于该值的暂停多为调度抖动，不提示。 */
        const val PAUSE_REPORT_MILLIS = 3_000L

        /** 自选目录工作区不逐次统计改动，只说明工作区类型。 */
        internal fun directoryFields(kind: String): JsonObject = buildJsonObject {
            put("workspace_kind", kind)
            put("workspace_tracking", "none")
        }

        internal fun workspaceFields(changes: WorkspaceChangeReport?): JsonObject = buildJsonObject {
            if (changes == null) {
                put("workspace_changes", kotlinx.serialization.json.JsonNull)
                return@buildJsonObject
            }
            // .git 内部对象照常入索引，但不逐条列出，免得一次提交的对象文件挤占真正的改动。
            val added = changes.added.filterNot(::isGitInternalWorkspacePath)
            val modified = changes.modified.filterNot(::isGitInternalWorkspacePath)
            val removed = changes.removed.filterNot(::isGitInternalWorkspacePath)
            val moved = changes.moved.filterNot { (from, to) -> isGitInternalWorkspacePath(from) || isGitInternalWorkspacePath(to) }
            val gitInternal = changes.added.size + changes.modified.size + changes.removed.size + changes.moved.size -
                (added.size + modified.size + removed.size + moved.size)
            val total = added.size + modified.size + removed.size + moved.size
            var budget = MAX_LISTED_PATHS
            fun take(paths: List<String>): List<String> = paths.take(budget).also { budget -= it.size }
            putJsonObject("workspace_changes") {
                putJsonArray("added") { take(added).forEach { add(JsonPrimitive(it)) } }
                putJsonArray("modified") { take(modified).forEach { add(JsonPrimitive(it)) } }
                putJsonArray("removed") { take(removed).forEach { add(JsonPrimitive(it)) } }
                putJsonArray("moved") {
                    moved.take(budget).also { budget -= it.size }.forEach { (from, to) ->
                        add(buildJsonObject { put("from", from); put("to", to) })
                    }
                }
                put("counts", buildJsonObject {
                    put("added", added.size)
                    put("modified", modified.size)
                    put("removed", removed.size)
                    put("moved", moved.size)
                })
                if (gitInternal > 0) put("git_internal_changes", gitInternal)
                put("truncated", total > MAX_LISTED_PATHS)
            }
            val warnings = buildList {
                if (changes.reservedChanges.isNotEmpty()) add("WORKSPACE_RESERVED_PATH" to changes.reservedChanges)
                if (changes.unsupported.isNotEmpty()) add("WORKSPACE_UNSUPPORTED_ENTRY" to changes.unsupported)
            }
            if (warnings.isNotEmpty()) {
                put("workspace_warnings", JsonArray(warnings.map { (code, paths) ->
                    buildJsonObject {
                        put("code", code)
                        put("count", paths.size)
                        putJsonArray("paths") { paths.take(MAX_WARNING_PATHS).forEach { add(JsonPrimitive(it)) } }
                    }
                }))
            }
        }
    }
}

internal fun BuiltinCommandOutput.processFailure(): Pair<String, String>? {
    val peak = peakMemoryBytes?.let { "实测进程树内存峰值 ${it / (1024 * 1024)} MiB。" }.orEmpty()
    return when {
        memoryPressureCancelled -> "EXEC_MEMORY_LIMIT_CANCELLED" to
            "Linux 进程树持续超出单任务内存预算，已熔断以保护应用进程。$peak 可拆分任务或降低并发。"
        killedExternally -> "EXEC_PROCESS_KILLED" to
            "命令以退出码 137（SIGKILL 或子进程返回 137）结束，来源未确认（若为高频子进程脚本，可能受 Android 幽灵进程上限或系统后台策略影响）。$peak"
        forkEnosysDetected && exitCode != 0 -> "EXEC_FORK_ENOSYS" to
            "Linux 虚拟环境的进程创建系统调用受限（ENOSYS），命令未能正常创建子进程。"
        else -> null
    }
}

internal fun BuiltinCommandOutput.resourceFields() = buildMap {
    if (killedExternally) put("killedExternally", JsonPrimitive(true))
    if (memoryPressureCancelled) put("memoryPressureCancelled", JsonPrimitive(true))
    if (forkEnosysDetected) put("forkEnosys", JsonPrimitive(true))
    peakMemoryBytes?.let { put("peakMemoryMb", JsonPrimitive(it / (1024 * 1024))) }
}
