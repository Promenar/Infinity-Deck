package com.promenar.infinity.ui.ssh

import com.promenar.infinity.desktop.terminal.DesktopTerminalBuffer
import com.promenar.infinity.desktop.terminal.TerminalScreenSnapshot
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 桌面端 SSH 终端仿真缓冲：直接封装真实 VT100 [DesktopTerminalBuffer]，支持完整 ANSI/CSI/OSC/CJK/备用屏幕、
 * 协议应答回传（如 DSR 光标位置查询）、尺寸同步与回滚历史快照。
 */
internal actual class PlatformSshTerminalBuffer actual constructor(columns: Int, rows: Int) {
    private val buffer = DesktopTerminalBuffer(columns.coerceIn(1, 4096), rows.coerceIn(1, 4096))
    private val cleared = AtomicBoolean(false)
    private val mutableRevision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = mutableRevision.asStateFlow()
    private val mutableTitle = MutableStateFlow("")
    val title: StateFlow<String> = mutableTitle.asStateFlow()

    @Volatile
    private var inputHandler: (String) -> Unit = {}

    actual var onInput: (String) -> Unit
        get() = inputHandler
        set(value) {
            inputHandler = value
        }

    actual val isCursorKeysApplicationMode: Boolean
        get() = false

    actual fun append(output: String) {
        if (cleared.get()) return
        val bytes = output.toByteArray(Charsets.UTF_8)
        val replies = try {
            buffer.feed(bytes, bytes.size)
        } finally {
            bytes.fill(0)
        }
        mutableTitle.value = buffer.windowTitle()
        mutableRevision.update { it + 1 }
        if (!cleared.get()) {
            val callback = onInput
            replies.forEach { reply ->
                val text = try {
                    String(reply, Charsets.UTF_8)
                } finally {
                    reply.fill(0)
                }
                callback(text)
            }
        }
    }

    actual fun resize(columns: Int, rows: Int) {
        if (cleared.get()) return
        val safeCols = columns.coerceIn(1, 4096)
        val safeRows = rows.coerceIn(1, 4096)
        buffer.resize(safeCols, safeRows)
        mutableRevision.update { it + 1 }
    }

    actual fun clear() {
        cleared.set(true)
        onInput = {}
        buffer.feed("\u001bc")
        mutableTitle.value = ""
        mutableRevision.update { it + 1 }
    }

    fun snapshot(scrollOffset: Int = 0): TerminalScreenSnapshot = buffer.snapshot(scrollOffset)

    fun copyText(): String = buffer.copyText()
}
