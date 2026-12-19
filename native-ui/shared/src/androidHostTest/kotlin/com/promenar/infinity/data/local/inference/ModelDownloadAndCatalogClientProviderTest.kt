package com.promenar.infinity.data.local.inference

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.catalog.CatalogEnvelope
import com.promenar.infinity.data.model.catalog.CatalogEnvelopeVerifier
import com.promenar.infinity.data.model.catalog.CatalogManifest
import com.promenar.infinity.data.model.catalog.ModelCatalogCache
import com.promenar.infinity.data.model.catalog.ModelCatalogUpdater
import com.promenar.infinity.data.model.catalog.PagesCatalogTransport
import com.promenar.infinity.data.model.catalog.PublishedModelCatalog
import com.promenar.infinity.data.model.catalog.catalogSha256
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.PlatformPaths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger

class ModelDownloadAndCatalogClientProviderTest {
    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `ModelDownloader 惰性求值注入的 clientProvider 并在独立下载句柄间复用客户端`() = runTest {
        val directory = Files.createTempDirectory("downloader-client-provider-").toFile()
        val payload = "voice-asr-model-fixture".encodeToByteArray()
        val providerInvocations = AtomicInteger(0)
        val interceptedUrls = mutableListOf<String>()
        val customClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                synchronized(interceptedUrls) {
                    interceptedUrls += chain.request().url.toString()
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

        try {
            val downloader = ModelDownloader(
                modelsDir = directory,
                clientProvider = {
                    providerInvocations.incrementAndGet()
                    customClient
                },
            )
            // 仅构造实例时不提前初始化 OkHttpClient。
            assertThat(providerInvocations.get()).isEqualTo(0)

            val first = downloader.downloadFile(
                url = "https://models.voice.invalid/first.onnx",
                fileName = "first.onnx",
                directory = directory,
                expectedSha256 = sha256(payload),
                expectedBytes = payload.size.toLong(),
            ).getOrThrow()
            val second = downloader.forIndependentDownload().downloadFile(
                url = "https://models.voice.invalid/second.onnx",
                fileName = "second.onnx",
                directory = directory,
                expectedSha256 = sha256(payload),
                expectedBytes = payload.size.toLong(),
            ).getOrThrow()

            assertThat(providerInvocations.get()).isEqualTo(1)
            assertThat(first.readBytes()).isEqualTo(payload)
            assertThat(second.readBytes()).isEqualTo(payload)
            assertThat(interceptedUrls).containsExactly(
                "https://models.voice.invalid/first.onnx",
                "https://models.voice.invalid/second.onnx",
            ).inOrder()
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `PagesCatalogTransport 注入 clientProvider 时绕过内置代理且继续禁止重定向`() {
        runBlocking {
        val root = Files.createTempDirectory("catalog-client-provider-").toFile()
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val verifier = CatalogEnvelopeVerifier(mapOf("voice-test-key" to keys.public.encoded))
        val catalogBytes = """{"schemaVersion":3,"generatedAt":"2026-09-22T00:00:00Z","sources":[],"records":[{"canonicalModelId":"test/voice","displayName":"Voice","source":"MODELS_DEV"}]}""".encodeToByteArray()
        val catalogHash = catalogSha256(catalogBytes)
        val catalogFile = "catalog-$catalogHash.json"
        val manifestPayload = Json.encodeToString(
            CatalogManifest(1, 12L, "2026-09-22T00:00:00Z", catalogFile, catalogBytes.size, catalogHash, 1),
        ).encodeToByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(keys.private)
            update(manifestPayload)
        }.sign()
        val envelopeBytes = Json.encodeToString(
            CatalogEnvelope(
                keyId = "voice-test-key",
                payload = Base64.getEncoder().encodeToString(manifestPayload),
                signature = Base64.getEncoder().encodeToString(signature),
            ),
        ).encodeToByteArray()

        var redirectManifest = false
        val providerInvocations = AtomicInteger(0)
        val seenPaths = mutableListOf<String>()
        val standardOkHttp = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val path = chain.request().url.encodedPath
                synchronized(seenPaths) { seenPaths += path }
                if (redirectManifest && path.endsWith("/manifest.json")) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .message("Found")
                        .header("Location", "https://evil.invalid/manifest.json")
                        .body(ByteArray(0).toResponseBody())
                        .build()
                } else {
                    val body = when {
                        path.endsWith("/manifest.json") -> envelopeBytes
                        path.endsWith("/$catalogFile") -> catalogBytes
                        else -> error("未预期的目录请求路径: $path")
                    }
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Length", body.size.toString())
                        .body(body.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        try {
            val transport = PagesCatalogTransport(
                builtInProxy = { error("注入外部 clientProvider 时不得读取内置代理路由") },
                baseUrl = "https://catalog.voice.invalid/model-catalog/v1",
                clientProvider = {
                    providerInvocations.incrementAndGet()
                    standardOkHttp
                },
            )

            var installed: PublishedModelCatalog? = null
            val updater = ModelCatalogUpdater(
                cache = ModelCatalogCache(root, verifier),
                verifier = verifier,
                transport = transport,
                lastCheckedAt = { 0L },
                markCheckedAt = {},
                onInstalled = { installed = it },
            )
            updater.refresh(force = true)
            assertThat(installed?.records?.map { it.canonicalModelId }).containsExactly("test/voice")
            assertThat(providerInvocations.get()).isEqualTo(2)
            assertThat(seenPaths).containsExactly(
                "/model-catalog/v1/manifest.json",
                "/model-catalog/v1/$catalogFile",
            ).inOrder()

            // 即便外部传入的 OkHttpClient 默认开启了 followRedirects，PagesCatalogTransport 仍须拒绝 302 跳转。
            redirectManifest = true
            assertThrows(IllegalArgumentException::class.java) {
                kotlinx.coroutines.runBlocking {
                    transport.read("manifest.json", 64 * 1024)
                }
            }
            assertThat(seenPaths.count { it.contains("evil") }).isEqualTo(0)
        } finally {
            root.deleteRecursively()
        }
        }
    }

    @Test
    fun `ModelCatalogUpdater_create 支持注入外部 clientProvider`() {
        runBlocking {
        val root = Files.createTempDirectory("catalog-factory-provider-").toFile()
        val providerInvocations = AtomicInteger(0)
        val requestedUrls = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                synchronized(requestedUrls) { requestedUrls += chain.request().url.toString() }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body(ByteArray(0).toResponseBody())
                    .build()
            }
            .build()

        try {
            val paths = FakePlatformPaths(root)
            val stores = InMemoryKeyValueStoreFactory()
            val updater = ModelCatalogUpdater.create(
                paths = paths,
                stores = stores,
                clientProvider = {
                    providerInvocations.incrementAndGet()
                    client
                },
            ) {}

            updater.refresh(force = true)
            assertThat(providerInvocations.get()).isEqualTo(1)
            assertThat(requestedUrls).containsExactly(
                "${PagesCatalogTransport.DEFAULT_CATALOG_BASE_URL}/manifest.json",
            )
        } finally {
            root.deleteRecursively()
        }
        }
    }

    private class FakePlatformPaths(root: File) : PlatformPaths {
        override val dataDir: File = root.resolve("data").apply { mkdirs() }
        override val cacheDir: File = root.resolve("cache").apply { mkdirs() }
        override val filesDir: File = root.resolve("files").apply { mkdirs() }
        override val noBackupFilesDir: File = root.resolve("no_backup").apply { mkdirs() }
        override val workspacesDir: File = root.resolve("workspaces").apply { mkdirs() }
        override val wallpapersDir: File = root.resolve("wallpapers").apply { mkdirs() }
        override val recordingsDir: File = root.resolve("recordings").apply { mkdirs() }
        override val avatarsDir: File = root.resolve("avatars").apply { mkdirs() }
        override val tempDir: File = root.resolve("temp").apply { mkdirs() }
        override val prefsDir: File = root.resolve("prefs").apply { mkdirs() }
    }

    private class InMemoryKeyValueStoreFactory : KeyValueStoreFactory {
        private val stores = mutableMapOf<String, InMemoryKeyValueStore>()
        override fun open(name: String): KeyValueStore = stores.getOrPut(name) { InMemoryKeyValueStore(name) }
    }

    private class InMemoryKeyValueStore(override val name: String) : KeyValueStore {
        private val map = mutableMapOf<String, Any?>()
        override fun getString(key: String, defaultValue: String?): String? = map[key] as? String ?: defaultValue
        override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
        override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
        override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? = map[key] as? Set<String> ?: defaultValue
        override fun contains(key: String): Boolean = key in map
        override fun all(): Map<String, Any?> = map.toMap()
        override fun observeKeys(): Flow<String?> = emptyFlow()
        override fun edit(): KeyValueEditor = object : KeyValueEditor {
            private val staged = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var cleared = false
            override fun putString(key: String, value: String?) = apply { staged[key] = value }
            override fun putInt(key: String, value: Int) = apply { staged[key] = value }
            override fun putLong(key: String, value: Long) = apply { staged[key] = value }
            override fun putFloat(key: String, value: Float) = apply { staged[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { staged[key] = value }
            override fun putStringSet(key: String, value: Set<String>?) = apply { staged[key] = value?.toSet() }
            override fun remove(key: String) = apply { removals += key }
            override fun clear() = apply { cleared = true }
            override fun apply() { commit() }
            override fun commit(): Boolean {
                if (cleared) map.clear()
                removals.forEach(map::remove)
                staged.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
                return true
            }
        }
    }
}
