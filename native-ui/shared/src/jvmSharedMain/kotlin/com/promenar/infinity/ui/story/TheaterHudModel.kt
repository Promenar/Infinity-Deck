package com.promenar.infinity.ui.story

import com.promenar.infinity.data.state.StateBoardEngine
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.STORY_PLAYER_OWNER_ID
import com.promenar.infinity.data.story.state.StoryProjectedField
import com.promenar.infinity.data.story.state.StoryProjectedPartition
import com.promenar.infinity.data.story.state.StoryProjectedStateBoard
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val HUD_SLOTS = 3
private const val HUD_TEXT_LIMIT = 8

internal data class TheaterHudMetric(
    val id: String,
    val label: String,
    val text: String,
    val ratio: Float?,
    val source: String? = null,
    val isActor: Boolean = false,
    val type: String = "number",
)

/** 只读当前视角的投影。角色卡还需与当前分支的参与者相交，缺少名单时仅保留共享和主角。 */
internal fun theaterHudMetrics(
    board: StoryProjectedStateBoard,
    participants: List<SessionParticipantEntity> = emptyList(),
): List<TheaterHudMetric> {
    val metrics = mutableListOf<TheaterHudMetric>()
    fun collect(partition: StoryProjectedPartition, prefix: String, actor: String? = null) {
        val counts = partition.fields.groupingBy { it.id }.eachCount()
        val source = actor ?: partition.title
        for (field in partition.fields) {
            if (field.id.isBlank() || counts[field.id] != 1 || field.label.isBlank()) continue
            val (text, ratio) = field.hudReading() ?: continue
            metrics += TheaterHudMetric(
                id = prefix + field.id,
                label = field.label.trim(),
                text = text,
                ratio = ratio,
                source = source.trim().takeIf { it.isNotEmpty() },
                isActor = actor != null,
                type = field.type,
            )
        }
    }

    collect(board.shared, "shared:")
    val cardCounts = board.cards.groupingBy { it.id }.eachCount()
    val cards = board.cards.filter { it.id.isNotBlank() && it.ownerId.isNotBlank() && cardCounts[it.id] == 1 }
    cards.singleOrNull { it.id == STORY_PLAYER_CARD_ID && it.ownerId == STORY_PLAYER_OWNER_ID }?.let {
        collect(it.partition, "player:")
    }
    if (participants.isNotEmpty()) {
        val seats = participants.associateBy { it.id }
        for (card in visibleBranchActorStateCards(cards, participants)) {
            val name = seats[card.ownerId]?.displayName?.takeIf { it.isNotBlank() } ?: card.partition.title
            // 长度前缀让卡片或席位标识中可能存在的分隔符也能无歧义地区分。
            val prefix = "card:${card.id.length}:${card.id}:${card.ownerId.length}:${card.ownerId}:"
            collect(card.partition, prefix, name)
        }
    }
    // 稳定排序保留相同类型的分区顺序与用户在状态面板中的排列。
    return metrics.sortedWith(compareBy<TheaterHudMetric> { it.isActor }.thenBy {
        when (it.type) {
            "meter", "clock" -> 0
            "number" -> 1
            else -> 2
        }
    })
}

private fun StoryProjectedField.hudReading(): Pair<String, Float?>? {
    if (type == "text") {
        val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim() ?: return null
        if (text.isEmpty() || text.codePointCount(0, text.length) > HUD_TEXT_LIMIT ||
            text.any { it.isISOControl() || it in "\u2028\u2029{}[]" } ||
            text.equals("NaN", ignoreCase = true) || text.equals("Infinity", ignoreCase = true)
        ) return null
        return text to null
    }
    if (type !in setOf("meter", "clock", "number")) return null

    // 与状态板共用数值范围、进度边界和时钟状态校验。非法输入不给默认值。
    val normalized = try {
        StateBoardEngine.normalizedValue(type, value)
    } catch (_: IllegalArgumentException) {
        return null
    }
    val suffix = unit.orEmpty().trimEnd()
    if (suffix.length > StateBoardEngine.MAX_UNIT || suffix.any { it.isISOControl() }) return null
    if (type == "number") {
        val scalar = (normalized as JsonPrimitive).hudDecimal() ?: return null
        return scalar.toPlainString() + suffix to null
    }

    val progress = normalized as JsonObject
    if (progress["status"] == JsonPrimitive("CANCELLED")) return null
    val current = (progress["current"] as JsonPrimitive).hudDecimal() ?: return null
    val maximum = (progress["max"] as JsonPrimitive).hudDecimal() ?: return null
    val fraction = current.divide(maximum, MathContext.DECIMAL64)
    val text = when {
        type == "clock" -> "${current.toPlainString()}/${maximum.toPlainString()}"
        suffix.isNotBlank() -> current.toPlainString() + suffix
        else -> fraction.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toPlainString() + "%"
    }
    return text to fraction.toFloat()
}

/** 限制展开长度，避免极端指数把一个短 JSON 数字扩成巨型字符串。 */
private fun JsonPrimitive.hudDecimal(): BigDecimal? =
    content.toBigDecimalOrNull()?.stripTrailingZeros()?.takeIf { it.scale() <= 12 && it.precision() <= 16 }

/** 自动只取共享和主角。显式选择按原槽顺序解析，失效或关闭的槽位不会被其他字段填补。 */
internal fun selectTheaterHud(metrics: List<TheaterHudMetric>, pins: List<String>?): List<TheaterHudMetric> {
    if (pins == null) return metrics.asSequence().filterNot { it.isActor }.take(HUD_SLOTS).toList()
    return pins.take(HUD_SLOTS).filter { it.isNotBlank() }.distinct().mapNotNull { id ->
        metrics.singleOrNull { it.id == id }
    }
}

internal fun normalizedTheaterHudSlots(pins: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    return List(HUD_SLOTS) { i ->
        pins.getOrNull(i)?.takeIf { it.isNotBlank() && seen.add(it) }.orEmpty()
    }
}

internal fun pinTheaterHud(pins: List<String>, slot: Int, id: String): List<String> {
    val slots = normalizedTheaterHudSlots(pins).toMutableList()
    if (slot !in slots.indices) return slots
    val previous = slots.indexOf(id)
    if (id.isNotBlank() && previous >= 0) slots[previous] = slots[slot]
    slots[slot] = id.takeIf { it.isNotBlank() }.orEmpty()
    return slots
}
