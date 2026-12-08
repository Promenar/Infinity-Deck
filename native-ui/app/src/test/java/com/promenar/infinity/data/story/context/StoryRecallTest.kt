package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.story.external.StoryExternalSnippet
import com.promenar.infinity.data.story.lore.LoreHitReason
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.lore.LorebookHit
import com.promenar.infinity.data.story.orchestration.StoryExternalStatus
import com.promenar.infinity.data.story.retrieval.StoryMemoryHit
import org.junit.Assert.*
import org.junit.Test

class StoryRecallTest {
    @Test fun `跨来源分数按统一数量和剩余预算选择`() {
        val lore = LorebookHit(LorebookEntry(id = "lore", content = "语义文档"), LoreHitReason.SEMANTIC, 4, 0.85)
        val memory = StoryMemoryHit("历史记录", 0.9, true)
        val external = StoryExternalResult(StoryExternalStatus.READY,
            snippets = listOf(StoryExternalSnippet("doc", "设定", score = 0.95)))
        val selected = selectStoryRecall(2, 1000, listOf(lore), listOf(memory), external, String::length)
        assertEquals(listOf(memory), selected.memory)
        assertEquals(external.snippets, selected.external!!.snippets)
        assertTrue(selected.lore.isEmpty())
        val tight = selectStoryRecall(3, 4, listOf(lore), listOf(memory), external, String::length)
        assertEquals(listOf(lore), tight.lore)
        assertTrue(tight.memory.isEmpty())
        assertTrue(tight.external!!.snippets.isEmpty())
        val disabled = selectStoryRecall(0, 1000, listOf(lore), listOf(memory), external, String::length)
        assertTrue(disabled.lore.isEmpty() && disabled.memory.isEmpty() && disabled.external!!.snippets.isEmpty())
    }
}
