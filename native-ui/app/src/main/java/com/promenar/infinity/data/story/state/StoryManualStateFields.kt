package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import java.util.UUID

internal object StoryManualStateFields {
    fun moveToPlayer(board: StoryStateBoardEnvelope, fieldIds: List<String>): StoryStateBoardEnvelope {
        require(fieldIds.isNotEmpty() && fieldIds.distinct().size == fieldIds.size) { "请选择不重复的状态字段" }
        fieldIds.forEach { id ->
            val field = board.shared.findField(id)
            require(board.shared.acl(field.key) == PublicStoryField) { "只能迁移可见的公共字段" }
        }
        return fieldIds.fold(board) { current, id ->
            changeVisibility(current, StoryStateTarget.Shared, id, StoryStateTarget.Card(STORY_PLAYER_CARD_ID),
                StoryStateFieldVisibility.PLAYER_PRIVATE)
        }
    }

    fun changeVisibility(
        board: StoryStateBoardEnvelope, source: StoryStateTarget, id: String, dest: StoryStateTarget,
        visibility: StoryStateFieldVisibility,
    ): StoryStateBoardEnvelope {
        val sourceCardId = board.canonicalTarget(source)
        val destCardId = board.canonicalTarget(dest)
        val from = board.requirePartition(sourceCardId)
        val field = from.findField(id)
        val acl = requireNotNull(board.ownerTarget(destCardId).fieldAcl(visibility)) { "目标状态板不支持该可见域" }
        val oldAcl = from.acl(field.key)
        if (sourceCardId == destCardId && oldAcl == acl) return board
        val record = StoryFieldNarrowingRecord(sourceCardId, id, from.displayKey(field.key), destCardId, acl, oldAcl)
        val oldRules = board.fieldNarrowing
        fun StoryFieldAcl.needsRestrictionTo(next: StoryFieldAcl) =
            next.visibility == StoryVisibility.SECRET && (this.visibility == StoryVisibility.PUBLIC ||
                !next.visibleTo.orEmpty().toSet().containsAll(visibleTo ?: listOf("GM")))
        val rules = oldRules.mapNotNull { rule ->
            when {
                rule.destTarget != sourceCardId || rule.fieldId != id -> rule
                rule.sourceAcl.needsRestrictionTo(acl) -> rule.copy(destTarget = destCardId, acl = acl)
                else -> null
            }
        }
        val retainedRules = if (oldAcl.needsRestrictionTo(acl)) {
            (rules + record).distinctBy { it.sourceTarget to it.fieldId }
        } else rules
        return relocate(board, record, strict = true).copy(fieldNarrowing = retainedRules)
    }

    fun describeMove(
        board: StoryStateBoardEnvelope, source: StoryStateTarget, id: String, dest: StoryStateTarget,
    ): StoryStateFieldMove? {
        val from = board.canonicalTarget(source)
        val to = board.canonicalTarget(dest)
        if (from == to) return null
        val partition = board.requirePartition(from)
        val field = partition.findField(id)
        return StoryStateFieldMove(from, to, id, partition.displayKey(field.key), partition.acl(field.key))
    }

    fun followMoves(
        rules: List<StoryFieldNarrowingRecord>, moves: List<StoryStateFieldMove>, reverse: Boolean = false,
    ): List<StoryFieldNarrowingRecord> {
        val indexed = rules.associateByTo(linkedMapOf()) { Triple(it.sourceTarget, it.fieldId, it.key) }
        for (move in if (reverse) moves.asReversed() else moves) {
            val from = if (reverse) move.destTarget else move.sourceTarget
            val to = if (reverse) move.sourceTarget else move.destTarget
            val rule = indexed[Triple(from, move.fieldId, move.key)] ?: continue
            val origin = if (reverse) move.sourceAcl else rule.sourceAcl
            indexed.putIfAbsent(Triple(to, move.fieldId, move.key), rule.copy(sourceTarget = to, sourceAcl = origin))
        }
        return indexed.values.toList()
    }

    fun add(
        board: StoryStateBoardEnvelope, target: StoryStateTarget, field: StateField,
        visibility: StoryStateFieldVisibility, now: Long,
    ): StoryStateBoardEnvelope {
        val cardId = board.canonicalTarget(target)
        val partition = board.requirePartition(cardId)
        val acl = requireNotNull(board.ownerTarget(cardId).fieldAcl(visibility)) { "目标状态板不支持该可见域" }
        val defined = StateBoardEngine.define(null, partition.board.title, listOf(field), now).fields.single()
        require(partition.board.fields.count { partition.acl(it.key) == acl } < StateBoardEngine.MAX_FIELDS) {
            "该可见域的状态字段已达上限"
        }
        return board.withPartition(cardId, partition.insert(
            defined, defined.key, "manual-${UUID.randomUUID()}", acl, manual = true,
            manualRevision = Math.addExact(board.revision, 1),
        ))
    }

    fun applyNarrowing(
        board: StoryStateBoardEnvelope, rules: List<StoryFieldNarrowingRecord>,
    ): StoryStateBoardEnvelope =
        rules.fold(board) { current, record -> relocate(current, record, strict = false) }.copy(fieldNarrowing = rules)

    private fun relocate(
        board: StoryStateBoardEnvelope, rule: StoryFieldNarrowingRecord, strict: Boolean,
    ): StoryStateBoardEnvelope {
        val from = board.partition(rule.sourceTarget) ?: return board
        val field = from.board.fields.singleOrNull { from.stableId(it.key) == rule.fieldId && from.displayKey(it.key) == rule.key }
            ?: return board
        val currentAcl = from.acl(field.key)
        val acl = if (strict || currentAcl.visibility == StoryVisibility.PUBLIC) rule.acl else {
            val allowed = (currentAcl.visibleTo ?: listOf("GM")).intersect((rule.acl.visibleTo ?: listOf("GM")).toSet())
            StoryFieldAcl(StoryVisibility.SECRET, allowed.toList())
        }
        if (rule.sourceTarget == rule.destTarget) {
            return board.withPartition(rule.sourceTarget, from.copy(fieldAcl = from.fieldAcl + (field.key to acl)))
        }
        val removed = board.withPartition(rule.sourceTarget, from.remove(field.key))
        val destination = removed.partition(rule.destTarget)
        if (destination == null || destination.conflicts(rule.key, rule.fieldId, acl)) {
            require(!strict) { "目标状态板已有同名字段或字段标识" }
            // 历史目标有冲突时，优先遮蔽源字段并保留目标已有状态。
            return removed
        }
        return removed.withPartition(rule.destTarget, destination.insert(
            field, rule.key, rule.fieldId, acl, field.key in from.board.manualKeys, from.board.manualRevisions[field.key],
        ))
    }

    private fun StoryStateBoardEnvelope.canonicalTarget(target: StoryStateTarget): StoryStateTarget {
        if (target !is StoryStateTarget.Card || cards.any { it.id == target.participantId }) return target
        val card = cards.singleOrNull { it.ownerId == target.participantId && it.visibility == StoryVisibility.PUBLIC }
        return card?.let { StoryStateTarget.Card(it.id) } ?: target
    }

    internal fun StoryStateBoardEnvelope.ownerTarget(target: StoryStateTarget): StoryStateTarget =
        when (val canonical = canonicalTarget(target)) {
            StoryStateTarget.Shared -> canonical
            is StoryStateTarget.Card -> cards.singleOrNull { it.id == canonical.participantId }
                ?.let { StoryStateTarget.Card(it.ownerId) } ?: canonical
        }

    private fun StoryStateBoardEnvelope.requirePartition(target: StoryStateTarget): StoryBoardPartition =
        requireNotNull(partition(target)) { "目标状态板不可用" }

    private fun StoryStateBoardEnvelope.partition(target: StoryStateTarget): StoryBoardPartition? = when (target) {
        StoryStateTarget.Shared -> shared
        is StoryStateTarget.Card -> cards.singleOrNull { it.id == target.participantId }?.toPartition()
    }

    private fun StoryStateBoardEnvelope.withPartition(target: StoryStateTarget, value: StoryBoardPartition) = when (target) {
        StoryStateTarget.Shared -> copy(shared = value)
        is StoryStateTarget.Card -> copy(cards = cards.map { if (it.id == target.participantId) it.withPartition(value) else it })
    }

    private fun StoryBoardPartition.findField(id: String): StateField =
        requireNotNull(board.fields.singleOrNull { stableId(it.key) == id }) { "状态字段不可用" }

    private fun StoryBoardPartition.conflicts(key: String, id: String, acl: StoryFieldAcl) =
        board.fields.any { stableId(it.key) == id || (displayKey(it.key) == key && this.acl(it.key) == acl) }

    private fun StoryBoardPartition.insert(
        field: StateField, key: String, id: String, acl: StoryFieldAcl, manual: Boolean, manualRevision: Long?,
    ): StoryBoardPartition {
        require(!conflicts(key, id, acl)) { "目标状态板已有同名字段或字段标识" }
        val physical = StoryStateBoardExecutor.allocateKey(key, board.fields.mapTo(hashSetOf()) { it.key })
        return copy(
            board = board.copy(
                fields = board.fields + field.copy(key = physical),
                manualKeys = if (manual) board.manualKeys + physical else board.manualKeys,
                manualRevisions = if (manualRevision != null) board.manualRevisions + (physical to manualRevision)
                    else board.manualRevisions,
            ),
            fieldAcl = fieldAcl + (physical to acl),
            fieldIds = fieldIds + (physical to id),
            fieldKeys = fieldKeys + (physical to key),
        )
    }

    private fun StoryBoardPartition.remove(key: String) = copy(
        board = board.copy(fields = board.fields.filterNot { it.key == key },
            manualKeys = board.manualKeys - key, manualRevisions = board.manualRevisions - key),
        fieldAcl = fieldAcl - key, fieldIds = fieldIds - key, fieldKeys = fieldKeys - key,
    )
}
