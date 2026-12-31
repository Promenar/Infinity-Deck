package com.promenar.infinity.domain.runtime

import com.promenar.infinity.platform.LegacyContext
import kotlinx.coroutines.flow.Flow

enum class MemoryPressure { NORMAL, WARNING, CRITICAL }

/** 字节数。驻留内存已覆盖堆中驻留的部分，两者不能相加。缺测字段保持为空。 */
data class RuntimeMemory(
    val heapUsedBytes: Long,
    val heapCommittedBytes: Long,
    val heapLimitBytes: Long?,
    val rssBytes: Long?,
    val pressure: MemoryPressure?,
)

/** 仅在监测区可见时由后台线程按需读取。不会启动定时器。 */
fun readRuntimeMemory(context: LegacyContext? = null): RuntimeMemory {
    val runtime = Runtime.getRuntime()
    val committed = runtime.totalMemory()
    val free = runtime.freeMemory()
    val (resident, pressure) = platformRuntimeMemory(context)
    return RuntimeMemory(
        heapUsedBytes = (committed - free).coerceIn(0L, committed),
        heapCommittedBytes = committed,
        heapLimitBytes = runtime.maxMemory().takeIf { it in 1 until Long.MAX_VALUE },
        rssBytes = resident,
        pressure = pressure,
    )
}

internal expect fun platformRuntimeMemory(context: LegacyContext?): Pair<Long?, MemoryPressure?>

/** 仅发出系统推送的变化。未接收到事件不表示压力正常，当前值应以主动读取为准。 */
expect fun runtimeMemoryPressureEvents(context: LegacyContext? = null): Flow<MemoryPressure>
