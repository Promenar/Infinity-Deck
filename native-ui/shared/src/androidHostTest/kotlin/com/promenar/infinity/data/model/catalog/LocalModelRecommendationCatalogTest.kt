package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.data.local.inference.RecordingModelPackage
import com.promenar.infinity.platform.PlatformAssets
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

internal fun localRecommendationFixture(): File = listOf(
    File("shared/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("native-ui/shared/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
).firstOrNull(File::isFile) ?: error("找不到内置本地推荐模型目录")

class LocalModelRecommendationCatalogTest {
    private val source = localRecommendationFixture().readText()
    private val root = Json.parseToJsonElement(source).jsonObject
    private val records = root.getValue("recommendations").jsonArray
    private val recommendations = LocalModelRecommendation.fromJson(source)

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
        assertEquals(light, selectPreferredRecordingRecommendation(
            listOf(balanced.copy(minEngineBuild = LOCAL_LLAMA_ENGINE_BUILD + 1), light), Long.MAX_VALUE,
        ))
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
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations as MutableList<LocalModelRecommendation>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations.first().fallbackUrls as MutableList<String>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations.first().purposes as MutableList<LocalModelPurpose>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations.first().defaults.capabilities as MutableList<String>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (recommendations.first().mmproj!!.fallbackUrls as MutableList<String>).clear()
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
                val projector = requireNotNull(rec.mmproj)
                assertEquals(expected.toLong(), projector.bytes)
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
        assertEquals(listOf(null, null), parsed.map { it.mmproj })
        val shared = records[8].jsonObject.getValue("mmproj").jsonObject
        val caseVariant = JsonObject(shared + ("filename" to JsonPrimitive(recommendations[8].mmproj!!.filename.lowercase())))
        val last = JsonObject(records[8].jsonObject + ("mmproj" to caseVariant))
        val models = LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(records[5], last))))
        assertEquals(models[0].mmproj, models[1].mmproj)
    }

    @Test fun invalidProjectorsAndFileConflictsAreRejected() {
        val first = records[0].jsonObject
        val spec = first.getValue("mmproj").jsonObject
        val url = spec.getValue("url")
        val invalid = listOf(
            "filename" to JsonPrimitive("../projector.gguf"),
            "filename" to JsonPrimitive("dir\\projector.gguf"),
            "filename" to JsonPrimitive("projector.GGUF"),
            "quantization" to JsonPrimitive(" "),
            "quantization" to JsonPrimitive(16),
            "bytes" to JsonPrimitive(0),
            "bytes" to JsonPrimitive(true),
            "bytes" to JsonPrimitive(1.5),
            "bytes" to JsonPrimitive("100"),
            "bytes" to JsonPrimitive(Long.MAX_VALUE),
            "sha256" to JsonPrimitive("A".repeat(64)),
            "sha256" to JsonPrimitive("a".repeat(63)),
            "url" to JsonPrimitive("http://example.invalid/projector"),
            "url" to JsonPrimitive("https:///projector"),
            "url" to JsonPrimitive("https://bad_host.invalid/projector"),
            "url" to JsonPrimitive("https://example.invalid/%ZZ"),
            "url" to JsonPrimitive("https://user@example.invalid/projector"),
            "url" to JsonPrimitive("https://example.invalid:65536/projector"),
            "fallbackUrls" to JsonArray(listOf(JsonPrimitive("file:///projector"))),
            "fallbackUrls" to JsonArray(listOf(url)),
            "fallbackUrls" to JsonArray(List(2) { JsonPrimitive("https://example.invalid/p") }),
            "fallbackUrls" to JsonPrimitive("https://example.invalid/p"),
        )
        for ((field, value) in invalid) {
            val changed = JsonObject(first + ("mmproj" to JsonObject(spec + (field to value))))
            assertThrows(field, IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(changed))))
            }
        }
        for (invalidSpec in listOf(JsonArray(emptyList()), JsonPrimitive(false), JsonPrimitive("projector.gguf"))) {
            val changed = JsonObject(first + ("mmproj" to invalidSpec))
            assertThrows(IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(changed))))
            }
        }
        val collidingSpec = JsonObject(spec + ("filename" to JsonPrimitive(recommendations.last().filename.lowercase())))
        val changed = JsonObject(first + ("mmproj" to collidingSpec))
        assertThrows(IllegalArgumentException::class.java) {
            LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(changed, records.last()))))
        }
        val shared = records[8].jsonObject.getValue("mmproj").jsonObject
        val sharedVariant = JsonObject(shared + ("filename" to JsonPrimitive(recommendations[8].mmproj!!.filename.lowercase())))
        for ((field, value) in listOf(
            "sha256" to JsonPrimitive("0".repeat(64)),
            "bytes" to JsonPrimitive(recommendations[8].mmproj!!.bytes + 1),
        )) {
            val conflicting = JsonObject(records[8].jsonObject + ("mmproj" to JsonObject(sharedVariant + (field to value))))
            assertThrows(field, IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(published(JsonArray(listOf(records[5], conflicting))))
            }
        }
    }

    @Test fun malformedRecordsAreRejectedBeforePublishingToRuntime() {
        val invalid = listOf(
            "url" to JsonPrimitive("http://example.invalid/model"),
            "fallbackUrls" to JsonArray(listOf(JsonPrimitive("file:///model"))),
            "bytes" to JsonPrimitive(0),
            "bytes" to JsonPrimitive("100"),
            "sha256" to JsonPrimitive("A".repeat(64)),
            "filename" to JsonPrimitive("../model.gguf"),
            "filename" to JsonPrimitive("dir\\model.gguf"),
            "minEngineBuild" to JsonPrimitive(-1),
            "tier" to JsonPrimitive("unknown"),
            "purposes" to JsonArray(listOf(JsonPrimitive("unknown"))),
        )
        for ((key, value) in invalid) {
            val changed = JsonObject(records.first().jsonObject + (key to value))
            assertThrows(key, IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(changed))))
            }
        }
        for (key in listOf("id", "filename")) {
            val duplicate = JsonObject(records[1].jsonObject + (key to records[0].jsonObject.getValue(key)))
            assertThrows(key, IllegalArgumentException::class.java) {
                LocalModelRecommendation.fromJson(standalone(JsonArray(listOf(records[0], duplicate))))
            }
        }
    }

    @Test fun publishedCatalogHotUpdateAndBundledFallbackRestoreTestState() {
        val assets = mockk<PlatformAssets>()
        every { assets.readText("model-catalog/models-dev.normalized.json") } returns
            """[{"canonicalModelId":"fixture/model","displayName":"Fixture"}]"""
        every { assets.readText("model-catalog/local-model-recommendations.json") } returns source
        val before = ModelCatalogRuntime.localRecommendations
        ModelCatalogRuntime.withUninitializedTestRuntime {
            ModelCatalogRuntime.initialize(assets)
            assertEquals(recommendations, ModelCatalogRuntime.localRecommendationsFlow.value)
            val future = JsonObject(records[0].jsonObject + ("minEngineBuild" to JsonPrimitive(LOCAL_LLAMA_ENGINE_BUILD + 1)))
            val updatedUniversalOnly = PublishedModelCatalog.fromJson(published(JsonArray(listOf(future, records[1]))))
            assertEquals(2, updatedUniversalOnly.localRecommendations.size)
            ModelCatalogRuntime.installPublished(updatedUniversalOnly)
            // 不含桌面专属条目的远端目录：Android 仅保留兼容远端条目，同时保留内置桌面专属高阶条目。
            assertEquals(
                listOf(recommendations[1]),
                compatibleLocalRecommendations(ModelCatalogRuntime.localRecommendations, LocalModelPlatform.ANDROID),
            )
            assertEquals(
                listOf(recommendations[1]) + recommendations.filter { LocalModelPlatform.DESKTOP in it.platforms && LocalModelPlatform.ANDROID !in it.platforms },
                ModelCatalogRuntime.localRecommendations,
            )
            assertEquals(ModelCatalogRuntime.localRecommendations, ModelCatalogRuntime.localRecommendationsFlow.value)
            // 含桌面专属条目的远端目录：全量接管双端推荐清单。
            val updatedWithDesktop = PublishedModelCatalog.fromJson(published(JsonArray(listOf(future, records[1], records[4]))))
            ModelCatalogRuntime.installPublished(updatedWithDesktop)
            assertEquals(listOf(recommendations[1], recommendations[4]), ModelCatalogRuntime.localRecommendations)
            ModelCatalogRuntime.installPublished(PublishedModelCatalog.fromJson(published(JsonArray(listOf(future)))))
            assertEquals(recommendations, ModelCatalogRuntime.localRecommendations)
            ModelCatalogRuntime.installPublished(PublishedModelCatalog.fromJson(published(JsonArray(emptyList()))))
            assertEquals(recommendations, ModelCatalogRuntime.localRecommendations)
            val oldCatalog = PublishedModelCatalog.fromJson(published(null))
            assertTrue(oldCatalog.localRecommendations.isEmpty())
            ModelCatalogRuntime.installPublished(oldCatalog)
            assertEquals(recommendations, ModelCatalogRuntime.localRecommendations)
        }
        assertEquals(before, ModelCatalogRuntime.localRecommendations)
    }

    private fun standalone(array: JsonArray): String =
        JsonObject(root + ("recommendations" to array)).toString()

    private fun published(array: JsonArray?): String {
        val optionalField = array?.let { ",\"localRecommendations\":$it" }.orEmpty()
        return """{"schemaVersion":3,"generatedAt":"2026-12-19","sources":[],
            "records":[{"canonicalModelId":"fixture/model","displayName":"Fixture","source":"MODELS_DEV"}]$optionalField}"""
    }
}
