package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase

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
) = Unit
