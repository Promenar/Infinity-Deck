package com.promenar.infinity.ui.story

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.context.StoryDiceLogItem
import com.promenar.infinity.data.story.relation.STORY_RELATION_PLAYER_ID
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.state.StoryStateFieldRef
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateRule
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import java.math.BigDecimal
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

internal enum class TheaterStateSubTab { BOARD, DICE, BOOKMARKS }

internal enum class TheaterDiceFilter { ALL, PUBLIC, SECRET, CRITICAL }

internal data class TheaterInventoryItemUi(
    val name: String,
    val qty: Double,
    val note: String? = null,
)

internal data class TheaterClockValueUi(
    val current: Double,
    val max: Double,
    val status: String,
    val deadline: String? = null,
    val onTrigger: String? = null,
) {
    val isCancelled: Boolean get() = status == "CANCELLED"
    val isTriggered: Boolean get() = !isCancelled && (status == "TRIGGERED" || current >= max)
    val ratio: Float get() = if (max > 0.0) (current / max).toFloat().coerceIn(0f, 1f) else 0f
    val discreteSegmentCount: Int? get() = max.toInt().takeIf {
        max % 1.0 == 0.0 && it in 1..MAX_DISCRETE_CLOCK_SEGMENTS
    }

    companion object {
        const val MAX_DISCRETE_CLOCK_SEGMENTS = 12
    }
}

internal data class TheaterRuleFieldOption(
    val ref: StoryStateFieldRef,
    val ownerLabel: String,
    val fieldLabel: String,
    val fieldType: String,
    val bucket: TheaterStateFieldBucket,
    val ownerId: String?,
) {
    val isNumericSource: Boolean get() = fieldType in setOf("number", "meter", "clock")
    val isDeltaTarget: Boolean get() = fieldType in setOf("number", "meter", "clock")
    val isTextTarget: Boolean get() = fieldType == "text"
}

internal data class TheaterTimelineDicePresentation(
    val expression: String,
    val total: Long?,
    val dc: Long?,
    val skillValue: Long?,
    val success: Boolean?,
    val critical: String?,
    val isSecret: Boolean,
    val reason: String?,
    val formulaText: String,
    val thresholdText: String?,
)

internal data class TheaterRelationActorOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val avatarPath: String? = null,
    val avatarColor: String? = null,
    val isPresent: Boolean = true,
)

internal data class TheaterPortraitSlotEntry(
    val mood: StoryMood?,
    val asset: StoryPortraitAsset?,
)

internal data class TheaterLightboxPortraitSlot(
    val key: String,
    val mood: StoryMood?,
    val asset: StoryPortraitAsset,
)

internal data class TheaterLightboxPortraitDeck(
    val slots: List<TheaterLightboxPortraitSlot>,
    val isRoomOverride: Boolean,
)

internal const val THEATER_RELATION_MATRIX_MAX_ACTORS = 6
internal const val LIGHTBOX_DEFAULT_SLOT_KEY = "__default__"

internal val THEATER_PORTRAIT_OVERRIDE_SLOTS: List<StoryMood?> = listOf(
    null,
    StoryMood.NEUTRAL,
    StoryMood.HAPPY,
    StoryMood.SURPRISED,
    StoryMood.SERIOUS,
    StoryMood.SAD,
    StoryMood.ANGRY,
    StoryMood.NERVOUS,
)

private val evolutionJson = Json { ignoreUnknownKeys = true }

internal fun formatEvolutionNumber(value: Double): String {
    if (!value.isFinite()) return "0"
    val stripped = BigDecimal.valueOf(value).stripTrailingZeros()
    return if (stripped.scale() <= 0) stripped.toPlainString() else stripped.toPlainString()
}

internal fun parseInventoryItems(value: JsonElement): List<TheaterInventoryItemUi> {
    val array = value as? JsonArray ?: return emptyList()
    return array.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val name = (obj["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
        if (name.isEmpty()) return@mapNotNull null
        val qty = (obj["qty"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
        val note = (obj["note"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
        TheaterInventoryItemUi(name = name, qty = qty, note = note)
    }
}

internal fun buildInventoryJson(items: List<TheaterInventoryItemUi>): JsonArray = JsonArray(
    items.mapNotNull { item ->
        val cleanName = item.name.trim().take(StateBoardEngine.MAX_INVENTORY_NAME)
        if (cleanName.isEmpty() || !item.qty.isFinite() || item.qty <= 0.0) return@mapNotNull null
        val cleanNote = item.note?.trim()?.take(StateBoardEngine.MAX_INVENTORY_NOTE)?.takeIf(String::isNotEmpty)
        buildJsonObject {
            put("name", cleanName)
            put("qty", evolutionNumericPrimitive(item.qty))
            if (cleanNote != null) put("note", cleanNote)
        }
    }.distinctBy { it["name"]?.jsonPrimitive?.content }.take(StateBoardEngine.MAX_INVENTORY_ITEMS),
)

internal fun formatInventoryQty(qty: Double): String = "×${formatEvolutionNumber(qty)}"

internal fun formatInventoryCompactSummary(items: List<TheaterInventoryItemUi>): String =
    items.joinToString("、") { "${it.name} ${formatInventoryQty(it.qty)}" }

internal fun parseClockValue(value: JsonElement): TheaterClockValueUi? {
    val obj = value as? JsonObject ?: return null
    val current = (obj["current"] as? JsonPrimitive)?.doubleOrNull?.takeIf(Double::isFinite) ?: return null
    val max = (obj["max"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val rawStatus = (obj["status"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
    val status = when (rawStatus) {
        "CANCELLED" -> "CANCELLED"
        "TRIGGERED" -> "TRIGGERED"
        else -> if (current >= max) "TRIGGERED" else "ACTIVE"
    }
    val deadline = (obj["deadline"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
    val onTrigger = (obj["on_trigger"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf(String::isNotEmpty)
    return TheaterClockValueUi(
        current = current.coerceIn(0.0, max),
        max = max,
        status = status,
        deadline = deadline,
        onTrigger = onTrigger,
    )
}

internal fun buildClockJson(
    current: Double,
    max: Double,
    status: String = "ACTIVE",
    deadline: String? = null,
    onTrigger: String? = null,
): JsonObject {
    val safeMax = max.takeIf { it.isFinite() && it > 0.0 } ?: 4.0
    val safeCurrent = current.takeIf(Double::isFinite)?.coerceIn(0.0, safeMax) ?: 0.0
    val resolvedStatus = when (status) {
        "CANCELLED" -> "CANCELLED"
        "TRIGGERED" -> "TRIGGERED"
        else -> if (safeCurrent >= safeMax) "TRIGGERED" else "ACTIVE"
    }
    val cleanDeadline = deadline?.trim()?.take(StateBoardEngine.MAX_CLOCK_DEADLINE)?.takeIf(String::isNotEmpty)
    val cleanTrigger = onTrigger?.trim()?.take(StateBoardEngine.MAX_CLOCK_ON_TRIGGER)?.takeIf(String::isNotEmpty)
    return buildJsonObject {
        put("current", evolutionNumericPrimitive(safeCurrent))
        put("max", evolutionNumericPrimitive(safeMax))
        put("status", resolvedStatus)
        if (cleanDeadline != null) put("deadline", cleanDeadline)
        if (cleanTrigger != null) put("on_trigger", cleanTrigger)
    }
}

internal fun formatClockCompactSummary(clock: TheaterClockValueUi): String =
    "${formatEvolutionNumber(clock.current)} / ${formatEvolutionNumber(clock.max)}"

internal fun formatDiceThreshold(dc: Long?, skillValue: Long?): String? = when {
    dc != null -> "DC $dc"
    skillValue != null -> "≤ $skillValue"
    else -> null
}

internal fun formatDiceFormula(expression: String, total: Long?): String = buildString {
    append(expression.ifBlank { "d20" })
    if (total != null) append(" = $total")
}

internal fun parseTimelineDiceRoll(roll: StoryDiceRollEntity): TheaterTimelineDicePresentation {
    val parsed = runCatching { evolutionJson.parseToJsonElement(roll.resultJson).jsonObject }.getOrNull()
    val input = runCatching { evolutionJson.parseToJsonElement(roll.inputJson).jsonObject }.getOrNull()
    val expression = parsed?.get("expression")?.jsonPrimitive?.contentOrNull
        ?: input?.get("expression")?.jsonPrimitive?.contentOrNull
        ?: "d20"
    val total = parsed?.get("total")?.jsonPrimitive?.longOrNull
        ?: parsed?.get("selected")?.jsonObject?.get("total")?.jsonPrimitive?.longOrNull
    val dc = parsed?.get("dc")?.jsonPrimitive?.longOrNull ?: input?.get("dc")?.jsonPrimitive?.longOrNull
    val skillValue = parsed?.get("skillValue")?.jsonPrimitive?.longOrNull
        ?: parsed?.get("skill_value")?.jsonPrimitive?.longOrNull
        ?: input?.get("skill_value")?.jsonPrimitive?.longOrNull
    val success = parsed?.get("success")?.jsonPrimitive?.booleanOrNull
    val critical = parsed?.get("critical")?.jsonPrimitive?.contentOrNull
    val inputSecret = input?.get("secret")?.jsonPrimitive?.booleanOrNull == true
    val isSecret = inputSecret || roll.visibleToJson != null
    val reason = input?.get("reason")?.takeIf { it is JsonPrimitive && it.isString }?.jsonPrimitive?.content?.trim()
        ?.takeIf(String::isNotEmpty)
    val thresholdText = formatDiceThreshold(dc, skillValue)
    val formulaText = buildString {
        append(formatDiceFormula(expression, total))
        if (thresholdText != null) append(" $thresholdText")
    }
    return TheaterTimelineDicePresentation(
        expression = expression,
        total = total,
        dc = dc,
        skillValue = skillValue,
        success = success,
        critical = critical,
        isSecret = isSecret,
        reason = reason,
        formulaText = formulaText,
        thresholdText = thresholdText,
    )
}

internal fun filterDiceLog(
    items: List<StoryDiceLogItem>,
    filter: TheaterDiceFilter,
): List<StoryDiceLogItem> = when (filter) {
    TheaterDiceFilter.ALL -> items
    TheaterDiceFilter.PUBLIC -> items.filterNot { it.isSecret }
    TheaterDiceFilter.SECRET -> items.filter { it.isSecret }
    TheaterDiceFilter.CRITICAL -> items.filter { it.critical == "SUCCESS" || it.critical == "FAILURE" }
}

internal fun shouldUseRelationMatrix(actorCount: Int): Boolean =
    actorCount in 2..THEATER_RELATION_MATRIX_MAX_ACTORS

internal fun resolveRelationPair(
    edges: List<StoryRelationEdge>,
    fromId: String,
    toId: String,
): Pair<StoryRelationEdge?, StoryRelationEdge?> {
    val forward = edges.firstOrNull { it.fromId == fromId && it.toId == toId }
    val reverse = edges.firstOrNull { it.fromId == toId && it.toId == fromId }
    return forward to reverse
}

internal fun formatAttitudeScore(score: Int): String = if (score > 0) "+$score" else "$score"

internal fun allowedRelationVisibilities(
    fromId: String,
    isDirectorView: Boolean,
): List<StoryStateFieldVisibility> = if (fromId == STORY_RELATION_PLAYER_ID) {
    buildList {
        add(StoryStateFieldVisibility.PUBLIC)
        add(StoryStateFieldVisibility.PLAYER_PRIVATE)
        if (isDirectorView) add(StoryStateFieldVisibility.GM_ONLY)
    }
} else {
    buildList {
        add(StoryStateFieldVisibility.PUBLIC)
        add(StoryStateFieldVisibility.ACTOR_PLAYER)
        if (isDirectorView) {
            add(StoryStateFieldVisibility.ACTOR_SECRET)
            add(StoryStateFieldVisibility.GM_ONLY)
        }
    }
}

internal fun collectRuleFieldOptions(
    stateBoard: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity>,
    sharedTitle: String,
    playerCardTitle: String,
    isDirectorView: Boolean,
): List<TheaterRuleFieldOption> {
    val visibleParticipants = visibleBranchStateParticipants(participants)
    val participantsById = visibleParticipants.associateBy { it.id }
    val visibleCards = buildList {
        stateBoard.cards.firstOrNull { it.ownerId == STORY_PLAYER_OWNER_ID }?.let(::add)
        addAll(visibleBranchActorStateCards(stateBoard.cards, visibleParticipants))
    }
    return buildList {
        stateBoard.shared.fields.forEach { field ->
            add(
                TheaterRuleFieldOption(
                    ref = StoryStateFieldRef(StoryStateTarget.Shared, field.key, field.id),
                    ownerLabel = sharedTitle,
                    fieldLabel = field.label,
                    fieldType = field.type,
                    bucket = classifyProjectedStateField(field, cardOwnerId = null, isDirectorView = isDirectorView),
                    ownerId = null,
                ),
            )
        }
        visibleCards.forEach { card ->
            val ownerLabel = if (card.ownerId == STORY_PLAYER_OWNER_ID) {
                playerCardTitle
            } else {
                participantsById[card.ownerId]?.displayName ?: card.partition.title
            }
            val target = StoryStateTarget.Card(card.ownerId)
            card.partition.fields.forEach { field ->
                add(
                    TheaterRuleFieldOption(
                        ref = StoryStateFieldRef(target, field.key, field.id),
                        ownerLabel = ownerLabel,
                        fieldLabel = field.label,
                        fieldType = field.type,
                        bucket = classifyProjectedStateField(field, cardOwnerId = card.ownerId, isDirectorView = isDirectorView),
                        ownerId = card.ownerId,
                    ),
                )
            }
        }
    }
}

internal fun resolveRuleFieldOption(
    ref: StoryStateFieldRef,
    options: List<TheaterRuleFieldOption>,
): TheaterRuleFieldOption? = options.firstOrNull { option ->
    option.ref.target == ref.target && (
        (ref.fieldId != null && option.ref.fieldId == ref.fieldId) ||
            option.ref.key == ref.key
        )
}

internal fun canRuleTargetDeriveFromSource(
    target: TheaterRuleFieldOption,
    source: TheaterRuleFieldOption,
): Boolean {
    if (source.bucket == TheaterStateFieldBucket.PUBLIC) return true
    if (target.bucket == TheaterStateFieldBucket.PUBLIC) return false
    val sourceAudience = effectiveRuleAudience(source)
    val targetAudience = effectiveRuleAudience(target)
    return targetAudience.all { it in sourceAudience }
}

private fun effectiveRuleAudience(option: TheaterRuleFieldOption): Set<String> = when (option.bucket) {
    TheaterStateFieldBucket.PUBLIC -> emptySet()
    TheaterStateFieldBucket.GM_ONLY -> setOf("GM")
    TheaterStateFieldBucket.PLAYER_PRIVATE -> setOf("PLAYER", "GM")
    TheaterStateFieldBucket.ACTOR_SECRET -> setOfNotNull(option.ownerId, "GM")
    TheaterStateFieldBucket.ACTOR_PLAYER -> setOfNotNull(option.ownerId, "PLAYER", "GM")
}

internal fun formatMicroRuleFormula(
    rule: StoryStateRule,
    options: List<TheaterRuleFieldOption>,
): String {
    fun labelOf(ref: StoryStateFieldRef): String =
        resolveRuleFieldOption(ref, options)?.fieldLabel ?: ref.key

    return when (rule) {
        is StoryStateRule.PerPublicTurnDelta -> {
            val sign = if (rule.delta >= 0.0) "+" else ""
            "${labelOf(rule.target)} $sign${formatEvolutionNumber(rule.delta)}"
        }
        is StoryStateRule.ThresholdLabel -> {
            "${labelOf(rule.source)} → ${labelOf(rule.target)}"
        }
        is StoryStateRule.LinearSum -> {
            val rhs = buildList {
                rule.terms.forEach { term ->
                    val name = labelOf(term.source)
                    val termText = when {
                        term.weight == 1.0 -> name
                        term.weight == -1.0 -> "-$name"
                        else -> "${formatEvolutionNumber(term.weight)}×$name"
                    }
                    add(termText)
                }
                if (rule.bias != 0.0) {
                    add(formatEvolutionNumber(rule.bias))
                }
            }.joinToString(" + ").replace("+ -", "- ")
            "${labelOf(rule.target)} = ${rhs.ifEmpty { "0" }}"
        }
    }
}

internal fun buildRoomOverrideSlotEntries(
    overrideManifest: StoryPortraitManifest?,
): List<TheaterPortraitSlotEntry> = THEATER_PORTRAIT_OVERRIDE_SLOTS.map { mood ->
    val asset = if (mood == null) {
        overrideManifest?.default
    } else {
        overrideManifest?.expressions?.get(mood.key)
    }
    TheaterPortraitSlotEntry(mood = mood, asset = asset)
}

internal fun countConfiguredOverrideSlots(overrideManifest: StoryPortraitManifest?): Int =
    buildRoomOverrideSlotEntries(overrideManifest).count { it.asset != null }

/**
 * 构建灯箱立绘槽位序列：
 * 当房间存在任意立绘覆盖槽时，严格只展示房间覆盖包内可用槽位，绝不混入角色库其它服装图。
 */
internal fun buildLightboxPortraitDeck(
    libraryManifest: StoryPortraitManifest,
    overrideManifest: StoryPortraitManifest?,
): TheaterLightboxPortraitDeck {
    val activeOverride = overrideManifest?.takeIf { it.default != null || it.expressions.isNotEmpty() }
    if (activeOverride != null) {
        val slots = buildList {
            activeOverride.default?.let {
                add(TheaterLightboxPortraitSlot(LIGHTBOX_DEFAULT_SLOT_KEY, mood = null, asset = it))
            }
            StoryMood.entries.forEach { mood ->
                activeOverride.expressions[mood.key]?.let {
                    add(TheaterLightboxPortraitSlot(mood.key, mood = mood, asset = it))
                }
            }
        }
        return TheaterLightboxPortraitDeck(slots = slots, isRoomOverride = true)
    }
    val slots = buildList {
        val neutralAsset = libraryManifest.expressions[StoryMood.NEUTRAL.key] ?: libraryManifest.default
        if (neutralAsset != null) {
            add(TheaterLightboxPortraitSlot(StoryMood.NEUTRAL.key, mood = StoryMood.NEUTRAL, asset = neutralAsset))
        }
        StoryMood.entries.filter { it != StoryMood.NEUTRAL }.forEach { mood ->
            libraryManifest.expressions[mood.key]?.let {
                add(TheaterLightboxPortraitSlot(mood.key, mood = mood, asset = it))
            }
        }
    }
    return TheaterLightboxPortraitDeck(slots = slots, isRoomOverride = false)
}

internal fun resolveInitialLightboxSlotKey(
    deck: TheaterLightboxPortraitDeck,
    initialMood: String?,
): String? {
    if (deck.slots.isEmpty()) return null
    val normalized = initialMood?.trim()?.lowercase(Locale.ROOT)?.takeIf(String::isNotEmpty)
    if (normalized != null) {
        deck.slots.firstOrNull { it.key == normalized }?.let { return it.key }
    }
    if (deck.isRoomOverride) {
        deck.slots.firstOrNull { it.key == StoryMood.NEUTRAL.key }?.let { return it.key }
        deck.slots.firstOrNull { it.key == LIGHTBOX_DEFAULT_SLOT_KEY }?.let { return it.key }
    }
    return deck.slots.first().key
}

internal fun evolutionNumericPrimitive(value: Double): JsonPrimitive {
    val stripped = BigDecimal.valueOf(value).stripTrailingZeros()
    val plain = stripped.toPlainString()
    return evolutionJson.parseToJsonElement(plain).jsonPrimitive
}

internal fun storyRelationActorOptions(
    playerDisplayName: String,
    playerAvatarPath: String?,
    participants: List<SessionParticipantEntity>,
    playerSubtitle: String,
    presentLabel: String,
    absentLabel: String,
): List<TheaterRelationActorOption> = buildList {
    add(
        TheaterRelationActorOption(
            id = STORY_RELATION_PLAYER_ID,
            name = playerDisplayName.ifBlank { playerSubtitle },
            subtitle = playerSubtitle,
            avatarPath = playerAvatarPath,
            isPresent = true,
        ),
    )
    participants.filter { it.kind == "CHARACTER" }.forEach { seat ->
        val present = seat.presence == "PRESENT"
        add(
            TheaterRelationActorOption(
                id = seat.id,
                name = seat.displayName,
                subtitle = if (present) presentLabel else absentLabel,
                avatarPath = seat.avatarPath,
                isPresent = present,
            ),
        )
    }
}
