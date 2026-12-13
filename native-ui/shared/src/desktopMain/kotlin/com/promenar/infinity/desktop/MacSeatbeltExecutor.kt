package com.promenar.infinity.desktop

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class MacCommandResult(
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean,
    val stdoutTruncated: Boolean,
    val stderrTruncated: Boolean,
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
    ): MacCommandResult = withContext(Dispatchers.IO) {
        require(command.isNotEmpty() && command.first().isNotBlank()) { "执行命令不能为空" }
        require(timeoutMs > 0 && maxOutputBytes >= 0) { "超时必须大于零，输出上限不能为负数" }

        val profile = if (policy == MacExecutionPolicy.UNRESTRICTED_HOST) null else {
            val source = MacSeatbeltProfileBuilder.build(policy, workingDirectory, tempDir, userHome, extraDeniedReadPaths)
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
            val process = ProcessBuilder(argv).directory(workingDirectory).apply {
                environment().putAll(extraEnv)
            }.start()
            try {
                process.outputStream.close()
                val stdout = BoundedOutput(maxOutputBytes)
                val stderr = BoundedOutput(maxOutputBytes)
                val exit = withTimeoutOrNull(timeoutMs) {
                    coroutineScope {
                        val out = async { stdout.drain(process.inputStream, process) }
                        val err = async { stderr.drain(process.errorStream, process) }
                        val code = process.onExit().await().exitValue()
                        out.await()
                        err.await()
                        code
                    }
                }
                MacCommandResult(exit, stdout.text(), stderr.text(), exit == null, stdout.truncated, stderr.truncated)
            } finally {
                if (process.isAlive) {
                    try {
                        process.descendants().use { descendants -> descendants.forEach { it.destroyForcibly() } }
                    } finally {
                        process.destroyForcibly()
                    }
                }
                process.inputStream.use { process.errorStream.close() }
            }
        }
    }

    private class BoundedOutput(private val limit: Int) {
        private val buffer = ByteArrayOutputStream(minOf(limit, 8_192))
        var truncated = false
            private set

        suspend fun drain(input: InputStream, process: Process) {
            val chunk = ByteArray(8_192)
            while (true) {
                currentCoroutineContext().ensureActive()
                // 只读管道中已经到达的字节，避免后代进程持有管道时阻塞取消和超时清理。
                val running = process.isAlive
                val available = input.available()
                if (available == 0) {
                    if (!running) return
                    delay(10)
                    continue
                }
                val count = input.read(chunk, 0, minOf(available, chunk.size))
                if (count < 0) return
                val kept = minOf(count, limit - buffer.size())
                buffer.write(chunk, 0, kept)
                if (kept < count) truncated = true
            }
        }

        fun text(): String = buffer.toString(Charsets.UTF_8)
    }
}
