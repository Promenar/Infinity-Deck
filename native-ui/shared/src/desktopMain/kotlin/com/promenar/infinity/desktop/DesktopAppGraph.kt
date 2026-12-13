package com.promenar.infinity.desktop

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
import java.io.File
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
) : AutoCloseable {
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
    private val branchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val branchSessionService = BranchSessionService(
        database = database,
        plans = BranchPlanLedger(database, sessionExecutionGate),
        questions = AskUserLedgerRepository(database, sessionExecutionGate),
        scope = branchScope,
        coordinator = null,
        store = ChatStore(),
        messages = null,
        load = sessionRepository::getById,
        ensurePrivateRoot = { error("桌面端尚未接入分支自动准备") },
        worktrees = null,
        mailbox = null,
        gate = sessionExecutionGate,
        track = {},
        worktreeFailedText = { it },
        historyBranches = BranchSessionUseCase(database),
        activateSession = chatService::selectSession,
    )

    val theaterService = DesktopTheaterService(database, storyCatalogRepository, storyRoomManager, storyAccessPolicy,
        storyRunStore, storyLlmGateway ?: DesktopStoryLlmGateway(llmRouter, settingsStore), settingsStore)
    val recordingService = DesktopRecordingService(paths, recordingStore, llmRouter)
    val syncService = DesktopSyncService(paths, database, secretStore, settingsStore, providerStore, syncLanProvider,
        beforeRestore = {
            check(!recordingService.state.value.isRecording && recordingService.state.value.busyRecordingId == null) { "请先结束录音或转写" }
            check(chatService.sessions.value.none { it.isGenerating } && theaterService.rooms.value.none { it.isGenerating }) { "请先结束聊天与剧场生成" }
        }, afterRestore = { recordingService.refresh() })
    private val closed = AtomicBoolean(false)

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
        ): DesktopAppGraph {
            paths.ensureCreated()
            InfinityLogger.init(paths.logsDir)
            val handle = DesktopDatabaseFactory.open(paths.databaseFile, queryDispatcher)
            try {
                return DesktopAppGraph(paths, handle, secretStore, protocolFactory, storyLlmGateway)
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
