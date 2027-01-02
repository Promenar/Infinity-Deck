package com.promenar.infinity.plugins

import android.content.pm.ApplicationInfo
import android.os.SystemClock
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.plugins.PluginStore
import com.promenar.infinity.data.proxy.BuiltInProxyManager
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.network.PublicHttpPolicy
import java.io.Closeable
import java.io.IOException
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Credentials
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject

/** 同一设备出口对照。只允许空配置的隔离调试宿主，连接凭据在设备内临时生成。 */
internal object PluginSpeedLab {
    private const val HOST = "infinityware.work"

    suspend fun run(app: InfinityApplication, result: JSONObject) {
        check(AppBuildInfo.debug && app.packageName == "com.promenar.infinity.debug.barelab")
        check(app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        val samples = JSONArray()
        result.put("samples", samples).put("sameExit", true)
        withContext(Dispatchers.IO) {
            withTimeout(165_000L) {
                val manager = app.builtInProxyManager
                manager.start()
                val initial = manager.settings.value
                check(manager.available && app.builtInProxyStore.settingsReadable)
                check(!initial.enabled && !initial.hasAdvancedYaml && initial.nodes.isEmpty() &&
                    initial.subscriptions.isEmpty() && manager.endpoint.value == null)
                val store = checkNotNull(PluginStore.get(app))
                val started = SystemClock.elapsedRealtime()
                store.refresh()
                result.put("feedMs", SystemClock.elapsedRealtime() - started)
                Relay().use { relay ->
                    try {
                        val node = manager.importNodes(relay.node()).single()
                        check(node.name == "PluginLab" && node.server == "127.0.0.1" && node.port == relay.port)
                        manager.setEnabled(true)
                        check(manager.state.value.running && manager.endpoint.value != null)
                        result.put("running", true)
                        // 调试宿主启动时的其他连接会被白名单拒绝，核心会将该节点短暂标记为不可用。
                        // 单独记录这段流量，仅用官网探针恢复节点健康，不扩大目标范围。
                        sample(store, manager, relay, samples, "network", true, 10_000L)
                        // 等宿主的其他启动连接结束。只影响隔离测速，不计入下载用时。
                        kotlinx.coroutines.delay(4_000L)
                        result.put("healthyBefore", manager.state.value.healthyNodeCount)
                        val probe = manager.testLatency(
                            listOf(node.id), "https://$HOST/plugins/feed-v2.json", 6000L,
                        ).single()
                        result.put("probe", probe.ok).put("probeConnects", relay.connects.get())
                        check(probe.ok)
                        val before = relay.connects.get()
                        store.refresh()
                        result.put("feedConnects", relay.connects.get() - before)
                        for (direct in listOf(false, false, true)) {
                            sample(store, manager, relay, samples, "network", direct, 10_000L)
                        }
                        for (direct in listOf(true, false)) {
                            sample(store, manager, relay, samples, "developer", direct, 65_000L)
                        }
                    } finally {
                        withContext(NonCancellable) {
                            // 即使导入持久化后调用方被取消，也只移除本次创建的节点。
                            val own = manager.settings.value.nodes.singleOrNull {
                                it.name == "PluginLab" && it.server == "127.0.0.1" && it.port == relay.port
                            }
                            if (own != null) {
                                try {
                                    manager.setEnabled(false)
                                } finally {
                                    manager.removeNode(own.id)
                                }
                            }
                            result.put("connects", relay.connects.get() - result.optInt("probeConnects"))
                            val clean = manager.endpoint.value == null && manager.settings.value == initial
                            result.put("clean", clean)
                            check(clean)
                        }
                    }
                }
            }
        }
    }

    private suspend fun sample(
        store: PluginStore, manager: BuiltInProxyManager, relay: Relay, samples: JSONArray,
        id: String, direct: Boolean, budget: Long,
    ) {
        val row = JSONObject().put("plugin", id).put("mode", if (direct) "direct" else "auto")
        samples.put(row)
        val counts = relay.snapshot()
        val before = relay.connects.get()
        val stages = JSONArray()
        row.put("stages", stages)
        val started = SystemClock.elapsedRealtime()
        var plain = 0
        var builtin = 0
        try {
            val bytes = withTimeout(budget) {
                store.measureDownload(id, direct, onStage = { stages.put(it) }) {
                    when (it) {
                        "direct" -> plain++
                        "builtin" -> builtin++
                        else -> error("未知线路")
                    }
                }
            }
            check(if (direct) plain > 0 && builtin == 0 && relay.connects.get() == before
                else builtin > 0 && plain == 0 && relay.connects.get() > before)
            row.put("bytes", bytes)
        } catch (failure: Exception) {
            row.put("error", failure.javaClass.simpleName)
            currentCoroutineContext().ensureActive()
        } finally {
            val ms = SystemClock.elapsedRealtime() - started
            row.put("elapsedMs", ms).put("directRequests", plain).put("builtinRequests", builtin)
                .put("connects", relay.connects.get() - before)
            relay.snapshot().forEach { (stage, n) -> row.put(stage, n - counts.getValue(stage)) }
            row.put("healthy", manager.state.value.healthyNodeCount)
            if (row.has("bytes") && ms > 0) row.put("bytesPerSecond", row.getLong("bytes") * 1000L / ms)
        }
    }

    /** 只接收本轮内置核心发往官网的 CONNECT。TLS 仍由正式下载客户端端到端校验。 */
    private class Relay : Closeable {
        private val secret = UUID.randomUUID().toString()
        private val auth = Credentials.basic("lab", secret)
        private val listener = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val port = listener.localPort
        val connects = AtomicInteger()
        private val accepted = AtomicInteger()
        private val requested = AtomicInteger()
        private val authenticated = AtomicInteger()
        private val resolved = AtomicInteger()
        private val matched = AtomicInteger()
        private val literal = AtomicInteger()
        fun snapshot() = mapOf(
            "accepted" to accepted.get(), "requested" to requested.get(), "authenticated" to authenticated.get(),
            "publicDns" to resolved.get(), "matched" to matched.get(), "literal" to literal.get(),
        )

        // 目录客户端会保留长连接，不能让它占住后续 APK 的接入循环。
        private val sockets = ConcurrentHashMap.newKeySet<Socket>()
        private val slots = Semaphore(4)
        private val worker = thread(isDaemon = true, name = "PluginLab") {
            while (!listener.isClosed) {
                try {
                    val peer = listener.accept()
                    if (!slots.tryAcquire()) {
                        peer.close()
                        continue
                    }
                    sockets.add(peer)
                    accepted.incrementAndGet()
                    thread(isDaemon = true, name = "PluginLabTunnel") {
                        try {
                            peer.use { if (!listener.isClosed) forward(it) }
                        } catch (_: IOException) {
                            // 不记录请求头或凭据。
                        } finally {
                            sockets.remove(peer)
                            slots.release()
                        }
                    }
                } catch (_: IOException) {
                    if (listener.isClosed) break
                }
            }
        }

        fun node() = "http://lab:$secret@127.0.0.1:$port#PluginLab"

        private fun forward(peer: Socket) {
            peer.soTimeout = 3000
            val source = peer.getInputStream().source().buffer()
            val line = source.readUtf8LineStrict(256)
            if (!line.startsWith("CONNECT ") || !line.endsWith(":443 HTTP/1.1")) return
            val target = line.removePrefix("CONNECT ").removeSuffix(":443 HTTP/1.1")
            requested.incrementAndGet()
            var approved = false
            var complete = false
            for (i in 1..32) {
                val header = source.readUtf8LineStrict(1024)
                if (header.isEmpty()) {
                    complete = true
                    break
                }
                if (header.substringBefore(':').equals("Proxy-Authorization", ignoreCase = true)) {
                    val value = header.substringAfter(':').trim()
                    if (approved || !value.startsWith("Basic ", ignoreCase = true) || value.drop(6) != auth.drop(6)) return
                    approved = true
                }
            }
            if (!complete || !approved) return
            authenticated.incrementAndGet()
            // 只解析固定官网域名。即使核心预解析了目标，也仅允许本轮官网公网答案中的精确地址。
            val addresses = InetAddress.getAllByName(HOST)
            if (addresses.isEmpty() || addresses.any(PublicHttpPolicy::isPrivateOrLocalAddress)) return
            resolved.incrementAndGet()
            val destinations = if (target.equals(HOST, ignoreCase = true)) addresses.toList() else {
                addresses.filter {
                    val value = if (it is Inet6Address) "[${it.hostAddress}]" else it.hostAddress
                    value == target
                }.also { if (it.isNotEmpty()) literal.incrementAndGet() }
            }
            if (destinations.isEmpty()) return
            matched.incrementAndGet()
            for (address in destinations) {
                Socket(Proxy.NO_PROXY).use { origin ->
                    sockets.add(origin)
                    if (listener.isClosed) return
                    try {
                        origin.connect(InetSocketAddress(address, 443), 4000)
                    } catch (_: IOException) {
                        return@use
                    }
                    connects.incrementAndGet()
                    peer.getOutputStream().write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                    peer.soTimeout = 0
                    origin.soTimeout = 15_000
                    thread(isDaemon = true, name = "PluginLabUpload") {
                        try {
                            source.inputStream().copyTo(origin.getOutputStream(), 32 * 1024)
                        } catch (_: IOException) {
                            // 取消与正常结束均关闭双向隧道。
                        } finally {
                            runCatching { origin.close() }
                        }
                    }
                    origin.getInputStream().copyTo(peer.getOutputStream(), 32 * 1024)
                    return
                }
            }
        }

        override fun close() {
            listener.close()
            worker.join(1000)
            sockets.forEach { runCatching { it.close() } }
            sockets.clear()
        }
    }
}
