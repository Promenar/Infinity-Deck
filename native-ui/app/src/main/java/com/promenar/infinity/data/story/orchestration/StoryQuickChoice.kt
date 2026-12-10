package com.promenar.infinity.data.story.orchestration

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class StoryQuickChoice(val label: String, val intent: String = label)

object StoryQuickChoiceCodec {
    private val json = Json { encodeDefaults = true }

    fun encode(choices: List<StoryQuickChoice>): String = json.encodeToString(choices)

    fun decode(payload: String): List<StoryQuickChoice> = runCatching {
        val items = json.parseToJsonElement(payload) as JsonArray
        items.map { item ->
            if (item is JsonPrimitive && item.isString) StoryQuickChoice(item.content)
            else json.decodeFromJsonElement(StoryQuickChoice.serializer(), item)
        }
    }.getOrDefault(emptyList())
}
