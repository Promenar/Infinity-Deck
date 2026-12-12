package com.promenar.infinity.data.story.state

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.state.StateField
import java.math.BigDecimal
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class StoryStateFieldRef(val target: StoryStateTarget, val key: String, val fieldId: String? = null)

@Serializable
data class StoryRuleThresholdBand(val maxInclusive: Double, val label: String)

@Serializable
data class StoryRuleWeightedTerm(val source: StoryStateFieldRef, val weight: Double = 1.0)

@Serializable
enum class StoryStateRuleKind { PER_PUBLIC_TURN_DELTA, THRESHOLD_LABEL, LINEAR_SUM }

@Serializable
sealed interface StoryStateRule {
    val id: String
    val name: String
    val target: StoryStateFieldRef
    val enabled: Boolean
    val kind: StoryStateRuleKind

    @Serializable
    @SerialName("PER_PUBLIC_TURN_DELTA")
    data class PerPublicTurnDelta(
        override val id: String,
        override val name: String,
        override val target: StoryStateFieldRef,
        val delta: Double,
        val onlyWhenActorPresent: Boolean = true,
        val minValue: Double? = null,
        val maxValue: Double? = null,
        override val enabled: Boolean = true,
    ) : StoryStateRule {
        override val kind get() = StoryStateRuleKind.PER_PUBLIC_TURN_DELTA
    }

    @Serializable
    @SerialName("THRESHOLD_LABEL")
    data class ThresholdLabel(
        override val id: String,
        override val name: String,
        override val target: StoryStateFieldRef,
        val source: StoryStateFieldRef,
        val bands: List<StoryRuleThresholdBand>,
        val fallbackLabel: String? = null,
        override val enabled: Boolean = true,
    ) : StoryStateRule {
        override val kind get() = StoryStateRuleKind.THRESHOLD_LABEL
    }

    @Serializable
    @SerialName("LINEAR_SUM")
    data class LinearSum(
        override val id: String,
        override val name: String,
        override val target: StoryStateFieldRef,
        val terms: List<StoryRuleWeightedTerm>,
        val bias: Double = 0.0,
        val minValue: Double? = null,
        val maxValue: Double? = null,
        override val enabled: Boolean = true,
    ) : StoryStateRule {
        override val kind get() = StoryStateRuleKind.LINEAR_SUM
    }
}

data class StoryStateRuleAppliedChange(
    val ruleId: String,
    val ruleName: String,
    val target: StoryStateTarget,
    val fieldId: String,
    val key: String,
    val label: String,
    val before: JsonElement,
    val after: JsonElement,
    val isPublic: Boolean,
)

data class StoryStateRuleRunResult(
    val nextEnvelope: StoryStateBoardEnvelope,
    val appliedChanges: List<StoryStateRuleAppliedChange>,
    val publicSummary: String,
    val gmSummary: String,
)

object StoryStateRuleEngine {
    const val MAX_RULES = 20
    const val MAX_LINEAR_SUM_TERMS = 4
    const val MAX_THRESHOLD_BANDS = 20
    const val MAX_RULE_ID = 64
    const val MAX_RULE_NAME = 60

    fun validateRules(envelope: StoryStateBoardEnvelope, rules: List<StoryStateRule> = envelope.rules): List<String> {
        val problem = batchError(envelope, rules)
        if (problem != null) return listOf(problem)
        return checkRules(envelope, rules).flatMapIndexed { index, checked ->
            checked.errors.map { "第 ${index + 1} 条规则：$it" }
        }
    }

    fun requireValidRules(envelope: StoryStateBoardEnvelope, rules: List<StoryStateRule> = envelope.rules) {
        val errors = validateRules(envelope, rules)
        require(errors.isEmpty()) { errors.joinToString("\n") }
    }

    fun addOrUpdateRule(envelope: StoryStateBoardEnvelope, rule: StoryStateRule): StoryStateBoardEnvelope {
        val next = if (envelope.rules.any { it.id == rule.id }) {
            envelope.rules.map { if (it.id == rule.id) rule else it }
        } else envelope.rules + rule
        requireValidRules(envelope, next)
        return envelope.copy(rules = next)
    }

    fun removeRule(envelope: StoryStateBoardEnvelope, ruleId: String): StoryStateBoardEnvelope {
        val remaining = envelope.rules.filterNot { it.id == ruleId }
        return if (remaining.size == envelope.rules.size) envelope else envelope.copy(rules = remaining)
    }

    fun skipKey(target: StoryStateTarget, key: String): String = when (target) {
        StoryStateTarget.Shared -> "shared:$key"
        is StoryStateTarget.Card -> "card:${target.participantId}:$key"
    }

    fun applyRules(
        envelope: StoryStateBoardEnvelope,
        now: Long,
        isPublicTurn: Boolean = true,
        presentActorIds: Set<String>? = null,
        skipFieldKeys: Set<String> = emptySet(),
    ): StoryStateRuleRunResult {
        val unchanged = StoryStateRuleRunResult(envelope, emptyList(), "", "")
        if (batchError(envelope, envelope.rules) != null || envelope.rules.isEmpty()) return unchanged

        val changes = mutableListOf<StoryStateRuleAppliedChange>()
        val replacements = mutableMapOf<Int?, MutableMap<String, StateField>>()
        for (checked in checkRules(envelope, envelope.rules)) {
            val rule = checked.rule
            val target = checked.target ?: continue
            if (!rule.enabled || checked.errors.isNotEmpty() || target.isProtected(skipFieldKeys)) continue
            if (rule is StoryStateRule.PerPublicTurnDelta &&
                (!isPublicTurn || !rule.isActorPresent(target.card, presentActorIds))) continue
            val field = target.field
            val after = try {
                evaluate(rule, field, checked.sources.filterNotNull())
            } catch (_: IllegalArgumentException) {
                // 存量值失效时跳过该条规则，其他独立规则仍可执行。
                continue
            } catch (_: ArithmeticException) {
                continue
            }
            if (after == field.value) continue
            replacements.getOrPut(target.cardIndex) { mutableMapOf() }[field.key] = field.copy(value = after, updatedAt = now)
            changes += StoryStateRuleAppliedChange(
                rule.id, rule.name, target.target, target.partition.stableId(field.key),
                target.partition.displayKey(field.key), field.label, field.value, after, target.acl == PublicStoryField,
            )
        }
        if (changes.isEmpty()) return unchanged

        fun StoryBoardPartition.withEdits(index: Int?): StoryBoardPartition {
            val edits = replacements[index] ?: return this
            return copy(board = board.copy(fields = board.fields.map { edits[it.key] ?: it }))
        }
        val next = envelope.copy(
            shared = envelope.shared.withEdits(null),
            cards = envelope.cards.mapIndexed { index, card -> card.withPartition(card.toPartition().withEdits(index)) },
            revision = Math.addExact(envelope.revision, 1L),
        )
        return StoryStateRuleRunResult(
            next, changes, summarize(changes.filter { it.isPublic }, includeRuleName = false),
            summarize(changes, includeRuleName = true),
        )
    }

    private fun batchError(envelope: StoryStateBoardEnvelope, rules: List<StoryStateRule>): String? = when {
        envelope.version != StoryStateBoardEnvelope.VERSION -> "当前状态板版本不受支持。"
        rules.size > MAX_RULES -> "最多允许 $MAX_RULES 条规则。"
        else -> null
    }

    private data class FieldLocation(val cardIndex: Int?, val physicalKey: String)

    private data class ResolvedField(
        val target: StoryStateTarget,
        val cardIndex: Int?,
        val card: StoryActorStateCard?,
        val partition: StoryBoardPartition,
        val field: StateField,
    ) {
        val location = FieldLocation(cardIndex, field.key)
        private val cardAccess: StoryFieldAcl = card?.cardAcl() ?: PublicStoryField
        private val fieldAccess: StoryFieldAcl = partition.acl(field.key)
        val acl: StoryFieldAcl = fieldAccess.within(cardAccess)

        fun canDeriveFrom(source: ResolvedField): Boolean {
            if (source.acl == PublicStoryField) return true
            if (acl == PublicStoryField) return false
            val audience = acl.visibleTo ?: defaultSecretAudience
            return source.acl.covers(audience) && source.cardAccess.covers(audience) && source.fieldAccess.covers(audience)
        }

        fun isProtected(skip: Set<String>): Boolean {
            if (field.key in partition.board.manualKeys) return true
            val keys = listOf(field.key, partition.displayKey(field.key), partition.stableId(field.key))
            return keys.any { it in skip || skipKey(target, it) in skip }
        }
    }

    private data class CheckedRule(
        val rule: StoryStateRule,
        val target: ResolvedField?,
        val sources: List<ResolvedField?>,
        val errors: List<String> = emptyList(),
    )

    private fun resolve(envelope: StoryStateBoardEnvelope, ref: StoryStateFieldRef): ResolvedField? {
        fun inPartition(partition: StoryBoardPartition, index: Int? = null, card: StoryActorStateCard? = null) =
            partition.board.fields.asSequence().filter { field ->
                if (ref.fieldId != null) partition.stableId(field.key) == ref.fieldId
                else partition.displayKey(field.key) == ref.key || field.key == ref.key
            }.map { ResolvedField(ref.target, index, card, partition, it) }

        return when (val target = ref.target) {
            StoryStateTarget.Shared -> inPartition(envelope.shared).singleOrNull()
            is StoryStateTarget.Card -> envelope.cards.asSequence().withIndex()
                .filter { (_, card) -> card.ownerId == target.participantId && (!card.isPlayerCard() || card.hasPlayerCardLock()) }
                .flatMap { (index, card) -> inPartition(card.toPartition(), index, card) }.singleOrNull()
        }
    }

    private fun checkRules(envelope: StoryStateBoardEnvelope, rules: List<StoryStateRule>): List<CheckedRule> {
        val candidates = rules.map { rule ->
            val sources = when (rule) {
                is StoryStateRule.PerPublicTurnDelta -> emptyList()
                is StoryStateRule.ThresholdLabel -> listOf(rule.source)
                is StoryStateRule.LinearSum -> rule.terms.take(MAX_LINEAR_SUM_TERMS).map { it.source }
            }
            CheckedRule(rule, resolve(envelope, rule.target), sources.map { resolve(envelope, it) })
        }
        val idCounts = rules.groupingBy { it.id }.eachCount()
        val targets = candidates.mapNotNull { it.target?.location }.groupingBy { it }.eachCount()
        val reused = candidates.flatMap { it.sources }.mapNotNull { it?.location }.filter { it in targets }.toSet()
        return candidates.map { candidate ->
            val rule = candidate.rule
            val target = candidate.target
            val sources = candidate.sources.filterNotNull()
            val errors = buildList {
                if (rule.id.isBlank() || rule.id.length > MAX_RULE_ID) add("规则编号须为 1～$MAX_RULE_ID 字。")
                if (idCounts.getValue(rule.id) > 1) add("规则编号不能重复。")
                if (rule.name.isBlank() || rule.name.length > MAX_RULE_NAME) add("规则名称须为 1～$MAX_RULE_NAME 字。")
                if (target == null) add("目标字段不存在或无法唯一定位。")
                if (sources.size != candidate.sources.size) add("源字段不存在或无法唯一定位。")
                if (target != null) {
                    if (targets.getValue(target.location) > 1) add("同一目标字段只能由一条规则写入。")
                    if (target.location in reused || sources.any { it.location in reused }) add("规则输出字段禁止作为规则输入。")
                    if (sources.any { !target.canDeriveFrom(it) }) add("目标可见范围必须包含于每个源字段的可见范围。")
                }
                addAll(templateErrors(rule, target?.field?.type, sources))
            }
            candidate.copy(errors = errors)
        }
    }

    private fun templateErrors(rule: StoryStateRule, targetType: String?, sources: List<ResolvedField>): List<String> = buildList {
        if (sources.any { it.field.type !in numericTypes }) add("源字段须为 number、meter 或 clock。")
        when (rule) {
            is StoryStateRule.PerPublicTurnDelta -> {
                if (targetType != null && targetType !in numericTypes) add("回合增减目标须为 number、meter 或 clock。")
                if (!rule.delta.isLegalNumber()) add("回合增减值须为有限数值且绝对值不超过 10^12。")
                if (!validBounds(rule.minValue, rule.maxValue)) add("数值上下限无效或次序颠倒。")
            }
            is StoryStateRule.ThresholdLabel -> {
                if (targetType != null && targetType != "text") add("区间标签目标须为 text。")
                if (rule.bands.size !in 1..MAX_THRESHOLD_BANDS) {
                    add("区间数量须为 1～$MAX_THRESHOLD_BANDS。")
                } else if (rule.bands.any { !it.maxInclusive.isLegalNumber() || it.label.length > StateBoardEngine.MAX_TEXT } ||
                    !rule.bands.zipWithNext().all { (left, right) -> left.maxInclusive < right.maxInclusive }) {
                    add("区间上限须为合法数值且严格递增，标签须符合文本字段长度。")
                }
                if ((rule.fallbackLabel?.length ?: 0) > StateBoardEngine.MAX_TEXT) add("后备标签超过文本字段长度上限。")
            }
            is StoryStateRule.LinearSum -> {
                if (targetType != null && targetType !in linearTargetTypes) add("线性和目标须为 number 或 meter。")
                if (rule.terms.size !in 1..MAX_LINEAR_SUM_TERMS) {
                    add("线性和项数须为 1～$MAX_LINEAR_SUM_TERMS。")
                } else if (rule.terms.any { !it.weight.isLegalNumber() }) {
                    add("权重须为有限数值且绝对值不超过 10^12。")
                }
                if (!rule.bias.isLegalNumber()) add("偏移量须为有限数值且绝对值不超过 10^12。")
                if (!validBounds(rule.minValue, rule.maxValue)) add("数值上下限无效或次序颠倒。")
            }
        }
    }

    private fun StoryFieldAcl.covers(audience: List<String>): Boolean =
        this == PublicStoryField || (visibleTo ?: defaultSecretAudience).containsAll(audience)

    private fun Double.isLegalNumber() = isFinite() && kotlin.math.abs(this) <= StateBoardEngine.maxNumber.toDouble()

    private fun validBounds(min: Double?, max: Double?) =
        (min == null || min.isLegalNumber()) && (max == null || max.isLegalNumber()) && (min == null || max == null || min <= max)

    private fun StoryStateRule.PerPublicTurnDelta.isActorPresent(card: StoryActorStateCard?, present: Set<String>?) =
        !onlyWhenActorPresent || card == null || card.isPlayerCard() || present == null || card.ownerId in present

    private fun evaluate(rule: StoryStateRule, field: StateField, sources: List<ResolvedField>): JsonElement = when (rule) {
        is StoryStateRule.PerPublicTurnDelta -> {
            if (field.type == "clock" && (field.value as? JsonObject)?.get("status") == JsonPrimitive("CANCELLED")) {
                field.value
            } else {
                val current = StateBoardEngine.numericValue(field.type, field.value)
                val value = StateBoardEngine.addDecimals(current, rule.delta.toBigDecimal())
                writeNumeric(field, value, rule.minValue, rule.maxValue)
            }
        }
        is StoryStateRule.ThresholdLabel -> {
            val source = sources.single().number()
            val label = rule.bands.firstOrNull { source <= it.maxInclusive.toBigDecimal() }?.label ?: rule.fallbackLabel
            label?.let(::JsonPrimitive) ?: field.value
        }
        is StoryStateRule.LinearSum -> {
            var total = rule.bias.toBigDecimal()
            for ((index, term) in rule.terms.withIndex()) {
                val product = StateBoardEngine.multiplyDecimals(sources[index].number(), term.weight.toBigDecimal())
                total = StateBoardEngine.addDecimals(total, product)
            }
            writeNumeric(field, total, rule.minValue, rule.maxValue)
        }
    }

    private fun ResolvedField.number() = StateBoardEngine.numericValue(field.type, field.value)

    private fun writeNumeric(field: StateField, value: BigDecimal, min: Double?, max: Double?): JsonElement {
        val limit = StateBoardEngine.maxNumber
        val clamped = value.coerceIn(min?.toBigDecimal() ?: limit.negate(), max?.toBigDecimal() ?: limit)
        return StateBoardEngine.withNumericValue(field.type, field.value, clamped)
    }

    private fun summarize(changes: List<StoryStateRuleAppliedChange>, includeRuleName: Boolean) =
        changes.joinToString("\n") { change ->
            val label = JsonPrimitive(change.label).toString()
            val ruleName = if (includeRuleName) "（${JsonPrimitive(change.ruleName)}）" else ""
            "- $label$ruleName：${change.before} → ${change.after}"
        }

    private val numericTypes = setOf("number", "meter", "clock")
    private val linearTargetTypes = setOf("number", "meter")
    private val defaultSecretAudience = listOf("GM")
}
