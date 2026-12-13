package com.promenar.infinity.data.exec

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class HostToolProcess(
    val process: Process,
    private val group: Int,
    private val scratch: File,
    private val signaller: ProcessGroupSignaller,
    private val groupAlive: (Int) -> Boolean,
    private val memory: CommandMemoryWatch?,
) {
    private var killed = false

    @Synchronized
    fun signal(signal: Int): Boolean {
        if (killed) return true
        val delivered = runCatching { signaller.signal(group, signal) }.isSuccess
        if (signal == 9) {
            killed = delivered
            if (!delivered && process.isAlive) process.destroyForcibly()
        }
        return delivered
    }

    fun memoryExceeded() = memory?.let { commandMemoryExceeded(it, group, System.nanoTime() / 1_000_000) } == true

    fun release() {
        val delivered = signal(9) || signal(9)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
        if (delivered && process.waitFor(1, TimeUnit.SECONDS)) {
            while (groupAlive(group) && System.nanoTime() < deadline) Thread.sleep(10)
            if (!groupAlive(group)) {
                scratch.deleteRecursively()
                return
            }
        }
        throw IOException("无法确认宿主工具进程组已回收。")
    }
}
