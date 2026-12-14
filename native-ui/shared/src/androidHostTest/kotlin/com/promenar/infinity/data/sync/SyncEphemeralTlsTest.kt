package com.promenar.infinity.data.sync

import com.promenar.infinity.data.sync.protocol.SyncEphemeralTls
import org.bouncycastle.asn1.x9.X9ObjectIdentifiers
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLClassLoader
import java.security.MessageDigest
import java.security.Security
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket

class SyncEphemeralTlsTest {
    @Test
    fun `TLS 1_3 双端握手并交换数据且证书与公钥指纹匹配`() {
        SyncEphemeralTls.create().use { tls ->
            withServer(tls, serverAction = { server ->
                server.startHandshake()
                assertEquals("TLSv1.3", server.session.protocol)
                assertEquals(42, server.inputStream.read())
                server.outputStream.write(43)
                server.outputStream.flush()
            }) { address ->
                Socket().use { socket ->
                    socket.connect(address, TIMEOUT_MS)
                    SyncEphemeralTls.createClientSocket(socket, address, tls.fingerprint).use { client ->
                        client.soTimeout = TIMEOUT_MS
                        client.startHandshake()
                        assertEquals("TLSv1.3", client.session.protocol)
                        val cert = client.session.peerCertificates.single() as X509Certificate
                        assertEquals(3, cert.version)
                        assertEquals(cert.subjectX500Principal, cert.issuerX500Principal)
                        assertEquals(X9ObjectIdentifiers.ecdsa_with_SHA256.id, cert.sigAlgOID)
                        cert.checkValidity()
                        cert.verify(cert.publicKey)
                        val spki = SubjectPublicKeyInfo.getInstance(cert.publicKey.encoded)
                        assertEquals(X9ObjectIdentifiers.id_ecPublicKey, spki.algorithm.algorithm)
                        assertEquals(X9ObjectIdentifiers.prime256v1, spki.algorithm.parameters)
                        assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(spki.encoded), tls.fingerprint)
                        client.outputStream.write(42)
                        client.outputStream.flush()
                        assertEquals(43, client.inputStream.read())
                    }
                }
            }
        }
    }

    @Test
    fun `公钥指纹不匹配时握手失败`() {
        SyncEphemeralTls.create().use { tls ->
            val wrongFingerprint = tls.fingerprint.copyOf().apply { this[0] = (this[0].toInt() xor 1).toByte() }
            withServer(tls, serverAction = { server ->
                assertThrows(IOException::class.java) { server.startHandshake() }
            }) { address ->
                Socket().use { socket ->
                    socket.connect(address, TIMEOUT_MS)
                    SyncEphemeralTls.createClientSocket(socket, address, wrongFingerprint).use { client ->
                        client.soTimeout = TIMEOUT_MS
                        val error = assertThrows(SSLHandshakeException::class.java) { client.startHandshake() }
                        assertTrue(generateSequence<Throwable>(error) { it.cause }.any {
                            it is CertificateException && it.message == "同步证书公钥校验失败"
                        })
                    }
                }
            }
        }
    }

    @Test
    fun `无法加载应用内 BC Provider 时仍能初始化 TLS 且不改变全局 Provider`() {
        val installed = Security.getProviders().toList()
        // Robolectric 可能已在同一个 Gradle Worker 装入 BC，隔离本用例并恢复原位置。
        val bc = installed.singleOrNull { it.javaClass.name == APP_BC_PROVIDER }
        bc?.let { Security.removeProvider(it.name) }
        try {
            val providers = Security.getProviders().toList()
            val tlsClass = SyncEphemeralTls::class.java
            val syncPackagePrefix = "${javaClass.packageName}."
            // 在测试中隔离同步代码，让任何应用内 BC Provider 加载尝试立即失败。
            val loader = object : URLClassLoader(arrayOf(tlsClass.protectionDomain.codeSource.location), tlsClass.classLoader) {
                override fun loadClass(name: String, resolve: Boolean): Class<*> {
                    check(name != APP_BC_PROVIDER) { "同步代码尝试加载应用内 BC Provider" }
                    if (!name.startsWith(syncPackagePrefix)) return super.loadClass(name, resolve)
                    return (findLoadedClass(name) ?: findClass(name)).also { if (resolve) resolveClass(it) }
                }
            }
            loader.use {
                val companion = it.loadClass(tlsClass.name).getField("Companion").get(null)
                (companion.javaClass.getMethod("create").invoke(companion) as AutoCloseable).close()
            }
            assertEquals(providers, Security.getProviders().toList())
        } finally {
            bc?.let { Security.insertProviderAt(it, installed.indexOf(it) + 1) }
        }
        assertEquals(installed, Security.getProviders().toList())
    }

    private fun withServer(
        tls: SyncEphemeralTls,
        serverAction: (SSLSocket) -> Unit,
        clientAction: (InetSocketAddress) -> Unit,
    ) {
        val loopback = InetAddress.getLoopbackAddress()
        val executor = Executors.newSingleThreadExecutor()
        try {
            tls.createServerSocket(InetSocketAddress(loopback, 0)).use { listener ->
                listener.soTimeout = TIMEOUT_MS
                val serverTask = executor.submit {
                    (listener.accept() as SSLSocket).use { server ->
                        server.soTimeout = TIMEOUT_MS
                        serverAction(server)
                    }
                }
                clientAction(InetSocketAddress(loopback, listener.localPort))
                serverTask.get(TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            }
        } finally {
            executor.shutdownNow()
        }
    }

    private companion object {
        const val APP_BC_PROVIDER = "org.bouncycastle.jce.provider.BouncyCastleProvider"
        const val TIMEOUT_MS = 5_000
    }
}
