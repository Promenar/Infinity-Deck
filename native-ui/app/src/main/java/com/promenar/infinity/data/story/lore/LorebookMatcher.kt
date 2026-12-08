package com.promenar.infinity.data.story.lore

import java.text.Normalizer
import java.util.Locale

data class LorebookBudget(
    val availableTokens: Int,
    val semanticTokenBudget: Int,
    val semanticThreshold: Double = 0.75,
    val defaultScanDepth: Int = 8,
) {
    init {
        require(availableTokens >= 0 && semanticTokenBudget >= 0 && defaultScanDepth >= 0) { "世界书预算和扫描深度须为非负数。" }
        require(semanticThreshold in -1.0..1.0) { "余弦阈值须在 -1 到 1 之间。" }
    }
}

enum class LoreHitReason { CONSTANT, KEYWORD, SEMANTIC }
data class LorebookHit(val entry: LorebookEntry, val reason: LoreHitReason, val tokens: Int, val similarity: Double? = null)
data class LoreBudgetOverflow(val requiredTokens: Long, val availableTokens: Int)
data class LorebookMatch(
    val byPosition: Map<LoreInsertionPosition, List<LorebookHit>>,
    val hits: List<LorebookHit>,
    val usedTokens: Int,
    val overflow: LoreBudgetOverflow? = null,
    val candidateCount: Int = 0,
    val constantHitCount: Int = 0,
    val keywordHitCount: Int = 0,
    val semanticHitCount: Int = 0,
    val trimmedCount: Int = 0,
    val availableTokens: Int = 0,
    val degraded: Boolean = trimmedCount > 0,
    internal val semanticCandidates: List<LorebookHit> = emptyList(),
)

object LorebookMatcher {
    private val order = compareByDescending<LorebookEntry> { it.priority }
        .thenBy { it.insertionOrder }.thenBy { it.bindOrder }.thenBy { it.id }

    /** 映射形式适用于 ID 唯一的候选；不同绑定使用相同 ID 时，交由逐词条的重载提供分数。 */
    fun match(
        visibleEntries: List<LorebookEntry>,
        visibleRecentMessages: List<String>,
        semanticScores: Map<String, Double> = emptyMap(),
        budget: LorebookBudget,
        estimateTokens: (String) -> Int,
    ): LorebookMatch {
        val ambiguousIds = if (semanticScores.isEmpty()) emptySet() else visibleEntries.asSequence()
            .filter { it.enabled && it.id in semanticScores }
            .groupBy { it.id }.filterValues { group -> group.any { it.bindOrder != group.first().bindOrder } }.keys
        return match(visibleEntries, visibleRecentMessages, { entry ->
            semanticScores[entry.id].takeUnless { entry.id in ambiguousIds }
        }, budget, estimateTokens)
    }

    /** 调用方须先筛除词条和消息中的未授权数据。消息按从旧到新排列。 */
    fun match(
        visibleEntries: List<LorebookEntry>,
        visibleRecentMessages: List<String>,
        semanticScore: (LorebookEntry) -> Double?,
        budget: LorebookBudget,
        estimateTokens: (String) -> Int,
    ): LorebookMatch = match(visibleEntries, visibleRecentMessages, semanticScore, budget, estimateTokens, false)

    internal fun matchForSharedRecall(
        visibleEntries: List<LorebookEntry>,
        visibleRecentMessages: List<String>,
        semanticScore: (LorebookEntry) -> Double?,
        budget: LorebookBudget,
        estimateTokens: (String) -> Int,
    ): LorebookMatch = match(visibleEntries, visibleRecentMessages, semanticScore, budget, estimateTokens, true)

    private fun match(
        visibleEntries: List<LorebookEntry>,
        visibleRecentMessages: List<String>,
        semanticScore: (LorebookEntry) -> Double?,
        budget: LorebookBudget,
        estimateTokens: (String) -> Int,
        deferSemantic: Boolean,
    ): LorebookMatch {
        val entries = visibleEntries.filter { it.enabled }.sortedWith(order).distinctBy { it.bindingKey }
        val depth = entries.asSequence().filter { !it.constant }
            .maxOfOrNull { it.scanDepth ?: budget.defaultScanDepth }?.coerceAtLeast(0) ?: 0
        val normalized = visibleRecentMessages.takeLast(depth).map { Normalizer.normalize(it, Normalizer.Form.NFKC) }
        val folded by lazy { normalized.map { it.lowercase(Locale.ROOT) } }
        val mandatory = mutableListOf<LorebookHit>()
        val added = mutableSetOf<Pair<Int, String>>()

        fun hit(entry: LorebookEntry, reason: LoreHitReason, similarity: Double? = null): LorebookHit {
            val tokens = estimateTokens(entry.content)
            require(tokens >= 0) { "世界书 token 估算须为非负数。" }
            return LorebookHit(entry, reason, tokens, similarity)
        }

        entries.filter { it.constant }.forEach { mandatory += hit(it, LoreHitReason.CONSTANT) }
        entries.filterNot { it.constant }.forEach { entry ->
            val messages = if (entry.caseSensitive) normalized else folded
            if (matches(entry, messages.takeLast((entry.scanDepth ?: budget.defaultScanDepth).coerceAtLeast(0)))) {
                mandatory += hit(entry, LoreHitReason.KEYWORD)
            }
        }
        mandatory.mapTo(added) { it.entry.bindingKey }
        val required = mandatory.sumOf { it.tokens.toLong() }
        val hits = mutableListOf<LorebookHit>()
        var used = 0
        var trimmed = 0
        for (candidate in mandatory) {
            if (candidate.tokens > budget.availableTokens - used) {
                trimmed++
                continue
            }
            hits += candidate
            used += candidate.tokens
        }
        val semantic = if (budget.semanticTokenBudget == 0) emptyList() else entries.mapNotNull { entry ->
            if (entry.bindingKey in added) return@mapNotNull null
            val score = semanticScore(entry) ?: return@mapNotNull null
            if (score in budget.semanticThreshold..1.0) entry to score else null
        }.sortedWith(compareByDescending<Pair<LorebookEntry, Double>> { it.second }.thenComparator { a, b ->
            order.compare(a.first, b.first)
        })
        var semanticLeft = minOf(budget.semanticTokenBudget, budget.availableTokens - used)
        val candidates = semantic.map { (entry, score) -> hit(entry, LoreHitReason.SEMANTIC, score) }
        for (candidate in if (deferSemantic) emptyList() else candidates) {
            if (candidate.tokens > semanticLeft) {
                trimmed++
                continue
            }
            hits += candidate
            used += candidate.tokens
            semanticLeft -= candidate.tokens
        }
        return LorebookMatch(
            hits.groupBy { it.entry.insertionPosition }, hits, used,
            LoreBudgetOverflow(required, budget.availableTokens).takeIf { required > budget.availableTokens },
            mandatory.size + semantic.size, hits.count { it.reason == LoreHitReason.CONSTANT },
            hits.count { it.reason == LoreHitReason.KEYWORD }, hits.count { it.reason == LoreHitReason.SEMANTIC },
            trimmed, budget.availableTokens, semanticCandidates = candidates.takeIf { deferSemantic }.orEmpty(),
        )
    }

    private fun matches(entry: LorebookEntry, messages: List<String>): Boolean {
        if (messages.isEmpty()) return false
        fun present(rawKey: String): Boolean {
            val normalized = Normalizer.normalize(rawKey, Normalizer.Form.NFKC)
            val key = if (entry.caseSensitive) normalized else normalized.lowercase(Locale.ROOT)
            if (key.isBlank()) return false
            val literal = LiteralKeyword(key, entry.matchWholeWords)
            return messages.any(literal::matches)
        }
        if (entry.primaryKeys.none(::present)) return false
        if (!entry.selective || entry.secondaryKeys.isEmpty()) return true
        return when (entry.secondaryLogic) {
            SecondaryLogic.AND_ANY -> entry.secondaryKeys.any(::present)
            SecondaryLogic.NOT_ALL -> !entry.secondaryKeys.all(::present)
            SecondaryLogic.NOT_ANY -> entry.secondaryKeys.none(::present)
            SecondaryLogic.AND_ALL -> entry.secondaryKeys.all(::present)
        }
    }

    private val LorebookEntry.bindingKey get() = bindOrder to id

    /** 预计算前缀重叠，长关键词和重复文本也只需线性扫描。 */
    private class LiteralKeyword(private val key: String, private val wholeWords: Boolean) {
        private val prefix = IntArray(key.length)
        init {
            var matched = 0
            for (index in 1 until key.length) {
                matched = advance(matched, key[index])
                prefix[index] = matched
            }
        }

        fun matches(text: String): Boolean {
            var matched = 0
            for (index in text.indices) {
                matched = advance(matched, text[index])
                if (matched != key.length) continue
                if (!wholeWords) return true
                val start = index + 1 - key.length
                val end = index + 1
                if ((start == 0 || !isWord(text.codePointBefore(start))) &&
                    (end == text.length || !isWord(text.codePointAt(end)))) return true
                matched = prefix[matched - 1]
            }
            return false
        }

        private fun advance(previous: Int, next: Char): Int {
            var matched = previous
            while (matched > 0 && key[matched] != next) matched = prefix[matched - 1]
            return if (key[matched] == next) matched + 1 else matched
        }
    }

    private fun isWord(codePoint: Int): Boolean = Character.isLetterOrDigit(codePoint) || when (Character.getType(codePoint)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(), Character.CONNECTOR_PUNCTUATION.toInt(),
        Character.LETTER_NUMBER.toInt(), Character.OTHER_NUMBER.toInt() -> true
        else -> false
    }
}
