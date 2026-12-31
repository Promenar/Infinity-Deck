package com.promenar.infinity.domain.runtime

import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.platform.LegacyContext
import java.util.function.IntConsumer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

private object RuntimeMemoryNative {
    @JvmStatic external fun snapshot(): LongArray
    @JvmStatic external fun subscribe(listener: IntConsumer): Long
    @JvmStatic external fun unsubscribe(handle: Long)
}

// 预览、非 Apple Silicon 环境和旧版原生桥仍可单独读取 JVM 堆。
private val macMemoryAvailable by lazy {
    try {
        MacChromeBridge.load()
        true
    } catch (_: Exception) {
        false
    } catch (_: LinkageError) {
        false
    }
}

internal fun dispatchPressure(value: Int): MemoryPressure? = when (value) {
    1 -> MemoryPressure.NORMAL
    2 -> MemoryPressure.WARNING
    4 -> MemoryPressure.CRITICAL
    else -> null
}

internal actual fun platformRuntimeMemory(context: LegacyContext?): Pair<Long?, MemoryPressure?> {
    val sample = if (!macMemoryAvailable) null else try {
        RuntimeMemoryNative.snapshot()
    } catch (_: UnsatisfiedLinkError) {
        null
    }
    return sample?.getOrNull(0)?.takeIf { it > 0L } to
        sample?.getOrNull(1)?.let { dispatchPressure(it.toInt()) }
}

actual fun runtimeMemoryPressureEvents(context: LegacyContext?): Flow<MemoryPressure> =
    callbackFlow<MemoryPressure> {
        val handle = if (!macMemoryAvailable) 0L else try {
            RuntimeMemoryNative.subscribe { value -> dispatchPressure(value)?.let { trySend(it) } }
        } catch (_: UnsatisfiedLinkError) {
            0L
        }
        if (handle == 0L) {
            close()
            return@callbackFlow
        }
        awaitClose { RuntimeMemoryNative.unsubscribe(handle) }
    }.flowOn(Dispatchers.IO)
