package com.promenar.infinity.data.model.catalog

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ModelPricing
import org.junit.Test
import org.junit.Assert.assertThrows

class PublishedModelCatalogTest {
    @Test
    fun `schema3解析三态额度作用域与未知字段`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {
              "canonicalModelId":"vendor/model-x",
              "displayName":"Model X",
              "source":"OPENROUTER",
              "providerScope":"openrouter",
              "exactAliases":["model-x"],
              "workload":"GENERATIVE_TEXT",
              "reasoning":false,
              "tool_call":true,
              "contextTokens":128000,
              "inputTokens":120000,
              "outputTokens":8000,
              "pricing":{"inputPerMillion":0,"outputPerMillion":0.75,"cacheWriteLongTtlPerMillion":0.2},
              "modalities":{"input":["text","image"],"output":["text"]},
              "futureField":{"kept":"ignored"}
            }
        """))

        val record = catalog.records.single()
        assertThat(record.providerScope).isEqualTo("openrouter")
        assertThat(record.capabilities[ModelCapability.REASONING]).isEqualTo(SupportState.UNSUPPORTED)
        assertThat(record.capabilities[ModelCapability.TOOL_CALLING]).isEqualTo(SupportState.SUPPORTED)
        assertThat(record.contextTokens).isEqualTo(128000)
        assertThat(record.inputTokens).isEqualTo(120000)
        assertThat(record.outputTokens).isEqualTo(8000)
        assertThat(record.pricing).isEqualTo(ModelPricing(0.0, 0.75, cacheWriteLongTtlPerMillion = 0.2))
        assertThat(record.capabilities[ModelCapability.VISION_INPUT]).isEqualTo(SupportState.SUPPORTED)
    }

    @Test
    fun `定价只接受完整有限非负数且按报价作用域解析`() {
        for (pricing in listOf(
            """{"outputPerMillion":1}""",
            """{"inputPerMillion":0,"outputPerMillion":-1}""",
            """{"inputPerMillion":0,"outputPerMillion":1e999}""",
            """{"inputPerMillion":0,"outputPerMillion":NaN}""",
            """{"inputPerMillion":0,"outputPerMillion":"1"}""",
            """{"inputPerMillion":0,"outputPerMillion":1,"cacheReadPerMillion":-1}""",
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                PublishedModelCatalog.fromJson(catalogJson("""
                    {"canonicalModelId":"m","displayName":"M","source":"MODELS_DEV","pricing":$pricing}
                """))
            }
        }
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {"canonicalModelId":"vendor/m","displayName":"M","source":"MODELS_DEV","exactAliases":["m"],
             "pricing":{"inputPerMillion":1,"outputPerMillion":2,"cacheReadPerMillion":0.1}},
            {"canonicalModelId":"m","displayName":"M via vendor","source":"LITELLM","providerScope":"vendor",
             "pricing":{"inputPerMillion":3,"outputPerMillion":4}}
        """))
        val resolver = ModelMetadataResolver(catalog.records)
        val scoped = resolver.resolve("m", sourceProviderId = "vendor")
        assertThat(scoped.pricing?.inputPerMillion).isEqualTo(3.0)
        assertThat(scoped.pricing?.cacheReadPerMillion).isNull()
        assertThat(scoped.sourceByField["pricing"]).isEqualTo(MetadataSource.LITELLM)
        assertThat(resolver.resolve("m").pricing?.inputPerMillion).isEqualTo(1.0)
        val overridden = resolver.resolve(
            "m", sourceProviderId = "vendor",
            providerMetadata = ModelMetadataOverride(pricing = ModelPricing(5.0, 6.0)),
            userOverride = ModelMetadataOverride(pricing = ModelPricing(7.0, 8.0)),
        )
        assertThat(overridden.pricing).isEqualTo(ModelPricing(7.0, 8.0))
        assertThat(overridden.sourceByField["pricing"]).isEqualTo(MetadataSource.USER)
    }

    @Test
    fun `完全重复source scope raw identity拒绝整个目录`() {
        listOf(
            """{"canonicalModelId":"same","displayName":"A","source":"MODELS_DEV"},
                {"canonicalModelId":"same","displayName":"B","source":"MODELS_DEV"}""",
            """{"canonicalModelId":"same","displayName":"A","source":"MODELS_DEV","providerScope":"vendor"},
                {"canonicalModelId":"same","displayName":"B","source":"MODELS_DEV","providerScope":"vendor"}""",
        ).forEach { records ->
            assertThrows(IllegalArgumentException::class.java) {
                PublishedModelCatalog.fromJson(catalogJson(records))
            }
        }
    }

    @Test
    fun `大小写不同wire identity保留为独立记录且查找时报告歧义`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {"canonicalModelId":"together_ai/BAAI/bge-base-en-v1.5","displayName":"Upper","source":"LITELLM","providerScope":"together_ai"},
            {"canonicalModelId":"together_ai/baai/bge-base-en-v1.5","displayName":"Lower","source":"LITELLM","providerScope":"together_ai"}
        """))

        assertThat(catalog.records).hasSize(2)
        val resolved = ModelMetadataResolver(catalog.records).resolve(
            "together_ai/BAAI/bge-base-en-v1.5",
            sourceProviderId = "together_ai",
        )
        assertThat(resolved.canonicalModelId).isNull()
        assertThat(resolved.offeringId).isNull()
        assertThat(resolved.diagnostics).contains("ambiguous_exact_match")
    }

    @Test
    fun `已知字段错误类型负值溢出和空ID均拒绝`() {
        listOf(
            """{"canonicalModelId":"","displayName":"A","source":"MODELS_DEV"}""",
            """{"canonicalModelId":"a","displayName":"A","source":"MODELS_DEV","reasoning":"true"}""",
            """{"canonicalModelId":"a","displayName":"A","source":"MODELS_DEV","contextTokens":-1}""",
            """{"canonicalModelId":"a","displayName":"A","source":"MODELS_DEV","outputTokens":2147483648}""",
        ).forEach { record ->
            assertThrows(IllegalArgumentException::class.java) {
                PublishedModelCatalog.fromJson(catalogJson(record))
            }
        }
    }

    @Test
    fun `同scope同offering可由不同source分别描述`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {"canonicalModelId":"vendor/model","displayName":"Models Dev","source":"MODELS_DEV","providerScope":"openai"},
            {"canonicalModelId":"vendor/model","displayName":"LiteLLM","source":"LITELLM","providerScope":"openai"}
        """))

        assertThat(catalog.records).hasSize(2)
    }

    @Test
    fun `输入集合在解析后不可由外部修改`() {
        val records = PublishedModelCatalog.fromJson(catalogJson(
            """{"canonicalModelId":"a","displayName":"A","source":"MODELS_DEV","exactAliases":["alias"]}""",
        )).records

        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (records as MutableList<ModelMetadataRecord>).clear()
        }
        assertThat(records.single().exactAliases).containsExactly("alias")
    }

    @Test
    fun `云端重排记录与本地覆盖合并时仍可解析精确身份`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {
              "canonicalModelId":"BAAI/bge-reranker-v2-m3",
              "displayName":"BGE Reranker V2 M3",
              "source":"INFINITY_OVERRIDE",
              "exactAliases":["bge-reranker-v2-m3","Pro/BAAI/bge-reranker-v2-m3"],
              "family":"BGE",
              "workload":"RERANK",
              "contextTokens":8192
            }
        """))

        assertThat(catalog.records.single().capabilities[ModelCapability.CHAT_ENDPOINT])
            .isEqualTo(SupportState.UNSUPPORTED)
        val resolver = ModelMetadataResolver(catalog.records + INFINITY_EXACT_MODEL_OVERRIDES.values)
        val result = resolver.resolve("Free/BAAI/bge-reranker-v2-m3")
        assertThat(result.workload).isEqualTo(ModelWorkload.RERANK)
        assertThat(result.canonicalModelId).isEqualTo("BAAI/bge-reranker-v2-m3")
        assertThat(result.diagnostics).isEmpty()
    }

    @Test
    fun `兼容线上目录旧版AUDIO类型按模型ID细分并拒绝未知workload`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {"canonicalModelId":"google/gemini-2.5-flash-tts","displayName":"Gemini 2.5 Flash TTS","source":"MODELS_DEV","workload":"AUDIO"},
            {"canonicalModelId":"google/lyria-3.5","displayName":"Lyria 3.5","source":"MODELS_DEV","workload":"AUDIO"},
            {"canonicalModelId":"openai/gpt-realtime-whisper","displayName":"GPT Realtime Whisper","source":"MODELS_DEV","workload":"AUDIO"},
            {"canonicalModelId":"google/gemini-3.5-transcribe-live","displayName":"Gemini 3.5 Transcribe Live","source":"MODELS_DEV","workload":"AUDIO"}
        """))

        val byId = catalog.records.associateBy { it.canonicalModelId }
        assertThat(byId["google/gemini-2.5-flash-tts"]?.workload).isEqualTo(ModelWorkload.SPEECH)
        assertThat(byId["google/lyria-3.5"]?.workload).isEqualTo(ModelWorkload.MUSIC)
        assertThat(byId["openai/gpt-realtime-whisper"]?.workload).isEqualTo(ModelWorkload.REALTIME)
        assertThat(byId["google/gemini-3.5-transcribe-live"]?.workload).isEqualTo(ModelWorkload.REALTIME)

        assertThrows(IllegalArgumentException::class.java) {
            PublishedModelCatalog.fromJson(catalogJson(
                """{"canonicalModelId":"a","displayName":"A","source":"MODELS_DEV","workload":"INVALID_TYPE"}""",
            ))
        }
    }

    @Test
    fun `解析prompt_caching、web_search、computer_use及release_date与deprecation_date`() {
        val catalog = PublishedModelCatalog.fromJson(catalogJson("""
            {
              "canonicalModelId":"google/gemini-3.8-flash",
              "displayName":"Gemini 3.8 Flash",
              "source":"MODELS_DEV",
              "exactAliases":["gemini-3.8-flash"],
              "workload":"GENERATIVE_TEXT",
              "reasoning":true,
              "tool_call":true,
              "structured_output":true,
              "prompt_caching":true,
              "web_search":true,
              "computer_use":false,
              "contextTokens":1048576,
              "outputTokens":65536,
              "knowledge":"2026-03",
              "release_date":"2026-09-02",
              "last_updated":"2026-11-20",
              "deprecation_date":"2027-09-02",
              "status":"stable"
            }
        """))

        val record = catalog.records.single()
        assertThat(record.capabilities[ModelCapability.PROMPT_CACHING]).isEqualTo(SupportState.SUPPORTED)
        assertThat(record.capabilities[ModelCapability.WEB_ACCESS]).isEqualTo(SupportState.SUPPORTED)
        assertThat(record.capabilities[ModelCapability.COMPUTER_USE]).isEqualTo(SupportState.UNSUPPORTED)
        assertThat(record.releaseDate).isEqualTo("2026-09-02")
        assertThat(record.lastUpdated).isEqualTo("2026-11-20")
        assertThat(record.deprecationDate).isEqualTo("2027-09-02")
        assertThat(record.status).isEqualTo("stable")

        val resolved = ModelMetadataResolver(catalog.records).resolve("gemini-3.8-flash")
        assertThat(resolved.capabilities[ModelCapability.PROMPT_CACHING]).isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.capabilities[ModelCapability.WEB_ACCESS]).isEqualTo(SupportState.SUPPORTED)
        assertThat(resolved.releaseDate).isEqualTo("2026-09-02")
        assertThat(resolved.deprecationDate).isEqualTo("2027-09-02")
        assertThat(resolved.sourceByField["releaseDate"]).isEqualTo(MetadataSource.MODELS_DEV)
    }

    private fun catalogJson(records: String) = """
        {
          "schemaVersion":3,
          "generatedAt":"2026-09-22T00:00:00Z",
          "sources":[],
          "records":[$records]
        }
    """.trimIndent()
}
