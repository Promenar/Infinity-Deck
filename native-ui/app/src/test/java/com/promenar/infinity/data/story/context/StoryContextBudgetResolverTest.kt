package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.story.catalog.StoryContextBudgetPreset
import org.junit.Assert.*
import org.junit.Test

class StoryContextBudgetResolverTest {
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
