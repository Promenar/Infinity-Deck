package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.network.ConnectProxyFixture
import com.promenar.infinity.data.proxy.BuiltInProxyEndpoint
import com.promenar.infinity.data.proxy.BuiltInProxyRouting
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.math.BigInteger
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.UnknownHostException
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Dns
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
    private val modernUrl = "https://infinityware.work/plugins/feed-v2.json"
    private val legacyUrl = "https://infinityware.work/plugins/feed.json"
    private var modernCode = 200
    private var code = 200
    private var body = signed()
    private var redirect: String? = cdn
    private var data = bytes
    private val objects = "https://infinityware.work/plugins/objects/"
    private var objectResponse: (Response.Builder, String) -> Unit = { response, _ ->
        response.code(200).body(data.toResponseBody())
    }
    private val urls = mutableListOf<String>()
    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        assertThat(request.header("Authorization")).isNull()
        assertThat(request.header("Cookie")).isNull()
        val url = request.url.toString()
        urls.add(url)
        val response = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("测试")
        when {
            url == modernUrl -> response.code(modernCode).body(body.toResponseBody())
            url == legacyUrl -> response.code(code).body(body.toResponseBody())
            url.startsWith(objects) -> {
                assertThat(request.header("Accept-Encoding")).isEqualTo("identity")
                objectResponse(response, url.substringAfterLast('/'))
                response
            }
            url == asset && redirect != null -> response.code(302).header("Location", redirect!!).body("".toResponseBody())
            else -> response.code(200).body(data.toResponseBody())
        }.build()
    }.build()

    private fun feed() = PluginFeed(cert, der, http) { now }

    private suspend fun PluginFeed.download(
        entry: PluginEntry, progress: (Long, Long) -> Unit = { _, _ -> },
    ): ByteArray = ByteArrayOutputStream().also { download(entry, it, progress) }.toByteArray()

    private fun signed(rev: Int = 2, row: String = item, issued: Long = now, ttl: Long = 60, protocol: Int = 2): String {
        val index = """{"schemaVersion":1,"channel":"release","plugins":[$row]}"""
        val payload = "Infinity-Deck-Plugin-Feed-v$protocol\n$rev\n$issued\n${issued + ttl}\n$index".toByteArray()
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(key.private)
            update(payload)
            sign()
        }
        val enc = Base64.getEncoder()
        return """{"payload":"${enc.encodeToString(payload)}","signature":"${enc.encodeToString(signature)}"}"""
    }

    private val routing = object : BuiltInProxyRouting {
        override val endpoint = MutableStateFlow<BuiltInProxyEndpoint?>(null)
    }

    @Test fun `目录及分块使用实时内置端点且代理失败不回退或拼接直连数据`() {
        val lookups = mutableListOf<String>()
        var serveFeed = true
        body = signed(row = item.replace(asset, "$objects$digest/0.bin"))
        val base = OkHttpClient.Builder()
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    lookups += hostname
                    throw UnknownHostException()
                }
            })
            .addInterceptor { chain ->
                if (serveFeed && chain.request().url.toString() == modernUrl) {
                    Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("测试")
                        .code(200).body(body.toResponseBody()).build()
                } else chain.proceed(chain.request())
            }.build()
        val client = PluginFeed(cert, der, base, { routing }) { now }
        val entry = runBlocking { client.refresh {} }.plugins.getValue("office")
        serveFeed = false
        val sink = ByteArrayOutputStream()
        for (directory in listOf(true, false)) {
            ConnectProxyFixture().use { proxy ->
                val port = (proxy.proxy.address() as InetSocketAddress).port
                routing.endpoint.value = BuiltInProxyEndpoint(port, "fixture", "fixture")
                assertThrows<IOException> {
                    runBlocking { if (directory) client.refresh {} else client.download(entry, sink) }
                }
                assertThat(runBlocking { withTimeout(5000) { proxy.connect.await() } })
                    .isEqualTo("CONNECT infinityware.work:443 HTTP/1.1")
            }
        }
        ConnectProxyFixture().use { proxy ->
            val port = (proxy.proxy.address() as InetSocketAddress).port
            routing.endpoint.value = BuiltInProxyEndpoint(port, "fixture", "fixture")
            val events = mutableListOf<String>()
            assertThrows<IOException> {
                runBlocking { client.measureDownload("office", false, { events += it }) { events += it } }
            }
            assertThat(events).containsExactly("builtinStart", "tunnel502").inOrder()
        }
        assertThat(lookups).isEmpty()
        assertThat(sink.size()).isEqualTo(0)
        // 显式对照请求不使用已登记的代理，未启用代理时普通请求也直接解析官网。
        assertThrows<IOException> { runBlocking { client.measureDownload("office", true) {} } }
        routing.endpoint.value = null
        assertThrows<IOException> { runBlocking { client.refresh {} } }
        assertThat(lookups).containsExactly("infinityware.work", "infinityware.work")
        assertThat(client.snapshot.plugins["office"]).isEqualTo(entry)
    }

    @Test fun `隔离测速只接受有效目录中的官网对象并复用整包校验`() {
        val client = PluginFeed(cert, der, http, { routing }) { now }
        runBlocking { client.refresh {} }
        assertThrows<IllegalArgumentException> { runBlocking { client.measureDownload("office", true) {} } }
        body = signed(3, item.replace(asset, "$objects$digest/0.bin"))
        runBlocking { client.refresh {} }
        urls.clear()
        assertThrows<IllegalArgumentException> { runBlocking { client.measureDownload(asset, false) {} } }
        assertThat(urls).isEmpty()
        val routes = mutableListOf<String>()
        for (direct in listOf(false, true)) {
            assertThat(runBlocking { client.measureDownload("office", direct) { routes += it } }).isEqualTo(4L)
        }
        // 模拟响应没有建立网络连接，不能仅根据配置声称走了某条线路。
        assertThat(routes).isEmpty()
        data = "fake".toByteArray()
        assertThrows<IllegalArgumentException> { runBlocking { client.measureDownload("office", true) {} } }
        now += 60
        assertThrows<IllegalArgumentException> { runBlocking { client.measureDownload("office", false) {} } }
        assertThat(urls).hasSize(3)
    }

    @Test fun `官网按 16 MiB 分块流式下载并保持累计进度和完整摘要`() {
        val block = ByteArray(16 * 1024 * 1024) { it.toByte() }
        val hash = MessageDigest.getInstance("SHA-256").apply { update(block) }
            .digest(bytes).joinToString("") { "%02x".format(it) }
        val first = "$objects$hash/0.bin"
        val second = "$objects$hash/1.bin"
        val length = block.size.toLong() + bytes.size
        body = signed(row = item.replace("HostProtocol\":1", "HostProtocol\":2")
            .replace(digest, hash).replace("Bytes\":4", "Bytes\":$length").replace(asset, first))
        val client = feed()
        val entry = runBlocking { client.refresh {} }.plugins.getValue("office")
        val sink = object : java.io.OutputStream() {
            var written = 0L
            override fun write(value: Int) = error("应批量写入")
            override fun write(buffer: ByteArray, offset: Int, count: Int) {
                assertThat(count).isAtMost(32 * 1024)
                written += count
            }
        }
        objectResponse = { response, name ->
            response.code(200).body((if (name == "0.bin") block else data).toResponseBody())
        }
        var previous = 0L
        runBlocking {
            client.download(entry, sink) { written, total ->
                assertThat(total).isEqualTo(length)
                assertThat(written).isEqualTo(sink.written)
                assertThat(written).isGreaterThan(previous)
                previous = written
            }
        }
        assertThat(previous).isEqualTo(length)
        assertThat(urls).containsExactly(modernUrl, first, second).inOrder()
        data = "fake".toByteArray()
        assertThrows<IllegalArgumentException> { runBlocking { client.download(entry, sink) } }
        urls.clear()
        assertThrows<CancellationException> {
            runBlocking { client.download(entry, sink) { _, _ -> throw CancellationException() } }
        }
        assertThat(urls).containsExactly(first)
        urls.clear()
        assertThrows<IllegalArgumentException> {
            runBlocking { client.download(entry, sink) { n, _ -> if (n == block.size.toLong()) now += 60 } }
        }
        assertThat(urls).containsExactly(first)
    }

    @Test fun `官网拒绝跳转和异常块长度并校验单块实际内容`() {
        val url = "$objects$digest/0.bin"
        body = signed(row = item.replace(asset, url))
        val client = feed()
        val entry = runBlocking { client.refresh {} }.plugins.getValue("office")
        assertThat(runBlocking { client.download(entry) }).isEqualTo(bytes)
        for (bad in listOf("a", "fake", "longer")) {
            data = bad.toByteArray()
            assertThrows<IllegalArgumentException> { runBlocking { client.download(entry) } }
        }
        objectResponse = { response, _ ->
            response.code(200).header("Content-Length", "5").body(bytes.toResponseBody())
        }
        assertThrows<IllegalArgumentException> { runBlocking { client.download(entry) } }
        objectResponse = { response, _ ->
            response.code(302).header("Location", cdn).body("".toResponseBody())
        }
        urls.clear()
        assertThrows<IllegalArgumentException> { runBlocking { client.download(entry) } }
        assertThat(urls).containsExactly(url)
    }

    @Test fun `官网未开放时保留已签名缓存但不伪造空目录`() {
        val client = feed()
        runBlocking { client.refresh {} }
        modernCode = 404
        code = 404
        assertThrows<PluginFeedUnavailable> { runBlocking { client.refresh {} } }
        assertThat(client.snapshot.plugins).containsKey("office")
    }

    @Test fun `仅新版目录未开放时读取旧版并在升级后防降级`() {
        var saved = ""
        modernCode = 404
        body = signed(protocol = 1)
        runBlocking { feed().refresh { saved = it } }
        assertThat(urls).containsExactly(modernUrl, legacyUrl).inOrder()
        val client = feed()
        client.restoreHistory(saved)
        val row = item.replace("HostProtocol\":1", "HostProtocol\":2")
            .replace("Code\":2", "Code\":3").replace("Bytes\":4", "Bytes\":33554433")
        body = signed(3, row, protocol = 1)
        assertThrows<IllegalArgumentException> { runBlocking { client.refresh {} } }
        modernCode = 200
        assertThrows<IllegalArgumentException> { runBlocking { client.refresh {} } }
        body = signed(3, row)
        runBlocking { client.refresh { saved = it } }
        val restored = feed()
        assertThat(restored.restoreHistory(saved).plugins.getValue("office").sizeBytes).isEqualTo(33554433L)
        modernCode = 404
        urls.clear()
        assertThrows<PluginFeedUnavailable> { runBlocking { restored.refresh {} } }
        assertThat(urls).containsExactly(modernUrl)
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
            signed(row = item.replace("Bytes\":4", "Bytes\":9223372036854775808")), "x".repeat(524289),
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

    @Test fun `边下载边写入并在写入失败时终止`() {
        val client = feed()
        data = ByteArray(128 * 1024) { it.toByte() }
        val sha = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
        body = signed(row = item.replace(digest, sha).replace("Bytes\":4", "Bytes\":${data.size}"))
        val entry = runBlocking { client.refresh {} }.plugins.getValue("office")
        val sink = ByteArrayOutputStream()
        val chunks = mutableListOf<Long>()
        runBlocking {
            client.download(entry, sink) { written, total ->
                assertThat(written).isEqualTo(sink.size().toLong())
                assertThat(total).isEqualTo(data.size.toLong())
                chunks.add(written)
            }
        }
        assertThat(chunks.size).isGreaterThan(1)
        assertThat(sink.toByteArray()).isEqualTo(data)
        val full = object : java.io.OutputStream() {
            override fun write(value: Int) = throw IOException()
        }
        assertThrows<IOException> { runBlocking { client.download(entry, full) } }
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
