package com.promenar.infinity.data.story.access

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import java.util.Collections
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

sealed interface StoryReader {
    data object Director : StoryReader
    data object Player : StoryReader
    data object Gm : StoryReader
    data class Character(val participantId: String) : StoryReader
}

internal val StoryReader.key: String
    get() = when (this) {
        StoryReader.Director -> "DIRECTOR"
        StoryReader.Player -> "PLAYER"
        StoryReader.Gm -> "GM"
        is StoryReader.Character -> participantId
    }

/** 在同一 Room 读事务内取得的分支、席位与出站授权快照。 */
class StoryScope internal constructor(
    internal val room: StoryRoomEntity,
    chain: List<MessageEntity>,
    participants: List<SessionParticipantEntity>,
    val viewer: StoryReader,
    val speaker: StoryReader,
    outputAudience: List<String>?,
    val access: StoryAccessPolicy.AudiencePolicy,
    storedParticipants: Map<String, SessionParticipantEntity>? = null,
    internal val presenceByMessage: Map<String, Set<String>> = emptyMap(),
    internal val excludedStageMessageIds: Set<String> = emptySet(),
) {
    val sessionId: String get() = room.sessionId
    val activeHeadMessageId: String? get() = activeChain.lastOrNull()?.id
    val headRevision: Long get() = room.headRevision
    val policyRevision: Long get() = room.policyRevision
    internal val activeChain: List<MessageEntity> = Collections.unmodifiableList(chain.toList())
    val activeAncestorIds: Set<String> = Collections.unmodifiableSet(chain.mapTo(linkedSetOf()) { it.id })
    val outputAudience: List<String>? = outputAudience?.let { Collections.unmodifiableList(it.toList()) }
    internal val participants = participants.associateBy { it.id }
    internal val storedParticipants = storedParticipants ?: this.participants
    internal val messagesById = chain.associateBy { it.id }
    internal val chainOrder = chain.mapIndexed { index, message -> message.id to index }.toMap()
    internal val gmSeat = participants.singleOrNull { it.kind == "GM" && it.presence == "PRESENT" }
    internal val audienceKey: String get() = outputAudience?.joinToString(",") ?: "PUBLIC"

    fun allows(visibleToJson: String?): Boolean = access.isAllowedForStage(visibleToJson, speaker, outputAudience)
    internal fun knows(message: MessageEntity, reader: StoryReader = speaker): Boolean {
        if (message.id in excludedStageMessageIds) return false
        val character = reader as? StoryReader.Character ?: return true
        val present = presenceByMessage[message.id] ?: return true
        return character.participantId in present || (message.visibleToJson != null &&
            access.isVisibleToReader(message.visibleToJson, character))
    }

    fun stageMessageIds(): List<String> = stageMessages().map { it.id }

    internal fun stageMessages(): List<MessageEntity> = activeChain.filter {
        it.content.isNotBlank() && allows(it.visibleToJson) && knows(it)
    }
}

internal fun StoryRoomEntity.allowsDirector(): Boolean = !spoilerLocked || unlockedAt != null || concludedAt != null

/** 在场见证沿用原始席位，并仅在相应规划锚点生效的分支合并入场见证。 */
@Serializable
internal data class StoryPresenceWitnesses(
    val present: Set<String>,
    val planning: Map<String, Set<String>> = emptyMap(),
) {
    fun forBranch(ancestors: Set<String>): Set<String> =
        present + planning.filterKeys(ancestors::contains).values.flatten()

    companion object {
        fun decode(payload: String): StoryPresenceWitnesses {
            val json = Json.parseToJsonElement(payload)
            return if (json is JsonArray) StoryPresenceWitnesses(Json.decodeFromJsonElement(json))
            else Json.decodeFromJsonElement(json)
        }
    }
}
