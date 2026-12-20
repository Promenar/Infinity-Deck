package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.ui.chat.copyToClipboard
import java.io.File

@Composable
internal actual fun rememberPlatformTheaterHost(): TheaterHostDependencies {
    LocalTheaterHostDependencies.current?.let { return it }
    val context = LocalContext.current
    val app = context.applicationContext as InfinityApplication
    val openChatNavigator = LocalTheaterOpenChatNavigator.current
    return remember(app, openChatNavigator) {
        buildAndroidTheaterHost(
            app = app,
            openStudioSession = { studioSessionId, openProductionPanel ->
                openChatNavigator?.invoke(studioSessionId, openProductionPanel)
            },
        )
    }
}

internal fun buildAndroidTheaterHost(
    app: InfinityApplication,
    openStudioSession: (studioSessionId: String, openProductionPanel: Boolean) -> Unit = { _, _ -> },
): TheaterHostDependencies =
    TheaterHostDependencies(
        catalog = app.storyCatalogRepository,
        roomManager = app.storyRoomManager,
        snapshotService = app.storyRoomSnapshotService,
        orchestrator = app.storyRoomOrchestrator,
        defaultModelStore = app.storyDefaultModelStore,
        externalKnowledgeService = app.storyExternalKnowledgeService,
        avatarFiles = StoryAvatarStore(File(app.filesDir, "avatars")),
        providerManager = ProviderManager.getInstance(),
        themePreferencesFlow = app.themePreferenceStore.state,
        readAloudBackend = { app.productionMediaRuntime.geminiAudioBackend },
        loadAgents = { app.database.agentDao().getAll() },
        roomDao = app.database.storyRoomDao(),
        artifactDao = app.database.storyArtifactDao(),
        backgroundStatusFlow = app.storyRoomBackgroundStatus,
        onRetryBackgroundTasks = app::retryStoryBackgroundTasks,
        onEnsureLoreIndexed = app::ensureStoryLoreIndexed,
        draftStore = app.theaterComposerDraftStore,
        draftPersistScope = app.theaterDraftPersistScope,
        stagingCacheDir = app.cacheDir,
        copyToClipboard = { text -> copyToClipboard(app, text) },
        inspectorPreferenceStore = app.theaterInspectorPreferenceStore,
        studioActions = buildTheaterStudioActions(
            bridge = app.theaterStudioBridge,
            db = app.database,
            openStudioSession = openStudioSession,
            openExternalVideo = { false },
        ),
    )
