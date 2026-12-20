package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.access.allowsDirector
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import kotlinx.serialization.Serializable

@Serializable
enum class StoryCanonSpoilerPolicy { STRICT_CUTOFF, GM_BACKSTAGE_INERTIA }

@Serializable
data class StoryExternalCollectionMount(
    val collectionId: String,
    val cutoffDocId: String? = null,
    val cutoffOrdinal: Int? = null,
    val orderFingerprint: String? = null,
)

@Serializable
data class StoryExternalKnowledgeConfig(
    val enabled: Boolean = false,
    val graphEnabled: Boolean = false,
    val collections: List<StoryExternalCollectionMount> = emptyList(),
    val documentIds: List<String> = emptyList(),
    val folderIds: List<String> = emptyList(),
    val spoilerPolicy: StoryCanonSpoilerPolicy = StoryCanonSpoilerPolicy.STRICT_CUTOFF,
    val gmOnlyDocumentIds: List<String> = emptyList(),
    val gmOnlyFolderIds: List<String> = emptyList(),
) {
    fun totalMountCount(): Int = collections.distinctBy { it.collectionId }.size +
        (documentIds + gmOnlyDocumentIds).toSet().size + (folderIds + gmOnlyFolderIds).toSet().size

    internal fun isEmpty(): Boolean = collections.isEmpty() && documentIds.isEmpty() && folderIds.isEmpty() &&
        gmOnlyDocumentIds.isEmpty() && gmOnlyFolderIds.isEmpty()

    internal fun forViewer(director: Boolean, spoilerLocked: Boolean): StoryExternalKnowledgeConfig =
        if (!director && spoilerLocked) StoryExternalKnowledgeConfig(enabled, graphEnabled)
        else if (!director) copy(spoilerPolicy = StoryCanonSpoilerPolicy.STRICT_CUTOFF,
            gmOnlyDocumentIds = emptyList(), gmOnlyFolderIds = emptyList())
        else this
}

internal fun StoryRoomEntity.canChangeExternalKnowledge(isDirectorView: Boolean): Boolean =
    !spoilerLocked || (isDirectorView && perspectiveMode == StoryPerspective.DIRECTOR.name && allowsDirector())
