package com.promenar.infinity.domain.storage

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest

/** 单调时钟下一整秒内实际确认的字节数。预览缓存归入下行。 */
data class TransferRate(val second: Long, val down: Long, val up: Long)

/** 控制器持有，独立于页面生命周期。一个正在写入的桶和最近 60 个完整秒，不进入传输日志。 */
class TransferTraffic internal constructor(
    private val second: () -> Long = { System.nanoTime() / 1_000_000_000L },
) {
    private val buckets = arrayOfNulls<TransferRate>(61)
    private val latest = MutableStateFlow<Long?>(null)
    private var first = Long.MAX_VALUE

    /** 每次分块传输各用一个串行回调，从已验证的断点开始计量。 */
    internal fun track(direction: RemoteTransferDirection, offset: Long): (Long) -> Unit {
        var confirmed = offset
        return { current ->
            if (current > confirmed) {
                record(direction, current - confirmed)
                confirmed = current
            }
        }
    }

    @Synchronized
    private fun record(direction: RemoteTransferDirection, bytes: Long) {
        val now = second()
        val index = Math.floorMod(now, buckets.size.toLong()).toInt()
        val last = latest.value
        if (last == null || now - last > 60) first = now
        val previous = buckets[index]?.takeIf { it.second == now } ?: TransferRate(now, 0, 0)
        buckets[index] = if (direction == RemoteTransferDirection.UPLOAD) {
            previous.copy(up = previous.up + bytes)
        } else {
            previous.copy(down = previous.down + bytes)
        }
        if (last != now) latest.value = now
    }

    @Synchronized
    internal fun snapshot(): List<TransferRate> {
        val now = second()
        val end = latest.value ?: return emptyList()
        if (now - end > 60) return emptyList()
        return (maxOf(first, now - 60) until now).map { at ->
            buckets[Math.floorMod(at, buckets.size.toLong()).toInt()]?.takeIf { it.second == at }
                ?: TransferRate(at, 0, 0)
        }
    }

    /** 没有观察者时不启动计时。可见期间仅在整秒推进窗口，最后一个有效点过期即停。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val history: Flow<List<TransferRate>> = latest.flatMapLatest { last ->
        flow {
            emit(snapshot())
            while (last != null && second() - last <= 60) {
                delay(1_000L - Math.floorMod(System.nanoTime() / 1_000_000L, 1_000L))
                emit(snapshot())
            }
        }
    }
}
