package com.promenar.infinity.ui.runtime

import com.promenar.infinity.data.proxy.BuiltInProxyState
import com.promenar.infinity.data.proxy.ProxyLatencyResult
import com.promenar.infinity.data.proxy.ProxyNodeItem
import com.promenar.infinity.data.tailnet.*
import kotlin.math.roundToLong

internal data class RuntimeNetworkService(
    val name: String,
    val status: String,
    val running: Boolean = false,
    val warning: Boolean = false,
    val targets: List<RuntimeNetworkTarget> = emptyList(),
)

internal class RuntimeNetworkTarget(
    val key: String,
    val name: String,
    val action: String,
    val gate: RuntimeProbeGate,
    val probe: suspend () -> String,
)

internal data class RuntimeNetworkState(
    val facts: List<Pair<String, String>>,
    val services: List<RuntimeNetworkService> = emptyList(),
)

/** 每类服务同一时间只发一次探测，离开重进也共用上次发起的单调时刻。 */
internal class RuntimeProbeGate {
    private var busy = false
    private var last: Long? = null

    @Synchronized
    fun begin(now: Long = System.nanoTime() / 1_000_000): Boolean {
        if (busy || last?.let { now - it < 1_000 } == true) return false
        busy = true
        last = now
        return true
    }

    @Synchronized
    fun release() { busy = false }
}

internal fun TailnetState.probePeers(): List<TailnetPeer> =
    if (phase != TailnetPhase.RUNNING) emptyList()
    else peers.filter { it.online && it.ips.any(String::isNotBlank) }.distinctBy { it.ips }

internal fun TailnetPingResult?.probeLabel(): String {
    if (this == null) return "探测失败"
    if (timedOut) return "探测超时"
    if (error != null || path == null) return "探测失败"
    val route = when (path) {
        TailnetPaths.DIRECT -> "直连"
        TailnetPaths.PEER_RELAY -> "对端中转"
        TailnetPaths.DERP -> "中转"
        else -> "已响应"
    }
    val ms = latencyMs?.takeIf { it.isFinite() && it >= 0 } ?: return route
    return "$route ${if (ms > 0 && ms < 1) "<1" else ms.roundToLong()} ms"
}

internal fun BuiltInProxyState.probeNode(): ProxyNodeItem? =
    if (running) nodes.firstOrNull { it.enabled && it.id == activeNode } else null

internal fun ProxyLatencyResult?.probeLabel(id: String): String = when {
    this == null || name != id -> "测速失败"
    ok && delayMs != null && delayMs >= 0L -> "$delayMs ms"
    error == "测速超时" -> "测速超时"
    else -> "测速失败"
}
