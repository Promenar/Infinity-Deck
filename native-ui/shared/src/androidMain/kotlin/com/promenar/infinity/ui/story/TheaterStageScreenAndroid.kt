package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.ui.pet.PetOverlay
import com.promenar.infinity.ui.pet.petLineData

private fun StoryOrchestratorPhase.toPetGenerationPhase(): GenerationPhase? = when (this) {
    StoryOrchestratorPhase.IDLE -> null
    StoryOrchestratorPhase.ACQUIRING,
    StoryOrchestratorPhase.PLANNING,
    StoryOrchestratorPhase.BUILDING_CONTEXT,
    StoryOrchestratorPhase.COMMITTING,
    StoryOrchestratorPhase.CANCELLING -> GenerationPhase.THINKING
    StoryOrchestratorPhase.STREAMING -> GenerationPhase.STREAMING
    StoryOrchestratorPhase.EXECUTING_TOOLS -> GenerationPhase.EXECUTING_TOOLS
}

@Composable
internal actual fun TheaterStagePetOverlay(
    islandBounds: Rect,
    phase: StoryOrchestratorPhase,
    contentLength: Int,
    modelId: String?,
    sessionId: String?,
    emptySession: Boolean,
    sessionTitle: String?,
    startedAt: Long?,
) {
    PetOverlay(
        islandBounds = islandBounds,
        phase = phase.toPetGenerationPhase(),
        awaitingApproval = false,
        awaitingAnswer = false,
        contentLength = contentLength,
        reasoningLength = 0,
        modelId = modelId,
        toolName = null,
        sessionId = sessionId,
        emptySession = emptySession,
        lineData = petLineData(
            sessionTitle = sessionTitle,
            modelName = null,
            outputChars = contentLength,
            startedAt = startedAt,
            question = null,
        ),
    )
}
