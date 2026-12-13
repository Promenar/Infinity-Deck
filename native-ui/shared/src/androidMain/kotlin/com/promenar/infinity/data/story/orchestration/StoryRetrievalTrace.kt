package com.promenar.infinity.data.story.orchestration

import kotlinx.serialization.Serializable

@Serializable
enum class StoryRetrievalStatus { OK, DEGRADED, FAILED }

@Serializable
enum class StoryExternalStatus { READY, EMPTY, SOURCE_UNAVAILABLE, CUTOFF_INVALID, LEXICAL_ONLY, STALE_CONTEXT }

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
    val externalStatus: StoryExternalStatus? = null,
    val externalGraphHitCount: Int = 0,
    val backstageHitCount: Int? = null,
)

@Serializable
internal data class StoryRetrievalTraceViews(
    val publicTrace: StoryRetrievalTrace,
    val directorTrace: StoryRetrievalTrace,
)

internal fun StoryRetrievalTrace.forExternalViewer(enabled: Boolean, backstage: Boolean): StoryRetrievalTrace =
    if (!enabled) copy(externalEnabled = false, externalHitCount = 0, externalGraphHitCount = 0,
        externalStatus = null, backstageHitCount = null)
    else if (!backstage) copy(backstageHitCount = null)
    else this
