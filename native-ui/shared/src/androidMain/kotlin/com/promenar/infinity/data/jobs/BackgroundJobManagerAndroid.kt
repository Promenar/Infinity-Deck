package com.promenar.infinity.data.jobs

import com.promenar.infinity.data.exec.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.data.secret.SecretOutputRedactor
import com.promenar.infinity.domain.secret.SecretIoLimits
import com.promenar.infinity.data.termux.TermuxJobHandle
import com.promenar.infinity.data.termux.TermuxJobSnapshot
import com.promenar.infinity.domain.jobs.*
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.domain.trigger.*
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun BackgroundJobManager(
    scope: CoroutineScope,
    store: BackgroundJobStore,
    runRoot: File,
    runner: BackgroundCommandRunner,
    prepareWorkspace: suspend (BackgroundJobRecord) -> BackgroundJobLocation,
    prepareCommand: suspend (BackgroundJobRunner, String, String?, BackgroundJobLocation, Int) -> PreparedBackgroundCommand,
    reconcile: suspend (BackgroundJobRecord, Boolean, Boolean) -> String? = { _, _, _ -> null },
    termux: com.promenar.infinity.data.termux.TermuxBackgroundJobs?,
    keepAlive: ExecKeepAlive = NoExecKeepAlive,
    liveOutput: ToolLiveOutputStore = ToolLiveOutputStore(),
    completion: BackgroundJobCompletion = BackgroundJobCompletion(),
    keepAliveMode: String = "foreground_only",
    now: () -> Long = System::currentTimeMillis,
    executionGate: com.promenar.infinity.data.session.SessionExecutionGate? = null,
    sessionExists: suspend (String) -> Boolean = { true },
    linuxRuntime: com.promenar.infinity.domain.linux.LinuxRuntime? = null,
    sessionMode: suspend (String) -> com.promenar.infinity.domain.model.SessionRunMode? = { com.promenar.infinity.domain.model.SessionRunMode.BUILTIN },
    messages: RunModeMessages = RunModeMessages(),
    vault: SessionSecretVault? = null,
    redactor: SecretOutputRedactor? = null,
    requestReconcile: (BackgroundJobRecord) -> Unit = {},
    reconcileWarning: (BackgroundJobRecord) -> String? = { null },
    sessionRunningLimit: Int = MAX_SESSION_RUNNING,
    globalRunningLimit: Int = MAX_GLOBAL_RUNNING,
    withdrawPendingWake: (String) -> Unit = {},
    terminalLogLimit: Int = MAX_RETAINED_TERMINAL_LOGS,
    terminalLogBytes: Long = MAX_TOTAL_TERMINAL_LOG_BYTES,
): BackgroundJobManager = BackgroundJobManager(
    scope = scope,
    store = store,
    runRoot = runRoot,
    runner = runner,
    prepareWorkspace = prepareWorkspace,
    prepareCommand = prepareCommand,
    reconcile = reconcile,
    termux = termux?.let(::AndroidTermuxJobs),
    keepAlive = keepAlive,
    liveOutput = liveOutput,
    completion = completion,
    keepAliveMode = keepAliveMode,
    now = now,
    executionGate = executionGate,
    sessionExists = sessionExists,
    linuxRuntime = linuxRuntime,
    sessionMode = sessionMode,
    messages = messages,
    vault = vault,
    redactor = redactor,
    requestReconcile = requestReconcile,
    reconcileWarning = reconcileWarning,
    sessionRunningLimit = sessionRunningLimit,
    globalRunningLimit = globalRunningLimit,
    withdrawPendingWake = withdrawPendingWake,
    terminalLogLimit = terminalLogLimit,
    terminalLogBytes = terminalLogBytes,
)

private class AndroidTermuxJobs(private val backend: com.promenar.infinity.data.termux.TermuxBackgroundJobs) : TermuxJobsPort {
    override fun validate(source: String, workdir: String?, stdin: String?) {
        com.promenar.infinity.data.termux.TermuxCommandRequest(source, workdir, stdin = stdin)
    }

    override suspend fun start(id: String, source: String, workdir: String?, stdin: String?, minutes: Int, workspace: File?) =
        backend.start(id, source, workdir, stdin, minutes, workspace).location()
    override suspend fun recover(id: String, workspace: File?) = backend.recover(id, workspace)?.location()
    override suspend fun inspect(handle: TermuxJobLocation) = backend.inspect(handle.native()).receipt()
    override suspend fun stop(id: TermuxJobLocation) = backend.stop(id.native()).receipt()
    override suspend fun stopUnconfirmed(id: String, workspace: File?) = backend.stopUnconfirmed(id, workspace)?.receipt()
    override suspend fun migrateCompleted(id: String, workspace: File?, handle: TermuxJobLocation) =
        backend.migrateCompleted(id, workspace, handle.native()).location()

    private fun TermuxJobLocation.native() = TermuxJobHandle(directory, pid)
    private fun TermuxJobHandle.location() = TermuxJobLocation(directory, pid)
    private fun TermuxJobSnapshot.receipt() = TermuxJobReceipt(exitCode, alive, logTail, truncated, timedOut, stopped, logBytes)
}
