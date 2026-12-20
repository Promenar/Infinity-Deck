package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import com.promenar.infinity.data.sync.protocol.SyncEndpoint
import com.promenar.infinity.data.sync.protocol.SyncEndpointType
import com.promenar.infinity.data.sync.protocol.SyncEphemeralTls
import com.promenar.infinity.data.sync.protocol.SyncQrPayload
import com.promenar.infinity.data.sync.protocol.SyncWireProtocol
import com.promenar.infinity.data.sync.protocol.syncNumericAddress
import com.promenar.infinity.data.sync.transport.SyncNetworkDialer
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlinx.coroutines.CancellationException

class SyncResources : AutoCloseable {
    private val resources = linkedSetOf<AutoCloseable>()
    private var closed = false

    fun <T : AutoCloseable> track(resource: T): T {
        synchronized(resources) {
            resources.removeAll { it is Socket && it.isClosed }
            if (!closed) {
                resources.add(resource)
                return resource
            }
        }
        runCatching { resource.close() }
        throw CancellationException("同步已结束")
    }

    override fun close() {
        val owned = synchronized(resources) {
            if (closed) return
            closed = true
            resources.toList().also { resources.clear() }
        }
        owned.forEach { runCatching { it.close() } }
    }
}

class SyncPeerConnection(
    val socket: SSLSocket,
    val wire: SyncWireProtocol,
    private val rawSocket: Socket? = null,
) : AutoCloseable {
    override fun close() {
        runCatching { socket.close() }
        runCatching { rawSocket?.close() }
    }
}

class SyncPeerListener(
    tls: SyncEphemeralTls,
    addresses: List<InetAddress>,
    type: SyncEndpointType,
    private val resources: SyncResources,
    private val now: () -> Long,
) {
    private val listeners = addresses.mapNotNull { address ->
        try {
            resources.track(tls.createServerSocket(InetSocketAddress(address, 0))).apply { soTimeout = ACCEPT_POLL_MS }
        } catch (error: IOException) {
            if (error is SyncException) throw error
            null
        }
    }
    val endpoints = listeners.map { SyncEndpoint(type, it.inetAddress.hostAddress!!, it.localPort) }

    fun accept(deadline: Long, authenticate: (SyncWireProtocol) -> Boolean): SyncPeerConnection {
        if (listeners.isEmpty()) throw SyncException(SyncError.NETWORK)
        while (now() < deadline) {
            for (listener in listeners) {
                if (now() >= deadline) break
                val socket = acceptSocket(listener) ?: continue
                var accepted = false
                try {
                    val authDeadline = minOf(deadline, now() + HANDSHAKE_MS)
                    socket.soTimeout = (authDeadline - now()).coerceAtLeast(1).toInt()
                    socket.startHandshake()
                    val wire = SyncWireProtocol(socket, now).apply { readUntil(authDeadline) }
                    if (authenticate(wire)) {
                        accepted = true
                        return SyncPeerConnection(socket, wire)
                    }
                } catch (_: IOException) {
                    // 未认证连接结束后继续等待本次会话的配对或续传。
                } finally {
                    if (!accepted) runCatching { socket.close() }
                }
            }
        }
        throw SyncException(SyncError.EXPIRED)
    }

    private fun acceptSocket(listener: SSLServerSocket): SSLSocket? = try {
        resources.track(listener.accept() as SSLSocket)
    } catch (_: SocketTimeoutException) { null }

    private companion object { const val ACCEPT_POLL_MS = 100 }
}

fun connectSyncPeer(
    qr: SyncQrPayload,
    dialer: SyncNetworkDialer,
    resources: SyncResources,
    deadline: Long,
    now: () -> Long,
): SyncPeerConnection {
    var failedPin = false
    for (endpoint in dialer.endpoints(qr.endpoints)) {
        if (now() >= deadline) break
        val address = syncNumericAddress(endpoint.host) ?: continue
        var raw: Socket? = null
        var tls: SSLSocket? = null
        var connected = false
        try {
            raw = dialer.connect(endpoint, minOf(deadline - now(), DIAL_MS).coerceAtLeast(1).toInt(), resources::track)
            tls = resources.track(SyncEphemeralTls.createClientSocket(raw, InetSocketAddress(address, endpoint.port), qr.fingerprint))
            tls.soTimeout = minOf(deadline - now(), HANDSHAKE_MS).coerceAtLeast(1).toInt()
            tls.startHandshake()
            connected = true
            return SyncPeerConnection(tls, SyncWireProtocol(tls, now), raw)
        } catch (_: SSLException) {
            failedPin = true
        } catch (_: IOException) {
            // 当前候选地址不可达，继续尝试同一受控网络上的地址。
        } finally {
            if (!connected) {
                runCatching { raw?.close() }
                runCatching { tls?.close() }
            }
        }
    }
    if (failedPin) throw SyncException(SyncError.AUTHENTICATION)
    throw IOException("同步连接不可用")
}

const val HANDSHAKE_MS = 4_000L
private const val DIAL_MS = 1_500L
