package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BackgroundCommandRunner
import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandOutput
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.exec.CommandAttachment
import com.promenar.infinity.data.exec.GitHostCommandPolicy
import com.promenar.infinity.data.exec.GitRepositoryGuard
import com.promenar.infinity.data.exec.HostToolException
import com.promenar.infinity.data.exec.prepareGitHostCommand
import com.promenar.infinity.data.exec.retainSecretEnvironment
import com.promenar.infinity.data.exec.secretCommandOutput
import com.promenar.infinity.data.jobs.BackgroundJobLocation
import com.promenar.infinity.data.jobs.PreparedBackgroundCommand
import com.promenar.infinity.data.jobs.RotatingJobLog
import com.promenar.infinity.data.secret.SecretCapture
import com.promenar.infinity.data.secret.SecretOutputRedactor
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.CommandTruncation
import com.promenar.infinity.domain.tool.GitExecArguments
import com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier
import com.promenar.infinity.domain.tool.CommandSafetyVerdict
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 使用同一 Seatbelt 入口处理前台工具与持久后台任务。 */
internal class DesktopS2CommandExecutor(
    private val executor: MacSeatbeltExecutor,
    private val paths: DesktopAppPaths,
    private val userHome: File = File(System.getProperty("user.home")),
    private val userSkillsDir: File = paths.dataDir.resolve("agent_skills"),
    private val pathResolver: suspend (File) -> String = DesktopShellPath::resolve,
) : BackgroundCommandRunner {
    suspend fun execute(
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        onStarted: () -> Unit = {},
        onOutput: (ToolOutputStream, String) -> Unit = { _, _ -> },
        denyNetwork: Boolean = false,
        workspaceRoot: File = request.workingDirectory,
        policy: MacExecutionPolicy = MacExecutionPolicy.WORKSPACE_WRITE,
    ): BuiltinCommandOutput = withContext(Dispatchers.IO) {
        require(!request.terminal) { "桌面命令工具暂未开放交互终端" }
        val scratch = Files.createTempDirectory(paths.cachesDir.toPath(), "s2-process-").toFile()
        try {
            val home = File(userHome.canonicalPathOrAbsolute())
            val cache = scratch.resolve("cache")
            Files.createDirectory(cache.toPath())
            val path = pathResolver(home)
            val baseEnvironment = buildMap {
                put("PATH", path)
                put("HOME", home.path)
                put("SHELL", "/bin/zsh")
                System.getProperty("user.name")?.takeIf(String::isNotBlank)?.let { put("USER", it) }
                put("TMPDIR", scratch.path)
                put("XDG_CACHE_HOME", cache.path)
                put("LANG", "en_US.UTF-8")
                put("INFINITY_WORKSPACE", workspaceRoot.canonicalPathOrAbsolute())
                put("INFINITY_SKILLS", userSkillsDir.canonicalPathOrAbsolute())
            }
            val deniedPaths = listOf(
                paths.dataDir, paths.logsDir, paths.databaseFile.parentFile,
                paths.dataDir.resolve("prefs"), paths.dataDir.resolve("preferences"),
                paths.dataDir.resolve("secret-index.json"),
            )
            val result = executor.execute(
                request.argv, request.workingDirectory, policy, scratch,
                request.timeoutSeconds * 1_000L, request.outputLimitOverride ?: 32_000,
                extraEnv = baseEnvironment + request.environment,
                extraDeniedReadPaths = deniedPaths,
                inheritEnvironment = false,
                stdin = request.stdin,
                onStarted = { control.started.complete(Unit); onStarted() },
                onOutput = { error, output ->
                    val stream = if (error) ToolOutputStream.STDERR else ToolOutputStream.STDOUT
                    onOutput(stream, request.outputTransform?.accept?.invoke(stream, output) ?: output)
                },
                stopRequested = { control.stopRequested },
                denyNetwork = denyNetwork,
                workspaceRoot = workspaceRoot,
                extraAllowedReadPaths = listOf(userSkillsDir),
                appDataDir = paths.dataDir,
            )
            for (stream in ToolOutputStream.entries) {
                val tail = request.outputTransform?.finish?.invoke(stream).orEmpty()
                if (tail.isNotEmpty()) onOutput(stream, tail)
            }
            val sanitize = request.outputTransform?.snapshot
            BuiltinCommandOutput(
                result.exitCode, result.timedOut, sanitize?.invoke(result.stdout) ?: result.stdout, sanitize?.invoke(result.stderr) ?: result.stderr,
                result.stdoutBytes, result.stderrBytes, result.stdoutTruncated, result.stderrTruncated,
                stoppedByUser = result.stopped,
            )
        } finally {
            scratch.deleteRecursively()
        }
    }

    override suspend fun runBackground(
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        logFile: File,
        processGroupFile: File,
        onStarted: () -> Unit,
        onOutput: ((ToolOutputStream, String) -> Unit)?,
        onTerminalOutput: ((String) -> Unit)?,
    ): BuiltinCommandOutput = withContext(Dispatchers.IO) {
        logFile.parentFile?.mkdirs()
        val startedAt = System.currentTimeMillis()
        control.logStartedAtMillis = startedAt
        RotatingJobLog(logFile, startedAtMillis = startedAt).use { output ->
            execute(request, control, onStarted, { stream, chunk ->
                output.write(chunk.toByteArray(Charsets.UTF_8))
                onOutput?.invoke(stream, chunk)
            })
        }
    }

    override suspend fun interruptBackground(processGroupFile: File): Boolean = !processGroupFile.exists()
}

internal object DesktopShellPath {
    private const val SYSTEM_PATH = "/usr/bin:/bin:/usr/sbin:/sbin"
    private const val CLT_BIN = "/Library/Developer/CommandLineTools/usr/bin"
    private val lock = Mutex()
    private var cachedPath: String? = null

    suspend fun resolve(home: File): String = lock.withLock {
        cachedPath ?: merge(readLoginPath(home), System.getenv("PATH").orEmpty(), home)
            .also { cachedPath = it }
    }

    private suspend fun readLoginPath(home: File): String = try {
        val environment = buildMap {
            put("HOME", home.path)
            put("PATH", SYSTEM_PATH)
            System.getProperty("user.name")?.takeIf(String::isNotBlank)?.let { put("USER", it) }
        }
        val result = MacSeatbeltExecutor(home).execute(
            listOf("/bin/zsh", "-lc", "printf %s \"\$PATH\""),
            home, MacExecutionPolicy.UNRESTRICTED_HOST, home,
            timeoutMs = 2_500, maxOutputBytes = 64 * 1024, extraEnv = environment, inheritEnvironment = false,
        )
        result.stdout.takeIf { result.exitCode == 0 && !result.stdoutTruncated }.orEmpty()
    } catch (_: IOException) {
        ""
    }

    internal fun merge(
        loginPath: String,
        processPath: String,
        home: File,
        isDirectory: (File) -> Boolean = File::isDirectory,
    ): String {
        val toolDirectories = listOf("/opt/homebrew/bin", "/opt/homebrew/sbin", "/usr/local/bin", "/usr/local/sbin") +
            listOf(".local/bin", ".bun/bin", ".cargo/bin", "go/bin", ".kimi-code/bin").map { home.resolve(it).path }
        val entries = (loginPath.split(':') + processPath.split(':') +
            toolDirectories.filter { isDirectory(File(it)) } + SYSTEM_PATH.split(':'))
            .filter { entry -> entry.isNotEmpty() && entry.none(Char::isISOControl) }
            .distinct().toMutableList()
        if (isDirectory(File(CLT_BIN))) {
            // 保留开发工具优先级，将 Apple 系统垫片排在命令行工具之后。
            entries.removeAll { it.trimEnd('/') == CLT_BIN }
            val shims = entries.indexOfFirst { it.trimEnd('/') == "/usr/bin" }
            entries.removeAll { it.trimEnd('/') == "/usr/bin" }
            val insertAt = maxOf(shims, entries.indexOfLast { it.trimEnd('/') in toolDirectories } + 1)
                .coerceAtMost(entries.size)
            entries.addAll(insertAt, listOf(CLT_BIN, "/usr/bin"))
        }
        return entries.joinToString(":")
    }
}

private fun File.canonicalPathOrAbsolute(): String = try {
    canonicalPath
} catch (_: IOException) {
    absolutePath
}

internal class DesktopBuiltinExecService(
    private val runner: DesktopS2CommandExecutor,
    private val root: suspend (String) -> File,
    private val mode: suspend (String) -> SessionRunMode?,
    private val vault: SessionSecretVault,
) : BuiltinExecService {
    private val redactor = SecretOutputRedactor(vault)
    override val pipAvailable = false
    override suspend fun runModeForSession(sessionId: String?) = sessionId?.let { mode(it) }

    override suspend fun runShell(
        workspaceRootUuid: String, sessionId: String?, command: String, stdin: String?, timeoutSeconds: Int,
        live: ToolLiveOutputSink, expectedMode: SessionRunMode?, attachment: CommandAttachment?, capture: SecretCapture?,
    ): CommandToolResult {
        val verdict = ShellCommandSafetyClassifier.classifyShell(command)
        if (verdict.verdict == CommandSafetyVerdict.BLOCKED_CATASTROPHIC) return blocked()
        return execute(sessionId, expectedMode, listOf("/bin/zsh", "-f", "-c", command), stdin, timeoutSeconds, live, attachment, capture)
    }

    override suspend fun runPython(
        workspaceRootUuid: String, sessionId: String?, code: String, stdin: String?, timeoutSeconds: Int,
        live: ToolLiveOutputSink, expectedMode: SessionRunMode?, capture: SecretCapture?, attachment: CommandAttachment?,
    ): CommandToolResult {
        val verdict = ShellCommandSafetyClassifier.classifyPython(code)
        if (verdict.verdict == CommandSafetyVerdict.BLOCKED_CATASTROPHIC) return blocked()
        return execute(sessionId, expectedMode, pythonCommand(code), stdin, timeoutSeconds, live, attachment, capture)
    }

    override suspend fun runGit(
        workspaceRootUuid: String, sessionId: String, arguments: GitExecArguments, expectedMode: SessionRunMode,
        live: ToolLiveOutputSink, attachment: CommandAttachment?,
    ): CommandToolResult = execute(
        sessionId, expectedMode, listOf(hostExecutable("git", "/Library/Developer/CommandLineTools/usr/bin/git")),
        null, arguments.timeoutSeconds, live, attachment, null, arguments.cwd, gitArguments = arguments.args,
    )

    override suspend fun prepareBackgroundCommand(
        kind: BackgroundJobRunner, source: String, stdin: String?, location: BackgroundJobLocation,
        minutes: Int, sessionId: String?,
    ): PreparedBackgroundCommand {
        val argv = when (kind) {
            BackgroundJobRunner.SHELL, BackgroundJobRunner.PYTHON -> if (kind == BackgroundJobRunner.PYTHON || location.pythonSource) {
                require(ShellCommandSafetyClassifier.classifyPython(source).verdict != CommandSafetyVerdict.BLOCKED_CATASTROPHIC)
                pythonCommand(source)
            } else {
                require(ShellCommandSafetyClassifier.classifyShell(source).verdict != CommandSafetyVerdict.BLOCKED_CATASTROPHIC)
                listOf("/bin/zsh", "-f", "-c", source)
            }
            else -> throw IllegalArgumentException("此执行模式在桌面端不可用")
        }
        return PreparedBackgroundCommand(BuiltinCommandRequest(argv, location.commandDirectory, emptyMap(), stdin, minutes * 60))
    }

    private suspend fun execute(
        sessionId: String?, expected: SessionRunMode?, argv: List<String>, stdin: String?, timeout: Int,
        live: ToolLiveOutputSink, attachment: CommandAttachment?, capture: SecretCapture?, cwd: String? = null,
        gitArguments: List<String>? = null,
    ): CommandToolResult {
        if (sessionId == null || runModeForSession(sessionId) != SessionRunMode.BUILTIN ||
            expected != null && expected != SessionRunMode.BUILTIN) {
            return CommandToolResult(errorCode = "EXEC_MODE_CHANGED", guidance = "当前会话未启用内置执行模式。")
        }
        if (capture != null) return CommandToolResult(errorCode = "SECRET_CAPTURE_UNAVAILABLE", guidance = "桌面命令当前未启用输出凭据捕获。")
        val control = attachment?.control ?: BuiltinCommandControl()
        live.onStop(control::requestStop)
        val secrets = try { if (gitArguments == null) vault.environment(sessionId, argv.last()) else emptyMap() }
        catch (_: IllegalStateException) {
            return CommandToolResult(errorCode = "SECRET_SLOT_UNAVAILABLE", guidance = "命令引用的保密槽位不可用。")
        }
        val releaseSecrets = retainSecretEnvironment(sessionId, secrets, redactor)
        val sink = if (gitArguments == null) live else redactor.sink(sessionId, live)
        try {
            val workspace = root(sessionId).canonicalFile
            val directory = cwd?.let { File(it).let { candidate -> if (candidate.isAbsolute) candidate else workspace.resolve(it) }.canonicalFile } ?: workspace
            if (!directory.toPath().startsWith(workspace.toPath()) || !directory.isDirectory) {
                return CommandToolResult(errorCode = "EXEC_INVALID_WORKSPACE", guidance = "命令目录须位于当前会话工作区。")
            }
            val request = if (gitArguments == null) BuiltinCommandRequest(argv, directory, secrets, stdin, timeout, outputTransform = secretCommandOutput(sessionId, redactor))
            else {
                GitHostCommandPolicy.validateArguments(gitArguments)
                val workspacePath = workspace.toPath()
                val guard = GitRepositoryGuard(listOf(workspace), hostPath = { value ->
                    val candidate = File(value).canonicalFile
                    if (!candidate.toPath().startsWith(workspacePath)) throw HostToolException("GIT_PATH", "Git 路径越出当前工作区")
                    candidate
                })
                val settings = listOf(
                    "core.hooksPath" to "/dev/null", "core.fsmonitor" to "false", "credential.helper" to "",
                    "protocol.ext.allow" to "never", "protocol.fd.allow" to "never", "commit.gpgSign" to "false",
                )
                val environment = buildMap {
                    put("GIT_CONFIG_NOSYSTEM", "1")
                    put("GIT_CONFIG_GLOBAL", "/dev/null")
                    put("GIT_TERMINAL_PROMPT", "0")
                    put("GIT_CONFIG_COUNT", settings.size.toString())
                    settings.forEachIndexed { index, (key, value) ->
                        put("GIT_CONFIG_KEY_$index", key)
                        put("GIT_CONFIG_VALUE_$index", value)
                    }
                }
                prepareGitHostCommand(argv.first(), directory, gitArguments, timeout, environment, guard)
            }
            val result = runner.execute(request, control, onOutput = sink::emit, workspaceRoot = workspace)
            val cleanOut = redactor.redact(sessionId, result.stdout)
            val cleanErr = redactor.redact(sessionId, result.stderr)
            return CommandToolResult(
                errorCode = if (result.stoppedByUser) "EXEC_STOPPED" else null,
                exitCode = result.exitCode, timedOut = result.timedOut,
                stdout = cleanOut, stderr = cleanErr,
                stdoutOriginalLength = cleanOut.length.toLong().takeUnless { result.stdoutTruncated },
                stderrOriginalLength = cleanErr.length.toLong().takeUnless { result.stderrTruncated },
                stdoutTruncated = result.stdoutTruncated, stderrTruncated = result.stderrTruncated,
                removedWhenTruncated = CommandTruncation.TAIL_REMOVED,
            )
        } catch (failure: HostToolException) {
            return CommandToolResult(errorCode = failure.code, guidance = failure.message)
        } catch (_: IOException) {
            return CommandToolResult(errorCode = "EXEC_START_FAILED", guidance = "无法在工作区沙箱中启动命令。")
        } finally {
            try { redactor.finish(sink) } finally { releaseSecrets() }
        }
    }

    private suspend fun pythonCommand(source: String): List<String> =
        listOf(hostExecutable("python3"), "-B", "-c", source)

    private suspend fun hostExecutable(name: String, commandLineTools: String? = null): String = withContext(Dispatchers.IO) {
        val system = "/usr/bin/$name"
        val candidates = listOfNotNull("/opt/homebrew/bin/$name", "/usr/local/bin/$name", commandLineTools, system)
        candidates.firstOrNull { File(it).let { binary -> binary.isFile && binary.canExecute() } } ?: system
    }

    private fun blocked() = CommandToolResult(
        errorCode = "EXEC_BLOCKED_CATASTROPHIC_COMMAND",
        guidance = "命令触及根目录保护规则。",
    )
}
