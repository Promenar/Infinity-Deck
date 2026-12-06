package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.interop.ImportDiagnostics
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.storage.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

enum class StoryPerspective { DIRECTOR, PLAYER }
enum class StoryActorKind { CHARACTER, GM }
enum class StoryScheduling { MANUAL, ROUND_ROBIN, NATURAL, GM_LED }

data class StoryParticipantDraft(
    val name: String,
    val kind: StoryActorKind = StoryActorKind.CHARACTER,
    val characterCardId: String? = null,
    val sourceAgentId: String? = null,
    val avatarPath: String? = null,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val messageExamples: String = "",
    val postHistoryInstructions: String = "",
    val prompt: String = "",
    val secretNotes: String = "",
    val modelId: String? = null,
    val samplingJson: String? = null,
    val speechModelId: String? = null,
    val voiceId: String? = null,
    val avatarIcon: String? = null,
    val avatarColor: String? = null,
    val portraitManifest: StoryPortraitManifest? = null,
)

data class StoryRoomDraft(
    val title: String,
    val participants: List<StoryParticipantDraft>,
    val playerPersonaId: String? = null,
    val lorebookIds: List<String> = emptyList(),
    val perspective: StoryPerspective = StoryPerspective.PLAYER,
    val spoilerLocked: Boolean = false,
    val scheduling: StoryScheduling = StoryScheduling.MANUAL,
    val maxAutoReplies: Int = 3,
    val allowBackstageActions: Boolean = false,
    val allowSelfStateWrite: Boolean = false,
    val opening: String? = null,
    val modelId: String? = null,
)

data class StoryParticipantPatch(
    val displayName: String? = null,
    val description: String? = null,
    val personality: String? = null,
    val scenario: String? = null,
    val messageExamples: String? = null,
    val postHistoryInstructions: String? = null,
    val systemPrompt: String? = null,
    val secretNotes: String? = null,
    val modelId: String? = null,
    val updateModelId: Boolean = false,
    val speechModelId: String? = null,
    val updateSpeechModelId: Boolean = false,
    val voiceId: String? = null,
    val updateVoiceId: Boolean = false,
    val present: Boolean? = null,
    val absenceNote: String? = null,
    val absenceUpdatedBy: String = "USER",
    val roomPortraitOverride: StoryPortraitAsset? = null,
    val roomPortraitOverrideLabel: String? = null,
    val updateRoomPortraitOverride: Boolean = false,
)

data class StoryCharacterImport(
    val character: CharacterCardEntity,
    val lorebookId: String?,
    val diagnostics: ImportDiagnostics,
)

data class CatalogLorebook(val id: String, val book: Lorebook, val entries: List<LorebookEntryEntity>)

@Serializable
internal data class StoryActorSnapshot(
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val messageExamples: String = "",
    val postHistoryInstructions: String = "",
    val systemPrompt: String = "",
    val avatarIcon: String? = null,
    val avatarColor: String? = null,
    val retired: Boolean = false,
    val absenceNote: String = "",
    val absenceUpdatedBy: String? = null,
    val presenceRevision: Long = 0,
    val presenceBaseline: StoryPresenceBaseline? = null,
    val presenceNoteArtifactId: String? = null,
    val portraitManifest: StoryPortraitManifest? = null,
    val roomPortraitOverride: StoryPortraitAsset? = null,
    val roomPortraitOverrideLabel: String? = null,
)

@Serializable
internal data class StoryPresenceBaseline(
    val present: Boolean,
    val note: String,
    val updatedBy: String?,
    val inheritedNoteArtifactId: String? = null,
)

@Serializable
internal data class StoryPlayerSnapshot(
    val name: String = "玩家",
    val description: String = "",
    val secretNotes: String = "",
    val portraitDisplayMode: String? = null,
)

internal val storySnapshotJson = Json { ignoreUnknownKeys = true }

internal fun StoryParticipantDraft.snapshot() =
    StoryActorSnapshot(description, personality, scenario, messageExamples, postHistoryInstructions, prompt, avatarIcon, avatarColor,
        portraitManifest = portraitManifest)

internal fun SessionParticipantEntity.snapshot(): StoryActorSnapshot =
    storySnapshotJson.decodeFromString(characterSnapshotJson)

internal fun StoryRoomEntity.playerSnapshot(): StoryPlayerSnapshot =
    storySnapshotJson.decodeFromString(playerSnapshotJson)

internal data class StoryParticipantProfile(
    val description: String,
    val personality: String,
    val scenario: String,
    val messageExamples: String,
    val postHistoryInstructions: String,
    val systemPrompt: String,
    val avatarIcon: String?,
    val avatarColor: String?,
    val retired: Boolean,
    val absenceNote: String,
    val absenceUpdatedBy: String?,
)

internal fun SessionParticipantEntity.profile(): StoryParticipantProfile = snapshot().let {
    StoryParticipantProfile(it.description, it.personality, it.scenario, it.messageExamples,
        it.postHistoryInstructions, it.systemPrompt, it.avatarIcon, it.avatarColor, it.retired,
        it.absenceNote, it.absenceUpdatedBy)
}

internal data class StoryPlayerProfile(val name: String, val description: String, val secretNotes: String)

internal fun StoryRoomEntity.playerProfile(): StoryPlayerProfile = playerSnapshot().let {
    StoryPlayerProfile(it.name, it.description, it.secretNotes)
}

internal fun hasStartedStoryTurns(messages: List<MessageEntity>): Boolean =
    messages.any { it.parentMessageId != null || it.storyAuthorKind in setOf("PLAYER", "CHARACTER", "GM") }

internal fun playerName(room: StoryRoomEntity): String = room.playerSnapshot().name

internal fun AgentEntity.storySampling(): String = buildJsonObject {
    temperature?.let { put("temperature", it) }
    top_p?.let { put("topP", it) }
    max_tokens?.let { put("maxTokens", it) }
    topK?.let { put("topK", it) }
    frequencyPenalty?.let { put("frequencyPenalty", it) }
    presencePenalty?.let { put("presencePenalty", it) }
    repetitionPenalty?.let { put("repetitionPenalty", it) }
    reasoningEffort?.let { put("reasoningEffort", it) }
}.toString()
