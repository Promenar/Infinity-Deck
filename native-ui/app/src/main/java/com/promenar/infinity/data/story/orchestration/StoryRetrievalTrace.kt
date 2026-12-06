package com.promenar.infinity.data.story.orchestration

import kotlinx.serialization.Serializable

@Serializable
enum class StoryRetrievalStatus { OK, DEGRADED, FAILED }

@Serializable
data class StoryRetrievalTrace(
    val status: StoryRetrievalStatus = StoryRetrievalStatus.OK,
    val lorebookHitCount: Int = 0,
    val lorebookKeywordCount: Int = 0,
    val lorebookSemanticCount: Int = 0,
    val lorebookTrimmedCount: Int = 0,
    val lorebookUsedTokens: Int = 0,
    val lorebookBudgetTokens: Int = 0,
    val memoryHitCount: Int = 0,
    val memorySemanticUsed: Boolean = false,
    val graphEdgeCount: Int = 0,
    val graphNodeCount: Int = 0,
    val externalHitCount: Int = 0,
    val externalEnabled: Boolean = false,
    val ragEnabled: Boolean = true,
    val graphEnabled: Boolean = false,
    val reasonSummary: String? = null,
)

@Serializable
internal data class StoryRetrievalTraceViews(
    val publicTrace: StoryRetrievalTrace,
    val directorTrace: StoryRetrievalTrace,
)
