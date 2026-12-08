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
    @Suppress("UNUSED_PARAMETER")
    fun resolve(
        modelContextLength: Int?,
        preset: StoryContextBudgetPreset = StoryContextBudgetPreset.AUTO,
        ragEnabled: Boolean = true,
        externalKnowledgeEnabled: Boolean = false,
    ): StoryContextBudgetSummary {
        val length = modelContextLength?.takeIf { it > 0 } ?: 128_000
        val available = (length - maxOf(4096, length / 4)).coerceAtLeast(0)
        return StoryContextBudgetSummary(length, available, if (ragEnabled) available else 0,
            if (externalKnowledgeEnabled) available else 0)
    }
}
