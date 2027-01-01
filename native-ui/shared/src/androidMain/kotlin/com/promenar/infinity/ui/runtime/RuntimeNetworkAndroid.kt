package com.promenar.infinity.ui.runtime

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.network.PublicNetworkStatus
import com.promenar.infinity.data.proxy.*
import com.promenar.infinity.data.tailnet.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private val peerGate = RuntimeProbeGate()
private val proxyGate = RuntimeProbeGate()

@Composable
internal actual fun runtimePlatformNetwork(active: Boolean): RuntimeNetworkState {
    val app = LocalContext.current.applicationContext as? InfinityApplication
    val empty = remember { RuntimeNetworkState(listOf("系统公网" to "暂无观测")) }
    val snapshot by produceState(empty, app, active) {
        if (!active || app == null) return@produceState
        try {
            val source = withContext(Dispatchers.IO) {
                val tail = app.tailnetManager
                val proxy = app.builtInProxyManager
                combine(app.publicNetworkMonitor.status, tail.state, proxy.state) { network, mesh, outbound ->
                    val access = when (network) {
                        PublicNetworkStatus.CONNECTED -> "已验证"
                        PublicNetworkStatus.LIMITED -> "未验证"
                        PublicNetworkStatus.OFFLINE -> "未连接"
                    }
                    RuntimeNetworkState(listOf("系统公网" to access),
                        listOf(mesh.service(tail), outbound.service(proxy)))
                }
            }
            source.flowOn(Dispatchers.IO).collect { value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            value = empty
        }
    }
    return snapshot
}

private fun TailnetState.service(controller: TailnetController): RuntimeNetworkService {
    val targets = probePeers().map { peer ->
        val name = peer.name.ifBlank { peer.dnsName.orEmpty().ifBlank { "未命名设备" } }
        RuntimeNetworkTarget("peer:${peer.ips}", "对端 $name", "探测", peerGate) {
            val current = controller.state.value.probePeers().find { it.ips == peer.ips && it.name == peer.name }
            if (current == null) "设备已离线" else controller.ping(current).probeLabel()
        }
    }
    val label = when (phase) {
        TailnetPhase.UNAVAILABLE -> "不可用"
        TailnetPhase.DISABLED -> "未启用"
        TailnetPhase.STOPPED -> "已停止"
        TailnetPhase.STARTING -> "连接中"
        TailnetPhase.NEEDS_LOGIN -> "待登录"
        TailnetPhase.RUNNING -> if (targets.isEmpty()) "无在线对端" else "运行中"
        TailnetPhase.FAILED -> "连接失败"
    }
    return RuntimeNetworkService("内置 Tailscale", label, phase == TailnetPhase.RUNNING,
        phase == TailnetPhase.FAILED || phase == TailnetPhase.NEEDS_LOGIN, targets)
}

private fun BuiltInProxyState.service(controller: BuiltInProxyController): RuntimeNetworkService {
    val fallback = running && !fallbackReason.isNullOrBlank()
    val label = when (phase) {
        BuiltInProxyPhase.UNAVAILABLE -> "不可用"
        BuiltInProxyPhase.STOPPED -> if (!enabled) "未启用" else "已停止"
        BuiltInProxyPhase.STARTING -> "启动中"
        BuiltInProxyPhase.RUNNING -> if (fallback) "已回退" else "运行中"
        BuiltInProxyPhase.ERROR -> "运行异常"
    }
    val target = probeNode()?.let { node ->
        val prefix = if (fallback) "备用" else "节点"
        RuntimeNetworkTarget("node:${node.id}", "$prefix ${node.name}", "测速", proxyGate) {
            if (controller.state.value.probeNode() != node) "节点已切换"
            else controller.testLatency(listOf(node.id)).singleOrNull().probeLabel(node.id)
        }
    }
    return RuntimeNetworkService("内置代理 · mihomo", label, running,
        fallback || phase == BuiltInProxyPhase.ERROR, listOfNotNull(target))
}
