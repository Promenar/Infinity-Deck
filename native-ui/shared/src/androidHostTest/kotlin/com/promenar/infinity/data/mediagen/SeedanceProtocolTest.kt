package com.promenar.infinity.data.mediagen

import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.data.mediagen.cloud.miniMaxVideoBody
import com.promenar.infinity.data.model.CloudMediaApi
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class SeedanceProtocolTest {
    @Test fun preservesReferenceOrderAndRoles() {
        val request = MediaGenerationRequest("c", GenerationMode.REFERENCE, "图1与图2", listOf(
            MediaInput("https://example.test/1.png", InputKind.IMAGE, InputRole.REFERENCE),
            MediaInput("https://example.test/2.png", InputKind.IMAGE, InputRole.REFERENCE),
        ), "source")
        val content = seedanceCreateBody("model-id", request).getValue("content").jsonArray
        assertEquals("图1与图2", content[0].jsonObject.getValue("text").jsonPrimitive.content)
        assertEquals("https://example.test/1.png", content[1].jsonObject.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content)
        assertEquals("reference_image", content[2].jsonObject.getValue("role").jsonPrimitive.content)
    }

    @Test fun requestOverridesAudioAndPassesRatio() {
        val request = MediaGenerationRequest("c", GenerationMode.TEXT, "冰原", emptyList(), "source",
            params = mapOf("aspect_ratio" to JsonPrimitive(" 9:16 "), "generate_audio" to JsonPrimitive(false)))
        val body = seedanceCreateBody("model-id", request, generateAudio = true)
        assertEquals(JsonPrimitive("9:16"), body["ratio"])
        assertEquals(JsonPrimitive(false), body["generate_audio"])
        val defaults = seedanceCreateBody("model-id", request.copy(params = emptyMap()), generateAudio = true)
        assertEquals(JsonPrimitive(true), defaults["generate_audio"])
        assertFalse(defaults.containsKey("ratio"))
        val invalid = seedanceCreateBody("model-id", request.copy(params = mapOf(
            "aspect_ratio" to JsonPrimitive(16), "generate_audio" to JsonPrimitive("invalid"))))
        assertFalse(invalid.containsKey("ratio"))
        assertFalse(invalid.containsKey("generate_audio"))
        val blank = seedanceCreateBody("model-id", request.copy(params = mapOf("aspect_ratio" to JsonPrimitive(" "))))
        assertFalse(blank.containsKey("ratio"))
    }

    @Test fun miniMaxV2PassesRatioWithoutGenerateAudio() {
        val request = MediaGenerationRequest("c", GenerationMode.TEXT, "冰原", emptyList(), "source",
            specs = GenerationSpecs(durationSeconds = 5),
            params = mapOf("aspect_ratio" to JsonPrimitive("16:9"), "generate_audio" to JsonPrimitive(true)))
        val body = miniMaxVideoBody("MiniMax-H3", request, CloudMediaApi.MINIMAX_VIDEO_V2)
        assertEquals(JsonPrimitive("16:9"), body["ratio"])
        assertFalse(body.containsKey("generate_audio"))
    }

    @Test fun parsesTerminalResponseAndActualUsage() {
        val result = parseSeedanceStatus(Json.parseToJsonElement("""{"status":"succeeded","content":{"video_url":"https://example.test/a.mp4"},"usage":{"total_tokens":123}}""").jsonObject)
        assertEquals(SeedanceRemoteState.SUCCEEDED, result.state)
        assertEquals("https://example.test/a.mp4", result.outputUrl)
        assertEquals(123L, result.totalTokens)
        assertThrows(IllegalArgumentException::class.java) { parseSeedanceStatus(Json.parseToJsonElement("""{"status":"succeeded"}""").jsonObject) }
    }
}
