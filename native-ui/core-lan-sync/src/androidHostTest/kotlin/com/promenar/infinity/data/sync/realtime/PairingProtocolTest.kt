package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.PAIRING_WINDOW_MS
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.sync.realtime.trust.PairingProtocol
import com.promenar.infinity.data.sync.realtime.trust.PairingQrTokenRegistry
import com.promenar.infinity.data.sync.realtime.trust.PairingRejectedException
import com.promenar.infinity.data.sync.realtime.trust.RealtimePairingQrPayload
import com.promenar.infinity.data.sync.realtime.trust.derivePairingTranscript
import com.promenar.infinity.data.sync.realtime.trust.pairingCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class PairingProtocolTest {
    @Test
    fun `正反向配对稳定绑定双方公钥随机数与相同核对码`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            val pair = PairingId("pair-reverse")
            val seconds = ByteArray(32) { 0x80.toByte() }
            val first = ByteArray(32) { 0x11 }
            val expected = derivePairingTranscript(a.spkiSha256, b.spkiSha256, first, seconds, pair)
            val canonical = if (a.deviceId < b.deviceId) a.spkiSha256 + b.spkiSha256 + first + seconds
                else b.spkiSha256 + a.spkiSha256 + seconds + first
            assertArrayEquals(
                MessageDigest.getInstance("SHA-256").digest(
                    "infinity-realtime-pair-v1".encodeToByteArray() + byteArrayOf(1, 1) + canonical + pair.value.encodeToByteArray(),
                ),
                expected,
            )
            assertArrayEquals(expected, derivePairingTranscript(b.spkiSha256, a.spkiSha256, seconds, first, pair))
            val normal = Fixture(a, b, pair)
            val inverse = Fixture(b, a, pair)
            val codes = ConcurrentLinkedQueue<String>()
            val forward = normal.exchange(randomA = fixedRandom(0x11), randomB = fixedRandom(0x80),
                confirmA = { codes.add(it.securityCode); true }, confirmB = { codes.add(it.securityCode); true })
            val reverse = inverse.exchange(randomA = fixedRandom(0x80), randomB = fixedRandom(0x11),
                confirmA = { codes.add(it.securityCode); true }, confirmB = { codes.add(it.securityCode); true })
            for (result in listOf(forward.first, forward.second, reverse.first, reverse.second)) {
                val record = result.getOrThrow()
                assertEquals(PeerTrustState.ACTIVE, record.state)
                assertArrayEquals(expected, record.transcriptHash)
            }
            assertEquals(List(4) { pairingCode(expected) }, codes.toList())
            assertTrue(Regex("[0-9]{3} [0-9]{3}").matches(codes.first()))
            assertEquals(
                listOf(PeerTrustState.SAS_PENDING, PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED, PeerTrustState.ACTIVE),
                normal.aStore.stateHistory.toList(),
            )
        }
    }

    @Test
    fun `摘要篡改、单端确认、超时与超长帧均不激活信任`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            val tampered = Fixture(a, b)
            val altered = tampered.exchange(tamperBTag = 3)
            assertTrue(altered.first.exceptionOrNull() is PairingRejectedException)
            assertTrue(altered.second.isFailure)
            assertFalse(tampered.activated())

            val declined = Fixture(a, b)
            val unilateral = declined.exchange(confirmA = { true }, confirmB = { false })
            assertTrue(unilateral.first.isFailure && unilateral.second.isFailure)
            assertFalse(declined.activated())

            val expired = Fixture(a, b)
            val late = expired.exchange(confirmA = {
                expired.now.addAndGet(PAIRING_WINDOW_MS + 1)
                true
            })
            assertTrue(late.first.isFailure && late.second.isFailure)
            assertFalse(expired.activated())

            val oversized = Fixture(a, b)
            val message = oversized.exchange(tamperAFrameLength = true)
            assertTrue(message.second.exceptionOrNull() is PairingRejectedException)
            assertFalse(oversized.activated())
        }
    }

    @Test
    fun `在三处落盘后断线可由新协议实例重放`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            for (crashState in listOf(PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED, PeerTrustState.ACTIVE)) {
                val fixture = Fixture(a, b, PairingId("resume-${crashState.code}"))
                val arrivals = AtomicInteger()
                val bothSas = CompletableDeferred<Unit>()
                val confirm: suspend (PairingChallenge) -> Boolean = {
                    if (arrivals.incrementAndGet() == 2) bothSas.complete(Unit)
                    bothSas.await()
                    true
                }
                val partial = fixture.exchange(crashAfterA = crashState, confirmA = confirm, confirmB = confirm)
                assertTrue(partial.first.isFailure && partial.second.isFailure)
                val persisted = checkNotNull(fixture.aStore.find(b.deviceId))
                assertEquals(crashState, persisted.state)
                val retriesA = AtomicInteger()
                val retriesB = AtomicInteger()
                val peerWasWaiting = fixture.bStore.find(a.deviceId)?.state == PeerTrustState.SAS_PENDING
                val resumed = fixture.exchange(resume = true,
                    confirmA = { retriesA.incrementAndGet(); true },
                    confirmB = { retriesB.incrementAndGet(); true })
                assertEquals(PeerTrustState.ACTIVE, resumed.first.getOrThrow().state)
                assertEquals(PeerTrustState.ACTIVE, resumed.second.getOrThrow().state)
                assertArrayEquals(persisted.transcriptHash, resumed.first.getOrThrow().transcriptHash)
                assertArrayEquals(persisted.transcriptHash, resumed.second.getOrThrow().transcriptHash)
                assertEquals(0, retriesA.get())
                assertEquals(if (peerWasWaiting) 1 else 0, retriesB.get())
                assertEquals(1, fixture.aStore.stateHistory.count { it == PeerTrustState.ACTIVE })
            }
        }
    }

    @Test
    fun `换证书、不同配对标识及过期候选无法恢复`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            val fixture = Fixture(a, b)
            fixture.exchange(crashAfterA = PeerTrustState.PREPARED)
            val replacement = identity()
            val replaced = fixture.exchange(resume = true, replaceB = replacement)
            assertTrue(replaced.first.exceptionOrNull() is PairingRejectedException)
            assertNull(fixture.aStore.find(replacement.deviceId))
            assertNull(fixture.aStore.find(b.deviceId)?.pairId)
            assertFalse(fixture.activated())

            val wrongId = Fixture(a, b)
            wrongId.exchange(crashAfterA = PeerTrustState.PREPARED)
            val wrong = wrongId.exchange(resume = true, attemptId = PairingId("wrong-id"))
            assertTrue(wrong.first.exceptionOrNull() is PairingRejectedException)
            assertNull(wrongId.aStore.find(b.deviceId)?.pairId)
            assertFalse(wrongId.activated())

            val wrongSpki = Fixture(a, b)
            wrongSpki.exchange(crashAfterA = PeerTrustState.PREPARED)
            wrongSpki.aStore.replaceStoredSpki(b.deviceId, replacement.spkiSha256)
            val spki = wrongSpki.exchange(resume = true)
            assertTrue(spki.first.exceptionOrNull() is PairingRejectedException)
            assertNull(wrongSpki.aStore.find(b.deviceId)?.pairId)

            val expired = Fixture(a, b)
            expired.exchange(crashAfterA = PeerTrustState.PREPARED)
            expired.now.addAndGet(PAIRING_WINDOW_MS + 1)
            val late = expired.exchange(resume = true)
            assertTrue(late.first.exceptionOrNull() is PairingRejectedException)
            assertNull(expired.aStore.find(b.deviceId)?.transcriptHash)
            assertFalse(expired.activated())
        }
    }

    @Test
    fun `二维码独立命名空间且并发认领仅成功一次`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            val fixture = Fixture(a, b)
            val endpoint = checkNotNull(LanAddressPolicy.parseNumericEndpoint("192.168.1.10", 9443))
            PairingQrTokenRegistry(fixture.now::get).use { registry ->
                registry.issue(b.spkiSha256, listOf(endpoint), 3).use { payload ->
                    val uri = payload.encode()
                    assertTrue(uri.startsWith(RealtimePairingQrPayload.PREFIX))
                    assertNull(RealtimePairingQrPayload.decode(uri.replace("realtime-pair", "sync")))
                    assertNull(RealtimePairingQrPayload.decode(uri, RealtimePairingQrPayload.VOICE_PREFIX))
                    val voiceUri = payload.encode(RealtimePairingQrPayload.VOICE_PREFIX)
                    assertTrue(voiceUri.startsWith(RealtimePairingQrPayload.VOICE_PREFIX))
                    assertNull(RealtimePairingQrPayload.decode(voiceUri))
                    checkNotNull(RealtimePairingQrPayload.decode(voiceUri, RealtimePairingQrPayload.VOICE_PREFIX)).close()
                    checkNotNull(RealtimePairingQrPayload.decode(uri)).use { decoded ->
                        assertArrayEquals(b.spkiSha256, decoded.spkiSha256)
                        assertEquals(listOf(endpoint), decoded.endpoints)
                        assertEquals(3, decoded.ttlSeconds)
                        val extracted = decoded.copyToken()
                        try {
                            assertFalse(decoded.toString().contains(uri))
                            val claimed = coroutineScope {
                                List(32) { async(Dispatchers.Default) { registry.claim(extracted) } }.awaitAll()
                            }
                            assertEquals(1, claimed.count { it })
                            assertFalse(registry.claim(extracted))
                        } finally {
                            extracted.fill(0)
                        }
                    }
                }
                registry.issue(b.spkiSha256, listOf(endpoint), 1).use { expired ->
                    fixture.now.addAndGet(1_000)
                    val token = expired.copyToken()
                    try {
                        assertFalse(registry.claim(token))
                    } finally {
                        token.fill(0)
                    }
                }
                registry.issue(b.spkiSha256, listOf(endpoint)).use { payload ->
                    val interrupted = fixture.exchange(registry = registry, payload = payload, disconnectAfterBHello = true)
                    assertTrue(interrupted.first.isFailure && interrupted.second.isFailure)
                    assertNull(fixture.aStore.find(b.deviceId))
                    assertNull(fixture.bStore.find(a.deviceId))
                    val otherId = Fixture(a, b, PairingId("other-pair"), fixture.now)
                        .exchange(registry = registry, payload = payload, retryQrAdmission = true)
                    assertTrue(otherId.second.exceptionOrNull() is PairingRejectedException)
                    val result = fixture.exchange(registry = registry, payload = payload, retryQrAdmission = true)
                    assertEquals(PeerTrustState.ACTIVE, result.first.getOrThrow().state)
                    assertEquals(PeerTrustState.ACTIVE, result.second.getOrThrow().state)
                    val token = payload.copyToken()
                    try {
                        assertTrue(registry.isBound(token, fixture.pairId, a.deviceId))
                        assertFalse(registry.claim(token))
                    } finally {
                        token.fill(0)
                    }
                    val replay = Fixture(a, b, now = fixture.now).exchange(registry = registry, payload = payload)
                    assertTrue(replay.first.isFailure)
                    assertTrue(replay.second.exceptionOrNull() is PairingRejectedException)
                }
            }
        }
    }

    @Test
    fun `撤销先提交时旧信任或连接代次的事务拒写`() = runTest {
        realTime {
            val a = identity()
            val b = identity()
            val fixture = Fixture(a, b)
            val (local, remote) = fixture.exchange()
            assertEquals(PeerTrustState.ACTIVE, remote.getOrThrow().state)
            val record = local.getOrThrow()
            val old = PeerFence(b.deviceId, record.trustGeneration, 1)
            val latest = old.copy(connectionGeneration = 2)
            fixture.aStore.selectConnection(latest)
            assertFalse(fixture.aStore.applyWithFence(old))
            assertTrue(fixture.aStore.applyWithFence(latest))
            coroutineScope {
                val queued = CompletableDeferred<Unit>()
                val revoked = CompletableDeferred<Unit>()
                val staleWrite = async {
                    queued.complete(Unit)
                    revoked.await()
                    fixture.aStore.applyWithFence(latest)
                }
                queued.await()
                val updated = fixture.aStore.transition(b.deviceId, record.trustGeneration, TrustEvent.Revoke)
                revoked.complete(Unit)
                assertEquals(PeerTrustState.REVOKED, updated.state)
                assertTrue(updated.trustGeneration > old.trustGeneration)
                assertFalse(staleWrite.await())
            }
        }
    }

    private class Fixture(
        private val a: DeviceIdentityHandle,
        private val b: DeviceIdentityHandle,
        val pairId: PairingId = PairingId("test-pair"),
        val now: AtomicLong = AtomicLong(1_800_000_000_000),
    ) {
        val aStore = InMemoryPeerTrustStore(a, now::get)
        val bStore = InMemoryPeerTrustStore(b, now::get)

        suspend fun activated(): Boolean = aStore.find(b.deviceId)?.state == PeerTrustState.ACTIVE ||
            bStore.find(a.deviceId)?.state == PeerTrustState.ACTIVE

        suspend fun exchange(
            resume: Boolean = false,
            attemptId: PairingId = pairId,
            crashAfterA: PeerTrustState? = null,
            replaceB: DeviceIdentityHandle = b,
            tamperBTag: Int? = null,
            tamperAFrameLength: Boolean = false,
            disconnectAfterBHello: Boolean = false,
            registry: PairingQrTokenRegistry? = null,
            payload: RealtimePairingQrPayload? = null,
            retryQrAdmission: Boolean = false,
            randomA: SecureRandom = SecureRandom(),
            randomB: SecureRandom = SecureRandom(),
            confirmA: suspend (PairingChallenge) -> Boolean = { true },
            confirmB: suspend (PairingChallenge) -> Boolean = { true },
        ): Pair<Result<PeerTrust>, Result<PeerTrust>> = withTimeout(8_000) {
            val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
            ServerSocket(0, 1, loopback).use { server ->
                Socket(Proxy.NO_PROXY).use { left ->
                    left.connect(InetSocketAddress(loopback, server.localPort), 2_000)
                    server.accept().use { right ->
                        left.soTimeout = 4_000
                        right.soTimeout = 4_000
                        val acceptStore = if (replaceB.deviceId == b.deviceId) bStore
                            else InMemoryPeerTrustStore(replaceB, now::get)
                        val initiator = PairingProtocol(aStore, clockMillis = now::get, random = randomA)
                        val responder = PairingProtocol(acceptStore, registry, now::get, randomB)
                        aStore.crashAfter = crashAfterA
                        val aLink = TestLink(left, replaceB, changeLength = tamperAFrameLength)
                        val bLink = TestLink(right, a, tamperTag = tamperBTag, disconnectAfterHello = disconnectAfterBHello)
                        val incoming = async {
                            runCatching {
                                responder.runResponder(bLink, "设备乙", "macOS", registry != null, confirmB)
                            }
                        }
                        val outgoing = runCatching {
                            initiator.runInitiator(aLink, attemptId, "设备甲", "Android", payload, resume, retryQrAdmission, confirmA)
                        }
                        outgoing to incoming.await()
                    }
                }
            }
        }
    }

    private class TestLink(
        private val socket: Socket,
        private val peer: DeviceIdentityHandle,
        tamperTag: Int? = null,
        changeLength: Boolean = false,
        disconnectAfterHello: Boolean = false,
    ) : SyncLink {
        override val purpose = LinkPurpose.PAIRING
        override val peerDeviceId = peer.deviceId
        override val peerSpkiSha256 get() = peer.spkiSha256
        override val localPath = LanPath(1, "lo", socket.localAddress, 8, 1, false, false)
        override val remoteEndpoint = NumericEndpoint(socket.inetAddress.address, socket.port)
        override val connectionGeneration = 1L
        override val tlsProtocol = "TLSv1.3"
        override val inputStream = socket.inputStream
        override val outputStream = object : OutputStream() {
            private val output = socket.getOutputStream()
            private var changed = false

            override fun write(value: Int) = output.write(value)

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                if (!changed && changeLength && length == 4) {
                    changed = true
                    output.write(byteArrayOf(0, 1, 0, 1))
                } else if (!changed && tamperTag != null && length > 4 && bytes[offset].toInt() == tamperTag) {
                    changed = true
                    val copy = bytes.copyOfRange(offset, offset + length)
                    copy[copy.lastIndex] = (copy.last().toInt() xor 1).toByte()
                    output.write(copy)
                } else {
                    output.write(bytes, offset, length)
                    if (disconnectAfterHello && length > 4 && bytes[offset].toInt() == 1) socket.close()
                }
            }

            override fun flush() = output.flush()
        }

        override fun close() = socket.close()
    }

    private fun fixedRandom(value: Int): SecureRandom = object : SecureRandom() {
        override fun nextBytes(bytes: ByteArray) = bytes.fill(value.toByte())
    }

    private suspend fun identity() = RealtimeIdentityManager(MemoryRealtimeSecrets()).loadOrCreate()

    private suspend fun realTime(block: suspend () -> Unit) = withContext(Dispatchers.Default) {
        withTimeout(30_000) { block() }
    }
}

internal class InMemoryPeerTrustStore(
    private val local: DeviceIdentityHandle,
    private val clockMillis: () -> Long,
) : PeerTrustStore {
    private val mutex = Mutex()
    private val records = mutableMapOf<DeviceId, PeerTrust>()
    private val connections = mutableMapOf<DeviceId, Long>()
    private val snapshots = MutableStateFlow<List<PeerTrust>>(emptyList())
    override val peers = snapshots.asStateFlow()
    val stateHistory = ConcurrentLinkedQueue<PeerTrustState>()
    var crashAfter: PeerTrustState? = null

    override suspend fun identity() = local

    override suspend fun find(deviceId: DeviceId): PeerTrust? = mutex.withLock { records[deviceId]?.snapshot() }

    override suspend fun transition(deviceId: DeviceId, expectedGeneration: Long, event: TrustEvent): PeerTrust =
        mutex.withLock {
            val current = records[deviceId]
            check(expectedGeneration == (current?.trustGeneration ?: 0L)) { "信任代次已变化" }
            val updated = when (event) {
                is TrustEvent.StartSas -> {
                    check(current == null || current.state == PeerTrustState.DISCOVERED || current.state == PeerTrustState.REVOKED)
                    check(event.expiresAtMs > clockMillis())
                    PeerTrust(deviceId, event.peerSpki, PeerTrustState.SAS_PENDING, expectedGeneration,
                        event.pairId, event.transcriptHash, event.expiresAtMs, event.displayName, event.platform,
                        updatedAtMs = clockMillis())
                }
                else -> applyEvent(checkNotNull(current), event)
            }.copy(trustGeneration = expectedGeneration + 1, updatedAtMs = clockMillis()).snapshot()
            records[deviceId] = updated
            snapshots.value = records.values.map { it.snapshot() }
            if (current?.state != updated.state) stateHistory.add(updated.state)
            if (current?.state != updated.state && updated.state == crashAfter) {
                crashAfter = null
                throw IOException("注入落盘后断线")
            }
            updated.snapshot()
        }

    private fun applyEvent(record: PeerTrust, event: TrustEvent): PeerTrust = when (event) {
        is TrustEvent.StartSas -> error("候选建立事件处理位置无效")
        is TrustEvent.ConfirmLocal -> {
            check(record.state == PeerTrustState.SAS_PENDING && record.pairId == event.pairId &&
                record.spkiSha256.contentEquals(event.peerSpki) && record.transcriptHash.contentEquals(event.transcriptHash) &&
                record.pairExpiresAtMs == event.expiresAtMs && event.expiresAtMs > clockMillis())
            record.copy(state = PeerTrustState.LOCAL_CONFIRMED, displayName = event.displayName, platform = event.platform)
        }
        is TrustEvent.MarkPrepared -> {
            check(record.state == PeerTrustState.LOCAL_CONFIRMED && record.pairId == event.pairId &&
                record.transcriptHash.contentEquals(event.transcriptHash) && checkNotNull(record.pairExpiresAtMs) > clockMillis())
            record.copy(state = PeerTrustState.PREPARED)
        }
        is TrustEvent.Activate -> {
            check(record.state == PeerTrustState.PREPARED && record.pairId == event.pairId &&
                checkNotNull(record.pairExpiresAtMs) > clockMillis())
            record.copy(state = PeerTrustState.ACTIVE)
        }
        TrustEvent.Pause -> {
            check(record.state == PeerTrustState.ACTIVE)
            record.copy(state = PeerTrustState.PAUSED)
        }
        TrustEvent.Resume -> {
            check(record.state == PeerTrustState.PAUSED)
            record.copy(state = PeerTrustState.ACTIVE)
        }
        TrustEvent.Revoke -> record.copy(state = PeerTrustState.REVOKED, pairId = null, transcriptHash = null, pairExpiresAtMs = null)
        is TrustEvent.UpdateMetadata -> record.copy(displayName = event.displayName, platform = event.platform)
        is TrustEvent.SetPeerSecretsEnabled -> record.copy(syncSecretsEnabled = event.enabled)
        is TrustEvent.ClearExpiredPending -> {
            check(record.pairId == event.pairId)
            val next = when (record.state) {
                PeerTrustState.SAS_PENDING, PeerTrustState.LOCAL_CONFIRMED, PeerTrustState.PREPARED -> PeerTrustState.DISCOVERED
                else -> record.state
            }
            record.copy(state = next, pairId = null, transcriptHash = null, pairExpiresAtMs = null)
        }
    }

    suspend fun selectConnection(fence: PeerFence) {
        mutex.withLock { connections[fence.deviceId] = fence.connectionGeneration }
    }

    suspend fun applyWithFence(fence: PeerFence): Boolean = mutex.withLock {
        val peer = records[fence.deviceId]
        peer?.state == PeerTrustState.ACTIVE && peer.trustGeneration == fence.trustGeneration &&
            connections[fence.deviceId] == fence.connectionGeneration
    }

    suspend fun replaceStoredSpki(deviceId: DeviceId, spki: ByteArray) {
        mutex.withLock { records[deviceId] = checkNotNull(records[deviceId]).copy(spkiSha256 = spki.copyOf()) }
    }

    private fun PeerTrust.snapshot() = copy(spkiSha256 = spkiSha256.copyOf(), transcriptHash = transcriptHash?.copyOf())
}
