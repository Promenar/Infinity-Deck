package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.sync.realtime.protocol.RealtimeIncomingTransfer
import com.promenar.infinity.data.sync.realtime.protocol.RealtimeWireProtocol
import com.promenar.infinity.data.sync.realtime.protocol.SYNC_CHUNK_BYTES
import com.promenar.infinity.data.sync.realtime.protocol.TransferDirection
import com.promenar.infinity.data.sync.realtime.protocol.WireFrame
import com.promenar.infinity.data.sync.realtime.protocol.WireLane
import com.promenar.infinity.data.sync.realtime.protocol.wipe
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealtimeWireProtocolTest {
    @Test
    fun `仅完成读写的非空增量和数据分片产生方向事件`(): Unit = runBlocking {
        val output = MemoryLink()
        val emitted = mutableListOf<TransferDirection>()
        val writer = RealtimeWireProtocol(output) { emitted.add(it) }
        val lane = WireLane(SyncLane.DATA)
        val control = listOf(
            WireFrame.Ping, WireFrame.Pong, WireFrame.Ack(lane, DurableAck("纪元", SyncLane.DATA, 2)),
            WireFrame.BaselineRequest(lane), WireFrame.BaselineBegin(lane, "纪元", 2),
            WireFrame.BaselineEnd(lane, ByteArray(32)),
            WireFrame.CasGet("a".repeat(64), 2), WireFrame.CasDataBegin("a".repeat(64), 2),
            WireFrame.CasDataEnd(ByteArray(32)),
        )
        control.forEach { writer.write(it) }
        val entry = Mutation(
            SyncLane.DATA, SyncDomain.MESSAGE, "测试", "消息",
            LamportVersion(1, DeviceId("a".repeat(64)), 1), byteArrayOf(7),
        )
        val data = listOf(
            WireFrame.Delta(lane, DeltaBatch("纪元", SyncLane.DATA, listOf(DeltaEntry(1, listOf(entry))))),
            WireFrame.BaselineChunk(lane, byteArrayOf(1)),
            WireFrame.CasDataChunk(byteArrayOf(2)),
        )
        assertFalse(writer.write(data.first()) { false })
        assertTrue(emitted.isEmpty())
        data.forEach { writer.write(it) }
        assertEquals(List(data.size) { TransferDirection.SEND }, emitted)
        emitted.clear()
        val reader = RealtimeWireProtocol(MemoryLink(output.outputStream.toByteArray())) { emitted.add(it) }
        repeat(control.size) { reader.read() }
        assertTrue(emitted.isEmpty())
        repeat(data.size) { reader.read().wipe() }
        assertEquals(List(data.size) { TransferDirection.RECEIVE }, emitted)
        val broken = MemoryLink(byteArrayOf(10, 0, 0, 0, 2, 1))
        expectSyncFailure<IOException> { RealtimeWireProtocol(broken) { emitted.add(it) }.read() }
        assertEquals(data.size, emitted.size)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `连续分片只更新一次活动状态且从最后一次真实读写计时`() = runTest {
        val changes = mutableListOf<Boolean>()
        val pulse = RealtimeTransferPulse(this, { testScheduler.currentTime }) { changes.add(it) }
        repeat(1000) { pulse.record() }
        advanceTimeBy(500)
        pulse.record()
        advanceTimeBy(599)
        assertEquals(listOf(true), changes)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(true, false), changes)
        pulse.record()
        assertEquals(listOf(true, false, true), changes)
    }

    @Test
    fun `同一监听端口按协商用途接受配对并对复制强制校验信任`(): Unit = runBlocking {
        withTimeout(12_000) {
            val server = RealtimeIdentityManager(MemoryRealtimeSecrets()).loadOrCreate()
            val client = RealtimeIdentityManager(MemoryRealtimeSecrets()).loadOrCreate()
            val active = AtomicBoolean()
            val serverVerifier = PeerTrustVerifier { id, fingerprint ->
                active.get() && id == client.deviceId && fingerprint.contentEquals(client.spkiSha256)
            }
            val clientVerifier = PeerTrustVerifier { id, fingerprint ->
                id == server.deviceId && fingerprint.contentEquals(server.spkiSha256)
            }
            LanSockets { _, endpoint -> endpoint.addressBytes.contentEquals(loopback.address) }.use { sockets ->
                sockets.replacePaths(listOf(path))
                val current = sockets.paths.value.single()
                sockets.listen(current, ListenerTls(server, LinkPurpose.PAIRING, serverVerifier, LinkPurpose.entries.toSet())).use { listener ->
                    val endpoint = NumericEndpoint(loopback.address, listener.boundPort)
                    suspend fun dial(purpose: LinkPurpose) = sockets.dial(
                        current, endpoint, DialTrust(client, purpose, server.spkiSha256, clientVerifier),
                    ) { Socket(Proxy.NO_PROXY) }

                    val pair = async { listener.accept().use { it.purpose } }
                    dial(LinkPurpose.PAIRING).use { assertEquals(LinkPurpose.PAIRING, it.purpose) }
                    assertEquals(LinkPurpose.PAIRING, pair.await())

                    val rejected = async { runCatching { listener.accept().close() } }
                    runCatching { dial(LinkPurpose.REPLICATION).close() }
                    assertTrue(rejected.await().isFailure)

                    active.set(true)
                    val accepted = async { listener.accept().use { it.purpose } }
                    dial(LinkPurpose.REPLICATION).use { assertEquals(LinkPurpose.REPLICATION, it.purpose) }
                    assertEquals(LinkPurpose.REPLICATION, accepted.await())
                }
            }
        }
    }

    @Test
    fun `拒绝过长和多余字节的入站帧并擦除凭据批次`(): Unit = runBlocking {
        fun header(type: Int, size: Int, trailing: ByteArray = byteArrayOf()): ByteArray =
            ByteArrayOutputStream().also {
                DataOutputStream(it).use { output ->
                    output.writeByte(type)
                    output.writeInt(size)
                    output.write(trailing)
                }
            }.toByteArray()

        expectSyncFailure<IOException> {
            RealtimeWireProtocol(MemoryLink(header(6, SYNC_CHUNK_BYTES + 21))).read()
        }
        expectSyncFailure<IOException> {
            RealtimeWireProtocol(MemoryLink(header(13, 1, byteArrayOf(0)))).read()
        }
        expectSyncFailure<IOException> {
            RealtimeWireProtocol(MemoryLink(header(16, 9, byteArrayOf(2) + ByteArray(8) { 1 }))).read()
        }

        val version = LamportVersion(1, DeviceId("a".repeat(64)), 1)
        val payload = byteArrayOf(2, 5, 7)
        val record = Mutation(SyncLane.SECRET, SyncDomain.CREDENTIALS, "凭据", "值", version, payload)
        val route = WireLane(SyncLane.SECRET, 4, 3)
        val encoded = MemoryLink()
        RealtimeWireProtocol(encoded).write(WireFrame.Delta(route, DeltaBatch("纪元", SyncLane.SECRET, listOf(DeltaEntry(1, listOf(record))))))
        val decoded = RealtimeWireProtocol(MemoryLink(encoded.outputStream.toByteArray())).read() as WireFrame.Delta
        assertEquals(route, decoded.route)
        val secret = checkNotNull(decoded.batch.entries.single().mutations.single().payload)
        assertArrayEquals(payload, secret)
        decoded.wipe()
        assertArrayEquals(ByteArray(payload.size), secret)
    }

    @Test
    fun `凭据基准达到摘要后才开放读取且私有临时文件随关闭移除`(): Unit = runBlocking {
        val directory = Files.createTempDirectory("realtime-wire-")
        try {
            val chunk = ByteArray(SYNC_CHUNK_BYTES) { (it % 247).toByte() }
            val end = byteArrayOf(3, 4, 5)
            val digest = MessageDigest.getInstance("SHA-256").apply { update(chunk); update(end) }.digest()
            RealtimeIncomingTransfer(directory, chunk.size.toLong() + end.size, secret = true).use { incoming ->
                incoming.append(chunk)
                incoming.append(end)
                incoming.verifiedInput(digest, chunk.size.toLong() + end.size).use { input ->
                    assertArrayEquals(chunk + end, input.readBytes())
                }
            }
            Files.list(directory).use { assertEquals(0L, it.count()) }
            RealtimeIncomingTransfer(directory, chunk.size.toLong()).use { incoming ->
                incoming.append(chunk)
                expectSyncFailure<IOException> { incoming.verifiedInput(ByteArray(32)).close() }
            }
            Files.list(directory).use { assertEquals(0L, it.count()) }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `实时同步的诊断白名单拒绝业务正文和无效值`() {
        val result = DiagnosticRedactor.projectStructuredFields("realtime_sync.event", mapOf(
            "action" to JsonPrimitive("基准"),
            "peerPrefix" to JsonPrimitive("abcd1234"),
            "lane" to JsonPrimitive("任意正文"),
            "appliedSeq" to JsonPrimitive(11),
            "qrUri" to JsonPrimitive("无效二维码测试字段"),
            "token" to JsonPrimitive("无效令牌测试字段"),
            "errorCode" to JsonPrimitive("任意正文"),
        ))
        assertEquals(JsonPrimitive("基准"), result["action"])
        assertEquals(JsonPrimitive("abcd1234"), result["peerPrefix"])
        assertEquals(JsonPrimitive(11L), result["appliedSeq"])
        assertFalse(result.keys.any { it in setOf("lane", "qrUri", "token", "errorCode") })
    }

    private class MemoryLink(bytes: ByteArray = byteArrayOf()) : SyncLink {
        override val purpose = LinkPurpose.REPLICATION
        override val peerDeviceId = DeviceId("b".repeat(64))
        override val peerSpkiSha256 = ByteArray(32) { 0xbb.toByte() }
        override val localPath = path
        override val remoteEndpoint = NumericEndpoint(loopback.address, 1)
        override val connectionGeneration = 1L
        override val inputStream = ByteArrayInputStream(bytes)
        override val outputStream = ByteArrayOutputStream()
        override val tlsProtocol = "TLSv1.3"
        override fun close() = Unit
    }

    private companion object {
        val loopback: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val path = LanPath(1, "lo", loopback, 8, 0, false, false)
    }
}
