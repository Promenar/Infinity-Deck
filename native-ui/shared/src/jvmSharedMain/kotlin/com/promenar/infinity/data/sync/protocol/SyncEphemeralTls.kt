package com.promenar.infinity.data.sync.protocol

import org.bouncycastle.asn1.x9.X9ObjectIdentifiers
import org.bouncycastle.asn1.x509.AlgorithmIdentifier
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.ContentSigner
import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Date
import java.util.Locale
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

internal class SyncEphemeralTls private constructor(
    private var context: SSLContext?,
    private var key: PrivateKey?,
    val fingerprint: ByteArray,
) : AutoCloseable {
    fun createServerSocket(address: InetSocketAddress): SSLServerSocket =
        (checkNotNull(context).serverSocketFactory.createServerSocket() as SSLServerSocket).apply {
            try {
                enabledProtocols = arrayOf("TLSv1.3")
                bind(address, 8)
            } catch (error: Throwable) {
                close()
                throw error
            }
        }

    override fun close() {
        val sessions = context?.serverSessionContext
        context = null
        sessions?.ids?.toList()?.forEach { sessions.getSession(it)?.invalidate() }
        key?.let { runCatching { it.destroy() } }
        key = null
        fingerprint.fill(0)
    }

    companion object {
        fun create(): SyncEphemeralTls {
            val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
            val now = System.currentTimeMillis()
            val cert = buildSelfSignedEcCertificate(pair, "Infinity Deck Sync", now - 60_000, now + 60L * 60 * 1000)
            val password = CharArray(0)
            val ks = KeyStore.getInstance("PKCS12").apply {
                load(null, null)
                setKeyEntry("sync", pair.private, password, arrayOf(cert))
            }
            val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, password) }
            val ssl = SSLContext.getInstance("TLSv1.3").apply { init(keys.keyManagers, null, null) }
            return SyncEphemeralTls(ssl, pair.private, syncSha256(cert.publicKey.encoded))
        }

        fun createClientSocket(socket: Socket, address: InetSocketAddress, fingerprint: ByteArray): SSLSocket {
            val ssl = SSLContext.getInstance("TLSv1.3").apply {
                init(null, arrayOf(PinnedPublicKeyTrust(fingerprint)), null)
            }
            return (ssl.socketFactory.createSocket(socket, address.hostString, address.port, true) as SSLSocket)
                .apply { enabledProtocols = arrayOf("TLSv1.3") }
        }

        fun securityCode(fingerprint: ByteArray, token: ByteArray, clientNonce: ByteArray, serverNonce: ByteArray, sessionId: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            listOf(fingerprint, token, clientNonce, serverNonce, sessionId.encodeToByteArray()).forEach(digest::update)
            val bytes = digest.digest()
            return try {
                var value = 0L
                for (index in 0..3) value = (value shl 8) or (bytes[index].toLong() and 255)
                val code = String.format(Locale.ROOT, "%06d", value % 1_000_000)
                code.substring(0, 3) + " " + code.substring(3)
            } finally { bytes.fill(0) }
        }
    }

    /** 点对点临时自签名证书强制校验二维码公钥 SHA-256 指纹，不走公共 CA 链。 */
    private class PinnedPublicKeyTrust(private val expected: ByteArray) : X509TrustManager {
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            throw CertificateException("同步不接受客户端证书")
        }
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            val actual = chain?.singleOrNull()?.publicKey?.encoded?.let(::syncSha256)
            if (actual == null || !MessageDigest.isEqual(expected, actual)) {
                throw CertificateException("同步证书公钥校验失败")
            }
        }
    }
}

internal fun syncSha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

internal fun buildSelfSignedEcCertificate(
    pair: KeyPair,
    subjectCn: String,
    notBeforeMillis: Long,
    notAfterMillis: Long,
): X509Certificate {
    val name = X500Principal("CN=$subjectCn")
    val builder = JcaX509v3CertificateBuilder(
        name, BigInteger(1, syncRandomBytes(16)).setBit(127),
        Date(notBeforeMillis), Date(notAfterMillis), name, pair.public,
    )
    val holder = builder.build(EcdsaContentSigner(pair.private))
    return CertificateFactory.getInstance("X.509")
        .generateCertificate(ByteArrayInputStream(holder.encoded)) as X509Certificate
}

private class EcdsaContentSigner(privateKey: PrivateKey) : ContentSigner {
    private val signature = Signature.getInstance("SHA256withECDSA").apply { initSign(privateKey) }
    private val stream = object : OutputStream() {
        override fun write(value: Int) = signature.update(value.toByte())

        override fun write(bytes: ByteArray, offset: Int, length: Int) =
            signature.update(bytes, offset, length)
    }

    override fun getAlgorithmIdentifier() = AlgorithmIdentifier(X9ObjectIdentifiers.ecdsa_with_SHA256)

    override fun getOutputStream(): OutputStream = stream

    override fun getSignature(): ByteArray = signature.sign()
}
