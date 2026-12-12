package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoard
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

const val STORY_PLAYER_CARD_ID = "PLAYER"
const val STORY_PLAYER_OWNER_ID = "PLAYER"

@Serializable
enum class StoryStateFieldVisibility { PUBLIC, PLAYER_PRIVATE, ACTOR_PLAYER, ACTOR_SECRET, GM_ONLY }

@Serializable
enum class StoryStateCommitType { HOST_SETTLEMENT, MANUAL_MIGRATION, PUBLIC_TURN, PRIVATE_TURN }

@Serializable
data class StoryStateFieldChange(val cardId: String?, val key: String)

@Serializable
data class StoryStateCommitMeta(
    val type: StoryStateCommitType,
    val fields: List<StoryStateFieldChange>,
    val priorFieldNarrowing: List<StoryFieldNarrowingRecord> = emptyList(),
    val fieldMoves: List<StoryStateFieldMove> = emptyList(),
    val partitionOrders: Map<String, List<String>> = emptyMap(),
)

@Serializable
data class StoryStateFieldMove(
    val sourceTarget: StoryStateTarget,
    val destTarget: StoryStateTarget,
    val fieldId: String,
    val key: String,
    val sourceAcl: StoryFieldAcl,
)

@Serializable
data class StoryFieldNarrowingRecord(
    val sourceTarget: StoryStateTarget,
    val fieldId: String,
    val key: String,
    val destTarget: StoryStateTarget,
    val acl: StoryFieldAcl,
    val sourceAcl: StoryFieldAcl = StoryFieldAcl(),
)

fun storyPlayerStateCard(board: StateBoard = StateBoard("主角状态", emptyList())) = StoryActorStateCard(
    STORY_PLAYER_CARD_ID, STORY_PLAYER_OWNER_ID, StoryVisibility.SECRET, listOf("PLAYER", "GM"), board,
)

internal fun StoryActorStateCard.isPlayerCard() = id == STORY_PLAYER_CARD_ID || ownerId == STORY_PLAYER_OWNER_ID

internal fun StoryActorStateCard.hasPlayerCardLock() =
    id == STORY_PLAYER_CARD_ID && ownerId == STORY_PLAYER_OWNER_ID &&
        visibility == StoryVisibility.SECRET && visibleTo == listOf("PLAYER", "GM")

@Serializable
enum class StoryVisibility { PUBLIC, SECRET }

@Serializable
data class StoryFieldAcl(
    val visibility: StoryVisibility = StoryVisibility.PUBLIC,
    val visibleTo: List<String>? = null,
)

@Serializable
data class StoryBoardPartition(
    val board: StateBoard,
    val fieldAcl: Map<String, StoryFieldAcl> = emptyMap(),
    val fieldIds: Map<String, String> = emptyMap(),
    /** 仅记录物理键与显示键不同的字段。 */
    val fieldKeys: Map<String, String> = emptyMap(),
)

@Serializable
data class StoryActorStateCard(
    val id: String,
    val ownerId: String,
    val visibility: StoryVisibility = StoryVisibility.PUBLIC,
    val visibleTo: List<String>? = null,
    val board: StateBoard,
    val fieldAcl: Map<String, StoryFieldAcl> = emptyMap(),
    val fieldIds: Map<String, String> = emptyMap(),
    val fieldKeys: Map<String, String> = emptyMap(),
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class StoryStateBoardEnvelope(
    @EncodeDefault val version: Int = VERSION,
    val shared: StoryBoardPartition = StoryBoardPartition(StateBoard("公共状态", emptyList())),
    val cards: List<StoryActorStateCard> = emptyList(),
    val revision: Long = 0,
    val commitMeta: StoryStateCommitMeta? = null,
    val fieldNarrowing: List<StoryFieldNarrowingRecord> = emptyList(),
    val rules: List<StoryStateRule> = emptyList(),
) {
    companion object {
        const val VERSION = 2
    }
}

sealed interface StoryStateViewer {
    data object DIRECTOR : StoryStateViewer
    data object PLAYER : StoryStateViewer
    data object GM : StoryStateViewer
    data class CHARACTER(val participantId: String) : StoryStateViewer
}

@ConsistentCopyVisibility
data class StoryProjectedField internal constructor(
    val id: String,
    val key: String,
    val label: String,
    val type: String,
    val value: JsonElement,
    val unit: String?,
    val acl: StoryFieldAcl,
    val manuallyEdited: Boolean,
)

@ConsistentCopyVisibility
data class StoryProjectedPartition internal constructor(
    val title: String,
    val fields: List<StoryProjectedField>,
    val hiddenFieldCount: Int = 0,
)

@ConsistentCopyVisibility
data class StoryProjectedCard internal constructor(
    val id: String,
    val ownerId: String,
    val visibility: StoryVisibility,
    val visibleTo: List<String>?,
    val partition: StoryProjectedPartition,
)

@ConsistentCopyVisibility
data class StoryProjectedStateBoard internal constructor(
    val shared: StoryProjectedPartition,
    val cards: List<StoryProjectedCard>,
    val rules: List<StoryStateRule> = emptyList(),
)

internal val PublicStoryField = StoryFieldAcl()

internal fun StoryActorStateCard.toPartition() = StoryBoardPartition(board, fieldAcl, fieldIds, fieldKeys)

internal fun StoryActorStateCard.cardAcl() = normalizeStoryFieldAcl(StoryFieldAcl(visibility, visibleTo), null)

internal fun StoryActorStateCard.withPartition(partition: StoryBoardPartition) =
    copy(board = partition.board, fieldAcl = partition.fieldAcl, fieldIds = partition.fieldIds, fieldKeys = partition.fieldKeys)

internal fun StoryBoardPartition.acl(key: String): StoryFieldAcl = normalizeStoryFieldAcl(fieldAcl[key], fieldIds[key])

internal fun normalizeStoryFieldAcl(stored: StoryFieldAcl?, stableId: String?): StoryFieldAcl {
    if (stored != null) {
        return if (stored.visibility == StoryVisibility.PUBLIC && stored.visibleTo != null)
            StoryFieldAcl(StoryVisibility.SECRET, stored.visibleTo) else stored
    }
    return if (stableId?.startsWith("secret-") == true) StoryFieldAcl(StoryVisibility.SECRET) else PublicStoryField
}

internal fun StoryStateTarget.defaultFieldVisibility(): StoryStateFieldVisibility = when (this) {
    StoryStateTarget.Shared -> StoryStateFieldVisibility.PUBLIC
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> StoryStateFieldVisibility.PLAYER_PRIVATE
    else -> StoryStateFieldVisibility.ACTOR_PLAYER
}

internal fun StoryStateTarget.visibilityOptions(): String = when (this) {
    StoryStateTarget.Shared -> "shared 仅支持 PUBLIC"
    StoryStateTarget.Card(STORY_PLAYER_CARD_ID) -> "PLAYER 仅支持 PLAYER_PRIVATE 或 GM_ONLY"
    else -> "角色卡仅支持 ACTOR_PLAYER、ACTOR_SECRET、PUBLIC 或 GM_ONLY"
}

internal fun StoryStateTarget.fieldAcl(visibility: StoryStateFieldVisibility): StoryFieldAcl? = when (this) {
    StoryStateTarget.Shared -> PublicStoryField.takeIf { visibility == StoryStateFieldVisibility.PUBLIC }
    is StoryStateTarget.Card -> when {
        visibility == StoryStateFieldVisibility.GM_ONLY -> StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))
        participantId == STORY_PLAYER_OWNER_ID -> StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER", "GM"))
            .takeIf { visibility == StoryStateFieldVisibility.PLAYER_PRIVATE }
        visibility == StoryStateFieldVisibility.ACTOR_PLAYER ->
            StoryFieldAcl(StoryVisibility.SECRET, listOf(participantId, "PLAYER", "GM"))
        visibility == StoryStateFieldVisibility.ACTOR_SECRET -> StoryFieldAcl(StoryVisibility.SECRET, listOf(participantId, "GM"))
        visibility == StoryStateFieldVisibility.PUBLIC -> PublicStoryField
        else -> null
    }
}

internal fun StoryFieldAcl.isHostReadable() =
    this == PublicStoryField || (visibility == StoryVisibility.SECRET && (visibleTo == null || "GM" in visibleTo))

internal fun StoryFieldAcl.isActorSecret(ownerId: String): Boolean =
    visibility == StoryVisibility.SECRET && (visibleTo == listOf(ownerId) ||
        visibleTo?.let { it.size == 2 && it.toSet() == setOf(ownerId, "GM") } == true)
internal fun StoryFieldAcl.isActorPlayer(ownerId: String): Boolean =
    visibility == StoryVisibility.SECRET &&
        visibleTo?.let { it.size == 3 && it.toSet() == setOf(ownerId, "PLAYER", "GM") } == true

internal fun StoryFieldAcl.isActorOwnedSecret(ownerId: String): Boolean =
    isActorSecret(ownerId) || isActorPlayer(ownerId)

internal fun List<String>?.isPlayerWhisperWith(ownerId: String): Boolean = this?.toSet() == setOf(ownerId, "PLAYER")

internal fun StoryStateTarget.isNpcActorPlayerNarrowing(
    destination: StoryStateTarget, visibility: StoryStateFieldVisibility,
): Boolean = this is StoryStateTarget.Card && participantId != STORY_PLAYER_CARD_ID &&
    this == destination && visibility == StoryStateFieldVisibility.ACTOR_PLAYER

internal fun StoryBoardPartition.displayKey(physicalKey: String): String = fieldKeys[physicalKey] ?: physicalKey
internal fun StoryBoardPartition.stableId(physicalKey: String): String = fieldIds[physicalKey] ?: physicalKey

internal fun StoryFieldAcl.within(card: StoryFieldAcl): StoryFieldAcl = when {
    card.visibility == StoryVisibility.PUBLIC -> this
    visibility == StoryVisibility.PUBLIC -> card
    else -> StoryFieldAcl(
        StoryVisibility.SECRET,
        card.visibleTo.orEmpty().filter { it in visibleTo.orEmpty() }.ifEmpty { null },
    )
}

internal fun StoryStateViewer.isPrivileged() = this == StoryStateViewer.DIRECTOR || this == StoryStateViewer.GM

internal fun StoryStateViewer.canSee(visibility: StoryVisibility, visibleTo: List<String>?): Boolean {
    if (visibility == StoryVisibility.PUBLIC || isPrivileged()) return true
    val recipient = when (this) {
        StoryStateViewer.PLAYER -> "PLAYER"
        is StoryStateViewer.CHARACTER -> participantId.takeUnless { it in RESERVED_VIEWERS }
        else -> null
    }
    return recipient != null && visibleTo?.contains(recipient) == true
}

private val RESERVED_VIEWERS = setOf("PLAYER", "GM", "DIRECTOR")
