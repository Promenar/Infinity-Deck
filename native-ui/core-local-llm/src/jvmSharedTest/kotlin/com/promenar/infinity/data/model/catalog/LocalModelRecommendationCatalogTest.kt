package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.platform.PlatformAssets
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun localRecommendationFixture(): File = listOf(
    File("core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("native-ui/core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
).firstOrNull(File::isFile) ?: error("找不到内置本地推荐模型目录")

class LocalModelRecommendationCatalogTest {
    private val source = localRecommendationFixture().readText()
    private val root = Json.parseToJsonElement(source).jsonObject
    private val records = root.getValue("recommendations").jsonArray
    private val recommendations = LocalModelRecommendation.fromJson(source)

    @After
    fun tearDown() {
        LocalModelRecommendationLoader.resetForTesting()
    }

    @Test fun bundledRecordsAndHardwareSelection() {
        assertEquals(9, recommendations.size)
        assertEquals(4, compatibleLocalRecommendations(recommendations, LocalModelPlatform.ANDROID).size)
        assertEquals(9, compatibleLocalRecommendations(recommendations, LocalModelPlatform.DESKTOP).size)
        assertEquals(RecordingModelPackage.recommendation, recommendations[0].copy(mmproj = null))
        val balanced = recommendations[0]
        val light = recommendations[1]
        assertEquals(balanced, selectPreferredRecordingRecommendation(recommendations, 7_000_000_000L))
        assertEquals(light, selectPreferredRecordingRecommendation(recommendations, 6_999_999_999L))
        assertEquals("qwen3.5-9b-q4_k_m", selectPreferredRecordingRecommendation(recommendations, 16_000_000_000L, LocalModelPlatform.DESKTOP)?.id)
        assertEquals(balanced, selectPreferredRecordingRecommendation(recommendations, 8_000_000_000L, LocalModelPlatform.DESKTOP))
        assertEquals(light, selectPreferredRecordingRecommendation(recommendations.drop(1), 12_000_000_000L))
        assertEquals(
            light,
            selectPreferredRecordingRecommendation(
                listOf(balanced.copy(minEngineBuild = LOCAL_LLAMA_ENGINE_BUILD + 1), light), Long.MAX_VALUE,
            ),
        )
        assertNull(selectPreferredRecordingRecommendation(recommendations.drop(2), Long.MAX_VALUE))
        assertNull(selectPreferredRecordingRecommendation(emptyList(), 0))
        assertEquals(balanced, findRecommendationByFilename(recommendations, balanced.filename))
        assertNull(findRecommendationByFilename(recommendations, "unknown.gguf"))
        assertEquals(ModelWorkload.EMBEDDING, recommendations[2].defaults.workload)
        assertEquals(ModelWorkload.RERANK, recommendations[3].defaults.workload)
        assertEquals(0, recommendations[2].defaults.outputTokens)
        assertNull(recommendations[2].defaults.recordingBatchCharBudget)

        val desktopOrdered = orderedRecommendationsForPlatform(recommendations, LocalModelPlatform.DESKTOP)
        assertEquals("qwen3.5-9b-q4_k_m", desktopOrdered.first().id)
        assertTrue(desktopOrdered.any { it.id == "qwen4-35b-a3b-rp-uncensored-iq4_xs" && it.badge == LocalModelBadge.UNCENSORED })
        assertTrue(desktopOrdered.any { it.id == "gemma-4-26b-a4b-zh-rp-uncensored-q4_k_m" && it.badge == LocalModelBadge.UNCENSORED })

        // 未来新增的未知 badge 不应阻断热更新目录解析。
        val unknownBadge = JsonObject(records[0].jsonObject + ("badge" to JsonPrimitive("future_tier")))
        val parsedUnknown = LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(unknownBadge))))
        assertNull(parsedUnknown.single().badge)
    }

    @Test fun parsedCollectionsCannotBeMutated() {
        val recommendation = recommendations.first()
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations as MutableList<LocalModelRecommendation>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendation.purposes as MutableList<LocalModelPurpose>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendation.fallbackUrls as MutableList<String>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendation.defaults.capabilities as MutableList<String>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendation.platforms as MutableSet<LocalModelPlatform>).clear()
        }
        val projector = requireNotNull(recommendation.mmproj)
        assertThrows(UnsupportedOperationException::class.java) {
            (projector.fallbackUrls as MutableList<String>).clear()
        }
    }

    @Test fun bundledProjectorsMatchMultimodalModelsAndPackageSizes() {
        val expectedBytes = mapOf(
            "qwen3.5-2b-q4_k_m" to 668227264L,
            "qwen3.5-0.8b-q4_k_m" to 204987232L,
            "qwen3.5-9b-q4_k_m" to 918166080L,
            "gemma-4-26b-a4b-ud-q4_k_m" to 1193058784L,
            "qwen3.6-35b-a3b-ud-q4_k_m" to 899283680L,
            "qwen4-35b-a3b-rp-uncensored-iq4_xs" to 899283648L,
            "gemma-4-26b-a4b-zh-rp-uncensored-q4_k_m" to 1193058784L,
        )
        assertEquals(expectedBytes.keys, recommendations.filter { it.mmproj != null }.map { it.id }.toSet())
        for (rec in recommendations) {
            assertFalse("vision" in rec.defaults.capabilities)
            val expected = expectedBytes[rec.id]
            if (expected == null) {
                assertNull(rec.mmproj)
                assertEquals(rec.bytes, rec.totalPackageBytes)
            } else {
                val projector = requireNotNull(rec.mmproj) { "${rec.id} 应声明 mmproj" }
                assertEquals(expected, projector.bytes)
                assertEquals("F16", projector.quantization)
                assertTrue(projector.filename.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.gguf")))
                assertTrue(projector.sha256.matches(Regex("[0-9a-f]{64}")))
                assertEquals(1, projector.fallbackUrls.size)
                assertEquals(projector.url.replace("huggingface.co", "hf-mirror.com"), projector.fallbackUrls.single())
                assertEquals(rec.bytes + expected, rec.totalPackageBytes)
            }
        }
        assertEquals(recommendations[5].mmproj, recommendations[8].mmproj)
        assertEquals(6, recommendations.mapNotNull { it.mmproj?.filename }.distinct().size)
        assertEquals(recommendations, LocalModelRecommendation.fromJson(published(records)))
    }

    @Test fun optionalProjectorsAndSharedFilenamesAreBackwardCompatible() {
        val omitted = JsonObject(records[0].jsonObject - "mmproj")
        val explicitNull = JsonObject(records[1].jsonObject + ("mmproj" to JsonNull))
        val parsed = LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(omitted, explicitNull))))
        assertTrue(parsed.all { it.mmproj == null && it.totalPackageBytes == it.bytes })

        val shared = records[8].jsonObject.getValue("mmproj").jsonObject
        val caseVariant = JsonObject(shared + ("filename" to JsonPrimitive(recommendations[8].mmproj!!.filename.lowercase())))
        val last = JsonObject(records[8].jsonObject + ("mmproj" to caseVariant))
        val models = LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(records[5], last))))
        assertEquals(models[0].mmproj, models[1].mmproj)
    }

    @Test fun invalidProjectorsAndFileConflictsAreRejected() {
        val base = records[0].jsonObject
        val baseProjector = base.getValue("mmproj").jsonObject
        val badProjectors = listOf(
            baseProjector + ("filename" to JsonPrimitive("../mmproj.gguf")),
            baseProjector + ("filename" to JsonPrimitive("mmproj.bin")),
            baseProjector + ("filename" to base.getValue("filename")),
            baseProjector + ("sha256" to JsonPrimitive("A".repeat(64))),
            baseProjector + ("bytes" to JsonPrimitive(0)),
            baseProjector + ("bytes" to JsonPrimitive(Long.MAX_VALUE)),
            baseProjector + ("url" to JsonPrimitive("http://huggingface.co/model/mmproj.gguf")),
            baseProjector + ("fallbackUrls" to JsonArray(listOf(baseProjector.getValue("url")))),
            baseProjector + ("quantization" to JsonPrimitive("F".repeat(513))),
        )
        for (projector in badProjectors) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(JsonObject(base + ("mmproj" to JsonObject(projector)))))))
            }
        }
        val conflicting = JsonObject(
            records.last().jsonObject + (
                "mmproj" to JsonObject(baseProjector + ("filename" to records[5].jsonObject.getValue("mmproj").jsonObject.getValue("filename")))
                ),
        )
        assertThrows(IllegalArgumentException::class.java) {
            LocalModelRecommendation.fromJson(published(JsonArray(listOf(records[5], conflicting))))
        }
    }

    @Test fun malformedRecordsAreRejectedBeforePublishingToRuntime() {
        val base = records[0].jsonObject
        val mutations = listOf(
            base + ("url" to JsonPrimitive("http://huggingface.co/unsafe.gguf")),
            base + ("fallbackUrls" to JsonArray(listOf(base.getValue("url")))),
            base + ("filename" to JsonPrimitive("../escape.gguf")),
            base + ("sha256" to JsonPrimitive("00")),
            base + ("bytes" to JsonPrimitive(-1)),
            base + ("platforms" to JsonArray(emptyList())),
            base + ("platforms" to JsonArray(listOf(JsonPrimitive("ios")))),
        )
        for (invalid in mutations) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(JsonObject(invalid)))))
            }
        }
        val duplicate = JsonObject(records[1].jsonObject + ("id" to records[0].jsonObject.getValue("id")))
        assertThrows(IllegalArgumentException::class.java) {
            LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(records[0], duplicate))))
        }
    }

    @Test fun standaloneLoaderReadsBundledCatalogWithoutModelsDevAndFiltersRecordingPurpose() {
        // 独立加载器无需 models-dev.normalized.json 即可从模块 classpath 读取完整推荐目录。
        val loadedFromClasspath = LocalModelRecommendationLoader.loadFromClasspath()
        assertEquals(recommendations, loadedFromClasspath)

        // 当 PlatformAssets 只包含本地推荐 JSON 时直接解析；缺失时自动回落到模块内置 classpath 资源。
        val inlineAssets = object : PlatformAssets {
            override fun open(relativePath: String): InputStream {
                if (relativePath == LocalModelRecommendationLoader.ASSET_PATH) {
                    return ByteArrayInputStream(source.encodeToByteArray())
                }
                throw FileNotFoundException("不应访问云端目录资产：$relativePath")
            }
            override fun exists(relativePath: String): Boolean = relativePath == LocalModelRecommendationLoader.ASSET_PATH
            override fun list(relativeDir: String): List<String> = emptyList()
        }
        assertEquals(recommendations, LocalModelRecommendationLoader.load(inlineAssets))

        val emptyAssets = object : PlatformAssets {
            override fun open(relativePath: String): InputStream = throw FileNotFoundException(relativePath)
            override fun exists(relativePath: String): Boolean = false
            override fun list(relativeDir: String): List<String> = emptyList()
        }
        assertEquals(recommendations, LocalModelRecommendationLoader.load(emptyAssets))

        // 按 RECORDING_ORGANIZE 过滤：排除纯聊天、嵌入与重排序模型。
        val androidRecording = LocalModelRecommendationLoader.loadForPurpose(
            purpose = LocalModelPurpose.RECORDING_ORGANIZE,
            platform = LocalModelPlatform.ANDROID,
            assets = inlineAssets,
        )
        assertTrue(androidRecording.isNotEmpty())
        assertTrue(androidRecording.all { LocalModelPurpose.RECORDING_ORGANIZE in it.purposes })
        assertTrue(androidRecording.all { LocalModelPlatform.ANDROID in it.platforms })
        assertTrue(androidRecording.none { it.defaults.workload != ModelWorkload.GENERATIVE_TEXT })

        val desktopRecording = LocalModelRecommendationLoader.loadForPurpose(
            purpose = LocalModelPurpose.RECORDING_ORGANIZE,
            platform = LocalModelPlatform.DESKTOP,
            assets = inlineAssets,
        )
        assertTrue(desktopRecording.all { LocalModelPurpose.RECORDING_ORGANIZE in it.purposes })
        assertNotNull(desktopRecording.firstOrNull { it.id == "qwen3.5-9b-q4_k_m" })
    }

    @Test fun mergeLocalRecommendationsPreservesDesktopFallbacksAndBackfillsMmproj() {
        val small = recommendations.single { it.id == "qwen3.5-0.8b-q4_k_m" }
        val desktop = recommendations.single { it.id == "qwen3.5-9b-q4_k_m" }
        val remoteSmall = small.copy(
            id = small.id.uppercase(),
            filename = small.filename.lowercase(),
            defaults = small.defaults.copy(capabilities = listOf("chat", "toolcalling")),
            mmproj = null,
        )
        val merged = mergeLocalRecommendations(listOf(remoteSmall), recommendations)
        val hydrated = merged.first { it.id == remoteSmall.id }
        assertEquals(small.mmproj, hydrated.mmproj)
        assertTrue("vision" in hydrated.defaults.capabilities)
        assertTrue(merged.any { it.id == desktop.id })

        val futureOnly = listOf(small.copy(minEngineBuild = LOCAL_LLAMA_ENGINE_BUILD + 1))
        assertEquals(recommendations, mergeLocalRecommendations(futureOnly, recommendations))
    }

    private fun standalone(array: JsonArray): String =
        JsonObject(root + ("recommendations" to array)).toString()

    private fun published(array: JsonArray?): String {
        val optionalField = array?.let { ",\"localRecommendations\":$it" }.orEmpty()
        return """{"schemaVersion":3,"generatedAt":"2026-12-19","sources":[],
            "records":[{"canonicalModelId":"fixture/model","displayName":"Fixture","source":"MODELS_DEV"}]$optionalField}"""
    }
}
