package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.upgradePresetAgentAvatars
import com.promenar.infinity.data.artifact.FileSessionArtifacts
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.branch.BranchPlanLedger
import com.promenar.infinity.data.branch.BranchSessionService
import com.promenar.infinity.data.canvas.CanvasStore
import com.promenar.infinity.data.canvas.FileCanvasStore
import com.promenar.infinity.data.chat.queue.ComposerQueueStore
import com.promenar.infinity.data.chat.queue.FileComposerQueueStore
import com.promenar.infinity.data.document.ComposerDocumentInbox
import com.promenar.infinity.data.document.DesktopDocumentReader
import com.promenar.infinity.data.export.DefaultSessionExporter
import com.promenar.infinity.data.export.DesktopExportSnapshotRenderer
import com.promenar.infinity.data.generation.ContextUsageEstimate
import com.promenar.infinity.data.generation.DraftDocumentBudget
import com.promenar.infinity.data.git.DefaultGitStatusCache
import com.promenar.infinity.data.git.DesktopGitInspection
import com.promenar.infinity.data.git.GitChangesService
import com.promenar.infinity.data.git.GitInspector
import com.promenar.infinity.data.git.SessionGitWorkspaceLocator
import com.promenar.infinity.data.git.remote.LazyGitCredentialStore
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.keychain.DefaultKeychainRepository
import com.promenar.infinity.data.keychain.KeychainProvider
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.DesktopDatabaseHandle
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.inference.LocalIdleUnloadTimeout
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalModelOverrideStore
import com.promenar.infinity.data.local.inference.LocalModelRevisionStore
import com.promenar.infinity.data.local.inference.LocalModelSlotStore
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.local.inference.LocalSessionModelBridge
import com.promenar.infinity.data.local.inference.SlotState
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.createDesktopLocalInferenceEngine
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.MessageDocumentAttachment
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.data.media.DesktopMediaMetadataReader
import com.promenar.infinity.data.media.download.WorkspaceMediaDownloader
import com.promenar.infinity.data.mediagen.ProductionMediaRuntime
import com.promenar.infinity.data.mediagen.comfy.ComfyModule
import com.promenar.infinity.data.mediagen.queue.MediaGenerationModule
import com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore
import com.promenar.infinity.data.mediagen.queue.loadMediaQueueMessages
import com.promenar.infinity.data.production.ProductionFileAudit
import com.promenar.infinity.data.production.ProductionReviewDispatcher
import com.promenar.infinity.data.production.RepositoryProductionWorkStore
import com.promenar.infinity.data.production.ReviewMessageStrings
import com.promenar.infinity.data.production.RoomProductionReviewDeliveryStore
import com.promenar.infinity.data.production.WorkspaceChainMediaOps
import com.promenar.infinity.data.production.loadReviewMessageStrings
import com.promenar.infinity.data.production.loadShotPlanningMessages
import com.promenar.infinity.data.rag.DocumentReferenceExtractor
import com.promenar.infinity.data.rag.FileIndexEvent
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.mcp.DesktopChromeMcpPreset
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.LocalProtocol
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.FileOperationRepository
import com.promenar.infinity.data.repository.IndexedWorkspaceNode
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.ParameterSchemeRepository
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.repository.StateBoardRepository
import com.promenar.infinity.data.repository.WorkspaceMutationCoordinator
import com.promenar.infinity.data.repository.WorkspaceReconcilePlanner
import com.promenar.infinity.data.repository.WorkspaceScanKind
import com.promenar.infinity.data.repository.WorkspaceScanNode
import com.promenar.infinity.data.repository.WorkspaceTreeSnapshot
import com.promenar.infinity.data.repository.isGitInternalWorkspacePath
import com.promenar.infinity.data.repository.isIndexableWorkspaceName
import com.promenar.infinity.data.repository.isReservedWorkspaceName
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.session.BranchSessionUseCase
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.ssh.RoomSshHostStore
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorLiveState
import com.promenar.infinity.data.story.orchestration.StoryOrchestratorPhase
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.domain.DeviceBoundSessionRepository
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.sync.transport.DesktopSyncLanProvider
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.DesktopWorkspaceFiles
import com.promenar.infinity.data.workspace.DirectoryWorkspaceBusyChecks
import com.promenar.infinity.data.workspace.LegacyForeignWorkspaceCleanup
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspaceResolver
import com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser
import com.promenar.infinity.desktop.nativebridge.MacPtyBridge
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.service.*
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.media.MediaFetchUrlPolicy
import com.promenar.infinity.domain.repository.WriteResult
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.trigger.SystemTurnDispatcher
import com.promenar.infinity.domain.trigger.SystemTurnRequest
import com.promenar.infinity.infra.util.Sha256Utils
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.settleOnboardingFromRealtimeSync
import com.promenar.infinity.onboarding.settleStaleOnboardingFirstChat
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.DesktopPlatformPaths
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.browser.AgentBrowserHost
import com.promenar.infinity.ui.browser.createDesktopAgentBrowserHost
import com.promenar.infinity.recording.LOCAL_RECORDING_MIME
import com.promenar.infinity.recording.RecordingActivityMonitor
import com.promenar.infinity.recording.RecordingDocument
import com.promenar.infinity.recording.RecordingLibraryBackend
import com.promenar.infinity.recording.RecordingMaintenanceGate
import com.promenar.infinity.recording.RecordingMaintenanceLease
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.recording.host.InfinityRecordingHotwordKnowledgeSource
import com.promenar.infinity.recording.listRecordingCloudModelOptions
import com.promenar.infinity.recording.listRecordingLocalModelOptions
import com.promenar.infinity.recording.resolveRecordingCloudRoute
import com.promenar.infinity.recording.resolveRecordingLocalTarget
import com.promenar.infinity.recording.resolveRecordingQuickCloudModelLabel
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.branch_worktree_failed
import com.promenar.infinity.utils.InfinityLogger
import io.ktor.client.HttpClient
import java.io.File
import java.net.URI
import java.net.URLConnection
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.NotDirectoryException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.jetbrains.compose.resources.getString

data class DesktopCredentialSummary(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val hasSecret: Boolean,
)

class DesktopAppGraph private constructor(
    val paths: DesktopAppPaths,
    private val databaseHandle: DesktopDatabaseHandle,
    internal val secretStore: SecretStore,
    protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)?,
    storyLlmGateway: StoryLlmGateway?,
    val platformPaths: DesktopPlatformPaths,
    val preferences: DesktopKeyValueStoreFactory,
    val platformAssets: DesktopPlatformAssets,
    internal val wave4SysSync: DesktopWave4SysSyncRuntime,
    internal val syncLanProvider: DesktopSyncLanProvider,
    private val installGlobalTimeouts: Boolean,
    s2Router: ProviderRequestRouter?,
    private val agentBrowserHostFactory: (DesktopPlatformAssets) -> AgentBrowserHost = { createDesktopAgentBrowserHost(it) },
    private val enableBrowserTools: Boolean = defaultPlatformCapabilities().supportsWkWebViewBrowser,
    private val systemTurnNotifier: DesktopSystemTurnNotifier = MacDesktopSystemTurnNotifier,
    private val loadNativeBridgesInStage2: Boolean = false,
) : AutoCloseable {
    val realtimeSyncCoordinator get() = wave4SysSync.realtimeSyncCoordinator
    /** 窗后重型初始化（原生桥/磁盘恢复/清理/同步/排期）完成门闩；`beforeRestore()` 必须先 `await()`。 */
    val stage2Ready: CompletableDeferred<Unit> = CompletableDeferred()
    private val stage2StartGate = CompletableDeferred<Unit>()
    private val stage2Started = AtomicBoolean(false)
    private val nativeBridgesLoaded = AtomicBoolean(false)
    val isNativeBridgesLoaded: Boolean get() = nativeBridgesLoaded.get()
    private val closed = AtomicBoolean(false)
    private val resumeRestoredIndex = AtomicBoolean(false)
    private val backupRestoreLease = AtomicReference<RecordingMaintenanceLease?>(null)
    private val syncRestoreLease = AtomicReference<RecordingMaintenanceLease?>(null)
    internal val database: InfinityDatabase = databaseHandle.database
    internal val sshHostStore = RoomSshHostStore(database.sshHostDao(), secretStore, database.keychainDao())
    internal val keychainRepository: DefaultKeychainRepository by lazy {
        val providerFlow = flow {
            val manager = providerManager
            emitAll(combine(manager.providers, manager.unsupportedProviders) { supported, unsupported ->
                supported.map { KeychainProvider(it.id, it.name, it.hasApiKey, it.hasVertexCredentials) } +
                    unsupported.map { KeychainProvider(it.id, it.name, it.hasApiKey, it.hasVertexCredentials) }
            })
        }
        DefaultKeychainRepository(
            database.keychainDao(),
            database.sshHostDao(),
            sshHostStore,
            secretStore,
            LazyGitCredentialStore { SecretGitCredentialStore(secretStore) },
            providerFlow,
        )
    }
    internal val storyPortraitStore = StoryPortraitStore(paths.portraitsDir)
    internal val storyCatalogRepository = StoryCatalogRepository(
        database, paths.portraitsDir.resolve("avatars"), storyPortraitStore,
    )
    internal val theaterInspectorPreferenceStore = com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore(
        preferences.open(com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore.PREFS_NAME),
    )
    internal val storyRoomManager: StoryRoomManager by lazy {
        StoryRoomManager(
            database,
            storyCatalogRepository,
            onRoomDeletionFinished = { id -> theaterInspectorPreferenceStore.deleteRoom(id) },
            studioWorkspaceDeletion = storyStudioWorkspaceDeletion,
        )
    }
    internal val storyAccessPolicy = StoryAccessPolicy(database)
    internal val storyRunStore = StoryRunStore(database, storyAccessPolicy, System::currentTimeMillis)
    internal val storySnapshotService = StoryRoomSnapshotService(database, access = storyAccessPolicy)
    internal val seatbeltExecutor = MacSeatbeltExecutor()
    internal val recordingStore = RecordingStore(paths.recordingsDir)

    private lateinit var platformRuntime: DesktopPlatformServices
    val wave1 get() = platformRuntime
    val platformServices get() = wave1
    val providerRepository get() = wave1.providerRepository
    private val providerRouterOverride = s2Router
    internal val providerRouter get() = providerRouterOverride ?: wave1.providerRequestRouter
    val providerManager get() = platformServices.providerManager
    val onboardingStateStore get() = platformServices.onboardingStateStore
    val modelCatalogUpdater get() = platformServices.modelCatalogUpdater
    val tokenStatsRepository get() = platformServices.tokenStatsRepository
    val usageMonitorAggregator get() = platformServices.usageMonitorAggregator
    val localeStore get() = platformServices.localeStore
    internal val settingsRemoteSyncBridge by lazy {
        com.promenar.infinity.data.sync.realtime.SettingsRemoteSyncBridge(providerManager) { namespace, value ->
            recordingRuntime.controller.applySyncedLibrary(namespace, value)
        }
    }

    val localModelOverrideStore = LocalModelOverrideStore(preferences.open(LocalModelOverrideStore.PREFS_NAME))
    private val recommendedProjectorNameForModel: (String) -> String? = { fileName ->
        findRecommendationByFilename(ModelCatalogRuntime.localRecommendations, fileName)?.mmproj?.filename
    }
    val localModelStorage = LocalModelStorage(
        platformPaths.filesDir.resolve("models"),
        overridesReader = { localModelOverrideStore.overrides.value },
        mmprojFileNameProvider = recommendedProjectorNameForModel,
    )
    internal val localModelSlotStore = LocalModelSlotStore(
        preferences.open("infinity_settings"), preferences.open("infinity_provider"),
    )
    internal val localModelRevisionStore = LocalModelRevisionStore(
        localModelStorage.modelsDir, preferences.open("local_model_revision"),
    )
    private val localInferenceEngineLazy = lazy {
        createDesktopLocalInferenceEngine().also { engine ->
            engine.setIdleUnloadTimeoutMillis(
                localModelSlotStore.readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_DESKTOP).timeoutMillis,
            )
            engine.onDemandModelPathResolver = { name ->
                localModelStorage.listModelsSnapshot().firstOrNull { it.fileName.equals(name, ignoreCase = true) }?.filePath
            }
            engine.onDemandContextOverrideResolver = { name -> localModelOverrideStore.get(name)?.contextLength }
            engine.onDemandProjectorPathResolver = { name ->
                localModelStorage.listModelsSnapshot().firstOrNull { it.fileName.equals(name, ignoreCase = true) }?.mmprojPath
            }
        }
    }
    val localInferenceEngine: LocalInferenceEngine get() = localInferenceEngineLazy.value

    fun isLocalModelsEnabled(): Boolean = AppBuildInfo.localInferenceAvailable &&
        preferences.open("infinity_settings").getBoolean("local_models_enabled", false)

    fun createLocalLlmProvider(modelId: String): LlmProvider = LlmProvider.local(localInferenceEngine, modelId)

    private fun currentLocalMainSlot(): SlotState? =
        if (localInferenceEngineLazy.isInitialized()) localInferenceEngine.mainSlot.value else null

    internal fun currentVisibleLocalModels(): List<ModelInfo> {
        if (!isLocalModelsEnabled()) return emptyList()
        return LocalSessionModelBridge.visibleLocalModels(
            storedModels = localModelStorage.listModelsSnapshot(),
            overrides = localModelOverrideStore.overrides.value,
            slot = currentLocalMainSlot(),
        )
    }

    fun currentProviderModelsWithLocal(): List<ModelInfo> {
        val persisted = providerManager.providerModels.value
        val visibleLocal = currentVisibleLocalModels()
        if (visibleLocal.isEmpty()) return persisted
        val existingIds = persisted.mapTo(hashSetOf()) { it.id }
        return persisted + visibleLocal.filterNot { it.id in existingIds }
    }

    val settingsStore = DesktopSettingsStore(paths)
    val providerStore = DesktopProviderStore(paths, secretStore)
    val usageStore = DesktopUsageStore(paths, providerStore)
    val llmRouter = DesktopLlmRouter(
        providerStore, usageStore, protocolFactory,
        localEngine = { if (isLocalModelsEnabled()) localInferenceEngine else null },
        localModels = ::currentVisibleLocalModels,
    )
    internal val sessionExecutionGate: SessionExecutionGate = SessionExecutionGate()
    val composerDocumentInbox: ComposerDocumentInbox = ComposerDocumentInbox()
    internal val directoryWorkspaceBusyChecks = DirectoryWorkspaceBusyChecks()

    fun registerDirectoryWorkspaceBusyCheck(check: (String) -> Boolean): AutoCloseable =
        directoryWorkspaceBusyChecks.register(check)

    suspend fun estimateContextUsage(sessionId: String): ContextUsageEstimate =
        wave2S2.estimateContextUsage(sessionId)

    suspend fun estimateDraftDocumentBudget(
        sessionId: String,
        text: String,
        documents: List<MessageDocumentAttachment>,
    ): DraftDocumentBudget =
        wave2S2.estimateDraftDocumentBudget(sessionId, text, documents)

    val chatService = DesktopChatService(
        database, paths, settingsStore, llmRouter, seatbeltExecutor, sessionExecutionGate, ::deleteSessionRecoverably,
    )

    // 与现有桌面服务使用同一 Room 句柄，仓储写入会进入既有会话观察流。
    val agentRepository = AgentRepository(database.agentDao(), database.agentRuleRevisionDao(), database)
    val parameterSchemeRepository = ParameterSchemeRepository(database.parameterSchemeDao())
    internal val localWorkspaceBindings = LocalWorkspaceBindingStore(database)
    val sessionRepository: SessionRepository = DeviceBoundSessionRepository(
        database, localWorkspaceBindings,
        onSessionCreated = { session -> wave2S2.knowledgeAccessPlanner.mountIfAlways(session) },
    )
    val messageRepository = MessageRepository(database.messageDao())
    val skillRepository get() = wave4SysSync.skillRepository
    val stateBoardRepository = StateBoardRepository(database)
    val presetAgents get() = PresetAgents.defaults
    private val libraryRootLock = Mutex()
    internal val indexEvents = FileIndexEventSink { event ->
        wave4SysSync.requireWritable()
        val eligible = when (event) {
            is FileIndexEvent.Changed -> database.fileEntryDao()
                .getActiveByUuid(event.workspaceRootUuid, event.fileUuid)?.let { DocumentReferenceExtractor.supports(it) } == true
            is FileIndexEvent.Deleted -> true
        }
        if (eligible) wave3.pendingDocumentIndexCoordinator.publish(event)
    }
    internal val indexedWorkspace = DesktopS2WorkspaceRepository(
        database, ::ensurePrivateRoot, indexEvents,
        deleteIndexedEntries = { root, files -> wave3.deleteWorkspaceEntries(root, files) },
        requireWritable = wave4SysSync::requireWritable, executionGate = sessionExecutionGate,
    )
    val fileOperationRepository = FileOperationRepository(
        database.fileEntryDao(), database.fileVersionDao(),
        indexEventSink = indexEvents, executionGate = sessionExecutionGate,
    )
    private val workspaceServicesScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val workspaceProjects = paths.dataDir.resolve("projects")
    val sessionWorkspaceResolver = SessionWorkspaceResolver(database.sessionDao(), database.workspaceDao(),
        workspaceProjects, DesktopWorkspaceAccess, resolveSharedPrivateRoot = { source ->
            database.fileEntryDao().getActiveByUuid(source, source)?.takeIf {
                it.isDirectory && it.parentUuid == null && it.materializedPath == "/"
            }?.physicalRootPath?.let(::File)
        }, localWorkspaceBindings = localWorkspaceBindings, materializeMissingProjects = true)

    internal fun observeWorkspaceChanges() =
        database.invalidationTracker.createFlow("sessions", "workspaces", "session_local_workspace_bindings")

    private val sessionDeletion by lazy { DesktopSessionDeletion(this, sessionExecutionGate) }
    internal val storyStudioWorkspaceDeletion by lazy { sessionDeletion.studioWorkspaceDeletion() }

    suspend fun deleteSessionRecoverably(
        sessionId: String,
        retentionMode: SessionFileRetentionMode = SessionFileRetentionMode.DELETE,
        removeWorktree: Boolean = false,
    ): SessionDeletionResult = sessionDeletion.delete(sessionId, retentionMode, removeWorktree)

    suspend fun privateWorkspaceSummary(sessionId: String) = sessionDeletion.summary(sessionId)
    val workspaceDirectoryBrowser = WorkspaceDirectoryBrowser(workspaceProjects, DesktopWorkspaceAccess, database.workspaceDao())

    /** 调用方传入用户选定的目录；后端访问时逐段核验身份。 */
    fun desktopExternalFolderBackend(root: File): DesktopExternalFolderBackend = DesktopExternalFolderBackend(root)

    internal val s2WorkspaceFiles = DesktopWorkspaceFiles(database, sessionWorkspaceResolver, paths.cachesDir, ::resolveS2Workspace)
    val canvasStore: CanvasStore = FileCanvasStore(paths.dataDir.resolve("canvas"), workspaceFiles = s2WorkspaceFiles)
    val sessionArtifacts = FileSessionArtifacts(paths.dataDir.resolve("session-artifacts"), canvasStore, s2WorkspaceFiles)
    private val agentBrowserLock = Any()
    private var agentBrowserInstance: AgentBrowserHost? = null
    private var agentBrowserClosed = false
    val agentBrowser: AgentBrowserHost
        get() = synchronized(agentBrowserLock) {
            check(!agentBrowserClosed && !closed.get()) { "DesktopAppGraph 已关闭，无法初始化浏览器宿主" }
            agentBrowserInstance ?: agentBrowserHostFactory(platformAssets).also { agentBrowserInstance = it }
        }
    internal val isAgentBrowserInitialized: Boolean
        get() = synchronized(agentBrowserLock) { agentBrowserInstance != null }
    internal val desktopWindowHidden = AtomicBoolean(false)
    private val activeSystemTurnCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val recentSystemTurnNotifyNanos = java.util.concurrent.ConcurrentHashMap<String, Long>()

    internal fun beginSystemTurn(sessionId: String) {
        activeSystemTurnCounts.compute(sessionId) { _, count -> (count ?: 0) + 1 }
    }

    internal fun endSystemTurn(sessionId: String) {
        activeSystemTurnCounts.compute(sessionId) { _, count ->
            val next = (count ?: 0) - 1
            if (next > 0) next else null
        }
    }

    internal fun markSystemTurnNotified(sessionId: String) {
        recentSystemTurnNotifyNanos[sessionId] = System.nanoTime()
    }

    internal fun isSystemTurnSuppressingGenericNotice(sessionId: String): Boolean {
        if ((activeSystemTurnCounts[sessionId] ?: 0) > 0) return true
        val last = recentSystemTurnNotifyNanos[sessionId] ?: return false
        return (System.nanoTime() - last) < SYSTEM_TURN_GENERIC_NOTICE_SUPPRESS_NANOS
    }
    val documentReader = DesktopDocumentReader()
    val productionRepository = ProductionRepository(database, s2WorkspaceFiles)
    val sessionExporter = DefaultSessionExporter(
        paths.cachesDir,
        platformAssets,
        DesktopExportSnapshotRenderer,
        messageRepository,
        sessionRepository,
        s2WorkspaceFiles,
        agentName = { agentRepository.getById(it)?.name },
        modelName = { id -> currentProviderModelsWithLocal().firstOrNull { it.id == id }?.name },
    )

    private val gitDirectory = paths.cachesDir.resolve("git-inspect")
    private val gitRunner = DesktopGitInspection(seatbeltExecutor, gitDirectory)
    private val gitInspector = GitInspector(gitRunner, gitRunner, { gitDirectory })
    private val gitLocator = SessionGitWorkspaceLocator(
        ::resolveS2Workspace,
        privateRoot = { id ->
            database.sessionDao().getById(id)?.workspacePath?.takeIf(String::isNotBlank)
                ?: ensurePrivateRoot(id).physicalRootPath
        },
    )
    val gitChangesService = GitChangesService(gitLocator::locate, gitInspector)
    val gitStatusCache = DefaultGitStatusCache(
        gitLocator::locate, gitChangesService::statusTarget, workspaceServicesScope,
        workspaceChanges = { observeWorkspaceChanges() },
    )

    private val mediaLock = Mutex()
    private val workspaceHttp = OkHttpClient()
    internal val s2MediaDownloader = WorkspaceMediaDownloader(workspaceHttp, MediaFetchUrlPolicy { false }, { false })
    internal val comfySubmitterSupport = DesktopComfySubmitterSupport(wave4SysSync.skillCatalog) { sessionId ->
        when (val workspace = resolveS2Workspace(sessionId)) {
            is SessionWorkspace.Directory -> workspace.root
            is SessionWorkspace.Unavailable -> null
            SessionWorkspace.Private -> File(ensurePrivateRoot(sessionId).physicalRootPath)
        }
    }
    val comfyModule by lazy {
        ComfyModule(platformServices.preferences.open("infinity_settings"), secretStore, workspaceHttp,
            s2WorkspaceFiles, s2WorkspaceFiles, paths.dataDir, paths.cachesDir,
            launchProvider = { comfySubmitterSupport.launchProvider() },
            stageWorkspaceDirectory = comfySubmitterSupport::stageWorkspaceDirectory,
        )
    }
    @Volatile private var productionRuntime: ProductionMediaRuntime? = null
    private var mediaQueue: MediaGenerationModule? = null
    private val _installedProductionMediaRuntime = MutableStateFlow<ProductionMediaRuntime?>(null)
    val installedProductionMediaRuntime: StateFlow<ProductionMediaRuntime?> = _installedProductionMediaRuntime.asStateFlow()

    internal fun updateInstalledProductionMediaRuntime(runtime: ProductionMediaRuntime?) {
        _installedProductionMediaRuntime.value = runtime
    }

    internal fun requireInstalledProductionMediaRuntime(): ProductionMediaRuntime =
        checkNotNull(productionRuntime ?: _installedProductionMediaRuntime.value)

    suspend fun productionMediaRuntime(): ProductionMediaRuntime = mediaLock.withLock {
        check(!closed.get()) { "桌面应用图已关闭" }
        productionRuntime?.let {
            if (_installedProductionMediaRuntime.value !== it) updateInstalledProductionMediaRuntime(it)
            return@withLock it
        }
        val queueMessages = loadMediaQueueMessages()
        ProductionMediaRuntime(
            database, providerManager, s2WorkspaceFiles, productionRepository, s2WorkspaceFiles, s2WorkspaceFiles,
            s2MediaDownloader, comfyModule, paths.cachesDir,
            WorkspaceChainMediaOps(paths.cachesDir, s2WorkspaceFiles, s2WorkspaceFiles, DesktopMediaMetadataReader),
            loadShotPlanningMessages(), getQueue = { mediaQueue?.queue },
            installQueue = { registry, bindings, concurrency, available ->
                mediaQueue = MediaGenerationModule(database, registry, bindings, concurrency, available, queueMessages)
            },
            resumeQueue = { mediaQueue?.resume() },
        ).also { runtime ->
            runtime.install()
            productionRuntime = runtime
            updateInstalledProductionMediaRuntime(runtime)
        }
    }

    val composerQueueStore: ComposerQueueStore = FileComposerQueueStore(
        root = paths.dataDir.resolve("composer-queue"),
        openImage = { source ->
            val file = if (source.startsWith("file:")) File(URI(source)) else File(source)
            file.takeIf { it.isAbsolute && it.isFile }?.inputStream()
        },
        isUserPersisted = { sessionId, messageId ->
            database.messageDao().getById(messageId)?.let { it.sessionId == sessionId && it.role == "user" } == true
        },
        applicationScope = workspaceServicesScope,
        panelMessageListener = { productionReviewDispatcher },
    )

    internal val productionReviewScope: CoroutineScope get() = workspaceServicesScope
    internal val productionFileAudit by lazy {
        ProductionFileAudit(RepositoryProductionWorkStore(productionRepository), s2WorkspaceFiles::listProductionMedia)
    }
    @Volatile
    internal var productionReviewStrings: ReviewMessageStrings? = null
    internal val productionReviewDispatcher: ProductionReviewDispatcher by lazy {
        ProductionReviewDispatcher(
            repository = RoomProductionReviewDeliveryStore(database, productionRepository),
            tasks = { withContext(Dispatchers.IO) { RoomMediaTaskStore(database).all().map { it.task } } },
            strings = object : ReviewMessageStrings {
                override fun text(key: String, vararg args: Any): String {
                    val resolved = productionReviewStrings
                        ?: runCatching { runBlocking { loadReviewMessageStrings() } }.getOrNull()?.also {
                            productionReviewStrings = it
                        }
                    return resolved?.text(key, *args) ?: formatFallbackProductionReviewString(key, *args)
                }
            },
            queue = composerQueueStore,
            sessionExists = { database.sessionDao().existsById(it) },
            applicationScope = productionReviewScope,
            auditFiles = { productionFileAudit.scan(it) },
        )
    }

    internal suspend fun resolveS2Workspace(sessionId: String): SessionWorkspace {
        val row = database.sessionDao().getById(sessionId)
        val target = row?.worktreeDirectory ?: return sessionWorkspaceResolver.resolve(sessionId)
        val id = "branch-worktree:$sessionId"
        return try {
            val parent = when (val binding = sessionWorkspaceResolver.resolveBinding(row.id, row.workspaceId)) {
                is SessionWorkspace.Directory -> binding
                is SessionWorkspace.Unavailable -> return binding.copy(workspaceId = id)
                SessionWorkspace.Private -> error("分支的授权工作区不可用")
            }
            val root = DesktopWorkspaceAccess.root(target)
            require(root.toPath().startsWith(parent.root.toPath()) && root != parent.root) { "分支目录越出授权工作区" }
            SessionWorkspace.Directory(WorkspaceEntity(id, WorkspaceEntity.KIND_SHARED, row.title, root.path, row.createdAt), root)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: ExternalFolderException) {
            SessionWorkspace.Unavailable(id, null, failure.message, failure.code)
        } catch (_: NoSuchFileException) {
            SessionWorkspace.Unavailable(id, null, "分支目录不存在", "NOT_FOUND")
        } catch (_: AccessDeniedException) {
            SessionWorkspace.Unavailable(id, null, "分支目录访问被拒绝", "ACCESS_DENIED")
        } catch (_: SecurityException) {
            SessionWorkspace.Unavailable(id, null, "分支目录访问被拒绝", "ACCESS_DENIED")
        } catch (_: Exception) {
            SessionWorkspace.Unavailable(id, null, "分支 worktree 不可用或授权目录已变化")
        }
    }

    private val branchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var ragRuntime: DesktopWave3RagLibraryRuntime
    private lateinit var storyRecordingRuntime: DesktopWave4StoryAndRecordingRuntime
    private lateinit var generationRuntime: DesktopWave2S2Runtime
    val wave2S2: DesktopWave2S2Runtime get() {
        check(!closed.get()) { "DesktopAppGraph 已关闭" }
        return generationRuntime
    }
    val wave2 get() = wave2S2
    val wave3: DesktopWave3RagLibraryRuntime get() {
        check(!closed.get()) { "DesktopAppGraph 已关闭" }
        return ragRuntime
    }
    val ragLibrary get() = wave3
    internal val wave4StoryRecording get() = storyRecordingRuntime
    internal val theaterRuntime get() = wave4StoryRecording.theater
    internal val recordingRuntime get() = wave4StoryRecording.recording
    internal val recordingController get() = wave4StoryRecording.recordingController
    internal val recordingExporter get() = wave4StoryRecording.recordingExporter
    internal val recordingActivityMonitor: RecordingActivityMonitor get() = wave4StoryRecording
    internal val recordingMaintenanceGate: RecordingMaintenanceGate get() = wave4StoryRecording
    val backupRuntime get() = wave4SysSync.backupRuntime
    val backupRepository get() = wave4SysSync.backupRepository
    val syncSessionController get() = wave4SysSync.syncSessionController
    val scheduledTaskController get() = wave4SysSync.scheduledTaskController
    val skillCatalog get() = wave4SysSync.skillCatalog
    val skillCatalogPort get() = wave4SysSync.skillCatalogPort
    val mcpSkillRegistry get() = wave2S2.mcpSkillRegistry
    val mcpConnectionSettings get() = wave4SysSync.mcpConnectionSettings
    val generationCoordinator get() = wave2S2.generationCoordinator
    val sessionManager get() = wave2S2.sessionManager
    val messageManager get() = wave2S2.messageManager
    val toolExecutor get() = wave2S2.toolExecutor
    val approvalManager get() = wave2S2.approvalManager
    val skillRegistry get() = wave2S2.skillRegistry
    val backgroundJobManager get() = wave2S2.backgroundJobManager
    val contextCompactionService get() = wave2S2.contextCompactionService
    val agentNetworkAccess get() = wave2S2.agentNetworkAccess
    val builtinExecService get() = wave2S2.builtinExecService
    private val _activeTheaterLiveState = MutableStateFlow<Map<String, StoryOrchestratorLiveState>>(emptyMap())
    internal val activeTheaterLiveState: StateFlow<Map<String, StoryOrchestratorLiveState>> =
        _activeTheaterLiveState.asStateFlow()

    internal fun registerTheaterLiveState(
        hostId: String,
        state: StateFlow<StoryOrchestratorLiveState>,
    ): AutoCloseable {
        fun publish(live: StoryOrchestratorLiveState) {
            _activeTheaterLiveState.update { current ->
                val active = live.phase != StoryOrchestratorPhase.IDLE && !live.activeRunId.isNullOrBlank()
                if (active) current + (hostId to live) else current - hostId
            }
        }
        publish(state.value)
        val job = workspaceServicesScope.launch {
            state.collect(::publish)
        }
        return AutoCloseable {
            job.cancel()
            _activeTheaterLiveState.update { it - hostId }
        }
    }

    internal val s2BranchPlans = BranchPlanLedger(database, sessionExecutionGate)
    val branchSessionService by lazy { BranchSessionService(
        database = database,
        plans = s2BranchPlans,
        questions = wave2S2.questions,
        scope = branchScope,
        coordinator = wave2S2.generationCoordinator,
        store = wave2S2.store,
        messages = wave2S2.messageBridge,
        load = wave2S2::loadGenerationSession,
        ensurePrivateRoot = { wave2S2.ensurePrivateRoot(it) },
        worktrees = wave2S2.worktrees,
        mailbox = wave2S2.mailbox,
        gate = sessionExecutionGate,
        track = {},
        worktreeFailedText = { detail ->
            runCatching { runBlocking { getString(Res.string.branch_worktree_failed, detail) } }
                .getOrDefault("工作目录准备失败：$detail")
        },
        subagentTitle = { parentId, runId -> wave2S2.subagentLauncher.read(parentId, runId).description },
        reconcileSharedSource = { rootUuid, _ -> reconcileSharedWorkspaceRoot(rootUuid) },
        historyBranches = BranchSessionUseCase(database),
        activateSession = chatService::selectSession,
    ) }

    val theaterService = DesktopTheaterService(database, storyCatalogRepository, storyRoomManager, storyAccessPolicy,
        storyRunStore, storyLlmGateway ?: DesktopStoryLlmGateway(llmRouter, settingsStore), settingsStore)
    val syncService = DesktopSyncService(paths, database, secretStore, settingsStore, providerStore, syncLanProvider,
        beforeRestore = {
            startStage2()
            stage2Ready.await()
            checkTheaterIdleForRestore()
            checkSubagentsIdleForRestore()
            check(chatService.sessions.value.none { it.isGenerating } &&
                (!::generationRuntime.isInitialized || generationCoordinator.active.value == null)) { "请先结束聊天与剧场生成" }
            if (::storyRecordingRuntime.isInitialized) {
                syncRestoreLease.set(storyRecordingRuntime.acquireMaintenanceLease("sync-restore"))
            }
        },
        afterRestore = { syncRestoreLease.getAndSet(null)?.release() },
        onRestoreSettled = { syncRestoreLease.getAndSet(null)?.release() },
    )

    private fun currentEmbeddingSpaceKey() = if (::ragRuntime.isInitialized) wave3.embeddingSpaceKey() else null

    /**
     * Stage 1（窗前同步最小必要装配）：确保 `platformRuntime`、`ragRuntime`、`storyRecordingRuntime` 与 `generationRuntime`
     * 轻量外壳全部同步就绪（严禁 `UninitializedPropertyAccessException`）；重型磁盘恢复、原生桥与网络发现下沉至 [startStage2]。
     */
    private suspend fun assembleStage1(embeddingHttp: HttpClient?, deferStage2: Boolean) {
        if (installGlobalTimeouts) {
            LocalSessionModelBridge.bindRuntimeWithOwner(
                this,
                slotReader = ::currentLocalMainSlot,
                enabledReader = ::isLocalModelsEnabled,
                storedModelsReader = localModelStorage::listModelsSnapshot,
                overridesReader = { localModelOverrideStore.overrides.value },
            )
        }
        platformRuntime = DesktopPlatformServices(
            paths, database, secretStore, platformPaths, platformAssets, preferences, installGlobalTimeouts,
            localRuntimeSlot = ::currentLocalMainSlot,
            localRuntimeEnabled = ::isLocalModelsEnabled,
            localRuntimeStoredModels = localModelStorage::listModelsSnapshot,
            localRuntimeOverrides = { localModelOverrideStore.overrides.value },
            deferStartupWork = deferStage2,
        )
        settleDesktopRealtimeOnboarding(onboardingStateStore, database, providerManager)
        runCatching { settleStaleOnboardingFirstChat(onboardingStateStore, database) }
        ragRuntime = DesktopWave3RagLibraryRuntime.create(
            database, platformPaths, preferences, providerManager, providerRouter, sessionExecutionGate,
            ensureLibraryRoot = ::ensureLibraryRoot,
            visibleMounts = { id -> wave2S2.visibleMounts(id) },
            liveSession = { id -> if (::generationRuntime.isInitialized) wave2S2.store.getSession(id) else null },
            // 引擎构造只创建后端实例，首次加载模型时才调用 JNI。
            localEngine = if (AppBuildInfo.localInferenceAvailable) localInferenceEngine else null,
            httpClient = embeddingHttp,
        )
        storyRecordingRuntime = DesktopWave4StoryAndRecordingRuntime.open(
            platformPaths, preferences, platformAssets,
            recordingFactory = {
                DesktopRecordingRuntime(
                    platformPaths, preferences, platformAssets, libraryBackend = recordingLibraryBackend(),
                    resolveCloudModel = { preferredCloudModelId ->
                        resolveRecordingCloudRoute(
                            preferredCloudModelId = preferredCloudModelId,
                            quickModelId = providerManager.summaryModelId.value,
                            resolveModel = { id -> providerRouter.resolve(id) },
                        )
                    },
                    listCloudModelOptions = {
                        listRecordingCloudModelOptions(
                            models = providerManager.providerModels.value,
                            providers = providerManager.providers.value,
                        )
                    },
                    readQuickCloudModelLabel = { available ->
                        resolveRecordingQuickCloudModelLabel(
                            quickModelId = providerManager.summaryModelId.value,
                            availableCloudModels = available,
                            resolveModel = { id -> providerRouter.resolve(id) },
                        )
                    },
                    cloudProtocol = { providerRouter.createProtocol(it, "recording") },
                    localModel = {
                        currentLocalMainSlot()?.takeIf { isLocalModelsEnabled() && it.isLoaded }
                    },
                    localProtocol = { name, prefix -> LocalProtocol(localInferenceEngine, name, assistantPrefix = prefix) },
                    listLocalModelOptions = {
                        if (AppBuildInfo.localInferenceAvailable) {
                            listRecordingLocalModelOptions(
                                localInferenceAvailable = true,
                                storedModels = localModelStorage.listModelsSnapshot(),
                                overrides = localModelOverrideStore.overrides.value,
                                mainSlot = currentLocalMainSlot(),
                                catalog = ModelCatalogRuntime.localRecommendations,
                            )
                        } else emptyList()
                    },
                    readPreferredLocalModel = { localModelOverrideStore.preferredRecordingModel.value },
                    writePreferredLocalModel = localModelOverrideStore::setPreferredRecordingModel,
                    localTargetResolver = {
                        if (isLocalModelsEnabled()) {
                            resolveRecordingLocalTarget(
                                localInferenceAvailable = true,
                                localModelsEnabled = true,
                                storedModels = localModelStorage.listModelsSnapshot(),
                                overrides = localModelOverrideStore.overrides.value,
                                mainSlot = currentLocalMainSlot(),
                                preferredName = localModelOverrideStore.preferredRecordingModel.value,
                            )
                        } else null
                    },
                    hotwordKnowledgeSource = InfinityRecordingHotwordKnowledgeSource(
                        fileDao = { database.fileEntryDao() },
                        kgNodeDao = { database.kgNodeDao() },
                        ensureRoot = {
                            backupRuntime.state.first { it == BackupStartupState.Ready }
                            ensureLibraryRoot()
                        },
                        cacheDirectory = { platformPaths.cacheDir },
                    ),
                    onLocalSessionChanged = { sessionId, deleted ->
                        workspaceServicesScope.launch(Dispatchers.IO) {
                            runCatching { realtimeSyncCoordinator.publishLocalRecording(sessionId, deleted) }
                        }
                    },
                    restoreGate = if (deferStage2) ({ stage2StartGate.await() }) else null,
                )
            },
        )
        generationRuntime = DesktopWave2S2Runtime(
            this,
            sessionExecutionGate,
            providerRouter,
            workspaceHttp,
            enableBrowserTools = enableBrowserTools,
            systemTurnNotifier = systemTurnNotifier,
        )
        generationRuntime.recoverAfterOpening()
    }

    /** 触发窗后 Stage 2 后台并行初始化（幂等，多次调用安全）。 */
    fun startStage2() {
        stage2StartGate.complete(Unit)
        if (!stage2Started.compareAndSet(false, true)) return
        if (closed.get()) {
            stage2Ready.complete(Unit)
            return
        }
        workspaceServicesScope.launch(Dispatchers.IO) {
            runStage2Internal()
        }
    }

    private suspend fun runStage2Internal() {
        suspend fun runStage2Branch(name: String, block: suspend () -> Unit) {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                InfinityLogger.logError("桌面 Stage2 子任务失败：$name", failure)
            }
        }
        try {
            kotlinx.coroutines.supervisorScope {
                if (loadNativeBridgesInStage2) {
                    launch(Dispatchers.IO) {
                        runStage2Branch("nativeBridges") {
                            runCatching { WkBridgeNative.load() }
                                .onFailure { InfinityLogger.logError("WkBridgeNative 后台加载失败", it) }
                            runCatching { MacPtyBridge.load() }
                                .onFailure { InfinityLogger.logError("MacPtyBridge 后台加载失败", it) }
                            nativeBridgesLoaded.set(true)
                        }
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("platformDeferredWork") {
                        platformRuntime.startDeferredWork()
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("legacyForeignWorkspaceCleanup") {
                        if (backupRuntime.state.value == BackupStartupState.Ready) {
                            LegacyForeignWorkspaceCleanup(database, isDesktop = true).recover()
                        }
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("upgradePresetAgentAvatars") {
                        upgradePresetAgentAvatars(database.agentDao())
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("storyRunRecover") {
                        storyRunStore.recover()
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("chromeMcpPreset") {
                        DesktopChromeMcpPreset.ensureSeeded(
                            preferences = preferences.open(com.promenar.infinity.util.LocaleStore.PREFERENCES_NAME),
                            skillRepository = skillRepository,
                        )
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("sessionDeletion") {
                        if (backupRuntime.state.value == BackupStartupState.Ready) {
                            sessionDeletion.recoverPhysical()
                            sessionDeletion.resumeAfterStartup()
                        }
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("productionReview") {
                        if (productionReviewStrings == null) {
                            productionReviewStrings = runCatching { loadReviewMessageStrings() }.getOrNull()
                        }
                        productionReviewDispatcher.reconcileAll()
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("subagentAndBranchRecover") {
                        generationRuntime.recoverSubagents()
                        branchSessionService.recover()
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("schedulesAndSkills") {
                        wave4SysSync.startSchedules()
                        wave4SysSync.startSkillStoreWork()
                    }
                }
                launch(Dispatchers.IO) {
                    runStage2Branch("realtimeSync") {
                        realtimeSyncCoordinator.registry.attachSettingsRemoteSyncBridge(settingsRemoteSyncBridge)
                        realtimeSyncCoordinator.attachRecordingSync(
                            store = recordingRuntime.recordingStore,
                            onProjected = { states ->
                                recordingRuntime.controller.reloadFromDisk()
                                recordingRuntime.controller.updateAudioSyncStates(states)
                            },
                            ensureM4aForSync = { session ->
                                runCatching {
                                    recordingRuntime.archiveCoordinator.archiveSession(
                                        session,
                                        com.promenar.infinity.recording.contracts.RecordingArchivePolicy.KEEP_PCM,
                                    )
                                }
                                recordingRuntime.recordingStore.archiveAudio(session.id).takeIf { it.isFile && it.length() > 0L }
                            },
                            onSyncModeChanged = { mode ->
                                recordingRuntime.controller.setSyncMode(mode)
                            },
                        )
                        workspaceServicesScope.launch {
                            launch {
                                settingsRemoteSyncBridge.changes("settings/language").collect {
                                    platformServices.localeController.reload()
                                }
                            }
                            settingsRemoteSyncBridge.changes("settings/skills").collect { revision ->
                                if (revision > 0L) wave4SysSync.skillStoreRepository.reloadSyncedPreferences()
                            }
                        }
                        workspaceServicesScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            collectDesktopOnboardingRealtimeSync(
                                realtimeSyncCoordinator.remoteAppliedDomains, onboardingStateStore, database, providerManager,
                            )
                        }
                        wave4SysSync.startRealtimeWork()
                        workspaceServicesScope.launch {
                            if (onboardingStateStore.state.value.step != OnboardingStep.COMPLETED) {
                                // 协调器完成启动投影后发布已配对对端，补查此次投影落盘的数据。
                                realtimeSyncCoordinator.status.first { it.pairedPeers.isNotEmpty() }
                                settleDesktopRealtimeOnboarding(onboardingStateStore, database, providerManager)
                            }
                        }
                        com.promenar.infinity.data.sync.realtime.ChatStoreRemoteSyncBridge(
                            database = database,
                            sessionRepository = sessionRepository,
                            chatStore = wave2S2.store,
                            isSessionBusy = { sessionId ->
                                generationCoordinator.isSessionBusy(sessionId) ||
                                    chatService.sessions.value.any { it.id == sessionId && it.isGenerating }
                            },
                            remoteTriggers = realtimeSyncCoordinator.remoteAppliedDomains,
                        ).start(workspaceServicesScope)
                    }
                }
            }
            if (installGlobalTimeouts && isLocalModelsEnabled() && localModelSlotStore.readAutoLoadOnStartup()) {
                workspaceServicesScope.launch {
                    val slots = try {
                        localModelSlotStore.readRestorableSlotPaths(
                            localModelsEnabled = isLocalModelsEnabled(),
                            fileExists = { File(it).isFile },
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        InfinityLogger.logError("桌面本地模型槽位读取失败", failure)
                        return@launch
                    }
                    slots.forEach { (slot, path) ->
                        try {
                            if (isLocalModelsEnabled()) localInferenceEngine.loadModel(slot, path).getOrThrow()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            InfinityLogger.logError("桌面本地模型槽位恢复失败：$slot", failure)
                        } catch (failure: LinkageError) {
                            InfinityLogger.logError("桌面本地模型原生库加载失败：$slot", failure)
                        }
                    }
                }
            }
        } finally {
            stage2Ready.complete(Unit)
        }
    }

    internal suspend fun ensureLibraryRoot(): FileEntry = libraryRootLock.withLock {
        val dao = database.sessionDao()
        val existing = dao.getById(LIBRARY_SESSION)
        if (existing == null) {
            wave4SysSync.requireWritable()
            val now = System.currentTimeMillis()
            dao.insert(SessionEntity(LIBRARY_SESSION, SYSTEM_AGENT, "资料库", createdAt = now, updatedAt = now))
        } else {
            check(existing.agentId == SYSTEM_AGENT && existing.workspaceId == null) { "资料库会话身份无效" }
        }
        ensurePrivateRoot(LIBRARY_SESSION)
    }

    internal suspend fun ensurePrivateRoot(sessionId: String): FileEntry = withContext(Dispatchers.IO) {
        sessionExecutionGate.withNewSessionAdmission(sessionId) {
            val dao = database.fileEntryDao()
            val row = checkNotNull(database.sessionDao().getById(sessionId)) { "会话不存在" }
            val existing = row.workspaceRootUuid?.let { rootId ->
                checkNotNull(dao.getActiveByUuid(rootId, rootId)?.takeIf {
                    it.isDirectory && it.parentUuid == null && it.materializedPath == "/"
                }) { "会话工作区根引用无效" }
            }
            if (existing == null) wave4SysSync.requireWritable()
            val legacyPath = row.workspacePath?.takeIf { it.isNotBlank() && row.workspaceId == null }
            val root = if (existing != null) DesktopWorkspaceAccess.root(existing.physicalRootPath)
            else if (legacyPath != null) DesktopWorkspaceAccess.root(legacyPath)
            else paths.workspacesDir.resolve(Sha256Utils.hash(sessionId)).let {
                Files.createDirectories(it.toPath())
                DesktopWorkspaceAccess.root(it.path)
            }
            if (existing != null) {
                check(File(existing.physicalRootPath).canonicalFile == root) { "会话目录已变化" }
                return@withNewSessionAdmission existing
            }
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            dao.ensureSessionRoot(FileEntry(
                uuid = id, workspaceRootUuid = id, parentUuid = null, name = root.name,
                hash = PersistentFileIdentity.read(root.toPath()), isDirectory = true,
                physicalRootPath = root.path, materializedPath = "/", createdAt = now, updatedAt = now,
            ), sessionId)
        }
    }

    internal fun recordingLibraryBackend() = object : RecordingLibraryBackend {
        private suspend fun root(): FileEntry {
            backupRuntime.state.first { it == BackupStartupState.Ready }
            return ensureLibraryRoot()
        }

        override suspend fun find(id: String): RecordingDocument? {
            val root = root()
            return indexedWorkspace.getByUuid(root.uuid, id)?.let { RecordingDocument(it.materializedPath, it.hash) }
        }

        override suspend fun create(id: String, filename: String, content: ByteArray): RecordingDocument {
            val root = root()
            val entry = indexedWorkspace.createFileInWorkspaceStreaming(
                root.uuid, id, filename, LOCAL_RECORDING_MIME, root.uuid, "/$filename", content.size.toLong(),
            ) { it.write(content) }
            return RecordingDocument(entry.materializedPath, entry.hash)
        }

        override suspend fun update(id: String, base: RecordingDocument, content: String): RecordingDocument {
            val root = root()
            wave4SysSync.requireWritable()
            val write = fileOperationRepository.writeFileAtomicExact(root.uuid, id, content, LIBRARY_SESSION, base.hash)
            check(write is WriteResult.Success) { "资料文档版本冲突" }
            return RecordingDocument(base.path, write.newHash)
        }

        override suspend fun confirm(id: String) = indexedWorkspace.confirmCreatedEntry(root().uuid, id)

        override suspend fun remove(id: String) = indexedWorkspace.permanentDelete(root().uuid, id)
    }

    private suspend fun reconcileSharedWorkspaceRoot(rootUuid: String) = withContext(Dispatchers.IO) {
        sessionExecutionGate.withWorkspaceAdmission(rootUuid) {
            val dao = database.fileEntryDao()
            val root = dao.getActiveByUuid(rootUuid, rootUuid)?.takeIf {
                it.isDirectory && it.parentUuid == null && it.materializedPath == "/"
            } ?: return@withWorkspaceAdmission
            val rootPath = File(root.physicalRootPath).toPath()
            WorkspaceMutationCoordinator.withIndexedMutation(rootPath, root.hash) {
                wave4SysSync.requireWritable()
                val after = scanDesktopWorkspaceTree(rootPath)
                val existing = dao.getSubtree(rootUuid, "/", false).filter { it.uuid != rootUuid }
                val existingByUuid = existing.associateBy { it.uuid }
                val indexed = existing.map {
                    IndexedWorkspaceNode(it.uuid, it.parentUuid, it.materializedPath, it.isDirectory, it.sizeBytes, it.hash)
                }
                val canonicalRoot = rootPath.toFile().canonicalFile.toPath()
                val plan = WorkspaceReconcilePlanner.plan(indexed, before = null, after = after) { virtualPath ->
                    runCatching {
                        val candidate = canonicalRoot.resolve(virtualPath.trimStart('/'))
                        if (!candidate.normalize().startsWith(canonicalRoot)) return@runCatching null
                        var cursor = canonicalRoot
                        for (segment in virtualPath.trim('/').split('/').filter(String::isNotEmpty)) {
                            cursor = cursor.resolve(segment)
                            if (Files.isSymbolicLink(cursor)) return@runCatching null
                        }
                        val attrs = Files.readAttributes(cursor, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                        if (!attrs.isRegularFile) return@runCatching null
                        Sha256Utils.hashFile(cursor.toFile())
                    }.getOrNull()
                }
                if (plan.isEmpty) return@withIndexedMutation
                val now = System.currentTimeMillis()
                val deletedIds = plan.deletes.map { it.uuid }
                if (deletedIds.isNotEmpty()) {
                    wave3.deleteWorkspaceEntries(rootUuid, deletedIds)
                }
                val pathToUuid = mutableMapOf("/" to rootUuid)
                val moveTargets = plan.moves.associate { it.uuid to it.to }
                existing.filter { it.uuid !in deletedIds }.forEach { entry ->
                    pathToUuid[moveTargets[entry.uuid] ?: entry.materializedPath] = entry.uuid
                }
                val insertUuids = plan.inserts.associate { it.path to UUID.randomUUID().toString() }
                pathToUuid.putAll(insertUuids)
                val inserts = plan.inserts.map { item ->
                    val parentPath = item.path.substringBeforeLast('/').ifEmpty { "/" }
                    val name = item.path.substringAfterLast('/')
                    val uuid = insertUuids.getValue(item.path)
                    FileEntry(
                        uuid = uuid,
                        workspaceRootUuid = rootUuid,
                        parentUuid = pathToUuid[parentPath] ?: rootUuid,
                        name = name,
                        hash = if (item.isDirectory) {
                            runCatching {
                                PersistentFileIdentity.read(rootPath.resolve(item.path.trimStart('/')))
                            }.getOrDefault("")
                        } else item.hash,
                        mimeType = if (item.isDirectory) null else URLConnection.guessContentTypeFromName(name) ?: "application/octet-stream",
                        sizeBytes = item.sizeBytes,
                        isDirectory = item.isDirectory,
                        physicalRootPath = root.physicalRootPath,
                        materializedPath = item.path,
                        createdAt = now,
                        updatedAt = now,
                    )
                }
                val updatesByUuid = plan.updates.associateBy { it.uuid }
                val updatedIds = (updatesByUuid.keys + moveTargets.keys).distinct()
                val updates = updatedIds.mapNotNull { id ->
                    val old = existingByUuid[id] ?: return@mapNotNull null
                    val newPath = moveTargets[id] ?: old.materializedPath
                    val parentPath = newPath.substringBeforeLast('/').ifEmpty { "/" }
                    val update = updatesByUuid[id]
                    old.copy(
                        parentUuid = pathToUuid[parentPath] ?: rootUuid,
                        name = newPath.substringAfterLast('/'),
                        materializedPath = newPath,
                        sizeBytes = update?.sizeBytes ?: old.sizeBytes,
                        hash = update?.hash ?: old.hash,
                        updatedAt = now,
                        vectorizedAt = if (update != null) null else old.vectorizedAt,
                        kgExtractedAt = if (update != null) null else old.kgExtractedAt,
                    )
                }
                if (inserts.isNotEmpty() || updates.isNotEmpty()) {
                    dao.commitCommandReconcile(inserts, updates)
                }
                (inserts + updates).filter { !it.isDirectory && !isGitInternalWorkspacePath(it.materializedPath) }.forEach { entry ->
                    indexEvents.publish(FileIndexEvent.Changed(rootUuid, entry.uuid, entry.hash, entry.updatedAt.coerceAtLeast(1)))
                }
            }
        }
    }

    private fun scanDesktopWorkspaceTree(root: Path): WorkspaceTreeSnapshot {
        val attributes = Files.readAttributes(root, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        if (attributes.isSymbolicLink || !attributes.isDirectory) {
            throw SecurityException("工作区根目录身份无效")
        }
        val nodes = LinkedHashMap<String, WorkspaceScanNode>()
        val reserved = LinkedHashMap<String, WorkspaceScanNode>()
        fun walk(dir: Path, prefix: String, inReserved: Boolean) {
            val children = try {
                Files.newDirectoryStream(dir).use { stream -> stream.sortedBy { it.fileName.toString() } }
            } catch (_: NoSuchFileException) {
                return
            } catch (_: NotDirectoryException) {
                return
            }
            for (child in children) {
                val text = child.fileName.toString()
                val path = "$prefix/$text"
                val childAttrs = try {
                    Files.readAttributes(child, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                } catch (_: NoSuchFileException) {
                    continue
                }
                val isReserved = inReserved || isReservedWorkspaceName(text)
                val kind = when {
                    !isIndexableWorkspaceName(text) -> WorkspaceScanKind.UNSUPPORTED
                    childAttrs.isSymbolicLink || childAttrs.isOther -> WorkspaceScanKind.UNSUPPORTED
                    childAttrs.isDirectory -> WorkspaceScanKind.DIRECTORY
                    childAttrs.isRegularFile -> WorkspaceScanKind.FILE
                    else -> WorkspaceScanKind.UNSUPPORTED
                }
                val node = WorkspaceScanNode(
                    kind = kind,
                    sizeBytes = if (kind == WorkspaceScanKind.FILE) childAttrs.size() else 0L,
                    modifiedNanos = childAttrs.lastModifiedTime().to(TimeUnit.NANOSECONDS),
                    fileKey = childAttrs.fileKey()?.toString(),
                )
                (if (isReserved) reserved else nodes)[path] = node
                if (kind == WorkspaceScanKind.DIRECTORY) walk(child, path, isReserved)
            }
        }
        walk(root, "", inReserved = false)
        return WorkspaceTreeSnapshot(nodes, reserved)
    }

    private fun formatFallbackProductionReviewString(key: String, vararg args: Any): String {
        val template = when (key) {
            "intro" -> "制作面板审阅意见已提交，请按以下反馈推进："
            "title" -> "第 %1\$s 轮审阅"
            "approve" -> "已通过"
            "reject" -> "未通过"
            "suggest" -> "修改建议"
            "open" -> "待处理事项"
            "overflow" -> "另有其他未展示事项（共 %1\$s 项）"
            "episode" -> "第%1\$s集 %2\$s"
            "shot" -> "%1\$s 镜头 %2\$s %3\$s"
            "take" -> "%1\$s 候选 #%2\$s"
            "asset" -> "资产 %1\$s v%2\$s"
            "asset_look" -> "资产 %1\$s 造型 %2\$s"
            "asset_views" -> "资产 %1\$s 多视图"
            "script" -> "%1\$s 剧本"
            "scene" -> "%1\$s 场次 %2\$s %3\$s"
            "cut" -> "%1\$s 剪辑 #%2\$s"
            "change" -> "%1\$s 变更请求（%2\$s）"
            "failed" -> "任务 %1\$s（%2\$s）失败：%3\$s"
            "canceled" -> "任务 %1\$s（%2\$s）已取消"
            "rejected" -> "%1\$s 尚未通过"
            "cost" -> "%1\$s 已累计生成 %2\$s 次"
            "project" -> "项目 %1\$s"
            "field_title" -> "标题"
            "field_size" -> "景别"
            "field_durationSeconds" -> "时长"
            "field_camera" -> "机位"
            "field_cameraMovement" -> "运镜"
            "field_visual" -> "画面"
            "field_performance" -> "表演"
            "field_dialogue" -> "台词"
            "field_sound" -> "声音"
            "field_transition" -> "转场"
            "field_continuity" -> "连戏"
            "field_appearances" -> "出场"
            "field_locationAssetId" -> "场景资产"
            "field_propAssetIds" -> "道具资产"
            else -> return if (args.isEmpty()) key else "$key: ${args.joinToString(", ")}"
        }
        return if (args.isEmpty()) template else runCatching {
            String.format(Locale.getDefault(), template, *args)
        }.getOrElse { "$template (${args.joinToString(", ")})" }
    }

    internal suspend fun beforeRestore() {
        check(!closed.get()) { "桌面应用图已关闭" }
        startStage2()
        stage2Ready.await()
        checkTheaterIdleForRestore()
        checkSubagentsIdleForRestore()
        check(chatService.sessions.value.none { it.isGenerating } &&
            generationCoordinator.active.value == null && generationCoordinator.sessions.value.keys.none(generationCoordinator::isSessionBusy)) { "请先结束聊天与剧场生成" }
        check(backgroundJobManager.observe(null).first().all { it.state.isTerminal }) { "请先结束后台任务" }
        val indexing = wave3.vectorizationQueue.state.value
        check(!indexing.isProcessing && indexing.activeTaskIds.isEmpty()) { "请先等待资料索引结束" }
        backupRestoreLease.set(wave4StoryRecording.acquireMaintenanceLease("backup-restore"))
    }

    private suspend fun checkTheaterIdleForRestore() {
        val hasActiveLiveTheater = activeTheaterLiveState.value.values.any {
            it.phase != StoryOrchestratorPhase.IDLE && !it.activeRunId.isNullOrBlank()
        } || theaterService.orchestrator.liveState.value.let {
            it.phase != StoryOrchestratorPhase.IDLE && !it.activeRunId.isNullOrBlank()
        }
        check(!hasActiveLiveTheater &&
            theaterService.rooms.value.none { it.isGenerating } &&
            database.storyRoomDao().getActiveRuns().isEmpty()) {
            "请先结束剧场运行，再恢复应用数据"
        }
    }

    private fun checkSubagentsIdleForRestore() {
        check(!::generationRuntime.isInitialized || generationRuntime.subagentLauncher.activeRuns.value.isEmpty()) {
            "请先结束子代理任务，再恢复应用数据"
        }
    }

    private suspend fun afterRestore() {
        wave1.reloadAfterRestore()
        runCatching {
            com.promenar.infinity.onboarding.settleOnboardingRestore(
                store = onboardingStateStore,
                committed = true,
                persistLanguage = { tag -> localeStore.apply(tag, platformServices.localeController) },
            )
            com.promenar.infinity.onboarding.settleStaleOnboardingFirstChat(onboardingStateStore, database)
        }
        runCatching {
            DesktopChromeMcpPreset.ensureSeeded(
                preferences = preferences.open(com.promenar.infinity.util.LocaleStore.PREFERENCES_NAME),
                skillRepository = skillRepository,
            )
        }
        providerStore.reload()
        wave2S2.reloadAfterRestore()
        (wave3.libraryKnowledgeSource as? com.promenar.infinity.data.library.DefaultLibraryKnowledgeSource)
            ?.invalidateCachedRoot()
        backupRestoreLease.getAndSet(null)?.release() ?: wave4StoryRecording.reloadRecordingIfPaused()
        resumeRestoredIndex.set(true)
    }

    private suspend fun onRestoreSettled() {
        backupRestoreLease.getAndSet(null)?.release()
        wave4StoryRecording.reloadRecordingIfPaused()
        if (resumeRestoredIndex.getAndSet(false)) wave3.resumeAfterRestore()
    }

    // 仅返回脱敏后的元数据摘要，绝不向 UI 暴露明文凭据。
    suspend fun listCredentialsSummary(): List<DesktopCredentialSummary> = withContext(Dispatchers.IO) {
        val providerItems = providerStore.state.value.providers.map { p ->
            DesktopCredentialSummary(
                id = "provider:${p.id}",
                title = "${p.name} API Key",
                subtitle = "macOS Keychain · ${p.baseUrl}",
                category = "API_KEY",
                hasSecret = p.hasApiKey,
            )
        }
        val sshItems = database.sshHostDao().observeHosts().first().map { host ->
            DesktopCredentialSummary(
                id = "ssh:${host.id}",
                title = host.alias.ifBlank { host.hostname },
                subtitle = "${host.username}@${host.hostname}:${host.port} · ${host.authType}",
                category = "SSH_HOST",
                hasSecret = true,
            )
        }
        val keychainItems = database.keychainDao().observeEntries().first().map { entry ->
            DesktopCredentialSummary(
                id = "keychain:${entry.id}",
                title = entry.name,
                subtitle = listOfNotNull(entry.category, entry.username, entry.url).joinToString(" · "),
                category = entry.category,
                hasSecret = true,
            )
        }
        providerItems + sshItems + keychainItems
    }

    // 数据库句柄负责按序关闭 Room、文件锁和进程内路径占用。
    @Synchronized
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        stage2StartGate.cancel()
        stage2Ready.complete(Unit)
        val initializedBrowser = synchronized(agentBrowserLock) {
            agentBrowserClosed = true
            agentBrowserInstance.also { agentBrowserInstance = null }
        }
        DesktopImageLoader.unbindWorkspaceMediaResolver(this)
        LocalSessionModelBridge.unbindRuntime(this)
        // 若调用方位于 Swing EDT，先在当前线程收口浏览器宿主，避免 IO 协程反派回阻塞中的 EDT 形成死锁。
        val browserForIoClose = if (initializedBrowser != null && javax.swing.SwingUtilities.isEventDispatchThread()) {
            runCatching { runBlocking { initializedBrowser.shutdown() } }
            null
        } else {
            initializedBrowser
        }
        runBlocking(Dispatchers.IO) {
            closeDesktopResources(
                { wave4SysSync.stopWork() },
                { syncService.shutdown() },
                { branchScope.coroutineContext[Job]?.cancelAndJoin() },
                { chatService.shutdown() },
                { theaterService.shutdown() },
                { if (::generationRuntime.isInitialized) generationRuntime.stopWork() },
                { workspaceServicesScope.coroutineContext[Job]?.cancelAndJoin() },
                { if (::ragRuntime.isInitialized) ragRuntime.stopWork() },
                { if (::storyRecordingRuntime.isInitialized) storyRecordingRuntime.shutdown() },
                {
                    if (localInferenceEngineLazy.isInitialized()) {
                        val engine = localInferenceEngine
                        try {
                            closeDesktopResources(*SlotType.entries.map { slot ->
                                suspend { engine.unloadModel(slot) }
                            }.toTypedArray())
                        } finally {
                            engine.release()
                        }
                    }
                },
                {
                    backupRestoreLease.set(null)
                    syncRestoreLease.set(null)
                    _activeTheaterLiveState.value = emptyMap()
                },
                { browserForIoClose?.shutdown() },
                {
                    mediaLock.withLock {
                        closeDesktopResources({ productionRuntime?.shutdown() }, { mediaQueue?.shutdown() })
                        productionRuntime = null
                        updateInstalledProductionMediaRuntime(null)
                    }
                },
                { productionRepository.shutdown() },
                { if (::generationRuntime.isInitialized) generationRuntime.closeNetwork() },
                { if (::ragRuntime.isInitialized) ragRuntime.closeNetwork() },
                { wave4SysSync.closeNetwork() },
                {
                    workspaceHttp.dispatcher.cancelAll()
                    workspaceHttp.connectionPool.evictAll()
                    workspaceHttp.dispatcher.executorService.shutdown()
                },
                { usageStore.close() },
                { if (::platformRuntime.isInitialized) platformRuntime.close() },
                { preferences.flushPendingWrites() },
                { databaseHandle.close() },
            )
        }
    }

    companion object {
        fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
            deferStage2: Boolean = false,
            loadNativeBridges: Boolean = false,
        ): DesktopAppGraph = open(
            paths = paths,
            secretStore = MacKeychainSecretStore(indexFile = paths.dataDir.resolve("secret-index.json")),
            deferStage2 = deferStage2,
            loadNativeBridgesInStage2 = loadNativeBridges,
        )

        /** 仅供无头验收与临时沙箱使用：使用内存 SecretStore，避免污染本机系统钥匙串。 */
        fun createEphemeral(
            paths: DesktopAppPaths,
            deferStage2: Boolean = false,
            loadNativeBridges: Boolean = false,
        ): DesktopAppGraph = createEphemeral(
            paths = paths,
            router = null,
            deferStage2 = deferStage2,
            loadNativeBridges = loadNativeBridges,
        )

        internal fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
            secretStore: SecretStore,
            queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
            protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)? = null,
            storyLlmGateway: StoryLlmGateway? = null,
            s2Router: ProviderRequestRouter? = null,
            deferStage2: Boolean = false,
            loadNativeBridges: Boolean = false,
        ): DesktopAppGraph = open(
            paths, secretStore, queryDispatcher, protocolFactory, storyLlmGateway, s2Router,
            deferStage2 = deferStage2, loadNativeBridgesInStage2 = loadNativeBridges,
        )

        internal fun createEphemeral(
            paths: DesktopAppPaths,
            router: ProviderRequestRouter?,
            embeddingHttp: HttpClient? = null,
            clock: () -> Long = System::currentTimeMillis,
            agentBrowserHostFactory: (DesktopPlatformAssets) -> AgentBrowserHost = { createDesktopAgentBrowserHost(it) },
            enableBrowserTools: Boolean = defaultPlatformCapabilities().supportsWkWebViewBrowser,
            systemTurnNotifier: DesktopSystemTurnNotifier = MacDesktopSystemTurnNotifier,
            deferStage2: Boolean = false,
            loadNativeBridges: Boolean = false,
        ): DesktopAppGraph = open(
            paths, InMemoryEphemeralSecretStore(), s2Router = router, embeddingHttp = embeddingHttp,
            clock = clock, ephemeral = true,
            agentBrowserHostFactory = agentBrowserHostFactory,
            enableBrowserTools = enableBrowserTools,
            systemTurnNotifier = systemTurnNotifier,
            deferStage2 = deferStage2,
            loadNativeBridgesInStage2 = loadNativeBridges,
        )

        private const val LIBRARY_SESSION = "__infinity_rag_workspace__"
        private const val SYSTEM_AGENT = "__system__"

        private fun open(
            paths: DesktopAppPaths,
            secretStore: SecretStore,
            queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
            protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)? = null,
            storyLlmGateway: StoryLlmGateway? = null,
            s2Router: ProviderRequestRouter? = null,
            embeddingHttp: HttpClient? = null,
            clock: () -> Long = System::currentTimeMillis,
            ephemeral: Boolean = secretStore is InMemoryEphemeralSecretStore,
            agentBrowserHostFactory: (DesktopPlatformAssets) -> AgentBrowserHost = { createDesktopAgentBrowserHost(it) },
            enableBrowserTools: Boolean = defaultPlatformCapabilities().supportsWkWebViewBrowser,
            systemTurnNotifier: DesktopSystemTurnNotifier = MacDesktopSystemTurnNotifier,
            deferStage2: Boolean = false,
            loadNativeBridgesInStage2: Boolean = false,
        ): DesktopAppGraph {
            paths.ensureCreated()
            val handle = DesktopDatabaseFactory.open(paths.databaseFile, queryDispatcher)
            var graph: DesktopAppGraph? = null
            var systems: DesktopWave4SysSyncRuntime? = null
            try {
                if (!ephemeral) InfinityLogger.init(paths.logsDir)
                val platformPaths = DesktopPlatformPaths(paths)
                val preferences = DesktopKeyValueStoreFactory(platformPaths.prefsDir)
                val assets = DesktopPlatformAssets()
                val lan = DesktopSyncLanProvider()
                return runBlocking(Dispatchers.IO) {
                    val sys = DesktopWave4SysSyncRuntime.open(
                        platformPaths, handle.database, secretStore,
                        dispatcher = object : SystemTurnDispatcher {
                            override suspend fun request(request: SystemTurnRequest) =
                                checkNotNull(graph).wave2S2.systemTurnDispatcher.request(request)
                        },
                        preferences = preferences, assets = assets, clock = clock, lan = lan,
                        embeddingSpaceKey = { graph?.currentEmbeddingSpaceKey() },
                        avatarRoot = DesktopPlatformServices.avatarDirectory(platformPaths), includePetAuthoring = false,
                        portraitRoot = paths.portraitsDir,
                        startSchedules = false, startRealtime = false, startSkillStore = false,
                        onRemoteSessionDeleted = { checkNotNull(graph).sessionDeletion.finishRemote(it) },
                        beforeRestore = { checkNotNull(graph).beforeRestore() },
                        afterRestore = { checkNotNull(graph).afterRestore() },
                        onRestoreSettled = { checkNotNull(graph).onRestoreSettled() },
                    ).also { systems = it }
                    sys.backupRuntime.requireWriterGate()
                    DesktopAppGraph(
                        paths, handle, secretStore, protocolFactory, storyLlmGateway,
                        platformPaths, preferences, assets, sys, lan, !ephemeral, s2Router,
                        agentBrowserHostFactory = agentBrowserHostFactory,
                        enableBrowserTools = enableBrowserTools,
                        systemTurnNotifier = systemTurnNotifier,
                        loadNativeBridgesInStage2 = loadNativeBridgesInStage2,
                    ).also {
                        graph = it
                        DesktopImageLoader.bindWorkspaceMediaResolver(it, it.s2WorkspaceFiles, paths.cachesDir)
                        it.assembleStage1(embeddingHttp, deferStage2)
                        if (!deferStage2) {
                            it.stage2StartGate.complete(Unit)
                            it.stage2Started.set(true)
                            it.runStage2Internal()
                        }
                    }
                }
            } catch (failure: Throwable) {
                if (graph != null) {
                    runCatching { graph?.close() }.onFailure(failure::addSuppressed)
                } else {
                    runCatching { runBlocking(Dispatchers.IO + NonCancellable) { systems?.shutdown() } }.onFailure(failure::addSuppressed)
                    runCatching { handle.close() }.onFailure(failure::addSuppressed)
                }
                throw failure
            }
        }
    }
}

internal suspend fun collectDesktopOnboardingRealtimeSync(
    remoteAppliedDomains: Flow<Set<SyncDomain>>,
    store: OnboardingStateStore,
    database: InfinityDatabase,
    providerManager: ProviderManager,
) {
    remoteAppliedDomains.collect { domains ->
        if (domains.isNotEmpty() && store.state.value.step != OnboardingStep.COMPLETED) {
            settleDesktopRealtimeOnboarding(store, database, providerManager)
        }
    }
}

private suspend fun settleDesktopRealtimeOnboarding(
    store: OnboardingStateStore,
    database: InfinityDatabase,
    providerManager: ProviderManager,
) {
    try {
        settleOnboardingFromRealtimeSync(store, database, providerManager)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        InfinityLogger.logError("OnboardingRealtimeSyncSettlement", failure)
    }
}

private const val SYSTEM_TURN_GENERIC_NOTICE_SUPPRESS_NANOS = 5_000_000_000L

internal class InMemoryEphemeralSecretStore : SecretStore {
    private val map = LinkedHashMap<SecretId, ByteArray>()
    private val listeners = mutableListOf<(SecretId) -> Unit>()
    private val rev = MutableStateFlow(0L)
    override val changes: StateFlow<Long> = rev.asStateFlow()
    override fun get(id: SecretId): ByteArray? = synchronized(map) { map[id]?.copyOf() }
    override fun put(id: SecretId, value: ByteArray) {
        synchronized(map) { map[id] = value.copyOf() }
        rev.value++
        listeners.forEach { it(id) }
    }
    override fun remove(id: SecretId) {
        synchronized(map) { map.remove(id)?.fill(0) }
        rev.value++
        listeners.forEach { it(id) }
    }
    override fun contains(id: SecretId): Boolean = synchronized(map) { id in map }
    override fun ids(): Set<SecretId> = synchronized(map) { map.keys.toSet() }
    override fun observeChanges(listener: (SecretId) -> Unit): AutoCloseable {
        listeners += listener
        return AutoCloseable { listeners -= listener }
    }
}
