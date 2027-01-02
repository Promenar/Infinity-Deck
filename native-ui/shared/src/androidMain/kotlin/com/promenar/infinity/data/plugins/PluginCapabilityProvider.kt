package com.promenar.infinity.data.plugins

import android.content.Context
import com.promenar.infinity.data.exec.PluginRuntime
import com.promenar.infinity.domain.capability.PluginCapabilities
import com.promenar.infinity.domain.capability.PluginCapabilityCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 仅供当前设备的内置智能体读取，不改变命令执行前的独立校验。 */
internal object PluginCapabilityProvider {
    private val cache = PluginCapabilityCache()
    private val lock = Mutex()

    suspend fun snapshot(context: Context): List<PluginCapabilities> = withContext(Dispatchers.IO) {
        val scope = currentCoroutineContext()
        lock.withLock {
            val store = PluginStore.get(context) ?: return@withLock emptyList()
            cache.snapshot(store::enabledNow) { entry ->
                scope.ensureActive()
                PluginRuntime.prepare(context, entry).use { it.capabilities.snapshot(entry) }
            }
        }
    }
}
