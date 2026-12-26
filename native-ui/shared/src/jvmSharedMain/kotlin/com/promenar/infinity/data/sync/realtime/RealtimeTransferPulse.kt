package com.promenar.infinity.data.sync.realtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ACTIVITY_WINDOW_MS = 600L

/** 每条链路的收发各自计时。连续分片只刷新时间戳，不为每帧派发协程或重绘。 */
internal class RealtimeTransferPulse(
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000L },
    private val onActivity: (Boolean) -> Unit,
) {
    private var last = 0L
    private var active = false

    @Synchronized
    fun record() {
        last = nowMillis()
        if (active) return
        active = true
        onActivity(true)
        scope.launch {
            var remaining = ACTIVITY_WINDOW_MS
            while (remaining > 0) {
                delay(remaining)
                remaining = checkExpiry()
            }
        }
    }

    @Synchronized
    private fun checkExpiry(): Long {
        val remaining = ACTIVITY_WINDOW_MS - (nowMillis() - last)
        if (remaining <= 0) {
            active = false
            onActivity(false)
        }
        return remaining
    }
}
