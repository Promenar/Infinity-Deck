package com.promenar.infinity.ui.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.ui.chat.copyToClipboard
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

private fun buildLazyAndroidTheaterStudioActions(
    app: InfinityApplication,
    openStudioSession: (studioSessionId: String, openProductionPanel: Boolean) -> Unit,
): TheaterStudioActions {
    // 画室桥接依赖生产管线与生成协调器；保持惰性代理，进入剧场大厅时不提前拉起。
    val delegate = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        buildTheaterStudioActions(
            bridge = app.theaterStudioBridge,
            db = app.database,
            openStudioSession = openStudioSession,
            openExternalVideo = { false },
        )
    }
    return TheaterStudioActions(
        loadOrdinarySessions = {
            withContext(Dispatchers.IO) {
                val agentsById = app.database.agentDao().getAll().associateBy { it.id }
                app.database.sessionDao().getAll()
                    .filter { it.sessionMode != "theater" && it.agentId != "__system__" && it.parentSessionId == null && !it.id.startsWith("sa_") }
                    .sortedWith(
                        compareByDescending<com.promenar.infinity.data.local.db.entity.SessionEntity> { PresetAgents.isTheaterAssistant(it.agentId) }
                            .thenByDescending { it.updatedAt },
                    )
                    .map { row ->
                        val agent = agentsById[row.agentId]
                        TheaterStudioSessionOption(
                            sessionId = row.id,
                            title = row.title,
                            agentId = row.agentId,
                            agentName = agent?.name,
                            agentIcon = agent?.icon.orEmpty(),
                            agentColor = agent?.color.orEmpty(),
                            agentAvatarPath = agent?.avatarPath,
                            updatedAt = row.updatedAt,
                        )
                    }
            }
        },
        createAndBindStudioSession = { roomId, agentId ->
            withContext(Dispatchers.IO) { delegate.value.createAndBindStudioSession(roomId, agentId) }
        },
        ensureAssetWorkshopSession = {
            withContext(Dispatchers.IO) { delegate.value.ensureAssetWorkshopSession() }
        },
        dispatchAssetGeneration = { req ->
            withContext(Dispatchers.IO) { delegate.value.dispatchAssetGeneration(req) }
        },
        bindExistingStudioSession = { roomId, studioId ->
            withContext(Dispatchers.IO) { delegate.value.bindExistingStudioSession(roomId, studioId) }
        },
        unbindStudioSession = { roomId ->
            withContext(Dispatchers.IO) { delegate.value.unbindStudioSession(roomId) }
        },
        dispatchStageMedia = { roomId, req ->
            withContext(Dispatchers.IO) { delegate.value.dispatchStageMedia(roomId, req) }
        },
        cancelStageMedia = { roomId, mediaId ->
            withContext(Dispatchers.IO) { delegate.value.cancelStageMedia(roomId, mediaId) }
        },
        syncStageMediaFromStudio = { roomId, mediaId ->
            withContext(Dispatchers.IO) { delegate.value.syncStageMediaFromStudio(roomId, mediaId) }
        },
        selectStageMediaCandidate = { roomId, mediaId ->
            withContext(Dispatchers.IO) { delegate.value.selectStageMediaCandidate(roomId, mediaId) }
        },
        deleteStageMedia = { roomId, mediaId ->
            withContext(Dispatchers.IO) { delegate.value.deleteStageMedia(roomId, mediaId) }
        },
        dismissMediaSuggestion = { roomId, suggestionId ->
            withContext(Dispatchers.IO) { delegate.value.dismissMediaSuggestion(roomId, suggestionId) }
        },
        promoteStageMediaToScene = { roomId, mediaId, sceneName, writeBack ->
            withContext(Dispatchers.IO) {
                delegate.value.promoteStageMediaToScene(roomId, mediaId, sceneName, writeBack)
            }
        },
        exportToProduction = { roomId ->
            withContext(Dispatchers.IO) { delegate.value.exportToProduction(roomId) }
        },
        dispatchChapterCompilation = { req ->
            withContext(Dispatchers.IO) { delegate.value.dispatchChapterCompilation(req) }
        },
        resolveWorkspaceMediaFile = { studioId, path ->
            withContext(Dispatchers.IO) { delegate.value.resolveWorkspaceMediaFile(studioId, path) }
        },
        openStudioSession = openStudioSession,
        openExternalVideo = { false },
    )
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
        onRetryBackgroundTasks = { sessionId -> app.retryStoryBackgroundTasks(sessionId) },
        onEnsureLoreIndexed = { sessionId, restart -> app.ensureStoryLoreIndexed(sessionId, restart) },
        draftStore = app.theaterComposerDraftStore,
        draftPersistScope = app.theaterDraftPersistScope,
        stagingCacheDir = app.cacheDir,
        copyToClipboard = { text -> copyToClipboard(app, text) },
        inspectorPreferenceStore = app.theaterInspectorPreferenceStore,
        studioActions = buildLazyAndroidTheaterStudioActions(
            app = app,
            openStudioSession = openStudioSession,
        ),
    )
