package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PluginFeedTest {
    private val cert = "ab".repeat(32)
    private val asset = "https://github.com/Promenar/Infinity-Deck/releases/download/v1/office.apk"
    private val cdn = "https://release-assets.githubusercontent.com/github-production-release-asset/1/2?test=ok"
    private val bytes = "test".toByteArray()
    private val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val item = """{"id":"office","packageName":"com.promenar.infinity.plugin.office","versionCode":2,
        "versionName":"2.0.0","minSdk":31,"abis":[],"minHostProtocol":1,"maxHostProtocol":1,
        "filename":"office.apk","certSha256":"$cert","sha256":"$digest","sizeBytes":4,"url":"$asset"}"""
    private var now = 1_800_000_000L
    private var code = 200
    private var body = signed()
    private var redirect: String? = cdn
    private var data = bytes
    private val urls = mutableListOf<String>()
    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        assertThat(request.header("Authorization")).isNull()
        assertThat(request.header("Cookie")).isNull()
        val url = request.url.toString()
        urls.add(url)
        val response = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("测试")
        when {
            url == "https://infinityware.work/plugins/feed.json" -> response.code(code).body(body.toResponseBody())
            url == asset && redirect != null -> response.code(302).header("Location", redirect!!).body("".toResponseBody())
            else -> response.code(200).body(data.toResponseBody())
        }.build()
    }.build()

    private fun feed() = PluginFeed(cert, der, http) { now }

    private fun signed(rev: Int = 2, row: String = item, issued: Long = now, ttl: Long = 60): String {
        val index = """{"schemaVersion":1,"channel":"release","plugins":[$row]}"""
        val payload = "Infinity-Deck-Plugin-Feed-v1\n$rev\n$issued\n${issued + ttl}\n$index".toByteArray()
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(key.private)
            update(payload)
            sign()
        }
        val enc = Base64.getEncoder()
        return """{"payload":"${enc.encodeToString(payload)}","signature":"${enc.encodeToString(signature)}"}"""
    }

    @Test fun `官网未开放时保留已签名缓存但不伪造空目录`() {
        val client = feed()
        runBlocking { client.refresh {} }
        code = 404
        assertThrows<PluginFeedUnavailable> { runBlocking { client.refresh {} } }
        assertThat(client.snapshot.plugins).containsKey("office")
    }

    @Test fun `缓存重验签且保存失败不变更快照`() {
        val feed = feed()
        var saved = ""
        runBlocking { feed.refresh { saved = it } }
        val restored = feed()
        assertThat(restored.restoreHistory(saved, mapOf("office" to 1L)).updates).containsExactly("office")
        assertThrows<IllegalArgumentException> { restored.restoreHistory(saved) }
        assertThrows<IllegalArgumentException> { feed().restoreHistory(saved.replace("office", "other")) }
        body = signed(3, "")
        assertThrows<IOException> { runBlocking { restored.refresh { throw IOException() } } }
        assertThat(restored.revision).isEqualTo(2L)
        assertThat(restored.snapshot.plugins.keys).containsExactly("office")
    }

    @Test fun `过期后不下载且保留已撤下版本和修订下限`() {
        var saved = ""
        val client = feed()
        val entry = runBlocking { client.refresh { saved = it } }.plugins.getValue("office")
        now += 60
        assertThrows<IllegalArgumentException> { runBlocking { client.download(entry) } }
        val stale = feed()
        assertThat(stale.restoreHistory(saved).plugins).isEmpty()
        assertThat(stale.revision).isEqualTo(2L)
        body = signed(3, "")
        runBlocking { stale.refresh { saved = it } }
        val fresh = feed()
        fresh.restoreHistory(saved)
        for (bad in listOf(signed(2), signed(3), signed(4, item.replace("Code\":2", "Code\":1")))) {
            body = bad
            assertThrows<IllegalArgumentException> { runBlocking { fresh.refresh {} } }
        }
        assertThat(fresh.revision).isEqualTo(3L)
    }

    @Test fun `拒绝错误签名时间窗口异常及过大目录`() {
        for (bad in listOf(
            body.replace("signature\":\"", "signature\":\"AA"), signed(issued = now + 1),
            signed(ttl = 0), signed(ttl = 31 * 86400L), signed(issued = now - 60),
            signed(row = item.replace("Bytes\":4", "Bytes\":4194305")), "x".repeat(524289),
        )) {
            body = bad
            assertThrows<IllegalArgumentException> { runBlocking { feed().refresh {} } }
        }
    }

    @Test fun `仅下载当前签名目录条目且核验体积与摘要`() {
        val feed = feed()
        val entry = runBlocking { feed.refresh {} }.plugins.getValue("office")
        assertThrows<IllegalArgumentException> { runBlocking { feed.download(entry.copy(url = cdn)) } }
        val progress = mutableListOf<Pair<Long, Long>>()
        assertThat(runBlocking { feed.download(entry) { n, total -> progress.add(n to total) } }).isEqualTo(bytes)
        assertThat(progress.last()).isEqualTo(4L to 4L)
        assertThat(urls.drop(1)).containsExactly(asset, cdn).inOrder()
        redirect = null
        for (bad in listOf("x", "wrong", "fake")) {
            data = bad.toByteArray()
            assertThrows<IllegalArgumentException> { runBlocking { feed.download(entry) } }
        }
        data = bytes
        assertThrows<CancellationException> { runBlocking { feed.download(entry) { _, _ -> throw CancellationException() } } }
    }

    @Test fun `拒绝越界跳转且错误消息不含查询参数`() {
        val feed = feed()
        val entry = runBlocking { feed.refresh {} }.plugins.getValue("office")
        for (bad in listOf(
            cdn.replace("https:", "http:"), cdn.replace(".com/", ".com.invalid/"),
            cdn.replace(".com/", ".com:8443/"), cdn.replace("://", "://user@"), "$cdn#fragment",
        )) {
            redirect = bad
            val error = assertThrows<IllegalArgumentException> { runBlocking { feed.download(entry) } }
            assertThat(error.message).doesNotContain("test=ok")
            assertThat(urls.last()).isEqualTo(asset)
        }
    }

    private companion object {
        val key = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val name = X500Name("CN=PluginFeedTest")
        val der = JcaX509v3CertificateBuilder(
            name, BigInteger.ONE, Date(0), Date(2_000_000_000_000L), name, key.public,
        ).build(JcaContentSignerBuilder("SHA256withRSA").build(key.private)).encoded
    }
}
