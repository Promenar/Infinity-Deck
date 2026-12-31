package com.promenar.infinity.domain.runtime

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Build
import com.promenar.infinity.platform.LegacyContext
import java.io.File
import java.io.IOException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

internal fun parseVmRssBytes(line: String): Long? {
    if (!line.startsWith("VmRSS:") || !line.endsWith(" kB")) return null
    return line.substringAfter(':').removeSuffix(" kB").trim().toLongOrNull()
        ?.takeIf { it in 1L..Long.MAX_VALUE / 1024 }?.times(1024)
}

private fun residentBytes(): Long? = try {
    File("/proc/self/status").useLines { lines -> lines.firstNotNullOfOrNull(::parseVmRssBytes) }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

internal actual fun platformRuntimeMemory(context: LegacyContext?): Pair<Long?, MemoryPressure?> {
    val pressure = try {
        context?.getSystemService(ActivityManager::class.java)?.let { manager ->
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            when {
                info.lowMemory -> MemoryPressure.WARNING
                info.totalMem > 0 -> MemoryPressure.NORMAL
                else -> null
            }
        }
    } catch (_: RuntimeException) {
        null
    }
    return residentBytes() to pressure
}

@Suppress("DEPRECATION")
internal fun trimPressure(level: Int): MemoryPressure? = when (level) {
    ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> MemoryPressure.CRITICAL
    ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
    ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> MemoryPressure.WARNING
    else -> null
}

@Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
actual fun runtimeMemoryPressureEvents(context: LegacyContext?): Flow<MemoryPressure> {
    // Android 14 起不再投递前台压力回调。切换至后台、界面不可见都不能当成内存告警。
    if (Build.VERSION.SDK_INT >= 34) return emptyFlow()
    val app = context?.applicationContext ?: return emptyFlow()
    return callbackFlow {
        val listener = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                trimPressure(level)?.let { trySend(it) }
            }
            override fun onLowMemory() { trySend(MemoryPressure.CRITICAL) }
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
        }
        app.registerComponentCallbacks(listener)
        awaitClose { app.unregisterComponentCallbacks(listener) }
    }
}
