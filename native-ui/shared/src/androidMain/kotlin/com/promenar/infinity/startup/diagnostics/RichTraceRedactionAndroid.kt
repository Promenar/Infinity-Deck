package com.promenar.infinity.startup.diagnostics

import android.os.CancellationSignal

internal actual class AdbTraceDeadline(
    private val expiresAtNanos: Long,
    val cancellation: CancellationSignal? = null,
    private val monotonicNanos: () -> Long = System::nanoTime,
) {
    actual fun check() {
        if (Thread.currentThread().isInterrupted || monotonicNanos() - expiresAtNanos >= 0) throw AdbTraceTimeout()
    }
}
