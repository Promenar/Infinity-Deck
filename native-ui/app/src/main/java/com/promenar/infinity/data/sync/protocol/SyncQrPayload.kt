package com.promenar.infinity.data.sync.protocol

import com.promenar.infinity.data.sync.SyncDefaults
import com.promenar.infinity.data.sync.SyncError
import com.promenar.infinity.data.sync.SyncException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Base64

@Serializable
internal enum class SyncEndpointType {
    @SerialName("lan") LAN,
    @SerialName("hotspot") HOTSPOT,
}

@Serializable
internal data class SyncEndpoint(
    @SerialName("t") val type: SyncEndpointType,
    @SerialName("h") val host: String,
    @SerialName("p") val port: Int,
)

@Serializable
internal enum class SyncHotspotSecurity { WPA2, WPA3 }

@Serializable
internal class SyncHotspotCredentials(
    val ssid: String,
    @SerialName("pass") val passphrase: String,
    @SerialName("sec") val security: SyncHotspotSecurity,
) {
    override fun toString() = "热点凭据"
}

@Serializable
private class QrDocument(
    val v: Int,
    val sid: String,
    val ttl: Int,
    val fp: String,
    val tok: String,
    val eps: List<SyncEndpoint>,
    val hs: SyncHotspotCredentials? = null,
)

internal class SyncQrPayload private constructor(
    val sessionId: String,
    val ttlSeconds: Int,
    val fingerprint: ByteArray,
    val pairingToken: ByteArray,
    val endpoints: List<SyncEndpoint>,
    val hotspot: SyncHotspotCredentials?,
) : AutoCloseable {
    fun encode(): String {
        val document = QrDocument(1, sessionId, ttlSeconds, syncBase64(fingerprint), syncBase64(pairingToken), endpoints, hotspot)
        val bytes = Json.encodeToString(document).encodeToByteArray()
        return try { PREFIX + syncBase64(bytes) } finally { bytes.fill(0) }
    }

    override fun close() {
        pairingToken.fill(0)
        fingerprint.fill(0)
    }

    override fun toString() = "同步二维码"

    companion object {
        private const val PREFIX = "infinitydeck://sync/v1/"
        private const val MAX_URI_LENGTH = 2048

        fun create(
            fingerprint: ByteArray,
            pairingToken: ByteArray,
            endpoints: List<SyncEndpoint>,
            hotspot: SyncHotspotCredentials? = null,
            ttlSeconds: Int = SyncDefaults.QR_TTL_SECONDS,
        ): SyncQrPayload {
            val sessionId = syncBase64(syncRandomBytes(16))
            validate(sessionId, ttlSeconds, endpoints, hotspot)
            if (fingerprint.size != 32 || pairingToken.size != 16) throw SyncException(SyncError.INVALID_QR)
            return SyncQrPayload(sessionId, ttlSeconds, fingerprint.copyOf(), pairingToken.copyOf(), endpoints.toList(), hotspot)
        }

        fun decode(uri: String): SyncQrPayload {
            if (uri.length !in PREFIX.length + 1..MAX_URI_LENGTH || !uri.startsWith(PREFIX)) invalid()
            val bytes = decodeSyncBase64(uri.substring(PREFIX.length)) ?: invalid()
            val doc = try {
                Json.decodeFromString<QrDocument>(bytes.decodeToString(throwOnInvalidSequence = true))
            } catch (_: Exception) { invalid() } finally { bytes.fill(0) }
            if (doc.v != 1) throw SyncException(SyncError.UNSUPPORTED_PROTOCOL)
            validate(doc.sid, doc.ttl, doc.eps, doc.hs)
            val fingerprint = decodeSyncBase64(doc.fp, 32) ?: invalid()
            val token = decodeSyncBase64(doc.tok, 16) ?: invalid()
            return SyncQrPayload(doc.sid, doc.ttl, fingerprint, token, doc.eps, doc.hs)
        }

        private fun validate(sid: String, ttl: Int, endpoints: List<SyncEndpoint>, credentials: SyncHotspotCredentials?) {
            if (decodeSyncBase64(sid, 16) == null || ttl !in 1..SyncDefaults.QR_TTL_SECONDS ||
                endpoints.size !in 1..8 || endpoints.distinct().size != endpoints.size ||
                endpoints.any { it.port !in 1..65535 || syncNumericAddress(it.host) == null } ||
                (credentials != null) != endpoints.any { it.type == SyncEndpointType.HOTSPOT }
            ) invalid()
            if (credentials != null && (
                    credentials.ssid.encodeToByteArray().size !in 1..32 || credentials.ssid.any(Char::isISOControl) ||
                    credentials.passphrase.length !in 8..63 || credentials.passphrase.any { it !in ' '..'~' }
                )
            ) invalid()
        }

        private fun invalid(): Nothing = throw SyncException(SyncError.INVALID_QR)
    }
}

private val syncRandom = SecureRandom()
private val syncBase64Alphabet = Regex("[A-Za-z0-9_-]+")
private val syncIpv6Alphabet = Regex("[0-9A-Fa-f:]+")
internal fun syncRandomBytes(size: Int): ByteArray = ByteArray(size).also(syncRandom::nextBytes)
internal fun syncBase64(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
internal fun decodeSyncBase64(value: String, size: Int? = null): ByteArray? {
    if (!syncBase64Alphabet.matches(value)) return null
    val bytes = try { Base64.getUrlDecoder().decode(value) } catch (_: IllegalArgumentException) { return null }
    if ((size != null && size != bytes.size) || syncBase64(bytes) != value) {
        bytes.fill(0)
        return null
    }
    return bytes
}

internal fun syncNumericAddress(host: String): InetAddress? {
    val result = try {
        if (':' in host && host.length <= 39 && syncIpv6Alphabet.matches(host)) InetAddress.getByName(host)
        else {
            val parts = host.split('.')
            if (parts.size != 4) return null
            InetAddress.getByAddress(ByteArray(4) { index ->
                val part = parts[index]
                val number = part.toIntOrNull()?.takeIf { it in 0..255 && it.toString() == part } ?: return null
                number.toByte()
            })
        }
    } catch (_: Exception) { return null }
    return result.takeUnless { it.isAnyLocalAddress || it.isMulticastAddress || it.isLinkLocalAddress }
}
