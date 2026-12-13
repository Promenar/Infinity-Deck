package com.promenar.infinity.startup.diagnostics

internal actual class AdbTraceDeadline(private val expiresAtNanos: Long) {
    actual fun check() {
        if (Thread.currentThread().isInterrupted || System.nanoTime() - expiresAtNanos >= 0) {
            throw IllegalStateException("诊断读取超时")
        }
    }
}
