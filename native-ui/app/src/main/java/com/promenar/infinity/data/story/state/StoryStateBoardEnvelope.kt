package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoard
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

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
)

internal val PublicStoryField = StoryFieldAcl()

internal fun StoryActorStateCard.toPartition() = StoryBoardPartition(board, fieldAcl, fieldIds, fieldKeys)

internal fun StoryActorStateCard.withPartition(partition: StoryBoardPartition) =
    copy(board = partition.board, fieldAcl = partition.fieldAcl, fieldIds = partition.fieldIds, fieldKeys = partition.fieldKeys)

internal fun StoryBoardPartition.acl(key: String): StoryFieldAcl = fieldAcl[key] ?: PublicStoryField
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
