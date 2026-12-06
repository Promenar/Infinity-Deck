package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import org.junit.Assert.*
import org.junit.Test

class StoryContextBudgetResolverTest {
    @Test fun `外部预算保留世界书额度并遵守三档上限`() {
        for ((preset, cap) in StoryContextBudgetPreset.entries.zip(listOf(500, 2400, 6000))) {
            val base = StoryContextBudgetResolver.resolve(128000, preset)
            val enabled = StoryContextBudgetResolver.resolve(128000, preset, externalKnowledgeEnabled = true)
            assertEquals(0, base.externalTokenBudget)
            assertEquals(cap, enabled.externalTokenBudget)
            assertEquals(base.loreAvailableTokens, enabled.loreAvailableTokens)
        }
        assertEquals(0, StoryContextBudgetResolver.resolve(4096, externalKnowledgeEnabled = true).externalTokenBudget)
    }

    @Test fun `按路由窗口和三档预算分配世界书及语义额度`() {
        for (preset in StoryContextBudgetPreset.entries) {
            val budgets = listOf(8192, 16384, 128000, 256000, 1000000).map { length ->
                val result = StoryContextBudgetResolver.resolve(length, preset, true)
                assertEquals(length, result.modelContextLength)
                assertEquals(result.loreAvailableTokens / 4, result.semanticTokenBudget)
                assertEquals(0, StoryContextBudgetResolver.resolve(length, preset, false).semanticTokenBudget)
                result.loreAvailableTokens
            }
            assertEquals(budgets.sorted(), budgets)
            assertTrue(budgets[0] < budgets[1] && budgets[1] < budgets[2])
            assertEquals(when (preset) {
                StoryContextBudgetPreset.COMPACT -> 4000
                StoryContextBudgetPreset.AUTO -> 16000
                StoryContextBudgetPreset.DEEP -> 40000
            }, budgets.last())
        }
        assertTrue(StoryContextBudgetResolver.resolve(8192).loreAvailableTokens in 900..1200)
        assertEquals(16000, StoryContextBudgetResolver.resolve(null).loreAvailableTokens)
    }
}
