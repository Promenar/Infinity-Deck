package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BackgroundCommandRunner
import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandOutput
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.exec.CommandAttachment
import com.promenar.infinity.data.exec.CommandTerminalOutput
import com.promenar.infinity.data.exec.desktopCommandTerminalText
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
import com.promenar.infinity.desktop.nativebridge.MacPtyBridge
import com.promenar.infinity.desktop.nativebridge.MacPtySession
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.CommandSafetyDecision
import com.promenar.infinity.domain.tool.GitExecArguments
import com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier
import com.promenar.infinity.domain.tool.CommandSafetyVerdict
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 使用同一 Seatbelt 入口处理前台工具与持久后台任务。 */
internal class DesktopS2CommandExecutor(
    private val executor: MacSeatbeltExecutor,
    private val paths: DesktopAppPaths,
    private val userHome: File = File(System.getProperty("user.home")),
    private val userSkillsDir: File = paths.dataDir.resolve("agent_skills"),
    private val pathResolver: suspend (File) -> String = DesktopShellPath::resolve,
    private val writableCachePathsProvider: (File) -> List<File> = { emptyList() },
    private val customAuthorizedPathsProvider: () -> List<File> = { emptyList() },
) : BackgroundCommandRunner {
    fun classifyShell(command: String): CommandSafetyDecision =
        ShellCommandSafetyClassifier.classifyShell(command, appDataDir = paths.dataDir.path)

    suspend fun execute(
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        onStarted: () -> Unit = {},
        onOutput: (ToolOutputStream, String) -> Unit = { _, _ -> },
        denyNetwork: Boolean = false,
        workspaceRoot: File = request.workingDirectory,
        policy: MacExecutionPolicy = MacExecutionPolicy.WORKSPACE_WRITE,
        onTerminalOutput: ((String) -> Unit)? = null,
        processGroupFile: File? = null,
        publishOutput: Boolean = true,
    ): BuiltinCommandOutput = withContext(Dispatchers.IO) {
        val limit = request.outputLimitOverride ?: 32_000
        require(limit >= 0 && request.timeoutSeconds > 0) { "超时必须大于零，输出上限不能为负数" }
        val scratch = Files.createTempDirectory(paths.cachesDir.toPath(), "s2-process-").toFile()
        val processRecord = processGroupFile?.let(::DesktopProcessRecord)
        try {
            val home = File(userHome.canonicalPathOrAbsolute())
            val cache = scratch.resolve("cache")
            Files.createDirectory(cache.toPath())
            val environment = buildMap {
                put("PATH", pathResolver(home))
                put("HOME", home.path)
                put("SHELL", "/bin/zsh")
                System.getProperty("user.name")?.takeIf(String::isNotBlank)?.let { put("USER", it) }
                put("TMPDIR", scratch.path)
                put("XDG_CACHE_HOME", cache.path)
                put("LANG", "en_US.UTF-8")
                put("INFINITY_WORKSPACE", workspaceRoot.canonicalPathOrAbsolute())
                put("INFINITY_SKILLS", userSkillsDir.canonicalPathOrAbsolute())
                putAll(request.environment)
            }
            val deniedPaths = listOf(
                paths.dataDir, paths.logsDir, paths.databaseFile.parentFile, paths.cachesDir.resolve("job-runs"),
                paths.dataDir.resolve("prefs"), paths.dataDir.resolve("preferences"),
                paths.dataDir.resolve("secret-index.json"),
            )
            val writable = if (policy == MacExecutionPolicy.WORKSPACE_WRITE) writableCachePathsProvider(home) else emptyList()
            val authorized = if (policy == MacExecutionPolicy.UNRESTRICTED_HOST) emptyList() else customAuthorizedPathsProvider()
            fun started() {
                control.started.complete(Unit)
                onStarted()
            }
            fun emit(stream: ToolOutputStream, text: String) {
                if (!publishOutput || text.isEmpty()) return
                onOutput(stream, text)
            }

            if (request.terminal) {
                currentCoroutineContext().ensureActive()
                MacPtySession.spawn(
                    request.argv, request.workingDirectory, tier = policy, environment = environment, userHome = home,
                    tempDir = scratch, extraDeniedReadPaths = deniedPaths, extraAllowedReadPaths = listOf(userSkillsDir),
                    extraWritablePaths = writable, customAuthorizedPaths = authorized, denyNetwork = denyNetwork,
                    appDataDir = paths.dataDir, inheritHostEnvironment = false, workspaceRoot = workspaceRoot,
                ).use { session ->
                    try {
                        processRecord?.record(session.processId)
                        runPty(session, request, control, limit, ::started,
                            { emit(ToolOutputStream.STDOUT, it) }, onTerminalOutput.takeIf { publishOutput })
                    } finally {
                        if (session.terminateGracefully()) processRecord?.clear()
                    }
                }
            } else {
                val transform = request.outputTransform
                val result = executor.execute(
                    request.argv, request.workingDirectory, policy, scratch,
                    request.timeoutSeconds * 1_000L, limit,
                    extraEnv = environment,
                    extraDeniedReadPaths = deniedPaths,
                    inheritEnvironment = false,
                    stdin = request.stdin,
                    onStarted = ::started,
                    onOutput = { error, output ->
                        val stream = if (error) ToolOutputStream.STDERR else ToolOutputStream.STDOUT
                        if (publishOutput) control.outputEvents?.invoke(stream, output)
                        emit(stream, output)
                    },
                    stopRequested = { control.stopRequested },
                    denyNetwork = denyNetwork,
                    workspaceRoot = workspaceRoot,
                    extraAllowedReadPaths = listOf(userSkillsDir),
                    appDataDir = paths.dataDir,
                    extraWritablePaths = writable,
                    customAuthorizedPaths = authorized,
                    onProcessStarted = { pid -> processRecord?.record(pid) },
                    onProcessCleaned = { processRecord?.clear() },
                    timeoutForElapsed = { elapsed -> timeoutBudget(request, control, elapsed) },
                    prepareOutput = transform?.let { filter ->
                        { error, text, final ->
                            val stream = if (error) ToolOutputStream.STDERR else ToolOutputStream.STDOUT
                            filter.accept(stream, text) + if (final) filter.finish(stream) else ""
                        }
                    },
                )
                BuiltinCommandOutput(
                    result.exitCode, result.timedOut,
                    transform?.snapshot?.invoke(result.stdout) ?: result.stdout,
                    transform?.snapshot?.invoke(result.stderr) ?: result.stderr,
                    result.stdoutLength, result.stderrLength, result.stdoutTruncated, result.stderrTruncated,
                    stoppedByUser = result.stopped, truncation = result.truncation,
                )
            }
        } finally {
            scratch.deleteRecursively()
        }
    }

    private suspend fun runPty(
        session: MacPtySession,
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        limit: Int,
        onStarted: () -> Unit,
        onOutput: (String) -> Unit,
        onTerminalOutput: ((String) -> Unit)?,
    ): BuiltinCommandOutput = coroutineScope {
        val stream = ToolOutputStream.STDOUT
        val transform = request.outputTransform
        val terminal = desktopCommandTerminalText(limit, transform)
        val eventTransform = transform?.normalized?.invoke()

        fun write(bytes: ByteArray, eof: Boolean) {
            if (!eof) {
                session.write(bytes)
            } else {
                val input = bytes + byteArrayOf(4)
                try { session.write(input) } finally { input.fill(0) }
            }
        }

        val chunk = ByteArray(8_192)
        val pending = ByteBuffer.allocate(chunk.size + 4)
        val chars = CharBuffer.allocate(chunk.size + 4)
        val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)

        fun publish(text: String) {
            val complete = terminal.accept(text) { event ->
                val safe = eventTransform?.accept?.invoke(stream, event) ?: event
                if (safe.isNotEmpty()) control.outputEvents?.invoke(stream, safe)
            }
            if (complete.isNotEmpty()) onOutput(complete)
            onTerminalOutput?.invoke(terminal.snapshot().stdout)
        }

        fun decode(final: Boolean) {
            pending.flip()
            decoder.decode(pending, chars, final)
            if (final) decoder.flush(chars)
            pending.compact()
            chars.flip()
            if (chars.hasRemaining()) {
                val text = chars.toString()
                publish(transform?.accept?.invoke(stream, text) ?: text)
            }
            chars.clear()
        }

        fun read(timeoutMs: Int): Int {
            val count = session.read(chunk, timeoutMs)
            if (count > 0) {
                pending.put(chunk, 0, count)
                decode(final = false)
            }
            return count
        }

        control.terminalText = CommandTerminalOutput(terminal::snapshot)
        control.inputBytes = ::write
        control.input = { text, eof ->
            val bytes = text.toByteArray(Charsets.UTF_8)
            try { write(bytes, eof) } finally { bytes.fill(0) }
        }
        val startedAt = System.nanoTime()
        val firstInput = request.stdin?.takeIf(String::isNotEmpty)?.let { text ->
            async(Dispatchers.IO) {
                val bytes = text.toByteArray(Charsets.UTF_8)
                try {
                    // 末行无换行时第一个 EOF 提交已缓冲字符，第二个 EOF 结束标准输入。
                    write(bytes, true)
                    if (!text.endsWith('\n') && !text.endsWith('\r')) write(byteArrayOf(4), false)
                } catch (failure: IOException) {
                    if (control.input != null && !control.stopRequested && session.pollExit() == Int.MIN_VALUE) throw failure
                } finally { bytes.fill(0) }
            }
        }
        var eof = false
        var stopped = false
        var timedOut = false
        var exit = Int.MIN_VALUE
        try {
            onStarted()
            while (true) {
                currentCoroutineContext().ensureActive()
                stopped = control.stopRequested
                exit = session.pollExit()
                val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
                timedOut = !stopped && exit == Int.MIN_VALUE && elapsed >= timeoutBudget(request, control, elapsed)
                if (stopped || timedOut || exit != Int.MIN_VALUE) break
                if (eof) delay(20) else eof = read(25) < 0
                val reply = terminal.takeReplies()
                if (reply.isNotEmpty()) {
                    try { session.write(reply.toByteArray(Charsets.UTF_8)) }
                    catch (failure: IOException) { if (session.pollExit() == Int.MIN_VALUE && !control.stopRequested) throw failure }
                }
            }
        } finally {
            control.input = null
            control.inputBytes = null
            session.terminateGracefully()
            firstInput?.cancel()
        }
        if (!eof) {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500)
            while (System.nanoTime() < deadline && read(25) > 0) Unit
        }
        decode(final = true)
        val rawTail = transform?.finish?.invoke(stream).orEmpty()
        if (rawTail.isNotEmpty()) publish(rawTail)
        eventTransform?.finish?.invoke(stream)?.takeIf(String::isNotEmpty)?.let { control.outputEvents?.invoke(stream, it) }
        val finalText = terminal.finish()
        if (finalText.isNotEmpty()) onOutput(finalText)
        val output = terminal.snapshot()
        onTerminalOutput?.invoke(output.stdout)
        output.copy(
            exitCode = if (stopped || timedOut) null else exit,
            timedOut = timedOut, stoppedByUser = stopped,
        )
    }

    private fun timeoutBudget(request: BuiltinCommandRequest, control: BuiltinCommandControl, elapsed: Long): Long {
        val threshold = control.yieldAfterSeconds
        if (threshold > 0 && !control.yielded.isCompleted && elapsed >= threshold * 1_000L) control.requestYield()
        return (control.timeoutSecondsOverride ?: request.timeoutSeconds) * 1_000L
    }

    suspend fun executeLogged(
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        logFile: File,
        processGroupFile: File,
        policy: MacExecutionPolicy,
        onStarted: () -> Unit = {},
        onOutput: ((ToolOutputStream, String) -> Unit)? = null,
        onTerminalOutput: ((String) -> Unit)? = null,
        workspaceRoot: File = request.workingDirectory,
    ): BuiltinCommandOutput = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        control.logStartedAtMillis = startedAt
        RotatingJobLog(logFile, startedAtMillis = startedAt).use { output ->
            execute(request, control, onStarted, { stream, chunk ->
                output.write(chunk.toByteArray(Charsets.UTF_8))
                onOutput?.invoke(stream, chunk)
            }, workspaceRoot = workspaceRoot, policy = policy, onTerminalOutput = onTerminalOutput, processGroupFile = processGroupFile)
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
    ): BuiltinCommandOutput {
        val policy = request.desktopSandboxMode?.let {
            val decision = classifyShell(request.argv.last())
            require(decision.verdict != CommandSafetyVerdict.BLOCKED_CATASTROPHIC) { "命令触及根目录保护规则" }
            shellPolicy(decision.verdict, it)
        } ?: MacExecutionPolicy.WORKSPACE_WRITE
        return executeLogged(request, control, logFile, processGroupFile, policy, onStarted,
            if (request.terminal && onTerminalOutput != null) null else onOutput, onTerminalOutput)
    }

    override suspend fun interruptBackground(processGroupFile: File): Boolean = withContext(Dispatchers.IO) {
        DesktopProcessRecord(processGroupFile).interrupt()
    }
}

private fun shellPolicy(verdict: CommandSafetyVerdict, sandboxMode: String?): MacExecutionPolicy = when (sandboxMode) {
    "unrestricted" -> MacExecutionPolicy.UNRESTRICTED_HOST
    "workspace_write" -> MacExecutionPolicy.WORKSPACE_WRITE
    null, "auto" -> if (verdict == CommandSafetyVerdict.SAFE_READ_ONLY)
        MacExecutionPolicy.READ_ONLY else MacExecutionPolicy.WORKSPACE_WRITE
    else -> throw IllegalArgumentException("沙箱模式必须是 auto、workspace_write 或 unrestricted")
}

/** 数字标识用于诊断，启动时间用于防止重启后向已复用的进程号发信号。 */
private class DesktopProcessRecord(private val file: File) {
    private val identityFile = File(file.path + ".identity")
    private var ownedId: Int? = null

    fun record(pid: Int) = synchronized(lock) {
        val start = ProcessHandle.of(pid.toLong()).orElse(null)?.info()?.startInstant()?.orElse(null)
        AtomicFileOps.writeTextAtomically(identityFile, "$pid ${start ?: "unknown"}\n")
        AtomicFileOps.writeTextAtomically(file, "$pid\n")
        ownedId = pid
    }

    fun clear() = synchronized(lock) {
        if (ownedId != null && file.takeIf(File::isFile)?.readText()?.trim()?.toIntOrNull() == ownedId) delete()
    }

    fun interrupt(): Boolean = synchronized(lock) {
        try {
            if (!file.exists()) return true
            val pid = file.readText().trim().toIntOrNull()?.takeIf { it > 0 } ?: return false
            val identity = identityFile.takeIf(File::isFile)?.readText()?.trim()?.split(' ') ?: return false
            val process = ProcessHandle.of(pid.toLong()).orElse(null) ?: return false
            val start = process.info().startInstant().orElse(null) ?: return false
            if (identity.size != 2 || identity[0] != pid.toString() || identity[1] != start.toString()) return false
            MacPtyBridge.load()
            val cleaned = MacPtyBridge.terminateProcessGroup(pid)
            if (cleaned) delete()
            cleaned
        } catch (_: IOException) {
            false
        }
    }

    private fun delete() {
        Files.deleteIfExists(file.toPath())
        Files.deleteIfExists(identityFile.toPath())
    }

    private companion object {
        val lock = Any()
    }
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
    private val redactor: SecretOutputRedactor = SecretOutputRedactor(vault),
) : BuiltinExecService {
    override val pipAvailable = false
    override suspend fun runModeForSession(sessionId: String?) = sessionId?.let { mode(it) }

    override suspend fun runShell(
        workspaceRootUuid: String, sessionId: String?, command: String, stdin: String?, timeoutSeconds: Int,
        live: ToolLiveOutputSink, expectedMode: SessionRunMode?, attachment: CommandAttachment?, capture: SecretCapture?,
    ): CommandToolResult = runShell(
        workspaceRootUuid, sessionId, command, stdin, timeoutSeconds, live, expectedMode, attachment, capture,
        sandboxMode = null, escalationReason = null,
    )

    override suspend fun runShell(
        workspaceRootUuid: String, sessionId: String?, command: String, stdin: String?, timeoutSeconds: Int,
        live: ToolLiveOutputSink, expectedMode: SessionRunMode?, attachment: CommandAttachment?, capture: SecretCapture?,
        sandboxMode: String?, escalationReason: String?,
    ): CommandToolResult {
        val verdict = runner.classifyShell(command)
        if (verdict.verdict == CommandSafetyVerdict.BLOCKED_CATASTROPHIC) return blocked()
        return execute(
            sessionId, expectedMode, listOf("/bin/zsh", "-f", "-c", command), stdin, timeoutSeconds, live, attachment, capture,
            terminal = capture == null && stdin == null, policy = shellPolicy(verdict.verdict, sandboxMode),
        )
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
                require(ShellCommandSafetyClassifier.classifyPython(source).verdict != CommandSafetyVerdict.BLOCKED_CATASTROPHIC) { "命令触及根目录保护规则" }
                pythonCommand(source)
            } else {
                require(runner.classifyShell(source).verdict != CommandSafetyVerdict.BLOCKED_CATASTROPHIC) { "命令触及根目录保护规则" }
                listOf("/bin/zsh", "-f", "-c", source)
            }
            else -> throw IllegalArgumentException("此执行模式在桌面端不可用")
        }
        val shell = kind == BackgroundJobRunner.SHELL && !location.pythonSource
        return PreparedBackgroundCommand(BuiltinCommandRequest(
            argv, location.commandDirectory, emptyMap(), stdin, minutes * 60,
            terminal = shell, desktopSandboxMode = "auto".takeIf { shell },
        ))
    }

    private suspend fun execute(
        sessionId: String?, expected: SessionRunMode?, argv: List<String>, stdin: String?, timeout: Int,
        live: ToolLiveOutputSink, attachment: CommandAttachment?, capture: SecretCapture?, cwd: String? = null,
        gitArguments: List<String>? = null,
        terminal: Boolean = false,
        policy: MacExecutionPolicy = MacExecutionPolicy.WORKSPACE_WRITE,
    ): CommandToolResult {
        if (sessionId == null || runModeForSession(sessionId) != SessionRunMode.BUILTIN ||
            expected != null && expected != SessionRunMode.BUILTIN) {
            return CommandToolResult(errorCode = "EXEC_MODE_CHANGED", guidance = "当前会话未启用内置执行模式。")
        }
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
            attachment?.onDirectory?.invoke(directory)
            val request = if (gitArguments == null) BuiltinCommandRequest(
                argv, directory, secrets, stdin, timeout, terminal = terminal,
                outputLimitOverride = capture?.let { SecretIoLimits.MAX_SECRET_BYTES + 2 },
                outputTransform = if (capture == null) secretCommandOutput(sessionId, redactor) else null,
            )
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
            val replace: ((String) -> Unit)? = if (terminal) ({ text -> sink.replace(ToolOutputStream.STDOUT, text) }) else null
            val result = when {
                capture != null -> runner.execute(request, control, workspaceRoot = workspace, policy = policy, publishOutput = false)
                attachment != null -> runner.executeLogged(
                    request, control, attachment.logFile, attachment.processGroupFile, policy,
                    onOutput = if (terminal) null else sink::emit, onTerminalOutput = replace, workspaceRoot = workspace,
                )
                else -> runner.execute(
                    request, control, onOutput = if (terminal) ({ _, _ -> }) else sink::emit,
                    workspaceRoot = workspace, policy = policy, onTerminalOutput = replace,
                )
            }
            val rawResult = CommandToolResult(
                errorCode = if (result.stoppedByUser) "EXEC_STOPPED" else null,
                exitCode = result.exitCode, timedOut = result.timedOut,
                stdout = result.stdout, stderr = if (capture == null) result.stderr else "",
                stdoutOriginalLength = result.stdoutOriginalLength,
                stderrOriginalLength = result.stderrOriginalLength.takeIf { capture == null },
                stdoutTruncated = result.stdoutTruncated, stderrTruncated = capture == null && result.stderrTruncated,
                removedWhenTruncated = result.truncation,
                backendFields = buildJsonObject { if (terminal) put("stderr_merged", true) },
            )
            return if (capture == null) rawResult.copy(
                stdout = redactor.redact(sessionId, rawResult.stdout),
                stderr = redactor.redact(sessionId, rawResult.stderr),
            ) else capture.complete(sessionId, vault, rawResult) { file ->
                readCaptureFile(workspace, file, policy, timeout)
            }
        } catch (failure: HostToolException) {
            return CommandToolResult(errorCode = failure.code, guidance = failure.message)
        } catch (_: IOException) {
            return CommandToolResult(errorCode = "EXEC_START_FAILED", guidance = "无法在工作区沙箱中启动命令。")
        } finally {
            try { redactor.finish(sink) } finally { releaseSecrets() }
        }
    }

    private suspend fun readCaptureFile(workspace: File, path: String, policy: MacExecutionPolicy, timeout: Int): ByteArray =
        withContext(Dispatchers.IO) {
            val requested = File(path)
            val file = (if (requested.isAbsolute) requested else workspace.resolve(requested)).canonicalFile
            require(requested.isAbsolute || file.toPath().startsWith(workspace.toPath())) { "保密文件相对路径越出工作区" }
            val byteLimit = SecretIoLimits.MAX_SECRET_BYTES + 1
            // 在同一档沙箱内有界读取，保留二进制内容并沿用应用数据与凭据目录的读权限。
            val command = "setopt PIPE_FAIL; test -f \"\$1\" && /usr/bin/head -c $byteLimit < \"\$1\" | /usr/bin/base64"
            val result = runner.execute(
                BuiltinCommandRequest(
                    listOf("/bin/zsh", "-f", "-c", command, "zsh", file.path), workspace, emptyMap(),
                    timeoutSeconds = timeout, outputLimitOverride = byteLimit * 2,
                ),
                BuiltinCommandControl(), workspaceRoot = workspace, policy = policy, denyNetwork = true, publishOutput = false,
            )
            require(result.exitCode == 0 && !result.stdoutTruncated) { "无法读取待捕获文件" }
            Base64.getMimeDecoder().decode(result.stdout)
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
