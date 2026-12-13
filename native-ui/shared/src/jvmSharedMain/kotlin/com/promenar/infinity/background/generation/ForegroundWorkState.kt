package com.promenar.infinity.background.generation

import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.subagent.SubagentRun
import com.promenar.infinity.domain.generation.GenerationTaskSnapshot

internal data class ForegroundWorkState(
    val generations: List<GenerationTaskSnapshot>,
    val subagentCount: Int,
    val theater: TheaterForegroundWork? = null,
) {
    val isEmpty: Boolean get() = generations.isEmpty() && subagentCount == 0 && theater == null
}

internal data class TheaterForegroundWork(val runId: String, val roomTitle: String?)

internal fun theaterForegroundWork(live: StoryOrchestratorLiveState): TheaterForegroundWork? =
    live.activeRunId?.let { TheaterForegroundWork(it, live.activeRoomTitle) }

internal fun reduceForegroundWork(
    sessions: Map<String, GenerationTaskSnapshot>,
    activeRuns: List<SubagentRun>,
    theater: TheaterForegroundWork? = null,
): ForegroundWorkState {
    val generations = when (val decision = reduceGenerationForeground(sessions)) {
        is GenerationForegroundDecision.Update -> listOf(decision.snapshot)
        is GenerationForegroundDecision.UpdateMany -> decision.snapshots
        is GenerationForegroundDecision.Stop -> emptyList()
    }
    return ForegroundWorkState(generations, activeRuns.count { it.status.isActive }, theater)
}
