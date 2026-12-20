package com.promenar.infinity.data.sync.realtime

import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.realtime.transport.LanSockets
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.sync.realtime.transport.socketIo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.Proxy
import java.net.Socket
import java.security.Security
import java.security.cert.CertificateException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLException

class RealtimeTlsAndIdentityTest {
    @Test
    fun `同步启动前读取的本机指纹与同步身份一致且凭据不进入备份`() = runTest {
        val storage = MemoryRealtimeSecrets()
        val manager = RealtimeIdentityManager(storage) { 1_800_000_000_000L }
        val deviceId = withContext(Dispatchers.IO) { manager.loadOrCreateLocalDeviceId() }
        assertTrue(deviceId.value.matches(Regex("[0-9a-f]{64}")))
        assertEquals(deviceId, manager.loadOrCreate().deviceId)
        assertEquals(deviceId, manager.existingLocalDeviceId())
        assertTrue(storage.ids().none { SecretCatalog.isBackupEligible(it, emptyList()) })
    }

    @Test
    fun `同步重建密钥后身份管理器按版本号重新读取公钥指纹`() = runTest {
        val entries = MemoryRealtimeSecrets()
        val storage = object : SecretStore by entries {
            override val changes = MutableStateFlow(0L)
            override fun put(id: SecretId, value: ByteArray) {
                entries.put(id, value)
                changes.update { it + 1 }
            }
        }
        val manager = RealtimeIdentityManager(storage)
        val first = withContext(Dispatchers.IO) { manager.loadOrCreateLocalDeviceId() }
        assertEquals(first, manager.loadOrCreate().deviceId)
        storage.put(SecretId("realtime_sync_identity_key_v1"), byteArrayOf(1, 2, 3))
        val rebuilt = withContext(Dispatchers.IO) { manager.loadOrCreateLocalDeviceId() }
        assertNotEquals(first, rebuilt)
        assertEquals(rebuilt, manager.loadOrCreate().deviceId)
    }

    @Test
    fun `重载及进入提前续签窗口后保持公钥和设备标识`() = runTest {
        val storage = MemoryRealtimeSecrets()
        var now = 1_800_000_000_000L
        suspend fun load() = RealtimeIdentityManager(storage) { now }.loadOrCreate()
        val providers = Security.getProviders().toList()
        val first = load()
        val reloaded = load()
        assertEquals(first.deviceId, reloaded.deviceId)
        assertArrayEquals(first.certificate.encoded, reloaded.certificate.encoded)
        now = first.notAfterMillis - 180 * DAY_MS
        assertEquals(first.notAfterMillis, load().notAfterMillis)
        now += 1_000
        val renewed = load()
        assertEquals(first.deviceId, renewed.deviceId)
        assertArrayEquals(first.spkiSha256, renewed.spkiSha256)
        assertTrue(renewed.notAfterMillis > first.notAfterMillis)
        assertEquals(first.certificate.subjectX500Principal, first.certificate.issuerX500Principal)
        assertEquals("CN=Infinity Deck Realtime Sync", first.certificate.subjectX500Principal.name)
        assertEquals(providers, Security.getProviders().toList())
        assertTrue(storage.ids().none { SecretCatalog.isBackupEligible(it, emptyList()) })
    }

    @Test
    fun `证书损坏或过期时补签同一身份而密钥损坏时轮换身份`() = runTest {
        val storage = MemoryRealtimeSecrets()
        var now = 1_800_000_000_000L
        val manager = RealtimeIdentityManager(storage) { now }
        val first = manager.loadOrCreate()
        storage.put(SecretId("realtime_sync_identity_cert_v1"), byteArrayOf(1, 2, 3))
        assertEquals(first.deviceId, manager.loadOrCreate().deviceId)
        now = first.notAfterMillis + DAY_MS
        val renewed = manager.loadOrCreate()
        assertEquals(first.deviceId, renewed.deviceId)
        assertTrue(renewed.notAfterMillis > now)
        storage.put(SecretId("realtime_sync_identity_key_v1"), byteArrayOf(1, 2, 3))
        assertNotEquals(first.deviceId, manager.loadOrCreate().deviceId)
    }

    @Test
    fun `双向 TLS 1_3 交换数据并返回本次握手的对端身份`() = runTest {
        realTime {
            val (a, b) = identities()
            val serverVerifier = trustOnly(b)
            val clientVerifier = trustOnly(a)
            val providers = Security.getProviders().toList()
            withLoopback(ListenerTls(a, LinkPurpose.REPLICATION, serverVerifier)) { sockets, path, listener, endpoint ->
                val accepting = async {
                    listener.accept().use { link ->
                        assertEquals(b.deviceId, link.peerDeviceId)
                        assertArrayEquals(b.spkiSha256, link.peerSpkiSha256)
                        assertEquals("TLSv1.3", link.tlsProtocol)
                        socketIo(link::close) {
                            assertEquals(42, link.inputStream.read())
                            link.outputStream.write(43)
                            link.outputStream.flush()
                        }
                    }
                }
                val config = DialTrust(b, LinkPurpose.REPLICATION, a.spkiSha256, clientVerifier)
                sockets.dial(path, endpoint, config) { Socket(Proxy.NO_PROXY) }.use { link ->
                    assertEquals(a.deviceId, link.peerDeviceId)
                    assertArrayEquals(a.spkiSha256, link.peerSpkiSha256)
                    assertEquals(LinkPurpose.REPLICATION, link.purpose)
                    socketIo(link::close) {
                        link.outputStream.write(42)
                        link.outputStream.flush()
                        assertEquals(43, link.inputStream.read())
                    }
                }
                accepting.await()
            }
            assertEquals(providers, Security.getProviders().toList())
        }
    }

    @Test
    fun `二维码钉扎错误及撤销后的复制连接在握手时被拒`() = runTest {
        realTime {
            val (a, b) = identities()
            withLoopback(ListenerTls(a, LinkPurpose.PAIRING, PeerTrustVerifier { _, _ -> false })) { sockets, path, listener, endpoint ->
                val incoming = async { runCatching { listener.accept().close() } }
                val wrong = a.spkiSha256.apply { this[0] = (this[0].toInt() xor 1).toByte() }
                val failure = runCatching {
                    sockets.dial(path, endpoint, DialTrust(b, LinkPurpose.PAIRING, wrong)) {
                        Socket(Proxy.NO_PROXY)
                    }.close()
                }.exceptionOrNull()
                assertCertificateFailure(failure)
                assertTrue(incoming.await().isFailure)
            }
            val active = AtomicBoolean(true)
            val verifier = PeerTrustVerifier { id, spki ->
                active.get() && id == b.deviceId && spki.contentEquals(b.spkiSha256)
            }
            withLoopback(ListenerTls(a, LinkPurpose.REPLICATION, verifier)) { sockets, path, listener, endpoint ->
                val config = DialTrust(b, LinkPurpose.REPLICATION, verifier = trustOnly(a))
                val before = async { listener.accept().use { it.peerDeviceId } }
                sockets.dial(path, endpoint, config) { Socket(Proxy.NO_PROXY) }.use {
                    assertEquals(a.deviceId, it.peerDeviceId)
                    assertEquals(b.deviceId, before.await())
                }
                active.set(false)
                val incoming = async { runCatching { listener.accept().close() } }
                runCatching {
                    sockets.dial(path, endpoint, config) { Socket(Proxy.NO_PROXY) }.use { link ->
                        socketIo(link::close) { link.inputStream.read() }
                    }
                }
                assertCertificateFailure(incoming.await().exceptionOrNull())
            }
        }
    }

    private fun assertCertificateFailure(error: Throwable?) {
        assertNotNull(error)
        assertTrue(generateSequence(checkNotNull(error)) { it.cause }.any { it is CertificateException })
        assertTrue(error is SSLException || error is CertificateException)
    }

    private fun trustOnly(identity: DeviceIdentityHandle) = PeerTrustVerifier { id, spki ->
        id == identity.deviceId && spki.contentEquals(identity.spkiSha256)
    }

    private suspend fun identities() = RealtimeIdentityManager(MemoryRealtimeSecrets()).loadOrCreate() to
        RealtimeIdentityManager(MemoryRealtimeSecrets()).loadOrCreate()

    private suspend fun withLoopback(
        tls: ListenerTls,
        block: suspend kotlinx.coroutines.CoroutineScope.(LanSockets, LanPath, LanListener, NumericEndpoint) -> Unit,
    ) = coroutineScope {
        val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val local = LanPath(1, "lo", loopback, 8, 0, false, false)
        LanSockets { path, remote -> path.localAddress.address.contentEquals(remote.addressBytes) }.use { sockets ->
            sockets.replacePaths(listOf(local))
            val path = sockets.paths.value.single()
            sockets.listen(path, tls).use { listener ->
                block(sockets, path, listener, NumericEndpoint(loopback.address, listener.boundPort))
            }
        }
    }

    private suspend fun realTime(block: suspend () -> Unit) = withContext(Dispatchers.Default) {
        withTimeout(15_000) { block() }
    }

    private companion object {
        const val DAY_MS = 24L * 3600 * 1000
    }
}

internal class MemoryRealtimeSecrets : SecretStore {
    private val entries = ConcurrentHashMap<SecretId, ByteArray>()

    override fun put(id: SecretId, value: ByteArray) {
        entries.put(id, value.copyOf())?.fill(0)
    }

    override fun get(id: SecretId): ByteArray? = entries[id]?.copyOf()
    override fun contains(id: SecretId): Boolean = entries.containsKey(id)
    override fun ids(): Set<SecretId> = entries.keys.toSet()
    override fun remove(id: SecretId) {
        entries.remove(id)?.fill(0)
    }
}

internal suspend inline fun <reified T : Throwable> expectSyncFailure(noinline action: suspend () -> Unit): T {
    val failure = runCatching { action() }.exceptionOrNull()
    assertTrue("预期抛出 ${T::class.java.simpleName}，实际为 $failure", failure is T)
    return failure as T
}
