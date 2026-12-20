package com.promenar.infinity.data.sync.realtime.discovery

import com.promenar.infinity.data.sync.realtime.DiscoveryEvent
import com.promenar.infinity.data.sync.realtime.DiscoveryLease
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.LocalEndpoint
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PeerDiscovery
import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.closeQuietly
import com.promenar.infinity.data.sync.realtime.transport.hexLower
import com.promenar.infinity.data.sync.realtime.transport.unscopedAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.Inet6Address
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

const val REALTIME_SYNC_SERVICE_TYPE = "_infd-sync._tcp.local."
const val VOICE_REALTIME_SYNC_SERVICE_TYPE = "_infvoice-sync._tcp.local."

fun buildServiceTxt(protocolVersion: Int): Map<String, String> {
    require(protocolVersion > 0) { "发现协议版本无效" }
    return mapOf("pv" to protocolVersion.toString())
}

fun resolveServiceEndpoints(path: LanPath, numericHosts: Iterable<String>, port: Int): List<NumericEndpoint> =
    numericHosts.mapNotNull { host ->
        val parsed = LanAddressPolicy.parseNumericEndpoint(host, port) ?: return@mapNotNull null
        val address = unscopedAddress(parsed.addressBytes)
        // 链路本地 IPv6 地址的作用域由接收侧的物理网卡赋值。
        val endpoint = if (address is Inet6Address && address.isLinkLocalAddress) {
            val zone = parsed.scopeInterfaceName
            if (zone != null && zone != path.interfaceName && zone != path.interfaceIndex.toString()) {
                return@mapNotNull null
            }
            NumericEndpoint(parsed.addressBytes, port, path.interfaceName)
        } else parsed
        endpoint.takeIf { LanAddressPolicy.isPeerOnLink(path, it) }
    }.distinct()

class JmDnsPeerDiscovery(
    private val paths: StateFlow<List<LanPath>>,
    val serviceType: String,
    private val acquireMulticastLock: ((String) -> AutoCloseable)?,
    private val createJmDns: (InetAddress, String) -> JmDNS,
) : PeerDiscovery, AutoCloseable {
    constructor(
        paths: StateFlow<List<LanPath>>,
        serviceType: String,
        acquireMulticastLock: ((String) -> AutoCloseable)? = null,
    ) : this(
        paths = paths,
        serviceType = serviceType,
        acquireMulticastLock = acquireMulticastLock,
        createJmDns = JmDNS::create,
    )

    constructor(
        paths: StateFlow<List<LanPath>>,
        acquireMulticastLock: ((String) -> AutoCloseable)? = null,
    ) : this(
        paths = paths,
        serviceType = REALTIME_SYNC_SERVICE_TYPE,
        acquireMulticastLock = acquireMulticastLock,
        createJmDns = JmDNS::create,
    )

    init {
        require(serviceType.isNotBlank()) { "发现服务类型不能为空" }
    }

    private val normalizedServiceType = normalizeServiceType(serviceType)
    private val instancePrefix = serviceType.substringBefore('.').trimStart('_').substringBefore('-').ifBlank { "infd" }
    private val multicastLockTag = serviceType.substringBefore('.').trimStart('_').ifBlank { "infd-sync" }
    private val scope = CoroutineScope(Dispatchers.IO)
    private val lock = Any()
    private val random = SecureRandom()
    private val instances = mutableMapOf<LanPath, Instance>()
    private val ownServices = ConcurrentHashMap.newKeySet<String>()
    private var closed = false

    private class Instance(val dns: JmDNS, val multicast: AutoCloseable?) {
        val listeners = mutableMapOf<ServiceListener, () -> Unit>()
        val services = mutableSetOf<ServiceInfo>()
    }

    init {
        scope.launch {
            paths.collect {
                synchronized(lock) {
                    val stale = instances.keys.filter { path -> path !in paths.value }
                    stale.forEach { path -> instances.remove(path)?.let(::dispose) }
                }
            }
        }
    }

    override suspend fun publish(path: LanPath, endpoint: LocalEndpoint): DiscoveryLease {
        require(endpoint.address == path.localAddress && endpoint.port in 1..65_535) { "发布地址与物理网卡不匹配" }
        val properties = buildServiceTxt(endpoint.protocolVersion)
        var lease: DiscoveryLease? = null
        try {
            return withContext(Dispatchers.IO) {
                synchronized(lock) {
                    val info = ServiceInfo.create(
                        serviceType, "$instancePrefix-${randomLabel()}", endpoint.port, 0, 0,
                        properties,
                    )
                    val instance = acquire(path)
                    val provisionalName = info.name.lowercase(Locale.ROOT)
                    ownServices.add(provisionalName)
                    try {
                        instance.dns.registerService(info)
                        instance.services.add(info)
                        val registeredName = info.name.lowercase(Locale.ROOT)
                        ownServices.add(registeredName)
                        if (registeredName != provisionalName) ownServices.remove(provisionalName)
                        object : DiscoveryLease {
                            override val serviceInstance = info.name
                            override val path = path

                            override fun close() {
                                synchronized(lock) {
                                    if (!instance.services.remove(info)) return
                                    try {
                                        instance.dns.unregisterService(info)
                                    } finally {
                                        ownServices.remove(registeredName)
                                        releaseIfUnused(path, instance)
                                    }
                                }
                            }
                        }.also { lease = it }
                    } catch (error: Throwable) {
                        runCatching { instance.dns.unregisterService(info) }
                        ownServices.remove(provisionalName)
                        releaseIfUnused(path, instance)
                        throw error
                    }
                }
            }
        } catch (error: Throwable) {
            withContext(NonCancellable + Dispatchers.IO) { lease?.closeQuietly() }
            throw error
        }
    }

    override fun browse(path: LanPath): Flow<DiscoveryEvent> = callbackFlow {
        val seen = mutableMapOf<String, DiscoveryEvent.Discovered>()
        val listener = object : ServiceListener {
            override fun serviceAdded(event: ServiceEvent) {
                if (!matchesServiceType(event.type)) return
                val key = event.name.lowercase(Locale.ROOT)
                if (key in ownServices || path !in paths.value) return
                event.dns.requestServiceInfo(serviceType, event.name, false)
            }

            override fun serviceResolved(event: ServiceEvent) {
                if (!matchesServiceType(event.type)) return
                val info = event.info ?: return
                if (info.type.isNotBlank() && !matchesServiceType(info.type)) return
                val key = event.name.lowercase(Locale.ROOT)
                if (key in ownServices || path !in paths.value) return
                val version = info.getPropertyString("pv")?.toIntOrNull()?.takeIf { it > 0 }
                val endpoints = resolveServiceEndpoints(path, info.hostAddresses.asIterable(), info.port)
                synchronized(seen) {
                    if (version == null || endpoints.isEmpty()) {
                        if (seen.remove(key) != null) emitEvent(DiscoveryEvent.Lost(event.name, path))
                    } else {
                        val resolved = DiscoveryEvent.Discovered(event.name, endpoints, version, path)
                        if (seen.put(key, resolved) != resolved) emitEvent(resolved)
                    }
                }
            }

            override fun serviceRemoved(event: ServiceEvent) {
                if (!matchesServiceType(event.type)) return
                synchronized(seen) {
                    if (seen.remove(event.name.lowercase(Locale.ROOT)) != null) emitEvent(DiscoveryEvent.Lost(event.name, path))
                }
            }

            private fun emitEvent(event: DiscoveryEvent) {
                if (trySend(event).isFailure) channel.close(IOException("发现事件队列无法接收"))
            }
        }
        var attached: Instance? = null
        try {
            withContext(Dispatchers.IO) {
                synchronized(lock) {
                    val instance = acquire(path)
                    attached = instance
                    instance.listeners[listener] = { channel.close() }
                    instance.dns.addServiceListener(serviceType, listener)
                }
            }
            awaitClose()
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                synchronized(lock) {
                    attached?.let { instance ->
                        if (instance.listeners.remove(listener) != null) {
                            try {
                                instance.dns.removeServiceListener(serviceType, listener)
                            } finally {
                                releaseIfUnused(path, instance)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun acquire(path: LanPath): Instance {
        if (closed || path !in paths.value) throw IOException("发现所用物理网卡代次已失效")
        return instances.getOrPut(path) {
            val multicast = if (path.isWifi) acquireMulticastLock?.invoke(multicastLockTag) else null
            try {
                val address = path.localAddress
                // JmDNS 查询绑定地址标签时直接使用占位名，避免反向 DNS 查询。
                val namedAddress = if (address is Inet6Address) {
                    Inet6Address.getByAddress("$instancePrefix-local", address.address, path.interfaceIndex)
                } else InetAddress.getByAddress("$instancePrefix-local", address.address)
                val dns = createJmDns(namedAddress, "$instancePrefix-host-${randomLabel()}")
                if (dns.inetAddress != path.localAddress) {
                    dns.closeQuietly()
                    throw IOException("组播发现未绑定到指定物理网卡地址")
                }
                Instance(dns, multicast)
            } catch (error: Throwable) {
                multicast?.closeQuietly()
                throw error
            }
        }
    }

    private fun randomLabel(): String = ByteArray(4).also(random::nextBytes).hexLower()

    private fun releaseIfUnused(path: LanPath, instance: Instance) {
        if (instance.listeners.isEmpty() && instance.services.isEmpty() && instances.remove(path, instance)) {
            dispose(instance)
        }
    }

    private fun matchesServiceType(candidate: String?): Boolean =
        candidate != null && normalizeServiceType(candidate) == normalizedServiceType

    private fun dispose(instance: Instance) {
        instance.listeners.values.forEach { it() }
        instance.listeners.keys.forEach { listener ->
            runCatching { instance.dns.removeServiceListener(serviceType, listener) }
        }
        instance.listeners.clear()
        val serviceNames = instance.services.map { it.name.lowercase(Locale.ROOT) }
        instance.services.clear()
        instance.dns.closeQuietly()
        serviceNames.forEach { ownServices.remove(it) }
        instance.multicast?.closeQuietly()
    }

    override fun close() {
        scope.cancel()
        synchronized(lock) {
            if (closed) return
            closed = true
            instances.values.forEach(::dispose)
            instances.clear()
        }
    }
}

private fun normalizeServiceType(type: String): String =
    type.trim().trimEnd('.').lowercase(Locale.ROOT)
