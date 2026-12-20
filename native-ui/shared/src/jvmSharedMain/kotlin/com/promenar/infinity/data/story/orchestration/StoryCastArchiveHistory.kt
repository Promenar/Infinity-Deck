package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.catalog.StoryCastArchiveEvent
import com.promenar.infinity.data.story.catalog.StoryCastArchiveEventCodec
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity

internal const val STORY_CAST_ARCHIVE_SCOPE = "CAST_ARCHIVE"

internal fun castArchiveItemKey(participantId: String): String = "archive:$participantId"

internal class StoryCastArchiveHistory(chain: List<MessageEntity>, artifacts: List<StoryArtifactEntity>) {
    private val order = chain.mapIndexed { index, message -> message.id to index }.toMap()
    private val changesBySeat = artifacts.mapNotNull { artifact ->
        if (artifact.kind != StoryArtifactKind.CAST_ARCHIVE_EVENT.name || artifact.visibleToJson != null ||
            artifact.scopeKey != STORY_CAST_ARCHIVE_SCOPE) return@mapNotNull null
        val anchorOrder = order[artifact.anchorMessageId] ?: return@mapNotNull null
        val event = StoryCastArchiveEventCodec.decode(artifact.payloadJson) ?: return@mapNotNull null
        if (artifact.itemKey != castArchiveItemKey(event.participantId)) return@mapNotNull null
        Change(artifact.id, anchorOrder, artifact.createdAt, event)
    }.sortedWith(compareByDescending<Change> { it.order }.thenByDescending { it.createdAt }.thenByDescending { it.artifactId })
        .groupBy { it.event.participantId }

    fun isActiveAt(seat: SessionParticipantEntity, headId: String?): Boolean =
        projectSeat(seat, headId).isActiveOnBranch()

    fun projectSeat(seat: SessionParticipantEntity, headId: String?): SessionParticipantEntity {
        val snap = seat.snapshot()
        val baseline = snap.archiveBaseline?.takeIf { seat.kind == "CHARACTER" && !snap.retired } ?: return seat
        val headOrder = order[headId] ?: -1
        val latest = changesBySeat[seat.id].orEmpty()
            .firstOrNull { it.order <= headOrder && it.event.archiveRevision == snap.archiveRevision }
        val archived = latest?.event?.archived ?: baseline.archived
        val notYetJoined = latest == null && baseline.notYetJoined
        val reason = if (archived) latest?.event?.reason ?: baseline.reason else ""
        val updatedBy = if (archived) latest?.event?.updatedBy ?: baseline.updatedBy else null
        val artifactId = latest?.artifactId ?: baseline.inheritedArtifactId
        val nextPresence = when {
            archived || notYetJoined -> "ABSENT"
            (snap.archived || snap.notYetJoinedOnBranch) && snap.presenceBaseline == null -> baseline.preArchivePresence
            else -> seat.presence
        }
        val projected = snap.copy(
            archived = archived,
            archivedReason = reason,
            archivedUpdatedBy = updatedBy,
            notYetJoinedOnBranch = notYetJoined,
            archiveArtifactId = artifactId,
        )
        if (nextPresence == seat.presence && projected == snap) return seat
        return seat.copy(presence = nextPresence, characterSnapshotJson = storySnapshotJson.encodeToString(projected))
    }

    private data class Change(val artifactId: String, val order: Int, val createdAt: Long, val event: StoryCastArchiveEvent)
}
