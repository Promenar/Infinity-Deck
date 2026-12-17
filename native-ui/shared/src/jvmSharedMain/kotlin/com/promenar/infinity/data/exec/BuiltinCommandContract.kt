package com.promenar.infinity.data.exec

import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.domain.tool.CommandTruncation
import java.io.File
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

typealias CommandMemoryWatch = PlatformCommandMemoryWatch
expect class PlatformCommandMemoryWatch

internal fun interface CommandTerminalOutput {
    fun snapshot(): BuiltinCommandOutput
}

internal class DesktopCommandAdmission(val mode: ExecutionMode) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<DesktopCommandAdmission>
}

/** 桌面工具准入时的会话档位和本次调用的逐次审批凭据。 */
internal class DesktopCommandAccess(
    val sessionId: String,
    val toolName: String,
    val mode: ExecutionMode,
    val approved: Boolean,
    val approvedWorkspaceTarget: String? = null,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<DesktopCommandAccess> {
        val toolNames = setOf("shell_exec", "python_exec", "git_exec")
    }
}

internal fun CoroutineContext.desktopCommandAccessContext(): CoroutineContext =
    this[DesktopCommandAccess] ?: EmptyCoroutineContext

data class BuiltinCommandRequest(
    /** 在新进程组内执行的程序与参数。 */
    val argv: List<String>,
    val workingDirectory: File,
    /** 完整环境；不继承主进程环境。 */
    val environment: Map<String, String>,
    val stdin: String? = null,
    val timeoutSeconds: Int,
    val terminal: Boolean = false,
    val outputLimitOverride: Int? = null,
    val outputTransform: CommandOutputTransform? = null,
    val memoryWatch: (() -> CommandMemoryWatch)? = null,
    val desktopSandboxMode: String? = null,
    val desktopCommandSessionId: String? = null,
) {
    override fun toString(): String = "BuiltinCommandRequest(arguments=${argv.size}, timeoutSeconds=$timeoutSeconds, terminal=$terminal)"
}

data class BuiltinCommandOutput(
    /** 超时或被我们结束时为 null。 */
    val exitCode: Int?,
    val timedOut: Boolean,
    val stdout: String,
    val stderr: String,
    val stdoutOriginalLength: Long,
    val stderrOriginalLength: Long,
    val stdoutTruncated: Boolean,
    val stderrTruncated: Boolean,
    /** 未由运行器主动终止时观测到退出码 137，来源未确认。 */
    val killedExternally: Boolean = false,
    /** 用户经 [BuiltinCommandControl.requestStop] 结束了命令。 */
    val stoppedByUser: Boolean = false,
    /** 等待期间本进程被系统暂停（后台冻结或设备休眠）的累计毫秒数；不计入超时。 */
    val pausedMillis: Long = 0L,
    /** 进程树 RSS 连续超出本任务预算，运行器已熔断。 */
    val memoryPressureCancelled: Boolean = false,
    val peakMemoryBytes: Long? = null,
    val forkEnosysDetected: Boolean = false,
    val truncation: CommandTruncation = CommandTruncation.HEAD_REMOVED,
    val guidance: String? = null,
)

/** 运行中命令的外部控制；可在任意线程调用。 */
class BuiltinCommandControl {
    @Volatile
    var stopRequested: Boolean = false
        private set

    @Volatile internal var outputEvents: ((ToolOutputStream, String) -> Unit)? = null
    @Volatile var logStartedAtMillis: Long? = null
    val started = kotlinx.coroutines.CompletableDeferred<Unit>()
    @Volatile var timeoutSecondsOverride: Int? = null
    @Volatile var yieldAfterSeconds: Int = 0
    @Volatile var yieldedTimeoutSeconds: Int = 120 * 60
    val yielded = kotlinx.coroutines.CompletableDeferred<Unit>()
    @Volatile internal var terminalText: CommandTerminalOutput? = null
    @Volatile internal var input: ((String, Boolean) -> Unit)? = null
    @Volatile internal var inputBytes: ((ByteArray, Boolean) -> Unit)? = null
    @Volatile internal var outputSanitizer: ((String) -> String)? = null
    internal var captureSnapshot: (() -> BuiltinCommandOutput?)? = null
    val outputSnapshot: BuiltinCommandOutput? get() = (terminalText?.snapshot() ?: captureSnapshot?.invoke())?.let { value ->
        outputSanitizer?.let { value.copy(stdout = it(value.stdout), stderr = it(value.stderr)) } ?: value
    }
    internal fun writeInput(bytes: ByteArray, eof: Boolean) {
        (inputBytes ?: throw java.io.IOException("任务没有可写的交互输入"))(bytes, eof)
    }
    internal fun writeInput(text: String, eof: Boolean) {
        (input ?: throw java.io.IOException("任务没有可写的交互输入"))(text, eof)
    }

    fun requestYield() {
        timeoutSecondsOverride = yieldedTimeoutSeconds
        yielded.complete(Unit)
    }

    fun requestStop() {
        stopRequested = true
    }
}


interface BackgroundCommandRunner {
    suspend fun runBackground(
        request: BuiltinCommandRequest,
        control: BuiltinCommandControl,
        logFile: File,
        processGroupFile: File,
        onStarted: () -> Unit = {},
        onOutput: ((ToolOutputStream, String) -> Unit)? = null,
        onTerminalOutput: ((String) -> Unit)? = null,
    ): BuiltinCommandOutput

    suspend fun interruptBackground(processGroupFile: File): Boolean
}

expect interface LegacyCommandPtyFactory
internal expect fun defaultCommandPtyFactory(): LegacyCommandPtyFactory
internal expect fun startCommandPty(factory: LegacyCommandPtyFactory, argv: List<String>, directory: File, environment: Map<String, String>): Process

internal interface CommandTerminalText {
    fun snapshot(): BuiltinCommandOutput
    fun accept(text: String, onOutput: ((String) -> Unit)?): String
    fun finish(): String
    fun takeReplies(): String
}

internal expect fun commandTerminalText(limit: Int): CommandTerminalText
internal expect fun commandMemoryExceeded(watch: CommandMemoryWatch, group: Int?, nowMillis: Long): Boolean
internal expect fun commandPeakMemoryBytes(watch: CommandMemoryWatch): Long?
