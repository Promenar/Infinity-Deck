package com.promenar.infinity.domain.capability

import com.promenar.infinity.data.proxy.BuiltInProxyRouting
import com.promenar.infinity.data.proxy.DisabledBuiltInProxyRouting
import com.promenar.infinity.data.proxy.InstalledBuiltInProxyRouting
import com.promenar.infinity.data.proxy.applyOptionalBuiltInProxy
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.EventListener
import okhttp3.Protocol
import okhttp3.OkHttpClient
import okhttp3.Request

internal class PluginFeedUnavailable : IOException()

/** 目录与 APK 各自独立固定信任根。下载只核验目录约束，安装前仍须验 APK 身份及实际签名。 */
class PluginFeed internal constructor(
    private val trustedCertSha256: String,
    feedCertificateDer: ByteArray,
    private val http: OkHttpClient,
    private val routing: () -> BuiltInProxyRouting = { InstalledBuiltInProxyRouting.routing },
    private val now: () -> Long,
) {
    constructor(trustedCertSha256: String, feedCertificateDer: ByteArray) :
        this(trustedCertSha256, feedCertificateDer, client, now = { System.currentTimeMillis() / 1000 })

    private val certificate = validated {
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(feedCertificateDer.inputStream()) as X509Certificate
        require(cert.encoded.contentEquals(feedCertificateDer))
        require(feedCertificateDer.sha256() != trustedCertSha256.lowercase())
        require((cert.publicKey as RSAPublicKey).modulus.bitLength() >= 2048)
        cert
    }

    private class Feed(
        val protocol: Int, val revision: Long, val issued: Long, val expires: Long, val index: String, val envelope: String,
    ) {
        fun validAt(time: Long) = time in issued until expires
    }

    private class State(val feed: Feed, val directory: PluginDirectory)
    @Volatile private var state: State? = null
    val revision: Long get() = state?.feed?.revision ?: 0L
    // 目录过期后只允许已授权的存量插件离线工作，不再发起下载或新授权。
    internal val lastVerified: Map<String, PluginEntry> get() = state?.directory?.snapshot?.plugins.orEmpty()
    val snapshot: PluginDirectorySnapshot
        get() = state?.takeIf { it.feed.validAt(now()) }?.directory?.snapshot ?: PluginDirectorySnapshot()

    /** 仅接受本机私有存储。过期时保留修订号及已下架版本，禁止据此下载。 */
    @Synchronized
    fun restoreHistory(json: String, installed: Map<String, Long> = emptyMap()): PluginDirectorySnapshot = validated {
        require(state == null)
        val saved = Json.parseToJsonElement(json).jsonObject
        require(saved.keys == setOf("feed", "history") && saved.toString() == json)
        val signed = verify(saved.getValue("feed").jsonPrimitive.content)
        val directory = PluginDirectory(trustedCertSha256)
        val restored = directory.restoreHistory(saved.getValue("history").jsonPrimitive.content, installed)
        val verified = PluginDirectory(trustedCertSha256).refresh(signed.index)
        require(restored.plugins == verified.plugins && verified.plugins.values.all { it.minHostProtocol <= signed.protocol })
        state = State(signed, directory)
        snapshot
    }

    /** persist 须在返回前原子保存到私有存储，写入失败抛异常即可保持当前状态。 */
    suspend fun refresh(
        installed: Map<String, Long> = emptyMap(),
        persist: (String) -> Unit,
    ): PluginDirectorySnapshot = withContext(Dispatchers.IO) {
        val transport = transport(routing())
        val signed = try {
            requestFeed(transport, URL_V2, 2)
        } catch (missing: PluginFeedUnavailable) {
            if (state?.feed?.protocol == 2) throw missing
            requestFeed(transport, URL_V1, 1)
        }
        val context = currentCoroutineContext()
        synchronized(this@PluginFeed) {
            val old = state
            require(signed.validAt(now()) && (old == null || signed.protocol >= old.feed.protocol))
            require(old == null || signed.revision > old.feed.revision || signed.envelope == old.feed.envelope)
            val next = PluginDirectory(trustedCertSha256)
            old?.let { next.restoreHistory(it.directory.exportHistory(), installed) }
            val result = validated { next.refresh(signed.index, installed) }
            require(result.plugins.values.all { it.minHostProtocol <= signed.protocol })
            val saved = buildJsonObject {
                put("feed", signed.envelope)
                put("history", next.exportHistory())
            }.toString()
            context.ensureActive()
            persist(saved)
            state = State(signed, next)
            result
        }
    }

    private suspend fun requestFeed(transport: OkHttpClient, url: String, protocol: Int): Feed {
        val output = ByteArrayOutputStream()
        fetch(transport, url, MAX_FEED, Resource.FEED, output) { _, _ -> }
        return validated {
            verify(output.toByteArray().decodeToString(throwOnInvalidSequence = true)).also {
                require(it.protocol == protocol)
            }
        }
    }

    /** 输出仅用于私有临时文件，调用方负责关闭流并在校验失败时丢弃文件。 */
    suspend fun download(
        entry: PluginEntry,
        output: OutputStream,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Unit = withContext(Dispatchers.IO) {
        download(transport(routing()), entry, output, onProgress)
    }

    /** 隔离宿主只测当前签名目录的官网对象，不接受外部地址，不生成安装文件。 */
    internal suspend fun measureDownload(
        pluginId: String, direct: Boolean, onStage: (String) -> Unit = {}, onRoute: (String) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        val entry = requireNotNull(snapshot.plugins[pluginId])
        require(entry.url == pluginObjectUrl(entry.sha256, 0))
        val selected = if (direct) DisabledBuiltInProxyRouting else routing()
        val discard = object : OutputStream() {
            override fun write(value: Int) = Unit
            override fun write(buffer: ByteArray, offset: Int, count: Int) = Unit
        }
        // 两组样本都从新连接开始，允许同一包的分块复用连接。
        val sample = transport(selected, onRoute).newBuilder().connectionPool(ConnectionPool())
            .eventListener(object : EventListener() {
                override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
                    onStage(if (proxy == Proxy.NO_PROXY) "directStart" else "builtinStart")
                }

                override fun secureConnectStart(call: Call) = onStage("tlsStart")

                override fun connectFailed(
                    call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?, ioe: IOException,
                ) {
                    // 仅匹配固定错误类别，不将地址、请求头或原始异常交给测试宿主。
                    onStage(when (ioe.message) {
                        "Unexpected response code for CONNECT: 502" -> "tunnel502"
                        "Unexpected response code for CONNECT: 400" -> "tunnel400"
                        "Failed to authenticate with proxy" -> "tunnel407"
                        else -> "connectFailed"
                    })
                }
            }).build()
        try {
            download(sample, entry, discard) { _, _ -> }
            entry.sizeBytes
        } finally {
            sample.connectionPool.evictAll()
        }
    }

    private suspend fun download(
        transport: OkHttpClient, entry: PluginEntry, output: OutputStream, onProgress: (Long, Long) -> Unit,
    ) {
        val current = requireNotNull(snapshot.plugins[entry.id])
        require(current == entry)
        val digest = MessageDigest.getInstance("SHA-256")
        val sink = DigestOutputStream(output, digest)
        val url = requireNotNull(current.url)
        if (url == pluginObjectUrl(current.sha256, 0)) {
            var offset = 0L
            while (offset < current.sizeBytes) {
                currentCoroutineContext().ensureActive()
                require(snapshot.plugins[current.id] == current)
                val length = minOf(BLOCK_SIZE, current.sizeBytes - offset)
                val blockUrl = pluginObjectUrl(current.sha256, offset / BLOCK_SIZE)
                fetch(transport, blockUrl, length, Resource.BLOCK, sink) { received, _ ->
                    onProgress(offset + received, current.sizeBytes)
                }
                offset += length
            }
        } else {
            fetch(transport, url, current.sizeBytes, Resource.GITHUB_APK, sink, onProgress)
        }
        currentCoroutineContext().ensureActive()
        require(digest.digest().hex() == current.sha256)
        require(snapshot.plugins[current.id] == current)
    }

    private fun verify(envelope: String): Feed {
        require(envelope.length <= MAX_FEED)
        val match = requireNotNull(ENVELOPE.matchEntire(envelope.trim()))
        val payload = Base64.getDecoder().decode(match.groupValues[1])
        val signature = Base64.getDecoder().decode(match.groupValues[2])
        require(Signature.getInstance("SHA256withRSA").run {
            initVerify(certificate.publicKey)
            update(payload)
            verify(signature)
        })
        val parts = payload.decodeToString(throwOnInvalidSequence = true).split('\n', limit = 5)
        require(parts.size == 5)
        val protocol = when (parts[0]) {
            "Infinity-Deck-Plugin-Feed-v1" -> 1
            "Infinity-Deck-Plugin-Feed-v2" -> 2
            else -> throw IllegalArgumentException()
        }
        val revision = parts[1].toLong()
        val issued = parts[2].toLong()
        val expires = parts[3].toLong()
        require(revision > 0 && issued > 0 && expires > issued && expires - issued <= 30L * 86400)
        certificate.checkValidity(Date(Math.multiplyExact(issued, 1000L)))
        certificate.checkValidity(Date(Math.multiplyExact(expires, 1000L)))
        return Feed(protocol, revision, issued, expires, parts[4], match.value)
    }

    private enum class Resource { FEED, GITHUB_APK, BLOCK }

    // 目录和整包分别选路。显式固定出口，防止系统代理、连接复用或代理重启令分块中途换路。
    private fun transport(source: BuiltInProxyRouting, onRoute: ((String) -> Unit)? = null): OkHttpClient {
        val endpoint = source.endpoint.value
        return http.newBuilder().proxy(endpoint?.proxy ?: Proxy.NO_PROXY).apply {
            if (endpoint != null) {
                // 官网和 GitHub 均为固定公网 HTTPS 目标，复用 CONNECT 质询与凭据隔离策略。
                applyOptionalBuiltInProxy(routing = { source }, publicTargetOnly = true)
                addInterceptor { chain ->
                    if (source.endpoint.value != endpoint) throw IOException()
                    chain.proceed(chain.request())
                }
            }
            if (onRoute != null) addNetworkInterceptor { chain ->
                val actual = chain.connection()?.route()?.proxy
                onRoute(when {
                    actual == Proxy.NO_PROXY -> "direct"
                    endpoint?.matches(actual) == true -> "builtin"
                    else -> throw IOException()
                })
                chain.proceed(chain.request())
            }
        }.build()
    }

    // 独立客户端不共享账号、Cookie、缓存或日志拦截器。每次重定向重新建请求。
    private suspend fun fetch(
        transport: OkHttpClient,
        url: String, limit: Long, resource: Resource, output: OutputStream, progress: (Long, Long) -> Unit,
    ) {
        val apk = resource != Resource.FEED
        var target = url
        repeat(3) { hop ->
            val request = Request.Builder().url(target).header("Accept-Encoding", "identity").build()
            val call = transport.newCall(request)
            // 大包可持续传输，连接、单次读写超时和用户取消仍然生效。
            if (apk) call.timeout().clearTimeout()
            val result = suspendCancellableCoroutine<Boolean> { continuation ->
                continuation.invokeOnCancellation { call.cancel() }
                try {
                    val data = call.execute().use { response ->
                        if (response.code in REDIRECTS) {
                            require(resource == Resource.GITHUB_APK && hop < 2)
                            target = checkedRedirect(response.headers("Location").single())
                            return@use false
                        }
                        if (!apk && response.code == 404) throw PluginFeedUnavailable()
                        if (response.code != 200) throw IOException()
                        val body = requireNotNull(response.body)
                        if (resource == Resource.BLOCK) {
                            val lengths = response.headers("Content-Length")
                            require(lengths.isEmpty() || lengths.singleOrNull() == limit.toString())
                        }
                        val size = body.contentLength()
                        require(size == -1L || (size <= limit && (!apk || size == limit)))
                        val buffer = ByteArray(32 * 1024)
                        var received = 0L
                        val stream = body.byteStream()
                        while (true) {
                            continuation.context.ensureActive()
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(count <= limit - received)
                            output.write(buffer, 0, count)
                            received += count
                            progress(received, limit)
                        }
                        require(!apk || received == limit)
                        true
                    }
                    continuation.resumeWith(Result.success(data))
                } catch (e: Exception) {
                    continuation.resumeWithException(when (e) {
                        is CancellationException -> e
                        is PluginFeedUnavailable -> e
                        is IOException -> IOException("无法获取插件资源。")
                        else -> IllegalArgumentException("插件资源校验失败。")
                    })
                }
            }
            if (result) return
        }
        throw IllegalArgumentException("插件资源跳转过多。")
    }

    private companion object {
        const val URL_V2 = "https://infinityware.work/plugins/feed-v2.json"
        const val URL_V1 = "https://infinityware.work/plugins/feed.json"
        const val BLOCK_SIZE = 16L * 1024 * 1024
        const val MAX_FEED = 512L * 1024
        val ENVELOPE = Regex("""\{"payload":"([A-Za-z0-9+/=]+)","signature":"([A-Za-z0-9+/=]+)"\}""")
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
        val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(60, TimeUnit.SECONDS).build()

        fun checkedRedirect(value: String): String {
            val uri = URI(value)
            require(uri.scheme == "https" && uri.host == "release-assets.githubusercontent.com")
            require(uri.rawUserInfo == null && uri.port in setOf(-1, 443) && uri.fragment == null)
            return value
        }

        fun ByteArray.sha256() = MessageDigest.getInstance("SHA-256").digest(this).hex()
        fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

        inline fun <T> validated(block: () -> T): T = try {
            block()
        } catch (_: Exception) {
            throw IllegalArgumentException("插件目录校验失败。")
        }
    }
}
