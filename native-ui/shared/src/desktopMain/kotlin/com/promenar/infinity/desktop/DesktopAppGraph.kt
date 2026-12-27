package com.promenar.infinity.desktop

import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.upgradePresetAgentAvatars
import com.promenar.infinity.data.artifact.FileSessionArtifacts
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.branch.BranchPlanLedger
import com.promenar.infinity.data.branch.BranchSessionService
import com.promenar.infinity.data.browser.DesktopWorkspaceBrowser
import com.promenar.infinity.data.canvas.CanvasStore
import com.promenar.infinity.data.canvas.FileCanvasStore
import com.promenar.infinity.data.chat.queue.ComposerQueueStore
import com.promenar.infinity.data.chat.queue.FileComposerQueueStore
import com.promenar.infinity.data.document.DesktopDocumentReader
import com.promenar.infinity.data.export.DefaultSessionExporter
import com.promenar.infinity.data.export.DesktopExportSnapshotRenderer
import com.promenar.infinity.data.git.DefaultGitStatusCache
import com.promenar.infinity.data.git.DesktopGitInspection
import com.promenar.infinity.data.git.GitChangesService
import com.promenar.infinity.data.git.GitInspector
import com.promenar.infinity.data.git.SessionGitWorkspaceLocator
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.keychain.DefaultKeychainRepository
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
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.FileOperationRepository
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.ParameterSchemeRepository
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.repository.StateBoardRepository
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
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.domain.DeviceBoundSessionRepository
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.sync.transport.DesktopSyncLanProvider
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.DesktopWorkspaceFiles
import com.promenar.infinity.data.workspace.LegacyForeignWorkspaceCleanup
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.workspace.SessionWorkspaceResolver
import com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser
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
import com.promenar.infinity.utils.InfinityLogger
import io.ktor.client.HttpClient
import java.io.File
import java.net.URI
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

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
) : AutoCloseable {
    val realtimeSyncCoordinator get() = wave4SysSync.realtimeSyncCoordinator
    private val closed = AtomicBoolean(false)
    private val resumeRestoredIndex = AtomicBoolean(false)
    private val backupRestoreLease = AtomicReference<RecordingMaintenanceLease?>(null)
    private val syncRestoreLease = AtomicReference<RecordingMaintenanceLease?>(null)
    internal val database: InfinityDatabase = databaseHandle.database
    internal val sshHostStore = RoomSshHostStore(database.sshHostDao(), secretStore, database.keychainDao())
    internal val keychainRepository = DefaultKeychainRepository(
        database.keychainDao(), database.sshHostDao(), sshHostStore, secretStore,
        SecretGitCredentialStore(secretStore), flowOf(emptyList()),
    )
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

    private fun currentVisibleLocalModels(): List<ModelInfo> {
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
    private val sessionExecutionGate = SessionExecutionGate()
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
    val workspaceBrowser = DesktopWorkspaceBrowser(platformAssets)
    val documentReader = DesktopDocumentReader()
    val productionRepository = ProductionRepository(database, s2WorkspaceFiles)
    val sessionExporter = DefaultSessionExporter(paths.cachesDir, platformAssets, DesktopExportSnapshotRenderer,
        messageRepository, sessionRepository, s2WorkspaceFiles, agentName = { agentRepository.getById(it)?.name })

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

    internal fun installedProductionMediaRuntime(): ProductionMediaRuntime = checkNotNull(productionRuntime)

    suspend fun productionMediaRuntime(): ProductionMediaRuntime = mediaLock.withLock {
        check(!closed.get()) { "桌面应用图已关闭" }
        productionRuntime?.let { return@withLock it }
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
                override fun text(key: String, vararg args: Any): String =
                    productionReviewStrings?.text(key, *args)
                        ?: if (args.isEmpty()) key else "$key: ${args.joinToString(", ")}"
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
    internal val s2BranchPlans = BranchPlanLedger(database, sessionExecutionGate)
    val branchSessionService by lazy { BranchSessionService(
        database = database,
        plans = s2BranchPlans,
        questions = AskUserLedgerRepository(database, sessionExecutionGate),
        scope = branchScope,
        coordinator = wave2S2.generationCoordinator,
        store = wave2S2.store,
        messages = wave2S2.messageBridge,
        load = sessionRepository::getById,
        ensurePrivateRoot = { wave2S2.ensurePrivateRoot(it) },
        worktrees = wave2S2.worktrees,
        mailbox = wave2S2.mailbox,
        gate = sessionExecutionGate,
        track = {},
        worktreeFailedText = { it },
        subagentTitle = { parentId, runId -> wave2S2.subagentLauncher.read(parentId, runId).description },
        historyBranches = BranchSessionUseCase(database),
        activateSession = chatService::selectSession,
    ) }

    val theaterService = DesktopTheaterService(database, storyCatalogRepository, storyRoomManager, storyAccessPolicy,
        storyRunStore, storyLlmGateway ?: DesktopStoryLlmGateway(llmRouter, settingsStore), settingsStore)
    val syncService = DesktopSyncService(paths, database, secretStore, settingsStore, providerStore, syncLanProvider,
        beforeRestore = {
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

    private suspend fun assemble(embeddingHttp: HttpClient?) {
        if (backupRuntime.state.value == BackupStartupState.Ready) LegacyForeignWorkspaceCleanup(database, isDesktop = true).recover()
        try {
            upgradePresetAgentAvatars(database.agentDao())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("桌面出厂助手头像升级失败", failure)
        }
        storyRunStore.recover()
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
        )
        runCatching {
            DesktopChromeMcpPreset.ensureSeeded(
                preferences = preferences.open(com.promenar.infinity.util.LocaleStore.PREFERENCES_NAME),
                skillRepository = skillRepository,
            )
        }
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
                )
            },
        )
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
        generationRuntime = DesktopWave2S2Runtime(this, sessionExecutionGate, providerRouter, workspaceHttp)
        generationRuntime.recoverAfterOpening()
        sessionDeletion.resumeAfterStartup()
        productionReviewDispatcher.reconcileAll()
        generationRuntime.recoverSubagents()
        wave4SysSync.startSchedules()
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

    private fun recordingLibraryBackend() = object : RecordingLibraryBackend {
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
    }

    private suspend fun beforeRestore() {
        check(!closed.get()) { "桌面应用图已关闭" }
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
        check(theaterService.rooms.value.none { it.isGenerating } && database.storyRoomDao().getActiveRuns().isEmpty()) {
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
        DesktopImageLoader.unbindWorkspaceMediaResolver(this)
        LocalSessionModelBridge.unbindRuntime(this)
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
                },
                { workspaceBrowser.shutdown() },
                {
                    mediaLock.withLock {
                        closeDesktopResources({ productionRuntime?.shutdown() }, { mediaQueue?.shutdown() })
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
        ): DesktopAppGraph = create(paths, MacKeychainSecretStore(indexFile = paths.dataDir.resolve("secret-index.json")))

        /** 仅供无头验收与临时沙箱使用：使用内存 SecretStore，避免污染本机系统钥匙串。 */
        fun createEphemeral(
            paths: DesktopAppPaths,
        ): DesktopAppGraph = createEphemeral(paths, router = null)

        internal fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
            secretStore: SecretStore,
            queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
            protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)? = null,
            storyLlmGateway: StoryLlmGateway? = null,
            s2Router: ProviderRequestRouter? = null,
        ): DesktopAppGraph = open(paths, secretStore, queryDispatcher, protocolFactory, storyLlmGateway, s2Router)

        internal fun createEphemeral(
            paths: DesktopAppPaths,
            router: ProviderRequestRouter?,
            embeddingHttp: HttpClient? = null,
            clock: () -> Long = System::currentTimeMillis,
        ): DesktopAppGraph = open(
            paths, InMemoryEphemeralSecretStore(), s2Router = router, embeddingHttp = embeddingHttp,
            clock = clock, ephemeral = true,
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
                        startSchedules = false, startRealtime = false,
                        onRemoteSessionDeleted = { checkNotNull(graph).sessionDeletion.finishRemote(it) },
                        beforeRestore = { checkNotNull(graph).beforeRestore() },
                        afterRestore = { checkNotNull(graph).afterRestore() },
                        onRestoreSettled = { checkNotNull(graph).onRestoreSettled() },
                    ).also { systems = it }
                    sys.backupRuntime.requireWriterGate()
                    DesktopAppGraph(
                        paths, handle, secretStore, protocolFactory, storyLlmGateway,
                        platformPaths, preferences, assets, sys, lan, !ephemeral, s2Router,
                    ).also {
                        graph = it
                        DesktopImageLoader.bindWorkspaceMediaResolver(it, it.s2WorkspaceFiles)
                        it.sessionDeletion.recoverPhysical()
                        it.assemble(embeddingHttp)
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
