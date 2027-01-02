package com.promenar.infinity.data.exec

import com.promenar.infinity.domain.capability.PluginPayload
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.data.secret.SecretOutputRedactor
import com.promenar.infinity.data.secret.SecretCapture
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.data.git.remote.GitRemoteSessions
import com.promenar.infinity.data.linux.LinuxResourceGovernor
import com.promenar.infinity.domain.linux.LinuxLaunchSpec
import com.promenar.infinity.data.git.remote.GitRemoteLease
import com.promenar.infinity.domain.tool.GitExecArguments
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import com.promenar.infinity.data.git.remote.LinuxGitEnvironment
import com.promenar.infinity.data.linux.commandRequest
import com.promenar.infinity.data.linux.MIB
import com.promenar.infinity.data.repository.WorkspaceChangeReport
import com.promenar.infinity.data.repository.WorkspaceCommandHost
import com.promenar.infinity.data.repository.WorkspaceCommandOutcome
import com.promenar.infinity.data.repository.isGitInternalWorkspacePath
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspaceResolver
import com.promenar.infinity.domain.tool.CommandSafetyVerdict
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.CommandTruncation
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.domain.linux.LinuxRuntime
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.linux.LinuxPackageProvenance
import com.promenar.infinity.domain.linux.LinuxUnavailableException
import com.promenar.infinity.domain.storage.ExternalMount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * 内置执行后端：命令以 Infinity Deck uid 直接在会话工作区物理根内运行。内置模式的私有工作区期间持有工作区写锁，结束后对账索引；Linux 模式在结束后合并调度私有根对账；
 * 自选目录工作区不进 Room，直接在该目录运行，不持锁、不对账，结果不含 `workspace_changes`。
 * 命令可读写应用私有目录并访问网络，不构成隔离；调用方按执行模式审批。
 * 运行期间经 [keepAlive] 持有唤醒锁与前台服务通知，通知的停止按钮结束整个进程组并返回 `EXEC_STOPPED`。
 */
private class AndroidBuiltinExecService(
    private val workspace: WorkspaceCommandHost,
    private val runner: BuiltinCommandRunner,
    private val environment: BuiltinExecEnvironment,
    private val shell: String = "/system/bin/sh",
    private val unavailablePythonAbi: () -> String = { "unknown" },
    private val keepAlive: ExecKeepAlive = NoExecKeepAlive,
    private val wallClockMillis: () -> Long = System::currentTimeMillis,
    /** 会话当前工作区；默认一律为私有工作区。 */
    private val sessionWorkspace: suspend (sessionId: String?) -> SessionWorkspace = { SessionWorkspace.Private },
    /** 内置 git 的远端认证作用域：每条命令签发一次性 nonce，命令结束（含超时、取消、异常）即吊销。 */
    private val gitRemote: GitRemoteSessions = GitRemoteSessions.None,
    private val runtimeDataMonitor: RuntimeDataMonitor? = null,
    private val linuxRuntime: LinuxRuntime? = null,
    linuxProvenance: LinuxPackageProvenance? = null,
    private val visibleMounts: suspend (String) -> List<ExternalMount> = { emptyList() },
    private val sessionTitle: suspend (String) -> String? = { null },
    private val sessionMode: suspend (String?) -> SessionRunMode? = { SessionRunMode.BUILTIN },
    private val sessionHome: suspend (String) -> File? = { null },
    private val requestSessionHomeReconcile: (String) -> Unit = {},
    private val beginSessionMutation: suspend (String, File) -> (suspend () -> Unit) = { _, _ -> {} },
    private val messages: RunModeMessages = RunModeMessages(),
    /** 分支保留创建 worktree 时的父挂载；解析失败须抛出异常，null 只表示普通会话。 */
    private val linuxLaunchBinding: suspend (sessionId: String) -> com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace? = { null },
    private val wakeInbox: suspend (String) -> File? = { null },
    private val vault: SessionSecretVault? = null,
    redactor: SecretOutputRedactor? = null,
    private val hostBridge: HostToolBridgeServer? = null,
    private val hostGit: GitHostBroker? = null,
    private val invalidateGit: (String) -> Unit = {},
) : BuiltinExecService {
    private val redactor = redactor ?: vault?.let(::SecretOutputRedactor)
    override suspend fun runModeForSession(sessionId: String?): SessionRunMode? = sessionMode(sessionId)

    override val builtinPtyAvailable: Boolean get() = environment.builtinPtyAvailable
    override val pipAvailable: Boolean get() = environment.pipAvailable
    private val packageProvenance = LinuxExecProvenance(linuxProvenance)

    private suspend fun linuxSpec(root: File, kind: String, sessionId: String?, source: String,
                                  expectedWorkspace: SessionWorkspace?, workspacePython: Boolean = false): LinuxLaunchSpec {
        val system = environment.forWorkspace(root, kind)
        // 私有主工作区直接复用已解析的根；Linux 命令不等待全量索引扫描。
        val home = if (kind == SessionWorkspaceResolver.KIND_PRIVATE) root else sessionId?.let { sessionHome(it) }
            ?: throw IllegalStateException("会话专用空间不可用")
        val launchBinding = sessionId?.let { linuxLaunchBinding(it) }
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId, path = root.canonicalPath)
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId, path = home.canonicalPath)
        launchBinding?.let { com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId, path = it.baseRoot.canonicalPath) }
        val selected = if (launchBinding == null) sessionWorkspace(sessionId) else null
        if (selected is SessionWorkspace.Unavailable || selected is SessionWorkspace.Directory && selected.root.canonicalFile != root.canonicalFile ||
            launchBinding == null && expectedWorkspace != null && selected != expectedWorkspace) {
            throw SecurityException("会话工作区正在变化，请重新执行文件操作")
        }
        val workspaceDirectory = (selected as? SessionWorkspace.Directory)?.takeIf {
            it.kind == com.promenar.infinity.data.local.db.entity.WorkspaceEntity.KIND_LINUX_HOME
        }?.let { com.promenar.infinity.data.workspace.LinuxWorkspaceLocation.workingDirectory(it.workspace) }
        return linuxExecSpec(source, root, kind, sessionId?.let { visibleMounts(it) }.orEmpty(), File(system.getValue("INFINITY_SKILLS")), home, launchBinding, workspaceDirectory,
            wakeInbox = sessionId?.let { wakeInbox(it) }, workspacePython = workspacePython)
    }

    /** Git 与宿主工具租约在工作区结束对账前关闭。 */
    private suspend fun linuxRequest(root: File, kind: String, sessionId: String?, source: String, stdin: String?, seconds: Int, expectedWorkspace: SessionWorkspace? = null,
                                     job: HostToolJob? = null): Pair<BuiltinCommandRequest, File?> = withContext(Dispatchers.IO) {
        val runtime = checkNotNull(linuxRuntime)
        val spec = linuxSpec(root, kind, sessionId, source, expectedWorkspace, workspacePython = job?.workspacePython == true)
        if (job != null && hostBridge?.available == true) {
            job.bridge = hostBridge.tryOpenJobLease({ HostToolPathTranslator.forLinux(spec, runtime.paths.rootfs) },
                job.git.environment, LinuxResourceGovernor.system.budget())
        }
        val gitEnvironment = job?.let { LinuxGitEnvironment.from(it.git.environment) }.orEmpty()
        val launch = runtime.prepareLaunch(spec.copy(environment = spec.environment + gitEnvironment + job?.bridge?.environment.orEmpty()))
        launch.commandRequest(seconds, stdin, terminal = true) to spec.sessionHome
    }

    private suspend fun builtinEnvironment(base: Map<String, String>, root: File, sessionId: String?, job: HostToolJob, secrets: Map<String, String>): Map<String, String> {
        val builtin = withContext(Dispatchers.IO) {
            job.plugins = environment.openPlugins()
            val paths = job.plugins.fold(base) { current, plugin -> plugin.environment(current) }
            if (job.workspacePython) paths.withWorkspacePython(root) else paths
        }
        val merged = builtin + job.git.environment + secrets.filterKeys { !it.startsWith("INFINITY_TOOL_BRIDGE_") }
        if (hostBridge?.available != true || !environment.gitAvailable) return merged
        val roots = builtinGitRoots(root, sessionId)
        val bridge = hostBridge.tryOpenJobLease({ HostToolPathTranslator.forHost(roots) }, job.git.environment,
            LinuxResourceGovernor.system.budget(), builtin = true) ?: return merged
        job.bridge = bridge
        return merged + bridge.environment + ("PATH" to "${checkNotNull(bridge.builtinBin).absolutePath}:${builtin.getValue("PATH")}")
    }

    private suspend fun builtinGitRoots(root: File, sessionId: String?): List<File> {
        val visible = sessionId?.let { visibleMounts(it) }.orEmpty().mapNotNull { mount ->
            com.promenar.infinity.data.storage.ExternalMountPaths.commandAccess(mount).realPath?.let(::File)
        }
        return listOf(root) + listOfNotNull(sessionId?.let { sessionHome(it) }) + visible
    }

    private class HostToolJob(val git: GitRemoteLease, verdict: CommandSafetyVerdict?) : Closeable {
        // 免审批的只读命令不能因新增模块搜索路径而运行工作区代码。
        val workspacePython = verdict == CommandSafetyVerdict.REQUIRES_APPROVAL
        var bridge: HostToolBridgeServer.JobLease? = null
        var plugins: List<PluginPayload> = emptyList()
        private val closed = AtomicBoolean()

        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            try {
                plugins.forEach { it.close() }
            } finally {
                try { bridge?.close() } finally { git.close() }
            }
        }
    }

    private suspend fun openGitLease(): GitRemoteLease = try { gitRemote.open() }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { GitRemoteSessions.None.open() }


    override suspend fun runGit(
        workspaceRootUuid: String,
        sessionId: String,
        arguments: GitExecArguments,
        expectedMode: SessionRunMode,
        live: ToolLiveOutputSink,
        attachment: LinuxExecAttachment?,
    ): CommandToolResult {
        val broker = hostGit ?: return CommandToolResult(errorCode = "TOOL_UNAVAILABLE", guidance = "该渠道没有原生 Git。")
        if (sessionMode(sessionId) != expectedMode) return modeChanged()
        if (expectedMode == SessionRunMode.LINUX && linuxRuntime?.state?.value !is com.promenar.infinity.domain.linux.LinuxRuntimeState.Ready) {
            return linuxUnavailable()
        }
        try {
            return execute(workspaceRootUuid, sessionId, arguments.timeoutSeconds, ExecRunKind.SHELL, "git", live,
                attachment = attachment, directGit = true) { root, kind, git ->
                withContext(Dispatchers.IO) {
                    val spec = if (expectedMode == SessionRunMode.LINUX) linuxSpec(root, kind, sessionId, "", null) else null
                    val translator = if (spec == null) {
                        HostToolPathTranslator.forHost(builtinGitRoots(root, sessionId))
                    } else HostToolPathTranslator.forLinux(spec, checkNotNull(linuxRuntime).paths.rootfs)
                    val cwd = gitWorkingDirectory(root, spec, arguments.cwd)
                    broker.request(translator, cwd, arguments.args, git.environment, LinuxResourceGovernor.system.budget(), arguments.timeoutSeconds)
                }
            }
        } finally {
            invalidateGit(sessionId)
        }
    }

    override suspend fun runShell(
        workspaceRootUuid: String,
        sessionId: String?,
        command: String,
        stdin: String?,
        timeoutSeconds: Int,
        live: ToolLiveOutputSink,
        expectedMode: SessionRunMode?,
        attachment: LinuxExecAttachment?,
        capture: SecretCapture?,
    ): CommandToolResult {
        val mode = sessionMode(sessionId) ?: return modeRequired()
        if (expectedMode != null && mode != expectedMode) return modeChanged()
        val interactive = attachment?.interactive == true
        if (interactive && (stdin != null || capture != null)) return CommandToolResult(
            errorCode = "EXEC_INVALID_ARGUMENTS", guidance = "交互命令不能同时传 stdin 或 capture_secret。")
        if (interactive && mode == SessionRunMode.BUILTIN && !builtinPtyAvailable) return CommandToolResult(
            errorCode = "EXEC_PTY_UNAVAILABLE", guidance = "当前安装包没有可用的本机交互终端。")
        val decision = com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.classifyShell(
            command,
            appDataDir = runtimeDataMonitor?.dataDirectoryPath,
            usesLinux = mode == SessionRunMode.LINUX,
        )
        if (decision.verdict == com.promenar.infinity.domain.tool.CommandSafetyVerdict.BLOCKED_CATASTROPHIC) {
            return catastrophicBlocked(decision)
        }
        return execute(workspaceRootUuid, sessionId, timeoutSeconds, if (mode == SessionRunMode.LINUX) ExecRunKind.LINUX else ExecRunKind.SHELL,
            command, live, stdin, attachment, capture, verdict = decision.verdict) { root, kind, _ ->
            BuiltinCommandRequest(
                argv = listOf(shell, "-c", environment.shellPrelude() + "\n__infinity_command=\"\$1\"; shift; eval \"\$__infinity_command\"", "sh", command),
                workingDirectory = root,
                environment = environment.forWorkspace(root, kind),
                stdin = stdin,
                timeoutSeconds = timeoutSeconds,
                terminal = interactive,
            )
        }
    }

    override suspend fun runPython(
        workspaceRootUuid: String,
        sessionId: String?,
        code: String,
        stdin: String?,
        timeoutSeconds: Int,
        live: ToolLiveOutputSink,
        expectedMode: SessionRunMode?,
        capture: SecretCapture?,
        attachment: LinuxExecAttachment?,
    ): CommandToolResult {
        val mode = sessionMode(sessionId)
        if (expectedMode != null && mode != expectedMode) return modeChanged()
        val decision = com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.classifyPython(
            code,
            appDataDir = runtimeDataMonitor?.dataDirectoryPath,
        )
        if (decision.verdict == com.promenar.infinity.domain.tool.CommandSafetyVerdict.BLOCKED_CATASTROPHIC) {
            return catastrophicBlocked(decision)
        }
        when (mode) {
            null -> return modeRequired()
            SessionRunMode.LINUX -> return execute(workspaceRootUuid, sessionId, timeoutSeconds, ExecRunKind.LINUX,
                code, live, stdin = stdin, attachment = attachment, capture = capture, linuxSource = linuxPythonCommand(code),
                verdict = decision.verdict) { _, _, _ ->
                error("Linux Python 使用 guest 启动路径")
            }
            SessionRunMode.BUILTIN -> Unit
        }
        if (!environment.pythonAvailable) {
            return CommandToolResult(
                errorCode = "EXEC_PYTHON_UNAVAILABLE",
                guidance = "当前设备 ABI（${unavailablePythonAbi()}）没有内置 Python，内置 Python 只随 arm64-v8a 发行；" +
                    "请改用 termux_exec 或 ssh_exec。shell_exec 仍可使用系统命令。",
            )
        }
        return execute(workspaceRootUuid, sessionId, timeoutSeconds, ExecRunKind.PYTHON, code, live,
            stdin = stdin, attachment = attachment, capture = capture, verdict = decision.verdict) { root, kind, _ ->
            BuiltinCommandRequest(
                argv = listOf(environment.pythonLauncher.path, "-c", code),
                workingDirectory = root,
                environment = environment.forPython(root, kind),
                stdin = stdin,
                timeoutSeconds = timeoutSeconds,
            )
        }
    }

    /** 后台工作区与生命周期由 BackgroundJobManager 接管，仅共享运行环境和 git 认证租约。 */
    override suspend fun prepareBackgroundCommand(
        kind: com.promenar.infinity.domain.jobs.BackgroundJobRunner,
        source: String,
        stdin: String?,
        location: com.promenar.infinity.data.jobs.BackgroundJobLocation,
        minutes: Int,
        sessionId: String?,
    ): com.promenar.infinity.data.jobs.PreparedBackgroundCommand {
        val resolvedSessionId = sessionId ?: location.sessionId
        val linux = kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.LINUX ||
            kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON && sessionMode(resolvedSessionId) == SessionRunMode.LINUX
        if (location.interactive) {
            require(!location.pythonSource && kind != com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON && stdin == null) {
                "交互模式仅支持未传 stdin 的 shell 命令。"
            }
            require(linux || builtinPtyAvailable) { "当前安装包没有可用的本机交互终端。" }
        }
        val bgDecision = if (kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON || location.pythonSource) {
            com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.classifyPython(source, appDataDir = runtimeDataMonitor?.dataDirectoryPath)
        } else {
            com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.classifyShell(source, appDataDir = runtimeDataMonitor?.dataDirectoryPath, usesLinux = linux)
        }
        if (bgDecision.verdict == com.promenar.infinity.domain.tool.CommandSafetyVerdict.BLOCKED_CATASTROPHIC) {
            throw SecurityException("${com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.ERROR_CODE}: ${com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.blockedGuidance(bgDecision)}")
        }
        if (kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON && !linux && !environment.pythonAvailable) {
            throw IllegalArgumentException("当前设备没有内置 Python，请改用 termux_exec 或 ssh_exec。")
        }
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = resolvedSessionId, path = location.commandDirectory.canonicalPath)
        val root = location.commandDirectory
        val workspaceKind = location.workspaceKind
        val secrets = resolvedSessionId?.let { vault?.environment(it, source) }.orEmpty()
        val job = HostToolJob(openGitLease(), bgDecision.verdict)
        return try {
            if (linux) {
                val runtime = linuxRuntime
                if (runtime == null || runtime.state.value !is com.promenar.infinity.domain.linux.LinuxRuntimeState.Ready) {
                    throw LinuxUnavailableException(runtime?.state?.value ?: com.promenar.infinity.domain.linux.LinuxRuntimeState.NotInstalled(0))
                }
                val launchSource = if (kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON || location.pythonSource) linuxPythonCommand(source) else source
                val (request, home) = linuxRequest(root, workspaceKind, resolvedSessionId, launchSource, stdin, minutes * 60, job = job)
                val command = request.copy(environment = linuxCommandEnvironment(request.environment, job.git.environment, secrets))
                val title = titleOrNull(resolvedSessionId)
                val before = packageProvenance.before()
                val finish = beginLinuxMutation(root, home, resolvedSessionId, longRunning = true)
                val closed = AtomicBoolean()
                val close: suspend () -> Unit = {
                    if (closed.compareAndSet(false, true)) {
                        try { job.close() } finally {
                            try { finish() } finally { resolvedSessionId?.let(requestSessionHomeReconcile) }
                        }
                    }
                }
                return com.promenar.infinity.data.jobs.PreparedBackgroundCommand(
                    command,
                    close = close,
                    afterRun = {
                        try {
                            try { job.close() } finally { packageProvenance.after(before, resolvedSessionId, title) }
                        } finally { close() }
                    },
                )
            }
            val python = kind == com.promenar.infinity.domain.jobs.BackgroundJobRunner.PYTHON
            val argv = if (python) listOf(environment.pythonLauncher.path, "-c", source)
                else listOf(shell, "-c", environment.shellPrelude() + "\n__infinity_command=\"\$1\"; shift; eval \"\$__infinity_command\"", "sh", source)
            com.promenar.infinity.data.jobs.PreparedBackgroundCommand(
                BuiltinCommandRequest(argv, root, builtinEnvironment(
                    if (python) environment.forPython(root, workspaceKind) else environment.forWorkspace(root, workspaceKind),
                    root, resolvedSessionId, job, secrets,
                ), stdin, minutes * 60, terminal = location.interactive),
                job::close,
                afterRun = job::close,
            )
        } catch (failure: Throwable) { job.close(); throw failure }
    }

    private suspend fun beginLinuxMutation(root: File, home: File?, sessionId: String?, longRunning: Boolean): suspend () -> Unit =
        com.promenar.infinity.data.repository.WorkspaceExternalMutationCoordinator.beginLinuxCommand(root, home, longRunning) {
            if (home != null && sessionId != null) beginSessionMutation(sessionId, home) else ({})
        }

    private suspend fun titleOrNull(sessionId: String?): String? = withContext(Dispatchers.IO) {
        try { sessionId?.let { sessionTitle(it) } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null }
    }

    private suspend fun execute(
        workspaceRootUuid: String,
        sessionId: String?,
        timeoutSeconds: Int,
        kind: ExecRunKind,
        source: String,
        live: ToolLiveOutputSink,
        stdin: String? = null,
        attachment: LinuxExecAttachment? = null,
        capture: SecretCapture? = null,
        linuxSource: String? = null,
        directGit: Boolean = false,
        verdict: CommandSafetyVerdict? = null,
        request: suspend (File, String, GitRemoteLease) -> BuiltinCommandRequest,
    ): CommandToolResult {
        if (capture != null && (vault == null || sessionId == null)) return CommandToolResult(errorCode = "SECRET_VAULT_UNAVAILABLE", guidance = "本会话保密库不可用，命令未执行。")
        val runtime = when {
            directGit -> "native-git"
            kind == ExecRunKind.LINUX -> "linux"
            else -> "system"
        }
        val secrets = try { sessionId?.let { vault?.environment(it, source) }.orEmpty() }
        catch (_: IllegalStateException) { return CommandToolResult(errorCode = "SECRET_SLOT_UNAVAILABLE", guidance = "引用的保密槽位已销毁或不能作为环境变量，命令未执行。") }
        val releaseSecrets = retainSecretEnvironment(sessionId, secrets, redactor)
        var releaseProxySecrets: () -> Unit = {}
        var releaseBridgeSecrets: () -> Unit = {}
        try {
        val safeLive = if (capture != null) ToolLiveOutputSink.None else live
        fun executionFields() = buildJsonObject { put("runtime", runtime); if (kind == ExecRunKind.LINUX || attachment?.interactive == true) put("stderr_merged", capture == null) }
        if (kind == ExecRunKind.LINUX && linuxRuntime?.state?.value !is com.promenar.infinity.domain.linux.LinuxRuntimeState.Ready) {
            return linuxUnavailable()
        }
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(rootId = workspaceRootUuid, sessionId = sessionId)
        val target = sessionWorkspace(sessionId)
        if (target is SessionWorkspace.Unavailable) {
            return CommandToolResult(
                errorCode = "EXEC_WORKSPACE_UNAVAILABLE",
                guidance = "会话的自选工作区不可用（${target.reason}），命令不会改在会话私有工作区运行；请检查目录与授权，或在会话设置中更换工作区。",
                backendFields = executionFields(),
            )
        }
        val directory = target as? SessionWorkspace.Directory
        com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(rootId = workspaceRootUuid, sessionId = sessionId, path = directory?.root?.canonicalPath)
        val workspaceKind = SessionWorkspaceResolver.kindOf(target)
        var physicalRoot: File? = null
        val control = attachment?.control ?: BuiltinCommandControl()
        safeLive.onStop(control::requestStop)
        val run = ExecRunInfo(UUID.randomUUID().toString(), kind, ExecRunInfo.summarize(source), timeoutSeconds, wallClockMillis())
        // 代理不可用时命令照常执行，内置 git 退回直连。
        val job = HostToolJob(openGitLease(), verdict)
        var runtimeFields = JsonObject(emptyMap())
        suspend fun runCommand(root: File): BuiltinCommandOutput {
            attachment?.onDirectory?.invoke(root)
            val (base, home) = if (kind == ExecRunKind.LINUX) {
                linuxRequest(root, workspaceKind, sessionId, linuxSource ?: source, stdin, timeoutSeconds, target, job)
            } else request(root, workspaceKind, job.git) to null
            if (kind == ExecRunKind.LINUX) {
                releaseProxySecrets()
                releaseProxySecrets = retainSecretEnvironment(sessionId, builtInProxyOutputSecrets(base.environment), redactor)
            }
            val commandEnvironment = when {
                directGit -> base.environment
                kind == ExecRunKind.LINUX -> linuxCommandEnvironment(base.environment, job.git.environment, secrets)
                else -> withContext(Dispatchers.IO) { builtinEnvironment(base.environment, root, sessionId, job, secrets) }
            }
            releaseBridgeSecrets = retainSecretEnvironment(sessionId, job.git.environment.filterKeys {
                it == com.promenar.infinity.data.git.remote.GitRemoteBroker.ENV_NONCE
            } + job.bridge?.environment.orEmpty().filterKeys { it == com.promenar.infinity.data.linux.LinuxToolBridgeConfig.ENV_NONCE }, redactor)
            val commandRequest = base.copy(environment = commandEnvironment,
                terminal = base.terminal && capture == null,
                outputLimitOverride = if (capture != null) SecretIoLimits.MAX_SECRET_BYTES + 1 else null,
                outputTransform = if (capture == null && sessionId != null && redactor != null) secretCommandOutput(sessionId, redactor) else null)
            val linux = runtime == "linux"
            val title = if (linux) titleOrNull(sessionId) else null
            val packagesBefore = if (linux) packageProvenance.before() else null
            var before: RuntimeDataMonitor.Snapshot? = null
            val finishMutation = if (linux) beginLinuxMutation(root, home, sessionId, longRunning = false) else null
            try {
                before = runtimeDataMonitor?.capture()
                if (commandRequest.terminal) return runner.runTerminal(commandRequest, control,
                    onTerminalOutput = { safeLive.replace(ToolOutputStream.STDOUT, if (linux) redactLinuxHostRoot(it, root) else it) },
                    processGroupFile = attachment?.processGroupFile, terminalLog = attachment?.logFile)
                if (attachment != null && capture == null) {
                    return com.promenar.infinity.data.jobs.RotatingJobLog(attachment.logFile,
                        startedAtMillis = control.logStartedAtMillis ?: wallClockMillis()).use { log ->
                        runner.runAttached(commandRequest, control, attachment.processGroupFile) { stream, text ->
                            log.write(text.toByteArray(Charsets.UTF_8))
                            control.outputEvents?.invoke(stream, text)
                            safeLive.emit(stream, text)
                        }
                    }
                }
                if (safeLive === ToolLiveOutputSink.None) return runner.runAttached(commandRequest, control, attachment?.processGroupFile)
                return runner.run(commandRequest, control, safeLive::emit)
            } finally {
                if (linux) {
                    try {
                        try { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { job.close() } }
                        finally { packageProvenance.after(packagesBefore, sessionId, title) }
                    }
                    finally {
                        try {
                            withContext(kotlinx.coroutines.NonCancellable) {
                                finishMutation?.invoke()
                            }
                        } finally {
                            if (sessionId != null && attachment == null) requestSessionHomeReconcile(sessionId)
                        }
                    }
                } else withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { job.close() }
                val snapshot = before
                if (snapshot != null && runtimeDataMonitor != null) runtimeFields = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    runtimeDataMonitor.changesSince(snapshot)
                }
            }
        }
        suspend fun runInWorkspace(): WorkspaceCommandOutcome<BuiltinCommandOutput?> =
            if (directory != null || kind == ExecRunKind.LINUX) {
                val root = directory?.root ?: sessionId?.let { sessionHome(it) }
                    ?: throw IllegalStateException("会话专用空间不可用")
                physicalRoot = root
                val output = try { runCommand(root) } catch (_: IOException) { null }
                WorkspaceCommandOutcome(output, changes = null)
            } else workspace.runCommandInWorkspace(workspaceRootUuid, sessionId) { root ->
                physicalRoot = root
                try { runCommand(root) } catch (_: IOException) { null }
            }
        val held = try {
            val managedForeground = attachment?.foregroundState
            if (managedForeground != null) {
                ExecHeld(runInWorkspace(), managedForeground)
            } else keepAlive.hold(run, control::requestStop) {
                val yieldHandle = attachment?.control?.yielded?.invokeOnCompletion { cause ->
                    if (cause == null) {
                        keepAlive.update(run.id) { it.copy(background = true, timeoutSeconds = control.yieldedTimeoutSeconds) }
                    }
                }
                try { runInWorkspace() } finally { yieldHandle?.dispose() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: LinuxUnavailableException) {
            return linuxUnavailable()
        } catch (denied: HostToolException) {
            return CommandToolResult(errorCode = denied.code, guidance = denied.message, backendFields = executionFields())
        } catch (_: SecurityException) {
            return CommandToolResult(
                errorCode = "EXEC_WORKSPACE_UNAVAILABLE",
                guidance = "会话工作区不可用或正在被删除；请确认会话仍存在后重试。",
                backendFields = JsonObject(runtimeFields + executionFields()),
            )
        } catch (_: IllegalStateException) {
            return CommandToolResult(
                errorCode = "EXEC_WORKSPACE_UNAVAILABLE",
                guidance = "会话工作区当前不可修改（可能有尚未恢复的文件操作）；稍后重试，或先用文件工具确认工作区状态。",
                backendFields = JsonObject(runtimeFields + executionFields()),
            )
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { job.close() }
        }
        val outcome = held.value
        val fields = JsonObject((if (directory != null) BuiltinExecService.directoryFields(workspaceKind) else BuiltinExecService.workspaceFields(outcome.changes)) + runtimeFields + executionFields())
        val output = outcome.value ?: return CommandToolResult(
            errorCode = "EXEC_START_FAILED",
            guidance = if (kind == ExecRunKind.LINUX) messages(RunModeMessage.LINUX_UNAVAILABLE) else "无法启动命令进程；请确认设备上的 /system/bin/sh 与 setsid 可用。",
            backendFields = fields,
        )
        val root = checkNotNull(physicalRoot)
        val settled = if (kind == ExecRunKind.LINUX) "会话私有索引已安排后台整理。" else if (directory != null) "自选工作区不做对账，可用 git status 查看改动。" else "工作区已按当前磁盘状态对账。"
        val processFailure = output.processFailure()
        val diagnosis = if (kind == ExecRunKind.LINUX) {
            LinuxMissingCommandGuidance.diagnose(output.exitCode, output.stdout + "\n" + output.stderr, messages)
        } else {
            null
        }
        val timeoutSummary = "命令在 $timeoutSeconds 秒内未结束，已结束整个进程组"
        val (errorCode, guidance) = when {
            output.stoppedByUser -> "EXEC_STOPPED" to
                "命令已被停止（job_stop、通知栏或聊天界面的停止），已结束整个进程组；${settled}若不是你调用 job_stop 停止的，不要自动重试，先询问用户。"
            output.timedOut -> "EXEC_TIMEOUT" to
                "$timeoutSummary；${settled}可增大 timeout_seconds（最多 600）或拆分任务。"
            processFailure != null -> processFailure.first to (processFailure.second + settled)
            outcome.reconcileError != null -> "WORKSPACE_RECONCILE_FAILED" to
                "命令已执行，但工作区索引未能更新（${outcome.reconcileError}）；文件工具可能看到旧状态，可再运行一次 shell_exec（如 true）重新对账。"
            else -> null to warningGuidance(outcome.changes)
        }
        val userMessage = when {
            output.stoppedByUser -> "命令已被停止，已结束整个进程组。"
            output.timedOut -> "$timeoutSummary。"
            else -> diagnosis?.userMessage
        }
        val result = CommandToolResult(
            errorCode = errorCode,
            guidance = listOfNotNull(guidance, diagnosis?.agentGuidance, pauseGuidance(output.pausedMillis, held.foreground))
                .joinToString("").ifEmpty { null },
            exitCode = output.exitCode,
            timedOut = output.timedOut,
            stdout = if (kind == ExecRunKind.LINUX) redactLinuxHostRoot(output.stdout, root) else output.stdout,
            stderr = if (kind == ExecRunKind.LINUX) redactLinuxHostRoot(output.stderr, root) else output.stderr,
            stdoutOriginalLength = output.stdoutOriginalLength,
            stderrOriginalLength = output.stderrOriginalLength,
            stdoutTruncated = output.stdoutTruncated,
            stderrTruncated = output.stderrTruncated,
            removedWhenTruncated = CommandTruncation.HEAD_REMOVED,
            backendFields = buildJsonObject {
                fields.forEach { (key, value) -> put(key, value) }
                output.resourceFields().forEach { (key, value) -> put(key, value) }
                if (output.pausedMillis >= BuiltinExecService.PAUSE_REPORT_MILLIS) put("paused_ms", output.pausedMillis)
                userMessage?.let { put("user_message", it) }
                diagnosis?.missingCommand?.let { put("missing_command", it) }
                diagnosis?.suggestedPackage?.let { put("suggested_package", it) }
            },
        )
        val captured = if (capture == null) result else capture.complete(checkNotNull(sessionId), checkNotNull(vault), result) { path ->
            withContext(Dispatchers.IO) {
                if (kind == ExecRunKind.LINUX) {
                    require(path.isNotBlank() && '\u0000' !in path) { "SECRET_CAPTURE_FILE_INVALID" }
                    val quoted = "'${path.replace("'", "'\\''")}'"
                    val (read) = linuxRequest(root, workspaceKind, sessionId,
                        "test -f $quoted && head -c ${SecretIoLimits.MAX_SECRET_BYTES + 1} $quoted | base64", null, minOf(timeoutSeconds, 60), target)
                    val encoded = runner.run(read.copy(terminal = false, outputLimitOverride = (SecretIoLimits.MAX_SECRET_BYTES + 1) * 2), BuiltinCommandControl())
                    require(encoded.exitCode == 0 && !encoded.timedOut && !encoded.stdoutTruncated) { "SECRET_CAPTURE_READ_FAILED" }
                    java.util.Base64.getMimeDecoder().decode(encoded.stdout).also { bytes ->
                        if (bytes.size > SecretIoLimits.MAX_SECRET_BYTES) { bytes.fill(0); throw IllegalArgumentException("SECRET_TOO_LARGE") }
                    }
                } else {
                    val file = (if (File(path).isAbsolute) File(path) else File(root, path)).canonicalFile
                    require(file.isFile && file.length() <= SecretIoLimits.MAX_SECRET_BYTES) { "SECRET_CAPTURE_FILE_INVALID" }
                    file.inputStream().use { input ->
                        val buffer = ByteArray(SecretIoLimits.MAX_SECRET_BYTES + 1)
                        try {
                            var count = 0
                            while (count < buffer.size) {
                                val read = input.read(buffer, count, buffer.size - count)
                                if (read < 0) break
                                count += read
                            }
                            require(count <= SecretIoLimits.MAX_SECRET_BYTES) { "SECRET_TOO_LARGE" }
                            buffer.copyOf(count)
                        } finally { buffer.fill(0) }
                    }
                }
            }
        }
        return captured.redacted(sessionId, redactor)
        } finally { releaseBridgeSecrets(); releaseProxySecrets(); releaseSecrets() }
    }

    private fun modeChanged() = CommandToolResult(errorCode = "EXEC_MODE_CHANGED", guidance = messages(RunModeMessage.MODE_CHANGED))

    private fun modeRequired() = CommandToolResult(errorCode = "EXEC_RUN_MODE_REQUIRED", guidance = messages(RunModeMessage.MODE_REQUIRED))

    private fun catastrophicBlocked(decision: com.promenar.infinity.domain.tool.CommandSafetyDecision) = CommandToolResult(
        errorCode = com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.ERROR_CODE,
        guidance = com.promenar.infinity.domain.tool.ShellCommandSafetyClassifier.blockedGuidance(decision),
    )

    private fun linuxUnavailable() = CommandToolResult(
        errorCode = "EXEC_LINUX_UNAVAILABLE", guidance = messages(RunModeMessage.LINUX_UNAVAILABLE),
        backendFields = buildJsonObject { put("runtime", "linux") },
    )

    /** 进程被系统暂停时提示原因与设置；暂停时间不计入超时。 */
    private fun pauseGuidance(pausedMillis: Long, foreground: ExecForegroundState): String? {
        if (pausedMillis < BuiltinExecService.PAUSE_REPORT_MILLIS) return null
        val seconds = (pausedMillis + 500) / 1000
        val service = when (foreground) {
            ExecForegroundState.STARTED -> ""
            ExecForegroundState.UNSUPPORTED -> "当前版本命令期间不启动前台服务，离开 Infinity Deck 后更容易被暂停。"
            ExecForegroundState.NOT_ALLOWED -> "本次系统未允许启动前台服务（应用在后台）。"
        }
        return "命令运行期间本应用被系统暂停约 $seconds 秒（后台冻结或设备休眠），暂停时间不计入超时。$service" +
            "如需离开 Infinity Deck 时命令继续运行，请在系统的应用耗电管理中把 Infinity Deck 设为“完全允许后台行为”（ColorOS、MIUI 等）。"
    }

    private fun warningGuidance(changes: WorkspaceChangeReport?): String? {
        if (changes == null) return null
        return buildList {
            if (changes.reservedChanges.isNotEmpty()) add("命令改动了系统保留路径（.infinity*、.recycle_bin 或顶层 mnt），这些路径不进入索引，历史保留区或版本历史可能已损坏。")
            if (changes.unsupported.isNotEmpty()) add("命令创建了符号链接、特殊文件或文件工具不支持的名称，这些条目不进入索引。")
        }.joinToString("").ifEmpty { null }
    }

    /** Linux 会话使用 guest 路径，仅对 Linux 输出隐藏可能泄漏的 Android 宿主工作区路径；内置模式直接保留真实路径。 */
    private fun redactLinuxHostRoot(text: String, root: File): String {
        if (text.isEmpty()) return text
        var result = text
        val candidates = listOfNotNull(runCatching { root.canonicalPath }.getOrNull(), root.absolutePath, root.path)
            .map { it.trimEnd('/') }
            .filter { it.length > 1 }
            .distinct()
            .sortedByDescending { it.length }
        for (candidate in candidates) {
            result = result.replace(candidate, "\$INFINITY_WORKSPACE")
        }
        return result
    }

    private companion object {
        private const val MAX_WARNING_PATHS = 20
    }

}

internal fun gitWorkingDirectory(root: File, linux: LinuxLaunchSpec?, cwd: String?): String {
    val base = if (linux == null) root.canonicalPath else linux.workingDirectory ?: "/workspace"
    return when {
        cwd == null -> base
        cwd.startsWith('/') -> cwd
        else -> "$base/$cwd"
    }
}

fun BuiltinExecService(
    workspace: WorkspaceCommandHost,
    runner: BuiltinCommandRunner,
    environment: BuiltinExecEnvironment,
    shell: String = "/system/bin/sh",
    unavailablePythonAbi: () -> String = { "unknown" },
    keepAlive: ExecKeepAlive = NoExecKeepAlive,
    wallClockMillis: () -> Long = System::currentTimeMillis,
    /** 会话当前工作区；默认一律为私有工作区。 */
    sessionWorkspace: suspend (sessionId: String?) -> SessionWorkspace = { SessionWorkspace.Private },
    /** 内置 git 的远端认证作用域：每条命令签发一次性 nonce，命令结束（含超时、取消、异常）即吊销。 */
    gitRemote: GitRemoteSessions = GitRemoteSessions.None,
    runtimeDataMonitor: RuntimeDataMonitor? = null,
    linuxRuntime: LinuxRuntime? = null,
    linuxProvenance: LinuxPackageProvenance? = null,
    visibleMounts: suspend (String) -> List<ExternalMount> = { emptyList() },
    sessionTitle: suspend (String) -> String? = { null },
    sessionMode: suspend (String?) -> SessionRunMode? = { SessionRunMode.BUILTIN },
    sessionHome: suspend (String) -> File? = { null },
    requestSessionHomeReconcile: (String) -> Unit = {},
    beginSessionMutation: suspend (String, File) -> (suspend () -> Unit) = { _, _ -> {} },
    messages: RunModeMessages = RunModeMessages(),
    /** 分支保留创建 worktree 时的父挂载；解析失败须抛出异常，null 只表示普通会话。 */
    linuxLaunchBinding: suspend (sessionId: String) -> com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace? = { null },
    wakeInbox: suspend (String) -> File? = { null },
    vault: SessionSecretVault? = null,
    redactor: SecretOutputRedactor? = null,
    hostBridge: HostToolBridgeServer? = null,
    hostGit: GitHostBroker? = null,
    invalidateGit: (String) -> Unit = {},
): BuiltinExecService = AndroidBuiltinExecService(
    workspace = workspace,
    runner = runner,
    environment = environment,
    shell = shell,
    unavailablePythonAbi = unavailablePythonAbi,
    keepAlive = keepAlive,
    wallClockMillis = wallClockMillis,
    sessionWorkspace = sessionWorkspace,
    gitRemote = gitRemote,
    runtimeDataMonitor = runtimeDataMonitor,
    linuxRuntime = linuxRuntime,
    linuxProvenance = linuxProvenance,
    visibleMounts = visibleMounts,
    sessionTitle = sessionTitle,
    sessionMode = sessionMode,
    sessionHome = sessionHome,
    requestSessionHomeReconcile = requestSessionHomeReconcile,
    beginSessionMutation = beginSessionMutation,
    messages = messages,
    linuxLaunchBinding = linuxLaunchBinding,
    wakeInbox = wakeInbox,
    vault = vault,
    redactor = redactor,
    hostBridge = hostBridge,
    hostGit = hostGit,
    invalidateGit = invalidateGit,
)
