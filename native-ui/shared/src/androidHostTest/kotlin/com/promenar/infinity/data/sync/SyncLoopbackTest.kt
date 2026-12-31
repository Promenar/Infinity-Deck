package com.promenar.infinity.data.sync

import com.promenar.infinity.data.backup.*
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.sync.engine.*
import com.promenar.infinity.data.sync.protocol.*
import com.promenar.infinity.data.sync.transport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class SyncLoopbackTest {
    @get:Rule val temporary = TemporaryFolder()
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val now = { System.nanoTime() / 1_000_000 }

    @Test fun `估算刷新短期复用并可显式刷新及超时失效`() = runBlocking {
        val calls = AtomicInteger()
        val time = AtomicLong(1_000L)
        val networks = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val base = repository(FixtureSource(fixture(64)), FilePending(temporary.root.toPath().resolve("estimate-pending")))
        val store = object : SyncPackageStore by base {
            override suspend fun estimate() = mapOf(BackupLayer.CORE to BackupLayerStats(calls.incrementAndGet(), 64L))
        }
        val controller = SyncSessionController(
            this, temporary.root.toPath().resolve("estimate"), store,
            object : SyncLanProvider {
                override fun snapshot(): SyncLanSnapshot {
                    networks.trySend(Unit)
                    return SyncLanSnapshot(SyncNetworkSummary(wifiAvailable = true), listOf(loopback))
                }
                override val dialer = dialer()
            },
            SyncHotspotFactory { error("本测试不使用热点") }, "估算测试", now = time::get,
        )
        try {
            suspend fun refresh(force: Boolean = false) {
                controller.refreshEstimate(force)
                withTimeout(5_000) {
                    networks.receive()
                    controller.state.first { !it.isEstimating }
                }
            }
            refresh()
            assertEquals(1, calls.get())
            refresh()
            assertEquals(1, calls.get())
            refresh(force = true)
            assertEquals(2, calls.get())
            time.addAndGet(16_000L)
            refresh()
            assertEquals(3, calls.get())
        } finally { controller.close(); networks.close() }
    }

    @Test fun `真实 TLS 分块传输经过实际备份编解码和文件暂存入口`() = runBlocking {
        val directory = temporary.root.toPath()
        val bytes = fixture(SyncDefaults.CHUNK_BYTES * 2 + 347)
        val senderSource = FixtureSource(bytes)
        val receiverSource = FixtureSource(bytes)
        val pending = FilePending(directory.resolve("pending.iwb"))
        val restarted = CompletableDeferred<Unit>()
        val sender = controller(this, "send", repository(senderSource, FilePending(directory.resolve("unused.iwb"))))
        val receiver = controller(this, "receive", repository(receiverSource, pending), restart = { restarted.complete(Unit) })
        try {
            assertEquals(BackupLayer.entries.toSet(), sender.state.value.layers)
            assertTrue(sender.startSender())
            val uri = sender.await<SyncSessionState.QrReady>().uri
            assertTrue(receiver.startReceiver(uri))
            val client = receiver.await<SyncSessionState.Pairing>().confirmation
            val server = sender.await<SyncSessionState.Pairing>().confirmation
            assertEquals(server.securityCode, client.securityCode)
            assertTrue(Regex("[0-9]{3} [0-9]{3}").matches(client.securityCode))
            assertEquals("回环设备", client.senderName)
            assertEquals(BackupLayer.entries.toSet(), client.scope.layers)
            assertTrue(client.totalBytes > SyncDefaults.CHUNK_BYTES * 2)
            assertNull(pending.metadata)
            assertTrue(receiver.confirmReceive())
            receiver.await<SyncSessionState.Completed>()
            sender.await<SyncSessionState.Completed>()
            assertTrue(restarted.isCompleted)
            assertTrue(receiverSource.decoded.get() > 0)
            assertEquals(PendingRestorePhase.STAGED, pending.metadata?.phase)
            assertTrue(Files.isRegularFile(pending.file))
            assertFalse(Files.exists(pending.originalPath!!))
            assertTrue(Files.list(directory.resolve("receive")).use { it.findAny().isEmpty })
        } finally {
            sender.cancel()
            receiver.cancel()
            bytes.fill(0)
        }
    }

    @Test fun `错误指纹和令牌不能抢占会话且合法接收端仍可连接`() = runBlocking {
        val source = FixtureSource(fixture(32))
        val sender = controller(this, "send", repository(source, FilePending(temporary.newFolder().toPath().resolve("unused"))))
        val receiver = controller(this, "receive", repository(source, FilePending(temporary.newFolder().toPath().resolve("unused"))))
        try {
            assertTrue(sender.startSender())
            val uri = sender.await<SyncSessionState.QrReady>().uri
            assertTrue(receiver.startReceiver(changeQrField(uri, "fp", syncBase64(ByteArray(32)))))
            assertEquals(SyncError.AUTHENTICATION, receiver.await<SyncSessionState.Failed>().code)
            assertTrue(receiver.startReceiver(changeQrField(uri, "tok", syncBase64(ByteArray(16)))))
            assertEquals(SyncError.AUTHENTICATION, receiver.await<SyncSessionState.Failed>().code)
            assertTrue(receiver.startReceiver(uri))
            val confirmation = receiver.await<SyncSessionState.Pairing>().confirmation
            assertEquals(sender.await<SyncSessionState.Pairing>().confirmation.securityCode, confirmation.securityCode)
        } finally { sender.cancel(); receiver.cancel() }
    }

    @Test fun `持久偏移续传且已锁定会话拒绝新配对`() = runBlocking {
        val file = temporary.root.toPath().resolve("export.iwb")
        Files.write(file, fixture(SyncDefaults.CHUNK_BYTES * 2 + 73))
        val total = Files.size(file)
        val offer = testOffer(total, SyncTransferFiles.digest(file, total, coroutineContext))
        val socket = AtomicReference<Socket>()
        val connects = AtomicInteger()
        val firstChunk = CompletableDeferred<Unit>()
        val strangerRejected = CompletableDeferred<Unit>()
        val received = mutableListOf<Long>()
        val dir = temporary.newFolder().toPath()
        val alice = SyncResources()
        val bob = SyncResources()
        val mallory = SyncResources()
        val key = syncRandomBytes(32)
        val tls = SyncEphemeralTls.create()
        val listener = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, alice, now)
        val token = syncRandomBytes(16)
        SyncQrPayload.create(tls.fingerprint, token, listener.endpoints).use { senderQr ->
            SyncQrPayload.decode(senderQr.encode()).use { receiverQr ->
                SyncQrPayload.decode(senderQr.encode()).use { strangerQr ->
                    val deadline = now() + 12_000
                    val send = async(Dispatchers.IO) { SyncTransferEngine(now).send(senderQr, listener, deadline, offer, file, key, {}) {} }
                    val stranger = async(Dispatchers.IO) {
                        firstChunk.await()
                        connectSyncPeer(strangerQr, dialer(), mallory, now() + 5_000, now).use { peer ->
                            assertEquals("TLSv1.3", peer.socket.session.protocol)
                            peer.wire.readUntil(now() + 4_000)
                            peer.wire.write(SyncFrame.PAIR, PairRequest(strangerQr.sessionId))
                            val failed = assertThrows(SyncException::class.java) { peer.wire.next() }
                            assertEquals(SyncError.BUSY, failed.error)
                        }
                        strangerRejected.complete(Unit)
                    }
                    val receive = async(Dispatchers.IO) {
                        val controlled = SyncNetworkDialer { endpoint, timeout, track ->
                            if (connects.incrementAndGet() > 1 && !strangerRejected.isCompleted) throw java.io.IOException("等待测试连接")
                            dialer().connect(endpoint, timeout, track).also(socket::set)
                        }
                        SyncTransferEngine(now).receive(receiverQr, controlled, bob, deadline, dir,
                            confirm = { _, _, _ -> },
                            progress = { progress ->
                                received += progress.confirmedBytes
                                if (progress.confirmedBytes == SyncDefaults.CHUNK_BYTES.toLong() && firstChunk.complete(Unit)) socket.get().close()
                            },
                            stage = { target, password, _ ->
                                val expected = syncPassword(key)
                                try { assertTrue(expected.contentEquals(password)) } finally { expected.fill('\u0000') }
                                assertEquals(offer.packageDigest, SyncTransferFiles.digest(target, total, currentCoroutineContext()))
                            },
                        )
                    }
                    try {
                        withTimeout(15_000) { awaitAll(send, receive, stranger) }
                        assertTrue(connects.get() >= 2)
                        assertEquals(total, received.last())
                        assertTrue(received.zipWithNext().all { (before, after) -> before <= after })
                        assertTrue(received.count { it == SyncDefaults.CHUNK_BYTES.toLong() } >= 2)
                    } finally { alice.close(); bob.close(); mallory.close(); token.fill(0); key.fill(0) }
                }
            }
        }
    }

    @Test fun `配对后断线重连仍必须确认才能获取包口令`() = runBlocking {
        val file = Files.write(temporary.root.toPath().resolve("small.iwb"), byteArrayOf(1, 2, 3))
        val offer = testOffer(Files.size(file))
        val alice = SyncResources()
        val bob = SyncResources()
        val tls = SyncEphemeralTls.create()
        val server = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, alice, now)
        val token = syncRandomBytes(16)
        SyncQrPayload.create(tls.fingerprint, token, server.endpoints).use { senderQr ->
            SyncQrPayload.decode(senderQr.encode()).use { receiverQr ->
                val key = ByteArray(32)
                val deadline = now() + 8_000
                val running = async(Dispatchers.IO) { SyncTransferEngine(now).send(senderQr, server, deadline, offer, file, key, {}) {} }
                try {
                    withContext(Dispatchers.IO) {
                        val resume = connectSyncPeer(receiverQr, dialer(), bob, deadline, now).use { peer ->
                            val wire = peer.wire
                            wire.readUntil(deadline)
                            val auth = ByteArray(48)
                            token.copyInto(auth)
                            try {
                                wire.write(SyncFrame.PAIR, PairRequest(receiverQr.sessionId))
                                wire.send(SyncFrame.PAIR_PROOF, auth)
                            } finally { auth.fill(0) }
                            wire.receive(SyncFrame.PAIR_NONCE, 32).fill(0)
                            wire.read<SyncOffer>(SyncFrame.OFFER)
                            wire.receive(SyncFrame.RESUME_TOKEN, 32)
                        }
                        try {
                            connectSyncPeer(receiverQr, dialer(), bob, deadline, now).use { peer ->
                                val wire = peer.wire
                                wire.readUntil(deadline)
                                wire.write(SyncFrame.RESUME, ResumeRequest(receiverQr.sessionId, offer.manifestDigest, 0))
                                wire.send(SyncFrame.RESUME_PROOF, resume)
                                assertEquals(0L, wire.read<ResumeAck>(SyncFrame.RESUME_ACK).confirmedBytes)
                                wire.readUntil(now() + 300)
                                assertThrows(java.net.SocketTimeoutException::class.java) { wire.next() }
                                wire.readUntil(deadline)
                                wire.send(SyncFrame.CONFIRM)
                                wire.receive(SyncFrame.PASSWORD, 32).fill(0)
                                wire.receiveChunk().use { chunk ->
                                    assertEquals(0, chunk.index)
                                    wire.write(SyncFrame.CHUNK_ACK, ChunkAck(0, offer.totalBytes))
                                }
                                wire.write(SyncFrame.RESTORE_STAGED, RestoreStaged(offer.manifestDigest))
                                wire.receive(SyncFrame.COMPLETE, 0)
                            }
                        } finally { resume.fill(0) }
                    }
                    withTimeout(10_000) { running.await() }
                } finally { alice.close(); bob.close(); token.fill(0); key.fill(0) }
            }
        }
    }

    @Test fun `发送完末块后丢失末块确认应报告结果未核实`() = runBlocking {
        val file = Files.write(temporary.root.toPath().resolve("last.iwb"), byteArrayOf(1, 2, 3))
        val offer = testOffer(Files.size(file))
        val serverClockOffset = AtomicLong()
        val serverNow = { now() + serverClockOffset.get() }
        val alice = SyncResources()
        val bob = SyncResources()
        val tls = SyncEphemeralTls.create()
        val server = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, alice, serverNow)
        val token = syncRandomBytes(16)
        SyncQrPayload.create(tls.fingerprint, token, server.endpoints).use { senderQr ->
            SyncQrPayload.decode(senderQr.encode()).use { receiverQr ->
                val deadline = now() + 6_000
                val send = async(Dispatchers.IO) {
                    try {
                        SyncTransferEngine(serverNow).send(senderQr, server, deadline, offer, file, ByteArray(32), {}) {}
                        error("缺少对端暂存回执")
                    } catch (error: SyncException) { error.error }
                }
                try {
                    withContext(Dispatchers.IO) {
                        connectSyncPeer(receiverQr, dialer(), bob, deadline, now).use { peer ->
                            val wire = peer.wire
                            wire.readUntil(deadline)
                            val proof = ByteArray(48)
                            token.copyInto(proof)
                            try {
                                wire.write(SyncFrame.PAIR, PairRequest(receiverQr.sessionId))
                                wire.send(SyncFrame.PAIR_PROOF, proof)
                            } finally { proof.fill(0) }
                            wire.receive(SyncFrame.PAIR_NONCE, 32).fill(0)
                            wire.read<SyncOffer>(SyncFrame.OFFER)
                            wire.receive(SyncFrame.RESUME_TOKEN, 32).fill(0)
                            wire.send(SyncFrame.CONFIRM)
                            wire.receive(SyncFrame.PASSWORD, 32).fill(0)
                            wire.receiveChunk().use { assertEquals(3, it.length) }
                            serverClockOffset.set(31 * 60_000L)
                        }
                    }
                    assertEquals(SyncError.RESULT_UNCONFIRMED, withTimeout(8_000) { send.await() })
                } finally { alice.close(); bob.close(); token.fill(0) }
            }
        }
    }

    @Test fun `磁盘不足会向双端报告并拒绝接收`() = runBlocking {
        val source = FixtureSource(fixture(32))
        val pending = FilePending(temporary.root.toPath().resolve("pending.iwb"))
        val sender = controller(this, "send", repository(source, pending))
        val receiver = controller(this, "receive", repository(source, pending), available = { 1 })
        try {
            assertTrue(sender.startSender())
            assertTrue(receiver.startReceiver(sender.await<SyncSessionState.QrReady>().uri))
            assertEquals(SyncError.SPACE, receiver.await<SyncSessionState.Failed>().code)
            assertEquals(SyncError.SPACE, sender.await<SyncSessionState.Failed>().code)
            assertNull(pending.metadata)
        } finally { sender.cancel(); receiver.cancel() }
    }

    @Test fun `超限包拒发且原始亮码 TTL 到期后不能配对`() = runBlocking {
        val source = FixtureSource(fixture(32))
        val actual = repository(source, FilePending(temporary.root.toPath().resolve("pending.iwb")))
        val oversize = object : SyncPackageStore by actual {
            override suspend fun export(file: Path, layers: Set<BackupLayer>, password: CharArray): BackupResultSummary {
                FileChannel.open(file, CREATE_NEW, WRITE).use {
                    it.position(SyncDefaults.MAX_PACKAGE_BYTES)
                    it.write(ByteBuffer.wrap(byteArrayOf(1)))
                }
                return BackupResultSummary()
            }
        }
        val sender = controller(this, "send", oversize)
        assertTrue(sender.startSender())
        assertEquals(SyncError.PACKAGE_SIZE, sender.await<SyncSessionState.Failed>().code)
        val clock = AtomicLong(1_000)
        SyncResources().use { resources ->
            val tls = SyncEphemeralTls.create()
            val server = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, resources, clock::get)
            clock.addAndGet(SyncDefaults.QR_TTL_SECONDS * 1_000L)
            assertEquals(SyncError.EXPIRED, assertThrows(SyncException::class.java) {
                server.accept(301_000) { error("过期连接不能进入认证") }
            }.error)
        }
    }

    @Test fun `未来模式和未知能力会回复结构化错误且拒绝下载`() = runBlocking {
        for (unsupported in listOf(SyncError.UNSUPPORTED_MODE, SyncError.UNSUPPORTED_CAPABILITY)) {
            val valid = testOffer(8)
            val invalid = if (unsupported == SyncError.UNSUPPORTED_MODE) valid.copy(mode = "incremental")
                else valid.copy(requiredCapabilities = setOf("future_delta"))
            scriptedPeer(invalid, unsupported) { error("拒绝不兼容握手后不能进入传输") }
        }
    }

    @Test fun `错误分块摘要拒绝落盘并返回完整性错误`() = runBlocking {
        scriptedPeer(testOffer(8), SyncError.INTEGRITY) { wire ->
            wire.receive(SyncFrame.CONFIRM, 0)
            wire.send(SyncFrame.PASSWORD, ByteArray(32))
            val malformed = ByteBuffer.allocate(48 + 8).putInt(0).putLong(0).putInt(8).array()
            wire.send(SyncFrame.CHUNK, malformed)
        }
    }

    private suspend fun scriptedPeer(offer: SyncOffer, expected: SyncError, transmit: (SyncWireProtocol) -> Unit) = coroutineScope {
        val dir = temporary.newFolder().toPath()
        val alice = SyncResources()
        val bob = SyncResources()
        val tls = SyncEphemeralTls.create()
        val server = SyncPeerListener(tls, listOf(loopback), SyncEndpointType.LAN, alice, now)
        val token = syncRandomBytes(16)
        SyncQrPayload.create(tls.fingerprint, token, server.endpoints).use { qr ->
            val expiry = now() + 6_000
            val sender = async(Dispatchers.IO) {
                server.accept(expiry) { wire ->
                    wire.read<PairRequest>(SyncFrame.PAIR)
                    wire.receive(SyncFrame.PAIR_PROOF, 48).fill(0)
                    true
                }.use { peer ->
                    val wire = peer.wire
                    wire.readUntil(expiry)
                    wire.send(SyncFrame.PAIR_NONCE, ByteArray(32))
                    wire.write(SyncFrame.OFFER, offer)
                    if (expected == SyncError.INTEGRITY) {
                        wire.send(SyncFrame.RESUME_TOKEN, ByteArray(32))
                        transmit(wire)
                    }
                    assertEquals(expected, assertThrows(SyncException::class.java) { wire.next() }.error)
                }
            }
            try {
                val caught = try {
                    withContext(Dispatchers.IO) {
                        SyncTransferEngine(now).receive(qr, dialer(), bob, expiry, dir,
                            confirm = { _, _, _ -> }, progress = {}, stage = { _, _, _ -> error("无效数据不能暂存") })
                    }
                    error("应拒绝无效传输")
                } catch (error: SyncException) { error }
                assertEquals(expected, caught.error)
                assertFalse(Files.exists(dir.resolve("receive.iwb")))
                sender.await()
            } finally { alice.close(); bob.close(); token.fill(0) }
        }
    }

    private fun controller(
        scope: CoroutineScope, folder: String, store: SyncPackageStore,
        available: (Path) -> Long = { Long.MAX_VALUE },
        restart: suspend () -> Unit = {},
    ) = SyncSessionController(
        scope, temporary.root.toPath().resolve(folder), store,
        object : SyncLanProvider {
            override fun snapshot() = SyncLanSnapshot(SyncNetworkSummary(wifiAvailable = true), listOf(loopback))
            override val dialer = dialer()
        },
        SyncHotspotFactory { error("回环测试使用局域网") }, "回环设备", now, available, restart = restart,
    )

    private fun repository(source: FixtureSource, pending: FilePending): SyncPackageStore = RepositorySyncPackageStore(lazy {
        BackupRepository(source, DefaultBackupPackageCodec(), KtorWebDavBackupClient(), pending)
    })

    private fun dialer() = SyncNetworkDialer { endpoint, timeout, track ->
        Socket().also { socket ->
            track(socket)
            socket.connect(InetSocketAddress(loopback, endpoint.port), timeout)
        }
    }

    private fun testOffer(total: Long, hash: String = "1".repeat(64)) = SyncOffer(
        1, 3, SyncOffer.SNAPSHOT_REPLACE, SyncOffer.CAPABILITIES,
        SyncScope(setOf(BackupLayer.CORE), mapOf(BackupLayer.CORE to BackupLayerStats()), false),
        "0".repeat(64), hash, total, "测试设备",
    )

    private fun fixture(length: Int) = ByteArray(length).also { Random(771).nextBytes(it) }

    private fun changeQrField(uri: String, field: String, newValue: String): String {
        val prefix = uri.substringBeforeLast('/') + "/"
        val doc = decodeSyncBase64(uri.substringAfterLast('/'))!!.decodeToString()
        return prefix + syncBase64(doc.replace(Regex("\"${field}\":\"[^\"]+\""), "\"${field}\":\"${newValue}\"").encodeToByteArray())
    }

    private suspend inline fun <reified T : SyncSessionState> SyncSessionController.await(): T =
        withTimeout(15_000) { state.first { it.session is T }.session as T }

    private class FixtureSource(private val bytes: ByteArray) : BackupDataSource {
        val decoded = AtomicInteger()
        override suspend fun snapshot(content: Set<BackupContent>) = error("同步只使用流式快照")
        override suspend fun snapshotTo(layers: Set<BackupLayer>, directory: Path, encrypted: Boolean): BackupSnapshot {
            check(encrypted)
            val entries = mutableListOf(BackupSourceEntry("preferences.json", BackupLayer.CORE, BackupBlob.Bytes(byteArrayOf(123, 125))))
            if (BackupLayer.WORKSPACE_FILES in layers) entries += BackupSourceEntry("files/test.bin", BackupLayer.WORKSPACE_FILES, BackupBlob.Bytes(bytes))
            if (BackupLayer.SECRETS in layers) entries += BackupSourceEntry("secrets.json", BackupLayer.SECRETS, BackupBlob.Bytes(byteArrayOf(91, 93)))
            return BackupSnapshot(databaseSchemaVersion = 41, appVersion = "test", layers = layers, streamEntries = entries,
                includesBuiltInProxy = false.takeIf { BackupLayer.SECRETS in layers })
        }
        override suspend fun validateStaged(validated: ValidatedBackup) {
            val blob = validated.blobs.getValue("files/test.bin")
            assertTrue(blob.open().use { input ->
                val actual = input.readBytes()
                try { MessageDigest.isEqual(bytes, actual) } finally { actual.fill(0) }
            })
            decoded.incrementAndGet()
        }
        override suspend fun restore(validated: ValidatedBackup) = error("恢复交给启动期")
        override suspend fun recoverInterruptedRestore() = Unit
    }

    private class FilePending(val file: Path) : PendingRestoreStore {
        var metadata: PendingRestoreMetadata? = null
        var originalPath: Path? = null
        override fun begin(expectedTxId: String) = Unit
        override fun stage(expectedTxId: String, packageBytes: ByteArray, password: CharArray?) = error("禁止内存暂存")
        override fun stageFile(expectedTxId: String, path: Path, password: CharArray?): PendingRestoreMetadata {
            assertEquals(64, password?.size)
            originalPath = path
            Files.copy(path, file)
            val digest = MessageDigest.getInstance("SHA-256")
            Files.newInputStream(file).use { BackupStreams.copy(it, BackupStreams.DISCARD, SyncDefaults.MAX_PACKAGE_BYTES, digest) }
            return PendingRestoreMetadata(expectedTxId, digest.digest(), PendingRestorePhase.STAGING).also {
                metadata = it.copy(packageSha256 = it.packageSha256.copyOf())
            }
        }
        override fun authorize(expectedTxId: String) = checkNotNull(metadata).copy(phase = PendingRestorePhase.STAGED).also {
            assertEquals(expectedTxId, it.txId)
            metadata = it
        }
        override fun read(): PendingRestorePayload? = null
        override fun clear(expectedTxId: String) { Files.deleteIfExists(file); metadata = null }
        override fun cancel(expectedTxId: String) = clear(expectedTxId)
    }
}
