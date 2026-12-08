package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.catalog.StoryActorSnapshot
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@OptIn(ExperimentalSerializationApi::class)
@JsonIgnoreUnknownKeys
@Serializable
data class StoryPresenceEvent(
    val participantId: String,
    val actorName: String,
    val present: Boolean,
    val note: String = "",
    val operatorName: String = "",
    val updatedBy: String = "GM",
)

internal fun StoryPresenceEvent.encodeForBranch(presenceRevision: Long): String = JsonObject(
    storySnapshotJson.encodeToJsonElement(StoryPresenceEvent.serializer(), this).jsonObject +
        ("presenceRevision" to JsonPrimitive(presenceRevision)),
).toString()

internal fun StoryArtifactEntity.decodePresenceEvent(): StoryPresenceEvent? =
    runCatching { storySnapshotJson.decodeFromString<StoryPresenceEvent>(payloadJson) }.getOrNull()

private fun StoryArtifactEntity.decodeBranchPresenceEvent(): Pair<StoryPresenceEvent, Long>? = runCatching {
    val payload = storySnapshotJson.parseToJsonElement(payloadJson).jsonObject
    val revision = payload["presenceRevision"]?.jsonPrimitive?.longOrNull ?: 0L
    storySnapshotJson.decodeFromString<StoryPresenceEvent>(payloadJson) to revision
}.getOrNull()

internal const val STORY_SETTLEMENT_PRESENCE = "GM_SETTLEMENT"

internal fun StoryArtifactEntity.isPublicHostPresence(anchor: MessageEntity?): Boolean =
    anchor != null && anchor.visibleToJson == null && visibleToJson == null && when (anchor.storyAuthorKind) {
        "GM" -> scopeKey == "PUBLIC"
        "NARRATOR" -> anchor.role == "assistant" && anchor.storyParticipantId == null && scopeKey == STORY_SETTLEMENT_PRESENCE
        else -> false
    }

internal class StoryPresenceHistory(chain: List<MessageEntity>, artifacts: List<StoryArtifactEntity>) {
    private val order = chain.mapIndexed { index, message -> message.id to index }.toMap()
    private val messages = chain.associateBy { it.id }
    private val changesBySeat = artifacts.mapNotNull { artifact ->
        if (!artifact.isPublicHostPresence(messages[artifact.anchorMessageId])) return@mapNotNull null
        val (event, revision) = artifact.decodeBranchPresenceEvent() ?: return@mapNotNull null
        if (artifact.itemKey != "presence:${event.participantId}") return@mapNotNull null
        Change(artifact.id, order.getValue(artifact.anchorMessageId), event, revision)
    }.sortedByDescending { it.order }.groupBy { it.event.participantId }

    fun isAvailableAt(seat: SessionParticipantEntity, headId: String?): Boolean {
        val snapshot = seat.snapshot()
        return !snapshot.retired && (project(seat, snapshot, headId)?.present ?: (seat.presence == "PRESENT"))
    }

    fun projectSeat(seat: SessionParticipantEntity, headId: String?): SessionParticipantEntity {
        val snap = seat.snapshot()
        val state = project(seat, snap, headId) ?: return seat
        val presence = if (state.present) "PRESENT" else "ABSENT"
        val projected = snap.copy(
            absenceNote = state.note,
            absenceUpdatedBy = state.updatedBy,
            presenceNoteArtifactId = state.noteArtifactId,
        )
        if (seat.presence == presence && projected == snap) return seat
        return seat.copy(presence = presence, characterSnapshotJson = storySnapshotJson.encodeToString(projected))
    }

    private fun project(seat: SessionParticipantEntity, snap: StoryActorSnapshot, headId: String?): Presence? {
        val baseline = snap.presenceBaseline?.takeIf { seat.kind == "CHARACTER" && !snap.retired } ?: return null
        val headOrder = order[headId] ?: -1
        val changes = changesBySeat[seat.id].orEmpty()
        val latest = changes.firstOrNull { it.order <= headOrder && it.revision == snap.presenceRevision }
        val inherited = baseline.inheritedNoteArtifactId?.let { id ->
            changes.firstOrNull { it.artifactId == id && it.order <= headOrder && !it.event.present }
        }
        val present = latest?.event?.present ?: baseline.present
        val noteChange = (latest ?: inherited).takeUnless { present }
        return Presence(
            present = present,
            note = if (present) "" else noteChange?.event?.note ?: baseline.note,
            updatedBy = if (present) null else if (latest != null) "GM" else baseline.updatedBy,
            noteArtifactId = noteChange?.artifactId,
        )
    }

    private data class Change(val artifactId: String, val order: Int, val event: StoryPresenceEvent, val revision: Long)
    private data class Presence(val present: Boolean, val note: String, val updatedBy: String?, val noteArtifactId: String?)
}
