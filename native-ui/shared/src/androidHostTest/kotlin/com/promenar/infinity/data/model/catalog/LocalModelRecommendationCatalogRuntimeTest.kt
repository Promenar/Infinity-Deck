package com.promenar.infinity.data.model.catalog

import com.promenar.infinity.platform.PlatformAssets
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun localRecommendationFixture(): File = listOf(
    File("../core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
    File("native-ui/core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"),
).firstOrNull(File::isFile) ?: error("找不到内置本地推荐模型目录")

class LocalModelRecommendationCatalogRuntimeTest {
    private val source = localRecommendationFixture().readText()
    private val root = Json.parseToJsonElement(source).jsonObject
    private val records = root.getValue("recommendations").jsonArray
    private val recommendations = LocalModelRecommendation.fromJson(source)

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
            assertEquals(
                listOf(recommendations[1]),
                compatibleLocalRecommendations(ModelCatalogRuntime.localRecommendations, LocalModelPlatform.ANDROID),
            )
            assertEquals(
                listOf(recommendations[1]) + recommendations.filter { LocalModelPlatform.DESKTOP in it.platforms && LocalModelPlatform.ANDROID !in it.platforms },
                ModelCatalogRuntime.localRecommendations,
            )
            assertEquals(ModelCatalogRuntime.localRecommendations, ModelCatalogRuntime.localRecommendationsFlow.value)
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

    private fun published(array: JsonArray?): String {
        val optionalField = array?.let { ",\"localRecommendations\":$it" }.orEmpty()
        return """{"schemaVersion":3,"generatedAt":"2026-12-19","sources":[],
            "records":[{"canonicalModelId":"fixture/model","displayName":"Fixture","source":"MODELS_DEV"}]$optionalField}"""
    }
}
