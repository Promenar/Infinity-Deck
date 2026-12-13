package com.promenar.infinity.desktop.terminal

import com.promenar.infinity.desktop.nativebridge.MacPtySession
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DesktopTerminalController(
    private val session: MacPtySession,
    cols: Int = 80,
    rows: Int = 24,
) : AutoCloseable {
    private data class Dimensions(val cols: Int, val rows: Int)

    private val buffer = DesktopTerminalBuffer(cols, rows)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val input = Channel<ByteArray>(128)
    private val dimensions = MutableStateFlow(Dimensions(cols, rows))
    private val closing = AtomicBoolean()
    private val mutableRevision = MutableStateFlow(0L)
    private val mutableTitle = MutableStateFlow("")
    private val mutableAlive = MutableStateFlow(true)
    private val mutableExitCode = MutableStateFlow<Int?>(null)
    private val mutableFailure = MutableStateFlow<String?>(null)

    val revision = mutableRevision.asStateFlow()
    val title = mutableTitle.asStateFlow()
    val isAlive = mutableAlive.asStateFlow()
    val exitCode = mutableExitCode.asStateFlow()
    val failure = mutableFailure.asStateFlow()

    init {
        scope.launch {
            try {
                for (bytes in input) session.write(bytes)
            } catch (error: IOException) {
                if (!closing.get()) mutableFailure.value = error.message
            }
        }
        scope.launch {
            dimensions.collect { size ->
                if (session.resize(size.cols, size.rows)) {
                    buffer.resize(size.cols, size.rows)
                    mutableRevision.update { it + 1 }
                }
            }
        }
        scope.launch { readOutput() }
    }

    fun sendInput(bytes: ByteArray): Boolean {
        if (!isAlive.value || closing.get()) return false
        if (bytes.isEmpty()) return true
        return input.trySend(bytes.copyOf()).isSuccess
    }

    fun sendText(text: String): Boolean = sendInput(text.encodeToByteArray())

    fun resize(cols: Int, rows: Int) {
        if (!closing.get()) dimensions.value = Dimensions(cols.coerceIn(1, 4096), rows.coerceIn(1, 4096))
    }

    fun snapshot(scrollOffset: Int = 0): TerminalScreenSnapshot = buffer.snapshot(scrollOffset)

    fun copyText(): String = buffer.copyText()

    private suspend fun readOutput() {
        val bytes = ByteArray(8192)
        var endOfStream = false
        try {
            while (scope.isActive) {
                val count = if (endOfStream) -1 else session.read(bytes, 40)
                if (count > 0) {
                    val replies = buffer.feed(bytes, count)
                    mutableTitle.value = buffer.windowTitle()
                    mutableRevision.update { it + 1 }
                    // 回复由读协程即时提交，输入命令与协议应答共享同一 PTY 写锁。
                    replies.forEach { session.write(it) }
                } else {
                    endOfStream = count < 0
                    val code = session.pollExit()
                    if (code != Int.MIN_VALUE) {
                        mutableExitCode.value = code
                        break
                    }
                    if (endOfStream) delay(20)
                }
            }
        } catch (error: IOException) {
            if (!closing.get()) mutableFailure.value = error.message
        } finally {
            close()
        }
    }

    override fun close() {
        mutableAlive.value = false
        if (!closing.compareAndSet(false, true)) return
        input.cancel()
        scope.cancel()
        runCatching { session.close() }.onFailure { mutableFailure.value = it.message }
    }
}
