package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class StoryCastProposalKind {
    @SerialName("add_from_library") ADD_FROM_LIBRARY,
    @SerialName("create_room_actor") CREATE_ROOM_ACTOR,
    @SerialName("archive_actor") ARCHIVE_ACTOR,
    @SerialName("update_actor_profile") UPDATE_ACTOR_PROFILE,
}

@Serializable
enum class StoryCastProposalStatus {
    @SerialName("pending") PENDING,
    @SerialName("applied") APPLIED,
    @SerialName("dismissed") DISMISSED,
}

@Serializable
enum class StoryProfilePatchMode {
    @SerialName("append") APPEND,
    @SerialName("replace") REPLACE,
}

@Serializable
data class StoryCastProfileFieldChange(
    val field: String,
    val mode: StoryProfilePatchMode = StoryProfilePatchMode.APPEND,
    val content: String,
)

internal val storySoulProfileToolFields = setOf("appearance", "speech_style", "mannerisms", "boundaries")
val STORY_CAST_PROFILE_PATCH_FIELDS = setOf("description", "personality", "scenario", "messageExamples") + storySoulProfileToolFields

@Serializable
data class StoryCastProposalPayload(
    val id: String,
    val kind: StoryCastProposalKind,
    val status: StoryCastProposalStatus = StoryCastProposalStatus.PENDING,
    val reason: String = "",
    val characterCardId: String? = null,
    val targetParticipantId: String? = null,
    val actorName: String = "",
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val messageExamples: String = "",
    val profileChanges: List<StoryCastProfileFieldChange> = emptyList(),
    val appliedParticipantId: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val appearance: String = "",
    val speechStyle: String = "",
    val mannerisms: String = "",
    val boundaries: String = "",
)

internal fun StoryCastProposalPayload.sameChangeTarget(other: StoryCastProposalPayload): Boolean =
    kind == other.kind && when (kind) {
        StoryCastProposalKind.ADD_FROM_LIBRARY -> characterCardId == other.characterCardId
        StoryCastProposalKind.CREATE_ROOM_ACTOR -> actorName.trim().equals(other.actorName.trim(), ignoreCase = true)
        else -> targetParticipantId == other.targetParticipantId
    }

object StoryCastProposalCodec {
    fun encode(payload: StoryCastProposalPayload): String = storySnapshotJson.encodeToString(payload)

    fun decode(json: String): StoryCastProposalPayload? =
        runCatching { storySnapshotJson.decodeFromString<StoryCastProposalPayload>(json) }.getOrNull()
}

@Serializable
data class StoryCastArchiveEvent(
    val participantId: String,
    val actorName: String,
    val archived: Boolean,
    val reason: String = "",
    val updatedBy: String = "USER",
    val archiveRevision: Long = 0L,
)

object StoryCastArchiveEventCodec {
    fun encode(event: StoryCastArchiveEvent): String = storySnapshotJson.encodeToString(event)

    fun decode(json: String): StoryCastArchiveEvent? =
        runCatching { storySnapshotJson.decodeFromString<StoryCastArchiveEvent>(json) }.getOrNull()
}

data class StoryCastProfileDiffItem(
    val field: String,
    val mode: StoryProfilePatchMode,
    val before: String,
    val after: String,
    val addedText: String,
)

fun previewStoryCastProfileChanges(
    seat: SessionParticipantEntity,
    changes: List<StoryCastProfileFieldChange>,
): List<StoryCastProfileDiffItem> = previewStoryCastProfileChanges(seat.profile(), changes)

internal fun previewStoryCastProfileChanges(
    current: StoryParticipantProfile,
    changes: List<StoryCastProfileFieldChange>,
): List<StoryCastProfileDiffItem> {
    val values = mutableMapOf(
        "description" to current.description,
        "personality" to current.personality,
        "scenario" to current.scenario,
        "messageExamples" to current.messageExamples,
        "appearance" to current.appearance,
        "speech_style" to current.speechStyle,
        "mannerisms" to current.mannerisms,
        "boundaries" to current.boundaries,
    )
    return changes.mapNotNull { change ->
        val trimmed = change.content.trim()
        if (trimmed.isEmpty() || change.field !in STORY_CAST_PROFILE_PATCH_FIELDS) return@mapNotNull null
        val before = values.getValue(change.field)
        val after = when (change.mode) {
            StoryProfilePatchMode.APPEND -> when {
                before.isBlank() -> trimmed
                before.contains(trimmed) -> before
                else -> "$before\n$trimmed"
            }
            StoryProfilePatchMode.REPLACE -> trimmed
        }
        if (after == before) return@mapNotNull null
        values[change.field] = after
        StoryCastProfileDiffItem(change.field, change.mode, before, after, trimmed)
    }
}

fun buildStoryCastProfilePatch(
    seat: SessionParticipantEntity,
    changes: List<StoryCastProfileFieldChange>,
): StoryParticipantPatch {
    val updated = previewStoryCastProfileChanges(seat, changes).associate { it.field to it.after }
    return StoryParticipantPatch(
        description = updated["description"],
        personality = updated["personality"],
        scenario = updated["scenario"],
        messageExamples = updated["messageExamples"],
        appearance = updated["appearance"],
        speechStyle = updated["speech_style"],
        mannerisms = updated["mannerisms"],
        boundaries = updated["boundaries"],
    )
}
