package com.promenar.infinity.data.script

import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.desktop.DesktopS2CommandExecutor
import com.promenar.infinity.domain.script.ScriptCapabilities
import com.promenar.infinity.domain.script.ScriptEngine
import com.promenar.infinity.domain.script.ScriptLanguages
import com.promenar.infinity.domain.script.ScriptRequest
import com.promenar.infinity.domain.script.ScriptResult
import com.promenar.infinity.domain.tool.ToolOutputStream
import java.io.File
import java.io.IOException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Python 由系统 Seatbelt 限定写入范围，直接网络访问保持关闭。 */
internal class DesktopPythonScriptEngine(
    private val runner: DesktopS2CommandExecutor,
    private val root: File,
) : ScriptEngine {
    override val language = ScriptLanguages.PYTHON
    private val control = BuiltinCommandControl()
    override fun cancel() = control.requestStop()

    override suspend fun execute(request: ScriptRequest, capabilities: ScriptCapabilities): ScriptResult {
        if (request.allowNetwork) return ScriptResult(errorCode = "NETWORK_DENIED", error = "桌面 Python 隔离进程未开放网络能力。")
        return try {
            val result = runner.execute(
                BuiltinCommandRequest(
                    listOf("/usr/bin/python3", "-I", "-B", "-c", request.code),
                    root, emptyMap(), request.stdin, request.timeoutSeconds,
                ),
                control,
                onOutput = { stream, text -> capabilities.output(if (stream == ToolOutputStream.STDERR) 2 else 1, text) },
                denyNetwork = true,
                policy = com.promenar.infinity.desktop.MacExecutionPolicy.READ_ONLY,
            )
            val value = buildJsonObject {
                result.exitCode?.let { put("exit_code", it) }
                put("stdout", result.stdout)
                put("stderr", result.stderr)
            }
            when {
                result.timedOut -> ScriptResult(value, errorCode = "TIMEOUT", error = "Python 脚本已超时。")
                result.stoppedByUser -> ScriptResult(value, errorCode = "STOPPED", error = "Python 脚本已停止。")
                result.exitCode != 0 -> ScriptResult(value, errorCode = "PROCESS_FAILED", error = "Python 脚本执行失败。")
                else -> ScriptResult(value, logsTruncated = result.stdoutTruncated || result.stderrTruncated)
            }
        } catch (_: IOException) {
            ScriptResult(errorCode = "PYTHON_UNAVAILABLE", error = "无法通过桌面沙箱启动系统 Python。")
        }
    }
}
