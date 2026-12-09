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
            if (message.id in scope.excludedStageMessageIds) continue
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

    /** 把分轨实际写入的字段合回同受众的存量，保留未参与此分轨的历史。 */
    fun mergeTrackChanges(
        current: StoryStateBoardEnvelope, before: StoryStateBoardEnvelope, after: StoryStateBoardEnvelope,
    ): StoryStateBoardEnvelope {
        val currentCards = current.cards.associateBy { it.id }
        val beforeCards = before.cards.associateBy { it.id }
        val cards = currentCards.toMutableMap()
        for (card in after.cards) {
            val previous = beforeCards[card.id]
            if (card == previous) continue
            val existing = currentCards[card.id]
            cards[card.id] = if (existing == null) card else card.withPartition(
                mergeTrackPartition(existing.toPartition(), previous?.toPartition() ?: emptyPartition(card.board.title), card.toPartition()),
            )
        }
        return current.copy(shared = mergeTrackPartition(current.shared, before.shared, after.shared),
            cards = cards.values.toList(), revision = Math.addExact(current.revision, after.revision - before.revision))
    }

    private fun mergeTrackPartition(
        current: StoryBoardPartition, before: StoryBoardPartition, after: StoryBoardPartition,
    ): StoryBoardPartition {
        val old = before.board.fields.associateBy { it.key }
        val new = after.board.fields.associateBy { it.key }
        val changed = (old.keys + new.keys).filterTo(hashSetOf()) { key ->
            old[key] != new[key] || before.fieldAcl[key] != after.fieldAcl[key] ||
                before.fieldIds[key] != after.fieldIds[key] || before.fieldKeys[key] != after.fieldKeys[key] ||
                (key in before.board.manualKeys) != (key in after.board.manualKeys) ||
                before.board.manualRevisions[key] != after.board.manualRevisions[key]
        }
        val fields = current.board.fields.associateByTo(linkedMapOf()) { it.key }
        val acl = current.fieldAcl.toMutableMap()
        val ids = current.fieldIds.toMutableMap()
        val displayKeys = current.fieldKeys.toMutableMap()
        val manualKeys = current.board.manualKeys.toMutableSet()
        val manualRevisions = current.board.manualRevisions.toMutableMap()
        for (key in changed) {
            val prior = old[key]
            val incoming = new[key]
            val knownKey = fields.keys.firstOrNull { physical ->
                if (prior != null) {
                    (ids[physical] ?: physical) == before.stableId(key) &&
                        (acl[physical] ?: PublicStoryField) == before.effectiveAcl(key)
                } else {
                    (displayKeys[physical] ?: physical) == after.displayKey(key) &&
                        (acl[physical] ?: PublicStoryField) == after.effectiveAcl(key)
                }
            }
            if (incoming == null) {
                val removed = knownKey ?: continue
                fields.remove(removed)
                acl.remove(removed)
                ids.remove(removed)
                displayKeys.remove(removed)
                manualKeys.remove(removed)
                manualRevisions.remove(removed)
                continue
            }
            // 不同受众可以使用同一个显示键，分配独立物理键并保留原授权。
            val destination = knownKey ?: StoryStateBoardExecutor.allocateKey(key, fields.keys)
            val stableId = if (knownKey == null) after.stableId(key) else ids[knownKey] ?: knownKey
            fields[destination] = incoming.copy(key = destination)
            if (after.effectiveAcl(key) == PublicStoryField) acl.remove(destination)
            else acl[destination] = after.effectiveAcl(key)
            if (stableId == destination) ids.remove(destination) else ids[destination] = stableId
            val displayKey = after.displayKey(key)
            if (displayKey == destination) displayKeys.remove(destination) else displayKeys[destination] = displayKey
            if (key in after.board.manualKeys) manualKeys.add(destination) else manualKeys.remove(destination)
            val revision = after.board.manualRevisions[key]
            if (revision == null) manualRevisions.remove(destination) else manualRevisions[destination] = revision
        }
        return current.copy(
            board = current.board.copy(fields = fields.values.toList(),
                manualKeys = manualKeys.toList(), manualRevisions = manualRevisions),
            fieldAcl = acl, fieldIds = ids, fieldKeys = displayKeys,
        )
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
