package com.promenar.infinity.ui.runtime

import androidx.compose.runtime.*
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DESKTOP_NETWORK_CACHE_TTL_MS = 8_000L

private object DesktopNetworkSnapshotCache {
    private data class Snapshot(val status: String, val atNanos: Long)

    @Volatile
    private var cached: Snapshot? = null

    fun getFresh(nowNanos: Long = System.nanoTime()): String? {
        val current = cached ?: return null
        val ageMs = (nowNanos - current.atNanos) / 1_000_000L
        return if (ageMs in 0..DESKTOP_NETWORK_CACHE_TTL_MS) current.status else null
    }

    fun put(status: String, nowNanos: Long = System.nanoTime()) {
        cached = Snapshot(status, nowNanos)
    }
}

/** 只在打开或重新聚焦且 TTL 过期时读取本机接口，不发外网请求。 */
@Composable
internal actual fun runtimePlatformNetwork(active: Boolean): RuntimeNetworkState {
    val initial = remember { DesktopNetworkSnapshotCache.getFresh() ?: "暂无观测" }
    val access by produceState(initial, active) {
        if (!active) return@produceState
        val fresh = DesktopNetworkSnapshotCache.getFresh()
        if (fresh != null) {
            value = fresh
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val usable = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().any { nic ->
                    nic.isUp && !nic.isLoopback && nic.inetAddresses.toList().any {
                        !it.isLinkLocalAddress && !it.isLoopbackAddress
                    }
                }
                if (usable) "接口可用" else "未连接"
            }.getOrDefault("暂无观测").also { DesktopNetworkSnapshotCache.put(it) }
        }
    }
    return RuntimeNetworkState(listOf("本机网络" to access, "系统代理" to "未观测", "内置网络服务" to "此端不提供"))
}
