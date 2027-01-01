package com.promenar.infinity.data.exec

import com.promenar.infinity.data.linux.LinuxResourceBudget
import com.promenar.infinity.data.linux.LinuxToolBridgeConfig
import com.promenar.infinity.data.tailnet.TailnetEndpointSource
import com.promenar.infinity.data.tailnet.TailnetHosts
import com.promenar.infinity.data.tailnet.TailnetPeer
import com.promenar.infinity.data.tailnet.TailnetProxyEndpoint
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.yield
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class HostToolBridgeServerTest {
    @get:Rule val temp = TemporaryFolder(File("/tmp"))

    @Test(timeout = 15_000)
    fun cancellingExitNotificationDoesNotSignalTheChildOrReportFalseExit() = fixture("""
        printf 'ready'
        /bin/cat
        exit 21
    """.trimIndent()) { server, launches, _ ->
        server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
            connect(lease.socket).use { client ->
                client.start(lease)
                val notified = CountDownLatch(1)
                val waiter = checkNotNull(launches.single().notifyOnCommandExit { notified.countDown() })
                waiter.interrupt()
                waiter.join(2_000)
                assertFalse(waiter.isAlive)
                assertEquals(1L, notified.count)
                assertTrue(launches.single().isAlive)
                client.send(4)
                assertEquals(21, client.frame().exit())
            }
        }
    }

    @Test(timeout = 15_000)
    fun duplexHeaderAndFramesPreserveBytesAndExitCode() = fixture("""
        printf 'warn' >&2
        /bin/cat
        exit 42
    """.trimIndent()) { server, _, _ ->
        server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
            connect(lease.socket).use { client ->
                client.header(lease)
                assertEquals("""{"ok":true}""", client.line())
                assertEquals(Frame(2, "warn".toByteArray().toList()), client.frame())
                val binary = byteArrayOf(0, 0xff.toByte(), 3, 10, 13)
                client.send(6, byteArrayOf(0, 80, 0, 24))
                client.send(0, binary)
                client.send(4)
                assertEquals(Frame(1, binary.toList()), client.frame())
                assertEquals(42, client.frame().exit())
            }
        }
    }

    @Test(timeout = 15_000)
    fun rejectsWrongUidBadHeadersUnknownToolsAndRevokedLeases() = fixture("exit 0", uid = 50) { server, launches, _ ->
        server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
            connect(lease.socket).use { client ->
                client.header(lease, version = 2)
                assertEquals("TOOL_HEADER", client.code())
            }
            connect(lease.socket).use { client ->
                client.header(lease, tool = "sh")
                assertEquals("TOOL_UNAVAILABLE", client.code())
            }
            connect(lease.socket).use { client ->
                client.header(lease, cwd = "/etc")
                assertEquals("TOOL_PATH", client.code())
            }
            lease.close()
            connect(lease.socket).use { client ->
                client.header(lease)
                assertEquals("TOOL_LEASE", client.code())
            }
        }
        assertTrue(launches.isEmpty())
    }.also {
        fixture("exit 0", uid = 50, peerUid = 51) { server, launches, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                connect(lease.socket).use { assertEquals(-1, it.input.read()) }
            }
            assertTrue(launches.isEmpty())
        }
    }

    @Test(timeout = 15_000)
    fun tailnetCommandsUseLinuxLeaseWithoutPackagedExecutables() {
        val source = TestTailnetSource()
        fixture("", includePackagedTools = false, tailnet = source.connector) { server, launches, _ ->
            assertTrue(server.available)
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                for (host in listOf("100.64.0.1", "fd7a:115c:a1e0::23", "host.ts.net", "host.private.test", "dev")) {
                    connect(lease.socket).use { client ->
                        client.startTailnet(lease, "--match", host)
                        assertEquals(0, client.frame().exit())
                    }
                }
                for (host in listOf("public.test", "local-machine")) {
                    connect(lease.socket).use { client ->
                        client.startTailnet(lease, "--match", host)
                        assertEquals(1, client.frame().exit())
                    }
                }
                connect(lease.socket).use { client ->
                    client.startTailnet(lease, "--resolve", "DEV.private.test.")
                    assertArrayEquals(
                        "100.64.0.5\nfd7a:115c:a1e0::5\n".toByteArray(),
                        client.stdout("100.64.0.5\nfd7a:115c:a1e0::5\n".length),
                    )
                    assertEquals(0, client.frame().exit())
                }
                connect(lease.socket).use { client ->
                    client.startTailnet(lease, "--resolve", "missing")
                    assertEquals(1, client.frame().exit())
                }
                for (arguments in listOf(listOf("dev", "65536"), listOf("bad\nhost", "22"), listOf("--match"))) {
                    connect(lease.socket).use { client ->
                        client.startTailnet(lease, *arguments.toTypedArray())
                        assertEquals(2, client.frame().type)
                        assertEquals(2, client.frame().exit())
                    }
                }
                lease.close()
                connect(lease.socket).use { client ->
                    client.header(lease, tool = "tailnet-connect", argv = listOf("--match", "dev"))
                    assertEquals("TOOL_LEASE", client.code())
                }
            }
            assertTrue(launches.isEmpty())
            assertEquals(0, source.awaits)
        }
        fixture("", peerUid = 51, includePackagedTools = false, tailnet = source.connector) { server, _, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                connect(lease.socket).use { assertEquals(-1, it.input.read()) }
            }
        }
    }

    @Test(timeout = 15_000)
    fun tailnetRefreshesColdPeerCacheOnlyForResolveAndEligibleShortNames() {
        val source = TestTailnetSource()
        val peer = TailnetPeer("dev", "dev.private.test", listOf("100.64.0.5"))
        val cached = AtomicReference(emptyList<TailnetPeer>())
        val refreshes = AtomicInteger()
        val connector = HostTailnetConnect(source, peers = cached::get, refreshPeers = {
            refreshes.incrementAndGet()
            yield()
            listOf(peer).also(cached::set)
        })
        fixture("", includePackagedTools = false, tailnet = connector) { server, _, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                fun match(host: String, exit: Int) = connect(lease.socket).use { client ->
                    client.startTailnet(lease, "--match", host)
                    assertEquals(exit, client.frame().exit())
                }
                fun resolve() = connect(lease.socket).use { client ->
                    client.startTailnet(lease, "--resolve", "DEV")
                    assertEquals("100.64.0.5\n", client.frame().text())
                    assertEquals(0, client.frame().exit())
                }
                match("100.64.0.5", 0)
                match("fd7a:115c:a1e0::5", 0)
                match("dev.ts.net", 0)
                match("public.test", 1)
                match("localhost", 1)
                assertEquals(0, refreshes.get())

                resolve()
                resolve()
                match("dev", 0)
                assertEquals(1, refreshes.get())

                cached.set(emptyList())
                match("dev", 0)
                match("unknown", 1)
                assertEquals(2, refreshes.get())
                assertEquals(0, source.awaits)
            }
        }
    }

    @Test(timeout = 15_000)
    fun tailnetColdRefreshTimeoutUsesLatestPeerCache() {
        val source = TestTailnetSource()
        val peer = TailnetPeer("dev", "dev.private.test", listOf("100.64.0.5"))
        val cached = AtomicReference(emptyList<TailnetPeer>())
        val connector = HostTailnetConnect(source, peers = cached::get, refreshPeers = {
            try {
                awaitCancellation()
            } finally {
                cached.set(listOf(peer))
            }
        })
        fixture("", includePackagedTools = false, tailnet = connector) { server, _, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                connect(lease.socket).use { client ->
                    client.startTailnet(lease, "--resolve", "dev")
                    assertEquals("100.64.0.5\n", client.frame().text())
                    assertEquals(0, client.frame().exit())
                }
            }
        }
    }

    @Test(timeout = 25_000)
    fun tailnetConnectAuthenticatesRealTimeEndpointAndRelaysBothDirections() {
        val source = TestTailnetSource()
        val packet = byteArrayOf(0, 0xff.toByte(), 3, 10, 13)
        val welcome = byteArrayOf(13, 0, 2)
        fixture("", includePackagedTools = false, tailnet = source.connector) { server, launches, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                val targets = listOf(
                    Triple("dev.private.test", 3, "dev.private.test".toByteArray()),
                    Triple("100.64.0.5", 1, byteArrayOf(100, 64, 0, 5)),
                    Triple("[fd7a:115c:a1e0::5]", 4, checkNotNull(TailnetHosts.parseAddressLiteral("fd7a:115c:a1e0::5"))),
                )
                for ((host, type, address) in targets) {
                    socksListener().use { proxy ->
                        source.endpoint = TailnetProxyEndpoint(proxy.localPort, "test-user-$type", "test-password-$type")
                        val endpoint = checkNotNull(source.endpoint)
                        val remote = proxy.exchange { input, output ->
                            checkSocksAuth(input, output, endpoint)
                            val requestHead = ByteArray(4).also(input::readFully)
                            assertArrayEquals(byteArrayOf(5, 1, 0, type.toByte()), requestHead)
                            if (type == 3) assertEquals(address.size, input.readUnsignedByte())
                            assertArrayEquals(address, ByteArray(address.size).also(input::readFully))
                            assertEquals(65535, input.readUnsignedShort())
                            output.write(socksSuccess + welcome)
                            assertArrayEquals(packet, ByteArray(packet.size).also(input::readFully))
                            assertEquals(-1, input.read())
                            output.write(packet)
                        }
                        connect(lease.socket).use { client ->
                            client.startTailnet(lease, host, "65535")
                            assertArrayEquals(welcome, client.stdout(welcome.size))
                            client.send(6, byteArrayOf(0, 80, 0, 24))
                            client.send(0, packet)
                            client.send(4)
                            assertArrayEquals(packet, client.stdout(packet.size))
                            assertEquals(0, client.frame().exit())
                        }
                        remote.get(5, TimeUnit.SECONDS)
                    }
                }
            }
            assertTrue(launches.isEmpty())
            assertEquals(3, source.awaits)
        }
    }

    @Test(timeout = 20_000)
    fun tailnetLocalCloseExitsCleanlyButTruncatedFrameFails() {
        val source = TestTailnetSource()
        fixture("", includePackagedTools = false, tailnet = source.connector) { server, _, _ ->
            server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                socksListener().use { proxy ->
                    val endpoint = TailnetProxyEndpoint(proxy.localPort, "test-user", "test-password")
                    source.endpoint = endpoint
                    val cases: List<Pair<Int, (Client) -> Unit>> = listOf(
                        0 to { it.shutdownOutput() },
                        0 to { it.send(5, ByteBuffer.allocate(Int.SIZE_BYTES).putInt(15).array()) },
                        1 to { it.truncateFrame() },
                    )
                    for ((exit, finish) in cases) {
                        val remote = proxy.exchange { input, output ->
                            checkSocksAuth(input, output, endpoint)
                            val request = byteArrayOf(5, 1, 0, 3, 3) + "dev".toByteArray() + byteArrayOf(0, 22)
                            assertArrayEquals(request, ByteArray(request.size).also(input::readFully))
                            output.write(socksSuccess + byteArrayOf(1))
                            assertEquals(-1, input.read())
                        }
                        connect(lease.socket).use { client ->
                            client.startTailnet(lease, "dev", "22")
                            assertArrayEquals(byteArrayOf(1), client.stdout(1))
                            finish(client)
                            if (exit != 0) assertEquals(2, client.frame().type)
                            assertEquals(exit, client.frame().exit())
                        }
                        remote.get(5, TimeUnit.SECONDS)
                    }
                }
            }
        }
    }

    @Test(timeout = 15_000)
    fun tailnetClosesClientIfFinalFramesCannotBeSent() {
        val stopFrame = ByteBuffer.allocate(9).put(5).putInt(4).putInt(15).array()
        checkTailnetClosesBlockedClient(stopFrame)
        checkTailnetClosesBlockedClient(byteArrayOf(0))
    }

    private fun checkTailnetClosesBlockedClient(finalFrame: ByteArray) {
        val source = TestTailnetSource()
        val writing = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val client = object : HostToolConnection {
            override val peerUid = 50
            override val input = object : ByteArrayInputStream(finalFrame) {
                override fun read(): Int {
                    assertTrue(writing.await(5, TimeUnit.SECONDS))
                    return super.read()
                }
            }
            override val output = object : OutputStream() {
                override fun write(value: Int) {
                    writing.countDown()
                    assertTrue(closed.await(5, TimeUnit.SECONDS))
                    throw IOException("本地连接已关闭")
                }
            }
            override fun headerTimeout(millis: Int) = Unit
            override fun close() = closed.countDown()
        }
        socksListener().use { proxy ->
            val endpoint = TailnetProxyEndpoint(proxy.localPort, "test-user", "test-password")
            source.endpoint = endpoint
            val remote = proxy.exchange { input, output ->
                checkSocksAuth(input, output, endpoint)
                input.readFully(ByteArray(10))
                output.write(socksSuccess + byteArrayOf(1))
                assertEquals(-1, input.read())
            }
            Socket().use { socket ->
                client.use {
                    val serving = CompletableFuture.runAsync {
                        try {
                            source.connector.serve(
                                listOf("dev", "22"), client, DataInputStream(client.input), DataOutputStream(client.output), socket,
                            )
                        } catch (_: IOException) {
                            // 宿主工具服务器会收尾已关闭连接上的写入失败。
                        }
                    }
                    assertTrue(writing.await(5, TimeUnit.SECONDS))
                    assertTrue("转发结束后本地连接仍阻塞", closed.await(3, TimeUnit.SECONDS))
                    serving.get(5, TimeUnit.SECONDS)
                }
            }
            remote.get(5, TimeUnit.SECONDS)
        }
    }

    @Test(timeout = 15_000)
    fun tailnetConnectReportsAuthenticationFailureInFrames() {
        val source = TestTailnetSource()
        fixture("", includePackagedTools = false, tailnet = source.connector) { server, _, _ ->
            socksListener().use { proxy ->
                val endpoint = TailnetProxyEndpoint(proxy.localPort, "test-user", "test-password")
                source.endpoint = endpoint
                val remote = proxy.exchange { input, output ->
                    checkSocksAuth(input, output, endpoint, accept = false)
                }
                server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                    connect(lease.socket).use { client ->
                        client.startTailnet(lease, "dev", "22")
                        val stderr = client.frame()
                        assertEquals(2, stderr.type)
                        assertFalse(stderr.text().contains(endpoint.password))
                        assertEquals(1, client.frame().exit())
                    }
                }
                remote.get(5, TimeUnit.SECONDS)
            }
        }
    }

    @Test(timeout = 15_000)
    fun revokingTailnetLeaseClosesBothSocketsDuringHandshake() {
        val source = TestTailnetSource()
        fixture("", includePackagedTools = false, tailnet = source.connector) { server, _, _ ->
            socksListener().use { proxy ->
                source.endpoint = TailnetProxyEndpoint(proxy.localPort, "test-user", "test-password")
                val greeting = CompletableFuture<Unit>()
                val remote = proxy.exchange { input, _ ->
                    assertArrayEquals(byteArrayOf(5, 1, 2), ByteArray(3).also(input::readFully))
                    greeting.complete(Unit)
                    assertEquals(-1, input.read())
                }
                server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
                    connect(lease.socket).use { client ->
                        client.startTailnet(lease, "dev", "22")
                        greeting.get(5, TimeUnit.SECONDS)
                        lease.close()
                        assertEquals(-1, client.input.read())
                        remote.get(5, TimeUnit.SECONDS)
                    }
                }
            }
        }
    }

    @Test(timeout = 15_000)
    fun forwardsSignalsAndRevocationReapsAllChildren() = fixture("""
        trap 'printf interrupted; exit 17' INT
        trap '' TERM
        printf ready
        while :; do /bin/sleep 0.03; done
    """.trimIndent()) { server, launches, signals ->
        server.openJobLease(mounts(), emptyMap(), budget).use { lease ->
            connect(lease.socket).use { client ->
                client.start(lease)
                repeat(3) { client.send(0, ByteArray(65_536)) }
                client.send(5, ByteBuffer.allocate(4).putInt(2).array())
                assertEquals("interrupted", client.frame().text())
                assertEquals(17, client.frame().exit())
            }
            connect(lease.socket).use { first ->
                connect(lease.socket).use { second ->
                    first.start(lease)
                    second.start(lease)
                    val firstClose = java.util.concurrent.CompletableFuture.runAsync(lease::close)
                    val secondClose = java.util.concurrent.CompletableFuture.runAsync(lease::close)
                    firstClose.get(2, TimeUnit.SECONDS)
                    secondClose.get(2, TimeUnit.SECONDS)
                    for (process in launches.drop(1)) assertTrue(process.waitFor(2, TimeUnit.SECONDS))
                    assertEquals(2, signals.count { it == 15 })
                    assertEquals(3, signals.count { it == 9 })
                }
            }
        }
    }

    private fun mounts() = HostToolPathTranslator(mapOf("/workspace" to temp.root))

    private fun fixture(
        script: String,
        uid: Int = 50,
        peerUid: Int = 50,
        includePackagedTools: Boolean = true,
        tailnet: HostTailnetConnect? = null,
        body: (HostToolBridgeServer, List<Process>, List<Int>) -> Unit,
    ) {
        if (includePackagedTools) assumeTrue(File("/usr/bin/perl").canExecute())
        val cache = temp.newFolder()
        val libs = temp.newFolder()
        File(libs, "libnxtoolshim.so").createNewFile()
        if (includePackagedTools) File(libs, "libnxrg.so").apply { writeText("#!/bin/sh\n$script\n"); setExecutable(true) }
        val tools = PackagedHostTools(libs)
        val launches = CopyOnWriteArrayList<Process>()
        val signals = CopyOnWriteArrayList<Int>()
        val runner = BuiltinCommandRunner(
            listOf("/usr/bin/perl", "-e", "setpgrp(0, 0); exec @ARGV or exit 127"), "/bin/sh",
            { group, signal ->
                signals += signal
                ProcessBuilder("/bin/kill", "-$signal", "-$group").redirectErrorStream(true).start().waitFor()
            },
            { File(cache, "scratch") },
        )
        val server = HostToolBridgeServer(cache, tools, GitHostBroker(tools, GitHostConfig(cache, tools)),
            { command -> runner.startHostTool(command) { group ->
                ProcessBuilder("/bin/kill", "-0", "-$group").redirectErrorStream(true).start().waitFor() == 0
            }.also { launches += it.process } },
            currentUid = { uid }, bind = { socket -> JvmListener(socket, peerUid) }, tailnetConnect = tailnet)
        server.use { body(it, launches, signals) }
        assertFalse(LinuxToolBridgeConfig.socket(cache).exists())
    }

    private data class Frame(val type: Int, val bytes: List<Byte>) {
        fun exit(): Int {
            assertEquals(3, type)
            return ByteBuffer.wrap(bytes.toByteArray()).int
        }
        fun text() = bytes.toByteArray().toString(Charsets.UTF_8)
    }

    private class Client(private val channel: SocketChannel) : AutoCloseable {
        val input = DataInputStream(ChannelInput(channel))
        private val output = DataOutputStream(ChannelOutput(channel))

        fun header(
            lease: HostToolBridgeServer.JobLease,
            version: Int = 1,
            tool: String = "rg",
            cwd: String = "/workspace",
            argv: List<String> = listOf("pattern"),
        ) {
            val request = buildJsonObject {
                put("v", version)
                put("nonce", lease.environment.getValue(LinuxToolBridgeConfig.ENV_NONCE))
                put("tool", tool)
                put("cwd", cwd)
                putJsonArray("argv") { argv.forEach { add(it) } }
                putJsonObject("env") { put("LD_PRELOAD", "/missing") }
                putJsonObject("tty") {
                    for (stream in listOf("in", "out", "err")) put(stream, false)
                    put("cols", 0)
                    put("rows", 0)
                }
            }
            output.write("$request\n".toByteArray())
        }
        fun start(lease: HostToolBridgeServer.JobLease) {
            header(lease)
            assertEquals("""{"ok":true}""", line())
            assertEquals("ready", frame().text())
        }
        fun startTailnet(lease: HostToolBridgeServer.JobLease, vararg args: String) {
            header(lease, tool = "tailnet-connect", argv = args.toList())
            assertEquals("""{"ok":true}""", line())
        }
        fun stdout(size: Int): ByteArray {
            val received = ByteArrayOutputStream()
            while (received.size() < size) {
                val frame = frame()
                assertEquals(1, frame.type)
                received.write(frame.bytes.toByteArray())
            }
            return received.toByteArray()
        }
        fun send(type: Int, data: ByteArray = byteArrayOf()) {
            output.writeByte(type)
            output.writeInt(data.size)
            output.write(data)
        }
        fun shutdownOutput() { channel.shutdownOutput() }
        fun truncateFrame() {
            output.writeByte(0)
            shutdownOutput()
        }
        fun line() = buildString {
            while (true) {
                val byte = input.readUnsignedByte()
                if (byte == 10) break
                append(byte.toChar())
            }
        }
        fun code() = Json.parseToJsonElement(line()).jsonObject.getValue("code").jsonPrimitive.content
        fun frame(): Frame {
            val type = input.readUnsignedByte()
            val length = input.readInt()
            return Frame(type, ByteArray(length).also(input::readFully).toList())
        }
        override fun close() = channel.close()
    }

    private class JvmListener(private val socket: File, private val uid: Int) : HostToolListener {
        private val listener = openJvmToolSocket(socket)
        override fun accept(): HostToolConnection {
            val channel = listener.accept()
            return object : HostToolConnection {
                override val peerUid = uid
                override val input = ChannelInput(channel)
                override val output = ChannelOutput(channel)
                override fun headerTimeout(millis: Int) = Unit
                override fun close() = channel.close()
            }
        }

        override fun close() {
            listener.close()
            Files.deleteIfExists(socket.toPath())
        }
    }

    private class ChannelInput(private val channel: SocketChannel) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) == -1) -1 else one[0].toInt() and 0xff
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int) = channel.read(ByteBuffer.wrap(bytes, offset, length))
    }

    private class ChannelOutput(private val channel: SocketChannel) : OutputStream() {
        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()))
        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            val buffer = ByteBuffer.wrap(bytes, offset, length)
            while (buffer.hasRemaining()) channel.write(buffer)
        }
    }

    private class TestTailnetSource : TailnetEndpointSource {
        @Volatile var endpoint: TailnetProxyEndpoint? = null
        @Volatile var awaits = 0
        override fun currentEndpoint() = endpoint
        override fun awaitEndpoint(timeoutMillis: Long): TailnetProxyEndpoint? {
            awaits++
            return endpoint
        }
        override fun isTailnetHost(host: String) = TailnetHosts.isTailnetHost(host, "private.test", peerNames = null)
        val connector = HostTailnetConnect(this, peers = {
            listOf(TailnetPeer("dev", "dev.private.test", listOf("100.64.0.5", "fd7a:115c:a1e0::5")))
        })
    }

    private companion object {
        val budget = LinuxResourceBudget(512L * 1024 * 1024, listOf(0, 1), 2)
        val socksSuccess = byteArrayOf(5, 0, 0, 1, 0, 0, 0, 0, 0, 0)
        fun connect(socket: File) = Client(SocketChannel.open(UnixDomainSocketAddress.of(socket.path)))
        fun socksListener() = ServerSocket(0, 1, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        fun ServerSocket.exchange(conversation: (DataInputStream, DataOutputStream) -> Unit) =
            CompletableFuture.runAsync {
                accept().use { socket ->
                    socket.soTimeout = 5_000
                    conversation(DataInputStream(socket.getInputStream()), DataOutputStream(socket.getOutputStream()))
                }
            }
        fun checkSocksAuth(
            input: DataInputStream,
            output: DataOutputStream,
            endpoint: TailnetProxyEndpoint,
            accept: Boolean = true,
        ) {
            assertArrayEquals(byteArrayOf(5, 1, 2), ByteArray(3).also(input::readFully))
            output.write(byteArrayOf(5, 2))
            assertEquals(1, input.readUnsignedByte())
            assertEquals(endpoint.user, ByteArray(input.readUnsignedByte()).also(input::readFully).decodeToString())
            assertEquals(endpoint.password, ByteArray(input.readUnsignedByte()).also(input::readFully).decodeToString())
            output.write(byteArrayOf(1, if (accept) 0 else 1))
        }
    }
}

/** Android 编译桩只有 open()，在 JVM 上调用 Java 16 的 Unix socket 重载。 */
internal fun openJvmToolSocket(socket: File): ServerSocketChannel =
    (ServerSocketChannel::class.java.getMethod("open", java.net.ProtocolFamily::class.java)
        .invoke(null, StandardProtocolFamily.UNIX) as ServerSocketChannel)
        .bind(UnixDomainSocketAddress.of(socket.path))
