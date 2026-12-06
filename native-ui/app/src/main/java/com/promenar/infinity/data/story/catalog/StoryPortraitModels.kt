package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

enum class StoryMood(val key: String) {
    NEUTRAL("neutral"), HAPPY("happy"), SAD("sad"), ANGRY("angry"),
    SURPRISED("surprised"), NERVOUS("nervous"), SERIOUS("serious");

    companion object {
        fun fromKey(raw: String?): StoryMood? = entries.firstOrNull { it.key == raw }
    }
}

enum class StoryPortraitMediaKind { STATIC_IMAGE, ANIMATED_IMAGE, LOOP_VIDEO }

enum class StoryPortraitDisplayMode(val key: String) {
    AMBIENT("ambient"), CARD_BACKDROP("card_backdrop"), INLINE_CARD("inline_card"), OFF("off");

    companion object {
        fun fromKey(raw: String?): StoryPortraitDisplayMode = entries.firstOrNull { it.key == raw } ?: AMBIENT
    }
}

@Serializable
data class StoryPortraitAsset(
    val path: String,
    val mediaKind: StoryPortraitMediaKind = StoryPortraitMediaKind.STATIC_IMAGE,
    val hasAlpha: Boolean = false,
    val posterPath: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
) {
    internal fun paths(): List<String> = listOfNotNull(path, posterPath).filter(String::isNotBlank)
}

@Serializable
data class StoryPortraitManifest(
    val default: StoryPortraitAsset? = null,
    val expressions: Map<String, StoryPortraitAsset> = emptyMap(),
) {
    fun configuredExpressionMoods(): Set<String> = expressions.keys.filterTo(linkedSetOf()) {
        it != StoryMood.NEUTRAL.key && StoryMood.fromKey(it) != null
    }

    fun hasExpressionPack(): Boolean = configuredExpressionMoods().isNotEmpty()

    fun resolveForMood(mood: String?, override: StoryPortraitAsset? = null): StoryPortraitAsset? =
        StoryMood.fromKey(mood)?.takeUnless { it == StoryMood.NEUTRAL }?.let { expressions[it.key] }
            ?: override ?: expressions[StoryMood.NEUTRAL.key] ?: default

    fun allPaths(): Set<String> =
        (listOfNotNull(default) + expressions.values).flatMapTo(linkedSetOf()) { it.paths() }
}

internal const val STORY_PORTRAIT_EXTENSION = "infinity_portrait"

private fun CharacterCardEntity.extensionObject(): JsonObject =
    if (rawExtensionsJson.isBlank()) JsonObject(emptyMap())
    else requireNotNull(storySnapshotJson.parseToJsonElement(rawExtensionsJson) as? JsonObject) { "角色扩展须为 JSON 对象" }

internal fun CharacterCardEntity.readPortraitManifest(): StoryPortraitManifest {
    val stored = extensionObject()[STORY_PORTRAIT_EXTENSION]
    return if (stored == null || stored == JsonNull) StoryPortraitManifest()
    else storySnapshotJson.decodeFromString<StoryPortraitManifest>(stored.toString())
}

fun CharacterCardEntity.portraitManifest(): StoryPortraitManifest =
    runCatching { readPortraitManifest() }.getOrDefault(StoryPortraitManifest())

fun CharacterCardEntity.withPortraitManifest(manifest: StoryPortraitManifest): CharacterCardEntity =
    copy(rawExtensionsJson = JsonObject(extensionObject() + (
        STORY_PORTRAIT_EXTENSION to storySnapshotJson.parseToJsonElement(storySnapshotJson.encodeToString(manifest))
    )).toString())

fun SessionParticipantEntity.effectivePortraitManifest(): StoryPortraitManifest =
    snapshot().portraitManifest ?: StoryPortraitManifest()

fun SessionParticipantEntity.roomPortraitOverride(): StoryPortraitAsset? = snapshot().roomPortraitOverride

fun SessionParticipantEntity.roomPortraitOverrideLabel(): String? = snapshot().roomPortraitOverrideLabel

fun SessionParticipantEntity.resolvePortrait(mood: String? = null): StoryPortraitAsset? = snapshot().let {
    (it.portraitManifest ?: StoryPortraitManifest()).resolveForMood(mood, it.roomPortraitOverride)
}

internal fun SessionParticipantEntity.portraitPaths(): Set<String> = snapshot().let {
    it.portraitManifest?.allPaths().orEmpty() + it.roomPortraitOverride?.paths().orEmpty()
}

fun StoryRoomEntity.portraitDisplayModeOverride(): StoryPortraitDisplayMode? =
    playerSnapshot().portraitDisplayMode?.let(StoryPortraitDisplayMode::fromKey)
