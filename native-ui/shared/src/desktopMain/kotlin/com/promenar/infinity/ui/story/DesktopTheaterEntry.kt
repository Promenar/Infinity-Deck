package com.promenar.infinity.ui.story

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.mediagen.cloud.GeminiMediaGenerationBackend
import com.promenar.infinity.data.mediagen.cloud.KtorCloudMediaHttp
import com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource
import com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaInputSource
import com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaOutputStore
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.remote.ModelHttp
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.requireModelRoute
import com.promenar.infinity.data.story.catalog.StoryAvatarFiles
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingRoute
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingService
import com.promenar.infinity.data.story.orchestration.RoutedStoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryPostTurnProcessor
import com.promenar.infinity.data.story.orchestration.StoryRoomBackgroundStatus
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryTurnEmbedding
import com.promenar.infinity.data.story.orchestration.resolveStoryDefaultChatModelId
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.studio.TheaterStudioBridge
import com.promenar.infinity.data.tailnet.TailnetConnectGate
import com.promenar.infinity.data.tailnet.TailnetConnector
import com.promenar.infinity.data.tailnet.TailnetPhase
import com.promenar.infinity.data.tailnet.TailnetState
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.navigation.InfinityPageStack
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.TheaterPaneTarget
import com.promenar.infinity.navigation.parseTheaterPaneTarget
import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.platform.LocalKeyValueStoreFactory
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.ui.chat.ChatInspectorPreferenceStore
import com.promenar.infinity.ui.chat.ChatPage
import com.promenar.infinity.ui.chat.LocalDesktopReadAloudCacheDir
import com.promenar.infinity.ui.chat.LocalInspectorStripLiftStore
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.utils.InfinityLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 桌面端剧场直连网络放行器：不依赖 Android 内置 Tailscale 运行时，由系统网络路由请求。 */
private object DesktopDirectTailnetConnector : TailnetConnector {
    override val state: StateFlow<TailnetState> = MutableStateFlow(TailnetState(TailnetPhase.DISABLED)).asStateFlow()
    override fun isTailnetHost(host: String): Boolean = false
    override fun isUnreachableWhileDisabled(host: String): Boolean = false
    override suspend fun ensureStarted(force: Boolean, timeoutMillis: Long): Boolean = false
}

/**
 * 绑定单个 [DesktopAppGraph] 实例的真实剧场运行时宿主：
 * 复用应用图持有的 Room 数据库、剧场立绘存储、`StoryDefaultModelStore`、`ProviderManager`、
 * `ProviderRequestRouter`、偏好存储与工作区媒体管线；退出组合时自动取消内部协程作用域，零泄漏。
 */
internal class DesktopTheaterRuntimeHost(
    private val graph: DesktopAppGraph,
    private val copyToClipboard: (String) -> Unit,
    private val openChatSession: (String) -> Unit = {},
    private val embeddingHttp: HttpClient? = null,
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ownedEmbeddingHttp = lazy(LazyThreadSafetyMode.SYNCHRONIZED) { ModelHttp.client { install(HttpTimeout) } }
    private val settingsPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        graph.preferences.open("infinity_settings")
    }
    private val themePreferences = MutableStateFlow(InfinityThemePreferences())
    private val inspectorKeyValueStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        graph.preferences.open(ChatInspectorPreferenceStore.PREFS_NAME)
    }
    private val externalKnowledgeService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryExternalKnowledgeService(graph.database)
    }
    private val retrievalService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryRetrievalService(graph.database)
    }
    private val graphService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryGraphService(graph.database)
    }
    private val turnContextBuilder by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryTurnContextBuilder(
            db = graph.database,
            retrieval = retrievalService,
            graph = graphService,
            externalKnowledgeService = externalKnowledgeService,
        )
    }
    private val defaultModelStore get() = graph.theaterRuntime.defaultModels

    private fun freezeEmbeddingRoute(): TheaterEmbeddingRoute? {
        val modelId = graph.providerManager.embeddingModelId.value.takeIf(String::isNotBlank)
        val modelKey = graph.wave3.embeddingSpaceKey() ?: return null
        val client = EmbeddingClient(
            "", "", httpClient = embeddingHttp ?: ownedEmbeddingHttp.value,
            localEngine = if (AppBuildInfo.localInferenceAvailable) graph.localInferenceEngine else null,
            modelRouteResolver = modelId?.let { id -> { graph.providerRouter.requireModelRoute(id) } },
            allowLocalFallback = modelId.isNullOrBlank(),
        ).frozenForIndex()
        if (client.vectorSpaceKey() != modelKey) return null
        val generation = client.localModelGeneration()
        return TheaterEmbeddingRoute(modelKey, client) {
            graph.wave3.embeddingSpaceKey() == modelKey && client.localModelGeneration() == generation
        }
    }

    private class TheaterEmbeddingRoute(
        val modelKey: String,
        val client: EmbeddingClient,
        val isCurrent: () -> Boolean,
    )

    private suspend fun storyEmbedding(text: String, query: Boolean): StoryTurnEmbedding? {
        val route = freezeEmbeddingRoute() ?: return null
        val vector = if (query) route.client.embedQuery(text).first
        else route.client.embedDocuments(listOf(text)).embeddings.single()
        check(route.isCurrent()) { "剧场向量模型在请求期间发生变化" }
        return StoryTurnEmbedding(route.modelKey, vector)
    }

    private val loreIndex by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryLoreEmbeddingService(graph.database, scope, route = {
            freezeEmbeddingRoute()?.let { route ->
                StoryLoreEmbeddingRoute(route.modelKey, { texts -> route.client.embedDocuments(texts).embeddings }, route.isCurrent)
            }
        })
    }
    private val avatarDirectory = graph.paths.portraitsDir.resolve("avatars")
    private val avatarFiles by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { StoryAvatarFiles(avatarDirectory) }
    private val catalog by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryCatalogRepository(
            graph.database, avatarDirectory, graph.storyPortraitStore, loreIndex = loreIndex,
        )
    }
    private val tailnetGate by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TailnetConnectGate(DesktopDirectTailnetConnector)
    }

    private val storyLlmGateway by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RoutedStoryLlmGateway(
            routeGate = ChatProviderRouteGate(graph.providerRouter),
            defaultModelId = {
                val manager = graph.providerManager
                resolveStoryDefaultChatModelId(
                    theaterDefaultModelId = defaultModelStore.current().chatModelId,
                    legacyModelId = settingsPreferences.getString("default_model", null),
                    summaryModelId = manager.summaryModelId.value,
                    mainConfiguredModelId = manager::getMainConfiguredModelId,
                    providerModels = graph.currentProviderModelsWithLocal(),
                ) { id -> graph.providerRouter.resolve(id) is ProviderResolution.Success }
            },
            localProviderFactory = graph::createLocalLlmProvider,
            tailnetGate = tailnetGate,
            contextLength = { id ->
                graph.currentProviderModelsWithLocal().firstOrNull { it.id == id }?.contextLength
            },
        )
    }

    private val backgroundStatus = MutableStateFlow<Map<String, StoryRoomBackgroundStatus>>(emptyMap())
    private val backgroundStatusBridged = AtomicBoolean(false)

    private fun ensureBackgroundStatusBridge() {
        if (backgroundStatusBridged.compareAndSet(false, true)) {
            scope.launch {
                postTurnProcessor.status.collect { backgroundStatus.value = it }
            }
        }
    }

    private val postTurnProcessor by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryPostTurnProcessor(
            db = graph.database,
            applicationScope = scope,
            access = graph.storyAccessPolicy,
            retrieval = retrievalService,
            graph = graphService,
            embed = { storyEmbedding(it, query = false) },
            gateway = storyLlmGateway,
            summaryModelId = {
                graph.providerManager.summaryModelId.value.takeIf {
                    it.isNotBlank() && graph.providerRouter.resolve(it) is ProviderResolution.Success
                }
            },
            lore = loreIndex,
        ).also {
            ensureBackgroundStatusBridge()
        }
    }

    @Volatile
    private var roomOrchestrator: StoryRoomOrchestrator? = null
    private val registrationLock = Any()
    @Volatile
    private var closed = false
    private var liveStateRegistration: AutoCloseable? = null

    private val roomManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryRoomManager(
            db = graph.database,
            catalog = catalog,
            onRoomDeleted = { id ->
                roomOrchestrator?.beginRoomDeletion(id)
                graphService.evictSession(id)
            },
            onRoomDeletionFinished = { id ->
                graphService.evictSession(id)
                roomOrchestrator?.endRoomDeletion(id)
                graph.theaterInspectorPreferenceStore.deleteRoom(id)
            },
            externalKnowledgeService = externalKnowledgeService,
            graph = graphService,
            studioWorkspaceDeletion = graph.storyStudioWorkspaceDeletion,
        )
    }

    private val orchestrator: StoryRoomOrchestrator by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryRoomOrchestrator(
            db = graph.database,
            gateway = storyLlmGateway,
            access = graph.storyAccessPolicy,
            contextBuilder = turnContextBuilder,
            postTurnProcessor = postTurnProcessor,
            queryEmbed = { storyEmbedding(it, query = true) },
            externalKnowledgeService = externalKnowledgeService,
            applicationScope = scope,
            defaultHostModelId = { defaultModelStore.current().hostModelId },
            roomManager = roomManager,
        ).also { instance ->
            roomOrchestrator = instance
            val registration = graph.registerTheaterLiveState(hostId, instance.liveState)
            val shouldCloseImmediately = synchronized(registrationLock) {
                if (closed) true else {
                    liveStateRegistration = registration
                    false
                }
            }
            if (shouldCloseImmediately) {
                registration.close()
            }
        }
    }

    private val providerConfigVersion = MutableStateFlow(ProviderConfigurationRevision.current())

    private val snapshotService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        StoryRoomSnapshotService(
            db = graph.database,
            access = graph.storyAccessPolicy,
            graph = graphService,
            liveState = orchestrator.liveState,
            defaultModels = defaultModelStore.state,
            loreIndex = loreIndex,
            gateway = storyLlmGateway,
            modelChanges = providerConfigVersion,
            externalKnowledgeService = externalKnowledgeService,
            catalog = catalog,
        )
    }

    private val readAloudBackend = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val models = ProviderCloudMediaModelSource(graph.providerManager)
        val http = KtorCloudMediaHttp(graph.providerManager)
        val inputs = WorkspaceCloudMediaInputSource(graph.s2WorkspaceFiles)
        val outputs = WorkspaceCloudMediaOutputStore(
            graph.s2MediaDownloader,
            graph.s2WorkspaceFiles,
            graph.s2WorkspaceFiles,
        )
        GeminiMediaGenerationBackend(
            models = models,
            http = http,
            inputs = inputs,
            outputs = outputs,
            stagingDir = File(graph.paths.cachesDir, "media_audio_staging"),
        )
    }

    private val draftStore = TheaterComposerDraftStore()

    private val studioBridge by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TheaterStudioBridge(
            db = graph.database,
            catalog = catalog,
            mediaStore = graph.s2WorkspaceFiles,
            mediaResolver = graph.s2WorkspaceFiles,
            productionRepository = graph.productionRepository,
            productionWorkspaceFiles = graph.s2WorkspaceFiles,
            chatStore = graph.wave2S2.store,
            messageBridge = graph.wave2S2.messageBridge,
            coordinator = graph.generationCoordinator,
            loadAgent = { agentId -> graph.agentRepository.getById(agentId) },
            loadSession = { id ->
                if (!graph.database.sessionDao().existsById(id)) null
                else {
                    graph.ensurePrivateRoot(id)
                    graph.sessionRepository.getById(id)
                }
            },
            ensureSessionWorkspace = { sid ->
                val root = graph.ensurePrivateRoot(sid)
                root.uuid to root.physicalRootPath
            },
            resolveDefaultModelId = {
                val manager = graph.providerManager
                manager.summaryModelId.value.takeIf { it.isNotBlank() } ?: manager.getMainConfiguredModelId()
            },
            stagingCacheDir = graph.paths.cachesDir,
            scope = scope,
        )
    }

    private val hostId = UUID.randomUUID().toString()

    init {
        scope.coroutineContext[Job]?.invokeOnCompletion {
            if (ownedEmbeddingHttp.isInitialized()) ownedEmbeddingHttp.value.close()
        }
        // 在后台 IO 线程异步水合主题偏好流，避免首次点击剧场在 AWT EDT 上同步读盘。
        scope.launch {
            val store = ThemePreferenceStore(
                preferences = graph.preferences.open(ThemePreferenceStore.PREFERENCES_NAME),
                observeScope = scope,
                remoteChanges = graph.settingsRemoteSyncBridge.changes("settings"),
            )
            store.state.collect { themePreferences.value = it }
        }
        scope.launch {
            try {
                orchestrator.recoverInterruptedRuns()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                InfinityLogger.logError("DesktopTheaterRunRecovery", failure)
            }
        }
        scope.launch {
            merge(
                graph.providerManager.providers,
                graph.providerManager.providerModels,
                graph.providerManager.embeddingModelId,
                graph.localModelOverrideStore.overrides,
            ).collect {
                providerConfigVersion.value += 1L
            }
        }
    }

    val inspectorLiftStore: KeyValueStore get() = inspectorKeyValueStore

    private val lazyStudioActions: TheaterStudioActions by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val openStudio: (String, Boolean) -> Unit = { studioSessionId, openProductionPanel ->
            if (openProductionPanel) {
                graph.wave2S2.inspectorPreferences.requestOpenPage(studioSessionId, ChatPage.Production)
            }
            openChatSession(studioSessionId)
        }
        val openVideo: (File) -> Boolean = { file ->
            runCatching {
                if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                    java.awt.Desktop.getDesktop().open(file)
                    true
                } else false
            }.getOrDefault(false)
        }
        val delegate = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            buildTheaterStudioActions(
                bridge = studioBridge,
                db = graph.database,
                openStudioSession = openStudio,
                openExternalVideo = openVideo,
            )
        }
        TheaterStudioActions(
            loadOrdinarySessions = {
                withContext(Dispatchers.IO) {
                    val agentsById = graph.database.agentDao().getAll().associateBy { it.id }
                    graph.database.sessionDao().getAll()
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
            openStudioSession = openStudio,
            openExternalVideo = openVideo,
        )
    }

    val dependencies: TheaterHostDependencies by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TheaterHostDependencies(
            catalog = catalog,
            roomManager = roomManager,
            snapshotService = snapshotService,
            orchestrator = orchestrator,
            defaultModelStore = defaultModelStore,
            externalKnowledgeService = externalKnowledgeService,
            avatarFiles = avatarFiles,
            providerManager = graph.providerManager,
            themePreferencesFlow = themePreferences.asStateFlow(),
            readAloudBackend = { readAloudBackend.value },
            loadAgents = { graph.database.agentDao().getAll() },
            roomDao = graph.database.storyRoomDao(),
            artifactDao = graph.database.storyArtifactDao(),
            backgroundStatusFlow = backgroundStatus.asStateFlow(),
            onRetryBackgroundTasks = { sessionId ->
                ensureBackgroundStatusBridge()
                postTurnProcessor.retryBackgroundTasks(sessionId)
            },
            onEnsureLoreIndexed = { sessionId, restart ->
                ensureBackgroundStatusBridge()
                loreIndex.ensureIndexed(sessionId, restart)
            },
            draftStore = draftStore,
            draftPersistScope = scope,
            stagingCacheDir = graph.paths.cachesDir,
            copyToClipboard = copyToClipboard,
            inspectorPreferenceStore = graph.theaterInspectorPreferenceStore,
            studioActions = lazyStudioActions,
        )
    }

    /** 仅异步准备只读目录/快照与偏好句柄，写/生成/画室依赖保持按需懒加载。 */
    suspend fun warmReadOnlyServices() = withContext(Dispatchers.IO) {
        catalog
        snapshotService
        inspectorLiftStore
    }

    /** 在 IO 线程预热剧场依赖，供外部调用方按需使用。 */
    suspend fun warmDependencies(): Pair<TheaterHostDependencies, KeyValueStore> =
        withContext(Dispatchers.IO) { dependencies to inspectorLiftStore }

    override fun close() {
        val registration = synchronized(registrationLock) {
            closed = true
            liveStateRegistration.also { liveStateRegistration = null }
        }
        registration?.close()
        scope.cancel()
    }
}

@Composable
private fun ProvideDesktopTheaterHost(
    graph: DesktopAppGraph,
    onOpenChatSession: (String) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val uiActions = LocalPlatformUiActions.current
    val latestUiActions by rememberUpdatedState(uiActions)
    val latestOpenChat by rememberUpdatedState(onOpenChatSession)
    val runtime = remember(graph) {
        DesktopTheaterRuntimeHost(
            graph = graph,
            copyToClipboard = { text -> latestUiActions.copyToClipboard(text) },
            openChatSession = { sid -> latestOpenChat(sid) },
        )
    }
    DisposableEffect(runtime) {
        onDispose { runtime.close() }
    }
    LaunchedEffect(runtime) {
        runtime.warmReadOnlyServices()
    }
    val dependencies = remember(runtime) { runtime.dependencies }
    val inspectorLiftStore = remember(runtime) { runtime.inspectorLiftStore }

    CompositionLocalProvider(
        LocalTheaterHostDependencies provides dependencies,
        LocalDesktopReadAloudCacheDir provides graph.paths.cachesDir,
        LocalInspectorStripLiftStore provides inspectorLiftStore,
        LocalKeyValueStoreFactory provides graph.preferences,
        content = content,
    )
}

private sealed interface DesktopTheaterNarrowPage {
    data object Hub : DesktopTheaterNarrowPage
    data class Target(val target: TheaterPaneTarget) : DesktopTheaterNarrowPage
}

/**
 * macOS / Desktop 剧场总装工作区入口（供 `:desktopApp` 一行挂载）：
 * - 宽屏（`>= 680.dp`）呈现完整三栏/双栏真实剧场（房间/角色/设定列表 + 舞台主屏 + 4 页签悬浮/停靠检视器 + 全部编辑器与穿书建房）；
 * - 窄窗口（`< 680.dp`）自动切换为单页推栈，窗口拉宽时无缝接管当前房间或编辑页；
 * - 100% 直连 [DesktopAppGraph] 真实剧场引擎、目录仓储、外挂知识库、模型路由与 Skiko 静图/动图立绘裁切。
 */
@Composable
fun DesktopTheaterWorkspaceHost(
    graph: DesktopAppGraph,
    initialRoomId: String? = null,
    selectedRoomRequest: Pair<String, Int>? = null,
    onOpenDefaultModels: () -> Unit = {},
    onOpenChatSession: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val graphKey = graph.paths.dataDir.path
    var selectedRoomId by rememberSaveable(graphKey) { mutableStateOf(selectedRoomRequest?.first ?: initialRoomId) }
    var detailRoute by rememberSaveable(graphKey) { mutableStateOf<String?>(null) }
    var narrowTargetRoute by rememberSaveable(graphKey) { mutableStateOf<String?>(null) }
    var handledRoomSeq by rememberSaveable(graphKey) { mutableIntStateOf(0) }

    ProvideDesktopTheaterHost(graph = graph, onOpenChatSession = onOpenChatSession) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val widePane = maxWidth >= 680.dp

            // 响应外部 ⌘K 跳房请求，直接切换选中房间而不重建整个剧场运行时宿主。
            LaunchedEffect(selectedRoomRequest, widePane) {
                val (roomId, seq) = selectedRoomRequest ?: return@LaunchedEffect
                if (seq != handledRoomSeq && roomId.isNotBlank()) {
                    handledRoomSeq = seq
                    detailRoute = null
                    selectedRoomId = roomId
                    if (!widePane) {
                        narrowTargetRoute = NavDestinations.theaterRoom(roomId)
                    }
                }
            }

            // 窗口从窄拉宽时，将栈顶房间或编辑器无缝回收到宽屏右侧承载列。
            LaunchedEffect(widePane, narrowTargetRoute) {
                val pending = narrowTargetRoute
                if (widePane && pending != null) {
                    val target = parseTheaterPaneTarget(pending)
                    narrowTargetRoute = null
                    when (target) {
                        is TheaterPaneTarget.Room -> {
                            detailRoute = null
                            selectedRoomId = target.sessionId
                        }
                        null -> Unit
                        else -> detailRoute = pending
                    }
                }
            }

            if (widePane) {
                TheaterHubScreen(
                    selectedRoomId = selectedRoomId,
                    detailRoute = detailRoute,
                    onSelectRoomInPane = { roomId ->
                        detailRoute = null
                        selectedRoomId = roomId
                    },
                    onSelectDetailInPane = { route -> detailRoute = route },
                    onOpenRoomFullScreen = { roomId ->
                        detailRoute = null
                        selectedRoomId = roomId
                    },
                    onCreateRoom = { detailRoute = NavDestinations.THEATER_CREATE_ROOM },
                    onCreateNovelRoom = { detailRoute = NavDestinations.THEATER_CREATE_NOVEL_ROOM },
                    onEditCharacter = { cardId -> detailRoute = NavDestinations.theaterCharacterEdit(cardId) },
                    onEditLorebook = { bookId -> detailRoute = NavDestinations.theaterLorebookEdit(bookId) },
                    onEditScene = { sceneId -> detailRoute = NavDestinations.theaterSceneEdit(sceneId) },
                    onOpenDefaultModels = onOpenDefaultModels,
                    widePaneMode = true,
                )
            } else {
                val parsedNarrow = remember(narrowTargetRoute) { parseTheaterPaneTarget(narrowTargetRoute) }
                val pages = remember(parsedNarrow) {
                    if (parsedNarrow != null) {
                        listOf(DesktopTheaterNarrowPage.Hub, DesktopTheaterNarrowPage.Target(parsedNarrow))
                    } else {
                        listOf(DesktopTheaterNarrowPage.Hub)
                    }
                }
                InfinityPageStack(
                    pages = pages,
                    popped = if (pages.size > 1) pages.dropLast(1) else null,
                    onPop = { narrowTargetRoute = null },
                    modifier = Modifier.fillMaxSize(),
                ) { stack ->
                    when (val top = stack.last()) {
                        DesktopTheaterNarrowPage.Hub -> TheaterHubScreen(
                            selectedRoomId = selectedRoomId,
                            detailRoute = null,
                            onSelectRoomInPane = { roomId ->
                                selectedRoomId = roomId
                                narrowTargetRoute = roomId?.let(NavDestinations::theaterRoom)
                            },
                            onSelectDetailInPane = { route -> narrowTargetRoute = route },
                            onOpenRoomFullScreen = { roomId ->
                                selectedRoomId = roomId
                                narrowTargetRoute = NavDestinations.theaterRoom(roomId)
                            },
                            onCreateRoom = { narrowTargetRoute = NavDestinations.THEATER_CREATE_ROOM },
                            onCreateNovelRoom = { narrowTargetRoute = NavDestinations.THEATER_CREATE_NOVEL_ROOM },
                            onEditCharacter = { cardId -> narrowTargetRoute = NavDestinations.theaterCharacterEdit(cardId) },
                            onEditLorebook = { bookId -> narrowTargetRoute = NavDestinations.theaterLorebookEdit(bookId) },
                            onEditScene = { sceneId -> narrowTargetRoute = NavDestinations.theaterSceneEdit(sceneId) },
                            onOpenDefaultModels = onOpenDefaultModels,
                            widePaneMode = false,
                        )

                        is DesktopTheaterNarrowPage.Target -> when (val target = top.target) {
                            is TheaterPaneTarget.Room -> TheaterRoomRoute(
                                sessionId = target.sessionId,
                                onNavigateBack = { narrowTargetRoute = null },
                                onOpenDefaultModels = onOpenDefaultModels,
                                showBackButton = true,
                                embeddedInWidePane = false,
                                onOpenRoom = { newId ->
                                    selectedRoomId = newId
                                    narrowTargetRoute = NavDestinations.theaterRoom(newId)
                                },
                            )

                            TheaterPaneTarget.CreateRoom -> CreateTheaterRoomScreen(
                                onNavigateBack = { narrowTargetRoute = null },
                                onRoomCreated = { createdId ->
                                    selectedRoomId = createdId
                                    narrowTargetRoute = NavDestinations.theaterRoom(createdId)
                                },
                                embeddedInWidePane = false,
                            )

                            TheaterPaneTarget.CreateNovelRoom -> TheaterNovelWhatIfWizardScreen(
                                onNavigateBack = { narrowTargetRoute = null },
                                onRoomCreated = { createdId ->
                                    selectedRoomId = createdId
                                    narrowTargetRoute = NavDestinations.theaterRoom(createdId)
                                },
                                embeddedInWidePane = false,
                            )

                            is TheaterPaneTarget.EditCharacter -> TheaterCharacterEditorScreen(
                                cardId = target.cardId,
                                onNavigateBack = { narrowTargetRoute = null },
                                embeddedInWidePane = false,
                            )

                            is TheaterPaneTarget.EditLorebook -> TheaterLorebookEditorScreen(
                                bookId = target.bookId,
                                onNavigateBack = { narrowTargetRoute = null },
                                embeddedInWidePane = false,
                            )

                            is TheaterPaneTarget.EditScene -> TheaterSceneEditorScreen(
                                sceneId = target.sceneId,
                                onNavigateBack = { narrowTargetRoute = null },
                                embeddedInWidePane = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 桌面端单房间直达入口：供外部路由或测试单独打开指定剧场房间。 */
@Composable
fun DesktopTheaterRoomRoute(
    sessionId: String,
    graph: DesktopAppGraph,
    onNavigateBack: () -> Unit = {},
    onOpenDefaultModels: () -> Unit = {},
    onOpenRoom: ((String) -> Unit)? = null,
) {
    ProvideDesktopTheaterHost(graph = graph) {
        TheaterRoomRoute(
            sessionId = sessionId,
            onNavigateBack = onNavigateBack,
            onOpenDefaultModels = onOpenDefaultModels,
            showBackButton = true,
            embeddedInWidePane = false,
            onOpenRoom = onOpenRoom,
        )
    }
}
