package com.promenar.infinity.desktop

import com.promenar.infinity.desktop.nativebridge.MacPtyBridge
import com.promenar.infinity.domain.tool.CommandTruncation
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MacCommandResult(
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean,
    val stdoutTruncated: Boolean,
    val stderrTruncated: Boolean,
    val stdoutBytes: Long = stdout.toByteArray(Charsets.UTF_8).size.toLong(),
    val stderrBytes: Long = stderr.toByteArray(Charsets.UTF_8).size.toLong(),
    val stopped: Boolean = false,
    val stdoutLength: Long = stdout.length.toLong(),
    val stderrLength: Long = stderr.length.toLong(),
    val truncation: CommandTruncation = CommandTruncation.TAIL_REMOVED,
)

class MacSeatbeltExecutor(private val userHome: File = File(System.getProperty("user.home"))) {
    suspend fun execute(
        command: List<String>,
        workingDirectory: File,
        policy: MacExecutionPolicy,
        tempDir: File,
        timeoutMs: Long = 30_000L,
        maxOutputBytes: Int = 256 * 1024,
        extraEnv: Map<String, String> = emptyMap(),
        extraDeniedReadPaths: List<File> = emptyList(),
        inheritEnvironment: Boolean = true,
        stdin: String? = null,
        onStarted: () -> Unit = {},
        onOutput: (Boolean, String) -> Unit = { _, _ -> },
        stopRequested: () -> Boolean = { false },
        denyNetwork: Boolean = false,
        workspaceRoot: File = workingDirectory,
        extraAllowedReadPaths: List<File> = emptyList(),
        appDataDir: File? = null,
        extraWritablePaths: List<File> = emptyList(),
        customAuthorizedPaths: List<File> = emptyList(),
        onProcessStarted: (Int) -> Unit = {},
        onProcessCleaned: () -> Unit = {},
        timeoutForElapsed: (Long) -> Long = { timeoutMs },
        prepareOutput: ((Boolean, String, Boolean) -> String)? = null,
        acquireStartLease: (suspend () -> AutoCloseable)? = null,
    ): MacCommandResult = withContext(Dispatchers.IO) {
        require(command.isNotEmpty() && command.first().isNotBlank()) { "执行命令不能为空" }
        require(timeoutMs > 0 && maxOutputBytes >= 0) { "超时必须大于零，输出上限不能为负数" }

        val profile = if (policy == MacExecutionPolicy.UNRESTRICTED_HOST) null else {
            val source = MacSeatbeltProfileBuilder.build(
                policy, workspaceRoot, tempDir, userHome,
                extraDeniedReadPaths = extraDeniedReadPaths,
                denyNetwork = denyNetwork,
                extraAllowedReadPaths = extraAllowedReadPaths,
                appDataDir = appDataDir,
                extraWritablePaths = extraWritablePaths,
                customAuthorizedPaths = customAuthorizedPaths,
            )
            val path = Files.createTempFile("infinity-seatbelt-", ".sb")
            try {
                Files.writeString(path, source)
                path
            } catch (failure: Throwable) {
                runCatching { Files.deleteIfExists(path) }.onFailure(failure::addSuppressed)
                throw failure
            }
        }

        AutoCloseable { profile?.let { Files.deleteIfExists(it) } }.use {
            val argv = if (profile == null) command else listOf("/usr/bin/sandbox-exec", "-f", profile.toString(), "--") + command
            currentCoroutineContext().ensureActive()
            val environment = if (inheritEnvironment) System.getenv() + extraEnv else extraEnv
            val process = acquireStartLease?.invoke().use { MacCommandPipes.spawn(argv, workingDirectory, environment) }
            process.use {
                val stdout = HeadTailBoundedBuffer(maxOutputBytes)
                val stderr = HeadTailBoundedBuffer(maxOutputBytes)
                val closing = AtomicBoolean()
                var exit: Int? = null
                var stopped = false
                var timedOut = false
                val (outLength, errLength) = coroutineScope {
                    val out = async(Dispatchers.IO) {
                        drain(process.stdout, stdout, closing, prepareOutput?.let { transform ->
                            { text, final -> transform(false, text, final) }
                        }) { onOutput(false, it) }
                    }
                    val err = async(Dispatchers.IO) {
                        drain(process.stderr, stderr, closing, prepareOutput?.let { transform ->
                            { text, final -> transform(true, text, final) }
                        }) { onOutput(true, it) }
                    }
                    launch(Dispatchers.IO) {
                        try {
                            process.stdin.use { input ->
                                stdin?.let { text ->
                                    val bytes = text.toByteArray(Charsets.UTF_8)
                                    try { input.write(bytes) } finally { bytes.fill(0) }
                                }
                            }
                        } catch (_: IOException) {
                            // 命令可以在读取全部标准输入前主动退出。
                        }
                    }
                    try {
                        onProcessStarted(process.pid)
                        val started = System.nanoTime()
                        onStarted()
                        while (true) {
                            val status = MacPtyBridge.pollExit(process.pid)
                            stopped = stopRequested()
                            val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
                            timedOut = !stopped && status == Int.MIN_VALUE && elapsed >= timeoutForElapsed(elapsed)
                            if (stopped || timedOut) break
                            if (status != Int.MIN_VALUE) {
                                exit = status
                                break
                            }
                            delay(20)
                        }
                    } finally {
                        // 回收持有写端的进程组后，阻塞式读取仍可读完管道中的剩余字节。
                        closing.set(true)
                        if (process.terminate()) onProcessCleaned()
                        else process.closeStreams()
                    }
                    out.await() to err.await()
                }
                val out = stdout.snapshot()
                val err = stderr.snapshot()
                MacCommandResult(
                    exitCode = exit, stdout = out.text, stderr = err.text, timedOut = timedOut,
                    stdoutTruncated = out.truncation != null, stderrTruncated = err.truncation != null,
                    stdoutBytes = stdout.totalBytes, stderrBytes = stderr.totalBytes, stopped = stopped,
                    stdoutLength = outLength, stderrLength = errLength,
                    truncation = combinedTruncation(out.truncation, err.truncation),
                )
            }
        }
    }

    private fun drain(
        input: InputStream,
        buffer: HeadTailBoundedBuffer,
        closing: AtomicBoolean,
        transform: ((String, Boolean) -> String)?,
        onOutput: (String) -> Unit,
    ): Long {
        // 直接读取阻塞式管道。先记录原始字节，再由 Reader 处理跨块 UTF-8。
        val source = if (transform != null) input else object : FilterInputStream(input) {
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
                super.read(bytes, offset, length).also { count ->
                    if (count > 0) buffer.append(bytes, count, offset)
                }
        }
        var length = 0L
        fun emit(text: String, final: Boolean = false) {
            val clean = transform?.invoke(text, final) ?: text
            if (transform != null) buffer.append(clean.toByteArray(Charsets.UTF_8))
            length += text.length
            if (clean.isNotEmpty()) onOutput(clean)
        }
        val reader = source.reader(Charsets.UTF_8)
        val chunk = CharArray(8_192)
        var carry = ""
        while (true) {
            val count = try { reader.read(chunk) } catch (failure: IOException) {
                if (!closing.get()) throw failure
                break
            }
            if (count < 0) break
            val end = if (chunk[count - 1].isHighSurrogate()) count - 1 else count
            emit(carry + String(chunk, 0, end))
            carry = if (end == count) "" else chunk[end].toString()
        }
        emit(carry, final = true)
        return length
    }
}

/** 原生启动为管道建立独立进程组，三个描述符交给 JVM 的阻塞式流。 */
private class MacCommandPipes(
    val pid: Int,
    val stdin: FileOutputStream,
    val stdout: FileInputStream,
    val stderr: FileInputStream,
) : AutoCloseable {
    private var cleaned: Boolean? = null

    fun terminate(): Boolean = cleaned ?: MacPtyBridge.terminate(pid, false).also { cleaned = it }

    fun closeStreams() {
        stdin.use { stdout.use { stderr.close() } }
    }

    override fun close() {
        try { terminate() }
        finally { closeStreams() }
    }

    companion object {
        fun spawn(argv: List<String>, directory: File, environment: Map<String, String>): MacCommandPipes {
            MacPtyBridge.load()
            val envp = environment.map { (key, value) -> "$key=$value" }.toTypedArray()
            val handles = MacPtyBridge.spawnPipes(argv.toTypedArray(), envp, directory.path)
            val pid = handles[1].toInt()
            val fds = listOf(handles[0], handles[2], handles[3]).map(Long::toInt)
            val opened = mutableListOf<AutoCloseable>()
            try {
                val stdin = FileOutputStream(MacPtyBridge.pipeDescriptor(fds[0])).also(opened::add)
                val stdout = FileInputStream(MacPtyBridge.pipeDescriptor(fds[1])).also(opened::add)
                val stderr = FileInputStream(MacPtyBridge.pipeDescriptor(fds[2])).also(opened::add)
                return MacCommandPipes(pid, stdin, stdout, stderr)
            } catch (failure: Throwable) {
                runCatching { MacPtyBridge.terminate(pid, true) }.onFailure(failure::addSuppressed)
                opened.forEach { stream -> runCatching { stream.close() }.onFailure(failure::addSuppressed) }
                fds.drop(opened.size).forEach(MacPtyBridge::closeFd)
                throw failure
            }
        }
    }
}

internal fun combinedTruncation(vararg strategies: CommandTruncation?): CommandTruncation =
    if (CommandTruncation.MIDDLE_REMOVED in strategies) CommandTruncation.MIDDLE_REMOVED else CommandTruncation.TAIL_REMOVED

/** 保留有限前缀和循环尾部，快照可拼接尚未提交的终端行。 */
internal class HeadTailBoundedBuffer(private val limit: Int) {
    init { require(limit >= 0) { "输出上限不能为负数" } }

    data class Snapshot(val text: String, val truncation: CommandTruncation?)

    private val head = ByteArrayOutputStream(minOf(limit, 8_192))
    private var tail: ByteArray? = null
    private var tailCursor = 0
    var totalBytes: Long = 0
        private set

    fun append(bytes: ByteArray, length: Int = bytes.size, offset: Int = 0) {
        if (length == 0) return
        val keep = minOf(length, limit - head.size())
        if (keep > 0) head.write(bytes, offset, keep)
        totalBytes += length
        if (totalBytes <= limit || limit == 0) return
        if (tail == null) {
            tail = head.toByteArray()
            appendTail(bytes, offset + keep, length - keep)
        } else appendTail(bytes, offset, length)
    }

    private fun appendTail(bytes: ByteArray, offset: Int, length: Int) {
        val target = checkNotNull(tail)
        if (length >= limit) {
            bytes.copyInto(target, 0, offset + length - limit, offset + length)
            tailCursor = 0
        } else {
            val first = minOf(length, limit - tailCursor)
            bytes.copyInto(target, tailCursor, offset, offset + first)
            bytes.copyInto(target, 0, offset + first, offset + length)
            tailCursor = (tailCursor + first) % limit + length - first
        }
    }

    fun snapshot(suffix: ByteArray = EMPTY): Snapshot {
        val prefix = head.toByteArray()
        val count = totalBytes + suffix.size
        if (count <= limit) return Snapshot(decode(prefix + suffix), null)

        val headBytes = prefix + suffix.copyOf(minOf(suffix.size, limit - prefix.size))
        fun marker(omitted: Long) = "\n...[已省略 ${omitted} 字节]...\n"
        val budget = limit - marker(count).toByteArray(Charsets.UTF_8).size
        if (budget < 2) return Snapshot(decode(completePrefix(headBytes, limit)), CommandTruncation.TAIL_REMOVED)

        val firstBudget = (budget * 2L / 5).toInt().coerceAtLeast(1)
        val first = completePrefix(headBytes, firstBudget)
        val lastBudget = budget - first.size
        val suffixSize = minOf(lastBudget, suffix.size)
        val previousSize = lastBudget - suffixSize
        val previous = tail?.let { ring ->
            val start = Math.floorMod(tailCursor - previousSize, limit)
            val firstPart = minOf(previousSize, limit - start)
            ring.copyOfRange(start, start + firstPart) + ring.copyOfRange(0, previousSize - firstPart)
        } ?: prefix.copyOfRange(prefix.size - previousSize, prefix.size)
        val last = previous + suffix.copyOfRange(suffix.size - suffixSize, suffix.size)
        val start = last.indexOfFirst { !continuation(it) }.let { if (it < 0) last.size else it }
        val end = completePrefix(last, last.size)
        val lastBytes = if (start < end.size) end.copyOfRange(start, end.size) else EMPTY
        if (first.isEmpty() || lastBytes.isEmpty()) {
            return Snapshot(decode(completePrefix(headBytes, limit)), CommandTruncation.TAIL_REMOVED)
        }
        return Snapshot(decode(first) + marker(count - first.size - lastBytes.size) + decode(lastBytes), CommandTruncation.MIDDLE_REMOVED)
    }

    private fun completePrefix(bytes: ByteArray, size: Int): ByteArray {
        if (size == 0) return EMPTY
        var lead = size - 1
        while (lead >= 0 && continuation(bytes[lead])) lead--
        if (lead < 0) return EMPTY
        val first = bytes[lead].toInt() and 0xff
        val width = when (first) {
            in 0xc2..0xdf -> 2
            in 0xe0..0xef -> 3
            in 0xf0..0xf4 -> 4
            else -> 1
        }
        return bytes.copyOf(if (lead + width <= size) size else lead)
    }

    private fun continuation(value: Byte) = value.toInt() and 0xc0 == 0x80

    private fun decode(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE)
        .replaceWith("?").decode(ByteBuffer.wrap(bytes)).toString()

    private companion object {
        val EMPTY = ByteArray(0)
    }
}
