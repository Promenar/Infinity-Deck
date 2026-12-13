package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import org.junit.Assert.*
import org.junit.Test

class StoryContextBudgetResolverTest {
    @Test fun `旧预设共享同一物理窗口且动态召回不能挤占常驻预算`() {
        for (preset in StoryContextBudgetPreset.entries) {
            val result = StoryContextBudgetResolver.resolve(128_000, preset, externalKnowledgeEnabled = true)
            assertEquals(96_000, result.loreAvailableTokens)
            assertEquals(96_000, result.semanticTokenBudget)
            assertEquals(96_000, result.externalTokenBudget)
            assertEquals(0, StoryContextBudgetResolver.resolve(128_000, preset, false).semanticTokenBudget)
        }
        assertEquals(0, StoryContextBudgetResolver.resolve(4096, externalKnowledgeEnabled = true).externalTokenBudget)
        assertEquals(4096, StoryContextBudgetResolver.resolve(8192).loreAvailableTokens)
        assertEquals(96_000, StoryContextBudgetResolver.resolve(null).loreAvailableTokens)
        assertEquals(750_000, StoryContextBudgetResolver.resolve(1_000_000).loreAvailableTokens)
    }
}
