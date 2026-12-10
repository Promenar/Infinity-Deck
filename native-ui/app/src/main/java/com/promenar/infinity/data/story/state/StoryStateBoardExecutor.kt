package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.state.StateOperation
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
sealed interface StoryStateTarget {
    @Serializable @SerialName("shared")
    data object Shared : StoryStateTarget
    @Serializable @SerialName("card")
    data class Card(val participantId: String) : StoryStateTarget
}

enum class StoryStatePhase { PUBLIC, PRIVATE }

/** 由可信的房间调度器构造，阶段、在场状态及自写开关不来自工具参数。 */
data class StoryStateAccess(
    val viewer: StoryStateViewer,
    val isPresent: Boolean,
    val hasPresentGm: Boolean,
    val allowSelfStateWrite: Boolean = false,
    val phase: StoryStatePhase = StoryStatePhase.PUBLIC,
    val crossLaneHostSettlement: Boolean = false,
    val ownActorSecrets: Boolean = false,
)

enum class StoryStateError { NOT_FOUND, INVALID_STATE, UNSUPPORTED_VERSION, VERSION_CONFLICT }

sealed interface StoryStateResult {
    data class Read(val partition: StoryProjectedPartition) : StoryStateResult
    /** 仅供存储层原子提交，工具回执只能使用重新投影后的数据。 */
    data class Changed(val envelope: StoryStateBoardEnvelope) : StoryStateResult
    data class Rejected(val error: StoryStateError) : StoryStateResult
}

object StoryStateBoardExecutor {
    /** 同名字段使用 fieldId 精确定位，也可通过 visibility 和 visibleTo 缩小显示键的查找范围。 */
    fun get(
        envelope: StoryStateBoardEnvelope,
        access: StoryStateAccess,
        target: StoryStateTarget,
        key: String? = null,
        visibility: StoryVisibility? = null,
        visibleTo: List<String>? = null,
        fieldId: String? = null,
    ): StoryStateResult {
        if (!envelope.supported()) return unsupported
        if (key != null && fieldId != null) return notFound
        val viewer = access.viewer
        if ((viewer is StoryStateViewer.CHARACTER && !access.isPresent) ||
            (viewer == StoryStateViewer.GM && (!access.isPresent || !access.hasPresentGm))) return notFound
        val state = targetState(envelope, access, target) ?: return notFound
        val candidates = state.partition.board.fields.filter { field ->
            state.canRead(field.key, access) && (visibility == null || state.effectiveAcl(field.key).visibility == visibility) &&
                state.matchesAudience(field.key, visibleTo)
        }
        val selected = when {
            fieldId != null -> {
                val match = candidates.singleOrNull { state.partition.stableId(it.key) == fieldId } ?: return notFound
                listOf(match)
            }
            key != null -> listOf(state.resolve(candidates, key) ?: return notFound)
            else -> candidates
        }
        if (selected.isEmpty() && (visibility != null || visibleTo != null)) return notFound
        return StoryStateResult.Read(StoryStateBoardProjector.projectPartition(
            state.partition, access.viewer,
            cardAcl = state.cardAcl,
            keys = selected.mapTo(mutableSetOf()) { it.key },
        ))
    }

    /**
     * 在已有公共板或角色绑定上逐键定义字段。相同作用域内保留已有值和手动修订标记。
     * expectedRevision 是可信存储调用方的并发控制参数，公开工具回执通过存储层重试处理冲突。
     */
    fun define(
        envelope: StoryStateBoardEnvelope,
        access: StoryStateAccess,
        target: StoryStateTarget,
        title: String,
        fields: List<StateField>,
        now: Long,
        visibility: StoryVisibility? = null,
        visibleTo: List<String>? = null,
        expectedRevision: Long? = null,
        fieldVisibility: StoryStateFieldVisibility? = null,
    ): StoryStateResult {
        val declaredAcl = fieldVisibility?.let { target.fieldAcl(it) ?: return notFound }
        val lane = if (declaredAcl == null) writeVisibility(access, visibility, visibleTo)
            else declaredAcl.visibility.takeIf { access.canDefine(target, declaredAcl, visibleTo) }
        return mutate(envelope, access, target, lane, expectedRevision) { state, scope ->
            val old = state.partition
            val newAcl = declaredAcl ?: creationAcl(access, scope, visibleTo)
            val effectiveAcl = newAcl.within(state.cardAcl)
            if (!access.viewer.canSee(effectiveAcl.visibility, effectiveAcl.visibleTo)) return@mutate null
            val writable = state.writableFields(access, scope, effectiveAcl.visibleTo.orEmpty())
                .filter { state.effectiveAcl(it.key).visibility == effectiveAcl.visibility }
            val existing = fields.mapNotNull { incoming ->
                val matches = writable.filter { old.displayKey(it.key) == incoming.key }
                if (matches.size > 1) return@mutate null
                matches.singleOrNull()?.let { incoming.key to it }
            }.toMap()
            val selectedTitle = if (effectiveAcl.visibility == StoryVisibility.SECRET && target != StoryStateTarget.Card(STORY_PLAYER_CARD_ID))
                old.board.title else title
            val previous = StateBoard(selectedTitle, existing.map { (key, field) -> field.copy(key = key) })
            val validated = StateBoardEngine.define(previous, selectedTitle, fields, now)

            val acl = old.fieldAcl.toMutableMap()
            val ids = old.fieldIds.toMutableMap()
            val keys = old.fieldKeys.toMutableMap()
            val occupied = old.board.fields.mapTo(mutableSetOf()) { it.key }
            val replacements = validated.fields.associate { field ->
                val previousField = existing[field.key]
                val physicalKey = previousField?.key ?: allocateKey(field.key, occupied)
                if (previousField == null) {
                    occupied += physicalKey
                    if (newAcl != PublicStoryField) acl[physicalKey] = newAcl
                    val stableId = if (scope == StoryVisibility.PUBLIC) field.key else "secret-${UUID.randomUUID()}"
                    if (stableId != physicalKey) ids[physicalKey] = stableId
                    if (physicalKey != field.key) keys[physicalKey] = field.key
                }
                physicalKey to field.copy(key = physicalKey)
            }
            val merged = mergeFields(old.board.fields, replacements)
            // 各授权域独立复用原面板容量，隐藏字段不会挤占公开字段的空间。
            fun scopeFor(key: String) = normalizedAcl((acl[key] ?: PublicStoryField).within(state.cardAcl))
            val touchedScopes = replacements.keys.map(::scopeFor).toSet()
            val counts = merged.groupingBy { scopeFor(it.key) }.eachCount()
            require(touchedScopes.all { counts.getValue(it) <= StateBoardEngine.MAX_FIELDS })
            old.copy(board = old.board.copy(title = validated.title, fields = merged), fieldAcl = acl, fieldIds = ids, fieldKeys = keys)
        }
    }

    fun update(
        envelope: StoryStateBoardEnvelope,
        access: StoryStateAccess,
        target: StoryStateTarget,
        operations: List<StateOperation>,
        now: Long,
        visibility: StoryVisibility? = null,
        visibleTo: List<String>? = null,
        expectedRevision: Long? = null,
    ): StoryStateResult {
        val lane = writeVisibility(access, visibility, visibleTo)
        return mutate(envelope, access, target, lane, expectedRevision) { state, scope ->
            val candidates = state.writableFields(access, scope, visibleTo)
            val translated = operations.map { operation ->
                val field = state.resolve(candidates, operation.key) ?: return@mutate null
                operation.copy(key = field.key)
            }
            val old = state.partition
            val touched = translated.mapTo(mutableSetOf()) { it.key }
            val board = old.board
            val subset = board.copy(
                fields = candidates.filter { it.key in touched },
                manualKeys = board.manualKeys.filter { it in touched },
                manualRevisions = board.manualRevisions.filterKeys { it in touched },
            )
            val updated = StateBoardEngine.update(subset, translated, now).board
            old.copy(board = board.copy(
                fields = mergeFields(board.fields, updated.fields.associateBy { it.key }),
                manualKeys = board.manualKeys.filterNot { it in touched } + updated.manualKeys,
                manualRevisions = board.manualRevisions.filterKeys { it !in touched } + updated.manualRevisions,
            ))
        }
    }

    fun remove(
        envelope: StoryStateBoardEnvelope,
        access: StoryStateAccess,
        target: StoryStateTarget,
        key: String,
        visibility: StoryVisibility? = null,
        visibleTo: List<String>? = null,
        expectedRevision: Long? = null,
    ): StoryStateResult {
        val lane = writeVisibility(access, visibility, visibleTo)
        return mutate(envelope, access, target, lane, expectedRevision) { state, scope ->
            val field = state.resolve(state.writableFields(access, scope, visibleTo), key) ?: return@mutate null
            val old = state.partition
            old.copy(
                board = old.board.copy(
                    fields = old.board.fields.filterNot { it.key == field.key },
                    manualKeys = old.board.manualKeys - field.key,
                    manualRevisions = old.board.manualRevisions - field.key,
                ),
                fieldAcl = old.fieldAcl - field.key,
                fieldIds = old.fieldIds - field.key,
                fieldKeys = old.fieldKeys - field.key,
            )
        }
    }

    private inline fun mutate(
        envelope: StoryStateBoardEnvelope,
        access: StoryStateAccess,
        target: StoryStateTarget,
        lane: StoryVisibility?,
        expectedRevision: Long?,
        edit: (TargetState, StoryVisibility) -> StoryBoardPartition?,
    ): StoryStateResult {
        if (!envelope.supported()) return unsupported
        if (lane == null || !mayWrite(access, target, lane)) return notFound
        val state = targetState(envelope, access, target) ?: return notFound
        return try {
            val partition = edit(state, lane) ?: return notFound
            if (expectedRevision != null && expectedRevision != envelope.revision) return conflict
            if (partition == state.partition) return StoryStateResult.Changed(envelope)
            val revision = Math.addExact(envelope.revision, 1)
            val updated = if (state.card == null) envelope.copy(shared = partition, revision = revision)
            else envelope.copy(
                cards = envelope.cards.mapIndexed { index, card ->
                    if (index == state.cardIndex) card.withPartition(partition) else card
                },
                revision = revision,
            )
            StoryStateResult.Changed(updated)
        } catch (_: IllegalArgumentException) {
            invalid
        } catch (_: ArithmeticException) {
            conflict
        }
    }

    private fun targetState(envelope: StoryStateBoardEnvelope, access: StoryStateAccess, target: StoryStateTarget): TargetState? =
        when (target) {
            StoryStateTarget.Shared -> TargetState(envelope.shared)
            is StoryStateTarget.Card -> envelope.cards.withIndex().filter { (_, card) ->
                card.ownerId == target.participantId &&
                    when {
                        card.isPlayerCard() -> card.hasPlayerCardLock() &&
                            (access.isCrossLaneHost() || access.viewer == StoryStateViewer.PLAYER)
                        access.isCrossLaneHost() -> StoryFieldAcl(card.visibility, card.visibleTo).isHostReadable()
                        access.phase == StoryStatePhase.PRIVATE -> access.viewer.canSee(card.visibility, card.visibleTo)
                        else -> card.visibility == StoryVisibility.PUBLIC
                    }
            }.singleOrNull()?.let { (index, card) -> TargetState(card.toPartition(), card, index) }
        }

    private fun StoryStateAccess.isCrossLaneHost() =
        crossLaneHostSettlement && viewer == StoryStateViewer.GM && isPresent && hasPresentGm && phase == StoryStatePhase.PUBLIC

    private fun StoryStateAccess.canDefine(target: StoryStateTarget, acl: StoryFieldAcl, audience: List<String>?): Boolean {
        if (isCrossLaneHost()) return true
        if (phase == StoryStatePhase.PRIVATE) return acl.visibility == StoryVisibility.SECRET &&
            acl.visibleTo.orEmpty().toSet() == audience.orEmpty().toSet()
        if (acl == PublicStoryField) return true
        val owner = (viewer as? StoryStateViewer.CHARACTER)?.participantId ?: return false
        return ownActorSecrets && target == StoryStateTarget.Card(owner) && acl.isActorOwnedSecret(owner)
    }

    private fun writeVisibility(access: StoryStateAccess, visibility: StoryVisibility?, visibleTo: List<String>?): StoryVisibility? {
        val phaseVisibility = if (access.phase == StoryStatePhase.PUBLIC) StoryVisibility.PUBLIC else StoryVisibility.SECRET
        if (access.isCrossLaneHost()) return visibility ?: phaseVisibility
        if (visibility != null && visibility != phaseVisibility) return null
        if (phaseVisibility == StoryVisibility.PUBLIC && !visibleTo.isNullOrEmpty()) return null
        return phaseVisibility
    }

    private fun mayWrite(access: StoryStateAccess, target: StoryStateTarget, visibility: StoryVisibility): Boolean {
        if (!access.isPresent) return false
        return when (val viewer = access.viewer) {
            StoryStateViewer.GM -> access.hasPresentGm
            is StoryStateViewer.CHARACTER -> when (target) {
                StoryStateTarget.Shared -> !access.hasPresentGm && visibility == StoryVisibility.PUBLIC
                is StoryStateTarget.Card -> target.participantId == viewer.participantId &&
                    (!access.hasPresentGm || access.allowSelfStateWrite)
            }
            else -> false
        }
    }

    private fun creationAcl(access: StoryStateAccess, scope: StoryVisibility, visibleTo: List<String>?): StoryFieldAcl {
        if (scope == StoryVisibility.PUBLIC) return PublicStoryField
        val actor = access.viewer as? StoryStateViewer.CHARACTER
        return normalizedAcl(StoryFieldAcl(scope, visibleTo ?: actor?.let { listOf(it.participantId) }))
    }

    private fun normalizedAcl(acl: StoryFieldAcl): StoryFieldAcl =
        if (acl.visibility == StoryVisibility.PUBLIC) PublicStoryField
        else acl.copy(visibleTo = acl.visibleTo.orEmpty().distinct().sorted().ifEmpty { null })

    internal fun allocateKey(logicalKey: String, occupied: Set<String>): String {
        if (logicalKey !in occupied) return logicalKey
        var suffix = 1
        while ("story-field-$suffix" in occupied) suffix++
        return "story-field-$suffix"
    }

    private fun mergeFields(old: List<StateField>, replacements: Map<String, StateField>): List<StateField> {
        val keys = old.mapTo(mutableSetOf()) { it.key }
        return old.map { replacements[it.key] ?: it } + replacements.values.filter { it.key !in keys }
    }

    private data class TargetState(
        val partition: StoryBoardPartition,
        val card: StoryActorStateCard? = null,
        val cardIndex: Int = -1,
    ) {
        val cardAcl: StoryFieldAcl get() = card?.let { StoryFieldAcl(it.visibility, it.visibleTo) } ?: PublicStoryField

        fun effectiveAcl(key: String): StoryFieldAcl = partition.acl(key).within(cardAcl)

        fun canRead(key: String, access: StoryStateAccess): Boolean {
            val acl = effectiveAcl(key)
            if (access.isCrossLaneHost()) return acl.isHostReadable()
            if (card?.isPlayerCard() == true && access.viewer == StoryStateViewer.PLAYER) {
                return access.viewer.canSee(acl.visibility, acl.visibleTo)
            }
            val ownSecret = access.ownActorSecrets && card?.ownerId?.let { owner ->
                access.viewer == StoryStateViewer.CHARACTER(owner) && acl.isActorOwnedSecret(owner)
            } == true
            return (acl.visibility == StoryVisibility.PUBLIC || access.phase == StoryStatePhase.PRIVATE || ownSecret) && access.viewer.canSee(acl.visibility, acl.visibleTo)
        }

        fun matchesAudience(key: String, visibleTo: List<String>?): Boolean =
            visibleTo == null || effectiveAcl(key).visibleTo.orEmpty().toSet() == visibleTo.toSet()

        fun writableFields(access: StoryStateAccess, scope: StoryVisibility, visibleTo: List<String>?): List<StateField> =
            partition.board.fields.filter {
                val acl = effectiveAcl(it.key)
                val ownSecret = access.phase == StoryStatePhase.PUBLIC && access.ownActorSecrets && card?.ownerId?.let { owner ->
                    access.viewer == StoryStateViewer.CHARACTER(owner) && acl.isActorOwnedSecret(owner)
                } == true
                (acl.visibility == scope || access.isCrossLaneHost() || ownSecret) &&
                    canRead(it.key, access) && matchesAudience(it.key, visibleTo)
            }

        fun resolve(eligible: List<StateField>, keyOrId: String): StateField? {
            val byId = eligible.filter { partition.stableId(it.key) == keyOrId }
            return if (byId.isEmpty()) eligible.singleOrNull { partition.displayKey(it.key) == keyOrId } else byId.singleOrNull()
        }
    }

    private fun StoryStateBoardEnvelope.supported(): Boolean = version == StoryStateBoardEnvelope.VERSION

    private val notFound = StoryStateResult.Rejected(StoryStateError.NOT_FOUND)
    private val invalid = StoryStateResult.Rejected(StoryStateError.INVALID_STATE)
    private val unsupported = StoryStateResult.Rejected(StoryStateError.UNSUPPORTED_VERSION)
    private val conflict = StoryStateResult.Rejected(StoryStateError.VERSION_CONFLICT)
}
