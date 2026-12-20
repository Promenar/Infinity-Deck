package com.promenar.infinity.data.sync.realtime.transport

import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.sync.protocol.buildSelfSignedEcCertificate
import com.promenar.infinity.data.sync.protocol.syncSha256
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.DeviceIdentityHandle
import com.promenar.infinity.data.sync.realtime.DialTrust
import com.promenar.infinity.data.sync.realtime.LanListener
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.LinkPurpose
import com.promenar.infinity.data.sync.realtime.ListenerTls
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PeerTrustVerifier
import com.promenar.infinity.data.sync.realtime.SyncLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.bouncycastle.crypto.ec.CustomNamedCurves
import java.io.Closeable
import java.io.IOException
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val DAY_MS = 24L * 3600 * 1000
private const val CERTIFICATE_LIFETIME_MS = 3650 * DAY_MS
private const val RENEWAL_WINDOW_MS = 180 * DAY_MS
private const val CERTIFICATE_CN = "Infinity Deck Realtime Sync"
private const val TLS_PROTOCOL = "TLSv1.3"
private val p256 = checkNotNull(CustomNamedCurves.getByName("secp256r1")) { "P-256 曲线参数不可用" }

private fun isP256(params: ECParameterSpec?): Boolean {
    if (params == null) return false
    val field = params.curve.field as? ECFieldFp ?: return false
    val generator = p256.g.normalize()
    return field.p == p256.curve.field.characteristic &&
        params.curve.a == p256.curve.a.toBigInteger() && params.curve.b == p256.curve.b.toBigInteger() &&
        params.generator.affineX == generator.affineXCoord.toBigInteger() &&
        params.generator.affineY == generator.affineYCoord.toBigInteger() &&
        params.order == p256.n && params.cofactor == p256.h.toInt()
}

fun ByteArray.hexLower(): String = buildString(size * 2) {
    val alphabet = "0123456789abcdef"
    for (byte in this@hexLower) {
        append(alphabet[(byte.toInt() ushr 4) and 15])
        append(alphabet[byte.toInt() and 15])
    }
}

class RealtimeIdentityManager(
    private val secretStore: SecretStore,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    private var cachedDeviceId: Pair<Long, DeviceId>? = null

    suspend fun loadOrCreate(): DeviceIdentityHandle = withContext(Dispatchers.IO) {
        loadOrCreateIdentity()
    }

    /** 在 IO 线程按需读取或初始化本机身份，只向调用方返回公钥指纹。 */
    fun loadOrCreateLocalDeviceId(): DeviceId = synchronized(secretStore) {
        val revisions = secretStore.changes as? StateFlow<Long>
        val revision = revisions?.value
        cachedDeviceId?.takeIf { it.first == revision }?.let { return@synchronized it.second }
        val deviceId = loadOrCreateIdentity().deviceId
        // 出现密钥重建或并发凭据变更时，下次读取重新核对存储。
        if (revision != null && revision == revisions?.value) cachedDeviceId = revision to deviceId
        deviceId
    }

    /** 恢复必须以安装现存身份判断作者，缺少密钥时保留原引用供自检处理。 */
    fun existingLocalDeviceId(): DeviceId? = synchronized(secretStore) {
        val factory = KeyFactory.getInstance("EC")
        val key = readPrivateKey(factory) ?: return@synchronized null
        val publicKey = readCertificate()?.publicKey as? ECPublicKey ?: return@synchronized null
        if (!isP256(publicKey.params) || publicKey.w != publicKeyOf(factory, key).w) return@synchronized null
        DeviceId(syncSha256(publicKey.encoded).hexLower())
    }

    private fun loadOrCreateIdentity(): DeviceIdentityHandle =
        synchronized(secretStore) {
            val now = clockMillis()
            val factory = KeyFactory.getInstance("EC")
            val restoredKey = readPrivateKey(factory)
            val restoredCertificate = if (restoredKey != null) readCertificate() else null
            val restoredPublicKey = restoredKey?.let { publicKeyOf(factory, it) }
            val storedPublicKey = (restoredCertificate?.publicKey as? ECPublicKey)?.takeIf { publicKey ->
                isP256(publicKey.params) && publicKey.w == restoredPublicKey?.w
            }
            val reusableCertificate = restoredCertificate?.takeIf { certificate ->
                storedPublicKey != null && certificate.notAfter.time - now >= RENEWAL_WINDOW_MS &&
                    certificate.subjectX500Principal.name == "CN=$CERTIFICATE_CN" &&
                    runCatching { verifiedFingerprint(certificate, now) }.isSuccess
            }
            if (restoredKey != null && reusableCertificate != null) {
                return@synchronized identityHandle(restoredKey, reusableCertificate)
            }
            val pair = if (restoredKey != null) {
                val publicKey = storedPublicKey ?: checkNotNull(restoredPublicKey) { "无法恢复身份公钥" }
                KeyPair(publicKey, restoredKey)
            } else {
                KeyPairGenerator.getInstance("EC").apply {
                    initialize(ECGenParameterSpec("secp256r1"))
                }.generateKeyPair()
            }
            val certificate = buildSelfSignedEcCertificate(
                pair, CERTIFICATE_CN, now - 60_000, now + CERTIFICATE_LIFETIME_MS,
            )
            if (restoredKey == null) {
                // 先保存密钥，证书写入中断时可直接用同一密钥补签。
                val encoded = pair.private.encoded
                try {
                    secretStore.put(KEY_ID, encoded)
                } finally {
                    encoded.fill(0)
                }
            }
            secretStore.put(CERT_ID, certificate.encoded)
            identityHandle(pair.private, certificate)
        }

    private fun readPrivateKey(factory: KeyFactory): ECPrivateKey? {
        val bytes = readSecret(KEY_ID) ?: return null
        return try {
            val key = factory.generatePrivate(PKCS8EncodedKeySpec(bytes)) as? ECPrivateKey
            key?.takeIf { isP256(it.params) && it.s.signum() > 0 && it.s < p256.n }
        } catch (_: GeneralSecurityException) {
            null
        } finally {
            bytes.fill(0)
        }
    }

    private fun readCertificate(): X509Certificate? {
        val bytes = readSecret(CERT_ID) ?: return null
        return try {
            CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream()) as? X509Certificate
        } catch (_: CertificateException) {
            null
        }
    }

    private fun readSecret(id: SecretId): ByteArray? = try {
        secretStore.get(id)
    } catch (error: InvalidKeyException) {
        // 加密存储不可用时保留原有身份，避免将系统密钥故障当作身份丢失。
        throw IOException("实时同步身份存储暂时无法解密", error)
    } catch (_: GeneralSecurityException) {
        null
    }

    private fun publicKeyOf(factory: KeyFactory, key: ECPrivateKey): ECPublicKey {
        val point = p256.g.multiply(key.s).normalize()
        return factory.generatePublic(ECPublicKeySpec(
            ECPoint(point.affineXCoord.toBigInteger(), point.affineYCoord.toBigInteger()),
            key.params,
        )) as ECPublicKey
    }

    private fun identityHandle(key: PrivateKey, certificate: X509Certificate): DeviceIdentityHandle {
        val fingerprint = syncSha256(certificate.publicKey.encoded)
        return DeviceIdentityHandle(DeviceId(fingerprint.hexLower()), fingerprint, certificate, key, certificate.notAfter.time)
    }

    private companion object {
        val KEY_ID = SecretId("realtime_sync_identity_key_v1")
        val CERT_ID = SecretId("realtime_sync_identity_cert_v1")
    }
}

private fun verifiedFingerprint(certificate: X509Certificate, now: Long): ByteArray {
    val key = certificate.publicKey as? ECPublicKey ?: throw CertificateException("对端证书公钥类型无效")
    if (!isP256(key.params) || certificate.subjectX500Principal != certificate.issuerX500Principal ||
        certificate.sigAlgOID != "1.2.840.10045.4.3.2"
    ) throw CertificateException("对端证书须使用 P-256 自签名")
    certificate.checkValidity(Date(now))
    try {
        certificate.verify(key)
    } catch (_: GeneralSecurityException) {
        throw CertificateException("对端自签证书签名无效")
    }
    return syncSha256(key.encoded)
}

class RealtimeTls private constructor(
    identity: DeviceIdentityHandle,
    purposes: Set<LinkPurpose>,
    private val server: Boolean,
    expected: ByteArray?,
    verifier: PeerTrustVerifier?,
) {
    constructor(config: ListenerTls) : this(
        config.identity, config.acceptedPurposes, true, null, config.verifier,
    )

    constructor(config: DialTrust) : this(
        config.identity, setOf(config.purpose), false, config.expectedSpkiSha256, config.verifier,
    )

    private val protocols = purposes.associateBy {
        when (it) {
            LinkPurpose.PAIRING -> "infd-sync-pair/1"
            LinkPurpose.REPLICATION -> "infd-sync-rep/1"
        }
    }
    // JSSE 在同一阻塞握手调用中执行 ALPN 和证书回调。每次调用独立绑定用途。
    private val selectedPurpose = ThreadLocal<LinkPurpose>()
    private val trust = RealtimeTrustManager(expected, verifier) {
        selectedPurpose.get() ?: throw CertificateException("TLS 尚未锁定同步用途")
    }
    private val context = SSLContext.getInstance(TLS_PROTOCOL).apply {
        init(arrayOf(IdentityKeyManager(identity)), arrayOf(trust), null)
    }

    suspend fun connect(
        socket: Socket,
        path: LanPath,
        endpoint: NumericEndpoint,
        release: () -> Unit,
    ): SyncLink = withTimeout(TLS_HANDSHAKE_TIMEOUT_MS.toLong()) {
        socketIo({ socket.closeQuietly() }) {
            val address = socket.inetAddress.hostAddress
            val ssl = context.socketFactory.createSocket(socket, address, endpoint.port, true) as SSLSocket
            try {
                ssl.useClientMode = !server
                ssl.enabledProtocols = arrayOf(TLS_PROTOCOL)
                ssl.sslParameters = ssl.sslParameters.apply {
                    applicationProtocols = this@RealtimeTls.protocols.keys.toTypedArray()
                }
                if (server) {
                    ssl.needClientAuth = true
                    ssl.setHandshakeApplicationProtocolSelector { _, offered ->
                        val chosen = offered.firstOrNull(protocols::containsKey)
                        selectedPurpose.set(chosen?.let(protocols::get))
                        chosen
                    }
                } else {
                    selectedPurpose.set(protocols.values.single())
                }
                ssl.soTimeout = TLS_HANDSHAKE_TIMEOUT_MS
                ssl.startHandshake()
                val session = ssl.session
                val purpose = protocols[ssl.applicationProtocol]
                if (session.protocol != TLS_PROTOCOL || purpose == null || selectedPurpose.get() != purpose) {
                    throw IOException("实时同步链路用途或 TLS 版本不匹配")
                }
                val peerCertificate = session.peerCertificates.singleOrNull() as? X509Certificate
                    ?: throw CertificateException("对端须提供单张 X.509 证书")
                val fingerprint = trust.verify(peerCertificate)
                session.invalidate()
                ssl.soTimeout = if (purpose == LinkPurpose.PAIRING) PAIRING_WINDOW_MS.toInt() else DEAD_LINK_TIMEOUT_MS
                TlsLink(ssl, socket, purpose, path, endpoint, fingerprint, release)
            } catch (error: Throwable) {
                socket.closeQuietly()
                ssl.closeQuietly()
                throw error
            } finally {
                selectedPurpose.remove()
            }
        }
    }

    private class TlsLink(
        private val socket: SSLSocket,
        private val rawSocket: Socket,
        override val purpose: LinkPurpose,
        override val localPath: LanPath,
        override val remoteEndpoint: NumericEndpoint,
        private val fingerprint: ByteArray,
        private val release: () -> Unit,
    ) : SyncLink {
        override val peerDeviceId = DeviceId(fingerprint.hexLower())
        override val peerSpkiSha256: ByteArray get() = fingerprint.copyOf()
        override val connectionGeneration = generations.incrementAndGet()
        override val inputStream = socket.inputStream
        override val outputStream = socket.outputStream
        override val tlsProtocol = TLS_PROTOCOL
        private val closed = AtomicBoolean()

        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            try {
                // 先唤醒阻塞的读写，后释放 TLS 封装。
                rawSocket.closeQuietly()
                socket.closeQuietly()
            } finally {
                release()
            }
        }
    }

    private companion object {
        val generations = AtomicLong()
    }
}

private class RealtimeTrustManager(
    private val expected: ByteArray?,
    private val verifier: PeerTrustVerifier?,
    private val purpose: () -> LinkPurpose,
) : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = checkChain(chain)

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = checkChain(chain)

    private fun checkChain(chain: Array<out X509Certificate>?) {
        verify(chain?.singleOrNull() ?: throw CertificateException("对端须提供单张 X.509 证书"))
    }

    fun verify(certificate: X509Certificate): ByteArray {
        val actual = verifiedFingerprint(certificate, System.currentTimeMillis())
        if (expected != null && !MessageDigest.isEqual(expected, actual)) {
            throw CertificateException("对端公钥指纹不匹配")
        }
        if (purpose() == LinkPurpose.REPLICATION &&
            verifier?.isActiveTrusted(DeviceId(actual.hexLower()), actual.copyOf()) != true
        ) throw CertificateException("对端未取得活跃同步信任")
        return actual
    }
}

private class IdentityKeyManager(private val identity: DeviceIdentityHandle) : X509ExtendedKeyManager() {
    private val alias = "realtime-sync"
    private fun accept(keyType: String?) = alias.takeIf { keyType == "EC" || keyType == "EC_EC" }
    private fun choose(keyTypes: Array<out String>?) = keyTypes?.firstNotNullOfOrNull(::accept)

    override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = accept(keyType)?.let { arrayOf(it) }
    override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = accept(keyType)?.let { arrayOf(it) }
    override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = choose(keyType)
    override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) = accept(keyType)
    override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = choose(keyType)
    override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: SSLEngine?) = accept(keyType)
    override fun getCertificateChain(alias: String?) = if (alias == this.alias) arrayOf(identity.certificate) else null
    override fun getPrivateKey(alias: String?): PrivateKey? = identity.privateKey.takeIf { alias == this.alias }
}

fun AutoCloseable.closeQuietly() {
    runCatching { close() }
}

/** 取消时从其他线程关闭底层套接字，以唤醒阻塞中的 JVM 套接字读写。 */
suspend fun <T> socketIo(onCancel: () -> Unit, block: () -> T): T = try {
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { onCancel() }
            if (continuation.isActive) {
                try {
                    continuation.resume(block())
                } catch (error: Throwable) {
                    continuation.resumeWithException(error)
                }
            }
        }
    }
} catch (error: Throwable) {
    onCancel()
    throw error
}

/** 两个平台共用网卡代次校验与套接字所有权，平台仅提供物理网卡和拨号工厂。 */
class LanSockets(
    private val isPeerOnLink: (LanPath, NumericEndpoint) -> Boolean = LanAddressPolicy::isPeerOnLink,
) : AutoCloseable {
    private val lock = Any()
    private val snapshots = MutableStateFlow<List<LanPath>>(emptyList())
    val paths: StateFlow<List<LanPath>> = snapshots.asStateFlow()
    private var generation = 0L
    private var closed = false
    private val resources = mutableMapOf<Closeable, LanPath>()

    fun replacePaths(candidates: List<LanPath>, force: Boolean = false) {
        val retired = synchronized(lock) {
            if (closed || !force && snapshots.value.map { it.copy(networkGeneration = 0) } == candidates) return
            generation++
            val previous = resources.keys.toList()
            resources.clear()
            snapshots.value = candidates.map { it.copy(networkGeneration = generation) }
            previous
        }
        retired.forEach { it.closeQuietly() }
    }

    suspend fun listen(path: LanPath, config: ListenerTls): LanListener {
        val server = ServerSocket()
        val listeningPath = path
        return try {
            socketIo({ server.closeQuietly() }) {
                val tls = RealtimeTls(config)
                track(path, server)
                server.bind(InetSocketAddress(path.localAddress, 0), 8)
                server.soTimeout = 250
                object : LanListener {
                    override val path = listeningPath
                    override val boundPort = server.localPort

                    override suspend fun accept(): SyncLink = acceptLink(path, server, tls)

                    override fun close() {
                        release(server)
                        server.close()
                    }
                }
            }
        } catch (error: Throwable) {
            release(server)
            throw error
        }
    }

    suspend fun dial(path: LanPath, endpoint: NumericEndpoint, config: DialTrust, createSocket: () -> Socket): SyncLink {
        if (!isPeerOnLink(path, endpoint)) throw IOException("目标地址不在物理网卡链路内")
        val reference = AtomicReference<Socket>()
        try {
            val socket = withTimeout(DIAL_TIMEOUT_MS.toLong()) {
                socketIo({ reference.get()?.closeQuietly() }) {
                    createSocket().also { raw ->
                        reference.set(raw)
                        track(path, raw)
                        raw.bind(InetSocketAddress(path.localAddress, 0))
                        raw.connect(endpoint.toInetSocketAddress(), DIAL_TIMEOUT_MS)
                    }
                }
            }
            return establishLink(socket, path, endpoint, RealtimeTls(config))
        } catch (error: Throwable) {
            reference.get()?.let { release(it); it.closeQuietly() }
            throw error
        }
    }

    private suspend fun acceptLink(path: LanPath, server: ServerSocket, tls: RealtimeTls): SyncLink {
        val reference = AtomicReference<Socket>()
        try {
            val socket = withContext(Dispatchers.IO) {
                var accepted: Socket? = null
                while (accepted == null) {
                    ensureActive()
                    accepted = try {
                        server.accept().also { reference.set(it) }
                    } catch (_: SocketTimeoutException) {
                        null
                    }
                }
                checkNotNull(accepted) { "未获取入站套接字" }
            }
            track(path, socket)
            val address = socket.inetAddress
            if (address is Inet6Address && address.isLinkLocalAddress &&
                address.scopeId != 0 && address.scopeId != path.interfaceIndex
            ) throw IOException("入站 IPv6 地址作用域与物理网卡不匹配")
            val scope = path.interfaceName.takeIf { address is Inet6Address && address.isLinkLocalAddress }
            val endpoint = NumericEndpoint(address.address, socket.port, scope)
            if (!isPeerOnLink(path, endpoint)) throw IOException("入站地址不在物理网卡链路内")
            return establishLink(socket, path, endpoint, tls)
        } catch (error: Throwable) {
            reference.get()?.let { release(it); it.closeQuietly() }
            throw error
        }
    }

    private suspend fun establishLink(socket: Socket, path: LanPath, endpoint: NumericEndpoint, tls: RealtimeTls): SyncLink {
        val link = tls.connect(socket, path, endpoint) { release(socket) }
        if (path !in paths.value) {
            link.closeQuietly()
            throw IOException("物理网卡代次已失效")
        }
        return link
    }

    private fun track(path: LanPath, resource: Closeable) = synchronized(lock) {
        if (path !in snapshots.value) throw IOException("物理网卡代次已失效")
        resources[resource] = path
    }

    private fun release(resource: Closeable) {
        synchronized(lock) { resources.remove(resource) }
    }

    override fun close() {
        val retired = synchronized(lock) {
            if (closed) return
            closed = true
            snapshots.value = emptyList()
            resources.keys.toList().also { resources.clear() }
        }
        retired.forEach { it.closeQuietly() }
    }
}
