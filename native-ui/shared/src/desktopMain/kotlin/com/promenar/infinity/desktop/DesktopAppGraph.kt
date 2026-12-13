package com.promenar.infinity.desktop

import com.promenar.infinity.data.artifact.FileSessionArtifacts
import com.promenar.infinity.data.browser.DesktopWorkspaceBrowser
import com.promenar.infinity.data.canvas.CanvasStore
import com.promenar.infinity.data.canvas.FileCanvasStore
import com.promenar.infinity.data.document.DesktopDocumentReader
import com.promenar.infinity.data.export.DefaultSessionExporter
import com.promenar.infinity.data.export.DesktopExportSnapshotRenderer
import com.promenar.infinity.data.git.DefaultGitStatusCache
import com.promenar.infinity.data.git.DesktopGitInspection
import com.promenar.infinity.data.git.GitChangesService
import com.promenar.infinity.data.git.GitInspector
import com.promenar.infinity.data.git.SessionGitWorkspaceLocator
import com.promenar.infinity.data.media.DesktopMediaMetadataReader
import com.promenar.infinity.data.media.download.WorkspaceMediaDownloader
import com.promenar.infinity.data.mediagen.ProductionMediaRuntime
import com.promenar.infinity.data.mediagen.comfy.ComfyModule
import com.promenar.infinity.data.mediagen.queue.MediaGenerationModule
import com.promenar.infinity.data.mediagen.queue.loadMediaQueueMessages
import com.promenar.infinity.data.production.WorkspaceChainMediaOps
import com.promenar.infinity.data.production.loadShotPlanningMessages
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.storage.DesktopExternalFolderBackend
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.DesktopWorkspaceFiles
import com.promenar.infinity.data.workspace.SessionWorkspaceResolver
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser
import com.promenar.infinity.domain.media.MediaFetchUrlPolicy
import com.promenar.infinity.platform.DesktopPlatformAssets
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient

import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.branch.BranchPlanLedger
import com.promenar.infinity.data.branch.BranchSessionService
import com.promenar.infinity.data.chat.queue.ComposerQueueStore
import com.promenar.infinity.data.chat.queue.FileComposerQueueStore
import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.keychain.DefaultKeychainRepository
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.DesktopDatabaseHandle
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.repository.AgentRepository
import com.promenar.infinity.data.repository.AskUserLedgerRepository
import com.promenar.infinity.data.repository.FileOperationRepository
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.ParameterSchemeRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.repository.SkillRepository
import com.promenar.infinity.data.repository.StateBoardRepository
import com.promenar.infinity.data.session.BranchSessionUseCase
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.promenar.infinity.data.ssh.RoomSshHostStore
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.sync.transport.DesktopSyncLanProvider
import com.promenar.infinity.recording.RecordingStore
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.ui.chat.ChatStore
import java.net.URI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import com.promenar.infinity.desktop.service.*
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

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
    private val s2Router: com.promenar.infinity.data.remote.ProviderRequestRouter?,
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    internal val database: InfinityDatabase = databaseHandle.database
    internal val sshHostStore = RoomSshHostStore(database.sshHostDao(), secretStore, database.keychainDao())
    internal val keychainRepository = DefaultKeychainRepository(
        database.keychainDao(), database.sshHostDao(), sshHostStore, secretStore,
        SecretGitCredentialStore(secretStore), flowOf(emptyList()),
    )
    internal val storyCatalogRepository = StoryCatalogRepository(
        database, paths.portraitsDir.resolve("avatars"), StoryPortraitStore(paths.portraitsDir),
    )
    internal val storyRoomManager = StoryRoomManager(database, storyCatalogRepository)
    internal val storyAccessPolicy = StoryAccessPolicy(database)
    internal val storyRunStore = StoryRunStore(database, storyAccessPolicy, System::currentTimeMillis)
    internal val storySnapshotService = StoryRoomSnapshotService(database, access = storyAccessPolicy)
    internal val syncLanProvider = DesktopSyncLanProvider()
    internal val seatbeltExecutor = MacSeatbeltExecutor()
    internal val recordingStore = RecordingStore(paths.recordingsDir)

    private val wave1Services = lazy { DesktopPlatformServices(paths, database, secretStore) }
    private val wave1Lock = Any()
    val platformServices: DesktopPlatformServices
        get() = synchronized(wave1Lock) {
            check(!closed.get()) { "桌面应用图已关闭" }
            wave1Services.value
        }
    val providerManager get() = platformServices.providerManager
    val onboardingStateStore get() = platformServices.onboardingStateStore
    val modelCatalogUpdater get() = platformServices.modelCatalogUpdater
    val tokenStatsRepository get() = platformServices.tokenStatsRepository
    val usageMonitorAggregator get() = platformServices.usageMonitorAggregator
    val localeStore get() = platformServices.localeStore

    val settingsStore = DesktopSettingsStore(paths)
    val providerStore = DesktopProviderStore(paths, secretStore)
    val usageStore = DesktopUsageStore(paths, providerStore)
    val llmRouter = DesktopLlmRouter(providerStore, usageStore, protocolFactory)
    val chatService = DesktopChatService(database, paths, settingsStore, llmRouter, seatbeltExecutor)

    // 与现有桌面服务使用同一 Room 句柄，仓储写入会进入既有会话观察流。
    val agentRepository = AgentRepository(database.agentDao(), database.agentRuleRevisionDao(), database)
    val parameterSchemeRepository = ParameterSchemeRepository(database.parameterSchemeDao())
    val sessionRepository = SessionRepository(database.sessionDao(), database.messageDao(), database = database)
    val messageRepository = MessageRepository(database.messageDao())
    val skillRepository = SkillRepository(database.skillDao())
    val stateBoardRepository = StateBoardRepository(database)
    val presetAgents get() = PresetAgents.defaults
    private val sessionExecutionGate = SessionExecutionGate()
    val fileOperationRepository = FileOperationRepository(database.fileEntryDao(), database.fileVersionDao(), executionGate = sessionExecutionGate)
    private val workspaceServicesScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val workspaceAssets = DesktopPlatformAssets()
    private val workspaceProjects = paths.dataDir.resolve("projects")
    val sessionWorkspaceResolver = SessionWorkspaceResolver(database.sessionDao(), database.workspaceDao(),
        workspaceProjects, DesktopWorkspaceAccess, resolveSharedPrivateRoot = { source ->
            database.sessionDao().getById(source)?.workspacePath?.let(::File)
        })
    val workspaceDirectoryBrowser = WorkspaceDirectoryBrowser(workspaceProjects, DesktopWorkspaceAccess, database.workspaceDao())

    /** 调用方传入用户选定的目录；后端访问时逐段核验身份。 */
    fun desktopExternalFolderBackend(root: File): DesktopExternalFolderBackend = DesktopExternalFolderBackend(root)

    internal val s2WorkspaceFiles = DesktopWorkspaceFiles(database, sessionWorkspaceResolver, paths.cachesDir, ::resolveS2Workspace)
    val canvasStore: CanvasStore = FileCanvasStore(paths.dataDir.resolve("canvas"), workspaceFiles = s2WorkspaceFiles)
    val sessionArtifacts = FileSessionArtifacts(paths.dataDir.resolve("session-artifacts"), canvasStore, s2WorkspaceFiles)
    val workspaceBrowser = DesktopWorkspaceBrowser(workspaceAssets)
    val documentReader = DesktopDocumentReader()
    val productionRepository = ProductionRepository(database, s2WorkspaceFiles)
    val sessionExporter = DefaultSessionExporter(paths.cachesDir, workspaceAssets, DesktopExportSnapshotRenderer,
        messageRepository, sessionRepository, s2WorkspaceFiles, agentName = { agentRepository.getById(it)?.name })

    private val gitDirectory = paths.cachesDir.resolve("git-inspect")
    private val gitRunner = DesktopGitInspection(workspaceAssets, seatbeltExecutor, gitDirectory)
    private val gitInspector = GitInspector(gitRunner, gitRunner, { gitDirectory })
    private val gitLocator = SessionGitWorkspaceLocator(
        sessionWorkspaceResolver::resolve,
        privateRoot = { id -> requireNotNull(database.sessionDao().getById(id)?.workspacePath) { "会话缺少工作区目录" } },
    )
    val gitChangesService = GitChangesService(gitLocator::locate, gitInspector)
    val gitStatusCache = DefaultGitStatusCache(gitLocator::locate, gitChangesService::statusTarget, workspaceServicesScope)

    private val mediaLock = Mutex()
    private val workspaceHttp = OkHttpClient()
    internal val s2MediaDownloader = WorkspaceMediaDownloader(workspaceHttp, MediaFetchUrlPolicy { false }, { false })
    val comfyModule by lazy {
        ComfyModule(platformServices.preferences.open("infinity_settings"), secretStore, workspaceHttp,
            s2WorkspaceFiles, s2WorkspaceFiles, paths.dataDir, paths.cachesDir)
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
    )
    internal suspend fun resolveS2Workspace(sessionId: String): SessionWorkspace {
        val row = database.sessionDao().getById(sessionId)
        val target = row?.worktreeDirectory ?: return sessionWorkspaceResolver.resolve(sessionId)
        val id = "branch-worktree:$sessionId"
        return try {
            val workspaceId = requireNotNull(row.workspaceId) { "分支缺少已授权工作区" }
            val parent = sessionWorkspaceResolver.resolveWorkspace(workspaceId) as? SessionWorkspace.Directory
                ?: error("分支的授权工作区不可用")
            val root = DesktopWorkspaceAccess.root(target)
            require(root.toPath().startsWith(parent.root.toPath()) && root != parent.root) { "分支目录越出授权工作区" }
            SessionWorkspace.Directory(WorkspaceEntity(id, WorkspaceEntity.KIND_SHARED, row.title, root.path, row.createdAt), root)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SessionWorkspace.Unavailable(id, null, "分支 worktree 不可用或授权目录已变化")
        }
    }

    private val branchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val s2RuntimeLock = Any()
    private val s2Runtime = lazy {
        DesktopWave2S2Runtime(this, sessionExecutionGate, s2Router ?: platformServices.providerRequestRouter, workspaceHttp)
    }
    val wave2S2: DesktopWave2S2Runtime
        get() = synchronized(s2RuntimeLock) {
            check(!closed.get()) { "桌面应用图已关闭" }
            s2Runtime.value
        }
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
        historyBranches = BranchSessionUseCase(database),
        activateSession = chatService::selectSession,
    ) }

    val theaterService = DesktopTheaterService(database, storyCatalogRepository, storyRoomManager, storyAccessPolicy,
        storyRunStore, storyLlmGateway ?: DesktopStoryLlmGateway(llmRouter, settingsStore), settingsStore)
    val recordingService = DesktopRecordingService(paths, recordingStore, llmRouter)
    val syncService = DesktopSyncService(paths, database, secretStore, settingsStore, providerStore, syncLanProvider,
        beforeRestore = {
            check(!recordingService.state.value.isRecording && recordingService.state.value.busyRecordingId == null) { "请先结束录音或转写" }
            check(chatService.sessions.value.none { it.isGenerating } && theaterService.rooms.value.none { it.isGenerating } &&
                synchronized(s2RuntimeLock) { !s2Runtime.isInitialized() || s2Runtime.value.generationCoordinator.active.value == null }) { "请先结束聊天与剧场生成" }
        }, afterRestore = { recordingService.refresh() })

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
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runBlocking(Dispatchers.IO) {
            var failure: Throwable? = null
            suspend fun closing(action: suspend () -> Unit) {
                try { action() } catch (error: Throwable) { if (failure == null) failure = error else failure?.addSuppressed(error) }
            }
            closing { recordingService.shutdown() }
            closing { syncService.shutdown() }
            closing { branchScope.coroutineContext[Job]?.cancelAndJoin() }
            closing { workspaceServicesScope.coroutineContext[Job]?.cancelAndJoin() }
            closing { synchronized(s2RuntimeLock) { if (s2Runtime.isInitialized()) s2Runtime.value else null }?.shutdown() }
            closing { workspaceBrowser.shutdown() }
            closing { mediaLock.withLock { productionRuntime?.shutdown(); mediaQueue?.shutdown() } }
            closing { productionRepository.shutdown() }
            closing { workspaceHttp.dispatcher.cancelAll(); workspaceHttp.connectionPool.evictAll() }
            closing { chatService.shutdown() }
            closing { theaterService.shutdown() }
            closing { usageStore.close() }
            closing {
                synchronized(wave1Lock) {
                    if (wave1Services.isInitialized()) wave1Services.value.close()
                }
            }
            closing { databaseHandle.close() }
            failure?.let { throw it }
        }
    }

    companion object {
        fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
        ): DesktopAppGraph = create(paths, MacKeychainSecretStore(indexFile = paths.dataDir.resolve("secret-index.json")))

        /** 仅供无头验收与临时沙箱使用：使用内存 SecretStore，避免污染本机系统钥匙串。 */
        fun createEphemeral(
            paths: DesktopAppPaths,
        ): DesktopAppGraph = create(paths, InMemoryEphemeralSecretStore())

        internal fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
            secretStore: SecretStore,
            queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
            protocolFactory: ((DesktopProviderDraft, DesktopModelEntry, String) -> LlmProtocol)? = null,
            storyLlmGateway: StoryLlmGateway? = null,
            s2Router: com.promenar.infinity.data.remote.ProviderRequestRouter? = null,
        ): DesktopAppGraph {
            paths.ensureCreated()
            InfinityLogger.init(paths.logsDir)
            val handle = DesktopDatabaseFactory.open(paths.databaseFile, queryDispatcher)
            try {
                return DesktopAppGraph(paths, handle, secretStore, protocolFactory, storyLlmGateway, s2Router)
            } catch (failure: Throwable) {
                runCatching { handle.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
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
