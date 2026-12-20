package com.promenar.infinity.data.sync.realtime.trust

import com.promenar.infinity.data.sync.protocol.syncSha256
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LanPath
import com.promenar.infinity.data.sync.realtime.NumericEndpoint
import com.promenar.infinity.data.sync.realtime.PairingId
import com.promenar.infinity.data.sync.realtime.transport.LanAddressPolicy
import com.promenar.infinity.data.sync.realtime.transport.unscopedAddress
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.Inet6Address
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

const val PAIRING_TOKEN_BYTES = 16
private const val MAX_QR_TTL_SECONDS = 120
private const val MAX_QR_LENGTH = 4096

class RealtimePairingQrPayload(
    spkiSha256: ByteArray,
    token: ByteArray,
    val ttlSeconds: Int,
    endpoints: List<NumericEndpoint>,
) : AutoCloseable {
    val version: Int get() = 1
    private val fingerprint = spkiSha256.copyOf()
    val spkiSha256: ByteArray get() = fingerprint.copyOf()
    val endpoints = endpoints.map { NumericEndpoint(it.addressBytes, it.port) }

    init {
        require(fingerprint.size == 32 && token.size == PAIRING_TOKEN_BYTES) { "配对二维码指纹或令牌长度无效" }
        require(ttlSeconds in 1..MAX_QR_TTL_SECONDS && this.endpoints.size in 1..8) { "配对二维码期限或地址数量无效" }
        require(this.endpoints.all(::isQrAddress)) { "配对二维码地址无效" }
    }

    private var secret: ByteArray? = token.copyOf()

    /** 调用方持有副本并在使用后擦除。 */
    @Synchronized
    fun copyToken(): ByteArray = checkNotNull(secret) { "配对二维码令牌已释放" }.copyOf()

    @Synchronized
    fun encode(uriPrefix: String = PREFIX): String {
        require(uriPrefix.isNotBlank()) { "配对二维码协议前缀无效" }
        val currentToken = checkNotNull(secret) { "配对二维码令牌已释放" }
        val wire = QrWire(
            version, encoder.encodeToString(fingerprint), encoder.encodeToString(currentToken), ttlSeconds,
            endpoints.map {
                val host = checkNotNull(unscopedAddress(it.addressBytes).hostAddress) { "二维码数值地址不可用" }
                QrEndpoint(host, it.port)
            },
        )
        val bytes = Json.encodeToString(QrWire.serializer(), wire).encodeToByteArray()
        return try {
            uriPrefix + encoder.encodeToString(bytes)
        } finally {
            bytes.fill(0)
        }
    }

    fun endpointsFor(path: LanPath): List<NumericEndpoint> = endpoints.mapNotNull { endpoint ->
        val address = unscopedAddress(endpoint.addressBytes)
        val scoped = if (address is Inet6Address && address.isLinkLocalAddress) {
            NumericEndpoint(endpoint.addressBytes, endpoint.port, path.interfaceName)
        } else endpoint
        scoped.takeIf { LanAddressPolicy.isPeerOnLink(path, it) }
    }

    @Synchronized
    override fun close() {
        secret?.fill(0)
        secret = null
    }

    override fun toString(): String = "RealtimePairingQrPayload(version=1, ttlSeconds=$ttlSeconds)"

    companion object {
        const val PREFIX = "infinitydeck://realtime-pair/v1/"
        const val VOICE_PREFIX = "infinityvoice://realtime-pair/v1/"
        private val encoder = Base64.getUrlEncoder().withoutPadding()
        private val decoder = Base64.getUrlDecoder()

        fun decode(uri: String, uriPrefix: String = PREFIX): RealtimePairingQrPayload? {
            if (uriPrefix.isBlank() || !uri.startsWith(uriPrefix) || uri.length > MAX_QR_LENGTH) return null
            return try {
                val bytes = decoder.decode(uri.substring(uriPrefix.length))
                try {
                    val wire = Json.decodeFromString(QrWire.serializer(), bytes.decodeToString(throwOnInvalidSequence = true))
                    if (wire.v != 1 || wire.eps.size !in 1..8 || wire.tok.length != 22 || wire.fp.length != 43) return null
                    val endpoints = wire.eps.map { entry ->
                        val endpoint = LanAddressPolicy.parseNumericEndpoint(entry.host, entry.port) ?: return null
                        if (endpoint.scopeInterfaceName != null) return null
                        endpoint
                    }
                    val token = decoder.decode(wire.tok)
                    try {
                        RealtimePairingQrPayload(decoder.decode(wire.fp), token, wire.ttl, endpoints)
                    } finally {
                        token.fill(0)
                    }
                } finally {
                    bytes.fill(0)
                }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: java.nio.charset.CharacterCodingException) {
                null
            }
        }

        private fun isQrAddress(endpoint: NumericEndpoint): Boolean {
            val address = unscopedAddress(endpoint.addressBytes)
            if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isMulticastAddress) return false
            return if (address is Inet6Address) address.isLinkLocalAddress
            else !address.isLinkLocalAddress && !LanAddressPolicy.isFakeIpRange(address) &&
                !endpoint.addressBytes.all { it == 0xff.toByte() }
        }
    }
}

@Serializable
private class QrWire(val v: Int, val fp: String, val tok: String, val ttl: Int, val eps: List<QrEndpoint>)

@Serializable
private class QrEndpoint(val host: String, val port: Int)

class PairingQrTokenRegistry(
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val random: SecureRandom = SecureRandom(),
) : AutoCloseable {
    private class Entry(val digest: ByteArray, val expiresAtMs: Long) {
        var claimed = false
        var pairId: PairingId? = null
        var peerId: DeviceId? = null
    }

    private val entries = mutableListOf<Entry>()
    private var closed = false

    @Synchronized
    fun issue(
        spkiSha256: ByteArray,
        endpoints: List<NumericEndpoint>,
        ttlSeconds: Int = MAX_QR_TTL_SECONDS,
    ): RealtimePairingQrPayload {
        check(!closed) { "配对令牌注册表已关闭" }
        val now = clockMillis()
        cleanExpired(now)
        check(entries.size < 64) { "有效配对令牌过多" }
        val token = ByteArray(PAIRING_TOKEN_BYTES)
        try {
            var digest: ByteArray
            do {
                random.nextBytes(token)
                digest = syncSha256(token)
                if (entries.none { MessageDigest.isEqual(it.digest, digest) }) break
                digest.fill(0)
            } while (true)
            try {
                val payload = RealtimePairingQrPayload(spkiSha256, token, ttlSeconds, endpoints)
                entries.add(Entry(digest, now + ttlSeconds * 1_000L))
                return payload
            } catch (error: Throwable) {
                digest.fill(0)
                throw error
            }
        } finally {
            token.fill(0)
        }
    }

    @Synchronized
    fun claim(token: ByteArray): Boolean = claimEntry(token) != null

    @Synchronized
    internal fun claimForPair(token: ByteArray, pairId: PairingId, peerId: DeviceId): Long? {
        val entry = claimEntry(token) ?: return null
        entry.pairId = pairId
        entry.peerId = peerId
        return entry.expiresAtMs
    }

    @Synchronized
    internal fun resumeAdmission(token: ByteArray, pairId: PairingId, peerId: DeviceId): Long? =
        find(token)?.takeIf { it.claimed && it.pairId == pairId && it.peerId == peerId }?.expiresAtMs

    fun isBound(token: ByteArray, pairId: PairingId, peerId: DeviceId): Boolean =
        resumeAdmission(token, pairId, peerId) != null

    private fun claimEntry(token: ByteArray): Entry? =
        find(token)?.takeUnless { it.claimed }?.also { it.claimed = true }

    private fun find(token: ByteArray): Entry? {
        cleanExpired(clockMillis())
        if (closed || token.size != PAIRING_TOKEN_BYTES) return null
        val digest = syncSha256(token)
        return try {
            entries.firstOrNull { MessageDigest.isEqual(it.digest, digest) }
        } finally {
            digest.fill(0)
        }
    }

    @Synchronized
    fun cleanExpired() = cleanExpired(clockMillis())

    private fun cleanExpired(now: Long) {
        entries.removeAll { entry ->
            if (entry.expiresAtMs > now) false
            else {
                entry.digest.fill(0)
                true
            }
        }
    }

    @Synchronized
    override fun close() {
        closed = true
        entries.forEach { it.digest.fill(0) }
        entries.clear()
    }
}
