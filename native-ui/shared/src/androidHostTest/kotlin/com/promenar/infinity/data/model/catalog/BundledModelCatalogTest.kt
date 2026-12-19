package com.promenar.infinity.data.model.catalog

import android.app.Application
import android.content.res.AssetManager
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class BundledModelCatalogTest {
    private lateinit var catalog: BundledModelCatalog

    @Before
    fun setUp() {
        catalog = BundledModelCatalog.load(applicationWithBundledCatalog())
    }

    @Test
    fun `本地推荐目录随内置资产加载`() {
        assertThat(catalog.localRecommendations)
            .isEqualTo(LocalModelRecommendation.fromJson(localRecommendationFixture().readText()))
    }

    @Test
    fun `内置快照解析可选价格并拒绝无效数字`() {
        val source = """[{"canonicalModelId":"vendor/demo","displayName":"Demo",
            "pricing":{"inputPerMillion":0,"outputPerMillion":1,"cacheReadPerMillion":0.02}}]"""
        val catalog = BundledModelCatalog.fromJson(source)
        val record = catalog.findExact("demo")
        assertThat(record?.pricing?.cacheReadPerMillion).isEqualTo(0.02)
        assertThat(record?.pricing?.inputPerMillion).isEqualTo(0.0)
        assertThrows(IllegalArgumentException::class.java) {
            BundledModelCatalog.fromJson(source.replace("0.02", "-0.02"))
        }
    }

    @Test
    fun `规范化目录所有 canonical ID 唯一且精确可达`() {
        val records = catalog.records

        assertThat(records.map { it.canonicalModelId }.distinct()).hasSize(records.size)
        records.forEach { record ->
            assertThat(catalog.findExact(record.canonicalModelId)).isEqualTo(record)
        }
    }

    @Test
    fun `真实目录 manifest 与快照结构及记录数一致`() {
        val modelsFile = bundledCatalogFile()
        val manifest = Json.parseToJsonElement(manifestFile().readText()).jsonObject

        assertThat(manifest.getValue("source").jsonPrimitive.content)
            .isEqualTo("https://models.dev/models.json")
        assertThat(manifest.getValue("license").jsonPrimitive.content).isEqualTo("MIT")
        assertThat(manifest.getValue("schemaVersion").jsonPrimitive.int).isEqualTo(2)
        assertThat(manifest.getValue("recordCount").jsonPrimitive.int).isEqualTo(catalog.records.size)
        assertThat(manifest.getValue("catalogSha256").jsonPrimitive.content)
            .isEqualTo(sha256(modelsFile.readBytes()))
    }

    @Test
    fun `固定 fixture 中 reasoning true 记录解析为推理能力支持`() {
        val fixtureCatalog = semanticCatalog()
        val reasoningRecords = fixtureCatalog.records.filter {
            it.capabilities[ModelCapability.REASONING] == SupportState.SUPPORTED
        }

        assertThat(reasoningRecords).isNotEmpty()
        reasoningRecords.forEach { record ->
            assertThat(ModelMetadataResolver(fixtureCatalog.records)
                .resolve(record.canonicalModelId).capabilities[ModelCapability.REASONING])
                .isEqualTo(SupportState.SUPPORTED)
        }
    }

    @Test
    fun `唯一短别名精确可达`() {
        val uniqueShortAliases = catalog.records
            .groupBy { it.canonicalModelId.substringAfter('/') }
            .filterValues { it.size == 1 }

        assertThat(uniqueShortAliases).isNotEmpty()
        uniqueShortAliases.forEach { (shortAlias, records) ->
            assertThat(catalog.findExact(shortAlias)).isEqualTo(records.single())
        }
    }

    @Test
    fun `同优先级短别名歧义不按声明顺序解析`() {
        val first = record(canonicalModelId = "vendor-a/shared-model", aliases = setOf("shared-model"))
        val second = record(canonicalModelId = "vendor-b/shared-model", aliases = setOf("shared-model"))
        val ambiguousCatalog = BundledModelCatalog.fromRecords(listOf(first, second))

        assertThat(ambiguousCatalog.findExact("shared-model")).isNull()
        assertThat(ModelMetadataResolver(ambiguousCatalog.records).resolve("shared-model").diagnostics)
            .containsExactly("ambiguous_exact_match")
    }

    @Test
    fun `Infinity Deck 修正逐字段回落到公共目录`() {
        val resolved = ModelCatalogRuntime.resolverFor(semanticCatalog()).resolve("deepseek-v4-flash")

        assertThat(resolved.displayName).isEqualTo("DeepSeek V4 Flash")
        assertThat(resolved.familyName).isEqualTo("DeepSeek V4")
        assertThat(resolved.capabilities[ModelCapability.REASONING])
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.sourceByField["displayName"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
        assertThat(resolved.sourceByField["familyName"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
        assertThat(resolved.sourceByField["capabilities.REASONING"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
        assertThat(resolved.contextTokens).isEqualTo(1_000_000)
        assertThat(resolved.outputTokens).isEqualTo(384_000)
        assertThat(resolved.capabilities[ModelCapability.STRUCTURED_OUTPUT])
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.capabilities[ModelCapability.TOOL_CALLING])
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.sourceByField["contextTokens"])
            .isEqualTo(MetadataSource.MODELS_DEV)
        assertThat(resolved.sourceByField["outputTokens"])
            .isEqualTo(MetadataSource.MODELS_DEV)
        assertThat(resolved.sourceByField["capabilities.STRUCTURED_OUTPUT"])
            .isEqualTo(MetadataSource.MODELS_DEV)
        assertThat(resolved.sourceByField["capabilities.TOOL_CALLING"])
            .isEqualTo(MetadataSource.MODELS_DEV)
    }

    @Test
    fun `canonical ID 原样保留而规范化只用于索引 key`() {
        val fixtureCatalog = semanticCatalog()
        val record = fixtureCatalog.findExact("minimax-m3")

        assertThat(record?.canonicalModelId).isEqualTo("minimax/MiniMax-M3")
        assertThat(fixtureCatalog.findExact("minimax/MiniMax-M3")?.canonicalModelId)
            .isEqualTo("minimax/MiniMax-M3")
    }

    @Test
    fun `三条专用 snapshot ID 使用显式 workload`() {
        val runtimeResolver = ModelCatalogRuntime.resolverFor(semanticCatalog())

        val embedding = runtimeResolver.resolve("google/gemini-embedding-001")
        assertThat(embedding.workload).isEqualTo(ModelWorkload.EMBEDDING)
        assertThat(embedding.contextTokens).isEqualTo(2_048)
        assertThat(embedding.outputTokens).isEqualTo(1)
        assertThat(embedding.knowledgeCutoff).isEqualTo("2025-05")
        assertThat(embedding.sourceByField["workload"]).isEqualTo(MetadataSource.INFINITY_OVERRIDE)

        val multimodalEmbedding = runtimeResolver.resolve("nvidia/llama-nemotron-embed-vl-1b-v2")
        assertThat(multimodalEmbedding.workload).isEqualTo(ModelWorkload.EMBEDDING)
        assertThat(multimodalEmbedding.contextTokens).isEqualTo(32_768)
        assertThat(multimodalEmbedding.outputTokens).isEqualTo(2_048)
        assertThat(multimodalEmbedding.capabilities[ModelCapability.VISION_INPUT])
            .isEqualTo(SupportState.SUPPORTED)

        val rerank = runtimeResolver.resolve("nvidia/llama-nemotron-rerank-vl-1b-v2")
        assertThat(rerank.workload).isEqualTo(ModelWorkload.RERANK)
        assertThat(rerank.contextTokens).isEqualTo(128_000)
        assertThat(rerank.outputTokens).isEqualTo(4_096)
        assertThat(rerank.capabilities[ModelCapability.REASONING])
            .isEqualTo(SupportState.UNSUPPORTED)
        assertThat(rerank.capabilities[ModelCapability.TOOL_CALLING])
            .isEqualTo(SupportState.UNSUPPORTED)
        assertThat(rerank.capabilities[ModelCapability.STRUCTURED_OUTPUT])
            .isEqualTo(SupportState.UNKNOWN)
        assertThat(rerank.sourceByField["contextTokens"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
    }

    @Test
    fun `运行时 resolver 保留 MiniMax 上游 canonical 大小写`() {
        val runtimeResolver = ModelCatalogRuntime.resolverFor(semanticCatalog())

        assertThat(runtimeResolver.resolve("minimax-m3").canonicalModelId)
            .isEqualTo("minimax/MiniMax-M3")
        assertThat(runtimeResolver.resolve("minimax-m2.7-highspeed").canonicalModelId)
            .isEqualTo("minimax/MiniMax-M2.7-highspeed")
    }

    @Test
    fun `固定 fixture 中上游新增旧兼容型号仍由 Infinity Deck exact overlay 优先`() {
        val fixtureCatalog = BundledModelCatalog.fromJson(semanticFixtureFile().readText())
        val runtimeResolver = ModelCatalogRuntime.resolverFor(fixtureCatalog)

        assertThat(fixtureCatalog.findExact("o1-preview")?.canonicalModelId)
            .isEqualTo("openai/o1-preview")
        val resolved = runtimeResolver.resolve("o1-preview")
        assertThat(resolved.canonicalModelId).isEqualTo("o1-preview")
        assertThat(resolved.displayName).isEqualTo("O1 Preview")
        assertThat(resolved.familyName).isEqualTo("OpenAI O1")
        assertThat(resolved.capabilities[ModelCapability.REASONING])
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.contextTokens).isEqualTo(128_000)
        assertThat(resolved.sourceByField["canonicalModelId"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
        assertThat(resolved.sourceByField["displayName"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
        assertThat(resolved.sourceByField["contextTokens"])
            .isEqualTo(MetadataSource.INFINITY_OVERRIDE)
    }

    @Test
    fun `固定 fixture 精确保留模态与可选字段语义`() {
        val fixtureCatalog = BundledModelCatalog.fromJson(semanticFixtureFile().readText())
        val record = fixtureCatalog.findExact("fixture/vision-model")

        assertThat(record?.displayName).isEqualTo("Fixture Vision Model")
        assertThat(record?.workload).isEqualTo(ModelWorkload.GENERATIVE_TEXT)
        assertThat(record?.capabilities?.get(ModelCapability.VISION_INPUT))
            .isEqualTo(SupportState.SUPPORTED)
        assertThat(record?.capabilities?.get(ModelCapability.REASONING))
            .isEqualTo(SupportState.UNKNOWN)
        assertThat(record?.capabilities?.get(ModelCapability.TOOL_CALLING))
            .isEqualTo(SupportState.UNSUPPORTED)
        assertThat(record?.capabilities?.get(ModelCapability.STRUCTURED_OUTPUT))
            .isEqualTo(SupportState.UNKNOWN)
        assertThat(record?.contextTokens).isEqualTo(8_192)
        assertThat(record?.inputTokens).isNull()
        assertThat(record?.outputTokens).isEqualTo(2_048)
    }

    @Test
    fun `解析结果集合对外不可变`() {
        val resolved = ModelCatalogRuntime.resolverFor(semanticCatalog()).resolve("deepseek-v4-flash")

        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (resolved.capabilities as MutableMap<ModelCapability, SupportState>)[ModelCapability.REASONING] =
                SupportState.UNKNOWN
        }
        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (resolved.sourceByField as MutableMap<String, MetadataSource>)["displayName"] =
                MetadataSource.FALLBACK
        }
        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (resolved.diagnostics as MutableSet<String>).add("mutated")
        }
    }

    @Test
    fun `畸形 JSON 后运行时只保留 Infinity Deck 精确修正`() {
        ModelCatalogRuntime.withTestResolver(ModelCatalogRuntime.resolverFor(catalog)) {
            ModelCatalogRuntime.withUninitializedTestRuntime {
                ModelCatalogRuntime.initialize(applicationWithBundledCatalog(malformedJson = true))

                assertThat(ModelCatalogRuntime.resolver.resolveExactOrNull("deepseek-v4-flash")).isNotNull()
                assertThat(ModelCatalogRuntime.resolver.resolveExactOrNull("qwen-flash")).isNull()
                val unknown = ModelCatalogRuntime.resolver.resolve("future-provider/model-x")
                assertThat(unknown.canonicalModelId).isNull()
                assertThat(unknown.workload).isEqualTo(ModelWorkload.UNKNOWN)
            }

            assertThat(ModelCatalogRuntime.resolver.resolveExactOrNull("qwen-flash")).isNotNull()
        }
    }

    @Test
    fun `生产目录只初始化一次且并发调用安全`() {
        val openCount = AtomicInteger()
        val assets = mockk<AssetManager>()
        every { assets.open("model-catalog/models-dev.normalized.json") } answers {
            openCount.incrementAndGet()
            bundledCatalogFile().inputStream()
        }
        every { assets.open("model-catalog/local-model-recommendations.json") } answers {
            localRecommendationFixture().inputStream()
        }
        val application = mockk<Application>().also { app ->
            every { app.assets } returns assets
        }

        ModelCatalogRuntime.withUninitializedTestRuntime {
            val start = CountDownLatch(1)
            val executor = Executors.newFixedThreadPool(4)
            try {
                val tasks = List(4) {
                    executor.submit {
                        start.await()
                        ModelCatalogRuntime.initialize(application)
                    }
                }
                start.countDown()
                tasks.forEach { it.get() }
            } finally {
                executor.shutdownNow()
            }

            assertThat(openCount.get()).isEqualTo(1)
        }
    }

    @Test
    fun `旧版远端推荐目录不含桌面专属条目时保留内置桌面高阶推荐`() {
        val stalePublished = PublishedModelCatalog.fromJson(
            publishedCatalogJson(
                localRecommendationsJson = """[
                    {
                        "id": "qwen3.5-2b-q4km",
                        "displayName": "Qwen3.5-2B",
                        "family": "Qwen3.5",
                        "purposes": ["recording_organize", "chat"],
                        "tier": "balanced",
                        "minRamGb": 8,
                        "minEngineBuild": 12076,
                        "quantization": "Q4_K_M",
                        "format": "GGUF",
                        "filename": "Qwen3.5-2B-Q4_K_M-remote.gguf",
                        "revision": "rev-remote",
                        "bytes": 1280000000,
                        "sha256": "${"a".repeat(64)}",
                        "license": "Apache-2.0",
                        "url": "https://huggingface.co/example/qwen3.5-2b.gguf",
                        "fallbackUrls": [],
                        "defaults": {
                            "workload": "GENERATIVE_TEXT",
                            "type": "reasoning",
                            "contextTokens": 32768,
                            "outputTokens": 4096,
                            "capabilities": ["tool_calling"]
                        }
                    }
                ]""",
            ),
        )

        ModelCatalogRuntime.withUninitializedTestRuntime {
            ModelCatalogRuntime.initialize(applicationWithBundledCatalog())
            ModelCatalogRuntime.installPublished(stalePublished)

            val merged = ModelCatalogRuntime.localRecommendations
            val ids = merged.map { it.id }
            assertThat(ids).contains("qwen3.5-2b-q4km")
            assertThat(ids).containsAtLeast(
                "qwen3.5-9b-q4_k_m",
                "gemma-4-26b-a4b-ud-q4_k_m",
                "qwen3.6-35b-a3b-ud-q4_k_m",
                "qwen4-35b-a3b-rp-uncensored-iq4_xs",
                "gemma-4-26b-a4b-zh-rp-uncensored-q4_k_m",
            )
            // 远端版本优先保留，不得被内置同 ID 覆盖
            assertThat(merged.first { it.id == "qwen3.5-2b-q4km" }.filename)
                .isEqualTo("Qwen3.5-2B-Q4_K_M-remote.gguf")
        }
    }

    @Test
    fun `新版远端推荐目录包含桌面专属条目时由远端热更新完全接管`() {
        val desktopAwarePublished = PublishedModelCatalog.fromJson(
            publishedCatalogJson(
                localRecommendationsJson = """[
                    {
                        "id": "remote-desktop-flagship",
                        "displayName": "Remote Desktop Flagship",
                        "family": "Qwen4",
                        "platforms": ["desktop"],
                        "badge": "flagship",
                        "purposes": ["chat"],
                        "tier": "balanced",
                        "minRamGb": 32,
                        "minEngineBuild": 12076,
                        "quantization": "Q4_K_M",
                        "format": "GGUF",
                        "filename": "Remote-Desktop-Flagship.gguf",
                        "revision": "rev-desktop",
                        "bytes": 18000000000,
                        "sha256": "${"b".repeat(64)}",
                        "license": "Apache-2.0",
                        "url": "https://huggingface.co/example/remote-desktop.gguf",
                        "fallbackUrls": [],
                        "defaults": {
                            "workload": "GENERATIVE_TEXT",
                            "type": "reasoning",
                            "contextTokens": 65536,
                            "outputTokens": 8192,
                            "capabilities": ["tool_calling"]
                        }
                    }
                ]""",
            ),
        )

        ModelCatalogRuntime.withUninitializedTestRuntime {
            ModelCatalogRuntime.initialize(applicationWithBundledCatalog())
            ModelCatalogRuntime.installPublished(desktopAwarePublished)

            assertThat(ModelCatalogRuntime.localRecommendations.map { it.id })
                .containsExactly("remote-desktop-flagship")
        }
    }

    @Test
    fun `多模态上线前的远端推荐目录按文件名补齐视觉编码器`() {
        val bundled = catalog.localRecommendations
        val small = bundled.single { it.id == "qwen3.5-0.8b-q4_k_m" }
        val desktop = bundled.single { it.id == "qwen3.5-9b-q4_k_m" }
        assertThat(small.mmproj).isNotNull()
        assertThat(desktop.mmproj).isNotNull()

        val remoteSmall = small.copy(
            id = small.id.uppercase(),
            filename = small.filename.lowercase(),
            defaults = small.defaults.copy(capabilities = listOf("chat", "toolcalling")),
            mmproj = null,
        )
        val remoteChanged = bundled.single { it.id == "qwen3.5-2b-q4_k_m" }.copy(
            filename = "Qwen3.5-2B-Q4_K_M-remote.gguf",
            mmproj = null,
        )
        val remoteDesktop = desktop.copy(
            id = "remote-${desktop.id}",
            defaults = desktop.defaults.copy(capabilities = listOf("chat", "vision")),
            mmproj = null,
        )
        val expectedSmall = remoteSmall.copy(
            mmproj = small.mmproj,
            defaults = remoteSmall.defaults.copy(capabilities = listOf("chat", "toolcalling", "vision")),
        )
        val expectedDesktop = remoteDesktop.copy(mmproj = desktop.mmproj)

        val merged = ModelCatalogRuntime.mergeLocalRecommendations(listOf(remoteSmall, remoteChanged), bundled)
        assertThat(merged).containsAtLeast(expectedSmall, remoteChanged, desktop)

        val mergedWithDesktop = ModelCatalogRuntime.mergeLocalRecommendations(
            listOf(remoteSmall, remoteChanged, remoteDesktop), bundled,
        )
        assertThat(mergedWithDesktop).containsExactly(expectedSmall, remoteChanged, expectedDesktop).inOrder()
    }

    @Test
    fun `多模态上线后的远端推荐目录保留远端省略的视觉编码器`() {
        val bundled = catalog.localRecommendations
        val small = bundled.single { it.id == "qwen3.5-0.8b-q4_k_m" }
        val other = bundled.single { it.id == "qwen3.5-2b-q4_k_m" }
        val desktop = bundled.single { it.id == "qwen3.5-9b-q4_k_m" }
        assertThat(small.mmproj).isNotNull()
        assertThat(other.mmproj).isNotNull()
        assertThat(desktop.mmproj).isNotNull()

        val remoteSmall = small.copy(
            defaults = small.defaults.copy(capabilities = listOf("chat", "toolcalling")),
            mmproj = null,
        )
        val published = listOf(remoteSmall, other)
        assertThat(ModelCatalogRuntime.mergeLocalRecommendations(published, bundled))
            .containsAtLeast(remoteSmall, other, desktop)

        val publishedWithDesktop = published + desktop
        assertThat(ModelCatalogRuntime.mergeLocalRecommendations(publishedWithDesktop, bundled))
            .containsExactlyElementsIn(publishedWithDesktop).inOrder()
    }

    private fun publishedCatalogJson(localRecommendationsJson: String): String = """
        {
            "schemaVersion": 3,
            "generatedAt": "2026-12-19T05:24:53Z",
            "sources": [
                {
                    "id": "models.dev",
                    "url": "https://models.dev/models.json",
                    "fetchedAt": "2026-12-19T05:24:53Z",
                    "sha256": "${"0".repeat(64)}",
                    "license": "MIT"
                }
            ],
            "records": [
                {
                    "canonicalModelId": "vendor/demo",
                    "exactAliases": ["vendor/demo", "demo"],
                    "displayName": "Demo",
                    "source": "MODELS_DEV",
                    "workload": "GENERATIVE_TEXT"
                }
            ],
            "localRecommendations": $localRecommendationsJson
        }
    """.trimIndent()

    private fun record(
        canonicalModelId: String,
        aliases: Set<String>,
    ) = ModelMetadataRecord(
        canonicalModelId = canonicalModelId,
        exactAliases = aliases,
        displayName = canonicalModelId,
        familyName = null,
        workload = ModelWorkload.GENERATIVE_TEXT,
        capabilities = emptyMap(),
        contextTokens = null,
        inputTokens = null,
        outputTokens = null,
        knowledgeCutoff = null,
        source = MetadataSource.MODELS_DEV,
    )

    private fun applicationWithBundledCatalog(malformedJson: Boolean = false): Application {
        val assets = mockk<AssetManager>()
        every { assets.open("model-catalog/models-dev.normalized.json") } answers {
            if (malformedJson) "{not-valid-json".byteInputStream() else bundledCatalogFile().inputStream()
        }
        every { assets.open("model-catalog/local-model-recommendations.json") } answers {
            localRecommendationFixture().inputStream()
        }
        return mockk<Application>().also { application ->
            every { application.assets } returns assets
        }
    }

    private fun bundledCatalogFile(): File = listOf(
        File("shared/src/androidMain/assets/model-catalog/models-dev.normalized.json"),
        File("src/androidMain/assets/model-catalog/models-dev.normalized.json"),
        File("native-ui/shared/src/androidMain/assets/model-catalog/models-dev.normalized.json"),
    ).firstOrNull(File::isFile)
        ?: error("models-dev.normalized.json fixture is unavailable")

    private fun manifestFile(): File = listOf(
        File("shared/src/androidMain/assets/model-catalog/manifest.json"),
        File("src/androidMain/assets/model-catalog/manifest.json"),
        File("native-ui/shared/src/androidMain/assets/model-catalog/manifest.json"),
    ).firstOrNull(File::isFile)
        ?: error("model-catalog manifest fixture is unavailable")

    private fun semanticFixtureFile(): File = listOf(
        File("shared/src/androidHostTest/resources/model-catalog/catalog-semantics.json"),
        File("src/androidHostTest/resources/model-catalog/catalog-semantics.json"),
        File("native-ui/shared/src/androidHostTest/resources/model-catalog/catalog-semantics.json"),
    ).firstOrNull(File::isFile)
        ?: error("catalog semantics fixture is unavailable")

    private fun semanticCatalog(): BundledModelCatalog =
        BundledModelCatalog.fromJson(semanticFixtureFile().readText())

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { byte -> "%02x".format(byte) }
}
