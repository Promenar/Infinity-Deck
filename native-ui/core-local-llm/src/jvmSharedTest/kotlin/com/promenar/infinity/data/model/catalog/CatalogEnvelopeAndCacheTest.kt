package com.promenar.infinity.data.model.catalog

import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test

class CatalogEnvelopeAndCacheTest {
    private val keys = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private val verifier = CatalogEnvelopeVerifier(mapOf("test" to keys.public.encoded))
    private val recommendationSource = localRecommendationFixture().readText()
    private val recommendationsJson = recommendationSource
        .substringAfter("\"recommendations\":")
        .substringBeforeLast("}")
        .trim()
    private val catalog = """{"schemaVersion":3,"generatedAt":"2026-09-22T00:00:00Z","sources":[],"records":[{"canonicalModelId":"test/a","displayName":"A","source":"MODELS_DEV"}],"localRecommendations":$recommendationsJson}""".toByteArray()

    @After
    fun tearDown() {
        CatalogEnvelopeVerifier.resetDefaultPayloadParser()
    }

    private fun envelope(
        version: Long = 10,
        data: ByteArray = catalog,
        file: String? = null,
        keyId: String = "test",
    ): ByteArray {
        val hash = catalogSha256(data)
        val payload = Json.encodeToString(
            CatalogManifest(1, version, "2026-09-22T00:00:00Z", file ?: "catalog-$hash.json", data.size, hash, 1),
        ).toByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(keys.private)
            update(payload)
        }.sign()
        return Json.encodeToString(
            CatalogEnvelope(keyId, Base64.getEncoder().encodeToString(payload), Base64.getEncoder().encodeToString(signature)),
        ).toByteArray()
    }

    @Test fun `生产公钥表同时注册新旧名称且共用同一密钥`() {
        val publicKeys = catalogPublicKeys()
        assertThat(publicKeys.keys).containsExactly(
            "infinity-catalog-p256-20260922", "nexara-catalog-p256-20260922",
        )
        assertThat(publicKeys.getValue("infinity-catalog-p256-20260922"))
            .isEqualTo(publicKeys.getValue("nexara-catalog-p256-20260922"))
        CatalogEnvelopeVerifier(publicKeys)
    }

    @Test fun `有效签名和哈希直接提取本地推荐清单并支持可选宿主负载解析器`() {
        CatalogEnvelopeVerifier.registerDefaultPayloadParser { text -> "parsed:${text.length}" }
        val verified = verifier.verify(envelope(), catalog)
        assertThat(verified.manifest.catalogVersion).isEqualTo(10)
        assertThat(verified.localRecommendations).hasSize(9)
        assertThat(verified.parsedPayload).isEqualTo("parsed:${catalog.decodeToString().length}")
    }

    @Test fun `篡改签名未知公钥和内容哈希均拒绝`() {
        val original = Json.decodeFromString<CatalogEnvelope>(envelope().decodeToString())
        val bad = original.copy(signature = Base64.getEncoder().encodeToString(ByteArray(72)))
        assertThrows(Exception::class.java) { verifier.verify(Json.encodeToString(bad).toByteArray(), catalog) }
        assertThrows(Exception::class.java) { verifier.verify(Json.encodeToString(original.copy(keyId = "remote-key")).toByteArray(), catalog) }
        assertThrows(Exception::class.java) { verifier.verify(envelope(), catalog + 32) }
    }

    @Test fun `签名合法也不能指定路径逃逸或超大信封`() {
        assertThrows(Exception::class.java) { verifier.readManifest(envelope(file = "../catalog.json")) }
        assertThrows(Exception::class.java) { verifier.readManifest(ByteArray(MAX_MANIFEST_BYTES + 1) { ' '.code.toByte() }) }
    }

    @Test fun `缓存拒绝旧版本和同版本不同内容并保持有效内容`() {
        val root = Files.createTempDirectory("catalog-test").toFile()
        try {
            val cache = ModelCatalogCache(root, verifier)
            cache.install(verifier.verify(envelope(20), catalog))
            assertThrows(Exception::class.java) { cache.install(verifier.verify(envelope(19), catalog)) }
            val other = """{"schemaVersion":3,"generatedAt":"2026-09-22T00:00:00Z","sources":[],"records":[{"canonicalModelId":"test/b","displayName":"B","source":"MODELS_DEV"}]}""".toByteArray()
            assertThrows(Exception::class.java) { cache.install(verifier.verify(envelope(20, other), other)) }
            assertThat(ModelCatalogCache(root, verifier).load()?.manifest?.catalogVersion).isEqualTo(20)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun `提交指针失败时重启保留上一有效版本`() {
        val root = Files.createTempDirectory("catalog-test").toFile()
        try {
            ModelCatalogCache(root, verifier).install(verifier.verify(envelope(20), catalog))
            val failing = ModelCatalogCache(root, verifier, beforePointerCommit = { error("模拟磁盘故障") })
            assertThrows(Exception::class.java) { failing.install(verifier.verify(envelope(21), catalog)) }
            assertThat(ModelCatalogCache(root, verifier).load()?.manifest?.catalogVersion).isEqualTo(20)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun `丢失或损坏指针从验签目录恢复且拒绝回放`() {
        for (missing in listOf(true, false)) {
            val root = Files.createTempDirectory("catalog-test").toFile()
            try {
                val cache = ModelCatalogCache(root, verifier)
                cache.install(verifier.verify(envelope(20), catalog))
                cache.install(verifier.verify(envelope(21), catalog))
                if (missing) root.resolve("state.json").delete() else root.resolve("state.json").writeText("{")
                assertThat(cache.load()?.manifest?.catalogVersion).isEqualTo(21)
                assertThrows(Exception::class.java) { cache.install(verifier.verify(envelope(19), catalog)) }
            } finally {
                root.deleteRecursively()
            }
        }
    }

    @Test fun `当前缓存损坏回退上一版本但不降低版本高水位`() {
        val root = Files.createTempDirectory("catalog-test").toFile()
        try {
            val cache = ModelCatalogCache(root, verifier)
            cache.install(verifier.verify(envelope(20), catalog))
            cache.install(verifier.verify(envelope(21), catalog))
            root.resolve("v21-${catalogSha256(catalog)}/catalog.json").writeText("损坏")
            assertThat(cache.load()?.manifest?.catalogVersion).isEqualTo(20)
            assertThrows(Exception::class.java) { cache.install(verifier.verify(envelope(20), catalog)) }
        } finally {
            root.deleteRecursively()
        }
    }
}
