package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

internal fun normalizeSettlementArguments(name: String, args: JsonObject): JsonObject = when (name) {
    "state_define" -> args.withoutNulls("target", "title", "fields")
        .cleanItems("fields", "key", "label", "type", "value")
    "state_update" -> args.withoutNulls("target", "operations")
        .cleanItems("operations", "key", "op", "value")
    "state_remove" -> args.withoutNulls("target", "key")
    "set_actor_presence" -> args.withoutNulls("participant_id", "presence")
    "propose_player_choices" -> args.withoutNulls("choices").cleanItems("choices", "label", "intent")
    else -> args
}

private fun JsonObject.withoutNulls(vararg keep: String): JsonObject =
    JsonObject(filter { (key, value) -> value != JsonNull || key in keep })

private fun JsonObject.cleanItems(key: String, vararg keep: String): JsonObject {
    val items = get(key) as? JsonArray ?: return this
    return JsonObject(this + (key to JsonArray(items.map { (it as? JsonObject)?.withoutNulls(*keep) ?: it })))
}

internal class StoryCharacterNameMatch(cast: List<SessionParticipantEntity>, name: String) {
    private val trimmed = name.trim()
    private val seats = cast.activeCharacterSeats().filter {
        it.storyDisplayName.trim() == trimmed || it.displayName.trim() == trimmed
    }
    val seat get() = seats.singleOrNull()
    val ambiguous get() = seats.size > 1
}
