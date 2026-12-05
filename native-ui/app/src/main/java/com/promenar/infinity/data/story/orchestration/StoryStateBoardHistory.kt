package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity

/** 以锚点受众恢复各授权域，私聊版本携带的公共字段不会覆盖公共状态。 */
internal object StoryStateBoardHistory {
    fun restore(scope: StoryScope, versions: List<StoryStateBoardVersionEntity>): StoryStateBoardEnvelope {
        val versionsByAnchor = versions.associateBy { it.anchorMessageId }
        var board = StoryStateBoardEnvelope().withCurrentCast(scope)
        for (message in scope.activeChain) {
            val version = versionsByAnchor[message.id] ?: continue
            val next = version.decodeBoard() ?: continue
            try {
                scope.access.decode(message.visibleToJson)
            } catch (_: IllegalArgumentException) {
                continue
            }
            if (message.visibleToJson == null && version.source in setOf("MANUAL", "INITIAL")) {
                board = next.withCurrentCast(scope)
                continue
            }
            fun matches(acl: StoryFieldAcl): Boolean = try {
                acl.audienceJson(scope) == message.visibleToJson
            } catch (_: IllegalArgumentException) {
                false
            }
            board = mergeVersion(board, next, public = message.visibleToJson == null, ::matches)
        }
        return board
    }

    private fun StoryStateBoardEnvelope.withCurrentCast(scope: StoryScope): StoryStateBoardEnvelope {
        val occupied = cards.mapTo(hashSetOf()) { it.id }
        val missing = scope.participants.values.filter { seat ->
            seat.isAvailable() && cards.none { it.ownerId == seat.id && it.visibility == StoryVisibility.PUBLIC && it.visibleTo == null }
        }
        return copy(cards = cards + missing.map {
            val id = generateSequence(it.id) { id -> "public-$id" }.first(occupied::add)
            StoryActorStateCard(id, it.id, board = StateBoard(it.displayName, emptyList()))
        })
    }

    private fun mergeVersion(
        base: StoryStateBoardEnvelope, next: StoryStateBoardEnvelope,
        public: Boolean, matches: (StoryFieldAcl) -> Boolean,
    ): StoryStateBoardEnvelope {
        val previous = base.cards.associateBy { it.id }
        val incoming = next.cards.associateBy { it.id }
        val cards = (previous.keys + incoming.keys).mapNotNull { id ->
            val old = previous[id]
            val new = incoming[id]
            val card = old ?: new ?: return@mapNotNull null
            val acl = StoryFieldAcl(card.visibility, card.visibleTo)
            val sameCard = new?.takeIf { it.ownerId == card.ownerId && StoryFieldAcl(it.visibility, it.visibleTo) == acl }
            val publicCard = acl.visibility == StoryVisibility.PUBLIC && acl.visibleTo == null
            if (old == null && (sameCard == null || !matches(acl))) return@mapNotNull null
            val partition = old?.toPartition() ?: emptyPartition(card.board.title)
            card.withPartition(mergePartition(partition, sameCard?.toPartition(), public && publicCard) { field ->
                combinedAcl(acl, field)?.let(matches) == true
            })
        }
        return base.copy(shared = mergePartition(base.shared, next.shared, public, matches),
            cards = cards, revision = maxOf(base.revision, next.revision))
    }

    private fun mergePartition(
        base: StoryBoardPartition, next: StoryBoardPartition?, public: Boolean,
        matches: (StoryFieldAcl) -> Boolean,
    ): StoryBoardPartition {
        val preserved = base.board.fields.filterNot { matches(base.effectiveAcl(it.key)) }.associate { it.key to base }
        val replaced = next?.board?.fields.orEmpty().filter {
            it.key !in preserved && matches(requireNotNull(next).effectiveAcl(it.key))
        }.associate { it.key to requireNotNull(next) }
        val owners = preserved + replaced
        val orderedKeys = ((if (public) next?.board?.fields.orEmpty() else base.board.fields) +
            base.board.fields + next?.board?.fields.orEmpty()).map { it.key }.distinct().filter { it in owners }
        val fields = orderedKeys.map { key -> owners.getValue(key).board.fields.first { it.key == key } }
        val board = (next?.board?.takeIf { public } ?: base.board).copy(
            fields = fields,
            manualKeys = orderedKeys.filter { it in owners.getValue(it).board.manualKeys },
            manualRevisions = orderedKeys.mapNotNull { key ->
                owners.getValue(key).board.manualRevisions[key]?.let { key to it }
            }.toMap(),
        )
        return StoryBoardPartition(
            board,
            owners.mapValues { (key, partition) -> partition.effectiveAcl(key) }.filterValues { it != PublicStoryField },
            owners.mapNotNull { (key, partition) -> partition.fieldIds[key]?.let { key to it } }.toMap(),
            owners.mapNotNull { (key, partition) -> partition.fieldKeys[key]?.let { key to it } }.toMap(),
        )
    }

    private fun combinedAcl(card: StoryFieldAcl, field: StoryFieldAcl): StoryFieldAcl? {
        if (card == PublicStoryField) return field
        if (field == PublicStoryField) return card
        val overlap = (card.visibleTo ?: listOf("GM")).intersect((field.visibleTo ?: listOf("GM")).toSet())
        return overlap.takeIf { it.isNotEmpty() }?.let { StoryFieldAcl(StoryVisibility.SECRET, it.sorted()) }
    }

    private fun emptyPartition(title: String) = StoryBoardPartition(StateBoard(title, emptyList()))
}

internal fun StoryBoardPartition.effectiveAcl(key: String): StoryFieldAcl {
    val acl = acl(key)
    return if (acl.visibility == StoryVisibility.PUBLIC &&
        (acl.visibleTo != null || fieldIds[key]?.startsWith("secret-") == true)
    ) StoryFieldAcl(StoryVisibility.SECRET, acl.visibleTo) else acl
}

internal fun StoryFieldAcl.audienceJson(scope: StoryScope): String? =
    if (visibility == StoryVisibility.PUBLIC && visibleTo == null) null else scope.access.encode(visibleTo ?: listOf("GM"))
