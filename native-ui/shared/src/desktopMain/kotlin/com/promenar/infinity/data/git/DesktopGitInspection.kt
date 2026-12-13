package com.promenar.infinity.data.git

import com.promenar.infinity.desktop.MacExecutionPolicy
import com.promenar.infinity.desktop.MacSeatbeltExecutor
import com.promenar.infinity.platform.PlatformAssets
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 桌面复用内置 Git 检查协议和 Dulwich 脚本，解释器来自宿主 Python 环境。 */
internal class DesktopGitInspection(
    private val assets: PlatformAssets,
    private val executor: MacSeatbeltExecutor,
    private val cache: File,
) : GitPythonRuntime, GitInspectCommandRunner {
    private val python by lazy {
        System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
            .filter { it.isNotBlank() && File(it).isAbsolute }
            .map { File(it, "python3") }
            .firstOrNull { it.isFile && it.canExecute() }
    }

    override val available: Boolean get() = python != null
    override val launcher: File get() = requireNotNull(python) { "未找到桌面 Python 3" }

    override fun environment(workspace: File, kind: String): Map<String, String> = mapOf(
        "INFINITY_WORKSPACE_KIND" to kind,
        "PYTHONDONTWRITEBYTECODE" to "1",
        "PYTHONUTF8" to "1",
    )

    override suspend fun run(command: GitInspectCommand): GitInspectProcessResult = withContext(Dispatchers.IO) {
        val directory = Files.createDirectories(cache.resolve("modules").toPath())
        for (name in listOf("infinity_git.py", "infinity_git_numstat.py")) {
            val bytes = assets.readBytes("git-inspect/$name")
            val output = directory.resolve(name)
            val staged = Files.createTempFile(directory, "git-inspect-", ".py")
            try {
                Files.write(staged, bytes)
                Files.move(staged, output, ATOMIC_MOVE, REPLACE_EXISTING)
            } finally { Files.deleteIfExists(staged) }
        }
        val outputIndex = command.argv.indexOf("--output") + 1
        check(outputIndex > 0 && outputIndex < command.argv.size)
        val output = File(command.argv[outputIndex]).toPath()
        // 读沙箱只允许子进程写 /dev/null。检查结果流回宿主后由宿主发布到私有临时目录。
        val flag = command.argv.indexOf(GitInspector.FLAG)
        check(flag >= 0 && flag < outputIndex)
        val inspectArguments = command.argv.drop(flag + 1).toMutableList()
        inspectArguments[outputIndex - flag - 1] = "-"
        val statusCache = inspectArguments.indexOf("--cache-dir")
        if (statusCache >= 0) inspectArguments.subList(statusCache, statusCache + 2).clear()
        if (inspectArguments.firstOrNull() == "status") {
            inspectArguments.add("--no-stat-cache")
            inspectArguments.add("--no-tracking-cache")
        }
        val arguments = listOf(command.argv.first(), "-c", READ_INSPECTION) + inspectArguments
        val result = executor.execute(
            arguments, directory.toFile(), MacExecutionPolicy.READ_ONLY, cache,
            timeoutMs = command.timeoutSeconds * 1000L, maxOutputBytes = GitInspector.MAX_OUTPUT_BYTES.toInt(),
            extraEnv = command.environment + mapOf("PYTHONPATH" to directory.toString()),
        )
        if (result.exitCode == 0 && !result.stdoutTruncated) Files.writeString(output, result.stdout)
        GitInspectProcessResult(result.exitCode, result.timedOut, result.stderr)
    }

    private companion object {
        val READ_INSPECTION = """
            import json
            import sys
            from infinity_git import _inspect_args, _inspect_run, _inspect_failure, _InspectError

            options = _inspect_args(sys.argv[1:])
            try:
                result = _inspect_run(options)
            except _InspectError as failure:
                result = _inspect_failure(failure.code, failure.message)
            json.dump(result, sys.stdout, ensure_ascii=False, separators=(",", ":"))
        """.trimIndent()
    }

}
