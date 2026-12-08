package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.model.KgPath
import com.promenar.infinity.data.story.external.StoryExternalResult
import com.promenar.infinity.data.story.external.StoryExternalSnippet
import com.promenar.infinity.data.story.external.referenceBlock
import com.promenar.infinity.data.story.lore.LorebookHit
import com.promenar.infinity.data.story.retrieval.StoryMemoryHit

internal data class StoryRecall(
    val lore: List<LorebookHit>,
    val memory: List<StoryMemoryHit>,
    val external: StoryExternalResult?,
)

/** 分数相同时按公开候选的固定来源和来源内次序裁决。 */
internal fun selectStoryRecall(
    topK: Int, tokens: Int, lore: List<LorebookHit>, memory: List<StoryMemoryHit>,
    external: StoryExternalResult?, estimate: (String) -> Int,
): StoryRecall {
    var externalBlockTokens = 0
    val chosenLore = mutableListOf<LorebookHit>()
    val chosenMemory = mutableListOf<StoryMemoryHit>()
    val snippets = mutableListOf<StoryExternalSnippet>()
    val backstageSnippets = mutableListOf<StoryExternalSnippet>()
    val paths = mutableListOf<KgPath>()
    val backstagePaths = mutableListOf<KgPath>()
    fun externalItem(add: () -> Unit, undo: () -> Unit): (Int) -> Int? = { remaining ->
        add()
        val total = estimate(referenceBlock(snippets, paths, false)) +
            estimate(referenceBlock(backstageSnippets, backstagePaths, true))
        val cost = (total - externalBlockTokens).coerceAtLeast(0)
        if (cost > remaining) {
            undo()
            null
        } else {
            externalBlockTokens = total
            cost
        }
    }
    val candidates = buildList {
        memory.forEach { hit -> add(Candidate(hit.score) { remaining ->
            val cost = estimate(hit.text + if (chosenMemory.isEmpty()) "## 剧场记忆\n\n" else "\n")
            cost.takeIf { it <= remaining }?.also { chosenMemory += hit }
        }) }
        external?.snippets.orEmpty().forEach { hit ->
            add(Candidate(hit.score, externalItem({ snippets += hit }, { snippets.removeAt(snippets.lastIndex) })))
        }
        external?.graphPaths.orEmpty().forEach { hit ->
            add(Candidate(hit.score, externalItem({ paths += hit }, { paths.removeAt(paths.lastIndex) })))
        }
        external?.backstageSnippets.orEmpty().forEach { hit ->
            add(Candidate(hit.score, externalItem({ backstageSnippets += hit }, { backstageSnippets.removeAt(backstageSnippets.lastIndex) })))
        }
        external?.backstageGraphPaths.orEmpty().forEach { hit ->
            add(Candidate(hit.score, externalItem({ backstagePaths += hit }, { backstagePaths.removeAt(backstagePaths.lastIndex) })))
        }
        lore.forEach { hit -> add(Candidate(hit.similarity ?: 0.0) { remaining ->
            hit.tokens.takeIf { it <= remaining }?.also { chosenLore += hit }
        }) }
    }
    var remaining = tokens
    candidates.filter { it.score.isFinite() }.sortedByDescending { it.score.coerceIn(0.0, 1.0) }
        .take(topK).forEach { candidate -> candidate.select(remaining)?.let { remaining -= it } }
    return StoryRecall(chosenLore, chosenMemory,
        external?.copy(snippets = snippets, graphPaths = paths, backstageSnippets = backstageSnippets, backstageGraphPaths = backstagePaths))
}

private data class Candidate(val score: Double, val select: (Int) -> Int?)
