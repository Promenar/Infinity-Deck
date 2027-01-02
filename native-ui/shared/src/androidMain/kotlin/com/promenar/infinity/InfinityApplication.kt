package com.promenar.infinity

import kotlinx.coroutines.flow.flatMapLatest

import com.promenar.infinity.recording.toActivitySnapshot

import com.promenar.infinity.data.generation.ResolvedRemoteMount
import com.promenar.infinity.data.generation.remoteMountTargetResolver
import com.promenar.infinity.data.ssh.RemoteSha256Receipt
import com.promenar.infinity.data.ssh.SftpMountTransport
import com.promenar.infinity.data.ssh.SshFailure
import com.promenar.infinity.data.storage.ExternalFolderManager
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.RemotePreviewCache
import com.promenar.infinity.data.storage.RemoteTransferEndpoint
import com.promenar.infinity.data.storage.RemoteTransferJournal
import com.promenar.infinity.data.storage.RemoteTransferManager
import com.promenar.infinity.data.storage.SftpExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalMount
import com.promenar.infinity.domain.storage.RemoteTransferDirection
import com.promenar.infinity.domain.storage.SftpRemoteDirEntry
import com.promenar.infinity.domain.storage.SftpRemoteMountSpec
import com.promenar.infinity.domain.tool.SshExecutionIdentity
import com.promenar.infinity.ui.chat.manager.skills.remoteMountTools
import androidx.room.withTransaction
import com.promenar.infinity.startup.*
import kotlinx.serialization.encodeToString
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.Room
import java.io.File
import com.promenar.infinity.data.local.inference.LocalIdleUnloadTimeout
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.local.inference.LocalInferenceRuntimeGate
import com.promenar.infinity.data.local.inference.LocalModelSlotStore
import com.promenar.infinity.data.local.inference.LocalModelStorage
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.model.catalog.findRecommendationByFilename
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.ApprovalRequest
import com.promenar.infinity.ui.chat.manager.registry.getAllToolsAsync
import com.promenar.infinity.data.repository.ExactToolApprovalDecision
import com.promenar.infinity.data.repository.InteractiveInputReconciler
import com.promenar.infinity.data.repository.ToolExecutionLedger
import com.promenar.infinity.data.local.db.SessionMountNormalizationCallback
import com.promenar.infinity.data.local.db.LegacyDatabasePromoter
import com.promenar.infinity.data.backup.BackupRuntime
import com.promenar.infinity.data.sync.realtime.AndroidRealtimeTransport
import com.promenar.infinity.data.sync.realtime.DefaultRealtimeSyncCoordinator
import com.promenar.infinity.data.sync.realtime.LegacyRealtimeSessionRootRepair
import com.promenar.infinity.data.sync.realtime.discovery.JmDnsPeerDiscovery
import com.promenar.infinity.data.sync.realtime.domain.DeviceBoundSessionRepository
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.sync.realtime.resolvePrivateRealtimeOwnerRoot
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.data.workspace.LegacyForeignWorkspaceCleanup
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.asKeyValueStore
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.cancelAndJoin
import com.promenar.infinity.data.story.agent.TheaterAgentService
import com.promenar.infinity.data.story.agent.TheaterWorkspaceMedia
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.ui.chat.manager.skills.theaterTools
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.external.StoryExternalKnowledgeService
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingRoute
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingService
import com.promenar.infinity.data.story.orchestration.RoutedStoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryPostTurnProcessor
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryTurnEmbedding
import com.promenar.infinity.data.story.orchestration.resolveStoryDefaultChatModelId
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.backup.RestoreRelayActivity
import com.promenar.infinity.data.backup.AndroidRestoreJournalAuthenticator
import com.promenar.infinity.data.local.db.recovery.AndroidDualDatabaseRecoveryExecutor
import com.promenar.infinity.data.local.db.recovery.AndroidDualDatabaseSourceProbe
import com.promenar.infinity.data.local.db.recovery.DualDatabaseBootstrapResult
import com.promenar.infinity.data.local.db.recovery.DualDatabaseRecoveryBootstrap
import com.promenar.infinity.data.local.db.recovery.FileDualDatabaseRecoveryJournal
import com.promenar.infinity.data.local.db.recovery.RecoverySnapshotStore
import com.promenar.infinity.utils.InfinityLogger
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.rag.ImageService
import com.promenar.infinity.data.rag.KeywordSearcher
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.rag.MicroGraphExtractor
import com.promenar.infinity.data.rag.MicroGraphKgAdapter
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.rag.PendingDocumentIndexCoordinator
import com.promenar.infinity.data.rag.QueryRewriter
import com.promenar.infinity.data.rag.RagConfiguration
import com.promenar.infinity.data.rag.RerankClient
import com.promenar.infinity.domain.usecase.RagConfigPersistence
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.rag.VectorizationQueue
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.security.AndroidKeystoreSecretStore
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.model.ProviderConfig
import com.promenar.infinity.data.model.toDomain
import com.promenar.infinity.data.model.toCredentialUpdate
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.catalog.initialize
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.DefaultProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.requireModelRoute
import com.promenar.infinity.data.remote.requireOpenAiModelRoute
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.remote.provider.VertexCredentialException
import com.promenar.infinity.data.remote.provider.VertexCredentialParser
import com.promenar.infinity.data.remote.protocol.VERTEX_DEFAULT_LOCATION
import com.promenar.infinity.data.repository.FileOperationRepository
import com.promenar.infinity.data.repository.IMessageRepository
import com.promenar.infinity.data.repository.ISessionRepository
import com.promenar.infinity.data.repository.MessageRepository
import com.promenar.infinity.data.repository.SessionRepository
import com.promenar.infinity.data.repository.VectorRepository
import com.promenar.infinity.data.repository.WorkspaceRepository
import com.promenar.infinity.ui.chat.manager.WebSearchContextProvider
import com.promenar.infinity.ui.chat.manager.WebSearchProvider
import com.promenar.infinity.ui.chat.manager.registry.DefaultSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.ModularSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.UserSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.McpSkillRegistry
import com.promenar.infinity.ui.chat.manager.registry.SkillRegistry
import com.promenar.infinity.ui.chat.manager.skills.CalculatorSkill
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.ui.chat.ChatRouteDependencies
import com.promenar.infinity.ui.chat.manager.KgProvider
import com.promenar.infinity.ui.chat.manager.skills.WebSearchSkill
import com.promenar.infinity.ui.chat.manager.skills.WebFetchSkill
import com.promenar.infinity.ui.chat.template
import com.promenar.infinity.ui.chat.manager.skills.ImageGenerationSkill
import com.promenar.infinity.ui.chat.manager.skills.FileReadSkill
import com.promenar.infinity.ui.chat.manager.skills.FileWriteSkill
import com.promenar.infinity.ui.chat.manager.skills.FileDiffSkill
import com.promenar.infinity.ui.chat.manager.skills.FilePatchSkill
import com.promenar.infinity.ui.chat.manager.skills.FileListSkill
import com.promenar.infinity.ui.chat.manager.skills.FileSearchSkill
import com.promenar.infinity.ui.chat.manager.skills.CreateFileSkill
import com.promenar.infinity.ui.chat.manager.skills.CreateDirectorySkill
import com.promenar.infinity.ui.chat.manager.skills.MoveFileSkill
import com.promenar.infinity.ui.chat.manager.skills.DeleteFileSkill
import com.promenar.infinity.ui.chat.manager.skills.ExecJsSkill
import com.promenar.infinity.ui.chat.manager.skills.InitializePlanSkill
import com.promenar.infinity.ui.chat.manager.skills.UpdatePlanSkill
import com.promenar.infinity.ui.chat.manager.skills.GetPlanSkill
import com.promenar.infinity.ui.chat.manager.skills.DropPlanSkill
import com.promenar.infinity.data.repository.TaskRepository
import com.promenar.infinity.data.repository.ToolExecutionLedgerRepository
import com.promenar.infinity.data.repository.SkillRepository
import com.promenar.infinity.data.repository.ISkillRepository
import com.promenar.infinity.data.repository.TokenStatsRepository
import com.promenar.infinity.domain.repository.ITokenStatsRepository
import com.promenar.infinity.onboarding.OnboardingStateStore
import com.promenar.infinity.onboarding.OnboardingStep
import com.promenar.infinity.onboarding.settleOnboardingFromRealtimeSync
import com.promenar.infinity.onboarding.settleOnboardingRestore
import com.promenar.infinity.onboarding.settleStaleOnboardingFirstChat
import com.promenar.infinity.util.LocaleHelper
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.welcome.offersOnboardingLinux
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.promenar.infinity.startup.StartupBackgroundHealthMonitor
import com.promenar.infinity.startup.StartupBackgroundTask
import com.promenar.infinity.startup.StartupBackgroundTaskHealth
import com.promenar.infinity.startup.IdempotentStartupMigrationStage
import com.promenar.infinity.startup.StartupMigration
import com.promenar.infinity.startup.StartupWriterRegistration
import com.promenar.infinity.startup.StartupWriterSession
import com.promenar.infinity.startup.StartupWriterTransaction
import com.promenar.infinity.data.repository.LegacyWorkspaceRootAdoptionCoordinator
import com.promenar.infinity.ui.rag.RagWorkspaceProvisioner
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

open class InfinityApplication : Application(), SingletonImageLoader.Factory,
    com.promenar.infinity.background.exec.ExecRunRegistryOwner {
    companion object {
        lateinit var instance: InfinityApplication
            private set
    }

    open val secretStore: SecretStore by lazy { AndroidKeystoreSecretStore(this) }
    val termuxRuntime: com.promenar.infinity.data.termux.TermuxRuntime by lazy {
        com.promenar.infinity.data.termux.TermuxRuntime(this)
    }
    open val mcpConnectionSettings: com.promenar.infinity.data.remote.mcp.McpConnectionSettings by lazy {
        com.promenar.infinity.data.remote.mcp.McpConnectionSettings(getSharedPreferences("infinity_settings", MODE_PRIVATE), secretStore)
    }

    val sshHostStore: com.promenar.infinity.data.ssh.SshHostStore by lazy {
        com.promenar.infinity.data.ssh.RoomSshHostStore(database.sshHostDao(), secretStore, database.keychainDao()) { id ->
            try { sshKeyMigration().migrateOne(id) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { InfinityLogger.log("[SshKeyMigration] 迁移初始化失败 type=${failure.javaClass.simpleName}") }
        }
    }
    private val keychainDataRepository: com.promenar.infinity.data.keychain.DefaultKeychainRepository by lazy {
        val providerFlow = kotlinx.coroutines.flow.flow {
            val manager = ProviderManager.getInstance()
            emitAll(kotlinx.coroutines.flow.combine(manager.providers, manager.unsupportedProviders) { supported, unsupported ->
                supported.map { com.promenar.infinity.data.keychain.KeychainProvider(it.id, it.name, it.hasApiKey, it.hasVertexCredentials) } +
                    unsupported.map { com.promenar.infinity.data.keychain.KeychainProvider(it.id, it.name, it.hasApiKey, it.hasVertexCredentials) }
            })
        }
        com.promenar.infinity.data.keychain.DefaultKeychainRepository(database.keychainDao(), database.sshHostDao(), sshHostStore,
            secretStore, gitCredentialStore, providerFlow)
    }
    val keychainRepository: com.promenar.infinity.domain.keychain.KeychainRepository get() = keychainDataRepository
    private fun sshKeyMigration() = com.promenar.infinity.data.keychain.SshKeyMigration(
        sshHostStore, database.sshHostDao(), database.keychainDao(), keychainDataRepository, secretStore,
    ) { id, alias, kind -> InfinityLogger.log("[SshKeyMigration] 主机迁移失败 id=$id alias=$alias type=$kind") }
    /** 工具执行中需要用户亲自输入密码或核对主机指纹时的应用内弹窗队列。 */
    val sshUserPrompts = com.promenar.infinity.data.ssh.SshUserPromptBroker()
    val sshRuntime: com.promenar.infinity.data.ssh.SshRuntime by lazy {
        com.promenar.infinity.data.ssh.SshRuntime(sshHostStore, onPersistentActivity = { active ->
            com.promenar.infinity.background.ssh.SshConnectionService.update(this, active)
        }, uiIdleTimeoutMs = {
            com.promenar.infinity.data.ssh.SshTerminalIdlePolicy.read(
                getSharedPreferences(com.promenar.infinity.data.ssh.SshTerminalIdlePolicy.PREFERENCES_NAME, MODE_PRIVATE),
            ).timeoutMillis
        }, liveOutput = toolLiveOutputStore, vault = sessionSecretVault, redactor = secretOutputRedactor)
    }
    val crossDeviceSyncController by lazy {
        com.promenar.infinity.data.sync.engine.SyncSessionController.android(this, startupScope)
    }

    internal val builtInProxyStore by lazy {
        com.promenar.infinity.data.proxy.BuiltInProxyStore(
            getSharedPreferences(com.promenar.infinity.data.proxy.BuiltInProxyStore.PREFERENCES_NAME, MODE_PRIVATE),
            secretStore = { AndroidKeystoreSecretStore(this, "infinity_proxy_secrets", "infinity.proxy.secrets.v1") },
        )
    }
    val builtInProxyManager: com.promenar.infinity.data.proxy.BuiltInProxyManager by lazy {
        val proxyDir = File(applicationInfo.nativeLibraryDir, "libnxproxy.so")
        val dns = com.promenar.infinity.data.proxy.AndroidBuiltInProxyDns(this)
        com.promenar.infinity.data.proxy.BuiltInProxyManager(
            store = builtInProxyStore,
            launcher = proxyDir.takeIf(File::isFile)?.let {
                com.promenar.infinity.data.proxy.AndroidBuiltInProxyProcessLauncher(it, File(cacheDir, "nxproxy"))
            },
            scope = startupScope,
            readDns = dns::current,
            dnsChanges = dns.changes,
            setUpstream = { endpoint ->
                tailnetManager.setUpstreamProxy(endpoint?.port, endpoint?.proxyUser, endpoint?.proxyPassword)
                Unit
            },
        ).also { com.promenar.infinity.data.proxy.InstalledBuiltInProxyRouting.routing = it }
    }

    /** 内置 Tailscale（tsnet 子进程，不占用系统 VPN）；创建时安装为全局 tailnet 路由。未打包可执行文件时报告不可用。 */
    val tailnetManager: com.promenar.infinity.data.tailnet.TailnetManager by lazy {
        val executable = File(applicationInfo.nativeLibraryDir, com.promenar.infinity.data.tailnet.TailnetManager.EXECUTABLE_NAME)
        com.promenar.infinity.data.tailnet.TailnetManager(
            settingsStore = com.promenar.infinity.data.tailnet.TailnetSettingsStore(
                getSharedPreferences(com.promenar.infinity.data.tailnet.TailnetSettingsStore.PREFERENCES_NAME, MODE_PRIVATE),
                secretStore,
            ),
            launcher = if (executable.isFile) {
                com.promenar.infinity.data.tailnet.AndroidTailnetProcessLauncher(
                    executable = executable,
                    homeDirectory = File(noBackupFilesDir, "tailnet-home"),
                    tempDirectory = File(cacheDir, "tailnet-tmp"),
                )
            } else null,
            stateDirectory = File(noBackupFilesDir, "tailnet"),
            hostname = com.promenar.infinity.data.tailnet.TailnetManager.hostnameFor(android.os.Build.MODEL),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        ).also { manager ->
            com.promenar.infinity.data.tailnet.InstalledTailnetRouting.routing = manager
        }
    }
    /** 模型请求发往 tailnet 时等待内置 Tailscale 接入的关口。 */
    val tailnetConnectGate: com.promenar.infinity.data.tailnet.TailnetConnectGate by lazy {
        com.promenar.infinity.data.tailnet.TailnetConnectGate(tailnetManager)
    }
    /** 手机当前网络能否访问互联网，供模型选择器的“公网”指示灯使用；首次读取时注册系统网络回调。 */
    val publicNetworkMonitor: com.promenar.infinity.data.network.PublicNetworkMonitor by lazy {
        com.promenar.infinity.data.network.PublicNetworkMonitor(this)
    }
    val themePreferenceStore: ThemePreferenceStore by lazy { ThemePreferenceStore(this) }
    val wallpaperAssetStore: com.promenar.infinity.data.wallpaper.WallpaperAssetStore by lazy {
        com.promenar.infinity.data.wallpaper.WallpaperAssetStore(this)
    }
    internal val recordingStore by lazy { com.promenar.infinity.recording.RecordingStore(this) }
    private val recordingsInitialized = java.util.concurrent.atomic.AtomicBoolean(false)
    private val recordingMonitor = kotlinx.coroutines.flow.MutableStateFlow<com.promenar.infinity.recording.RecordingController?>(null)
    internal val recordingActivity = recordingMonitor.flatMapLatest { controller ->
        controller?.state?.map { it.toActivitySnapshot() }?.distinctUntilChanged()
            ?: kotlinx.coroutines.flow.flowOf(com.promenar.infinity.recording.RecordingActivitySnapshot())
    }
    internal val recordings by lazy {
        recordingsInitialized.set(true)
        com.promenar.infinity.recording.RecordingController(this, store = recordingStore).also { recordingMonitor.value = it }
    }

    internal fun publishLocalRecordingChange(sessionId: String, deleted: Boolean) {
        if (!realtimeSyncOwner.isInitialized()) return
        startupScope.launch(Dispatchers.IO) {
            runCatching { realtimeSyncCoordinator.publishLocalRecording(sessionId, deleted) }
        }
    }

    internal fun refreshRecordingRealtimeSync() {
        if (!realtimeSyncOwner.isInitialized()) return
        startupScope.launch(Dispatchers.IO) {
            runCatching { realtimeSyncCoordinator.refreshRecordingSync() }
        }
    }
    val petMemoryStore: com.promenar.infinity.data.pet.PetMemoryStore by lazy { com.promenar.infinity.data.pet.PetMemoryStore(this) }

    val petPreferenceStore: com.promenar.infinity.data.pet.PetPreferenceStore by lazy {
        com.promenar.infinity.data.pet.PetPreferenceStore(this)
    }

    val petPackageStore: com.promenar.infinity.data.pet.PetPackageStore by lazy {
        com.promenar.infinity.data.pet.PetPackageStore(filesDir, petPreferenceStore)
    }
    val petLineGenerator: com.promenar.infinity.data.pet.PetLineGenerator by lazy {
        val router = com.promenar.infinity.data.generation.RoutedToolResultSummarizer(
            com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
        ) { modelId -> generationLocalProviders.create(modelId) }
        com.promenar.infinity.data.pet.PetLineGenerator(petPreferenceStore, petUsageStore, { prompt, onUsage ->
            router.summarizePrompt(prompt, onUsage)?.let { it.content to it.usage }
        })
    }

    /** 生产默认依赖保持不变；instrumentation 可通过 Application 子类注入可验证端口。 */
    open fun createChatRouteDependencies(): ChatRouteDependencies =
        ChatRouteDependencies.production(this)

    private lateinit var backupRuntime: BackupRuntime
    private val realtimeRestoreRequested = AtomicBoolean()
    @Volatile private var realtimeSyncStartJob: Job? = null
    internal val settingsRemoteSyncBridge by lazy {
        com.promenar.infinity.data.sync.realtime.SettingsRemoteSyncBridge(ProviderManager.getInstance()) { namespace, value ->
            recordings.applySyncedLibrary(namespace, value)
        }
    }
    private val realtimeSyncOwner = lazy {
        check(startupState.value == BackupStartupState.Ready) { "安全恢复未完成，实时同步尚不能启动" }
        val syncDatabase = database
        val transport = AndroidRealtimeTransport(this)
        val discovery = JmDnsPeerDiscovery(transport.paths, transport::acquireMulticastLock)
        try {
            DefaultRealtimeSyncCoordinator(
                database = syncDatabase,
                preferences = AndroidKeyValueStoreFactory(this),
                secretStore = secretStore,
                transport = transport,
                discovery = discovery,
                casRoot = File(noBackupFilesDir, "realtime-sync-cas").toPath(),
                ownerRootResolver = { resolvePrivateRealtimeOwnerRoot(File(filesDir, "workspaces").toPath(), it) },
                deviceName = android.os.Build.MODEL,
                platform = "Android",
                onDiagnosticEvent = AppDiagnostics::record,
                canStart = { startupState.value == BackupStartupState.Ready && !realtimeRestoreRequested.get() },
                onRemoteSessionDeleted = ::finishRemoteSessionDeletion,
            ).also { coordinator ->
                coordinator.registry.attachSettingsRemoteSyncBridge(settingsRemoteSyncBridge)
                val syncArchiveCoordinator = com.promenar.infinity.recording.RecordingAudioArchiveCoordinator(
                    recordingStore,
                    com.promenar.infinity.recording.AndroidRecordingAudioArchiver(),
                )
                coordinator.attachRecordingSync(
                    store = recordingStore,
                    onProjected = { states ->
                        if (recordingsInitialized.get()) {
                            recordings.reloadFromDisk()
                            recordings.updateAudioSyncStates(states)
                        }
                    },
                    ensureM4aForSync = { session ->
                        runCatching {
                            syncArchiveCoordinator.archiveSession(
                                session,
                                com.promenar.infinity.recording.contracts.RecordingArchivePolicy.KEEP_PCM,
                            )
                        }
                        recordingStore.archiveAudio(session.id).takeIf { it.isFile && it.length() > 0L }
                    },
                    onSyncModeChanged = { mode ->
                        if (recordingsInitialized.get()) {
                            recordings.setSyncMode(mode)
                        }
                    },
                )
            }
        } catch (failure: Throwable) {
            runCatching { discovery.close() }
            runCatching { transport.close() }
            throw failure
        }
    }
    val realtimeSyncCoordinator: DefaultRealtimeSyncCoordinator by realtimeSyncOwner
    private var settingsRemoteSyncJob: Job? = null
    private var chatStoreRemoteSyncBridgeJob: kotlinx.coroutines.Job? = null
    private val chatStoreRemoteSyncBridge by lazy {
        com.promenar.infinity.data.sync.realtime.ChatStoreRemoteSyncBridge(
            database = database,
            sessionRepository = sessionRepository,
            chatStore = chatStore,
            isSessionBusy = { sessionId -> generationCoordinator.isSessionBusy(sessionId) },
            remoteTriggers = realtimeSyncCoordinator.remoteAppliedDomains,
        )
    }

    private fun startRealtimeSyncAfterRecovery() {
        if (realtimeRestoreRequested.get() || realtimeSyncStartJob?.isActive == true) return
        realtimeSyncStartJob = startupScope.launch(Dispatchers.IO) {
            try {
                com.promenar.infinity.data.session.RemoteSessionDeletionCleanup(database).resume(::finishRemoteSessionDeletion)
                realtimeSyncCoordinator.start()
                // 先订阅后补查，覆盖同步启动期间已落盘的数据及补查期间到达的事件。
                launch(start = CoroutineStart.UNDISPATCHED) {
                    realtimeSyncCoordinator.remoteAppliedDomains.collect { domains ->
                        if (domains.isNotEmpty() && onboardingStateStore.state.value.step != OnboardingStep.COMPLETED) {
                            settleRealtimeOnboarding()
                        }
                    }
                }
                settleRealtimeOnboarding()
                if (chatStoreRemoteSyncBridgeJob?.isActive != true) {
                    chatStoreRemoteSyncBridgeJob = chatStoreRemoteSyncBridge.start(startupScope)
                }
                if (settingsRemoteSyncJob?.isActive != true) {
                    settingsRemoteSyncJob = startupScope.launch {
                        launch {
                            settingsRemoteSyncBridge.changes("settings/haptics").collect { revision ->
                                if (revision > 0L) hapticEnabled = getSharedPreferences("infinity_settings", MODE_PRIVATE)
                                    .getBoolean("haptic_enabled", true)
                            }
                        }
                        launch {
                            settingsRemoteSyncBridge.changes("settings/pet").collect { revision ->
                                if (revision > 0L) petPreferenceStore.reloadSyncedPreferences()
                            }
                        }
                        launch {
                            settingsRemoteSyncBridge.changes("settings/skills").collect { revision ->
                                if (revision > 0L) {
                                    agentSkillStore.refreshEnabled()
                                    try {
                                        skillStore.reloadSyncedPreferences()
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (failure: Exception) {
                                        InfinityLogger.logError("RealtimeSync.reloadSkillStore", failure)
                                    }
                                }
                            }
                        }
                        settingsRemoteSyncBridge.changes("settings/language").collect { revision ->
                            if (revision > 0L) {
                                val context = this@InfinityApplication
                                com.promenar.infinity.util.LocaleController.applyLanguage(
                                    context, com.promenar.infinity.util.LocaleController.getSavedLanguage(context),
                                )
                            }
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AppDiagnostics.record("realtime_sync.event", mapOf(
                    "action" to "启动失败", "outcome" to "失败", "errorCode" to "SYNC_START_FAILED",
                ))
            }
        }
    }

    override fun startActivity(intent: Intent) = startActivity(intent, null)

    override fun startActivity(intent: Intent, options: Bundle?) {
        if (intent.action != RestoreRelayActivity.ACTION_RESTART_MAIN ||
            intent.component?.className != RestoreRelayActivity::class.java.name
        ) {
            super.startActivity(intent, options)
            return
        }
        if (!realtimeRestoreRequested.compareAndSet(false, true)) return
        // 中继终止当前进程，主进程须先停止同步写入。新进程在恢复闸门再次放行后重新装配。
        val request = Intent(intent)
        startupScope.launch {
            try {
                realtimeSyncStartJob?.cancelAndJoin()
                chatStoreRemoteSyncBridgeJob?.cancelAndJoin()
                chatStoreRemoteSyncBridgeJob = null
                if (realtimeSyncOwner.isInitialized()) realtimeSyncCoordinator.stop()
                super.startActivity(request, options)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AppDiagnostics.record("realtime_sync.event", mapOf(
                    "action" to "恢复交接失败", "outcome" to "失败", "errorCode" to "SYNC_RESTORE_HANDOFF_FAILED",
                ))
                realtimeRestoreRequested.set(false)
                if (startupState.value == BackupStartupState.Ready) startRealtimeSyncAfterRecovery()
            }
        }
    }
    private val dualDatabaseRecoveryBootstrap: DualDatabaseRecoveryBootstrap by lazy {
        createDualDatabaseRecoveryBootstrap()
    }
    private var acceptedDualDatabaseOfferToken: String? = null
    var restoreRelayEarlyExit: Boolean = false
        private set
    val startupIssueManager = StartupIssueManager()
    val startupIssues: StateFlow<List<StartupIssue>> = startupIssueManager.issues
    private val _startupBlockedSummary = MutableStateFlow<String?>(null)
    val startupBlockedSummary: StateFlow<String?> = _startupBlockedSummary.asStateFlow()

    suspend fun resolveStartupIssue(issueId: String, action: StartupIssueAction, confirmed: Boolean = false): StartupIssueResolution =
        startupIssueManager.resolve(issueId, action, confirmed)

    suspend fun exportStartupDiagnostics(output: java.io.OutputStream) =
        com.promenar.infinity.startup.diagnostics.AppDiagnostics.export(output, startupIssueManager.formatIssues())

    suspend fun createDiagnosticSession(issueIds: List<String>, agentId: String, modelId: String? = null): com.promenar.infinity.data.model.Session =
        withContext(Dispatchers.IO) {
            StartupDiagnosticSessionFactory(
                startupIssueManager, sessionRepository, workspaceRepository,
                StartupDiagnosticSessionStrings(
                    title = { getString(com.promenar.infinity.R.string.startup_diagnostic_session_title, it) },
                    draft = { getString(com.promenar.infinity.R.string.startup_diagnostic_session_draft, it) },
                    noIssues = getString(com.promenar.infinity.R.string.startup_diagnostic_no_issues),
                ),
            ).createDiagnosticSession(issueIds, agentId, modelId).also(chatStore::upsertSession)
        }

    private val _startupState = MutableStateFlow<BackupStartupState>(BackupStartupState.Recovering)
    val startupState: StateFlow<BackupStartupState> = _startupState.asStateFlow()

    /** 启动期已提交的备份恢复摘要，供设置页展示各层结果。 */
    private val _backupRestoreResult = MutableStateFlow<com.promenar.infinity.data.backup.BackupRestoreResult?>(null)
    val backupRestoreResult: StateFlow<com.promenar.infinity.data.backup.BackupRestoreResult?> = _backupRestoreResult.asStateFlow()

    /** 启动时完成的备份恢复结果，界面弹出说明替换范围与待处理事项后清除。 */
    private val _backupRestoreNotice = MutableStateFlow<com.promenar.infinity.data.backup.BackupRestoreResult?>(null)
    val backupRestoreNotice: StateFlow<com.promenar.infinity.data.backup.BackupRestoreResult?> = _backupRestoreNotice.asStateFlow()

    fun consumeBackupRestoreNotice() {
        _backupRestoreNotice.value = null
    }

    /** 启动时待恢复事务确定性失败且已完整回滚；界面告知数据保持原状后清除。 */
    private val _restoreNotAppliedNotice = MutableStateFlow(false)
    val restoreNotAppliedNotice: StateFlow<Boolean> = _restoreNotAppliedNotice.asStateFlow()

    fun consumeRestoreNotAppliedNotice() {
        _restoreNotAppliedNotice.value = false
    }

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val modelCatalogUpdater by lazy {
        com.promenar.infinity.data.model.catalog.ModelCatalogUpdater.create(this) { catalog ->
            ModelCatalogRuntime.installPublished(catalog)
            ProviderManager.getInstance().refreshCatalogMetadata()
        }
    }
    private var catalogObserverRegistered = false

    private fun startModelCatalogUpdates() {
        if (!catalogObserverRegistered) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onStart(owner: androidx.lifecycle.LifecycleOwner) {
                    if (_startupState.value == BackupStartupState.Ready) {
                        startupScope.launch { modelCatalogUpdater.refresh() }
                        if (realtimeSyncOwner.isInitialized()) {
                            startupScope.launch(Dispatchers.IO) {
                                runCatching { realtimeSyncCoordinator.refreshNetworkPaths(force = false) }
                            }
                        }
                    }
                }
            })
            // 内置代理首次就绪或重启后，若规格库尚处于失败态或仅沿用内置快照，自动补刷一次。
            startupScope.launch {
                var previousPort: Int? = builtInProxyManager.endpoint.value?.port
                builtInProxyManager.endpoint.collect { endpoint ->
                    val nextPort = endpoint?.port
                    val becameAvailable = nextPort != null && nextPort != previousPort
                    previousPort = nextPort
                    if (becameAvailable && _startupState.value == BackupStartupState.Ready) {
                        val current = modelCatalogUpdater.status.value
                        if (current.phase == com.promenar.infinity.data.model.catalog.CatalogUpdatePhase.FAILED || !current.cached) {
                            modelCatalogUpdater.refresh(force = true)
                        }
                    }
                }
            }
            catalogObserverRegistered = true
        }
        startupScope.launch { modelCatalogUpdater.refresh() }
    }
    private var skillStoreMonitorJob: Job? = null
    private var startupRecoveryJob: Job? = null
    private var writersInitialized = false
    private var startupWriterSession: StartupWriterSession<PreparedStartupWriters>? = null
    private val startupMigrationStage = IdempotentStartupMigrationStage()
    private val startupBackgroundHealthMonitor = StartupBackgroundHealthMonitor { task, failure ->
        InfinityLogger.logError("StartupBackground.${task.name}", failure)
    }
    val startupBackgroundHealth: StateFlow<Map<StartupBackgroundTask, StartupBackgroundTaskHealth>> =
        startupBackgroundHealthMonitor.state

    val database: InfinityDatabase by lazy {
        LegacyDatabasePromoter.promote(this)
        Room.databaseBuilder(this, InfinityDatabase::class.java, "infinity_v2.db")
            .addMigrations(*com.promenar.infinity.data.local.db.INFINITY_DATABASE_MIGRATIONS)
            .addCallback(SessionMountNormalizationCallback { InfinityLogger.logError("SessionMountNormalization", it) })
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("INSERT OR IGNORE INTO kg_collections(id,kind,title,root_ref,created_at) VALUES('shared','shared','通用知识',NULL,0)")
                }
            })
            .build()
    }

    val toolExecutionLedger: ToolExecutionLedger by lazy {
        val guarded = StartupGuardedToolLedger(ToolExecutionLedgerRepository(database))
        object : ToolExecutionLedger by guarded {
            override suspend fun decideExactToolApproval(
                sessionId: String, request: ApprovalRequest, approved: Boolean,
            ): ExactToolApprovalDecision {
                val started = System.nanoTime()
                val decision = guarded.decideExactToolApproval(sessionId, request, approved)
                if (decision is ExactToolApprovalDecision.Decided) {
                    val key = decision.key
                    val call = request.calls.firstOrNull { it.toolCallId == key.toolCallId }
                    val status = if (approved) "APPROVED" else "REJECTED"
                    InfinityLogger.diagnostic("tool.approval", mapOf(
                        "sessionId" to key.sessionId,
                        "messageId" to key.assistantMessageId,
                        "callId" to key.toolCallId,
                        "toolName" to call?.toolName,
                        "runMode" to chatStore.getSession(sessionId)?.runMode?.name,
                        "approvalOutcome" to status,
                        "status" to status,
                        "errorCode" to if (approved) null else "APPROVAL_REJECTED",
                        "elapsedMs" to (System.nanoTime() - started) / 1_000_000,
                    ))
                }
                return decision
            }
        }
    }

    val askUserLedger by lazy {
        com.promenar.infinity.data.repository.AskUserLedgerRepository(database, sessionExecutionGate)
    }

    val sessionSecretVault = com.promenar.infinity.data.secret.SessionSecretVault()
    val secretOutputRedactor = com.promenar.infinity.data.secret.SecretOutputRedactor(sessionSecretVault)
    private val secretDestinations by lazy {
        com.promenar.infinity.data.secret.DefaultSecretDestinationWriter(
            git = { gitCredentialStore }, hosts = sshHostStore,
            provider = { ProviderManager.getInstance() }, jobs = { backgroundJobs }, vault = sessionSecretVault,
        )
    }
    val secretInputLedger by lazy {
        com.promenar.infinity.data.secret.SecretInputLedgerRepository(database, secretDestinations, sessionExecutionGate).also { ledger ->
            generationScope.launch(Dispatchers.IO) {
                while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                    try { ledger.expirePending() }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { /* 启动写屏障关闭时等待下一次检查。 */ }
                    kotlinx.coroutines.delay(1_000)
                }
            }
        }
    }
    val secretInputCoordinator: com.promenar.infinity.domain.secret.SecretInputCoordinator get() = secretInputLedger
    val secretOutputController: com.promenar.infinity.domain.secret.SecretOutputController by lazy {
        com.promenar.infinity.data.secret.DefaultSecretOutputController(sessionSecretVault, secretDestinations)
    }

    val localInferenceRuntimeGate: LocalInferenceRuntimeGate by lazy {
        LocalInferenceRuntimeGate.fromBuildConfig()
    }

    val localModelOverrideStore: com.promenar.infinity.data.local.inference.LocalModelOverrideStore by lazy {
        com.promenar.infinity.data.local.inference.LocalModelOverrideStore(
            AndroidKeyValueStoreFactory(this).open(
                com.promenar.infinity.data.local.inference.LocalModelOverrideStore.PREFS_NAME,
            ),
        )
    }

    private val recommendedProjectorNameForModel: (String) -> String? = { fileName ->
        findRecommendationByFilename(ModelCatalogRuntime.localRecommendations, fileName)?.mmproj?.filename
    }
    val localModelStorage: LocalModelStorage by lazy {
        LocalModelStorage(
            filesDir.resolve("models"),
            overridesReader = { localModelOverrideStore.overrides.value },
            mmprojFileNameProvider = recommendedProjectorNameForModel,
        )
    }

    val localInferenceEngine: LocalInferenceEngine by lazy {
        localInferenceRuntimeGate.requireAvailable()
        LocalInferenceEngine(this).also { engine ->
            engine.setIdleUnloadTimeoutMillis(
                LocalModelSlotStore(this).readIdleUnloadTimeout(LocalIdleUnloadTimeout.DEFAULT_ANDROID).timeoutMillis,
            )
            engine.onDemandModelPathResolver = { modelName ->
                localModelStorage.listModelsSnapshot()
                    .firstOrNull { it.fileName.equals(modelName, ignoreCase = true) }
                    ?.filePath
            }
            engine.onDemandContextOverrideResolver = { name -> localModelOverrideStore.get(name)?.contextLength }
            engine.onDemandProjectorPathResolver = { modelName ->
                localModelStorage.listModelsSnapshot()
                    .firstOrNull { it.fileName.equals(modelName, ignoreCase = true) }
                    ?.mmprojPath
            }
        }
    }

    val agentRepository: com.promenar.infinity.data.repository.AgentRepository by lazy {
        com.promenar.infinity.data.repository.AgentRepository(database.agentDao(), database.agentRuleRevisionDao(), database)
    }

    val parameterSchemeRepository: com.promenar.infinity.data.repository.ParameterSchemeRepository by lazy {
        com.promenar.infinity.data.repository.ParameterSchemeRepository(database.parameterSchemeDao())
    }

    val configResolver: com.promenar.infinity.domain.usecase.AgentConfigResolver by lazy {
        com.promenar.infinity.domain.usecase.AgentConfigResolver(
            getSharedPreferences("infinity_settings", MODE_PRIVATE)
        )
    }

    val createAgentUseCase: com.promenar.infinity.domain.usecase.CreateAgentUseCase by lazy {
        com.promenar.infinity.domain.usecase.CreateAgentUseCase(agentRepository)
    }

    val deleteAgentUseCase by lazy {
        com.promenar.infinity.domain.usecase.DeleteAgentUseCase(agentRepository, sessionRepository)
    }

    private val localWorkspaceBindings by lazy { LocalWorkspaceBindingStore(database) }

    val sessionRepository: SessionRepository by lazy {
        DeviceBoundSessionRepository(
            database, localWorkspaceBindings,
            newSessionRunMode = sessionRunModes::newSessionMode,
            onSessionCreated = { session -> knowledgeAccessPlanner.mountIfAlways(session) },
        )
    }

    val sessionRunModes by lazy {
        com.promenar.infinity.data.session.SessionRunModeService(database.sessionDao(), database.workspaceDao(), linux.runtime,
            onModeChanged = { sessionId, mode -> chatStore.updateSession(sessionId) { it.copy(runMode = mode) } })
    }

    /** 进入会话和发出模型请求前使用同一检查，失败仅阻断该会话请求。 */
    suspend fun checkSessionRunMode(sessionId: String): com.promenar.infinity.domain.generation.GenerationFailure? {
        val code = when (val check = sessionRunModes.check(sessionId)) {
            is com.promenar.infinity.data.session.SessionRunModeCheck.Available -> {
                chatStore.updateSession(sessionId) { it.copy(runMode = check.mode) }
                return null
            }
            is com.promenar.infinity.data.session.SessionRunModeCheck.EnvironmentUnavailable -> com.promenar.infinity.domain.generation.GenerationFailureCode.LINUX_UNAVAILABLE
            else -> com.promenar.infinity.domain.generation.GenerationFailureCode.RUN_MODE_REQUIRED
        }
        return com.promenar.infinity.domain.generation.GenerationFailure(code)
    }

    val workspaceIndexReconciliation: com.promenar.infinity.data.repository.SessionWorkspaceReconciler by lazy {
        com.promenar.infinity.data.repository.SessionWorkspaceReconciler(
            generationScope, File(noBackupFilesDir, "workspace-reconcile-pending"),
            reconcileSharedRoot = { rootUuid ->
                if (workspaceRepository.getByUuid(rootUuid, rootUuid) != null) {
                    (workspaceRepository as WorkspaceRepository).reconcileSessionWorkspace(rootUuid, null)
                }
            },
            reconcile = ::reconcileSessionHome,
        )
    }

    private fun requestSessionHomeReconcile(sessionId: String) { workspaceIndexReconciliation.request(sessionId) }

    private suspend fun awaitSessionHomeReconciliation(sessionId: String) {
        requestSessionHomeReconcile(sessionId)
        workspaceIndexReconciliation.awaitSettled(sessionId)
    }

    private suspend fun reconcileSessionHome(sessionId: String) {
        val started = System.nanoTime()
        try {
            // 已删除会话没有待维护的索引，不能为恢复请求重建会话根。
            val row = database.sessionDao().getById(sessionId)
            if (row != null) {
                val sharedSource = row.workspaceId?.let { database.workspaceDao().getById(it) }
                    ?.takeIf { it.kind == "branch_shared" }
                sharedSource?.let { workspaceIndexReconciliation.requestSharedRoot(it.location) }
                val root = row.workspaceRootUuid?.let { workspaceRepository.getByUuid(it, it) }
                    ?: workspaceRepository.ensureSessionRoot(sessionId)
                if (database.workspaceDao().getByLocation("branch_shared", root.uuid) != null) {
                    workspaceIndexReconciliation.requestSharedRoot(root.uuid)
                    workspaceIndexReconciliation.awaitSharedRootSettled(root.uuid)
                } else (workspaceRepository as WorkspaceRepository).reconcileSessionWorkspace(root.uuid, sessionId)
                sharedSource?.let { workspaceIndexReconciliation.awaitSharedRootSettled(it.location) }
            }
        } finally {
            InfinityLogger.diagnostic("linux.reconcile", mapOf(
                "sessionId" to sessionId,
                "elapsedMs" to (System.nanoTime() - started) / 1_000_000,
            ))
        }
    }

    private suspend fun sessionCommandHome(sessionId: String): File {
        val root = (workspaceRepository as WorkspaceRepository).sessionRootForCommand(sessionId)
        return File(root.physicalRootPath)
    }

    private suspend fun beginSessionMutation(sessionId: String, home: File): suspend () -> Unit {
        val row = database.sessionDao().getById(sessionId)
        val sharedRootUuid = row?.workspaceId?.let { database.workspaceDao().getById(it) }
            ?.takeIf { it.kind == "branch_shared" }?.location
        val finish = (workspaceRepository as WorkspaceRepository).captureSessionCommandIdentity(sessionId, home)
        var homeMarked = false
        try {
            workspaceIndexReconciliation.markDirty(sessionId)
            homeMarked = true
            sharedRootUuid?.let(workspaceIndexReconciliation::markSharedRootDirty)
        } catch (failure: Throwable) {
            if (homeMarked) workspaceIndexReconciliation.mutationFinished(sessionId)
            finish()
            throw failure
        }
        val closed = java.util.concurrent.atomic.AtomicBoolean()
        return {
            if (closed.compareAndSet(false, true)) {
                try { finish() } finally {
                    workspaceIndexReconciliation.mutationFinished(sessionId)
                    sharedRootUuid?.let(workspaceIndexReconciliation::sharedRootMutationFinished)
                }
            }
        }
    }

    val timedApprovalGrants by lazy {
        com.promenar.infinity.data.approval.TimedApprovalGrantStore(generationScope)
    }
    val toolAllowlistStore by lazy {
        com.promenar.infinity.data.repository.ToolAllowlistStore(java.io.File(noBackupFilesDir, "tool-allowlist"))
    }
    val toolOutputStore by lazy {
        com.promenar.infinity.data.repository.ToolOutputStore(java.io.File(noBackupFilesDir, "tool-outputs"))
    }
    val contextFoldStore by lazy {
        com.promenar.infinity.data.repository.ContextFoldStore(java.io.File(noBackupFilesDir, "context-folds"))
    }
    private val contextCompactionPipeline by lazy {
        com.promenar.infinity.data.generation.ContextCompactionPipeline(contextFoldStore)
    }
    val contextCompactionService: com.promenar.infinity.data.generation.ContextCompactionService by lazy {
        com.promenar.infinity.data.generation.ContextCompactionService(
            isGenerating = { sessionId ->
                generationCoordinator.isSessionBusy(sessionId)
            },
            manualCompaction = { sessionId, progress ->
                val taskId = "compaction-${java.util.UUID.randomUUID()}"
                generationPresentationStore.begin(sessionId, taskId)
                try {
                    generationRunnerFactory.createRuntime(sessionId, taskId).compactNow(sessionId, progress)
                } finally {
                    generationScope.launch {
                        kotlinx.coroutines.delay(3000)
                        generationPresentationStore.finish(sessionId, taskId)
                    }
                }
            },
            admission = { sessionId, block -> sessionExecutionGate.withNewSessionAdmission(sessionId, block) },
            applicationScope = generationScope,
        )
    }
    suspend fun estimateContextUsage(sessionId: String): com.promenar.infinity.data.generation.ContextUsageEstimate =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            sessionExecutionGate.withNewSessionAdmission(sessionId) {
                generationRunnerFactory.createRuntime(sessionId, "context-estimate").estimateContext(sessionId)
            }
        }
    suspend fun estimateDraftDocumentBudget(sessionId: String, text: String,
        documents: List<com.promenar.infinity.data.model.MessageDocumentAttachment>): com.promenar.infinity.data.generation.DraftDocumentBudget =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            sessionExecutionGate.withNewSessionAdmission(sessionId) {
                generationRunnerFactory.createRuntime(sessionId, "draft-budget").estimateDraftDocumentBudget(sessionId, text, documents)
            }
        }

    /** 外部文档查看器送往会话输入框的附件，由前台聊天页取走。 */
    val composerDocumentInbox: com.promenar.infinity.data.document.ComposerDocumentInbox by lazy {
        com.promenar.infinity.data.document.ComposerDocumentInbox()
    }

    val documentWorkspaceSaver: com.promenar.infinity.data.document.DocumentWorkspaceSaver by lazy {
        com.promenar.infinity.data.document.WorkspaceDocumentSaver(
            com.promenar.infinity.data.workspace.WorkspaceFileTargetResolver(
                sessionRepository, workspaceRepository, externalFolderManager, sessionWorkspaceResolver::resolve, skillCatalog.userRoot,
                sessionWorkspaceResolver::resolveWorkspace, sessionWorkspaceResolver::backend, modeFor = sessionRunModes::modeFor,
            ), workspaceRepository, externalFolderManager, pendingDocumentIndexCoordinator, sessionFor = sessionRepository::getById,
        )
    }
    private val userAttachmentWorkspaceStore by lazy {
        com.promenar.infinity.data.document.DefaultUserAttachmentWorkspaceStore(documentWorkspaceSaver)
    }
    private val agentNetworkSettings by lazy {
        com.promenar.infinity.data.network.AgentNetworkSettings(getSharedPreferences(
            com.promenar.infinity.data.network.AgentNetworkSettings.PREFERENCES_NAME, MODE_PRIVATE))
    }
    private val agentNetworkPolicy by lazy {
        com.promenar.infinity.domain.network.AgentNetworkPolicy(
            isTailnetHost = tailnetManager::isTailnetHost,
            tailnetRunning = { tailnetManager.state.value.phase == com.promenar.infinity.data.tailnet.TailnetPhase.RUNNING },
        )
    }
    val agentNetworkAccess: com.promenar.infinity.domain.network.AgentNetworkAccess by lazy {
        com.promenar.infinity.data.network.DefaultAgentNetworkAccess(tailnetManager, startupScope, builtInProxyManager)
    }

    val scriptFileApprovals by lazy { com.promenar.infinity.data.script.ScriptFileApprovalBroker() }
    private val scriptRuntime by lazy {
        com.promenar.infinity.domain.script.SupervisedScriptRuntime { session ->
            com.promenar.infinity.data.script.AndroidScriptProcess.bind(this, session)
        }
    }
    private val scriptToolRunner by lazy {
        com.promenar.infinity.data.script.AndroidScriptToolRunner(scriptRuntime, workspaceRepository, externalFolderManager,
            fileOperationRepository, pendingDocumentIndexCoordinator, scriptFileApprovals,
            sessionWorkspaceResolver::resolve, networkPolicy = agentNetworkPolicy, tailnetRouting = tailnetManager)
    }
    val generationInteractions by lazy {
        com.promenar.infinity.data.generation.GenerationInteractionStore(
            com.promenar.infinity.data.generation.FileHeadlessInteractionPersistence(
                java.io.File(noBackupFilesDir, "system-trigger-interaction.json"),
            ),
        ).also { interactions ->
            interactions.onHeadlessDecision = { prompt, allowed ->
                generationScope.launch {
                    try { resumeHeadlessInteraction(prompt, allowed) }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (failure: Exception) {
                        interactions.retryHeadlessResponse(prompt.id)
                        InfinityLogger.logError("SystemTriggerResume", failure)
                        if (interactions.pendingBySession.value[prompt.sessionId]?.id == prompt.id) {
                            systemTriggerNotifications.failed(prompt.sessionId, "", getString(R.string.schedule_notification_failed_reason))
                        }
                    }
                }
            }
        }
    }

    suspend fun resolveToolAllowlistScope(sessionId: String, target: String) =
        com.promenar.infinity.data.repository.ToolAllowlistScopes.resolveForSession(
            sessionId, target, sessionWorkspaceResolver::resolve, externalFolderManager,
        )

    suspend fun verifyTargetGrant(
        session: com.promenar.infinity.data.model.Session,
        skill: com.promenar.infinity.ui.chat.manager.registry.SkillDefinition,
        args: kotlinx.serialization.json.JsonObject,
        target: String,
    ): Boolean {
        return false
    }

    val messageRepository: IMessageRepository by lazy {
        MessageRepository(database.messageDao())
    }

    val sessionExporter: com.promenar.infinity.domain.export.SessionExporter by lazy {
        com.promenar.infinity.data.export.DefaultSessionExporter(
            this, messageRepository, sessionRepository, workspaceMediaResolver,
            agentName = { agentId -> agentRepository.getById(agentId)?.name },
            modelName = { modelId -> currentProviderModelsWithLocal().firstOrNull { it.id == modelId }?.name },
        )
    }

    val chatStore: ChatStore by lazy { ChatStore() }
    val sessionExecutionGate by lazy { com.promenar.infinity.data.session.SessionExecutionGate() }
    private val sessionWorkspaceParent: java.nio.file.Path
        get() = File(filesDir, com.promenar.infinity.data.workspace.SessionPrivateWorkspacePaths.DIRECTORY_NAME).toPath()
    private val sessionRestoreParent: java.nio.file.Path
        get() = File(noBackupFilesDir, com.promenar.infinity.data.session.SessionWorkspaceRootPolicy.RESTORE_RUNTIME_DIRECTORY).toPath()
    private val sessionWorkspaceRootPolicy: com.promenar.infinity.data.session.SessionWorkspaceRootPolicy
        get() = com.promenar.infinity.data.session.SessionWorkspaceRootPolicy(
            workspaceParent = sessionWorkspaceParent,
            restoreParent = sessionRestoreParent,
            additionalParents = mapOf("workspaces" to File(filesDir, "workspaces").toPath()),
        )
    private val workspaceInternalStorage by lazy {
        com.promenar.infinity.data.repository.WorkspaceInternalStorage(File(noBackupFilesDir, "workspace-internal").canonicalFile.toPath())
    }
    private val privateWorkspaceFileOps by lazy {
        com.promenar.infinity.data.repository.PrivateWorkspaceFileOps(workspaceInternalStorage)
    }
    private val workspaceMutationRecoveryCoordinator by lazy {
        com.promenar.infinity.data.repository.WorkspaceMutationRecoveryCoordinator(
            workspaceParent = sessionWorkspaceParent,
            loadUnfinished = { database.workspaceMutationDao().getUnfinished() },
            sessionExists = { sessionId -> database.sessionDao().getById(sessionId) != null },
            deletePrepared = { operationId ->
                check(database.workspaceMutationDao().deletePrepared(operationId) == 1) {
                    "PREPARED journal 恢复清理失败"
                }
            },
            deleteCommitted = { operationId ->
                check(database.workspaceMutationDao().deleteCommitted(operationId) == 1) {
                    "DB_COMMITTED journal 恢复清理失败"
                }
            },
            abandonUnchanged = { snapshot, expectedSessionExists, verifyDisk ->
                database.withTransaction {
                    val current = database.workspaceMutationDao().get(snapshot.operationId)
                    val payload = (com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec.decode(snapshot.payloadVersion, snapshot.payload)
                        as? com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult.Valid)?.payload
                    val sessionId = payload?.databaseTargetUuid
                    val session = sessionId?.let { database.sessionDao().getById(it) }
                    if (current != snapshot || (session != null) != expectedSessionExists) false
                    else {
                        if (session != null) {
                            check(session.workspaceRootUuid == snapshot.workspaceRootUuid) { "会话工作区绑定已变化" }
                            val root = checkNotNull(database.fileEntryDao().getAnyStateByUuidForLifecycle(snapshot.workspaceRootUuid, snapshot.workspaceRootUuid))
                            check(root.hash == payload?.expectedSha256 &&
                                com.promenar.infinity.data.session.SessionWorkspaceRootPolicy.isSameLocation(
                                    File(root.physicalRootPath).toPath(),
                                    sessionWorkspaceRootPolicy.resolveJournalSource(payload!!.sourceRelativePath, allowMissingRestoreContainer = false),
                                )) {
                                "会话根身份或路径不一致"
                            }
                            check(session.workspacePath == null ||
                                com.promenar.infinity.data.session.SessionWorkspaceRootPolicy.isSameLocation(
                                    File(session.workspacePath).toPath(),
                                    File(root.physicalRootPath).toPath(),
                                )) { "会话根路径不一致" }
                            com.promenar.infinity.data.repository.StartupJournalConsistency.rootSnapshot(
                                root, database.fileEntryDao().getAllStatesByWorkspaceRootForCleanup(root.uuid),
                                com.promenar.infinity.data.repository.SecureWorkspaceFileOps(),
                            )
                        }
                        verifyDisk()
                        when (snapshot.state) {
                            com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage.PREPARED -> database.workspaceMutationDao().deletePrepared(snapshot.operationId) == 1
                            com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage.DB_COMMITTED -> database.workspaceMutationDao().deleteCommitted(snapshot.operationId) == 1
                        }
                    }
                }
            },
            verifyRootIdentity = { path, identity ->
                privateWorkspaceFileOps.ensureRoot(
                    path,
                    initializeIdentity = false,
                    expectedIdentity = identity,
                )
                Unit
            },
            identityIsExternal = true,
            afterRootDeleted = privateWorkspaceFileOps::removePrivateData,
            hasExternalRootIdentity = privateWorkspaceFileOps::hasExternalRootIdentity,
            rootPolicy = sessionWorkspaceRootPolicy,
        )
    }
    private val workspaceFileMutationJournal by lazy {
        com.promenar.infinity.data.repository.RoomWorkspaceFileMutationJournal(database)
    }
    private val workspaceFileMutationRecoveryCoordinator by lazy {
        com.promenar.infinity.data.repository.WorkspaceFileMutationRecoveryCoordinator(database, privateWorkspaceFileOps)
    }
    private val sessionDeletionTargetResolver by lazy {
        com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver(
            database,
            sessionWorkspaceParent,
            verifyIdentity = { path, identity ->
                privateWorkspaceFileOps.ensureRoot(path, initializeIdentity = false, expectedIdentity = identity)
                Unit
            },
            rootPolicy = sessionWorkspaceRootPolicy,
        )
    }
    private val privateWorkspaceFileRetention by lazy {
        com.promenar.infinity.data.workspace.PrivateWorkspaceFileRetention(
            sessionWorkspaceResolver.projectsRoot, database.workspaceDao(),
        )
    }

    private val sessionKnowledgeRetention by lazy {
        com.promenar.infinity.data.workspace.SessionKnowledgeRetention(
            database, globalKnowledgeWorkspaceProvisioner::ensureRoot,
            verifyRoot = { path, identity ->
                privateWorkspaceFileOps.ensureRoot(path, initializeIdentity = false, expectedIdentity = identity)
                Unit
            },
            indexEvents = pendingDocumentIndexCoordinator,
        )
    }

    suspend fun privateWorkspaceSummary(sessionId: String): com.promenar.infinity.domain.workspace.PrivateWorkspaceSummary? =
        withContext(Dispatchers.IO) {
            val session = database.sessionDao().getById(sessionId) ?: return@withContext null
            if (session.workspaceRootUuid.isNullOrBlank() || session.workspacePath.isNullOrBlank()) {
                return@withContext null
            }
            if (!java.nio.file.Files.exists(File(session.workspacePath).toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                return@withContext null
            }
            val target = sessionDeletionTargetResolver.resolve(sessionId) ?: return@withContext null
            privateWorkspaceFileRetention.summary(target.physicalRoot)
        }

    val chatInspectorPreferenceStore: com.promenar.infinity.ui.chat.ChatInspectorPreferenceStore by lazy {
        com.promenar.infinity.ui.chat.ChatInspectorPreferenceStore(
            getSharedPreferences(com.promenar.infinity.ui.chat.ChatInspectorPreferenceStore.PREFS_NAME, MODE_PRIVATE),
        )
    }

    internal val theaterInspectorPreferenceStore: com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore by lazy {
        com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore(
            getSharedPreferences(
                com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore.PREFS_NAME,
                MODE_PRIVATE,
            ).asKeyValueStore(com.promenar.infinity.ui.story.TheaterInspectorPreferenceStore.PREFS_NAME),
        )
    }

    private val sessionWorkspaceMutationJournal by lazy {
        com.promenar.infinity.data.session.RoomSessionWorkspaceMutationJournal(
            database,
            sessionWorkspaceParent,
            verifyIdentity = { path, identity ->
                privateWorkspaceFileOps.ensureRoot(path, initializeIdentity = false, expectedIdentity = identity)
                Unit
            },
            afterRootDeleted = privateWorkspaceFileOps::removePrivateData,
            identityIsExternal = true,
            rootPolicy = sessionWorkspaceRootPolicy,
        )
    }

    private suspend fun isDatabaseOnlySession(sessionId: String): Boolean =
        database.sessionDao().getById(sessionId)?.let {
            com.promenar.infinity.data.story.catalog.isStudioDatabaseOnly(database, it)
        } ?: true

    private suspend fun prepareDatabaseOnlySessionDeletion(sessionId: String) {
        val rootUuid = database.sessionDao().getById(sessionId)?.workspaceRootUuid
        val shared = rootUuid?.let { database.workspaceDao().getByLocation("branch_shared", it) }
        if (shared != null && database.workspaceDao().countSessionReferences(shared.id) > 0) {
            // 先持久交接保留根；删除会话不能丢弃尚未执行的索引请求。
            workspaceIndexReconciliation.requestSharedRoot(checkNotNull(rootUuid))
        }
    }

    private suspend fun stopSessionForDeletion(sessionId: String) {
        generationCoordinator.cancelAndJoinSession(sessionId)
        generationCoordinator.release(sessionId, discardTerminal = true)
        scheduledTaskController.cancelForSession(sessionId)
        sshRuntime.closeOwner("agent:$sessionId")
        backgroundJobs.stopSession(sessionId)
    }

    private suspend fun closePendingSessionDeletionExecution(sessionId: String) {
        askUserLedger.cancelForDeletion(sessionId)
        database.toolExecutionLedgerDao().cancelOpenForSession(
            sessionId, "会话已进入删除事务", System.currentTimeMillis(),
        )
    }

    private suspend fun sessionDeletionVectorBarrier(
        sessionId: String, rootUuid: String = "", fileUuids: List<String> = emptyList(),
    ): com.promenar.infinity.data.session.SessionDeletionBarrier {
        val lease = awaitVectorizationQueue().acquireSessionDeleteBarrier(sessionId, rootUuid, fileUuids)
        return object : com.promenar.infinity.data.session.SessionDeletionBarrier {
            override suspend fun awaitReady() = lease.awaitReady()
            override suspend fun commit() = lease.commit()
            override suspend fun abort() = lease.abort()
        }
    }

    private val storyStudioWorkspaceDeletion by lazy {
        com.promenar.infinity.data.story.catalog.StoryStudioWorkspaceDeletion(
            db = database,
            resolver = sessionDeletionTargetResolver,
            journal = sessionWorkspaceMutationJournal,
            gate = sessionExecutionGate,
            recoverSessionDeletion = workspaceMutationRecoveryCoordinator::recoverSessionOrThrow,
            isDatabaseOnlySession = ::isDatabaseOnlySession,
            prepareDatabaseOnlyDeletion = ::prepareDatabaseOnlySessionDeletion,
            cancelAndJoinGeneration = ::stopSessionForDeletion,
            recoverFileMutations = { target ->
                workspaceFileMutationRecoveryCoordinator.recoverRootOrThrow(target.workspaceRootUuid)
            },
            closePendingExecution = ::closePendingSessionDeletionExecution,
            acquireVectorBarrier = { target ->
                sessionDeletionVectorBarrier(target.sessionId, target.workspaceRootUuid, target.fileUuids)
            },
            acquireDatabaseOnlyVectorBarrier = { sessionDeletionVectorBarrier(it) },
            afterDatabaseCommit = { target ->
                pendingDocumentIndexCoordinator.clearCommitted(target.workspaceRootUuid, target.fileUuids)
            },
            cleanupSessionData = { id ->
                check(!database.sessionDao().existsById(id)) { "画室会话仍存在" }
                chatStore.removeSession(id)
                database.sessionDao().getAll().filter { it.parentSessionDeleted }.forEach { row ->
                    chatStore.updateSession(row.id) { it.copy(parentSessionId = row.parentSessionId, parentSessionDeleted = true) }
                }
                petMemoryStore.forget(id)
                cleanupDeletedSessionRuntime(id)
                com.promenar.infinity.data.session.RemoteSessionDeletionCleanup(database).complete(id)
            },
            resumeScheduling = { scheduledTaskController.resumeSchedulingForSession(it) },
        )
    }

    private val sessionDeletionCoordinator by lazy {
        val journal = sessionWorkspaceMutationJournal
        val transaction = com.promenar.infinity.data.session.RoomSessionDeletionTransaction(database)
        com.promenar.infinity.data.session.SessionDeletionCoordinator(
            gate = sessionExecutionGate,
            recoverSessionDeletion = workspaceMutationRecoveryCoordinator::recoverSessionOrThrow,
            resolveTarget = sessionDeletionTargetResolver::resolve,
            isDatabaseOnlySession = ::isDatabaseOnlySession,
            deleteDatabaseOnly = { sessionId ->
                transaction.deleteWithoutWorkspace(sessionId) {
                    check(isDatabaseOnlySession(sessionId)) { "会话已建立私有工作区，请重试删除" }
                    prepareDatabaseOnlySessionDeletion(sessionId)
                }
            },
            cancelAndJoinGeneration = ::stopSessionForDeletion,
            recoverFileMutations = { target ->
                workspaceFileMutationRecoveryCoordinator.recoverRootOrThrow(target.workspaceRootUuid)
            },
            closePendingExecution = ::closePendingSessionDeletionExecution,
            acquireVectorBarrier = { target ->
                sessionDeletionVectorBarrier(target.sessionId, target.workspaceRootUuid, target.fileUuids)
            },
            acquireDatabaseOnlyVectorBarrier = { sessionDeletionVectorBarrier(it) },
            journal = journal,
            deleteDatabase = transaction::delete,
            deleteDatabaseKeepingFiles = { target, operationId, retained ->
                transaction.deleteKeepingFiles(target, operationId) {
                    retained.register()
                    if (retained.archivePath == null) unifiedResourceRegistry.backfill()
                }
            },
            afterDatabaseCommit = { target ->
                pendingDocumentIndexCoordinator.clearCommitted(
                    target.workspaceRootUuid,
                    target.fileUuids,
                )
            },
            cleanupSessionData = ::cleanupDeletedSessionRuntime,
            retainWorkspace = { target ->
                withContext(Dispatchers.IO) {
                    val session = checkNotNull(database.sessionDao().getById(target.sessionId))
                    privateWorkspaceFileRetention.prepare(target.physicalRoot, session.title)
                }
            },
            archiveWorkspace = { target ->
                withContext(Dispatchers.IO) {
                    val session = checkNotNull(database.sessionDao().getById(target.sessionId))
                    sessionKnowledgeRetention.prepare(target, session.title)
                }
            },
        )
    }

    private suspend fun cleanupDeletedSessionRuntime(sessionId: String) {
        timedApprovalGrants.revokeAll(sessionId)
        sessionSecretVault.clearSession(sessionId)
        secretOutputRedactor.clearSession(sessionId)
        chatInspectorPreferenceStore.deleteSession(sessionId)
        com.promenar.infinity.data.session.cleanupSessionRuntimeData(
            // 会话私有工作区只属于该会话，删除会话时一并撤销绑定到它的白名单条目。
            { toolAllowlistStore.removeScope("session:$sessionId") },
            { toolOutputStore.deleteSession(sessionId) },
            deleteMounts = { externalFolderManager.deleteSessionMounts(sessionId); knowledgeTurns.forget(sessionId) },
            deleteFolds = { contextFoldStore.deleteSession(sessionId) },
            deleteSubagents = { subagentLauncher.deleteSession(sessionId) },
            deleteComposerQueue = {
                composerDraftRecovery.deleteSession(sessionId)
                generationPresentationStore.discardSubmittedDraft(sessionId)
                generationPresentationStore.discardComposerAttachments(sessionId)
                generationPresentationStore.discardComposerText(sessionId)
                composerQueueStore.deleteSession(sessionId)
            },
            deleteCanvases = { canvasStore.deleteSession(sessionId) },
            deleteJobs = { backgroundJobs.deleteSession(sessionId); linuxWakeInbox.deleteSession(sessionId) },
            deleteSchedules = { scheduledTaskController.deleteForSession(sessionId) },
            deleteTriggerInteraction = { generationInteractions.clearHeadless(sessionId) },
        )
    }

    private suspend fun finishRemoteSessionDeletion(sessionId: String) =
        sessionExecutionGate.withSessionDeletionSequence(sessionId) {
            if (database.sessionDao().existsById(sessionId)) return@withSessionDeletionSequence
            try {
                sessionExecutionGate.withDeletion(sessionId, null, beforeAdmissionsDrained = {
                    scheduledTaskController.cancelForSession(sessionId)
                    generationCoordinator.cancelAndJoinSession(sessionId)
                    generationCoordinator.release(sessionId, discardTerminal = true)
                    backgroundJobs.stopSession(sessionId)
                    sshRuntime.closeOwner("agent:$sessionId")
                }) {
                    val vectorBarrier = awaitVectorizationQueue().acquireSessionDeleteBarrier(sessionId, "", emptyList())
                    try {
                        vectorBarrier.awaitReady()
                    } catch (failure: Throwable) {
                        withContext(kotlinx.coroutines.NonCancellable) {
                            runCatching { vectorBarrier.abort() }.exceptionOrNull()?.let(failure::addSuppressed)
                        }
                        throw failure
                    }
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        vectorBarrier.commit()
                        chatStore.removeSession(sessionId)
                        database.sessionDao().getAll().filter { it.parentSessionDeleted }.forEach { row ->
                            chatStore.updateSession(row.id) { it.copy(parentSessionId = row.parentSessionId, parentSessionDeleted = true) }
                        }
                        petMemoryStore.forget(sessionId)
                        cleanupDeletedSessionRuntime(sessionId)
                    }
                }
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    scheduledTaskController.resumeSchedulingForSession(sessionId)
                }
            }
        }

    suspend fun deleteSessionRecoverably(sessionId: String, keepFiles: Boolean = false):
        com.promenar.infinity.data.session.SessionDeletionResult = deleteSessionRecoverably(
        sessionId, if (keepFiles) com.promenar.infinity.domain.session.SessionFileRetentionMode.PROMOTE_TO_PROJECT
        else com.promenar.infinity.domain.session.SessionFileRetentionMode.DELETE,
    )

    suspend fun deleteSessionRecoverably(
        sessionId: String, retentionMode: com.promenar.infinity.domain.session.SessionFileRetentionMode,
    ): com.promenar.infinity.data.session.SessionDeletionResult = try {
        withContext(Dispatchers.IO) {
            val result = sessionDeletionCoordinator.delete(sessionId, retentionMode)
            val fields = buildMap<String, Any?> {
                put("sessionId", sessionId)
                put("retentionMode", retentionMode.name)
                put("deleted", result !is com.promenar.infinity.data.session.SessionDeletionResult.Failed)
                put(
                    "outcome",
                    when (result) {
                        com.promenar.infinity.data.session.SessionDeletionResult.Deleted -> "Deleted"
                        com.promenar.infinity.data.session.SessionDeletionResult.AlreadyDeleted -> "AlreadyDeleted"
                        is com.promenar.infinity.data.session.SessionDeletionResult.DeletedKeepingFiles -> "DeletedKeepingFiles"
                        is com.promenar.infinity.data.session.SessionDeletionResult.Failed -> "Failed"
                    },
                )
                if (result is com.promenar.infinity.data.session.SessionDeletionResult.Failed) {
                    put("errorCode", result.error.code.name)
                }
            }
            InfinityLogger.diagnostic("session.delete", fields)
            if (result is com.promenar.infinity.data.session.SessionDeletionResult.Failed) {
                InfinityLogger.logError("SessionDeletion", result.error.cause)
            }
            if (result !is com.promenar.infinity.data.session.SessionDeletionResult.Failed) {
                timedApprovalGrants.revokeAll(sessionId)
                // 会话删除后，宠物台词记忆与宽屏检视器持久化状态里对应的条目一并清掉。
                petMemoryStore.forget(sessionId)
                chatInspectorPreferenceStore.deleteSession(sessionId)
            }
            database.sessionDao().getAll().filter { it.parentSessionDeleted }.forEach { row ->
                chatStore.updateSession(row.id) { it.copy(parentSessionId = row.parentSessionId, parentSessionDeleted = true) }
            }
            result
        }
    } finally {
        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
            scheduledTaskController.resumeSchedulingForSession(sessionId)
        }
    }

    private val generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val composerDraftRecovery = com.promenar.infinity.data.chat.queue.ComposerDraftRecoveryStore()
    /** 各聊天会话的 Agent 浏览器页面，WebView 只在主线程创建。 */
    val agentBrowser: com.promenar.infinity.ui.browser.AgentBrowserHost by lazy { com.promenar.infinity.ui.browser.AgentBrowserHost(this) }
    val canvasStore: com.promenar.infinity.data.canvas.CanvasStore by lazy {
        com.promenar.infinity.data.artifact.ArtifactLifecycleCanvasStore(com.promenar.infinity.data.canvas.FileCanvasStore(
            java.io.File(filesDir, "session_canvases"),
            workspaceFiles = com.promenar.infinity.data.canvas.WorkspaceCanvasFiles(
                com.promenar.infinity.data.workspace.WorkspaceFileTargetResolver(
                    sessionRepository, workspaceRepository, externalFolderManager,
                    sessionWorkspaceResolver::resolve, skillCatalog.userRoot,
                    sessionWorkspaceResolver::resolveWorkspace, sessionWorkspaceResolver::backend,
                    modeFor = sessionRunModes::modeFor,
                ),
                workspaceRepository, fileOperationRepository, externalFolderManager, pendingDocumentIndexCoordinator,
            ),
        )) { fileSessionArtifacts }
    }
    private val fileSessionArtifacts by lazy {
        com.promenar.infinity.data.artifact.FileSessionArtifacts(java.io.File(filesDir, "session_artifacts"), canvasStore, workspaceMediaResolver)
    }
    /** 会话产物：画布与文件快照合并后的列表，产物页与本轮产物卡读取。 */
    val sessionArtifacts: com.promenar.infinity.data.artifact.SessionArtifactRepository by lazy {
        fileSessionArtifacts
    }
    val composerQueueStore: com.promenar.infinity.data.chat.queue.ComposerQueueStore by lazy {
        com.promenar.infinity.data.chat.queue.FileComposerQueueStore(
            java.io.File(filesDir, "composer_queue"),
            { uri -> contentResolver.openInputStream(android.net.Uri.parse(uri)) },
            isUserPersisted = { _, userId -> messageRepository.getById(userId) != null },
            applicationScope = generationScope,
            panelMessageListener = { productionReviewDispatcher },
        )
    }
    val generationPresentationStore by lazy {
        com.promenar.infinity.data.generation.GenerationPresentationStore()
    }
    /** 运行中命令的实时输出，只存内存。 */
    val toolLiveOutputStore by lazy { com.promenar.infinity.data.exec.ToolLiveOutputStore() }
    val subagentRunStore by lazy {
        com.promenar.infinity.data.subagent.SubagentRunStore(java.io.File(noBackupFilesDir, "subagents"))
    }
    val subagentApprovalBroker by lazy {
        com.promenar.infinity.data.subagent.SubagentApprovalBroker().also { broker ->
            broker.notifier = com.promenar.infinity.background.subagent.SubagentApprovalNotifications(this) { sessionId ->
                generationCoordinator.observe(sessionId).value
            }
        }
    }
    private val subagentToolHost = object : com.promenar.infinity.data.subagent.SubagentToolHost {
        override suspend fun tools(session: com.promenar.infinity.data.model.Session) = sessionToolResolver.resolveForExecution(session)

        override suspend fun target(
            session: com.promenar.infinity.data.model.Session,
            tool: com.promenar.infinity.data.remote.protocol.ProtocolTool,
            arguments: String,
        ) = com.promenar.infinity.data.generation.resolveSessionToolTarget(
            session, tool, arguments, workspaceRepository, externalFolderManager, sshHostStore, sshRuntime::sessionHost, linuxSessionFiles,
            builtinFiles = builtinSessionFiles,
        )

        override suspend fun isGranted(sessionId: String, toolName: String, target: String) = false

        override suspend fun remember(sessionId: String, toolName: String, target: String) = Unit

        override fun preview(toolName: String, arguments: kotlinx.serialization.json.JsonObject): String =
            com.promenar.infinity.ui.chat.ApprovalPreview.format(toolName, arguments)?.let { preview ->
                listOfNotNull(preview.target.takeIf(String::isNotBlank), preview.detail?.takeIf(String::isNotBlank)).joinToString("\n")
            }.orEmpty()

        override suspend fun execute(
            tool: com.promenar.infinity.data.remote.protocol.ProtocolTool,
            arguments: kotlinx.serialization.json.JsonObject,
            context: com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext,
        ): com.promenar.infinity.data.subagent.SubagentToolOutcome {
            val skill = skillRegistry.getSkillByRuntimeToolId(tool.runtimeToolId)?.takeIf { it.name == tool.function.name }
                ?: return com.promenar.infinity.data.subagent.SubagentToolOutcome("工具当前不可用", failed = true)
            val result = try { skill.execute(arguments, context) }
                finally { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { reconcileBranchWorkspace(context.sessionId) } }
            val failed = result.status != "success"
            return com.promenar.infinity.data.subagent.SubagentToolOutcome(
                if (failed) com.promenar.infinity.ui.chat.manager.ToolFailureSummary.format(result.content) else result.content,
                failed,
            )
        }
    }
    internal val generationLocalProviders by lazy {
        com.promenar.infinity.data.generation.LocalGenerationProviderFactory { modelId ->
            LlmProvider.local(localInferenceEngine, modelId)
        }
    }
    val subagentControls: com.promenar.infinity.data.subagent.SubagentControls get() = subagentLauncher
    val branchPlans by lazy { com.promenar.infinity.data.branch.BranchPlanLedger(database, sessionExecutionGate) }
    private val sessionMailbox by lazy {
        com.promenar.infinity.data.branch.SessionMessageStore(database, generationScope, { systemTurnDispatcher }, chatStore,
            generationMessageManager, { getString(R.string.branch_auto_processing_paused) })
    }
    private val branchWorktrees by lazy {
        com.promenar.infinity.data.branch.BranchWorktreeService(
            resolveDirectory = { session ->
                session.worktreeDirectory ?: session.workspaceId?.let { database.workspaceDao().getById(it) }
                    ?.let(com.promenar.infinity.data.workspace.LinuxWorkspaceLocation::workingDirectory) ?: "/workspace"
            },
            execute = { session, cwd, command ->
                withContext(Dispatchers.IO) {
                    val base = branchUnderlyingWorkspace(session)
                    val launch = linux.runtime.prepareLaunch(com.promenar.infinity.domain.linux.LinuxLaunchSpec.shell(command, base)
                        .copy(workingDirectory = cwd, wakeInbox = linuxWakeInbox.prepare(session.id), mounts = externalFolderManager.visible(session.id).filter { it.commandAccessible }
                            .map { com.promenar.infinity.domain.linux.LinuxBind(File(it.sourceId), "/mnt/${it.alias}") }))
                    val output = backgroundCommandRunner.run(com.promenar.infinity.data.exec.BuiltinCommandRequest(
                        launch.command, launch.hostWorkingDirectory, launch.environment, timeoutSeconds = 120))
                    com.promenar.infinity.data.branch.BranchWorktreeCommandOutput(output.exitCode, output.stdout, output.stderr,
                        output.timedOut, output.stdoutTruncated || output.stderrTruncated)
                }
            },
        )
    }
    private suspend fun branchUnderlyingWorkspace(session: com.promenar.infinity.data.local.db.entity.SessionEntity): File {
        val workspace = if (session.workspaceId != null)
            sessionWorkspaceResolver.resolveWorkspace(session.workspaceId) else sessionWorkspaceResolver.resolve(session.id)
        return when (workspace) {
            is com.promenar.infinity.data.workspace.SessionWorkspace.Directory -> workspace.root
            is com.promenar.infinity.data.workspace.SessionWorkspace.Unavailable -> error(workspace.reason)
            com.promenar.infinity.data.workspace.SessionWorkspace.Private -> File(workspaceRepository.ensureSessionRoot(session.id).physicalRootPath)
        }
    }
    private suspend fun branchMountedDirectory(session: com.promenar.infinity.data.local.db.entity.SessionEntity, path: String): File? {
        if (path == "/workspace" || path.startsWith("/workspace/")) return File(branchUnderlyingWorkspace(session), path.removePrefix("/workspace").removePrefix("/"))
        if (path.startsWith("/mnt/")) {
            val alias = path.removePrefix("/mnt/").substringBefore('/')
            val mount = externalFolderManager.visible(session.id).singleOrNull { it.alias == alias && it.commandAccessible } ?: return null
            return File(mount.sourceId, path.removePrefix("/mnt/$alias").removePrefix("/"))
        }
        return null
    }
    private val branchService: com.promenar.infinity.data.branch.BranchSessionService by lazy {
        com.promenar.infinity.data.branch.BranchSessionService(database, branchPlans, askUserLedger, generationScope,
            generationCoordinator, chatStore, generationMessageManager, ::loadGenerationSession,
            { workspaceRepository.ensureSessionRoot(it); Unit }, branchWorktrees, sessionMailbox, sessionExecutionGate,
            { generationForegroundController.track(it) }, { getString(R.string.branch_worktree_failed, it) },
            subagentTitle = { parent, id -> subagentLauncher.read(parent, id).description },
            reconcileSharedSource = { rootUuid, _ ->
                workspaceIndexReconciliation.requestSharedRoot(rootUuid)
            })
    }
    private val agentConfigService: com.promenar.infinity.data.agentconfig.AgentConfigService by lazy {
        com.promenar.infinity.data.agentconfig.AgentConfigService(
            agentRepository, sessionRepository,
            catalog = { session ->
                val providers = ProviderManager.getInstance()
                val configured = providers.providers.value.mapTo(hashSetOf()) { it.id }
                val directory = sessionWorkspaceResolver.resolve(session.id) as? com.promenar.infinity.data.workspace.SessionWorkspace.Directory
                val fileSkills = skillCatalog.scan(directory?.let { com.promenar.infinity.data.skills.SkillWorkspace(it.workspace.id, it.root) }).skills
                com.promenar.infinity.data.agentconfig.AgentConfigCatalog(
                    models = providers.providerModels.value.filter { it.providerId in configured }.associate { it.id to it.name } +
                        com.promenar.infinity.data.local.inference.LocalSessionModelBridge.currentVisibleLocalModels().associate { it.id to it.name },
                    skills = skillRepository.getAllCustomSkills().first().associate { it.id to it.name } + fileSkills.associate { it.id to (it.displayName ?: it.name) },
                    mcpServers = skillRepository.getAllMcpServers().first().associate { it.id to it.name },
                )
            },
            workspaceName = { id -> database.workspaceDao().getById(id)?.takeUnless { it.kind == "branch_shared" }?.displayName },
            ragConfig = { ragConfigPersistence.loadFullConfig() },
            fallbackModelId = { ProviderManager.getInstance().getMainConfiguredModelId() },
            database = database,
            onSessionSaved = { saved, created, fields ->
                if (created) chatStore.upsertSession(saved) else chatStore.updateSession(saved.id) { current ->
                    current.copy(
                        title = if ("title" in fields) saved.title else current.title,
                        customPrompt = if ("customPrompt" in fields) saved.customPrompt else current.customPrompt,
                        modelId = if ("modelId" in fields) saved.modelId else current.modelId,
                        inferenceParams = if ("inferenceParams" in fields) saved.inferenceParams else current.inferenceParams,
                        activeSkillIds = if ("activeSkillIds" in fields) saved.activeSkillIds else current.activeSkillIds,
                        activeMcpServerIds = if ("activeMcpServerIds" in fields) saved.activeMcpServerIds else current.activeMcpServerIds,
                    )
                }
            },
        )
    }
    val branchControls: com.promenar.infinity.domain.branch.BranchControls get() = branchService
    suspend fun reconcileBranchWorkspace(sessionId: String): Unit = branchService.afterTools(sessionId)
    suspend fun sessionCommunicationApprovalTarget(session: com.promenar.infinity.data.model.Session, tool: String, arguments: String): String? =
        if (tool == com.promenar.infinity.domain.agentconfig.AgentConfigTools.WRITE)
            agentConfigService.preflight(session, arguments).target
        else branchService.approvalTarget(session, tool, arguments)
    private val subagentCompletions by lazy { com.promenar.infinity.data.trigger.SubagentCompletionSteering(generationScope) }
    private val subagentResultFiles by lazy {
        com.promenar.infinity.data.subagent.SubagentResultFiles(
            sessionRepository, workspaceRepository, externalFolderManager, sessionWorkspaceResolver::resolve,
            skillCatalog.userRoot, pendingDocumentIndexCoordinator, modeFor = sessionRunModes::modeFor,
            linuxFiles = linux.files, directoryBackend = sessionWorkspaceResolver::backend,
        )
    }
    private val subagentRuntimeTexts get() = com.promenar.infinity.data.subagent.SubagentRuntimeTexts(
        retry = { code, seconds, attempt -> getString(R.string.subagent_retry, getString(when (code) { com.promenar.infinity.domain.generation.GenerationFailureCode.RATE_LIMIT -> R.string.subagent_retry_rate_limit; com.promenar.infinity.domain.generation.GenerationFailureCode.NETWORK -> R.string.subagent_retry_network; com.promenar.infinity.domain.generation.GenerationFailureCode.TIMEOUT -> R.string.subagent_retry_timeout; com.promenar.infinity.domain.generation.GenerationFailureCode.SERVER -> R.string.subagent_retry_server; else -> R.string.subagent_retry_unknown }), seconds, attempt) },
        interrupted = getString(R.string.bg_subagent_interrupted),
        resultWriteFailed = getString(R.string.bg_subagent_result_write_failed),
        executionFailed = getString(R.string.bg_subagent_execution_failed),
        persistenceFailed = getString(R.string.bg_subagent_persistence_failed),
        stopPersistenceFailed = getString(R.string.bg_subagent_stop_persistence_failed),
        contextLimit = getString(R.string.bg_subagent_context_limit),
        modelUnavailable = { getString(R.string.subagent_model_unavailable, it) },
        modelToolCallingUnsupported = getString(R.string.ux2_unavailable_tool_calling),
    )
    val subagentLauncher by lazy {
        com.promenar.infinity.data.subagent.SubagentLauncher(
            runner = com.promenar.infinity.data.subagent.SubagentRunner(
                models = com.promenar.infinity.data.subagent.RoutedSubagentModelClient(
                    com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
                ) { modelId -> generationLocalProviders.create(modelId) },
                maxStreamRetries = { getSharedPreferences("infinity_settings", MODE_PRIVATE).getInt(com.promenar.infinity.domain.generation.STREAM_RETRY_LIMIT_KEY, com.promenar.infinity.domain.generation.DEFAULT_STREAM_RETRY_LIMIT).coerceIn(0, com.promenar.infinity.domain.generation.MAX_STREAM_RETRY_LIMIT) }, retryText = subagentRuntimeTexts.retry,
                host = subagentToolHost,
                approvals = subagentApprovalBroker,
                liveOutput = toolLiveOutputStore,
                contextLimitText = subagentRuntimeTexts.contextLimit,
                modelSupportsToolCalling = { modelId -> com.promenar.infinity.data.subagent.SubagentModelSelection.supportsToolCalling(
                    modelId, currentProviderModelsWithLocal(),
                ) },
                modelUnavailableText = subagentRuntimeTexts.modelUnavailable,
                modelToolCallingUnsupportedText = subagentRuntimeTexts.modelToolCallingUnsupported,
            ),
            store = subagentRunStore,
            session = ::loadGenerationSession,
            modelFor = { session ->
                // 与父会话生成相同的模型选择顺序。
                session.modelId?.takeIf(String::isNotBlank)
                    ?: configResolver.resolve(agentRepository.getById(session.agentId)).modelId.takeIf(String::isNotBlank)
                    ?: ProviderManager.getInstance().getMainConfiguredModelId()
            },
            taskTokenLimit = {
                getSharedPreferences("infinity_settings", MODE_PRIVATE).getInt("task_token_limit", 0).coerceAtLeast(0).toLong()
            },
            applicationScope = CoroutineScope(generationScope.coroutineContext + Dispatchers.IO),
            dispatcher = { systemTurnDispatcher },
            contextWindow = { modelId -> currentProviderModelsWithLocal().find { it.id == modelId }?.contextLength },
            writeResult = subagentResultFiles::write,
            texts = subagentRuntimeTexts,
            modelPolicyFor = { agentRepository.getById(it.agentId)?.subagentModelPolicy ?: com.promenar.infinity.data.agent.AgentSubagentModelPolicy() },
        ).also { launcher ->
            generationScope.launch {
                launcher.activeRuns.map { it.isNotEmpty() }.distinctUntilChanged().collect { active ->
                    if (active) generationForegroundController.trackSubagents()
                }
            }
        }
    }
    val generationForegroundController:
        com.promenar.infinity.background.generation.GenerationForegroundController by lazy {
        com.promenar.infinity.background.generation.AndroidGenerationForegroundController(this)
    }
    val appIntentRouter by lazy {
        com.promenar.infinity.navigation.AppIntentRouter(
            sessionOpenTokens = com.promenar.infinity.navigation.AndroidSessionOpenTokenStore(this),
        ) { taskId, sessionId ->
            generationCoordinator.observe(sessionId).value?.taskId == taskId
        }
    }
    @Volatile var visibleSessionId: String? = null
    val sessionOpenIntentFactory: com.promenar.infinity.navigation.SessionOpenIntentFactory by lazy {
        com.promenar.infinity.navigation.AndroidSessionOpenIntentFactory(this, appIntentRouter)
    }
    val systemTriggerNotifications by lazy {
        com.promenar.infinity.background.trigger.SystemTriggerNotifications(this, sessionOpenIntentFactory) { visibleSessionId }
    }
    private val systemTurnRuntime by lazy {
        com.promenar.infinity.data.trigger.ApplicationSystemTurnRuntime(
                startup = startupState, store = chatStore,
                subagentCompletions = subagentCompletions,
                admitMessageWake = sessionMailbox::admitWake,
                findSession = ::loadGenerationSession,
                exists = { id -> database.sessionDao().getById(id) != null },
                hasApproval = { id -> database.sessionDao().hasPendingUserInteraction(id) },
                messages = generationMessageManager, coordinator = generationCoordinator,
                foreground = generationForegroundController, interactions = generationInteractions,
                executionGate = sessionExecutionGate,
                notify = { request, outcome, reply ->
                    try { systemTriggerNotifications.result(request, outcome, reply) }
                    catch (failure: Exception) { InfinityLogger.logError("SystemTriggerNotification", failure) }
                },
                failureText = { error -> error?.let {
                    com.promenar.infinity.ui.chat.GenerationFailureNotice.template(
                        com.promenar.infinity.ui.chat.GenerationFailureNotice.from(it.failure),
                    ).let { text -> getString(text.resourceId, *text.args.toTypedArray()) }
                } ?: getString(R.string.schedule_notification_failed_reason) },
        )
    }
    val systemTurnDispatcher: com.promenar.infinity.domain.trigger.SystemTurnDispatcher by lazy {
        com.promenar.infinity.data.trigger.DefaultSystemTurnDispatcher(
            generationScope, systemTurnRuntime,
            failureMessage = getString(R.string.schedule_notification_failed_reason),
            interruptedMessage = getString(R.string.schedule_interrupted),
        )
    }
    val scheduledTaskController by lazy {
        com.promenar.infinity.data.schedule.DefaultScheduledTaskController(this, database,
            object : com.promenar.infinity.domain.trigger.SystemTurnDispatcher {
                override suspend fun request(request: com.promenar.infinity.domain.trigger.SystemTurnRequest) =
                    systemTurnDispatcher.request(request)
            },
            withdrawPending = { (systemTurnDispatcher as com.promenar.infinity.data.trigger.DefaultSystemTurnDispatcher).withdrawPendingSource(it) },
        )
    }

    /** 前台可见时由进程内计时器准点触发定时任务；系统闹钟与 JobScheduler 只在后台兜底。 */
    private fun startForegroundScheduleTicker() {
        val ticker = com.promenar.infinity.data.schedule.ForegroundScheduleTicker(
            scope = generationScope,
            tasks = scheduledTaskController.observe(null),
            foreground = androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.currentStateFlow
                .map { it.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) },
            clock = System::currentTimeMillis,
            fire = { id -> scheduledTaskController.fire(id) },
        )
        generationScope.launch { ticker.run() }
    }

    suspend fun stopSystemTurnSource(sourceId: String) {
        (systemTurnDispatcher as com.promenar.infinity.data.trigger.DefaultSystemTurnDispatcher).stopSource(sourceId)
    }

    private suspend fun loadGenerationSession(id: String): com.promenar.infinity.data.model.Session? = withContext(Dispatchers.IO) {
        val session = sessionRepository.getById(id) ?: return@withContext null
        if (session.ragOptions != null) return@withContext session
        val config = com.promenar.infinity.domain.usecase.RagConfigPersistence(getSharedPreferences("rag_settings", MODE_PRIVATE)).loadFullConfig()
        val policy = agentRepository.getById(session.agentId)?.memoryPolicy ?: com.promenar.infinity.data.agent.AgentMemoryPolicy()
        val options = policy.defaultsFor(com.promenar.infinity.data.model.RagOptions(
            enableMemory = config.enableMemory, enableDocs = config.enableDocs,
            enableRerank = config.enableRerank, enableKnowledgeGraph = config.enableKnowledgeGraph,
        ))
        sessionRepository.updatePartial(id, mapOf("ragOptions" to options))
        session.copy(ragOptions = options)
    }

    private val headlessGenerationResumer by lazy {
        com.promenar.infinity.data.generation.HeadlessGenerationResumer(
            store = chatStore, interactions = generationInteractions,
            coordinator = generationCoordinator, messages = generationMessageManager,
            awaitReady = { startupState.first { it == BackupStartupState.Ready } },
            loadSession = ::loadGenerationSession,
            updateSession = { id, updates -> generationSessionManager.updateSession(id, updates) },
            confirmUnlimited = {
                com.promenar.infinity.data.generation.UnlimitedAutomationConsent(getSharedPreferences("infinity_settings", MODE_PRIVATE)).confirm()
            },
            track = { generationForegroundController.track(it) },
            executionGate = sessionExecutionGate,
        )
    }

    /** 无界面确认恢复通过应用级端口接续，不要求先创建 ChatViewModel。 */
    private suspend fun resumeHeadlessInteraction(
        prompt: com.promenar.infinity.data.generation.GenerationInteraction,
        allowed: Boolean,
    ) {
        headlessGenerationResumer.resume(prompt, allowed)
    }

    private val generationSessionManager by lazy {
        com.promenar.infinity.ui.chat.manager.SessionManager(chatStore, sessionRepository)
    }
    private val generationMessageManager by lazy {
        com.promenar.infinity.ui.chat.manager.MessageManager(
            chatStore,
            messageRepository,
            sessionRepository,
            generationScope,
            memoryLifecycle = conversationMemoryLifecycle,
            isSessionGenerating = { sessionId -> generationCoordinator.isSessionBusy(sessionId) },
        )
    }
    val conversationMemoryLifecycle: com.promenar.infinity.data.rag.ConversationMemoryLifecycle by lazy {
        com.promenar.infinity.data.rag.RoomConversationMemoryLifecycle(
            databaseProvider = { database },
            turnWriter = { sessionId, userContent, assistantContent, userMessageId, assistantMessageId ->
                memoryManager.addTurnToMemory(sessionId, userContent, assistantContent, userMessageId, assistantMessageId)
            },
            sessionGraph = sessionGraphScheduler,
            sessionState = sessionStateScheduler,
        )
    }
    private val generationContextBuilder by lazy {
        com.promenar.infinity.ui.chat.manager.ContextBuilder(
            pluginCapabilities = { com.promenar.infinity.data.plugins.PluginCapabilityProvider.snapshot(this@InfinityApplication) },
            ragProvider = com.promenar.infinity.data.rag.MemoryManagerRagAdapter { memoryManager },
            kgProvider = kgProvider,
            taskRepository = taskRepository,
            stateBoardRepository = stateBoardRepository,
            productionRepository = productionRepository,
            productionTasks = { withContext(Dispatchers.IO) { com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore(database).all().map { it.task } } },
            longTermMemoryRepository = longTermMemoryRepository,
            longTermMemoryAccess = longTermMemoryAccess,
            onEmbeddingNotConfigured = embeddingSetupHint::onEmbeddingNotConfigured,
        )
    }
    val embeddingSetupHint by lazy {
        com.promenar.infinity.data.rag.EmbeddingSetupHint(getSharedPreferences("infinity_settings", MODE_PRIVATE))
    }
    private val generationToolExecutor by lazy {
        com.promenar.infinity.ui.chat.manager.ToolExecutor(
            chatStore,
            generationMessageManager,
            skillRegistry,
            mainChatToolResolver,
            taskRepository,
            toolExecutionLedger,
            sessionExecutionGate,
            grantVerifier = this::verifyTargetGrant,
            liveOutput = toolLiveOutputStore,
            unavailableLedgerMessage = { getString(com.promenar.infinity.R.string.startup_isolation_tool_ledger_diagnostics_only) },
            afterTools = { sessionId ->
                try { reconcileBranchWorkspace(sessionId) } finally { runCatching { gitStatusCache.invalidateAll() } }
            },
        )
    }
    private val generationPostProcessor by lazy {
        val settings = getSharedPreferences("infinity_settings", MODE_PRIVATE)
        // 快速模型与会话模型都是稳定模型 ID，必须按其所属提供商精确路由，不能发给默认提供商。
        val titleRouter = com.promenar.infinity.data.generation.RoutedToolResultSummarizer(
            com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
        ) { modelId -> generationLocalProviders.create(modelId) }
        com.promenar.infinity.ui.chat.manager.PostProcessor(
            chatStore,
            generationSessionManager,
            generationMessageManager,
            embeddingClient,
            vectorStore,
            textSplitter,
            titleScope = generationScope,
        ).apply {
            setTitleGenerator { params ->
                val quickModelId = settings.getString("preset_summary_model", "")
                com.promenar.infinity.ui.chat.manager.PostProcessor.generateTitleWithFallback(
                    params = params,
                    quickModelId = quickModelId,
                ) { request -> titleRouter.summarizePrompt(request)?.content }
            }
        }
    }
    private val generationRunnerFactory: com.promenar.infinity.data.generation.DefaultChatGenerationRunnerFactory by lazy {
        val settings = getSharedPreferences("infinity_settings", MODE_PRIVATE)
        val provider = llmProvider
        com.promenar.infinity.data.generation.DefaultChatGenerationRunnerFactory(
            settings = settings,
            applicationScope = generationScope,
            store = chatStore,
            agentRepository = agentRepository,
            configResolver = configResolver,
            routeGate = com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
            contextBuilder = generationContextBuilder,
            messageManager = generationMessageManager,
            localProviderFactory = { modelId -> generationLocalProviders.create(modelId) },
            prepareLocalContext = { name -> localInferenceEngine.ensureMainContextSize(name) },
            provider = provider,
            toolLedger = toolExecutionLedger,
            toolExecutor = generationToolExecutor,
            postProcessor = generationPostProcessor,
            memoryManager = null,
            currentMemoryManager = { memoryManager },
            summaryManager = com.promenar.infinity.data.generation.RoutedToolResultSummarizer(
                com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
            ) { modelId -> generationLocalProviders.create(modelId) }.historySummaryManager(provider),
            sessionManager = generationSessionManager,
            skillRegistry = skillRegistry,
            toolResolver = mainChatToolResolver,
            presentationStore = generationPresentationStore,
            skillCatalog = skillCatalog,
            toolAllowlistStore = toolAllowlistStore,
            timedGrants = timedApprovalGrants,
            workspaceRepository = workspaceRepository,
            outputStore = toolOutputStore,
            externalFolders = externalFolderManager,
            interactionStore = generationInteractions,
            sshRuntime = sshRuntime,
            compactionPipeline = contextCompactionPipeline,
            compactionService = contextCompactionService,
            sessionWorkspace = sessionWorkspaceResolver::resolve,
            runtimeHostIdentity = com.promenar.infinity.data.generation.localRuntimeHostIdentity({ secretStore }, "android") {
                android.os.Build.MODEL.orEmpty()
            },
            mediaContextLoader = com.promenar.infinity.data.generation.ViewedMediaContextLoader(workspaceMediaViewer, ::resolveMediaViewTarget),
            sessionGraph = sessionGraphScheduler,
            sessionState = sessionStateScheduler,
            subagentUsage = subagentRunStore,
            subagentCompletions = subagentCompletions,
            tailnetGate = tailnetConnectGate,
            composerQueueStore = composerQueueStore,
            stateBoardRepository = stateBoardRepository,
            productionRepository = productionRepository,
            productionTurnEnd = { sessionId -> productionFileAudit.scan(sessionId) },
            runModeCheck = ::checkSessionRunMode,
            linuxFiles = linuxSessionFiles,
            builtinFiles = builtinSessionFiles,
            askUserLedger = askUserLedger,
            secretInputLedger = secretInputLedger,
            agentConfigService = { agentConfigService },
            attachmentWorkspaceStore = userAttachmentWorkspaceStore,
            branchService = { branchService }, branchPlans = branchPlans, sessionMailbox = sessionMailbox,
            knowledgeCatalog = knowledgeCatalog, knowledgeAccessPlanner = knowledgeAccessPlanner, knowledgeTurns = knowledgeTurns,
            chatCitationRecorder = com.promenar.infinity.data.library.ask.ChatCitationRecorder(roomKnowledgeCitationRepository),
            cleanupGate = sessionExecutionGate,
            comfyRepository = comfyMedia.repository,
        )
    }
    val generationCoordinator: com.promenar.infinity.domain.generation.GenerationCoordinator by lazy {
        com.promenar.infinity.data.generation.DefaultGenerationCoordinator(
            applicationScope = generationScope,
            runnerFactory = com.promenar.infinity.data.generation.GenerationRunnerFactory { request, taskId ->
                com.promenar.infinity.data.git.GitInvalidatingGenerationRunner(
                    generationRunnerFactory.create(request, taskId), gitStatusCache::invalidateAll,
                )
            },
            presentationStore = generationPresentationStore,
            executionGate = sessionExecutionGate,
            compactionService = contextCompactionService,
        ).also { coordinator ->
            com.promenar.infinity.data.generation.observeForegroundOnlyPolicy(
                generationScope,
                ProcessLifecycleOwner.get().lifecycle.currentStateFlow.map {
                    it.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
                },
                coordinator,
            )
        }
    }

    private var _vectorRepository: com.promenar.infinity.domain.repository.IVectorRepository? = null
    val vectorRepository: com.promenar.infinity.domain.repository.IVectorRepository
        get() = _vectorRepository ?: VectorRepository(database.vectorDao(), embeddingClient).also { _vectorRepository = it }

    val skillRepository: ISkillRepository by lazy {
        com.promenar.infinity.data.repository.SkillRepository(database.skillDao())
    }

    val kgUsageStore: com.promenar.infinity.data.rag.KgUsageStore by lazy {
        com.promenar.infinity.data.rag.PreferencesKgUsageStore(getSharedPreferences("kg_usage", MODE_PRIVATE))
    }

    val petUsageStore: com.promenar.infinity.data.rag.KgUsageStore by lazy {
        com.promenar.infinity.data.rag.PreferencesKgUsageStore(getSharedPreferences("pet_usage", MODE_PRIVATE))
    }

    private val _installedProductionMediaRuntime = MutableStateFlow<com.promenar.infinity.data.mediagen.ProductionMediaRuntime?>(null)
    /** 安装完成后才对界面发布，避免启动 Ready 与队列安装之间的竞态。 */
    val installedProductionMediaRuntime: StateFlow<com.promenar.infinity.data.mediagen.ProductionMediaRuntime?> = _installedProductionMediaRuntime.asStateFlow()
    val productionCutRuntime by lazy { com.promenar.infinity.data.cut.ProductionCutRuntime(this) }
    val productionMediaRuntime by lazy { com.promenar.infinity.data.mediagen.ProductionMediaRuntime(this) }
    val productionFileAudit: com.promenar.infinity.data.production.ProductionFileAudit get() = productionMediaRuntime.fileAudit
    val shotGenerationPlanner: com.promenar.infinity.data.production.ShotGenerationPlanner get() = productionMediaRuntime.planner
    val mediaGenerationQueue: com.promenar.infinity.domain.mediagen.MediaGenerationQueue get() = productionMediaRuntime.queue
    val mediaChannelRegistry: com.promenar.infinity.domain.mediagen.MediaChannelRegistry get() = productionMediaRuntime.registry

    val mediaUsageRepository by lazy { com.promenar.infinity.data.mediagen.queue.MediaUsageRepository(database.mediaGenerationDao()) }

    @Volatile
    var mediaGenerationModule: com.promenar.infinity.data.mediagen.queue.MediaGenerationModule? = null
        private set

    /** 主控在真实通道注册表和后端创建后调用；生成请求直接入队。 */
    @Synchronized
    fun installMediaGeneration(
        registry: com.promenar.infinity.domain.mediagen.MediaChannelRegistry,
        bindings: List<com.promenar.infinity.data.mediagen.queue.MediaBackendBinding>,
        concurrency: com.promenar.infinity.data.mediagen.queue.MediaQueueConcurrency = com.promenar.infinity.data.mediagen.queue.MediaQueueConcurrency(),
        requestAvailable: suspend (com.promenar.infinity.domain.mediagen.MediaGenerationRequest) -> Boolean = { true },
    ): com.promenar.infinity.data.mediagen.queue.MediaGenerationModule {
        check(startupState.value == BackupStartupState.Ready) { "MEDIA_GENERATION_REQUIRES_READY_STARTUP" }
        check(mediaGenerationModule == null) { "MEDIA_GENERATION_ALREADY_INSTALLED" }
        return com.promenar.infinity.data.mediagen.queue.MediaGenerationModule(this, database, registry, bindings, concurrency, requestAvailable)
            .also { mediaGenerationModule = it; it.start() }
    }

    val providerManager: ProviderManager get() = ProviderManager.getInstance()
    val onboardingStateStore: OnboardingStateStore by lazy { OnboardingStateStore(this, linuxOffered = offersOnboardingLinux()) }

    val tokenStatsRepository: ITokenStatsRepository by lazy {
        com.promenar.infinity.data.subagent.SubagentTokenStatsRepository(TokenStatsRepository(
            database.messageDao(), kgUsageStore,
            com.promenar.infinity.data.repository.RolledBackSummaryUsageStore(getSharedPreferences("infinity_settings", MODE_PRIVATE)),
            petUsageStore,
        ), subagentRunStore, title = { sessionId -> sessionRepository.getById(sessionId)?.title })
    }

    private val workspaceIdentityBaselines by lazy {
        com.promenar.infinity.data.repository.WorkspaceIdentityBaselineStore(
            File(noBackupFilesDir, "workspace-identity-baselines"),
        )
    }

    val remotePreviewCache: RemotePreviewCache by lazy { RemotePreviewCache(cacheDir) }

    internal val fileManagerBackends by lazy { com.promenar.infinity.data.files.FileManagerBackends(this) }
    val unifiedResourceRegistry by lazy {
        com.promenar.infinity.data.files.UnifiedResourceRegistry(database, sessionWorkspaceResolver.projectsRoot, externalFolderManager)
    }
    suspend fun pendingResourceFileOperations(): List<com.promenar.infinity.domain.files.PendingResourceFileOperation> =
        com.promenar.infinity.data.files.ResourceFileOperations(database).pending()

    private val resourceDownloadWriter by lazy {
        com.promenar.infinity.data.files.ResourceDownloadWriter(
            fileManagerBackends::resolve, com.promenar.infinity.data.files.FileMutationGuard(sessionExecutionGate, ::isSessionBusyForUserFileOps),
            indexExisting = { handle, path ->
                if (handle.locationId == "kb" && handle.roomRoot != null) {
                    workspaceRepository.getByMaterializedPath(handle.roomRoot, path)?.let { row ->
                        pendingDocumentIndexCoordinator.publish(
                            com.promenar.infinity.data.rag.FileIndexEvent.Changed(handle.roomRoot, row.uuid, row.hash, row.updatedAt.coerceAtLeast(1)),
                        )
                    }
                }
            },
        )
    }

    suspend fun enqueueResourceDownload(
        request: com.promenar.infinity.domain.storage.RemoteTransferRequest,
        targetDirectory: com.promenar.infinity.domain.files.FileRef,
        name: String = request.remoteFullPath.substringAfterLast('/'),
    ): com.promenar.infinity.domain.storage.RemoteTransferTask {
        val target = resourceDownloadWriter.target(targetDirectory, name)
        return remoteTransferManager.enqueueDownload(request.copy(localPath = null, resourceTarget = target))
    }

    val remoteTransferManager: RemoteTransferManager by lazy {
        RemoteTransferManager(
            journal = RemoteTransferJournal(noBackupFilesDir),
            resolveEndpoint = { task ->
                val scope = task.sessionId ?: ExternalMountPaths.LIBRARY_SCOPE
                if (task.direction != RemoteTransferDirection.PREVIEW_CACHE && task.sessionId != null) {
                    com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = task.sessionId)
                }
                val binding = try {
                    requireRemoteMount(task.mountId, scope)
                } catch (failure: com.promenar.infinity.domain.storage.ExternalFolderException) {
                    when (failure.code) {
                        "SSH_HOST_MISSING" -> throw SshFailure("HOST_AUTHORIZATION_CHANGED")
                        "LIBRARY_SOURCE_MISSING", "LIBRARY_SOURCE_CHANGED" -> throw SshFailure("CONFLICT")
                        else -> throw failure
                    }
                }
                if (binding.spec.hostAlias != task.hostAlias) throw SshFailure("HOST_AUTHORIZATION_CHANGED")
                RemoteTransferEndpoint(
                    bindRemoteMount("remote-transfer:${task.id}", binding.spec.hostAlias, binding.identity),
                    binding.identity.digest, binding.spec.rootPath, binding.mount.readOnly,
                    hostId = binding.identity.hostId, mountSource = binding.sourceIdentity, mountAlias = binding.mount.alias,
                )
            },
            previewCache = remotePreviewCache,
            registerActivity = { key, active ->
                sshRuntime.registerExternalPersistentSource("remote-transfer:$key", active) {
                    remoteTransferManager.pauseFromService(key)
                }
            },
            validateWorkspace = { task, approved, localPath, checkRevision ->
                val sessionId = task.sessionId ?: throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                val session = sessionRepository.getById(sessionId) ?: throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                val writing = task.direction == RemoteTransferDirection.DOWNLOAD
                com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
                val current = if (session.runMode == com.promenar.infinity.domain.model.SessionRunMode.LINUX)
                    linuxSessionFiles.remoteMountLocalFile(sessionId, approved.path, writing)
                else builtinSessionFiles.remoteMountLocalFile(sessionId, approved.path, writing)
                if (current.identity != approved.identity || current.file.path != localPath ||
                    current.privateRootUuid != approved.privateRootUuid
                ) throw SshFailure("LOCAL_AUTHORIZATION_CHANGED")
                if (checkRevision && current.revision != approved.revision) {
                    throw SshFailure(if (writing) "TARGET_CONFLICT" else "SOURCE_CHANGED")
                }
            },
            refreshWorkspaceIndex = { task, rootId ->
                (workspaceRepository as WorkspaceRepository).reconcileSessionWorkspace(rootId, task.sessionId)
            },
            secureLocalFiles = true,
            publishResource = resourceDownloadWriter::publish,
        )
    }

    private suspend fun requireRemoteMount(mountId: String, scopeKey: String): ResolvedRemoteMount {
        val (mount, spec) = externalFolderManager.requireSftpTransferMount(mountId, scopeKey)
        val host = sshHostStore.find(spec.hostAlias) ?: throw SshFailure("HOST_AUTHORIZATION_CHANGED")
        return ResolvedRemoteMount(mount, spec, host.executionIdentity())
    }

    private suspend fun bindRemoteMount(owner: String, alias: String, identity: SshExecutionIdentity): SftpMountTransport {
        val host = sshHostStore.find(alias) ?: throw SshFailure("HOST_AUTHORIZATION_CHANGED")
        if (host.executionIdentity() != identity) throw SshFailure("HOST_AUTHORIZATION_CHANGED")
        return sshRuntime.withHostSnapshot(host) { sshRuntime.bindSftpMountTransport(owner, alias) }
    }

    private fun remoteMountBackend(mount: ExternalMount, spec: SftpRemoteMountSpec, connect: suspend () -> SftpMountTransport) =
        SftpExternalFolderBackend(mount, spec, File(cacheDir, "remote-mount-staging"), connect)

    /** 校验当前范围内的远程普通文件，返回服务端计算的摘要。 */
    suspend fun computeRemoteFileSha256(mountId: String, scopeKey: String, relativePath: String): RemoteSha256Receipt {
        val binding = requireRemoteMount(mountId, scopeKey)
        return remoteMountBackend(binding.mount, binding.spec) {
            bindRemoteMount("ui", binding.spec.hostAlias, binding.identity)
        }.computeFileSha256(if (relativePath.startsWith('/')) relativePath else "/$relativePath")
    }

    /** 读取现有物理地址，未初始化时返回将由私有仓库使用的目录。 */
    internal suspend fun sessionPrivateDirectoryForDisplay(sessionId: String): File? =
        withContext(Dispatchers.IO) {
            val session = database.sessionDao().getById(sessionId) ?: return@withContext null
            val path = session.workspacePath?.takeIf(String::isNotBlank)
                ?: session.workspaceRootUuid?.let { database.fileEntryDao().getActiveByUuid(it, it)?.physicalRootPath }
            val directory = path?.let(::File)
                ?: sessionWorkspaceParent.toFile().resolve(com.promenar.infinity.infra.util.Sha256Utils.hash(sessionId))
            directory.absoluteFile.parentFile?.canonicalFile?.resolve(directory.name)
        }

    internal fun userSkillsResourceRoot(): File = filesDir.canonicalFile.resolve(skillCatalog.userRoot.name)

    /** 供资源管理器和后续执行地址消费者读取会话挂载快照。 */
    val sessionMountManifestProvider by lazy {
        com.promenar.infinity.data.workspace.SessionMountManifestProvider(
            session = database.sessionDao()::getById,
            resolveWorkspace = sessionWorkspaceResolver::resolve,
            privateDirectory = ::sessionPrivateDirectoryForDisplay,
            skillsDirectory = ::userSkillsResourceRoot,
            visibleMounts = externalFolderManager::visible,
            readyLinuxRootfs = {
                val home = com.promenar.infinity.data.workspace.LinuxHomeWorkspaceSource(linux.runtime)
                runCatching { home.root().parentFile }.getOrNull()
            },
            branchBinding = ::commandLaunchBinding,
            boundWorkspace = sessionWorkspaceResolver::resolveWorkspace,
        )
    }

    /** 统一资源管理器的位置、文件操作与固定文件夹。 */
    val fileManagerServices: com.promenar.infinity.domain.files.FileManagerServices by lazy {
        com.promenar.infinity.data.files.DefaultFileManagerServices.create(
            this, ::isSessionBusyForUserFileOps, remotePreviewCache,
            remoteHostIdentity = { mount ->
                SftpRemoteMountSpec.decode(mount.sourceId)?.hostAlias?.let { sshHostStore.find(it)?.executionIdentity()?.digest }
            },
        )
    }

    val workspaceRepository: com.promenar.infinity.domain.repository.IWorkspaceRepository by lazy {
        WorkspaceRepository(
            database.fileEntryDao(),
            database.workspaceSeqDao(),
            sessionWorkspaceParent.toFile(),
            fileOps = privateWorkspaceFileOps,
            identityBaselines = workspaceIdentityBaselines,
            afterMoveCommitted = { com.promenar.infinity.data.rag.KgCollectionRepository(database).reconcileDocuments() },
            deleteCommitter = com.promenar.infinity.data.repository.WorkspaceDeletionTransaction(database)::delete,
            beforeDeleteCommitted = { workspaceRootUuid, ids ->
                awaitVectorizationQueue().acquireDeleteBarrier(workspaceRootUuid, ids)
            },
            afterDeleteCommitted = { workspaceRootUuid, ids ->
                pendingDocumentIndexCoordinator.clearCommitted(workspaceRootUuid, ids)
            },
            afterDeletePathCommitted = { workspaceRootUuid, path ->
                if (linuxSessionFilesDelegate.isInitialized()) linuxSessionFiles.forgetPrivateVersions(workspaceRootUuid, path)
            },
            executionGate = sessionExecutionGate,
            mutationJournal = workspaceFileMutationJournal,
            // 延迟到发布时解析，避免与索引协调器的初始化互相依赖。
            indexEventSink = com.promenar.infinity.data.rag.FileIndexEventSink { event ->
                pendingDocumentIndexCoordinator.publish(event)
            },
        )
    }

    /** 会话脚本唤醒在应用作用域监听、补扫和限流派发。 */
    private val linuxWakeInbox by lazy {
        com.promenar.infinity.data.linux.LinuxWakeInbox(
            filesDir, generationScope,
            com.promenar.infinity.data.linux.LinuxWakeDispatch(generationScope, { systemTurnDispatcher }),
            com.promenar.infinity.data.linux.LinuxWakeFileObserver(),
            sessionExists = { database.sessionDao().getById(it) != null },
        )
    }
    private val linuxWakeLifecycle by lazy {
        com.promenar.infinity.data.linux.LinuxWakeLifecycle(linux.runtime, backgroundJobs, linuxWakeInbox, generationScope)
    }

    /** 内置 Linux 环境（proot + Alpine）；界面与执行层通过它取得 domain/linux 接口的实现。 */
    val linux by lazy {
        com.promenar.infinity.data.linux.LinuxModule(
            this,
            CoroutineScope(SupervisorJob() + Dispatchers.IO),
            com.promenar.infinity.data.linux.LinuxHostServices(
                keepAlive = commandKeepAlive,
                sessionHome = ::sessionCommandHome,
                reconcileSession = ::requestSessionHomeReconcile,
                beginSessionMutation = ::beginSessionMutation,
                wakeInbox = { linuxWakeInbox.prepare(it) },
                gitRemote = com.promenar.infinity.data.git.remote.GitRemoteSessions { gitRemoteBroker.open() },
                hostBridge = { hostToolBridge },
                terminalSpec = { sessionId, root, home ->
                    val selected = sessionWorkspaceResolver.resolve(sessionId)
                    val directory = (selected as? com.promenar.infinity.data.workspace.SessionWorkspace.Directory)?.takeIf {
                        it.kind == com.promenar.infinity.data.local.db.entity.WorkspaceEntity.KIND_LINUX_HOME
                    }?.let { com.promenar.infinity.data.workspace.LinuxWorkspaceLocation.workingDirectory(it.workspace) }
                    com.promenar.infinity.data.exec.linuxExecSpec("", root,
                        com.promenar.infinity.data.workspace.SessionWorkspaceResolver.kindOf(selected),
                        externalFolderManager.visible(sessionId), skillCatalog.userRoot, home,
                        commandLaunchBinding(sessionId), directory).copy(argv = emptyList())
                },
                sessionWorkspaceRoot = { sessionId ->
                    when (val workspace = sessionWorkspaceResolver.resolve(sessionId)) {
                        is com.promenar.infinity.data.workspace.SessionWorkspace.Directory -> workspace.root
                        is com.promenar.infinity.data.workspace.SessionWorkspace.Unavailable -> null
                        com.promenar.infinity.data.workspace.SessionWorkspace.Private -> sessionCommandHome(sessionId)
                    }
                },
            ),
        )
    }

    private val runtimeDataMonitor by lazy {
        com.promenar.infinity.data.exec.RuntimeDataMonitor(File(applicationInfo.dataDir))
    }
    internal val backgroundCommandRunner by lazy {
        com.promenar.infinity.data.exec.BuiltinCommandRunner(
            groupLauncher = listOf("/system/bin/setsid"), shell = "/system/bin/sh",
            signaller = com.promenar.infinity.data.exec.AndroidProcessGroupSignaller,
            scratchDirectory = { File(cacheDir, "exec-run") },
            clockNanos = android.os.SystemClock::elapsedRealtimeNanos,
            // 系统开机计数不依赖受设备策略限制的 /proc/sys 文件。
            bootIdentity = { android.provider.Settings.Global.getInt(contentResolver, android.provider.Settings.Global.BOOT_COUNT).toString() },
            requireBackgroundIdentity = true,
            runtimeDataMonitor = runtimeDataMonitor,
        )
    }
    private val packagedHostTools by lazy {
        if (BuildConfig.DISTRIBUTION != "sideload") return@lazy null
        applicationInfo.nativeLibraryDir?.takeIf(String::isNotBlank)?.let {
            com.promenar.infinity.data.exec.PackagedHostTools(File(it))
        }
    }
    internal val hostGit by lazy {
        packagedHostTools?.let { tools ->
            com.promenar.infinity.data.exec.GitHostBroker(tools, com.promenar.infinity.data.exec.GitHostConfig(cacheDir, tools))
        }
    }
    private val hostToolBridgeOwner = lazy {
        val tools = packagedHostTools?.takeIf { it.isBridgeShimAvailable } ?: return@lazy null
        val git = checkNotNull(hostGit)
        com.promenar.infinity.data.exec.HostToolBridgeServer(cacheDir, tools, git, launch = { request ->
            backgroundCommandRunner.startHostTool(request, com.promenar.infinity.data.exec.AndroidProcessGroupSignaller::isAlive)
        }, tailnetConnect = com.promenar.infinity.data.exec.HostTailnetConnect(
            tailnetManager,
            peers = { tailnetManager.state.value.peers },
            refreshPeers = { tailnetManager.refresh().peers },
        ))
    }
    internal val hostToolBridge by hostToolBridgeOwner

    override fun onTerminate() {
        try {
            if (hostToolBridgeOwner.isInitialized()) hostToolBridge?.close()
        } finally {
            try {
                realtimeSyncStartJob?.cancel()
                if (realtimeSyncOwner.isInitialized()) realtimeSyncCoordinator.close()
            } finally {
                super.onTerminate()
            }
        }
    }
    private suspend fun commandLaunchBinding(sessionId: String): com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace? {
        val row = database.sessionDao().getById(sessionId)
        return row?.worktreeDirectory?.let { com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace(branchUnderlyingWorkspace(row), it) }
    }

    private val commandKeepAlive by lazy {
        com.promenar.infinity.background.exec.AndroidExecKeepAlive(this, execRunRegistry,
            com.promenar.infinity.distribution.DistributionCapabilities.backgroundKeepAliveAvailable)
    }
    private val runModeMessages by lazy { com.promenar.infinity.data.exec.RunModeMessages { key -> getString(when (key) {
                com.promenar.infinity.data.exec.RunModeMessage.LINUX_UNAVAILABLE -> R.string.run_mode_linux_unavailable
                com.promenar.infinity.data.exec.RunModeMessage.MODE_REQUIRED -> R.string.run_mode_required
                com.promenar.infinity.data.exec.RunModeMessage.MODE_CHANGED -> R.string.run_mode_changed
                com.promenar.infinity.data.exec.RunModeMessage.BUILTIN_TOOL_BLOCKED -> R.string.run_mode_builtin_tool_blocked
                com.promenar.infinity.data.exec.RunModeMessage.INSTALL_PACKAGE -> R.string.run_mode_install_package
                com.promenar.infinity.data.exec.RunModeMessage.SEARCH_PACKAGE -> R.string.run_mode_search_package
                com.promenar.infinity.data.exec.RunModeMessage.USER_MISSING_COMMAND_PACKAGE -> R.string.run_mode_user_missing_command_package
                com.promenar.infinity.data.exec.RunModeMessage.USER_MISSING_COMMAND_SEARCH -> R.string.run_mode_user_missing_command_search
            }) } }

    val backgroundJobController: com.promenar.infinity.domain.jobs.BackgroundJobController get() = backgroundJobs
    val backgroundJobs: com.promenar.infinity.data.jobs.BackgroundJobManager by lazy {
        val notifications = com.promenar.infinity.background.jobs.BackgroundJobNotifications(this) { sessionOpenIntentFactory }
        com.promenar.infinity.data.jobs.BackgroundJobManager(
            scope = generationScope,
            store = com.promenar.infinity.data.jobs.BackgroundJobStore(File(noBackupFilesDir, "background-jobs")),
            runRoot = File(noBackupFilesDir, "background-jobs/runs"),
            runner = backgroundCommandRunner,
            prepareWorkspace = { record ->
                when (val target = sessionWorkspaceResolver.resolve(record.sessionId)) {
                    is com.promenar.infinity.data.workspace.SessionWorkspace.Unavailable -> throw IllegalStateException("会话工作区不可用")
                    is com.promenar.infinity.data.workspace.SessionWorkspace.Directory -> com.promenar.infinity.data.jobs.BackgroundJobLocation(target.root, target.root, false,
                        target.kind == com.promenar.infinity.data.local.db.entity.WorkspaceEntity.KIND_SHARED)
                    com.promenar.infinity.data.workspace.SessionWorkspace.Private -> {
                        if (record.runner == "LINUX") {
                            val root = sessionCommandHome(record.sessionId)
                            com.promenar.infinity.data.jobs.BackgroundJobLocation(root, root, false, false, workspaceKindOverride = "private")
                        } else if (record.runner == "TERMUX") {
                            // Termux 不能访问应用私有根，不复制整个工作区。
                            com.promenar.infinity.data.jobs.BackgroundJobLocation(File(record.runDirectory), File(record.runDirectory), false, false)
                        } else {
                            val staging = File(record.runDirectory, "workspace")
                            val root = (workspaceRepository as WorkspaceRepository).prepareBackgroundWorkspace(record.workspaceRootUuid, record.sessionId, record.id, staging)
                            com.promenar.infinity.data.jobs.BackgroundJobLocation(staging, root, true, false)
                        }
                    }
                }
            },
            prepareCommand = { kind, source, stdin, location, minutes -> builtinExecService.prepareBackgroundCommand(kind, source, stdin, location, minutes, location.sessionId) },
            reconcile = { record, finished, interrupted ->
                if (record.isolatedWorkspace || File(record.runDirectory, "baseline.json").isFile) {
                    workspaceIndexReconciliation.markDirty(record.sessionId)
                    try {
                        (workspaceRepository as WorkspaceRepository).reconcileBackgroundWorkspace(
                            record.workspaceRootUuid, record.sessionId, record.id, File(record.runDirectory, "workspace"), finished, interrupted,
                            reconcileIndex = false)
                    } finally { workspaceIndexReconciliation.mutationFinished(record.sessionId) }
                } else null
            },
            requestReconcile = { record ->
                if (record.runner == "LINUX" || record.isolatedWorkspace || File(record.runDirectory, "baseline.json").isFile) {
                    requestSessionHomeReconcile(record.sessionId)
                }
            },
            reconcileWarning = { record -> workspaceIndexReconciliation.failures.value[record.sessionId] },
            termux = com.promenar.infinity.data.termux.TermuxBackgroundJobs(termuxRuntime::executeRequest),
            keepAlive = commandKeepAlive, liveOutput = toolLiveOutputStore,
            completion = com.promenar.infinity.data.jobs.BackgroundJobCompletion({ systemTurnDispatcher }, notifications::notify),
            withdrawPendingWake = { (systemTurnDispatcher as com.promenar.infinity.data.trigger.DefaultSystemTurnDispatcher).withdrawPendingSource(it) },
            keepAliveMode = if (com.promenar.infinity.distribution.DistributionCapabilities.backgroundKeepAliveAvailable) "service" else "foreground_only",
            executionGate = sessionExecutionGate,
            sessionExists = { database.sessionDao().getById(it) != null },
            linuxRuntime = linux.runtime,
            sessionMode = sessionRunModes::modeFor,
            messages = runModeMessages,
            vault = sessionSecretVault, redactor = secretOutputRedactor,
        )
    }

    /** 基准只使用包内样本和新建目录，不绑定数据库会话、用户挂载、密钥或远端认证。 */
    internal val executionBench by lazy {
        val store = com.promenar.infinity.ui.developer.DeveloperModeStore.get(this)
        com.promenar.infinity.startup.diagnostics.ExecutionBench(
            CoroutineScope(SupervisorJob() + Dispatchers.IO),
            allowed = {
                BuildConfig.DISTRIBUTION == "sideload" && store.isEnabled() && store.adbBridgeEnabled.value &&
                    startupState.value == BackupStartupState.Ready
            },
            now = android.os.SystemClock::elapsedRealtime,
        ) { mode, suite ->
            com.promenar.infinity.startup.diagnostics.runExecutionSamples(this, mode, suite) { workspace, home, environment ->
                com.promenar.infinity.data.exec.BuiltinExecService(
                    workspace = com.promenar.infinity.startup.diagnostics.NoSessionWorkspace,
                    runner = backgroundCommandRunner,
                    environment = environment,
                    sessionWorkspace = { workspace },
                    sessionMode = { mode },
                    sessionHome = { home },
                    runtimeDataMonitor = runtimeDataMonitor,
                    linuxRuntime = if (mode == com.promenar.infinity.domain.model.SessionRunMode.LINUX) linux.runtime else null,
                    hostBridge = hostToolBridge,
                    hostGit = hostGit,
                )
            }
        }.also { store.onAdbRevoked = it::revoke }
    }

    val builtinExecService: com.promenar.infinity.data.exec.BuiltinExecService by lazy {
        com.promenar.infinity.data.exec.BuiltinExecService(
            workspace = workspaceRepository as com.promenar.infinity.data.repository.WorkspaceCommandHost,
            runner = backgroundCommandRunner,
            environment = com.promenar.infinity.data.exec.BuiltinExecEnvironment.create(this, pipEnabled = BuildConfig.DISTRIBUTION == "sideload", skillsDirectory = skillCatalog.userRoot),
            unavailablePythonAbi = { android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown" },
            keepAlive = commandKeepAlive,
            sessionWorkspace = sessionWorkspaceResolver::resolve,
            gitRemote = gitRemoteBroker,
            runtimeDataMonitor = runtimeDataMonitor,
            linuxRuntime = linux.runtime,
            linuxProvenance = linux.provenance,
            visibleMounts = externalFolderManager::visible,
            sessionTitle = { database.sessionDao().getById(it)?.title },
            sessionMode = { id -> id?.let { sessionRunModes.modeFor(it) } },
            sessionHome = ::sessionCommandHome,
            requestSessionHomeReconcile = ::requestSessionHomeReconcile,
            beginSessionMutation = ::beginSessionMutation,
            wakeInbox = { linuxWakeInbox.prepare(it) },
            messages = runModeMessages,
            vault = sessionSecretVault, redactor = secretOutputRedactor,
            linuxLaunchBinding = ::commandLaunchBinding,
            hostBridge = hostToolBridge,
            hostGit = hostGit,
            invalidateGit = { gitStatusCache.invalidate(it) },
        )
    }

    /** 会话工作区解析：自选目录（项目文件夹位于 `filesDir/projects`，共享存储仅侧载渠道）优先，否则为私有工作区。 */
    val sessionWorkspaceResolver: com.promenar.infinity.data.workspace.SessionWorkspaceResolver by lazy {
        com.promenar.infinity.data.workspace.SessionWorkspaceResolver(
            sessionDao = database.sessionDao(),
            workspaceDao = database.workspaceDao(),
            projectsRoot = File(filesDir, "projects"),
            sharedAccess = com.promenar.infinity.data.workspace.AndroidSharedWorkspaceAccess(this),
            linuxHome = com.promenar.infinity.data.workspace.LinuxHomeWorkspaceSource(linux.runtime),
            branchWorktreeResolver = com.promenar.infinity.data.branch.BranchWorktreeWorkspaceResolver(linux.runtime, ::branchMountedDirectory),
            resolveSharedPrivateRoot = { uuid -> database.fileEntryDao().getAnyStateByUuidForLifecycle(uuid, uuid)?.physicalRootPath?.let(::File) },
            localWorkspaceBindings = localWorkspaceBindings,
            materializeMissingProjects = true,
            // 系统管理的 filesDir 可能通过 /data/user/0 链接访问。
            canonicalizeProjectParent = true,
        )
    }

    /** 自选工作区的目录浏览与登记：项目文件夹与 [sessionWorkspaceResolver] 共用同一项目根。 */
    val workspaceDirectoryBrowser: com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser by lazy {
        com.promenar.infinity.data.workspace.WorkspaceDirectoryBrowser(
            projectsRoot = sessionWorkspaceResolver.projectsRoot,
            shared = com.promenar.infinity.data.workspace.AndroidSharedStorageVolumes(this),
            workspaceDao = database.workspaceDao(),
            linuxHome = com.promenar.infinity.data.workspace.LinuxHomeWorkspaceSource(linux.runtime),
        )
    }

    /** 知识库与资料页工作区管理：只读浏览、单文件入库、重命名及按存储类型安全清理。 */
    val workspaceLibrary: com.promenar.infinity.data.workspace.WorkspaceLibrary by lazy {
        com.promenar.infinity.data.workspace.WorkspaceLibrary(
            workspaceDao = database.workspaceDao(),
            resolveWorkspace = sessionWorkspaceResolver::resolveWorkspace,
            backendFor = sessionWorkspaceResolver::backend,
            knowledge = workspaceRepository,
            indexEvents = pendingDocumentIndexCoordinator,
            projectsRoot = sessionWorkspaceResolver.projectsRoot,
            onRemoved = { id -> fileManagerServices.pins.unpinLocation("workspace:$id") },
        )
    }

    /** Git 变更面板的只读数据：打包 Python 直接运行 `infinity_git --infinity-inspect`，不经过 shell_exec 与执行审批。 */
    val gitChangesService: com.promenar.infinity.data.git.GitChangesService by lazy {
        val locator = com.promenar.infinity.data.git.SessionGitWorkspaceLocator(
            resolveWorkspace = sessionWorkspaceResolver::resolve,
            privateRoot = { sessionId -> workspaceRepository.ensureSessionRoot(sessionId).physicalRootPath },
            linuxPathMappings = { sessionId ->
                if (sessionRunModes.modeFor(sessionId) != com.promenar.infinity.domain.model.SessionRunMode.LINUX) null else {
                    val session = checkNotNull(database.sessionDao().getById(sessionId))
                    mapOf("/" to linux.runtime.paths.rootfs.canonicalPath, "/workspace" to branchUnderlyingWorkspace(session).canonicalPath) +
                        externalFolderManager.visible(sessionId).filter { it.commandAccessible }.associate { "/mnt/${it.alias}" to File(it.sourceId).canonicalPath }
                }
            },
        )
        com.promenar.infinity.data.git.GitChangesService(
            locate = locator::locate,
            inspector = com.promenar.infinity.data.git.GitInspector(
                // 只读检查不需要 pip 与用户站点目录，保持 PYTHONNOUSERSITE，确保加载打包的 dulwich。
                runtime = com.promenar.infinity.data.git.BuiltinGitPythonRuntime(
                    com.promenar.infinity.data.exec.BuiltinExecEnvironment.create(this, pipEnabled = false, skillsDirectory = skillCatalog.userRoot),
                ),
                runner = com.promenar.infinity.data.git.BuiltinGitInspectCommandRunner(
                    com.promenar.infinity.data.exec.BuiltinCommandRunner(
                        groupLauncher = listOf("/system/bin/setsid"),
                        shell = "/system/bin/sh",
                        signaller = com.promenar.infinity.data.exec.AndroidProcessGroupSignaller,
                        scratchDirectory = { File(cacheDir, "git-inspect-run") },
                        clockNanos = android.os.SystemClock::elapsedRealtimeNanos,
                    ),
                ),
                outputDirectory = { File(cacheDir, "git-inspect") },
            ),
        )
    }

    val gitStatusCache: com.promenar.infinity.data.git.DefaultGitStatusCache by lazy {
        com.promenar.infinity.data.git.DefaultGitStatusCache(gitChangesService::resolveWorkspace, gitChangesService::statusTarget)
    }

    override val execRunRegistry: com.promenar.infinity.data.exec.ExecRunRegistry by lazy {
        com.promenar.infinity.data.exec.ExecRunRegistry()
    }

    internal val globalKnowledgeWorkspaceProvisioner: RagWorkspaceProvisioner by lazy {
        RagWorkspaceProvisioner(
            filesDir = filesDir,
            database = database,
            workspaceRepository = workspaceRepository,
        )
    }

    val externalFolderManager: ExternalFolderManager by lazy {
        ExternalFolderManager(
            this, database.externalMountDao(), workspaceRepository, pendingDocumentIndexCoordinator,
            sftpBackendFactory = { mount, spec ->
                remoteMountBackend(mount, spec) {
                    val owner = if (ExternalMountPaths.isLibraryScope(mount.sessionId)) "ui" else "agent:${mount.sessionId}"
                    sshRuntime.bindSftpMountTransport(owner, spec.hostAlias)
                }
            },
            sftpHostExists = { alias -> sshHostStore.find(alias) != null },
            sftpProbe = { alias, path -> sshRuntime.sftpMountProbe("ui", alias, path) },
            sftpBrowse = { alias, path ->
                sshRuntime.sftpMountList("ui", alias, path).filter { it.isDirectory && !it.isSymlink }
                    .map { SftpRemoteDirEntry(it.name, it.fullPath, true) }
            },
            workspaces = sessionWorkspaceResolver,
            userSkillsDirectory = skillCatalog.userRoot,
            // 每次知识库挂载访问都会核验根，只查根列，不加载会话实体。
            knowledgeBaseRoots = { withContext(Dispatchers.IO) { database.query(androidx.sqlite.db.SimpleSQLiteQuery(
                "SELECT DISTINCT workspace_root_uuid FROM sessions WHERE agent_id = ? AND workspace_root_uuid IS NOT NULL AND workspace_root_uuid != ''",
                arrayOf(com.promenar.infinity.data.rag.RetrievalScopeResolver.KNOWLEDGE_BASE_AGENT_ID),
            )).use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) } } } },
            knowledgeBaseOwnerRoot = { sessionId -> database.sessionDao().getById(sessionId)
                ?.takeIf { it.agentId == "__system__" }?.workspaceRootUuid },
            knowledgeBaseAllowed = { sessionId, _ ->
                val session = chatStore.getSession(sessionId) ?: database.sessionDao().getById(sessionId)?.toDomain()
                val config = session?.agentId?.let { database.agentDao().getById(it)?.retrievalConfig }
                session != null && session.options.toolsEnabled && session.ragOptions?.enableDocs != false &&
                    session.ragOptions?.effectiveDocumentScope != com.promenar.infinity.data.model.DocumentScope.WORKSPACE &&
                    config?.knowledgeFileAccess != com.promenar.infinity.data.agent.KnowledgeFileAccess.OFF &&
                    config?.memoryPolicy?.allowedCollectionIds == null && session.ragOptions?.selectedCollectionIds == null
            },
            fileOperations = fileOperationRepository,
            recordingAudioFile = { id ->
                if (com.promenar.infinity.recording.hasRecordingSessions(this, listOf(id))) {
                    com.promenar.infinity.recording.RecordingStore(this).audio(id).takeIf { it.isFile }
                } else null
            },
            onRecordingDocumentSaved = { id, content, hash -> recordings.syncFromLibraryDocument(id, content, hash) },
            onRecordingDocumentsDeleted = { ids ->
                if (com.promenar.infinity.recording.hasRecordingSessions(this, ids)) {
                    recordings.deleteForDocuments(ids)
                }
            },
        )
    }

    private val directoryWorkspaceBusyChecks = com.promenar.infinity.data.workspace.DirectoryWorkspaceBusyChecks()

    fun registerDirectoryWorkspaceBusyCheck(check: (String) -> Boolean): AutoCloseable =
        directoryWorkspaceBusyChecks.register(check)

    /** 会话正在生成、等待审批或有其它占用时，资源管理器的用户文件操作一律拒绝。 */
    private suspend fun isSessionBusyForUserFileOps(sessionId: String): Boolean {
        val phase = generationCoordinator.observe(sessionId).value?.phase
        val running = phase != null && phase !in setOf(
            com.promenar.infinity.domain.generation.GenerationPhase.COMPLETED,
            com.promenar.infinity.domain.generation.GenerationPhase.FAILED,
            com.promenar.infinity.domain.generation.GenerationPhase.CANCELLED,
            com.promenar.infinity.domain.generation.GenerationPhase.PERSISTENCE_FAILED,
        )
        return running || directoryWorkspaceBusyChecks.isBusy(sessionId) ||
            chatStore.getSession(sessionId)?.approvalRequest != null ||
            database.sessionDao().getById(sessionId)?.approvalRequest != null
    }

    val directoryWorkspaceFiles: com.promenar.infinity.domain.workspace.DirectoryWorkspaceFiles by lazy {
        com.promenar.infinity.data.workspace.DefaultDirectoryWorkspaceFiles(externalFolderManager, sessionExecutionGate, ::isSessionBusyForUserFileOps)
    }

    val privateWorkspaceFiles: com.promenar.infinity.domain.workspace.PrivateWorkspaceFiles by lazy {
        com.promenar.infinity.data.workspace.DefaultPrivateWorkspaceFiles(
            workspaceRepository,
            pendingDocumentIndexCoordinator,
            sessionExecutionGate,
            ::isSessionBusyForUserFileOps,
        )
    }

    val pendingDocumentIndexCoordinator: PendingDocumentIndexCoordinator by lazy {
        PendingDocumentIndexCoordinator(
            downstream = FileIndexEventSink { event -> awaitVectorizationQueue().publish(event) },
            resolveCurrentTarget = { target ->
                val entry = database.fileEntryDao().getActiveByUuid(
                    target.workspaceRootUuid,
                    target.fileUuid,
                )
                entry?.let {
                    target.copy(
                        contentHash = entry.hash,
                        targetEpoch = entry.updatedAt,
                    )
                }
            },
        )
    }

    val fileOperationRepository: com.promenar.infinity.domain.repository.IFileOperationRepository by lazy {
        FileOperationRepository(
            database.fileEntryDao(),
            database.fileVersionDao(),
            fileOps = privateWorkspaceFileOps,
            identityBaselines = workspaceIdentityBaselines,
            indexEventSink = pendingDocumentIndexCoordinator,
            executionGate = sessionExecutionGate,
        )
    }

    val longTermMemoryRepository: com.promenar.infinity.data.memory.LongTermMemoryRepository by lazy {
        com.promenar.infinity.data.memory.RoomLongTermMemoryRepository(database)
    }
    internal val roomKnowledgeCitationRepository by lazy {
        com.promenar.infinity.data.library.ask.RoomKnowledgeCitationRepository(database)
    }
    val knowledgeCitationRepository: com.promenar.infinity.domain.library.KnowledgeCitationRepository by lazy {
        roomKnowledgeCitationRepository
    }
    val libraryAskService: com.promenar.infinity.domain.library.LibraryAskService by lazy {
        val backend = com.promenar.infinity.data.library.ask.RoomLibraryAskBackend(
            database = database,
            manager = ProviderManager.getInstance(),
            preferences = getSharedPreferences("infinity_settings", MODE_PRIVATE),
            embedding = { libraryAskEmbeddingClient },
            embeddingSlotChanges = if (localInferenceRuntimeGate.isAvailable) {
                localInferenceEngine.embeddingSlot.map { Unit }
            } else kotlinx.coroutines.flow.flowOf(Unit),
            memoryManager = { memoryManager },
            memories = longTermMemoryRepository,
            citations = roomKnowledgeCitationRepository,
            libraryLocation = { getString(R.string.library_ask_location_library) },
            workspaceLocation = { getString(R.string.library_ask_location_workspace, it) },
            memoryLocation = { getString(R.string.library_ask_location_memory) },
            entityLocation = { getString(R.string.library_ask_location_entity, it) },
            answerStream = { modelId, prompt ->
                kotlinx.coroutines.flow.flow {
                    val route = providerRequestRouter.requireModelRoute(modelId, ::modelRouteError)
                    val protocol = createRoutedModelProtocol(route, defaultSessionId = "library-ask")
                    emitAll(com.promenar.infinity.data.library.ask.streamLibraryAskAnswer(protocol, route.remoteModelId, prompt))
                }
            },
        )
        com.promenar.infinity.data.library.ask.DefaultLibraryAskService(backend)
    }
    val longTermMemoryAccess: com.promenar.infinity.data.memory.LongTermMemoryAccess by lazy {
        com.promenar.infinity.data.memory.RoomLongTermMemoryAccess(
            database, getSharedPreferences("infinity_settings", MODE_PRIVATE), chatStore::getSession,
        )
    }
    val stateBoardRepository by lazy { com.promenar.infinity.data.repository.StateBoardRepository(database) }
    val productionReviewScope: CoroutineScope get() = generationScope
    val productionReviewDispatcher by lazy {
        com.promenar.infinity.data.production.ProductionReviewDispatcher(
            repository = com.promenar.infinity.data.production.RoomProductionReviewDeliveryStore(database, productionRepository),
            tasks = { withContext(Dispatchers.IO) { com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore(database).all().map { it.task } } },
            strings = com.promenar.infinity.data.production.AndroidReviewMessageStrings(this),
            queue = composerQueueStore,
            sessionExists = { withContext(Dispatchers.IO) { database.sessionDao().getById(it) != null } },
            applicationScope = generationScope,
            auditFiles = { productionFileAudit.scan(it) },
        )
    }

    val productionWorkspaceFiles by lazy {
        com.promenar.infinity.data.production.DefaultProductionWorkspaceFiles(
            workspaceRepository, fileOperationRepository, externalFolderManager, workspaceMediaResolver,
            sessionRunModes::modeFor, sessionWorkspaceResolver::resolve,
        )
    }

    val productionPrevisStore by lazy {
        com.promenar.infinity.data.production.ProductionPrevisStore(productionWorkspaceFiles)
    }

    val productionRepository by lazy {
        com.promenar.infinity.data.repository.ProductionRepository(database, productionWorkspaceFiles)
    }

    val comfyMedia by lazy {
        com.promenar.infinity.data.mediagen.comfy.ComfyModule(
            preferences = getSharedPreferences("infinity_settings", MODE_PRIVATE),
            secrets = secretStore,
            client = gitHttpsOutboundClient,
            resolver = workspaceMediaResolver,
            store = workspaceMediaStore,
            appFilesDir = filesDir,
            appCacheDir = cacheDir,
            packagedPython = com.promenar.infinity.data.exec.PackagedPython.from(this),
            linuxBridge = com.promenar.infinity.data.mediagen.comfy.DefaultComfyLinuxSubmitterBridge(
                linuxRuntime = linux.runtime,
                sessionRunModeProvider = sessionRunModes::modeFor,
            ),
            stageWorkspaceDirectory = ::stageComfyWorkspaceDirectory,
        )
    }

    val taskRepository: com.promenar.infinity.domain.repository.ITaskRepository by lazy {
        TaskRepository(database.taskNodeDao(), database)
    }

    val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            engine {
                // tailnet 目标经内置 Tailscale 本机代理，私网/本机保持直连，公网在内置代理运行时自动复用内置代理。
                preconfigured = gitHttpsOutboundClient
            }
        }
    }

    private val linuxSessionFilesDelegate = lazy {
        com.promenar.infinity.ui.chat.manager.skills.LinuxSessionExternalWorkspaceAccess(
            externalFolderManager, workspaceRepository, fileOperationRepository, sessionWorkspaceResolver::resolve,
            com.promenar.infinity.data.workspace.LinuxSessionRootfsBackend(linux.files), pendingDocumentIndexCoordinator, sessions = sessionRepository,
            branchNamespace = { sessionId ->
                val row = database.sessionDao().getById(sessionId)
                row?.worktreeDirectory?.let { cwd ->
                    val baseRoot = branchUnderlyingWorkspace(row)
                    com.promenar.infinity.data.branch.BranchLinuxFileNamespace(
                        com.promenar.infinity.data.branch.BranchLinuxCommandWorkspace(baseRoot, cwd),
                        com.promenar.infinity.data.storage.RealPathExternalFolderBackend(baseRoot))
                }
            },
        )
    }
    val linuxSessionFiles by linuxSessionFilesDelegate

    val builtinSessionFiles by lazy {
        com.promenar.infinity.ui.chat.manager.skills.BuiltinRealPathWorkspaceAccess(
            externalFolderManager,
            workspaceRepository,
            fileOperationRepository,
            sessionWorkspaceResolver::resolve,
            userSkillsDir = skillCatalog.userRoot,
            appDataDir = filesDir.parentFile ?: File(applicationInfo.dataDir),
            indexEvents = pendingDocumentIndexCoordinator,
            sessions = sessionRepository,
        )
    }

    internal fun forgetLinuxRootfsVersions(path: String) {
        if (linuxSessionFilesDelegate.isInitialized()) linuxSessionFiles.forgetRootfsVersions(path)
    }

    val linuxRunModeRecovery by lazy {
        com.promenar.infinity.data.linux.LinuxRunModeRecovery(linux.runtime, linuxHomeLocation = { sessionId ->
            database.sessionDao().getById(sessionId)?.workspaceId?.let { id -> database.workspaceDao().getById(id) }
                ?.takeIf { it.kind == com.promenar.infinity.data.local.db.entity.WorkspaceEntity.KIND_LINUX_HOME }?.location
        })
    }

    fun exportLinuxSessionHome(sessionId: String, treeUri: android.net.Uri? = null): kotlinx.coroutines.flow.Flow<com.promenar.infinity.data.linux.LinuxRecoveryEvent> =
        kotlinx.coroutines.flow.flow {
            val target = withContext(Dispatchers.IO) {
                com.promenar.infinity.startup.StartupWriteBarrier.requireWritable(sessionId = sessionId)
                if (treeUri != null) com.promenar.infinity.data.linux.LinuxRunModeSafExportTarget(contentResolver, treeUri)
                else {
                    val root = workspaceRepository.ensureSessionRoot(sessionId)
                    com.promenar.infinity.data.linux.LinuxRunModeDirectoryExportTarget(File(root.physicalRootPath),
                        reconcile = { awaitSessionHomeReconciliation(sessionId) }, sessionId = sessionId, rootId = root.uuid)
                }
            }
            linuxRunModeRecovery.export(sessionId, target).collect { emit(it) }
        }

    val presetSkillRegistry: DefaultSkillRegistry by lazy {
        com.promenar.infinity.domain.tool.LinuxExecRouting.runtime = linux.runtime
        DefaultSkillRegistry().apply {
            fun mounted(skill: com.promenar.infinity.ui.chat.manager.registry.SkillDefinition) =
                com.promenar.infinity.ui.chat.manager.skills.LinuxSessionFileSkill(
                    com.promenar.infinity.ui.chat.manager.skills.MountedWorkspaceSkill(skill, externalFolderManager, workspaceRepository, fileOperationRepository, pendingDocumentIndexCoordinator),
                    sessionRunModes::modeFor, linuxSessionFiles, workspaceRepository, fileOperationRepository, pendingDocumentIndexCoordinator,
                    builtinFiles = builtinSessionFiles,
                )
            startupDiagnosticTools(startupIssueManager).forEach(::register)
            com.promenar.infinity.ui.chat.manager.skills.longTermMemoryTools(longTermMemoryRepository, longTermMemoryAccess).forEach(::register)
            register(com.promenar.infinity.ui.chat.manager.skills.KnowledgeSearchSkill(
                sessionRepository::getById, { agentRepository.getById(it)?.retrievalConfig }, knowledgeCatalog,
                com.promenar.infinity.data.rag.MemoryManagerRagAdapter { memoryManager }, kgProvider, knowledgeTurns))
            register(com.promenar.infinity.ui.chat.manager.skills.RequestKnowledgeAccessSkill(
                knowledgeAccessPlanner, sessionRepository::getById, { agentRepository.getById(it)?.retrievalConfig }, knowledgeTurns))
            register(com.promenar.infinity.ui.chat.manager.skills.CopyKnowledgeToLinuxSkill(
                sessionRepository::getById, { current ->
                    knowledgeAccessAllowedForTools(current, agentRepository.getById(current.agentId)?.retrievalConfig)
                }, externalFolderManager,
                workspaceRepository, linux.files, { linux.runtime.state.value is com.promenar.infinity.domain.linux.LinuxRuntimeState.Ready }, ::awaitSessionHomeReconciliation))
            register(CalculatorSkill())
            register(com.promenar.infinity.ui.chat.manager.skills.PetSkill(petPreferenceStore) { id ->
                com.promenar.infinity.ui.chat.manager.skills.installedDefaultPetName(filesDir, id)
            })
            register(com.promenar.infinity.data.skills.InstallApprovedSkillTool(skillCatalog))
            register(com.promenar.infinity.ui.chat.manager.AskUserTool())
            register(com.promenar.infinity.ui.chat.manager.skills.RequestSecretSkill())
            register(com.promenar.infinity.ui.chat.manager.skills.ShowSecretSkill(sessionSecretVault))
            register(com.promenar.infinity.data.branch.SessionBranchTool())
            register(com.promenar.infinity.data.agentconfig.AgentsReadTool { agentConfigService })
            register(com.promenar.infinity.data.agentconfig.AgentsWriteTool { agentConfigService })
            register(com.promenar.infinity.data.branch.SessionListTool { branchService })
            register(com.promenar.infinity.ui.chat.manager.skills.TermuxExecSkill(termuxRuntime::executeRequest, backgroundJobs) {
                com.promenar.infinity.data.termux.TermuxPreferences.isEnabled(getSharedPreferences("infinity_settings", MODE_PRIVATE))
            })
            com.promenar.infinity.ui.chat.manager.skills.sshTools(sshRuntime, backgroundJobs,
                com.promenar.infinity.ui.chat.manager.skills.SftpTransferAccess(
                    workspaceFiles = com.promenar.infinity.data.workspace.SftpWorkspaceFiles(
                        sessionRepository, workspaceRepository, externalFolderManager,
                        sessionWorkspaceResolver::resolve, skillCatalog.userRoot,
                        sessionWorkspaceResolver::resolveWorkspace, sessionWorkspaceResolver::backend,
                        indexEvents = pendingDocumentIndexCoordinator,
                    ),
                    linux = linux.files,
                    linuxAvailable = { BuildConfig.DISTRIBUTION == "sideload" && com.promenar.infinity.domain.tool.LinuxExecRouting.available },
                ),
            ).forEach(::register)
            remoteMountTools(
                resolver = remoteMountTargetResolver(externalFolderManager, sshHostStore, builtinSessionFiles, linuxSessionFiles),
                transfers = { remoteTransferManager },
                backend = { sessionId, binding ->
                    remoteMountBackend(binding.mount, binding.spec) {
                        bindRemoteMount("agent:$sessionId", binding.spec.hostAlias, binding.identity)
                    }
                },
            ).forEach(::register)
            com.promenar.infinity.ui.chat.manager.skills.sshHostManagementTools(
                store = sshHostStore,
                runtime = object : com.promenar.infinity.ui.chat.manager.skills.SshHostManagementRuntime {
                    override suspend fun probe(alias: String) = sshRuntime.probe(alias)
                    override suspend fun run(owner: String, alias: String, command: String): Int? =
                        sshRuntime.exec(owner, alias, command, timeoutSeconds = 30, maxOutputChars = 4_000).let { if (it.timedOut) null else it.exitCode }
                    override suspend fun stopForward(alias: String) = sshRuntime.stopForward(alias)
                    override fun generateKey(): Pair<ByteArray, String> =
                        com.promenar.infinity.data.ssh.SshKeyGenerator.generate().use { it.privateKey.copyOf() to it.publicKey }
                },
                prompts = sshUserPrompts,
            ) {
                com.promenar.infinity.data.ssh.SshAgentPreferences.isHostManagementEnabled(getSharedPreferences("infinity_settings", MODE_PRIVATE))
            }.forEach(::register)
            register(WebSearchSkill(this@InfinityApplication, httpClient, secretStore))
            register(WebFetchSkill(gitRemoteHttpClient, networkPolicy = agentNetworkPolicy, tailnetRouting = tailnetManager))
            com.promenar.infinity.ui.chat.manager.skills.browserTools(agentBrowser, agentNetworkPolicy,
                com.promenar.infinity.ui.browser.WorkspaceBrowserScreenshotPublisher(workspaceMediaStore, workspaceMediaViewer) { sessionId ->
                    chatStore.getSession(sessionId)?.let { resolveMediaViewTarget(it) }
                        ?: com.promenar.infinity.data.generation.MediaViewTarget()
                }).forEach(::register)
            register(com.promenar.infinity.ui.chat.manager.skills.ViewMediaSkill(workspaceMediaViewer) { sessionId ->
                chatStore.getSession(sessionId)?.let { resolveMediaViewTarget(it) }
                    ?: com.promenar.infinity.data.generation.MediaViewTarget()
            })
            val productionPanelNudge = com.promenar.infinity.ui.chat.manager.skills.ProductionPanelNudgeTracker(
                hasProduction = { sessionId -> productionRepository.get(sessionId) != null },
                isDefineEnabled = {
                    com.promenar.infinity.data.generation.BuiltinToolPreferences.isEnabled(
                        getSharedPreferences("infinity_settings", MODE_PRIVATE),
                        "production_define",
                    )
                },
            )
            theaterTools(theaterAgentService).forEach(::register)
            register(ImageGenerationSkill(this@InfinityApplication, ProviderManager.getInstance(), workspaceMediaStore, workspaceMediaDownloader,
                providerRequestRouter = providerRequestRouter, mediaResolver = workspaceMediaResolver, jobs = backgroundJobs,
                productionPanelNudge = productionPanelNudge))
            val cloudAudioModelSource = com.promenar.infinity.data.mediagen.cloud.ProviderCloudMediaModelSource(ProviderManager.getInstance())
            val cloudAudioInputSource = com.promenar.infinity.data.mediagen.cloud.WorkspaceCloudMediaInputSource(workspaceMediaResolver)
            register(com.promenar.infinity.ui.chat.manager.skills.SpeechGenerationSkill(
                providerManager = ProviderManager.getInstance(),
                cloudModels = cloudAudioModelSource,
                backend = { productionMediaRuntime.geminiAudioBackend },
                mediaStore = workspaceMediaStore,
                jobs = backgroundJobs,
            ))
            register(com.promenar.infinity.ui.chat.manager.skills.MusicGenerationSkill(
                providerManager = ProviderManager.getInstance(),
                cloudModels = cloudAudioModelSource,
                inputSource = cloudAudioInputSource,
                backend = { productionMediaRuntime.geminiAudioBackend },
                mediaStore = workspaceMediaStore,
                jobs = backgroundJobs,
            ))
            register(com.promenar.infinity.ui.chat.manager.skills.VideoGenerationSkill(
                registry = { installedProductionMediaRuntime.first { it != null }!!.registry },
                queue = { mediaGenerationQueue },
                mediaResolver = workspaceMediaResolver,
                jobs = backgroundJobs,
                scope = generationScope,
                models = { providerManager.providerModels.value },
                cloudModels = cloudAudioModelSource,
                comfyTemplate = { comfyMedia.repository.templateByChannel(it).template },
                normalizePath = { sessionId, path -> productionWorkspaceFiles.normalizeRelativePath(sessionId, path) },
            ))
            register(com.promenar.infinity.ui.chat.manager.skills.MediaFetchSkill(workspaceMediaStore, workspaceMediaDownloader,
                mounts = externalFolderManager, sessionWorkspace = sessionWorkspaceResolver::resolve, jobs = backgroundJobs))
            register(mounted(FileReadSkill(fileOperationRepository, workspaceRepository)))
            register(mounted(FileWriteSkill(fileOperationRepository, workspaceRepository)))
            register(mounted(FileDiffSkill(fileOperationRepository, workspaceRepository)))
            register(mounted(FilePatchSkill(fileOperationRepository, workspaceRepository)))
            register(mounted(FileListSkill(workspaceRepository)))
            register(mounted(FileSearchSkill(workspaceRepository, fileOperationRepository)))
            register(mounted(CreateFileSkill(workspaceRepository, fileOperationRepository)))
            register(mounted(CreateDirectorySkill(workspaceRepository)))
            register(mounted(MoveFileSkill(workspaceRepository, pendingDocumentIndexCoordinator)))
            register(mounted(DeleteFileSkill(workspaceRepository)))
            register(ExecJsSkill(scriptToolRunner))
            register(com.promenar.infinity.ui.chat.manager.skills.RunScriptSkill(scriptToolRunner))
            register(com.promenar.infinity.ui.chat.manager.skills.PythonSandboxSkill(scriptToolRunner))
            register(com.promenar.infinity.ui.chat.manager.skills.ShellExecSkill(builtinExecService, backgroundJobs))
            if (packagedHostTools?.isGitAvailable == true) register(com.promenar.infinity.ui.chat.manager.skills.GitExecSkill(builtinExecService, backgroundJobs))
            register(com.promenar.infinity.ui.chat.manager.skills.PythonExecSkill(builtinExecService, backgroundJobs))
            com.promenar.infinity.ui.chat.manager.skills.backgroundJobTools(backgroundJobs).forEach(::register)
            register(com.promenar.infinity.ui.chat.manager.skills.StateDefineSkill(stateBoardRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.StateUpdateSkill(stateBoardRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.StateGetSkill(stateBoardRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.StateRemoveSkill(stateBoardRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionDefineSkill(productionRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionAttachSkill(productionRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionGetSkill(
                productionRepository,
                tasks = { withContext(Dispatchers.IO) { com.promenar.infinity.data.mediagen.queue.RoomMediaTaskStore(database).all().map { it.task } } },
                auditFiles = { productionFileAudit.scan(it) },
            ))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionUpdateSkill(productionRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionRemoveSkill(productionRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionCutSkill({ productionRepository.get(it) }, { productionCutRuntime.controller }))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionPrevisSkill({ productionRepository.get(it) }, productionRepository::setEpisodePrevis, productionPrevisStore))
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionPlanSkill { shotGenerationPlanner })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionGenerateSkill { shotGenerationPlanner })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionOperationsSkill { productionMediaRuntime.processing })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionDeriveSkill { productionMediaRuntime.processing })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionScoreSkill { productionMediaRuntime.processing })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionExtendSkill { productionMediaRuntime.chains })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionRunSkill { productionMediaRuntime.runs })
            register(com.promenar.infinity.ui.chat.manager.skills.ProductionGenerationTasksSkill({ productionMediaRuntime.store }, { mediaGenerationQueue }))
            com.promenar.infinity.ui.chat.manager.skills.comfyTools(
                repository = comfyMedia.repository,
                chainStore = comfyMedia.chainStore,
                executionEngine = comfyMedia.executionEngine,
                submitterRunner = comfyMedia.submitterRunner,
                jobs = backgroundJobs,
                readWorkspaceFile = ::readComfyWorkspaceFile,
                importSkillSubmitter = ::importComfySkillSubmitter,
                productionPanelNudge = productionPanelNudge,
                productionRunBridge = com.promenar.infinity.ui.chat.manager.skills.ComfyProductionRunBridge(
                    workStore = productionMediaRuntime.workStore,
                    runService = productionMediaRuntime.runs,
                    queue = { mediaGenerationModule?.queue },
                ),
            ).forEach(::register)
            register(InitializePlanSkill(taskRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.CanvasCreateSkill(canvasStore))
            register(com.promenar.infinity.ui.chat.manager.skills.CanvasUpdateSkill(canvasStore))
            register(com.promenar.infinity.ui.chat.manager.skills.CanvasReadSkill(canvasStore))
            register(com.promenar.infinity.ui.chat.manager.skills.CanvasListSkill(canvasStore))
            register(com.promenar.infinity.ui.chat.manager.skills.ArtifactPublishSkill(sessionArtifacts))
            register(com.promenar.infinity.ui.chat.manager.skills.ArtifactListSkill(sessionArtifacts))
            register(UpdatePlanSkill(taskRepository))
            register(GetPlanSkill(taskRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.ReadToolOutputSkill(toolOutputStore))
            register(DropPlanSkill(taskRepository))
            register(com.promenar.infinity.ui.chat.manager.skills.TailnetStatusSkill(tailnetManager))
            register(com.promenar.infinity.ui.chat.manager.skills.AgentTaskSkill(
                policyFor = { agentRepository.getById(it.agentId)?.subagentModelPolicy ?: com.promenar.infinity.data.agent.AgentSubagentModelPolicy() },
                modelSupportsToolCalling = { modelId -> com.promenar.infinity.data.subagent.SubagentModelSelection.supportsToolCalling(
                    modelId, currentProviderModelsWithLocal(),
                ) },
            ) { subagentLauncher })
            register(com.promenar.infinity.ui.chat.manager.skills.AgentWaitSkill { subagentLauncher })
            val subagentAddress = com.promenar.infinity.ui.chat.manager.skills.SubagentAddressHandler({ subagentLauncher }) { context, run, text ->
                sessionMailbox.recordSubagentSend(context.sessionId, run.id, run.description, text)
            }
            listOf("session_read", "session_search", "session_send", "session_stop").forEach { operation ->
                register(com.promenar.infinity.ui.chat.manager.skills.SessionSubagentSkill(operation, listOf(subagentAddress, com.promenar.infinity.data.branch.BranchSessionAddressHandler { branchService })))
            }
        }
    }

    val userSkillRegistry: UserSkillRegistry by lazy {
        UserSkillRegistry(skillRepository as SkillRepository)
    }

    val mcpSkillRegistry: McpSkillRegistry by lazy {
        McpSkillRegistry(skillRepository as SkillRepository, httpClient, generationScope, connectionSettings = mcpConnectionSettings, mediaStore = workspaceMediaStore)
    }

    /** Agent Skills 指令包存储（ADR-022）。 */
    val agentSkillStore: com.promenar.infinity.data.skills.AgentSkillStore by lazy {
        com.promenar.infinity.data.skills.AgentSkillStore(
            File(filesDir, "agent_skills"),
            getSharedPreferences("infinity_settings", MODE_PRIVATE),
        )
    }

    /** 内置指令与用户级、工作区项目级技能的统一目录入口。 */
    val skillCatalog: com.promenar.infinity.data.skills.SkillCatalog by lazy {
        com.promenar.infinity.data.skills.BuiltinSkillCatalog(com.promenar.infinity.data.skills.FileSkillCatalog(
            File(filesDir, "agent_skills"),
            getSharedPreferences("infinity_settings", MODE_PRIVATE),
            File(noBackupFilesDir, "skill_state"),
        ), includePetAuthoring = true) { path -> assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }
    }

    val skillStore: com.promenar.infinity.data.skills.store.SkillStoreRepository by lazy {
        com.promenar.infinity.data.skills.store.SkillStoreRepository(
            httpClient, skillCatalog, getSharedPreferences("infinity_settings", MODE_PRIVATE),
            File(cacheDir, "skill_store"),
            if (com.promenar.infinity.distribution.DistributionCapabilities.channel == "play") com.promenar.infinity.data.skills.store.SkillChannel.PLAY else com.promenar.infinity.data.skills.store.SkillChannel.SIDELOAD,
            BuildConfig.VERSION_CODE,
        )
    }

    val skillRegistry: SkillRegistry by lazy { createSkillRegistry() }

    /** 会话工具表绑定自己的工作区，后台生成不依赖界面当前选中的会话。 */
    private fun createSkillRegistry(sessionId: String? = null): SkillRegistry =
        StartupGuardedSkillRegistry(ModularSkillRegistry(
            listOf(
                presetSkillRegistry,
                com.promenar.infinity.ui.chat.manager.skills.scheduleSkillRegistry(scheduledTaskController),
                com.promenar.infinity.ui.chat.manager.skills.AgentSkillToolRegistry(skillCatalog, sessionWorkspaceResolver::resolve, sessionId),
                userSkillRegistry,
                mcpSkillRegistry,
            )
        ))

    val knowledgeTurns = com.promenar.infinity.data.knowledge.KnowledgeTurnState()
    val knowledgeCatalog by lazy { com.promenar.infinity.data.knowledge.RoomKnowledgeCatalog(database, externalFolderManager) }
    val knowledgeAccessPlanner by lazy { com.promenar.infinity.data.knowledge.KnowledgeAccessPlanner(
        sessionRepository::getById, { agentRepository.getById(it)?.retrievalConfig }, externalFolderManager, knowledgeCatalog,
    ) }

    suspend fun knowledgeAccessApprovalTarget(session: com.promenar.infinity.data.model.Session, name: String, arguments: String): String? {
        if (name != "request_knowledge_access") return null
        val args = (com.promenar.infinity.domain.tool.ToolArgumentsValidator().validate(arguments) as? com.promenar.infinity.domain.tool.ToolArgumentsValidation.Valid)?.arguments ?: return null
        val (base, accessMode) = com.promenar.infinity.data.knowledge.parseKnowledgeAccessArguments(args) ?: return null
        return com.promenar.infinity.data.model.json.encodeToString(knowledgeAccessPlanner.preview(session.id, base, accessMode))
    }

    private fun knowledgeAccessAllowedForTools(
        session: com.promenar.infinity.data.model.Session,
        config: com.promenar.infinity.data.agent.AgentRetrievalConfig?,
    ): Boolean = com.promenar.infinity.data.rag.effectiveKnowledgeFileAccess(config, session.options.toolsEnabled) ==
        com.promenar.infinity.data.agent.KnowledgeFileAccess.ON_REQUEST

    val sessionToolResolver: com.promenar.infinity.data.generation.SessionToolResolver by lazy { createSessionToolResolver(false) }
    private val mainChatToolResolver: com.promenar.infinity.data.generation.SessionToolResolver by lazy { createSessionToolResolver(true) }

    private fun createSessionToolResolver(stableKnowledgeAvailability: Boolean): com.promenar.infinity.data.generation.SessionToolResolver =
        object : com.promenar.infinity.data.generation.SessionToolResolver {
            override fun resolve(session: com.promenar.infinity.data.model.Session): List<com.promenar.infinity.data.remote.protocol.ProtocolTool> =
                error("应用会话工具需要使用挂起解析入口")

            override suspend fun resolveAsync(session: com.promenar.infinity.data.model.Session): List<com.promenar.infinity.data.remote.protocol.ProtocolTool> {
                val candidates = createSkillRegistry(session.id).getAllToolsAsync()
                val config = if (session.options.toolsEnabled &&
                    !com.promenar.infinity.startup.StartupWriteBarrier.isSubsystemIsolated(com.promenar.infinity.startup.StartupSubsystem.TOOL_LEDGER)
                ) agentRepository.getById(session.agentId)?.retrievalConfig else null
                return com.promenar.infinity.data.generation.DefaultSessionToolResolver(
                    getSharedPreferences("infinity_settings", MODE_PRIVATE),
                    skillRegistry = null,
                    longTermMemoryAllowedAsync = longTermMemoryAccess::isEnabled,
                    knowledgeSearchAllowedAsync = { current ->
                        if (stableKnowledgeAvailability) com.promenar.infinity.data.generation.knowledgeSearchAvailableForPrompt(current, config) else
                            com.promenar.infinity.data.rag.effectiveRetrievalMode(config, current.options.toolsEnabled) != com.promenar.infinity.data.agent.AgentRetrievalMode.AUTO &&
                                knowledgeCatalog.hasIndexedMaterialAsync(current, com.promenar.infinity.data.rag.resolveEffectiveRagOptions(current.ragOptions,
                                    memoryPolicy = config?.memoryPolicy ?: com.promenar.infinity.data.agent.AgentMemoryPolicy()))
                    },
                    knowledgeAccessAllowed = { current -> knowledgeAccessAllowedForTools(current, config) },
                    subagentModelPolicy = { config?.subagentModels ?: com.promenar.infinity.data.agent.AgentSubagentModelPolicy() },
                    modelName = { modelId -> currentProviderModelsWithLocal().firstOrNull { it.id == modelId }?.name },
                ) { current ->
                    com.promenar.infinity.data.generation.MediaViewTarget.capabilities(
                        currentProviderModelsWithLocal().firstOrNull { it.id == current.modelId },
                    )
                }.resolveAsync(session, candidates)
            }

            override suspend fun resolveForExecution(session: com.promenar.infinity.data.model.Session): List<com.promenar.infinity.data.remote.protocol.ProtocolTool> {
                val current = session.copy(runMode = sessionRunModes.modeFor(session.id))
                val target = resolveMediaViewTarget(current)
                return if (target.modelId.isBlank()) resolveAsync(current).filterNot { it.runtimeToolId == "view_media" }
                else resolveAsync(current.copy(modelId = target.modelId))
            }
        }

    private val workspaceMediaViewer by lazy {
        com.promenar.infinity.data.generation.WorkspaceMediaViewer(
            workspaceMediaResolver,
            com.promenar.infinity.data.generation.AndroidMediaViewPreprocessor(this, workspaceMediaResolver),
        )
    }

    private suspend fun resolveMediaViewTarget(
        session: com.promenar.infinity.data.model.Session,
        routedModelId: String? = null,
    ): com.promenar.infinity.data.generation.MediaViewTarget = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val manager = ProviderManager.getInstance()
        val modelId = routedModelId ?: session.modelId?.takeIf(String::isNotBlank)
            ?: configResolver.resolve(agentRepository.getById(session.agentId)).modelId.takeIf(String::isNotBlank)
            ?: manager.getMainConfiguredModelId().orEmpty()
        when (val route = providerRequestRouter.resolve(modelId)) {
            is com.promenar.infinity.data.remote.ProviderResolution.Failure -> com.promenar.infinity.data.generation.MediaViewTarget()
            is com.promenar.infinity.data.remote.ProviderResolution.Success -> com.promenar.infinity.data.generation.MediaViewTarget(
                com.promenar.infinity.data.generation.MediaViewTarget.capabilities(currentProviderModelsWithLocal().firstOrNull { it.id == route.value.modelId }),
                route.value.config.protocolType,
                route.value.modelId,
            )
        }
    }

    private val prefs: SharedPreferences by lazy {
        getSharedPreferences("infinity_provider", MODE_PRIVATE)
    }

    private val _providerConfigurationVersion = MutableStateFlow(0L)
    val providerConfigurationVersion: StateFlow<Long> = _providerConfigurationVersion
    private var localProviderOverride: String? = null
    val llmProvider: LlmProvider get() = buildCredentialResolvingProvider()

    val storyCatalogRepository: StoryCatalogRepository by lazy {
        StoryCatalogRepository(database, File(filesDir, "avatars"), storyLoreEmbeddingService)
    }
    val storyDefaultModelStore: StoryDefaultModelStore by lazy {
        StoryDefaultModelStore(getSharedPreferences("infinity_settings", MODE_PRIVATE))
    }
    val storyExternalKnowledgeService: StoryExternalKnowledgeService by lazy { StoryExternalKnowledgeService(database) }
    val storyRoomManager: StoryRoomManager by lazy {
        StoryRoomManager(database, storyCatalogRepository,
            onRoomDeleted = { id ->
                storyRoomOrchestrator.beginRoomDeletion(id)
                storyGraphService.evictSession(id)
            },
            onRoomDeletionFinished = { id ->
                storyGraphService.evictSession(id)
                storyRoomOrchestrator.endRoomDeletion(id)
                theaterInspectorPreferenceStore.deleteRoom(id)
            },
            externalKnowledgeService = storyExternalKnowledgeService,
            studioWorkspaceDeletion = storyStudioWorkspaceDeletion,
        )
    }
    val storyAccessPolicy: StoryAccessPolicy by lazy { StoryAccessPolicy(database) }
    private val theaterAgentService by lazy {
        TheaterAgentService(
            database, storyCatalogRepository, storyRoomManager, storyAccessPolicy,
            StoryRunStore(database, storyAccessPolicy, System::currentTimeMillis),
            StoryAvatarStore(File(filesDir, "avatars")),
            TheaterWorkspaceMedia(this, workspaceMediaResolver, cacheDir),
            externalKnowledgeService = storyExternalKnowledgeService,
        )
    }
    val storyRetrievalService: StoryRetrievalService by lazy { StoryRetrievalService(database) }
    val storyGraphService: StoryGraphService by lazy { StoryGraphService(database) }
    val storyTurnContextBuilder: StoryTurnContextBuilder by lazy {
        StoryTurnContextBuilder(database, storyRetrievalService, storyGraphService, storyExternalKnowledgeService)
    }
    private val storyLlmGateway by lazy {
        RoutedStoryLlmGateway(
            com.promenar.infinity.data.generation.ChatProviderRouteGate(providerRequestRouter),
            defaultModelId = {
                val manager = ProviderManager.getInstance()
                resolveStoryDefaultChatModelId(
                    theaterDefaultModelId = storyDefaultModelStore.current().chatModelId,
                    legacyModelId = getSharedPreferences("infinity_settings", MODE_PRIVATE).getString("default_model", null),
                    summaryModelId = manager.summaryModelId.value,
                    mainConfiguredModelId = manager::getMainConfiguredModelId,
                    providerModels = manager.providerModels.value,
                ) { id -> providerRequestRouter.resolve(id) is ProviderResolution.Success }
            },
            localProviderFactory = { modelId -> generationLocalProviders.create(modelId) },
            tailnetGate = tailnetConnectGate,
            contextLength = { id -> ProviderManager.getInstance().providerModels.value
                .firstOrNull { it.id == id }?.contextLength },
        )
    }
    private val storyLoreEmbeddingService by lazy {
        StoryLoreEmbeddingService(database, generationScope, route = route@ {
            val client = embeddingClient.frozenForIndex()
            val key = client.vectorSpaceKey() ?: return@route null
            val generation = client.localModelGeneration()
            StoryLoreEmbeddingRoute(key, { texts -> client.embedDocuments(texts).embeddings }, {
                embeddingClient.vectorSpaceKey() == key && client.localModelGeneration() == generation
            })
        })
    }
    private suspend fun storyEmbedding(text: String, query: Boolean): StoryTurnEmbedding? {
        val client = embeddingClient.frozenForIndex()
        val key = client.vectorSpaceKey() ?: return null
        val generation = client.localModelGeneration()
        val vector = if (query) client.embedQuery(text).first else client.embedDocuments(listOf(text)).embeddings.single()
        check(embeddingClient.vectorSpaceKey() == key && generation == client.localModelGeneration()) {
            "剧场向量模型在请求期间发生变化"
        }
        return StoryTurnEmbedding(key, vector)
    }
    private val storyPostTurnProcessor by lazy {
        StoryPostTurnProcessor(
            database, generationScope, storyAccessPolicy, storyRetrievalService, storyGraphService,
            embed = { storyEmbedding(it, query = false) },
            gateway = storyLlmGateway,
            summaryModelId = {
                ProviderManager.getInstance().summaryModelId.value?.takeIf {
                    providerRequestRouter.resolve(it) is ProviderResolution.Success
                }
            },
            lore = storyLoreEmbeddingService,
        )
    }
    val storyRoomOrchestrator: StoryRoomOrchestrator by lazy {
        StoryRoomOrchestrator(
            database, storyLlmGateway, storyAccessPolicy, storyTurnContextBuilder,
            postTurnProcessor = storyPostTurnProcessor,
            queryEmbed = { storyEmbedding(it, query = true) },
            externalKnowledgeService = storyExternalKnowledgeService,
            applicationScope = generationScope,
            trackForeground = { generationForegroundController.trackTheater() },
            defaultHostModelId = { storyDefaultModelStore.current().hostModelId },
            roomManager = storyRoomManager,
        )
    }
    val storyRoomBackgroundStatus get() = storyPostTurnProcessor.status
    fun retryStoryBackgroundTasks(sessionId: String) = storyPostTurnProcessor.retryBackgroundTasks(sessionId)
    fun ensureStoryLoreIndexed(sessionId: String, restart: Boolean = false) =
        storyLoreEmbeddingService.ensureIndexed(sessionId, restart)
    val storyRoomSnapshotService: StoryRoomSnapshotService by lazy {
        StoryRoomSnapshotService(
            database, storyAccessPolicy, storyGraphService, storyRoomOrchestrator.liveState, storyDefaultModelStore.state,
            storyLoreEmbeddingService, storyLlmGateway, providerConfigurationVersion, storyExternalKnowledgeService,
            catalog = storyCatalogRepository,
        )
    }
    val theaterStudioBridge: com.promenar.infinity.data.story.studio.TheaterStudioBridge by lazy {
        com.promenar.infinity.data.story.studio.TheaterStudioBridge(
            db = database,
            catalog = storyCatalogRepository,
            mediaStore = workspaceMediaStore,
            mediaResolver = workspaceMediaResolver,
            productionRepository = productionRepository,
            productionWorkspaceFiles = productionWorkspaceFiles,
            chatStore = chatStore,
            messageBridge = generationMessageManager,
            coordinator = generationCoordinator,
            loadAgent = { agentId -> agentRepository.getById(agentId) },
            loadSession = ::loadGenerationSession,
            ensureSessionWorkspace = { sid ->
                val root = workspaceRepository.ensureSessionRoot(sid)
                root.uuid to root.physicalRootPath
            },
            resolveDefaultModelId = {
                val manager = ProviderManager.getInstance()
                manager.summaryModelId.value.takeIf { it.isNotBlank() } ?: manager.getMainConfiguredModelId()
            },
            stagingCacheDir = cacheDir,
            scope = generationScope,
        )
    }
    internal val theaterComposerDraftStore = com.promenar.infinity.ui.story.TheaterComposerDraftStore()
    internal val theaterDraftPersistScope: CoroutineScope get() = generationScope

    private var _unifiedLlmClient: com.promenar.infinity.data.remote.UnifiedLlmClient? = null
    val unifiedLlmClient: com.promenar.infinity.data.remote.UnifiedLlmClient?
        get() = _unifiedLlmClient ?: buildUnifiedLlmClient().also { _unifiedLlmClient = it }

    private val sessionHeaderIdentity by lazy {
        com.promenar.infinity.data.local.SessionHeaderIdentityStore(java.io.File(noBackupFilesDir, "session_headers"))
    }

    /** 聊天主路径按每次请求的稳定模型归属解析，不复用 default Provider 客户端。 */
    val providerRequestRouter: ProviderRequestRouter by lazy {
        DefaultProviderRequestRouter(
            ProviderManager.getInstance(),
            sessionIdentifier = sessionHeaderIdentity::identifier,
            sessionHeaderPreferences = com.promenar.infinity.data.local.SessionHeaderPreferences(getSharedPreferences("infinity_settings", MODE_PRIVATE)),
            localRuntimeSlot = { localInferenceRuntimeGate.createIfAvailable { localInferenceEngine }?.mainSlot?.value },
            localRuntimeEnabled = { getSharedPreferences("infinity_settings", MODE_PRIVATE).getBoolean("local_models_enabled", false) },
        )
    }

    private fun currentProviderModelsWithLocal(): List<com.promenar.infinity.data.model.ModelInfo> {
        val persisted = ProviderManager.getInstance().providerModels.value
        val visibleLocal = com.promenar.infinity.data.local.inference.LocalSessionModelBridge.currentVisibleLocalModels()
        if (visibleLocal.isEmpty()) return persisted
        val existingIds = persisted.mapTo(hashSetOf()) { it.id }
        return persisted + visibleLocal.filterNot { it.id in existingIds }
    }

    var hapticEnabled: Boolean = true
        internal set

    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                coil3.memory.MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                val cacheDir = File(context.cacheDir, "coil_image_cache").apply { mkdirs() }
                coil3.disk.DiskCache.Builder()
                    .directory(with(okio.Path.Companion) { cacheDir.toOkioPath() })
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .components {
                // 工作区媒体：字符串地址映射、带内容身份的缓存键与经解析器读取的取数器。
                add(com.promenar.infinity.ui.media.WorkspaceMediaUriMapper())
                add(com.promenar.infinity.ui.media.WorkspaceMediaKeyer())
                add(com.promenar.infinity.ui.media.WorkspaceMediaFetcher.Factory(context) { workspaceMediaResolver })
                add(VideoFrameDecoder.Factory())
                add(SvgDecoder.Factory())
            }
            .build()
    }

    override fun attachBaseContext(base: Context) {
        if (android.os.Process.isIsolated()) {
            super.attachBaseContext(base)
            return
        }
        val lang = LocaleHelper.getSavedLanguage(base)
        super.attachBaseContext(LocaleHelper.applyLanguage(base, lang))
    }

    override fun onCreate() {
        super.onCreate()
        if (android.os.Process.isIsolated()) return
        if (com.promenar.infinity.distribution.DistributionCapabilities.linuxRuntimeAvailable) {
            startupScope.launch(Dispatchers.IO) {
                com.promenar.infinity.data.linux.LinuxResourceGovernor.initialize()
            }
        }
        agentNetworkSettings
        getSharedPreferences("infinity_settings", MODE_PRIVATE).edit().remove("mcp_allow_loopback_http").apply()
        getSharedPreferences(com.promenar.infinity.data.tailnet.TailnetSettingsStore.PREFERENCES_NAME, MODE_PRIVATE)
            .edit().remove("tailnet_allowed_peers").apply()
        instance = this
        com.promenar.infinity.data.local.inference.LocalSessionModelBridge.bindRuntime(
            slotReader = { localInferenceRuntimeGate.createIfAvailable { localInferenceEngine }?.mainSlot?.value },
            enabledReader = { getSharedPreferences("infinity_settings", MODE_PRIVATE).getBoolean("local_models_enabled", false) },
            storedModelsReader = {
                if (localInferenceRuntimeGate.isAvailable) {
                    localModelStorage.listModelsSnapshot()
                } else emptyList()
            },
            overridesReader = { localModelOverrideStore.overrides.value },
        )
        com.promenar.infinity.startup.diagnostics.AppDiagnostics.initialize(filesDir)
        com.promenar.infinity.utils.InfinityLogger.init(this)
        StartupWriteBarrier.install(startupIssueManager)
        startupIssueManager.scopeDisplayName = { scope ->
            when (scope.kind) {
                StartupScopeKind.GLOBAL -> getString(R.string.startup_isolation_scope_global)
                StartupScopeKind.WORKSPACE_ROOT -> scope.displayName.takeUnless { it == "工作区" } ?: getString(R.string.startup_isolation_scope_workspace)
                StartupScopeKind.SESSION -> scope.displayName.takeUnless { it == "会话" } ?: getString(R.string.startup_isolation_scope_session)
                StartupScopeKind.SUBSYSTEM -> getString(when (scope.id) {
                    StartupSubsystem.WORKSPACE_RECOVERY.name -> R.string.startup_subsystem_workspaces
                    StartupSubsystem.TOOL_LEDGER.name -> R.string.startup_subsystem_tools
                    StartupSubsystem.VECTOR_QUEUE.name -> R.string.startup_subsystem_vectors
                    StartupSubsystem.BACKGROUND_JOBS.name -> R.string.startup_subsystem_background
                    StartupSubsystem.HEADLESS_INTERACTIONS.name -> R.string.startup_subsystem_confirmations
                    StartupSubsystem.SCHEDULED_TASKS.name -> R.string.startup_subsystem_schedules
                    StartupSubsystem.MODEL_CATALOG.name -> R.string.startup_subsystem_catalog
                    else -> R.string.startup_subsystem_memory
                })
            }
        }
        startupIssueManager.writeBlockedMessage = { issue ->
            getString(when (issue.scope.kind) {
                StartupScopeKind.WORKSPACE_ROOT -> com.promenar.infinity.R.string.startup_isolation_workspace_write_blocked
                StartupScopeKind.SESSION -> com.promenar.infinity.R.string.startup_isolation_session_write_blocked
                else -> com.promenar.infinity.R.string.startup_isolation_subsystem_disabled
            })
        }
        startupIssueManager.onResolved = { issue ->
            if (issue.severity == StartupSeverity.BLOCKING) {
                startBackupRecovery()
                startupRecoveryJob?.join()
            } else if (_startupState.value == BackupStartupState.Ready && (issue.scope.kind in setOf(StartupScopeKind.SESSION, StartupScopeKind.WORKSPACE_ROOT) ||
                    issue.scope.kind == StartupScopeKind.SUBSYSTEM && issue.scope.id == StartupSubsystem.WORKSPACE_RECOVERY.name)) {
                // 范围恢复成功后补回该范围被跳过的索引和排期，其它子系统失败单独记录。
                if (!startupIssueManager.isSubsystemIsolated(StartupSubsystem.VECTOR_QUEUE)) {
                    startupIssueManager.recover(StartupStep.VECTOR_QUEUE, StartupIssueScope.subsystem(StartupSubsystem.VECTOR_QUEUE)) {
                        withContext(Dispatchers.IO) { vectorizationQueue.resumeInterruptedTasks().getOrThrow() }
                    }
                }
                if (!startupIssueManager.isSubsystemIsolated(StartupSubsystem.SCHEDULED_TASKS)) {
                    startupIssueManager.recover(StartupStep.SCHEDULED_TASKS, StartupIssueScope.subsystem(StartupSubsystem.SCHEDULED_TASKS)) { scheduledTaskController.reconcile() }
                }
            }
        }

        // 独立 relay 进程不得打开 Room、pending payload 或注册任何业务 writer。
        if (currentProcessName().endsWith(RestoreRelayActivity.PROCESS_SUFFIX)) {
            restoreRelayEarlyExit = true
            InfinityLogger.log("[InfinityRestoreRelay] application_early_exit_before_runtime_and_writers")
            return
        }

        ModelCatalogRuntime.initialize(this)

        indexActivityVisibility.start()
        indexForegroundController.start()
        PDFBoxResourceLoader.init(applicationContext)
        startupScope.launch(Dispatchers.IO) {
            runCatching {
                toolAllowlistStore.clearLegacyOnce()
                val legacy = File(noBackupFilesDir, "tool-grants")
                check(!legacy.exists() || legacy.deleteRecursively()) { "旧会话授权目录清理失败" }
            }.onFailure { InfinityLogger.log("[ToolAllowlist] 旧会话授权清理失败：${it::class.java.simpleName}") }
        }
        startBackupRecovery()
        // 模型调用在请求线程上首次读取路由，内置 Tailscale 无需在主线程创建。
        com.promenar.infinity.data.remote.ModelHttp.install(
            routing = { tailnetManager }, gate = { tailnetConnectGate }, proxy = { builtInProxyManager },
        )
        startupScope.launch(Dispatchers.IO) { tailnetManager.start() }
        startupScope.launch(Dispatchers.IO) { builtInProxyManager.start() }
        startupScope.launch(Dispatchers.IO) {
            val tailnet = tailnetManager
            val builtIn = builtInProxyManager
            withContext(Dispatchers.Main.immediate) {
                com.promenar.infinity.data.tailnet.WebViewTailnetProxy.create(tailnet, builtIn).also { proxy ->
                    com.promenar.infinity.data.tailnet.WebViewTailnetProxy.installed = proxy
                    proxy.start(startupScope, tailnet.state)
                }
            }
        }
    }

    private fun currentProcessName(): String = try {
        Application.getProcessName()
    } catch (_: NoSuchMethodError) {
        // 旧 Robolectric shadow 不提供该静态方法；真实 minSdk 31 设备始终走上支。
        packageName
    }

    fun retryStartupRecovery() {
        startBackupRecovery()
    }

    fun startDualDatabaseRecovery() {
        val required = _startupState.value as? BackupStartupState.DualDatabaseRecoveryRequired ?: return
        acceptedDualDatabaseOfferToken = required.offerToken
        startBackupRecovery()
    }

    private fun startBackupRecovery() {
        if (startupRecoveryJob?.isActive == true || _startupState.value == BackupStartupState.Ready) return
        _startupState.value = BackupStartupState.Recovering
        _startupBlockedSummary.value = null
        startupRecoveryJob = startupScope.launch {
            try {
                var dualResult: DualDatabaseBootstrapResult? = null
                startupIssueManager.recover(StartupStep.DUAL_DATABASE, StartupIssueScope.Global) {
                    dualResult = withContext(Dispatchers.IO) {
                        acceptedDualDatabaseOfferToken?.let { token ->
                            acceptedDualDatabaseOfferToken = null
                            dualDatabaseRecoveryBootstrap.recover(token)
                        } ?: dualDatabaseRecoveryBootstrap.inspectOrResume()
                    }
                    (dualResult as? DualDatabaseBootstrapResult.Blocked)?.let { throw IllegalStateException(it.detail) }
                }
                when (val result = checkNotNull(dualResult)) {
                    DualDatabaseBootstrapResult.Normal, is DualDatabaseBootstrapResult.Completed -> Unit
                    is DualDatabaseBootstrapResult.RecoveryRequired -> {
                        _startupState.value = BackupStartupState.DualDatabaseRecoveryRequired(
                            result.offer.summary, result.offer.offerToken,
                        )
                        return@launch
                    }
                    is DualDatabaseBootstrapResult.Blocked -> error("双数据库恢复失败")
                }
                startupIssueManager.recover(StartupStep.BACKUP_RESTORE, StartupIssueScope.Global) {
                    withContext(Dispatchers.IO) {
                        if (!::backupRuntime.isInitialized) backupRuntime = createBackupRuntime()
                        check(backupRuntime.recoverBeforeWriters() == BackupStartupState.Ready) {
                            backupRuntime.failureSummary.value ?: "备份恢复失败"
                        }
                        LegacyForeignWorkspaceCleanup(database, isDesktop = false).recover()
                    }
                }
                // 备份恢复已收敛，业务 writer 尚未开放；重复启动只升级未自定义的出厂头像。
                // 头像升级只影响外观，失败时跳过，不能挡住后续 writer 开放。
                try {
                    com.promenar.infinity.data.agent.upgradePresetAgentAvatars(database.agentDao())
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    InfinityLogger.logError("PresetAgentAvatarUpgrade", failure)
                }
                val runtime = backupRuntime
                try {
                    withContext(Dispatchers.IO) {
                        sshKeyMigration().migrate()
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    InfinityLogger.log("[SshKeyMigration] 迁移初始化失败 type=${failure.javaClass.simpleName}")
                }
                PostBackupStartupRecoverySequence(
                    recoverWorkspaceJournal = { recoverStartupWorkspaces() },
                    recoverToolLedger = {
                        startupIssueManager.recover(StartupStep.TOOL_LEDGER, StartupIssueScope.subsystem(StartupSubsystem.TOOL_LEDGER)) {
                            withContext(Dispatchers.IO) {
                                // 未知外部副作用不能重放，原有台账恢复语义保留。
                                toolExecutionLedger.recoverInterruptedRunning("进程在工具执行期间中断，请确认结果后重新发起")
                                toolExecutionLedger.recoverApprovalState()
                                askUserLedger.recoverAnsweredState()
                                InteractiveInputReconciler(database).reconcile()
                                secretInputLedger.expirePending()
                                com.promenar.infinity.data.secret.SessionSecretRecovery(database, sessionSecretVault).restoreUnavailableSlots()
                            }
                        }
                    },
                    // 每个根的 tombstone 与该根 journal 已在同一可重试范围内完成。
                    recoverWriterTombstones = {},
                    initializeWriters = {
                        startupIssueManager.recover(StartupStep.WRITER_INITIALIZATION, StartupIssueScope.Global) { initializeAfterRecoveryOnce() }
                    },
                    resumeVectorQueue = {
                        startupIssueManager.recover(StartupStep.VECTOR_QUEUE, StartupIssueScope.subsystem(StartupSubsystem.VECTOR_QUEUE)) {
                            withContext(Dispatchers.IO) {
                                vectorizationQueue.resumeInterruptedTasks().getOrThrow()
                                sessionKnowledgeRetention.resumeIndexing()
                            }
                        }
                    },
                    onIsolatedFailure = { step, failure ->
                        val subsystem = when (step) {
                            StartupStep.TOOL_LEDGER -> StartupSubsystem.TOOL_LEDGER
                            StartupStep.VECTOR_QUEUE -> StartupSubsystem.VECTOR_QUEUE
                            else -> StartupSubsystem.WORKSPACE_RECOVERY
                        }
                        startupIssueManager.recover(step, StartupIssueScope.subsystem(subsystem)) {
                            when (subsystem) {
                                StartupSubsystem.WORKSPACE_RECOVERY -> recoverStartupWorkspaces()
                                StartupSubsystem.TOOL_LEDGER -> withContext(Dispatchers.IO) {
                                    toolExecutionLedger.recoverInterruptedRunning("进程在工具执行期间中断，请确认结果后重新发起")
                                    toolExecutionLedger.recoverApprovalState()
                                    askUserLedger.recoverAnsweredState()
                                    InteractiveInputReconciler(database).reconcile()
                                    secretInputLedger.expirePending()
                                    com.promenar.infinity.data.secret.SessionSecretRecovery(database, sessionSecretVault).restoreUnavailableSlots()
                                }
                                StartupSubsystem.VECTOR_QUEUE -> withContext(Dispatchers.IO) {
                                    vectorizationQueue.resumeInterruptedTasks().getOrThrow()
                                    sessionKnowledgeRetention.resumeIndexing()
                                }
                                else -> throw failure
                            }
                        }
                    },
                ).runOrThrow()
                // 提供商初始化完成后检查已落盘的同步数据，再放行导航读取引导状态。
                withContext(Dispatchers.IO) { settleOnboardingRestoreAtStartup(runtime) }
                withContext(Dispatchers.IO) { cleanupLegacyRecycleOnce() }
                _backupRestoreResult.value = runtime.restoreResult.value
                // 恢复结果对话框已包含技能事项，不再单独弹技能提示。
                runtime.restoreResult.value?.takeIf { it.needsNotice }
                    ?.let { _backupRestoreNotice.value = it }
                if (runtime.restoreNotApplied.value) _restoreNotAppliedNotice.value = true
                startupIssueManager.recover(StartupStep.BACKGROUND_JOBS, StartupIssueScope.subsystem(StartupSubsystem.BACKGROUND_JOBS)) {
                    backgroundJobs.initialize()
                    workspaceIndexReconciliation.resumePending()
                }
                startupIssueManager.recover(StartupStep.HEADLESS_INTERACTIONS, StartupIssueScope.subsystem(StartupSubsystem.HEADLESS_INTERACTIONS)) {
                    generationInteractions.restoreHeadless { sessionId ->
                        withContext(Dispatchers.IO) { database.sessionDao().getById(sessionId) != null }
                    }
                }
                startupIssueManager.recover(StartupStep.SCHEDULED_TASKS, StartupIssueScope.subsystem(StartupSubsystem.SCHEDULED_TASKS)) {
                    scheduledTaskController.initialize()
                    startForegroundScheduleTicker()
                }
                startupIssueManager.recover(StartupStep.MODEL_CATALOG, StartupIssueScope.subsystem(StartupSubsystem.MODEL_CATALOG)) { startModelCatalogUpdates() }
                generationScope.launch(Dispatchers.IO) {
                    try {
                        storyRoomOrchestrator.recoverInterruptedRuns()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        InfinityLogger.logError("StoryRunRecovery", failure)
                    }
                }
                _startupState.value = BackupStartupState.Ready
                productionReviewDispatcher.reconcileAll()
                withContext(Dispatchers.IO) { productionMediaRuntime.install() }
                _installedProductionMediaRuntime.value = productionMediaRuntime
                if (skillStoreMonitorJob?.isActive != true) {
                    skillStoreMonitorJob = startupScope.launch(Dispatchers.IO) {
                        try {
                            skillStore.maybeAutoCheck()
                            skillStore.snapshot.value.sources.forEach { source ->
                                if (source.status is com.promenar.infinity.data.skills.store.SourceStatus.Failed) {
                                    InfinityLogger.log("[SkillStore] 自动检查目录失败：${source.host}")
                                }
                            }
                            skillCatalog.revision.collect {
                                try { skillStore.rescan() }
                                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                catch (failure: Exception) { InfinityLogger.logError("SkillStoreScan", failure) }
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (failure: Exception) { InfinityLogger.logError("SkillStoreAutoCheck", failure) }
                    }
                }
                linuxWakeLifecycle.start()
                generationScope.launch {
                    try {
                        val sessionIds = withContext(Dispatchers.IO) { database.sessionDao().getAll().map { it.id } }
                        systemTurnRuntime.recoverSubagentCompletions(sessionIds)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        InfinityLogger.logError("SubagentCompletionRecovery", failure)
                    }
                    subagentLauncher.recover()
                    branchService.recover()
                }
                generationScope.launch(Dispatchers.IO) {
                    startupIssueManager.recover(StartupStep.MEMORY_CLEANUP, StartupIssueScope.subsystem(StartupSubsystem.MEMORY_CLEANUP)) {
                        conversationMemoryLifecycle.purgeExpired()
                    }
                }
                startRealtimeSyncAfterRecovery()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                InfinityLogger.logError("BackupStartupRecovery", error)
                _startupBlockedSummary.value = startupIssues.value.firstOrNull { it.severity == StartupSeverity.BLOCKING }?.summary
                    ?: com.promenar.infinity.startup.diagnostics.DiagnosticRedactor.summary(error)
                _startupState.value = BackupStartupState.Blocked
            } catch (error: Error) {
                _startupBlockedSummary.value = com.promenar.infinity.startup.diagnostics.DiagnosticRedactor.summary(error)
                _startupState.value = BackupStartupState.Blocked
                throw error
            }
        }
    }

    private suspend fun recoverStartupWorkspaces() = withContext(Dispatchers.IO) {
        java.nio.file.Files.createDirectories(sessionWorkspaceParent)
        sessionKnowledgeRetention.recoverPhysical()
        unifiedResourceRegistry.backfill()
        StartupWorkspaceRecovery(
            database, startupIssueManager, workspaceFileMutationRecoveryCoordinator, workspaceMutationRecoveryCoordinator,
            LegacyWorkspaceRootAdoptionCoordinator(filesDir, sessionWorkspaceParent.toFile(),
                database.sessionDao(), database.fileEntryDao(), workspaceRepository),
            WorkspaceRepository(database.fileEntryDao(), database.workspaceSeqDao(),
                identityBaselines = workspaceIdentityBaselines,
                deleteCommitter = com.promenar.infinity.data.repository.WorkspaceDeletionTransaction(database)::delete),
            repairLegacyRealtimeRoots = repair@{
                if (_startupState.value != BackupStartupState.Recovering) return@repair
                // 规范化系统提供的应用沙箱别名；工作区子目录继续逐级拒绝符号链接。
                val appFiles = try {
                    filesDir.canonicalFile.toPath()
                } catch (_: java.io.IOException) {
                    return@repair
                } catch (_: SecurityException) {
                    return@repair
                }
                LegacyRealtimeSessionRootRepair(
                    database,
                    listOf(appFiles.resolve(sessionWorkspaceParent.fileName), appFiles.resolve("workspaces")),
                    localDeviceId = { RealtimeIdentityManager(secretStore).existingLocalDeviceId() },
                    extraSessionDirectories = mapOf("__infinity_rag_workspace__" to appFiles.resolve("rag_workspace")),
                ).recover()
            },
        ).recover()
        com.promenar.infinity.data.rag.KgCollectionRepository(database).reconcileDocuments()
    }

    private suspend fun cleanupLegacyRecycleOnce() {
        val recycleCleanupPrefs = getSharedPreferences("infinity_settings", MODE_PRIVATE)
        val dao = database.fileEntryDao()
        val cleanup = com.promenar.infinity.data.repository.LegacyRecycleCleanup(
            isComplete = { recycleCleanupPrefs.getBoolean("legacy_recycle_cleanup_complete", false) },
            markComplete = { recycleCleanupPrefs.edit().putBoolean("legacy_recycle_cleanup_complete", true).commit() },
            loadEntries = {
                dao.getAllWorkspaceRootsForMaintenance().flatMap { root ->
                    dao.getAllStatesByWorkspaceRootForCleanup(root.uuid).map { entry ->
                        com.promenar.infinity.data.repository.LegacyRecycleEntry(
                            entry.workspaceRootUuid, entry.uuid, entry.materializedPath, entry.inRecycleBin, entry.isDirectory,
                        )
                    }
                }
            },
            deleteEntry = { root, uuid -> workspaceRepository.permanentDelete(root, uuid) },
            deleteDirectory = { name ->
                com.promenar.infinity.data.repository.deleteLegacyRecycleDirectory(noBackupFilesDir.toPath(), name)
            },
        )
        val result = cleanup.run()
        if (!result.alreadyComplete) {
            InfinityLogger.log("[LegacyRecycleCleanup] deleted=${result.deletedRoots} failed=${result.failed}")
        }
    }

    private fun initializeAfterRecoveryOnce() {
        if (writersInitialized) return
        startupWriterSession = createStartupWriterTransaction().commit()
        writersInitialized = true
    }

    private fun createStartupWriterTransaction() = StartupWriterTransaction(
        preflight = ::prepareAndMigrateStartupWriters,
        registrations = ::startupWriterRegistrations,
    )

    private fun prepareAndMigrateStartupWriters(): PreparedStartupWriters {
        backupRuntime.requireWriterGate()
        // 第一阶段仅执行读取和不注册外部资源的对象构造。
        val settingsPrefs = getSharedPreferences("infinity_settings", MODE_PRIVATE)
        val nextHapticEnabled = settingsPrefs.getBoolean("haptic_enabled", true)
        val localRevision = com.promenar.infinity.data.local.inference.LocalModelRevisionStore(this).read()
        val slotStore = com.promenar.infinity.data.local.inference.LocalModelSlotStore(settingsPrefs, prefs)
        val savedSlots = slotStore.readAllSlotPaths()
        val localModelsEnabled = settingsPrefs.getBoolean("local_models_enabled", false)
        val autoLoadEnabled = slotStore.readAutoLoadOnStartup()
        val lastModelToLoad = localInferenceRuntimeGate.startupModelPath(
            localModelsEnabled = localModelsEnabled,
            autoLoadEnabled = autoLoadEnabled,
            persistedModelPath = localRevision?.path ?: savedSlots[SlotType.MAIN],
        )
        val extraSlotModelsToLoad = if (localInferenceRuntimeGate.isAvailable && localModelsEnabled && autoLoadEnabled) {
            listOf(SlotType.EMBEDDING, SlotType.RERANK).mapNotNull { slot ->
                savedSlots[slot]?.takeIf { java.io.File(it).isFile }?.let { slot to it }
            }.toMap()
        } else {
            emptyMap()
        }
        val inferenceEngine = if (localInferenceRuntimeGate.isAvailable) localInferenceEngine else null
        val processObserver = inferenceEngine?.let { engine ->
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    engine.mainSlot.value.takeIf { it.isLoaded }?.modelPath?.let { slotStore.saveSlotPath(SlotType.MAIN, it) }
                    engine.embeddingSlot.value.takeIf { it.isLoaded }?.modelPath?.let { slotStore.saveSlotPath(SlotType.EMBEDDING, it) }
                    engine.rerankSlot.value.takeIf { it.isLoaded }?.modelPath?.let { slotStore.saveSlotPath(SlotType.RERANK, it) }
                }
            }
        }

        // 第二阶段是进程内幂等 migration；后续注册失败重试时不会重复执行。
        startupMigrationStage.run(StartupMigration.WORKSPACE_DIRECTORY) {
            val workSpaceDir = java.io.File(filesDir, "WorkSpace")
            check((workSpaceDir.isDirectory || workSpaceDir.mkdirs()) && workSpaceDir.isDirectory) {
                "workspace_directory_unavailable"
            }
            Unit
        }
        val providerManager = startupMigrationStage.run(StartupMigration.PROVIDER_MIGRATION_AND_INIT) {
            ProviderManager.init(this, secretStore)
        }

        // 依赖 ProviderManager 的对象只能在 migration 完成后构造。
        return PreparedStartupWriters(
            providerManager = providerManager,
            settingsPrefs = settingsPrefs,
            hapticEnabled = nextHapticEnabled,
            inferenceEngine = inferenceEngine,
            lastModelToLoad = lastModelToLoad,
            extraSlotModelsToLoad = extraSlotModelsToLoad,
            processObserver = processObserver,
        )
    }

    private fun startupWriterRegistrations(
        prepared: PreparedStartupWriters,
    ): List<StartupWriterRegistration> {
        return listOfNotNull(
            jobRegistration(prepared) {
                generationScope.launch(start = CoroutineStart.LAZY) {
                    com.promenar.infinity.background.generation.AskUserNotifications(
                        this@InfinityApplication, askUserLedger, sessionOpenIntentFactory,
                    ).observe()
                }
            },
            prepared.processObserver?.let { observer ->
                reversibleRegistration(
                    register = { ProcessLifecycleOwner.get().lifecycle.addObserver(observer) },
                    rollback = { ProcessLifecycleOwner.get().lifecycle.removeObserver(observer) },
                )
            },
            reversibleRegistration(
                register = { prefs.registerOnSharedPreferenceChangeListener(providerListener) },
                rollback = { prefs.unregisterOnSharedPreferenceChangeListener(providerListener) },
            ),
            reversibleRegistration(
                register = {
                    prepared.settingsPrefs.registerOnSharedPreferenceChangeListener(settingsListener)
                },
                rollback = {
                    prepared.settingsPrefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
                },
            ),
            jobRegistration(prepared) {
                startupBackgroundHealthMonitor.launch(
                    scope = startupScope,
                    task = StartupBackgroundTask.PROVIDER_CONFIGURATION,
                    start = CoroutineStart.LAZY,
                ) {
                    startupBackgroundHealthMonitor.collectResilient(
                        task = StartupBackgroundTask.PROVIDER_CONFIGURATION,
                        events = prepared.providerManager.configurationChanges,
                    ) {
                        _providerConfigurationVersion.value += 1
                        rebuildEmbeddingClient()
                        rebuildRerankClient()
                        resetVectorizationQueue()
                        _unifiedLlmClient = null
                    }
                }
            },
            if (prepared.lastModelToLoad != null || prepared.extraSlotModelsToLoad.isNotEmpty()) {
                jobRegistration(prepared) {
                    startupBackgroundHealthMonitor.launch(
                        scope = startupScope,
                        task = StartupBackgroundTask.LOCAL_MODEL_AUTO_LOAD,
                        start = CoroutineStart.LAZY,
                    ) {
                        val slotStore = com.promenar.infinity.data.local.inference.LocalModelSlotStore(prepared.settingsPrefs, prefs)
                        val engine = checkNotNull(prepared.inferenceEngine) { "本地推理启动计划与运行时能力不一致" }
                        prepared.lastModelToLoad?.let { modelPath ->
                            val revisions = com.promenar.infinity.data.local.inference.LocalModelRevisionStore(this@InfinityApplication)
                            val revision = revisions.read()
                            check(revision == null || revision.path == modelPath && revisions.verify(revision)) { "本地模型固定版本校验失败" }
                            if (revision != null || java.io.File(modelPath).isFile) {
                                engine.loadModel(SlotType.MAIN, modelPath).getOrThrow()
                            } else {
                                slotStore.clearSlot(SlotType.MAIN)
                            }
                        }
                        prepared.extraSlotModelsToLoad.forEach { (slot, modelPath) ->
                            engine.loadModel(slot, modelPath).getOrThrow()
                        }
                    }
                }
            } else null,
            reversibleRegistration(
                register = { hapticEnabled = prepared.hapticEnabled },
                rollback = { hapticEnabled = true },
            ),
        )
    }

    private fun reversibleRegistration(
        register: () -> Unit,
        rollback: () -> Unit,
    ): StartupWriterRegistration {
        var attempted = false
        return StartupWriterRegistration(
            register = {
                attempted = true
                register()
            },
            rollback = {
                if (attempted) {
                    attempted = false
                    rollback()
                }
            },
        )
    }

    private fun jobRegistration(
        prepared: PreparedStartupWriters,
        create: () -> Job,
    ): StartupWriterRegistration {
        var job: Job? = null
        return reversibleRegistration(
            register = {
                create().also { created ->
                    job = created
                    prepared.jobs += created
                    check(created.start()) { "startup_job_not_started" }
                }
            },
            rollback = {
                job?.cancel()
                prepared.jobs.remove(job)
                job = null
            },
        )
    }

    private data class PreparedStartupWriters(
        val providerManager: ProviderManager,
        val settingsPrefs: SharedPreferences,
        val hapticEnabled: Boolean,
        val inferenceEngine: LocalInferenceEngine?,
        val lastModelToLoad: String?,
        val extraSlotModelsToLoad: Map<SlotType, String> = emptyMap(),
        val processObserver: DefaultLifecycleObserver?,
        val jobs: MutableList<Job> = mutableListOf(),
    )

    /** 恢复结算与检查点自愈都在导航读取引导状态前执行。 */
    private suspend fun settleOnboardingRestoreAtStartup(runtime: BackupRuntime) {
        try {
            // 向导事务使用持久化回执，提交后即使进程中断，下次启动仍能认出这次恢复。
            val committed = onboardingStateStore.stagedRestoreTxId?.let { runtime.hasCompletedRestore(it) }
                ?: (runtime.restoreResult.value != null)
            val completedByRestore = settleOnboardingRestore(
                store = onboardingStateStore,
                committed = committed,
                persistLanguage = { com.promenar.infinity.util.LocaleController.persistLanguage(this, it) },
            )
            if (!completedByRestore) {
                settleOnboardingFromRealtimeSync(onboardingStateStore, database, providerManager)
                settleStaleOnboardingFirstChat(onboardingStateStore, database)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("OnboardingRestoreSettlement", failure)
        }
    }

    private suspend fun settleRealtimeOnboarding() {
        try {
            settleOnboardingFromRealtimeSync(onboardingStateStore, database, providerManager)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            InfinityLogger.logError("OnboardingRealtimeSyncSettlement", failure)
        }
    }

    /** 仅供测试应用替换 AndroidKeyStore/真实文件系统依赖；生产始终使用安全 runtime。 */
    protected open fun createBackupRuntime(): BackupRuntime =
        BackupRuntime.createAndroid(this, database, secretStore)

    internal open fun createDualDatabaseRecoveryBootstrap(): DualDatabaseRecoveryBootstrap {
        val databaseDirectory = requireNotNull(getDatabasePath("infinity_v2.db").parentFile).toPath()
        val noBackupDirectory = requireNotNull(androidx.core.content.ContextCompat.getNoBackupFilesDir(this)).toPath()
        val journal = FileDualDatabaseRecoveryJournal(
            noBackupDirectory,
            AndroidRestoreJournalAuthenticator("infinity.dual.database.recovery.hmac.v1"),
        )
        return DualDatabaseRecoveryBootstrap(
            lockDirectory = noBackupDirectory,
            sourceProbe = AndroidDualDatabaseSourceProbe(this),
            journal = journal,
            executorProvider = {
                val snapshotStore = RecoverySnapshotStore(
                    allowedSourceRoots = setOf(databaseDirectory, filesDir.toPath()),
                    maxFiles = 200_000,
                    maxTotalBytes = 16L * 1024L * 1024L * 1024L,
                    trustedAppDataRoot = dataDir.toPath(),
                )
                AndroidDualDatabaseRecoveryExecutor(this, journal, snapshotStore)
            },
        )
    }

    private val ragClientLock = Any()
    private var memoryManagerGeneration = 0L
    private var _embeddingClient: EmbeddingClient? = null
    val embeddingClient: EmbeddingClient
        get() = synchronized(ragClientLock) {
            _embeddingClient ?: buildEmbeddingClient().also { _embeddingClient = it }
        }

    private fun modelRouteError(reason: com.promenar.infinity.data.remote.ProviderResolutionError): String =
        getString(R.string.model_request_route_failed, reason.name)

    private fun resolveAuxiliaryModel(modelId: String, allowLocal: Boolean = false): com.promenar.infinity.data.remote.ResolvedProviderModel {
        val route = providerRequestRouter.requireModelRoute(modelId, ::modelRouteError)
        return if (allowLocal && route.config.protocolType == ProtocolType.Local) route
        else route.requireOpenAiModelRoute(::modelRouteError)
    }

    private fun buildEmbeddingClient(): EmbeddingClient = EmbeddingClient(
        baseUrl = "",
        apiKey = "",
        clientResolver = { http -> buildCurrentEmbeddingClient(http) },
    )

    private val libraryAskEmbeddingClient by lazy {
        EmbeddingClient(baseUrl = "", apiKey = "",
            clientResolver = { http -> buildCurrentEmbeddingClient(http, allowLocalFallback = false) })
    }

    private fun buildCurrentEmbeddingClient(httpClient: io.ktor.client.HttpClient, allowLocalFallback: Boolean = true): EmbeddingClient {
        val manager = ProviderManager.getInstance()
        val presetModel = manager.embeddingModelId.value
        val manualBase = prefs.getString("embedding_base_url", "").orEmpty()
        val manualModel = prefs.getString("embedding_model", "").orEmpty()
        // 预设选择拥有完整路由；历史手动配置只在未选预设时作为独立配置使用。
        val routeModel = presetModel.ifBlank { manualModel.takeIf { id -> manager.providerModels.value.any { it.id == id } }.orEmpty() }
        return EmbeddingClient(
            baseUrl = if (routeModel.isBlank()) manualBase else "",
            apiKey = if (routeModel.isBlank()) readSecret(SecretCatalog.embeddingApiKey) else "",
            model = if (routeModel.isBlank()) manualModel else "",
            httpClient = httpClient,
            localEngine = localInferenceRuntimeGate.createIfAvailable { localInferenceEngine },
            allowLocalFallback = allowLocalFallback,
            modelRouteResolver = if (routeModel.isNotBlank()) {
                { resolveAuxiliaryModel(routeModel, allowLocal = true) }
            } else null,
        )
    }

    fun rebuildEmbeddingClient() {
        synchronized(ragClientLock) {
            _embeddingClient = null
            invalidateMemoryManager()
        }
        rebuildGraphExtractor()
        _vectorRepository = null
        _imageService = null
        _microGraphExtractor = null
        _kgProvider = null
    }

    private var _rerankClient: Pair<Int, RerankClient>? = null
    val rerankClient: RerankClient
        get() = synchronized(ragClientLock) {
            val maxPerCall = ragConfigPersistence.loadFullConfig(migrateLegacy = false).rerankMaxPerCall
            _rerankClient?.takeIf { it.first == maxPerCall }?.second
                ?: buildRerankClient(maxPerCall).also { _rerankClient = maxPerCall to it }
        }

    private fun buildRerankClient(maxPerCall: Int): RerankClient = RerankClient(
        baseUrl = "",
        apiKey = "",
        modelId = "",
        maxPerCall = maxPerCall,
        modelRouteResolver = { resolveAuxiliaryModel(ProviderManager.getInstance().rerankModelId.value) },
    )

    fun rebuildRerankClient() {
        synchronized(ragClientLock) {
            _rerankClient = null
            invalidateMemoryManager()
        }
    }

    // 写入方（ProviderManager）可能持锁 apply()，回调推迟到下一条主线程消息，避免重建组件时与后台反向加锁死锁。
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private val providerListener = com.promenar.infinity.utils.DeferredPreferenceChangeListener({ mainHandler.post(it) }) { key ->
        if (key == "base_url" || key == "embedding_base_url") {
            rebuildEmbeddingClient()
            rebuildRerankClient()
            resetVectorizationQueue()
        }
        if (key == "model") {
            rebuildEmbeddingClient()
            resetVectorizationQueue()
        }
    }

    private val settingsListener = com.promenar.infinity.utils.DeferredPreferenceChangeListener({ mainHandler.post(it) }) { key ->
        if (key == "preset_embedding_model" || key == "all_models" || key == "enabled_models") {
            rebuildEmbeddingClient()
            resetVectorizationQueue()
        }
        if (key == "preset_rerank_model" || key == "all_models") {
            rebuildRerankClient()
        }
        // 非敏感额外提供商地址变化仍由 prefs 监听；凭证变化走 ProviderManager.configurationChanges。
        if (key?.startsWith("extra_provider_") == true && key.endsWith("_base_url")) {
            rebuildEmbeddingClient()
            rebuildRerankClient()
            resetVectorizationQueue()
        }
    }

    private var _imageService: ImageService? = null
    val imageService: ImageService
        get() = _imageService ?: ImageService(
            context = this,
            embeddingClient = embeddingClient,
            vectorStore = vectorStore,
            textSplitter = textSplitter
        ).also { _imageService = it }

    val vectorStore: VectorStore by lazy {
        VectorStore(
            vectorDao = database.vectorDao(),
            kgNodeDao = database.kgNodeDao(),
            kgEdgeDao = database.kgEdgeDao(),
            kgEvidenceDao = database.kgEvidenceDao(),
            database = database,
        )
    }

    val graphStore: GraphStore by lazy {
        GraphStore(database)
    }

    val keywordSearcher: KeywordSearcher by lazy {
        KeywordSearcher(vectorDao = database.vectorDao())
    }

    /** RAG 配置持久化读取器，与 RagViewModel 共用同一个 SharedPreferences */
    private val ragConfigPersistence: RagConfigPersistence by lazy {
        RagConfigPersistence(getSharedPreferences("rag_settings", MODE_PRIVATE))
    }

    private var _memoryManager: MemoryManager? = null
    val memoryManager: MemoryManager
        get() {
            val config = ragConfigPersistence.loadFullConfig(migrateLegacy = false)
            val generation = synchronized(ragClientLock) {
                _memoryManager?.takeIf { it.ragConfig == config }?.let { return it }
                memoryManagerGeneration
            }
            val fresh = MemoryManager(
                vectorStore = vectorStore,
                keywordSearcher = keywordSearcher,
                graphStore = graphStore,
                embeddingClient = embeddingClient,
                rerankClient = rerankClient,
                queryRewriter = QueryRewriter(
                    llmProvider.protocol,
                    modelRouteResolver = { selected ->
                        providerRequestRouter.requireModelRoute(
                            com.promenar.infinity.data.rag.resolveQueryRewriteModel(selected,
                                getSharedPreferences("infinity_settings", MODE_PRIVATE).getString("preset_summary_model", null),
                                ProviderManager.getInstance().getMainConfiguredModelId()).orEmpty(),
                            ::modelRouteError,
                        )
                    },
                    protocolFactory = { createRoutedModelProtocol(it, defaultSessionId = "rag-query-rewrite") },
                ),
                ragConfig = config,
            )
            return synchronized(ragClientLock) {
                _memoryManager?.takeIf { it.ragConfig == config } ?: fresh.also {
                    if (generation == memoryManagerGeneration) _memoryManager = it
                }
            }
        }

    private fun invalidateMemoryManager() {
        _memoryManager = null
        memoryManagerGeneration++
    }

    fun rebuildMemoryManager() {
        synchronized(ragClientLock) { invalidateMemoryManager() }
    }

    val textSplitter: RecursiveCharacterTextSplitter by lazy {
        RecursiveCharacterTextSplitter(chunkSize = 800, chunkOverlap = 100)
    }

    private val kgExtractorLock = Any()

    private fun kgExtractionSettings(
        config: com.promenar.infinity.data.rag.RagConfiguration = ragConfigPersistence.loadFullConfig(),
    ) = com.promenar.infinity.data.rag.KgExtractionSettings.resolve(
        config = config,
        summaryModel = getSharedPreferences("infinity_settings", MODE_PRIVATE).getString("preset_summary_model", null),
        mainModel = getSavedProviderConfig()?.model?.takeIf { it.isNotBlank() }
            ?.let { com.promenar.infinity.data.remote.stableModelId("default", it) },
    )

    private fun createKgRequestClient() = com.promenar.infinity.data.rag.KgRequestClient(
        router = providerRequestRouter,
        usageStore = kgUsageStore,
        protocolFactory = ::createRoutedModelProtocol,
    )

    internal fun createRoutedModelProtocol(
        resolved: com.promenar.infinity.data.remote.ResolvedProviderModel,
    ): com.promenar.infinity.data.remote.protocol.LlmProtocol =
        createRoutedModelProtocol(resolved, defaultSessionId = null)

    internal fun createRoutedModelProtocol(
        resolved: com.promenar.infinity.data.remote.ResolvedProviderModel,
        defaultSessionId: String?,
    ): com.promenar.infinity.data.remote.protocol.LlmProtocol =
        providerRequestRouter.createProtocol(resolved, defaultSessionId) { route ->
            val config = route.config
            if (config.protocolType == ProtocolType.Local) {
                generationLocalProviders.create(route.remoteModelId).protocol
            } else {
                com.promenar.infinity.data.remote.protocol.ProtocolFactory.create(
                    type = config.protocolType,
                    baseUrl = config.baseUrl,
                    apiKey = config.apiKey,
                    model = route.remoteModelId,
                    serviceAccountJson = config.serviceAccountJson,
                    projectId = config.projectId,
                    location = config.location,
                    useBuiltInProxy = config.useBuiltInProxy,
                    providerId = route.providerId.takeIf { config.useBuiltInProxy },
                )
            }
        }

    private var _microGraphExtractor: MicroGraphExtractor? = null
    val microGraphExtractor: MicroGraphExtractor
        get() = synchronized(kgExtractorLock) {
            _microGraphExtractor ?: run {
                val settings = kgExtractionSettings()
                MicroGraphExtractor(
                    requestClient = createKgRequestClient(),
                    graphStore = graphStore,
                    jitCacheDao = database.kgJitCacheDao(),
                    maxOutputTokens = kgRequestMaxOutputTokens(),
                    modelId = settings.modelId,
                    systemPrompt = settings.systemPrompt,
                    executionGate = sessionExecutionGate,
                ).also { _microGraphExtractor = it }
            }
        }

    private var _kgProvider: KgProvider? = null
    val kgProvider: KgProvider
        get() = synchronized(kgExtractorLock) {
            _kgProvider ?: com.promenar.infinity.data.rag.PersistentGraphKgProvider(
                graphStore, MicroGraphKgAdapter { microGraphExtractor },
            ) { ragConfigPersistence.loadFullConfig() }.also { _kgProvider = it }
        }

    val webSearchContextProvider: WebSearchProvider by lazy {
        WebSearchContextProvider(this, httpClient, secretStore)
    }

    private var _graphExtractor: com.promenar.infinity.data.rag.GraphExtractor? = null
    val graphExtractor: com.promenar.infinity.data.rag.GraphExtractor
        get() = synchronized(kgExtractorLock) {
            _graphExtractor ?: run {
                val config = ragConfigPersistence.loadFullConfig()
                val settings = kgExtractionSettings(config)
                com.promenar.infinity.data.rag.GraphExtractor(
                    requestClient = createKgRequestClient(),
                    graphStore = graphStore,
                    modelId = settings.modelId,
                    systemPrompt = settings.systemPrompt,
                    chunkSize = config.kgWindowChars.coerceIn(2000, 128000),
                    timeoutMs = config.kgExtractionTimeoutSeconds.coerceIn(5, 300) * 1000L,
                    budget = com.promenar.infinity.data.rag.KgExtractionBudget.from(config),
                    concurrency = config.kgConcurrency.coerceIn(1, 8),
                    gleaningPasses = config.kgGleaningPasses.coerceIn(0, 2),
                    modelLimits = {
                        runCatching {
                            ProviderManager.getInstance().providerModels.value.firstOrNull { it.id == settings.modelId }?.let {
                                com.promenar.infinity.data.rag.KgModelLimits(it.maxOutputTokens, it.contextLength)
                            }
                        }.getOrNull()
                    },
                ).also { _graphExtractor = it }
            }
        }

    /** 合集与多选的批量抽取：每次按当前模型、提示词与预算构造。 */
    fun kgBatchExtraction() = com.promenar.infinity.data.rag.KgBatchExtraction(
        database, graphExtractor, vectorizationQueue, ragConfigPersistence.loadFullConfig(),
    )

    /** 实体合并：只在用户点击“检查合并”时调用图谱模型。 */
    fun kgEntityResolution() = com.promenar.infinity.data.rag.KgEntityResolutionStore(
        database, com.promenar.infinity.data.rag.KgEntityResolutionModel(createKgRequestClient()),
    )

    /** 图谱模型 id 与显示名；未配置时为 null。 */
    fun kgModelId(): String? = kgExtractionSettings().modelId

    fun kgModelLabel(): String? = kgModelId()?.let { id ->
        ProviderManager.getInstance().providerModels.value.firstOrNull { it.id == id }?.name?.takeIf { it.isNotBlank() }
            ?: id.substringAfter("::", id)
    }

    fun kgRequestMaxOutputTokens(): Int = ragConfigPersistence.loadFullConfig().kgRequestMaxOutputTokens.coerceIn(128, 65536)

    fun rebuildGraphExtractor() {
        synchronized(kgExtractorLock) {
            _graphExtractor = null
            _microGraphExtractor?.close()
            _microGraphExtractor = null
            _kgProvider = null
        }
        resetVectorizationQueue()
    }

    private val vectorizationQueueResource = com.promenar.infinity.utils.SynchronizedResettableResource<com.promenar.infinity.data.rag.VectorizationQueue>(
        dispose = com.promenar.infinity.data.rag.VectorizationQueue::shutdown,
    )

    private fun resetVectorizationQueue() {
        val handle = vectorizationQueueResource.beginReset() ?: return
        startupScope.launch(Dispatchers.IO) {
            try {
                handle.value.shutdownForReplacement()
            } catch (failure: Exception) {
                InfinityLogger.logError("VectorizationQueue.handoff", failure)
            } finally {
                vectorizationQueueResource.completeReset(handle)
            }
            vectorizationQueue.resumeInterruptedTasks().exceptionOrNull()?.let { failure ->
                InfinityLogger.logError("VectorizationQueue.resumeAfterHandoff", failure)
            }
        }
    }
    val documentIndexService: com.promenar.infinity.data.rag.DocumentIndexService
        get() = createDocumentIndexService(ragConfigPersistence.loadFullConfig())

    private fun createDocumentIndexService(
        config: com.promenar.infinity.data.rag.RagConfiguration,
    ): com.promenar.infinity.data.rag.DocumentIndexService =
        com.promenar.infinity.data.rag.RoomDocumentIndexService(
            database = database,
            executionGate = sessionExecutionGate,
            onDeleted = graphExtractor::clearCheckpoints,
            candidateBuilder = com.promenar.infinity.data.rag.WorkspaceDocumentIndexCandidateBuilder(
                fileEntryDao = database.fileEntryDao(),
                embeddingClient = embeddingClient,
                ragConfig = config,
                graphCandidateBuilder = com.promenar.infinity.data.rag.GraphExtractorKnowledgeGraphCandidateBuilder(
                    graphExtractor,
                ),
            ),
        )

    /**
     * 当前向量化队列。替换进行中时会阻塞调用线程直到旧队列停止，只供后台线程使用；
     * 主线程请用 [awaitVectorizationQueue] 取队列、用 [vectorizationQueueState] 读状态。
     */
    val vectorizationQueue: com.promenar.infinity.data.rag.VectorizationQueue
        get() = vectorizationQueueResource.getOrCreate(::createVectorizationQueue)

    /** 在 IO 线程取得当前向量化队列，替换进行中时挂起等待而不阻塞调用线程。 */
    suspend fun awaitVectorizationQueue(): com.promenar.infinity.data.rag.VectorizationQueue =
        vectorizationQueueResource.awaitOrCreate(Dispatchers.IO, ::createVectorizationQueue)

    private val _vectorizationQueueState = kotlinx.coroutines.flow.MutableStateFlow(
        com.promenar.infinity.data.rag.VectorizationQueue.QueueState(emptyList(), null, false),
    )
    private val vectorizationQueueStateLock = Any()
    private var vectorizationQueueStateForwarding: kotlinx.coroutines.Job? = null

    /** 当前向量化队列的状态，队列被替换后自动跟随新实例；读取不会阻塞，也不会触发队列创建。 */
    val vectorizationQueueState: kotlinx.coroutines.flow.StateFlow<com.promenar.infinity.data.rag.VectorizationQueue.QueueState> =
        _vectorizationQueueState.asStateFlow()

    internal val indexActivityVisibility by lazy {
        com.promenar.infinity.background.indexing.IndexActivityVisibility(this)
    }

    internal val indexForegroundController by lazy {
        com.promenar.infinity.background.indexing.IndexForegroundController(this, startupScope, vectorizationQueueState, indexActivityVisibility.visible)
    }

    @Suppress("unused")
    private val vectorizationQueueStateSubscription = vectorizationQueueResource.observeInstances { queue ->
        synchronized(vectorizationQueueStateLock) {
            vectorizationQueueStateForwarding?.cancel()
            vectorizationQueueStateForwarding = startupScope.launch {
                queue.state.collect { _vectorizationQueueState.value = it }
            }
        }
    }

    private fun createVectorizationQueue(): com.promenar.infinity.data.rag.VectorizationQueue {
        val config = ragConfigPersistence.loadFullConfig()
        return com.promenar.infinity.data.rag.VectorizationQueue(
            vectorStore = vectorStore,
            embeddingClient = embeddingClient,
            graphExtractor = graphExtractor,
            vectorDao = database.vectorDao(),
            vectorizationTaskDao = database.vectorizationTaskDao(),
            ragConfig = config,
            fileEntryDao = database.fileEntryDao(),
            documentIndexService = createDocumentIndexService(config),
            executionGate = sessionExecutionGate,
            sessionGraph = com.promenar.infinity.data.rag.RoomSessionGraphProcessor({ database }, { graphExtractor }, sessionGraphStats),
            sessionState = com.promenar.infinity.data.rag.RoomSessionStateProcessor(
                databaseProvider = { database },
                requestClient = ::createKgRequestClient,
                embeddingClient = { embeddingClient },
                settings = { kgExtractionSettings(ragConfigPersistence.loadFullConfig().copy(kgExtractionModel = null)) },
                timeoutMs = { ragConfigPersistence.loadFullConfig().kgExtractionTimeoutSeconds.toLong() * 1000 },
                executionGate = sessionExecutionGate,
                enabled = { ragConfigPersistence.loadFullConfig().memoryStateExtractionEnabled },
            ),
        )
    }

    val sessionGraphStats: com.promenar.infinity.data.rag.SessionGraphStats by lazy {
        com.promenar.infinity.data.rag.SessionGraphStats(getSharedPreferences("session_graph_stats", MODE_PRIVATE))
    }

    private fun sessionGraphEnabled(): Boolean = ragConfigPersistence.loadFullConfig().kgSessionExtractionEnabled

    val sessionGraphScheduler: com.promenar.infinity.data.rag.SessionGraphScheduler by lazy {
        com.promenar.infinity.data.rag.RoomSessionGraphScheduler({ database }, ::sessionGraphEnabled) { awaitVectorizationQueue() }
    }

    val sessionGraphPort: com.promenar.infinity.data.rag.SessionGraphPort by lazy {
        com.promenar.infinity.data.rag.RoomSessionGraphPort({ database }, sessionGraphScheduler, sessionGraphStats, ::sessionGraphEnabled)
    }

    val sessionStateScheduler: com.promenar.infinity.data.rag.SessionStateScheduler by lazy {
        com.promenar.infinity.data.rag.RoomSessionStateScheduler(
            { database }, { ragConfigPersistence.loadFullConfig().memoryStateExtractionEnabled }, { awaitVectorizationQueue() },
        )
    }

    fun observeVectorizationQueueInstances(
        observer: (com.promenar.infinity.data.rag.VectorizationQueue) -> Unit,
    ): AutoCloseable = vectorizationQueueResource.observeInstances(observer)

    val defaultAgents: List<com.promenar.infinity.domain.model.Agent>
        get() = com.promenar.infinity.data.agent.PresetAgents.defaults

    fun updateProvider(
        protocolType: ProtocolType,
        baseUrl: String,
        apiKey: String,
        model: String,
        name: String? = null
    ) {
        // 委托 ProviderManager 持久化
        ProviderManager.getInstance().updateMainProvider(
            protocolType,
            baseUrl,
            apiKey.toCredentialUpdate(),
            model,
            name,
        )
        localProviderOverride = null
        _providerConfigurationVersion.value += 1
        // 同步重建 Embedding / Rerank 客户端（使用最新的 baseUrl/apiKey）
        rebuildEmbeddingClient()
        rebuildRerankClient()
        resetVectorizationQueue() // 让 VectorizationQueue 下次访问时重新捕获新的 embeddingClient
        _unifiedLlmClient = null
    }

    fun updateProvider(
        protocolType: ProtocolType,
        baseUrl: String,
        credentialUpdate: com.promenar.infinity.data.model.CredentialUpdate,
        model: String,
        name: String? = null,
        useBuiltInProxy: Boolean? = null,
    ) {
        ProviderManager.getInstance().updateMainProvider(
            protocolType, baseUrl, credentialUpdate, model, name, useBuiltInProxy,
        )
        localProviderOverride = null
        _providerConfigurationVersion.value += 1
        rebuildEmbeddingClient()
        rebuildRerankClient()
        resetVectorizationQueue()
        _unifiedLlmClient = null
    }

    fun switchToLocalProvider(modelName: String = "") {
        localInferenceRuntimeGate.requireAvailable()
        localProviderOverride = modelName
        _providerConfigurationVersion.value += 1
    }

    fun getSavedProviderConfig(): ProviderConfig? {
        return ProviderManager.getInstance().getMainProviderConfig()
    }

    private fun buildUnifiedLlmClient(): com.promenar.infinity.data.remote.UnifiedLlmClient? {
        val summary = ProviderManager.getInstance().getProviderSummary("default") ?: return null
        if (!summary.hasApiKey && !summary.hasVertexCredentials && summary.protocolType !is ProtocolType.Local) return null
        return com.promenar.infinity.data.remote.UnifiedLlmClient(
            providerConfigResolver = { buildUnifiedProviderConfig() },
        ).withDiagnosticRoute("default")
    }

    private fun buildUnifiedProviderConfig(): com.promenar.infinity.data.remote.UnifiedProviderConfig? {
        val config = getSavedProviderConfig() ?: return null
        if (config.protocolType is ProtocolType.Local && !localInferenceRuntimeGate.isAvailable) return null
        if (config.apiKey.isBlank() && config.vertexServiceAccountJson.isBlank() && config.protocolType !is ProtocolType.Local) return null
        val vertexProjectId = if (config.protocolType is ProtocolType.Google_VertexAI) {
            try {
                VertexCredentialParser.parse(config.vertexServiceAccountJson).projectId
            } catch (_: VertexCredentialException) {
                return null
            }
        } else {
            ""
        }
        return com.promenar.infinity.data.remote.UnifiedProviderConfig(
            protocolType = config.protocolType,
            baseUrl = config.baseUrl,
            apiKey = config.apiKey,
            defaultModel = config.model,
            serviceAccountJson = config.vertexServiceAccountJson,
            projectId = vertexProjectId,
            location = VERTEX_DEFAULT_LOCATION,
            useBuiltInProxy = config.useBuiltInProxy,
            providerId = "default",
        )
    }

    private fun buildCredentialResolvingProvider(): LlmProvider {
        localProviderOverride?.let {
            return if (localInferenceRuntimeGate.isAvailable) {
                generationLocalProviders.create(it)
            } else {
                buildUnavailableLocalPlaceholderProvider()
            }
        }
        val summary = ProviderManager.getInstance().getProviderSummary("default")
        if (summary?.protocolType is ProtocolType.Local) {
            return if (localInferenceRuntimeGate.isAvailable) {
                generationLocalProviders.create(summary.model)
            } else {
                buildUnavailableLocalPlaceholderProvider()
            }
        }
        val protocolType = summary?.protocolType ?: ProtocolType.OpenAI_ChatCompletions
        return LlmProvider.resolving(protocolType) { buildProviderFromPrefs().protocol }
    }

    private fun buildProviderFromPrefs(): LlmProvider {
        val config = getSavedProviderConfig()
        return if (config != null && (
                config.apiKey.isNotBlank() ||
                    config.vertexServiceAccountJson.isNotBlank() ||
                    config.protocolType is ProtocolType.Local
                )) {
            if (config.protocolType is ProtocolType.Local) {
                if (localInferenceRuntimeGate.isAvailable) {
                    generationLocalProviders.create(config.model)
                } else {
                    buildUnavailableLocalPlaceholderProvider()
                }
            } else if (config.protocolType is ProtocolType.Google_VertexAI) {
                val credential = VertexCredentialParser.parse(config.vertexServiceAccountJson)
                LlmProvider.builder()
                    .protocolType(config.protocolType)
                    .baseUrl(config.baseUrl)
                    .serviceAccountJson(config.vertexServiceAccountJson)
                    .projectId(credential.projectId)
                    .location(VERTEX_DEFAULT_LOCATION)
                    .useBuiltInProxy(config.useBuiltInProxy, "default")
                    .model(config.model)
                    .build()
            } else {
                LlmProvider.builder()
                    .protocolType(config.protocolType)
                    .baseUrl(config.baseUrl)
                    .apiKey(config.apiKey)
                    .useBuiltInProxy(config.useBuiltInProxy, "default")
                    .model(config.model)
                    .build()
            }
        } else {
            buildUnavailableLocalPlaceholderProvider()
        }
    }

    /** 仅供旧版依赖持有可取消的 Provider；实际生成会先由 ProviderRequestRouter 返回明确错误。 */
    private fun buildUnavailableLocalPlaceholderProvider(): LlmProvider =
        LlmProvider.builder()
            .protocolType(ProtocolType.OpenAI_ChatCompletions)
            .baseUrl("")
            .apiKey("")
            .model("")
            .build()

    private fun readSecret(id: SecretId): String =
        secretStore.get(id)?.toString(Charsets.UTF_8)?.trim().orEmpty()

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        trimLocalInferenceCaches()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL,
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> trimLocalInferenceCaches()
        }
    }

    private fun trimLocalInferenceCaches() {
        // 能力不可用的发行变体不能在此触发引擎工厂。
        localInferenceRuntimeGate.createIfAvailable { localInferenceEngine }?.let { engine ->
            startupScope.launch(Dispatchers.IO) {
                engine.unloadModel(SlotType.RERANK)
                engine.unloadModel(SlotType.EMBEDDING)
            }
        }
    }

    // ProviderConfig 已迁移至 data/model/ProviderModels.kt

    /** 内置 git 的 HTTPS 凭据在 SecretStore 中；用户选择密钥备份时一并保存。 */
    val gitCredentialStore: com.promenar.infinity.data.git.remote.GitCredentialStore by lazy {
        com.promenar.infinity.data.git.remote.SecretGitCredentialStore(secretStore)
    }

    /** 按会话把工作区虚拟路径解析为图片、视频、音频等媒体，供会话渲染、播放与模型查看。 */
    val workspaceMediaResolver: com.promenar.infinity.domain.media.WorkspaceMediaResolver by lazy {
        com.promenar.infinity.data.media.DefaultWorkspaceMedia(
            this, sessionRepository, workspaceRepository, externalFolderManager,
            sessionWorkspaceResolver::resolve, pendingDocumentIndexCoordinator,
            userSkillsDirectory = skillCatalog.userRoot,
            modeFor = sessionRunModes::modeFor,
            linuxFiles = linux.files,
            directoryBackend = sessionWorkspaceResolver::backend,
            builtinRealPaths = true,
        )
    }

    /** 把生图、MCP、下载等来源的媒体写入会话工作区。 */
    val workspaceMediaStore: com.promenar.infinity.domain.media.WorkspaceMediaStore by lazy {
        workspaceMediaResolver as com.promenar.infinity.domain.media.WorkspaceMediaStore
    }

    /** 为 ComfyUI 工作流按会话工作区或已启用技能虚拟目录安全暂存整个目录树（保留相对层级、上限 256 文件 / 512 MiB）。 */
    private suspend fun stageComfyWorkspaceDirectory(
        sessionId: String,
        virtualDirPath: String,
        destDir: java.io.File,
    ): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val trimmed = virtualDirPath.trim().trimEnd('/')
        if (trimmed.isEmpty() || "://" in trimmed) return@withContext false

        val userSkillsCanonical = runCatching { skillCatalog.userRoot.canonicalPath }.getOrDefault(skillCatalog.userRoot.absolutePath).trimEnd('/')
        val appDataCanonical = runCatching { (filesDir.parentFile ?: java.io.File(applicationInfo.dataDir)).canonicalPath }
            .getOrDefault((filesDir.parentFile ?: java.io.File(applicationInfo.dataDir)).absolutePath)
            .trimEnd('/')
        val normalizedInput = com.promenar.infinity.data.workspace.BuiltinRealPathPaths.canonicalizeAppDataAlias(
            trimmed, appDataCanonical, (filesDir.parentFile ?: java.io.File(applicationInfo.dataDir)).absolutePath,
        )
        val skillSubPath = when {
            trimmed.startsWith("/mnt/skills/") -> trimmed.removePrefix("/mnt/skills/")
            trimmed.startsWith("/skills/") -> trimmed.removePrefix("/skills/")
            normalizedInput.startsWith("$userSkillsCanonical/") -> normalizedInput.removePrefix("$userSkillsCanonical/")
            else -> null
        }
        val sourcePair: Pair<java.io.File, java.io.File>? = if (skillSubPath != null) {
            val skillName = skillSubPath.substringBefore('/').takeIf { it.isNotBlank() } ?: return@withContext false
            val relRaw = skillSubPath.substringAfter('/', "")
            val userSkill = skillCatalog.scan(null).user.firstOrNull { it.name == skillName } ?: return@withContext false
            if (userSkill.status != com.promenar.infinity.data.skills.SkillStatus.ENABLED) return@withContext false
            val root = java.io.File(skillCatalog.userRoot, skillName).canonicalFile
            val target = if (relRaw.isBlank()) root else java.io.File(root, relRaw).canonicalFile
            val prefix = root.path.trimEnd(java.io.File.separatorChar) + java.io.File.separatorChar
            if (target != root && !target.path.startsWith(prefix)) return@withContext false
            root to target
        } else {
            val workspaceDir = sessionWorkspaceResolver.resolve(sessionId) as? com.promenar.infinity.data.workspace.SessionWorkspace.Directory
                ?: return@withContext false
            val root = workspaceDir.root.canonicalFile
            val rootPath = root.path.trimEnd('/')
            val rel = when {
                trimmed == "/workspace" || normalizedInput == rootPath -> ""
                trimmed.startsWith("/workspace/") -> trimmed.removePrefix("/workspace/")
                normalizedInput.startsWith("$rootPath/") -> normalizedInput.removePrefix("$rootPath/")
                trimmed.startsWith("/") -> trimmed.removePrefix("/")
                else -> trimmed
            }
            if (rel.split('/').any { it == ".." }) return@withContext false
            val target = if (rel.isBlank()) root else java.io.File(root, rel).canonicalFile
            val prefix = root.path.trimEnd(java.io.File.separatorChar) + java.io.File.separatorChar
            if (target != root && !target.path.startsWith(prefix)) return@withContext false
            root to target
        }
        val (boundaryRoot, sourceDir) = sourcePair ?: return@withContext false
        if (!sourceDir.isDirectory) return@withContext false

        val boundaryPrefix = boundaryRoot.path.trimEnd(java.io.File.separatorChar) + java.io.File.separatorChar
        val basePath = sourceDir.toPath()
        var filesCopied = 0
        var bytesCopied = 0L
        destDir.mkdirs()
        sourceDir.walkTopDown().maxDepth(4).forEach { file ->
            if (file == sourceDir || file.isDirectory) return@forEach
            val name = file.name
            if (name == ".git" || name == "__pycache__" || name.endsWith(".pyc")) return@forEach
            val canon = runCatching { file.canonicalFile }.getOrNull() ?: return@forEach
            if (canon != boundaryRoot && !canon.path.startsWith(boundaryPrefix)) return@forEach
            val rel = runCatching { basePath.relativize(file.toPath()).toString() }.getOrNull() ?: return@forEach
            if (rel.startsWith("..") || filesCopied >= 256) return@forEach
            val size = canon.length()
            if (bytesCopied + size > 512L * 1024L * 1024L) return@forEach
            val out = java.io.File(destDir, rel)
            out.parentFile?.mkdirs()
            canon.copyTo(out, overwrite = true)
            filesCopied++
            bytesCopied += size
        }
        true
    }

    /** 为 `comfy_save_submitter` 按会话工作区虚拟路径或已启用用户技能路径读取提交器脚本及配套模块（上限 4 MiB）。 */
    private suspend fun readComfyWorkspaceFile(sessionId: String, path: String): ByteArray? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val trimmed = path.trim()
            if (trimmed.isEmpty()) return@withContext null
            require("://" !in trimmed) { "$trimmed：不接受外部 URI，请使用工作区文件路径" }
            val skillSubPath = when {
                trimmed.startsWith("/mnt/skills/") -> trimmed.removePrefix("/mnt/skills/")
                trimmed.startsWith("/skills/") -> trimmed.removePrefix("/skills/")
                else -> null
            }
            if (skillSubPath != null) {
                val skillName = skillSubPath.substringBefore('/').takeIf { it.isNotBlank() } ?: return@withContext null
                val relRaw = skillSubPath.substringAfter('/', "")
                if (relRaw.isBlank()) return@withContext null
                val rel = com.promenar.infinity.data.skills.AgentSkillStore.normalizeRelativePath(relRaw)
                val userSkill = skillCatalog.scan(null).user.firstOrNull { it.name == skillName }
                    ?: return@withContext null
                require(userSkill.status == com.promenar.infinity.data.skills.SkillStatus.ENABLED) {
                    "用户技能 $skillName 未启用（${userSkill.status}），无法作为提交器源码读取"
                }
                if (rel != com.promenar.infinity.data.skills.AgentSkillStore.SKILL_FILE && rel !in userSkill.files) {
                    return@withContext null
                }
                val skillRoot = java.io.File(skillCatalog.userRoot, skillName).canonicalFile
                val targetFile = safeComfySkillChild(skillRoot, rel) ?: return@withContext null
                require(targetFile.length() <= 4L * 1024 * 1024) { "技能文件超过 4 MiB 读取上限：$trimmed" }
                return@withContext targetFile.readBytes()
            }
            val direct = workspaceMediaResolver.resolve(sessionId, trimmed)
            val resolved = if (direct is com.promenar.infinity.domain.media.MediaResolution.Available) {
                direct
            } else if (!trimmed.startsWith('/')) {
                val mapped = runCatching { workspaceMediaResolver.productionPath(sessionId, trimmed) }
                    .getOrNull()?.takeIf { it != trimmed }
                if (mapped != null) workspaceMediaResolver.resolve(sessionId, mapped) else direct
            } else {
                direct
            }
            val available = resolved as? com.promenar.infinity.domain.media.MediaResolution.Available
                ?: return@withContext null
            val maxBytes = 4 * 1024 * 1024
            val buffer = ByteArray(16 * 1024)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            workspaceMediaResolver.open(available).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) { "工作区脚本或配套文件超过 4 MiB 读取上限：$trimmed" }
                    out.write(buffer, 0, read)
                }
            }
            out.toByteArray()
        }

    /** 直接从已启用用户/项目技能包按包内相对路径零改写导入提交器与配套目录。 */
    private suspend fun importComfySkillSubmitter(
        sessionId: String,
        skillName: String,
        entryPath: String,
        includePaths: List<String>,
    ): com.promenar.infinity.ui.chat.manager.skills.SubmitterImportedBundle =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val cleanSkill = skillName.trim()
            val workspaceDir = sessionWorkspaceResolver.resolve(sessionId) as? com.promenar.infinity.data.workspace.SessionWorkspace.Directory
            val skillWorkspace = workspaceDir?.let { com.promenar.infinity.data.skills.SkillWorkspace(it.workspace.id, it.root) }
            val candidates = skillCatalog.scan(skillWorkspace).skills
                .filter { it.name == cleanSkill && it.scope != com.promenar.infinity.data.skills.SkillScope.BUILTIN }
            if (candidates.isEmpty()) {
                throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("未找到用户或项目技能：$cleanSkill")
            }
            val enabled = candidates.filter { it.status == com.promenar.infinity.data.skills.SkillStatus.ENABLED }
            if (enabled.isEmpty()) {
                val statuses = candidates.joinToString("、") { "${it.virtualDir}(${it.status})" }
                throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("技能 $cleanSkill 尚未启用或待信任：$statuses")
            }
            if (enabled.size > 1) {
                throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("存在多个同名已启用技能 $cleanSkill（用户级与项目级），请确认")
            }
            val skill = enabled.single()
            val skillRoot = when (skill.scope) {
                com.promenar.infinity.data.skills.SkillScope.USER -> java.io.File(skillCatalog.userRoot, skill.name)
                com.promenar.infinity.data.skills.SkillScope.PROJECT -> java.io.File(requireNotNull(workspaceDir).root, ".agents/skills/${skill.name}")
                com.promenar.infinity.data.skills.SkillScope.BUILTIN -> throw IllegalStateException()
            }.canonicalFile
            val normalizedEntry = try {
                com.promenar.infinity.data.skills.AgentSkillStore.normalizeRelativePath(entryPath.trim().trimStart('/'))
            } catch (_: Exception) {
                throw IllegalArgumentException("skill_import.entry_path 无效：$entryPath")
            }
            require(normalizedEntry.endsWith(".py")) { "skill_import.entry_path 必须是 .py 脚本：$normalizedEntry" }
            if (normalizedEntry !in skill.files) {
                throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("技能 ${skill.name} 中不存在入口脚本：$normalizedEntry")
            }
            fun isPythonOrSystemCache(rel: String): Boolean =
                rel.split('/').any { it == "__pycache__" || it == ".git" } ||
                    rel.endsWith(".pyc") || rel.substringAfterLast('/') == ".DS_Store"
            fun isDefaultSupportFile(rel: String): Boolean {
                if (isPythonOrSystemCache(rel)) return false
                val baseName = rel.substringAfterLast('/')
                if (baseName.startsWith("skill-icon.")) return false
                val topDir = rel.substringBefore('/', "")
                if (topDir in setOf("agents", "eval", "references") || rel == "SKILL.md") return false
                val entryDir = normalizedEntry.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }
                return (entryDir != null && rel.startsWith("$entryDir/")) ||
                    rel.startsWith("assets/") ||
                    (entryDir == null && '/' !in rel)
            }
            val selected = if (includePaths.isEmpty()) {
                skill.files.filter { it != normalizedEntry && isDefaultSupportFile(it) }
            } else {
                val chosen = linkedSetOf<String>()
                includePaths.forEach { rawPat ->
                    val cleanedPat = rawPat.trim().trim('/').takeIf { it.isNotEmpty() }
                        ?: throw IllegalArgumentException("skill_import.include_paths 不能包含空路径")
                    val pat = com.promenar.infinity.data.skills.AgentSkillStore.normalizeRelativePath(cleanedPat)
                    val matched = skill.files.filter { rel ->
                        rel != normalizedEntry && !isPythonOrSystemCache(rel) && (rel == pat || rel.startsWith("$pat/"))
                    }
                    if (matched.isEmpty()) {
                        throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("技能 ${skill.name} 中未找到 include_paths：$rawPat")
                    }
                    chosen += matched
                }
                chosen.toList()
            }
            require(selected.size <= 128) { "技能包导入的配套文件超过 128 个，请用 include_paths 缩小范围" }
            val entryFile = safeComfySkillChild(skillRoot, normalizedEntry)
                ?: throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("入口脚本不可读或存在符号链接：$normalizedEntry")
            require(entryFile.length() <= 512L * 1024) { "提交器主脚本超过 512 KiB 上限：$normalizedEntry" }
            val entryText = entryFile.readBytes().toString(Charsets.UTF_8)
            val supportMap = linkedMapOf<String, ByteArray>()
            var totalSupport = 0L
            for (rel in selected.sorted()) {
                val f = safeComfySkillChild(skillRoot, rel)
                    ?: throw com.promenar.infinity.data.mediagen.comfy.ComfyFailure("配套文件不可读或存在符号链接：$rel")
                val size = f.length()
                totalSupport += size
                require(totalSupport <= 8L * 1024 * 1024) { "技能包导入的配套文件总大小超过 8 MiB，请用 include_paths 指定子目录" }
                supportMap[rel] = f.readBytes()
            }
            com.promenar.infinity.ui.chat.manager.skills.SubmitterImportedBundle(
                entryFileName = normalizedEntry,
                sourceText = entryText,
                supportFiles = supportMap,
            )
        }

    private fun safeComfySkillChild(skillRoot: java.io.File, relativePath: String): java.io.File? {
        if (java.nio.file.Files.isSymbolicLink(skillRoot.toPath())) return null
        val rootCanonical = skillRoot.canonicalFile
        var current = rootCanonical.toPath()
        for (segment in relativePath.split('/')) {
            current = current.resolve(segment)
            if (java.nio.file.Files.isSymbolicLink(current)) return null
        }
        val file = current.toFile().canonicalFile
        val rootPrefix = rootCanonical.path.trimEnd(java.io.File.separatorChar) + java.io.File.separatorChar
        if (!file.path.startsWith(rootPrefix) || !file.isFile) return null
        return file
    }

    /** 媒体下载与内置 git 一样使用 tailnet 分流；逐跳策略和流量上限由下载器控制。 */
    val workspaceMediaDownloader: com.promenar.infinity.data.media.download.WorkspaceMediaDownloader by lazy {
        com.promenar.infinity.data.media.download.WorkspaceMediaDownloader(
            client = gitRemoteHttpClient,
            policy = com.promenar.infinity.domain.media.MediaFetchUrlPolicy(tailnetManager::isTailnetHost),
            tailnetConnected = { tailnetManager.state.value.phase == com.promenar.infinity.data.tailnet.TailnetPhase.RUNNING },
            networkPolicy = agentNetworkPolicy,
            tailnetRouting = tailnetManager,
        )
    }

    /** 媒体、网页抓取等复用的客户端，按既有 Tailscale 和系统代理规则分流。 */
    val gitRemoteHttpClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .proxySelector(tailnetManager.proxySelector)
            .proxyAuthenticator(tailnetManager.proxyAuthenticator)
            .addNetworkInterceptor(tailnetManager.proxyAuthInterceptor)
            .build()
    }

    internal val gitHttpsOutboundClient: okhttp3.OkHttpClient by lazy {
        com.promenar.infinity.data.git.remote.GitRemoteHttpClient.create(tailnetManager, builtInProxyManager)
    }

    val gitHubDeviceLogin: com.promenar.infinity.data.git.remote.GitHubDeviceLogin by lazy {
        com.promenar.infinity.data.git.remote.OAuthDeviceLogin(
            BuildConfig.GITHUB_OAUTH_CLIENT_ID,
            gitHttpsOutboundClient,
            com.promenar.infinity.data.git.remote.LazyGitCredentialStore { gitCredentialStore },
        )
    }

    /**
     * 内置 git 的远端认证代理（HTTPS 凭据注入 + SSH 桥），由内置执行后端按命令签发 nonce。
     * 装配可能发生在主线程：凭据存储与 SshRuntime 都延迟到首次使用（在 IO 线程）再创建。
     */
    val gitRemoteBroker: com.promenar.infinity.data.git.remote.GitRemoteBroker by lazy {
        val nonces = com.promenar.infinity.data.git.remote.GitNonceRegistry()
        val credentials = com.promenar.infinity.data.git.remote.LazyGitCredentialStore { gitCredentialStore }
        com.promenar.infinity.data.git.remote.GitRemoteBroker(
            credentials = credentials,
            nonces = nonces,
            proxy = com.promenar.infinity.data.git.remote.GitCredentialProxy(credentials, nonces, gitHttpsOutboundClient),
            githubApi = com.promenar.infinity.data.git.remote.GitHubApiProxy(
                com.promenar.infinity.data.linux.LinuxGhConfig.directory(cacheDir),
                com.promenar.infinity.data.git.remote.GitHubApiForwarder(credentials, nonces, gitHttpsOutboundClient),
            ),
            sshBridge = com.promenar.infinity.data.git.remote.GitSshBridge(
                nonces = nonces,
                hosts = { com.promenar.infinity.data.git.remote.currentSshHosts(sshHostStore) },
                executor = { host, command, environment, stdin, stdout, stderr, started ->
                    com.promenar.infinity.data.git.remote.sshRuntimeGitExecutor(sshRuntime)
                        .execute(host, command, environment, stdin, stdout, stderr, started)
                },
            ),
        )
    }
}
