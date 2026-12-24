package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.storage.CharacterCardEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class StoryCharacterSoulProfile(
    val appearance: String = "",
    val speechStyle: String = "",
    val mannerisms: String = "",
    val boundaries: String = "",
) {
    fun isEmpty(): Boolean = appearance.isBlank() && speechStyle.isBlank() && mannerisms.isBlank() && boundaries.isBlank()

    fun normalized() = StoryCharacterSoulProfile(appearance.trim(), speechStyle.trim(), mannerisms.trim(), boundaries.trim())
}

fun CharacterCardEntity.soulProfile(): StoryCharacterSoulProfile =
    StoryCharacterSoulCodec.read(StoryCharacterSoulCodec.parse(rawExtensionsJson))

fun CharacterCardEntity.withSoulProfile(profile: StoryCharacterSoulProfile): CharacterCardEntity {
    val original = StoryCharacterSoulCodec.parse(rawExtensionsJson)
    val updated = StoryCharacterSoulCodec.write(original, profile.normalized())
    return if (updated == original) this else copy(rawExtensionsJson = updated.toString())
}

internal object StoryCharacterSoulCodec {
    private const val APP = "infinity_deck"
    private const val SOUL = "soul"

    fun parse(json: String): JsonObject = runCatching { storySnapshotJson.parseToJsonElement(json) as? JsonObject }
        .getOrNull() ?: JsonObject(emptyMap())

    fun read(extensions: JsonObject): StoryCharacterSoulProfile {
        val soul = (extensions[APP] as? JsonObject)?.get(SOUL) as? JsonObject
        fun field(key: String) = (soul?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        return StoryCharacterSoulProfile(field("appearance"), field("speechStyle"), field("mannerisms"), field("boundaries"))
    }

    fun write(extensions: JsonObject, profile: StoryCharacterSoulProfile): JsonObject {
        val app = extensions[APP] as? JsonObject
        val soul = app?.get(SOUL) as? JsonObject
        if (profile.isEmpty() && soul == null) return extensions

        val fields = linkedMapOf(
            "appearance" to profile.appearance, "speechStyle" to profile.speechStyle,
            "mannerisms" to profile.mannerisms, "boundaries" to profile.boundaries,
        )
        val nextSoul = buildJsonObject {
            (soul.orEmpty() - fields.keys).forEach { (key, value) -> put(key, value) }
            fields.filterValues(String::isNotEmpty).forEach { (key, value) -> put(key, value) }
        }
        val nextApp = buildJsonObject {
            (app.orEmpty() - SOUL).forEach { (key, value) -> put(key, value) }
            if (nextSoul.isNotEmpty()) put(SOUL, nextSoul)
        }
        return buildJsonObject {
            (extensions - APP).forEach { (key, value) -> put(key, value) }
            if (nextApp.isNotEmpty()) put(APP, nextApp)
        }
    }
}

internal fun StoryParticipantPatch.applySoulPatch(previous: StoryCharacterSoulProfile) = StoryCharacterSoulProfile(
    appearance?.trim() ?: previous.appearance, speechStyle?.trim() ?: previous.speechStyle,
    mannerisms?.trim() ?: previous.mannerisms, boundaries?.trim() ?: previous.boundaries,
)
