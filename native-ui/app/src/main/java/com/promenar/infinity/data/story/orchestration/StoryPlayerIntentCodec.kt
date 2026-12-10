package com.promenar.infinity.data.story.orchestration

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
internal data class StoryPlayerIntent(val intent: String, val choiceLabel: String? = null)

internal object StoryPlayerIntentCodec {
    private val marker = JsonPrimitive("theater.player_intent.v1")

    fun encode(intent: String, choiceLabel: String? = null): String {
        val fields = Json.encodeToJsonElement(StoryPlayerIntent.serializer(), StoryPlayerIntent(intent, choiceLabel)) as JsonObject
        return JsonObject(mapOf("type" to marker) + fields).toString()
    }

    fun decode(value: String?): StoryPlayerIntent? {
        if (value == null || !value.trimStart().startsWith("{")) return null
        return runCatching {
            val fields = Json.parseToJsonElement(value) as JsonObject
            if (fields["type"] != marker) return null
            Json.decodeFromJsonElement(StoryPlayerIntent.serializer(), JsonObject(fields - "type"))
                .takeIf { it.intent.isNotBlank() }
        }.getOrNull()
    }
}

internal fun List<String>?.allowsPlayerIntentExpansion(): Boolean =
    this == null || "GM" !in this || any { it != "GM" && it != "PLAYER" }

internal fun isPureContinuationIntent(content: String): Boolean =
    content.trim().trimEnd('。', '！', '？', '!', '?', '.', '…', '~').trimEnd().lowercase() in continuationIntents

private val continuationIntents = setOf("继续", "继续剧情", "接着说", "往下推", "继续推进", "跳过", "过", "continue", "next")
