package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StorySceneAssetEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class StorySceneBackdropMode { FULLSCREEN, TOP_AMBIENT, OFF }

@Serializable
enum class StorySceneScrimLevel { IMMERSIVE, BALANCED, READABLE }

@Serializable
enum class StoryOpaquePortraitScenePolicy { SCENE_FIRST, PORTRAIT_FIRST }

@Serializable
data class StorySceneChangeEvent(
    val sceneBindingId: String?,
    val viewId: String? = null,
    val reason: String = "",
    val updatedBy: String? = null,
)

object StorySceneChangeEventCodec {
    fun encode(event: StorySceneChangeEvent): String = storySnapshotJson.encodeToString(event)

    fun decode(json: String): StorySceneChangeEvent? =
        runCatching { storySnapshotJson.decodeFromString<StorySceneChangeEvent>(json) }.getOrNull()
            ?.takeIf { (it.sceneBindingId == null || it.sceneBindingId.isNotBlank()) &&
                (it.viewId == null || (it.viewId.isNotBlank() && it.sceneBindingId != null)) }
}

internal const val STORY_DEFAULT_SCENE_VIEW = "default"

@Serializable
data class StorySceneViewSlot(val id: String, val label: String, val asset: StoryPortraitAsset)

@Serializable
data class StorySceneManifest(
    val default: StoryPortraitAsset? = null,
    val views: List<StorySceneViewSlot> = emptyList(),
) {
    fun primaryImagePath(): String? = default?.path ?: views.firstOrNull()?.asset?.path

    fun resolveImagePath(viewId: String? = null): String? =
        viewId?.takeUnless { it == STORY_DEFAULT_SCENE_VIEW }
            ?.let { id -> views.firstOrNull { it.id == id }?.asset?.path } ?: primaryImagePath()

    internal fun supportsView(viewId: String): Boolean =
        viewId == STORY_DEFAULT_SCENE_VIEW || views.any { it.id == viewId }
    fun allAssets(): List<StoryPortraitAsset> = listOfNotNull(default) + views.map { it.asset }
    fun allPaths(): Set<String> = allAssets().flatMapTo(linkedSetOf()) { it.paths() }
}

fun encodeStorySceneManifest(manifest: StorySceneManifest): String = storySnapshotJson.encodeToString(manifest)

fun decodeStorySceneManifest(json: String): StorySceneManifest =
    runCatching { storySnapshotJson.decodeFromString<StorySceneManifest>(json) }.getOrDefault(StorySceneManifest())

fun StorySceneAssetEntity.manifest(): StorySceneManifest = decodeStorySceneManifest(manifestJson)
fun SessionSceneAssetEntity.manifest(): StorySceneManifest = decodeStorySceneManifest(manifestJson)

data class StorySceneAssetDraft(
    val name: String,
    val description: String = "",
    val atmosphere: String = "",
    val tags: List<String> = emptyList(),
    val linkedLorebookId: String? = null,
    val manifest: StorySceneManifest = StorySceneManifest(),
)

data class StorySceneAssetPatch(
    val name: String? = null,
    val description: String? = null,
    val atmosphere: String? = null,
    val tags: List<String>? = null,
    val linkedLorebookId: String? = null,
    val updateLinkedLorebookId: Boolean = false,
    val manifest: StorySceneManifest? = null,
)

data class StoryRoomScenePatch(
    val name: String? = null,
    val description: String? = null,
    val atmosphere: String? = null,
    val manifest: StorySceneManifest? = null,
    val writeBackToLibrary: Boolean = false,
)

@Serializable
enum class StoryStudioTriggerMode {
    @SerialName("manual_only") MANUAL_ONLY,
    @SerialName("host_suggest") HOST_SUGGEST,
}

@Serializable
data class StoryRoomStudioConfig(
    val triggerMode: StoryStudioTriggerMode = StoryStudioTriggerMode.MANUAL_ONLY,
    val styleAnchor: String = "",
    val defaultAspectRatio: String = "16:9",
    val defaultVideoDurationSeconds: Int = 5,
) {
    fun normalized() = copy(
        styleAnchor = styleAnchor.trim().take(500),
        defaultAspectRatio = defaultAspectRatio.trim().takeIf { it in SUPPORTED_ASPECT_RATIOS } ?: "16:9",
        defaultVideoDurationSeconds = defaultVideoDurationSeconds.coerceIn(3, 15),
    )

    companion object {
        val SUPPORTED_ASPECT_RATIOS = setOf("16:9", "3:2", "4:3", "1:1", "3:4", "9:16", "21:9")
    }
}
