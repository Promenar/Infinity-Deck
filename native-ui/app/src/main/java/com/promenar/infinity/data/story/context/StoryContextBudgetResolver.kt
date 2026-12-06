package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import com.promenar.infinity.data.story.lore.LorebookBudget

data class StoryContextBudgetSummary(
    val modelContextLength: Int,
    val loreAvailableTokens: Int,
    val semanticTokenBudget: Int,
    val externalTokenBudget: Int = 0,
) {
    fun toLorebookBudget() = LorebookBudget(loreAvailableTokens, semanticTokenBudget)
}

object StoryContextBudgetResolver {
    fun resolve(
        modelContextLength: Int?,
        preset: StoryContextBudgetPreset = StoryContextBudgetPreset.AUTO,
        ragEnabled: Boolean = true,
        externalKnowledgeEnabled: Boolean = false,
    ): StoryContextBudgetSummary {
        val length = modelContextLength?.takeIf { it > 0 } ?: 128_000
        // 为基础提示、最近发言和回复合计预留至少 4608 token，大窗口保留三成。
        val available = (length - maxOf(4608, (length * 0.30).toInt())).coerceAtLeast(0)
        val (ratio, cap) = when (preset) {
            StoryContextBudgetPreset.COMPACT -> 0.20 to 4_000
            StoryContextBudgetPreset.AUTO -> 0.30 to 16_000
            StoryContextBudgetPreset.DEEP -> 0.45 to 40_000
        }
        val lore = minOf(cap, (available * ratio).toInt())
        val external = if (externalKnowledgeEnabled) {
            val (externalRatio, externalCap) = when (preset) {
                StoryContextBudgetPreset.COMPACT -> 0.025 to 500
                StoryContextBudgetPreset.AUTO -> 0.05 to 2_400
                StoryContextBudgetPreset.DEEP -> 0.075 to 6_000
            }
            minOf(externalCap, (length * externalRatio).toInt(), available - lore)
        } else 0
        return StoryContextBudgetSummary(length, lore, if (ragEnabled) lore / 4 else 0, external)
    }
}
