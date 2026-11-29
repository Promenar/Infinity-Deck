package com.promenar.infinity.data.exec

import com.promenar.infinity.data.tailnet.TailnetEndpointSource
import com.promenar.infinity.data.tailnet.TailnetHosts
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.data.tailnet.TailnetProxyAddress
import com.promenar.infinity.data.tailnet.TailnetProxyEndpoint
import com.promenar.infinity.data.tailnet.TailnetProxySelector
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** 在宿主进程内转发 TCP。代理凭据只用于本次 loopback 握手。 */
internal class HostTailnetConnect(
    private val source: TailnetEndpointSource,
    private val peers: () -> List<TailnetPeer>,
    private val refreshPeers: (suspend () -> List<TailnetPeer>)? = null,
) {
    fun serve(args: List<String>, client: HostToolConnection, input: DataInputStream, output: DataOutputStream, socket: Socket) {
        fun sendError(message: String) = output.writeHostToolFrame(2, message.toByteArray(Charsets.UTF_8))
        val localClosed = AtomicBoolean(false)
        val exitFrameFinished = CountDownLatch(1)
        val exit = try {
            require(args.size == 2)
            val host = if (args[0] == "--match" || args[0] == "--resolve") args[1] else args[0]
            require(host.isNotBlank() && !host.startsWith('-') && host.none { it.isISOControl() || it.isWhitespace() })
            val literal = TailnetHosts.parseAddressLiteral(host)
            val address = literal ?: host.toByteArray(Charsets.UTF_8).also {
                require(it.size <= 255 && ':' !in host && '[' !in host && ']' !in host)
            }
            when (args[0]) {
                "--match" -> {
                    val name = TailnetHosts.normalize(host)
                    val matched = source.isTailnetHost(host) &&
                        (literal != null || '.' in name || peersWithColdRefresh().any { matchesName(it, name) })
                    if (matched) 0 else 1
                }
                "--resolve" -> {
                    val addresses = resolve(host, literal)
                    addresses.forEach { output.writeHostToolFrame(1, "$it\n".toByteArray(Charsets.UTF_8)) }
                    if (addresses.isEmpty()) 1 else 0
                }
                else -> {
                    val port = args[1].toIntOrNull()
                    require(port != null && port in 1..65535)
                    val addressType = when (literal?.size) {
                        4 -> 1
                        16 -> 4
                        else -> 3
                    }
                    client.watchPeerHangup {
                        localClosed.set(true)
                        runCatching(socket::close)
                    }.use {
                        val remote = try {
                            val endpoint = source.awaitEndpoint(TailnetProxySelector.ROUTE_WAIT_MS)
                                ?: throw IOException("内置 Tailscale 端点不可用。")
                            connect(socket, endpoint, addressType, address, port)
                        } catch (failure: IOException) {
                            if (localClosed.get()) return@use 0
                            throw failure
                        }
                        relay(socket, remote, input, output, localClosed) {
                            // 给错误帧和退出帧留出发送时间，到期关闭仍阻塞的 Unix 写入。
                            if (!exitFrameFinished.await(EXIT_FRAME_WAIT_MS, TimeUnit.MILLISECONDS)) {
                                runCatching(client::close)
                            }
                        }
                    }
                }
            }
        } catch (_: IllegalArgumentException) {
            sendError("用法：tailnet-connect --match <host>、--resolve <host> 或 <host> <port>。\n")
            2
        } catch (_: IOException) {
            sendError("Tailnet 连接失败或流已中断。\n")
            1
        }
        val payload = ByteBuffer.allocate(Int.SIZE_BYTES).putInt(exit).array()
        try {
            output.writeHostToolFrame(3, payload)
        } catch (failure: IOException) {
            if (!localClosed.get()) throw failure
        } finally {
            exitFrameFinished.countDown()
        }
    }

    private fun peersWithColdRefresh(): List<TailnetPeer> = peers().ifEmpty {
        val refresh = refreshPeers ?: return@ifEmpty peers()
        // 在宿主工具连接的工作线程等待刷新，超时后重新读取最新节点缓存。
        runBlocking {
            withTimeoutOrNull(TailnetProxySelector.ROUTE_WAIT_MS) { refresh() } ?: peers()
        }
    }

    private fun resolve(host: String, literal: ByteArray?): List<String> {
        val name = TailnetHosts.normalize(host)
        return peersWithColdRefresh().asSequence().filter { peer ->
            if (literal != null) {
                peer.ips.any { TailnetHosts.parseAddressLiteral(it)?.contentEquals(literal) == true }
            } else {
                matchesName(peer, name)
            }
        }.flatMap { it.ips.asSequence() }
            .map(TailnetHosts::normalize)
            .filter { TailnetHosts.parseAddressLiteral(it) != null }
            .distinct()
            .toList()
    }

    private fun matchesName(peer: TailnetPeer, name: String): Boolean {
        val dnsName = peer.dnsName?.let(TailnetHosts::normalize)
        return name == TailnetHosts.normalize(peer.name) || name == dnsName || name == dnsName?.substringBefore('.')
    }

    private fun connect(
        socket: Socket,
        endpoint: TailnetProxyEndpoint,
        addressType: Int,
        address: ByteArray,
        port: Int,
    ): DataInputStream {
        socket.connect(TailnetProxyAddress.of(endpoint), CONNECT_TIMEOUT_MS)
        socket.soTimeout = HANDSHAKE_TIMEOUT_MS
        val input = DataInputStream(socket.getInputStream())
        val output = DataOutputStream(socket.getOutputStream())
        output.write(byteArrayOf(5, 1, 2))
        if (input.readUnsignedShort() != 0x0502) throw IOException("SOCKS5 认证方法不受支持。")
        val user = endpoint.user.toByteArray(Charsets.UTF_8)
        val password = endpoint.password.toByteArray(Charsets.UTF_8)
        if (user.size !in 1..255 || password.size !in 1..255) throw IOException("SOCKS5 凭据长度无效。")
        output.writeByte(1)
        output.writeByte(user.size)
        output.write(user)
        output.writeByte(password.size)
        output.write(password)
        if (input.readUnsignedShort() != 0x0100) throw IOException("SOCKS5 认证失败。")

        output.write(byteArrayOf(5, 1, 0, addressType.toByte()))
        if (addressType == 3) output.writeByte(address.size)
        output.write(address)
        output.writeShort(port)
        if (input.readUnsignedShort() != 0x0500 || input.readUnsignedByte() != 0) {
            throw IOException("SOCKS5 连接失败。")
        }
        val boundSize = when (input.readUnsignedByte()) {
            1 -> 4
            3 -> input.readUnsignedByte()
            4 -> 16
            else -> throw IOException("SOCKS5 响应地址类型无效。")
        }
        input.readFully(ByteArray(boundSize + 2))
        socket.soTimeout = 0
        return input
    }

    private fun relay(
        socket: Socket,
        remote: DataInputStream,
        input: DataInputStream,
        output: DataOutputStream,
        localClosed: AtomicBoolean,
        awaitFinalFrames: () -> Unit,
    ): Int {
        val inboundFailure = AtomicReference<IOException>()
        val stream = socket.getOutputStream()
        Thread({
            try {
                val bytes = ByteArray(MAX_HOST_TOOL_FRAME)
                var eof = false
                // 半关闭代理的写方向后仍读取控制帧，客户端断开时可关闭整个连接。
                while (true) {
                    // 帧边界上的 EOF 表示客户端关闭，帧内的 EOF 仍是协议错误。
                    val type = try {
                        input.readUnsignedByte()
                    } catch (_: EOFException) {
                        localClosed.set(true)
                        break
                    }
                    val size = input.readInt()
                    if (size !in 0..bytes.size) throw IOException("宿主工具帧长度无效。")
                    input.readFully(bytes, 0, size)
                    when (type) {
                        0 -> if (!eof) stream.write(bytes, 0, size)
                        4 -> {
                            if (size != 0) throw IOException("EOF 帧长度无效。")
                            if (!eof) socket.shutdownOutput()
                            eof = true
                        }
                        5 -> {
                            if (size != 4) throw IOException("信号帧长度无效。")
                            val signal = ByteBuffer.wrap(bytes).int
                            if (signal !in setOf(1, 2, 15)) throw IOException("信号不受支持。")
                            localClosed.set(true)
                            break
                        }
                        6 -> if (size != 4) throw IOException("窗口尺寸帧长度无效。")
                        else -> throw IOException("未知宿主工具帧。")
                    }
                }
            } catch (failure: IOException) {
                if (!localClosed.get()) inboundFailure.set(failure)
            } finally {
                runCatching(socket::close)
                awaitFinalFrames()
            }
        }, "infinity-tools-tailnet-input").apply {
            isDaemon = true
            start()
        }

        val bytes = ByteArray(16 * 1024)
        try {
            while (!localClosed.get()) {
                val count = remote.read(bytes)
                if (count < 0) break
                output.writeHostToolFrame(1, bytes, count)
            }
        } catch (failure: IOException) {
            if (!localClosed.get()) throw failure
        }
        inboundFailure.get()?.let { throw it }
        return 0
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 5_000
        const val HANDSHAKE_TIMEOUT_MS = 35_000
        const val EXIT_FRAME_WAIT_MS = 1_000L
    }
}
