package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import com.promenar.infinity.data.state.StateValueNormalizer
import java.util.UUID
import kotlinx.serialization.json.JsonElement

internal class StoryStateFieldConflict : IllegalArgumentException(
    "目标状态板已有同名同可见域字段或相同字段标识，跨角色卡同名字段不能直接并入同一张 PLAYER 卡。",
)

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

    fun narrowNpcPublicToActorPlayer(
        board: StoryStateBoardEnvelope, target: StoryStateTarget, fieldIds: List<String>,
    ): StoryStateBoardEnvelope {
        require(fieldIds.isNotEmpty() && fieldIds.distinct().size == fieldIds.size) { "请选择不重复的状态字段" }
        val canonical = board.canonicalTarget(target)
        val card = requireNotNull(board.cards.singleOrNull {
            canonical == StoryStateTarget.Card(it.id) && !it.isPlayerCard() &&
                it.visibility == StoryVisibility.PUBLIC && it.visibleTo == null
        }) { "目标状态板不可用" }
        val partition = card.toPartition()
        fieldIds.forEach { id ->
            val field = partition.findField(id)
            require(partition.acl(field.key) == PublicStoryField) { "状态字段不可用" }
        }
        return fieldIds.fold(board) { current, id ->
            changeVisibility(current, canonical, id, canonical, StoryStateFieldVisibility.ACTOR_PLAYER)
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
        val acl = board.ownerTarget(destCardId).requireFieldAcl(visibility)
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
        val acl = board.ownerTarget(cardId).requireFieldAcl(visibility)
        val defined = StateBoardEngine.define(null, partition.board.title,
            listOf(StateValueNormalizer.definition(field.copy(unit = field.unit.normalizedUnit()))), now).fields.single()
        require(partition.board.fields.count { partition.acl(it.key) == acl } < StateBoardEngine.MAX_FIELDS) {
            "该可见域的状态字段已达上限"
        }
        return board.withPartition(cardId, partition.insert(
            defined, defined.key, "manual-${UUID.randomUUID()}", acl, manual = true,
            manualRevision = Math.addExact(board.revision, 1),
        ))
    }

    fun update(
        board: StoryStateBoardEnvelope, source: StoryStateTarget, id: String,
        label: String, value: JsonElement, unit: String?, dest: StoryStateTarget? = null,
        visibility: StoryStateFieldVisibility? = null, destIndex: Int? = null, now: Long,
    ): StoryStateBoardEnvelope {
        val from = board.canonicalTarget(source)
        val to = board.canonicalTarget(dest ?: source)
        val original = board.requirePartition(from).findField(id)
        val normalized = StateValueNormalizer.operation(original.type, StateOperation(original.key, "set", value))
        val changed = original.copy(label = label.trim(), value = normalized.value, unit = unit.normalizedUnit())
        // 复用字段定义校验，保留既有类型和稳定标识。
        val validated = StateBoardEngine.define(null, "状态字段", listOf(changed), now).fields.single()
        val moved = when {
            visibility != null -> changeVisibility(board, from, id, to, visibility)
            from != to -> changeVisibility(board, from, id, to, board.ownerTarget(to).defaultFieldVisibility())
            else -> board
        }
        val partition = moved.requirePartition(to)
        val key = partition.findField(id).key
        val updated = partition.copy(board = partition.board.copy(
            fields = partition.board.fields.map { if (it.key == key) validated.copy(key = key) else it },
            manualKeys = (partition.board.manualKeys + key).distinct(),
            manualRevisions = partition.board.manualRevisions + (key to Math.addExact(board.revision, 1)),
        ))
        return moved.withPartition(to, destIndex?.let { updated.reorder(key, it) } ?: updated)
    }

    fun remove(
        board: StoryStateBoardEnvelope, source: StoryStateTarget, id: String,
        history: Sequence<StoryStateBoardEnvelope> = emptySequence(),
    ): StoryStateBoardEnvelope {
        val target = board.canonicalTarget(source)
        val partition = board.requirePartition(target)
        val field = partition.findField(id)
        val removed = board.withPartition(target, partition.remove(field.key))
        // 仍能匹配历史分支源字段的规则继续生效，防止回溯重新公开字段。
        val rules = removed.fieldNarrowing.filter { rule ->
            rule.fieldId != id || rule.key != partition.displayKey(field.key) ||
                (rule.sourceTarget != target && rule.destTarget != target) ||
                (sequenceOf(removed) + history).any { it.partition(rule.sourceTarget)?.findField(rule) != null }
        }
        return removed.copy(fieldNarrowing = rules)
    }

    fun reorderOrMove(
        board: StoryStateBoardEnvelope, source: StoryStateTarget, id: String, dest: StoryStateTarget,
        targetIndex: Int, visibility: StoryStateFieldVisibility? = null,
    ): StoryStateBoardEnvelope {
        val from = board.canonicalTarget(source)
        val to = board.canonicalTarget(dest)
        val moved = if (from == to) board else
            changeVisibility(board, from, id, to, visibility ?: board.ownerTarget(to).defaultFieldVisibility())
        val partition = moved.requirePartition(to)
        return moved.withPartition(to, partition.reorder(partition.findField(id).key, targetIndex))
    }

    fun applyNarrowing(
        board: StoryStateBoardEnvelope, rules: List<StoryFieldNarrowingRecord>,
    ): StoryStateBoardEnvelope =
        rules.fold(board) { current, record -> relocate(current, record, strict = false) }.copy(fieldNarrowing = rules)

    private fun relocate(
        board: StoryStateBoardEnvelope, rule: StoryFieldNarrowingRecord, strict: Boolean,
    ): StoryStateBoardEnvelope {
        val from = board.partition(rule.sourceTarget) ?: return board
        val field = from.findField(rule) ?: return board
        val currentAcl = from.acl(field.key)
        val acl = if (strict || currentAcl.visibility == StoryVisibility.PUBLIC) rule.acl else {
            val allowed = (currentAcl.visibleTo ?: listOf("GM")).intersect((rule.acl.visibleTo ?: listOf("GM")).toSet())
            StoryFieldAcl(StoryVisibility.SECRET, allowed.toList())
        }
        if (rule.sourceTarget == rule.destTarget) {
            val remainder = from.remove(field.key)
            val changed = when {
                !remainder.conflicts(rule.key, rule.fieldId, acl) -> from.copy(fieldAcl = from.fieldAcl + (field.key to acl))
                strict -> throw StoryStateFieldConflict()
                else -> remainder
            }
            return board.withPartition(rule.sourceTarget, changed)
        }
        val removed = board.withPartition(rule.sourceTarget, from.remove(field.key))
        val destination = removed.partition(rule.destTarget)
        if (destination == null || destination.conflicts(rule.key, rule.fieldId, acl)) {
            if (strict) throw StoryStateFieldConflict()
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

    private fun StoryBoardPartition.findField(rule: StoryFieldNarrowingRecord): StateField? =
        board.fields.singleOrNull { stableId(it.key) == rule.fieldId && displayKey(it.key) == rule.key }

    private fun StoryBoardPartition.conflicts(key: String, id: String, acl: StoryFieldAcl) =
        board.fields.any { stableId(it.key) == id || (displayKey(it.key) == key && this.acl(it.key) == acl) }

    private fun StoryBoardPartition.insert(
        field: StateField, key: String, id: String, acl: StoryFieldAcl, manual: Boolean, manualRevision: Long?,
    ): StoryBoardPartition {
        if (conflicts(key, id, acl)) throw StoryStateFieldConflict()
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

    private fun StoryBoardPartition.reorder(key: String, index: Int): StoryBoardPartition {
        val fields = board.fields.toMutableList()
        val field = fields.removeAt(fields.indexOfFirst { it.key == key })
        fields.add(index.coerceIn(0, fields.size), field)
        return copy(board = board.copy(fields = fields))
    }

    private fun StoryStateTarget.requireFieldAcl(visibility: StoryStateFieldVisibility): StoryFieldAcl =
        requireNotNull(fieldAcl(visibility)) { visibilityOptions() }

    private fun String?.normalizedUnit(): String? = this?.trim()?.takeIf(String::isNotEmpty)
}
