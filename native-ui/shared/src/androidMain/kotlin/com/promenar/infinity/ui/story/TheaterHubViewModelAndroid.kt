package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformTheaterHubViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return viewModelFactory {
        initializer {
            TheaterHubViewModel(
                catalog = app.storyCatalogRepository,
                roomManager = app.storyRoomManager,
                snapshotService = app.storyRoomSnapshotService,
                defaultModelStore = app.storyDefaultModelStore,
                loadAgents = { app.database.agentDao().getAll() },
                orchestrator = app.storyRoomOrchestrator,
            )
        }
    }
}
