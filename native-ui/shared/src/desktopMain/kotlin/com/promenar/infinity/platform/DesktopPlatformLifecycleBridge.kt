package com.promenar.infinity.platform

import java.awt.AWTEvent
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.AWTEventListener
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 通知发送器可由宿主替换，默认使用 macOS 本地通知。 */
class DesktopPlatformLifecycleBridge(
    private val notify: (String, String) -> Unit = ::postMacLocalNotification,
) : PlatformLifecycleBridge, AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val foreground = MutableStateFlow(false)
    override val isForeground = foreground.asStateFlow()
    private val listener = AWTEventListener { refresh() }
    init {
        if (!GraphicsEnvironment.isHeadless()) {
            Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.WINDOW_EVENT_MASK or AWTEvent.WINDOW_FOCUS_EVENT_MASK)
            refresh()
        }
    }
    private fun refresh() {
        EventQueue.invokeLater { if (!closed.get()) foreground.value = Window.getWindows().any { it.isVisible && it.isActive } }
    }
    override fun postLocalNotification(title: String, body: String) { if (!closed.get()) notify(title, body) }
    override fun close() {
        closed.set(true)
        if (!GraphicsEnvironment.isHeadless()) Toolkit.getDefaultToolkit().removeAWTEventListener(listener)
        foreground.value = false
    }
}

private fun postMacLocalNotification(title: String, body: String) {
    if (GraphicsEnvironment.isHeadless() || !System.getProperty("os.name").startsWith("Mac")) return
    CompletableFuture.runAsync {
        // 内容只作为 argv 传入，避免将通知正文解释成 AppleScript。
        val script = "on run argv\ndisplay notification (item 2 of argv) with title (item 1 of argv)\nend run"
        runCatching {
            val process = ProcessBuilder("/usr/bin/osascript", "-e", script, title, body)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroy()
        }
    }
}
