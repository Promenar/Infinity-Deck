package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformTheaterRoomViewModelFactory(
    application: LegacyApplication,
    sessionId: String,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return viewModelFactory {
        initializer {
            TheaterRoomViewModel(
                sessionId = sessionId,
                catalog = app.storyCatalogRepository,
                roomManager = app.storyRoomManager,
                snapshotService = app.storyRoomSnapshotService,
                orchestrator = app.storyRoomOrchestrator,
                roomDao = app.database.storyRoomDao(),
                artifactDao = app.database.storyArtifactDao(),
                loadAgents = { app.database.agentDao().getAll() },
                defaultModelsFlow = app.storyDefaultModelStore.state,
                backgroundStatusFlow = app.storyRoomBackgroundStatus,
                onRetryBackgroundTasks = app::retryStoryBackgroundTasks,
                onEnsureLoreIndexed = app::ensureStoryLoreIndexed,
                externalKnowledgeService = app.storyExternalKnowledgeService,
                draftStore = app.theaterComposerDraftStore,
                persistScope = app.theaterDraftPersistScope,
            )
        }
    }
}
