package com.promenar.infinity.data.exec

import com.promenar.infinity.platform.defaultPlatformCapabilities
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex

/** 同一会话的本机档位写入与命令启动共用短租约。 */
internal object DesktopCommandStartGuard {
    private class Entry(val mutex: Mutex = Mutex(), var references: Int = 0)

    private val entries = ConcurrentHashMap<String, Entry>()

    suspend fun acquire(sessionId: String): AutoCloseable {
        val entry = checkNotNull(entries.compute(sessionId) { _, current ->
            (current ?: Entry()).also { it.references += 1 }
        })
        try {
            entry.mutex.lock()
        } catch (failure: Throwable) {
            releaseReference(sessionId, entry)
            throw failure
        }
        return AutoCloseable {
            entry.mutex.unlock()
            releaseReference(sessionId, entry)
        }
    }

    private fun releaseReference(sessionId: String, entry: Entry) {
        entries.compute(sessionId) { _, current ->
            check(current === entry && entry.references > 0)
            entry.references -= 1
            entry.takeIf { it.references > 0 }
        }
    }
}

internal suspend fun withDesktopCommandModeWrite(sessionId: String, write: suspend () -> Unit) {
    if (defaultPlatformCapabilities().isDesktop) {
        DesktopCommandStartGuard.acquire(sessionId).use { write() }
    } else write()
}
