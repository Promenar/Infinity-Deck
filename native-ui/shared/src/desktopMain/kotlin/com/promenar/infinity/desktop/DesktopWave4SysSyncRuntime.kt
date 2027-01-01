package com.promenar.infinity.desktop

import com.promenar.infinity.background.schedule.DesktopScheduleBackend
import com.promenar.infinity.background.schedule.ScheduledTaskCallbacks
import com.promenar.infinity.data.backup.BackupRuntime
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.backup.DefaultBackupPackageCodec
import com.promenar.infinity.data.backup.DesktopRestoreFileOps
import com.promenar.infinity.data.backup.DesktopRestoreJournalAuthenticator
import com.promenar.infinity.data.backup.DesktopStreamingPendingRestoreFile
import com.promenar.infinity.data.backup.DesktopTransactionalBackupPreferenceStore
import com.promenar.infinity.data.backup.DesktopTransactionalBackupSecretStore
import com.promenar.infinity.data.backup.PendingRestoreFileStore
import com.promenar.infinity.data.backup.RoomBackupDataSource
import com.promenar.infinity.data.backup.appBackupSourceBases
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.network.DesktopPublicNetworkMonitor
import com.promenar.infinity.data.network.PublicNetworkStatus
import com.promenar.infinity.data.remote.mcp.DesktopStdioMcpPool
import com.promenar.infinity.data.remote.mcp.McpClient
import com.promenar.infinity.data.remote.mcp.McpConnectionSettings
import com.promenar.infinity.domain.ports.McpClientPort
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.remote.webdav.createDefaultWebDavOkHttpClient
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.data.repository.SkillRepository
import com.promenar.infinity.data.schedule.DefaultScheduledTaskController
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.skills.BuiltinSkillCatalog
import com.promenar.infinity.data.skills.FileSkillCatalog
import com.promenar.infinity.data.skills.store.SkillChannel
import com.promenar.infinity.data.skills.store.SkillStoreRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.sync.engine.RepositorySyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncSessionController
import com.promenar.infinity.data.sync.realtime.DefaultRealtimeSyncCoordinator
import com.promenar.infinity.data.sync.realtime.DesktopRealtimeTransport
import com.promenar.infinity.data.sync.realtime.LegacyRealtimeSessionRootRepair
import com.promenar.infinity.data.sync.realtime.discovery.JmDnsPeerDiscovery
import com.promenar.infinity.data.sync.realtime.resolvePrivateRealtimeOwnerRoot
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.data.sync.transport.DesktopSyncLanProvider
import com.promenar.infinity.data.sync.transport.SyncHotspotFactory
import com.promenar.infinity.data.update.AppUpdateChecker
import com.promenar.infinity.data.update.createAppUpdateClient
import com.promenar.infinity.distribution.AppBuildInfo
import com.promenar.infinity.domain.ports.SkillCatalogPort
import com.promenar.infinity.domain.trigger.SystemTurnDispatcher
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.PlatformPaths
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 桌面应用图可独立接入的系统服务。数据库与密钥库由宿主持有。 */
internal class DesktopWave4SysSyncRuntime private constructor(
    private val paths: PlatformPaths,
    database: InfinityDatabase,
    preferences: DesktopKeyValueStoreFactory,
    secrets: SecretStore,
    assets: PlatformAssets,
    dispatcher: SystemTurnDispatcher,
    private val beforeRestore: suspend () -> Unit,
    private val afterRestore: suspend () -> Unit,
    private val onRestoreSettled: suspend () -> Unit,
    lan: DesktopSyncLanProvider,
    avatarRoot: File,
    portraitRoot: File,
    includePetAuthoring: Boolean,
    deviceName: String,
    clock: () -> Long,
    embeddingSpaceKey: () -> String?,
    onRemoteSessionDeleted: (suspend (String) -> Unit)?,
    private val enableSkillStoreAutoCheck: Boolean,
) : AutoCloseable {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private val closed = AtomicBoolean()
    private val restoring = AtomicBoolean()
    private val restoreMutex = Mutex()
    private val settings = preferences.open("infinity_settings")
    private val networkLock = Any()
    private var networkClosed = false
    private val network = lazy {
        HttpClient(OkHttp) {
            followRedirects = false
            expectSuccess = false
        }
    }
    private val dav = lazy {
        val engine = OkHttp.create { preconfigured = createDefaultWebDavOkHttpClient() }
        try {
            engine to KtorWebDavBackupClient(engine)
        } catch (failure: Throwable) {
            engine.close()
            throw failure
        }
    }
    private val updateHttp = lazy { createAppUpdateClient() }

    val mcpConnectionSettings = McpConnectionSettings(settings, secrets, allowStdio = true)
    private val stdioMcpPool = DesktopStdioMcpPool()

    fun mcpClient(serverUrl: String, serverId: String? = null, isCurrent: () -> Boolean = { true }): McpClient =
        synchronized(networkLock) {
            check(!closed.get())
            McpClient(network.value, serverUrl, mcpConnectionSettings, serverId) {
                !closed.get() && !restoring.get() && backupRuntime.isWriterGateOpen && isCurrent()
            }
        }

    fun mcpClientFor(
        type: String,
        serverUrl: String,
        serverId: String? = null,
        isCurrent: () -> Boolean = { true },
    ): McpClientPort = synchronized(networkLock) {
        check(!closed.get())
        val activeCheck = {
            !closed.get() && !restoring.get() && backupRuntime.isWriterGateOpen && isCurrent()
        }
        if (type.equals("stdio", ignoreCase = true)) {
            stdioMcpPool.clientFor(serverUrl, serverId, activeCheck)
        } else {
            McpClient(network.value, serverUrl, mcpConnectionSettings, serverId, activeCheck)
        }
    }

    fun invalidateStdioMcpServer(serverId: String) {
        stdioMcpPool.invalidateServer(serverId)
    }

    val fileSkillCatalog = FileSkillCatalog(paths.filesDir.resolve("agent_skills"), settings, paths.noBackupFilesDir.resolve("skill_state"))
    val builtinSkillCatalog = BuiltinSkillCatalog(fileSkillCatalog, assets, includePetAuthoring = includePetAuthoring)
    val skillCatalog = builtinSkillCatalog
    val skillRepository = SkillRepository(database.skillDao())
    val skillCatalogPort: SkillCatalogPort get() = skillRepository
    private val store = lazy {
        SkillStoreRepository(
            network.value, skillCatalog, settings, paths.cacheDir.resolve("skill_store"),
            SkillChannel.SIDELOAD, AppBuildInfo.versionCode, clock = clock,
        )
    }
    val skillStoreRepository: SkillStoreRepository get() = synchronized(networkLock) {
        check(!closed.get())
        store.value
    }
    private var skillStoreWork: Job? = null

    internal fun startSkillStoreWork() {
        if (closed.get() || !backupRuntime.isWriterGateOpen || skillStoreWork?.isActive == true) return
        skillStoreWork = scope.launch {
            val online = if (enableSkillStoreAutoCheck) {
                DesktopPublicNetworkMonitor(this).status.map { it != PublicNetworkStatus.OFFLINE }
            } else flowOf(false)
            monitorDesktopSkillStore(
                revisions = skillCatalog.revision,
                online = online,
                maybeAutoCheck = { skillStoreRepository.maybeAutoCheck() },
                rescan = { skillStoreRepository.rescan() },
            )
        }
    }

    private suspend fun pauseSkillStoreWork() {
        skillStoreWork?.cancelAndJoin()
        skillStoreWork = null
    }

    private val updater = lazy { AppUpdateChecker(updateHttp.value) }
    val appUpdateChecker: AppUpdateChecker get() = synchronized(networkLock) {
        check(!closed.get())
        updater.value
    }
    val webDavBackupClient: KtorWebDavBackupClient get() = synchronized(networkLock) {
        check(!closed.get())
        dav.value.second
    }

    private val restoreBase = paths.noBackupFilesDir.resolve("backup-restore-runtime-v1").apply { Files.createDirectories(toPath()) }
    private val spool = paths.cacheDir.resolve("backup-stream-v3").toPath()
    private val syncTemp = paths.noBackupFilesDir.resolve(SyncSessionController.DIRECTORY).toPath()
    private val codec = DefaultBackupPackageCodec()
    private val pending = DesktopStreamingPendingRestoreFile(
        paths.noBackupFilesDir.resolve(PendingRestoreFileStore.FILE_NAME), secrets,
    )
    private val dataSource = RoomBackupDataSource(
        database = database,
        preferences = DesktopTransactionalBackupPreferenceStore(preferences, paths),
        secrets = DesktopTransactionalBackupSecretStore(secrets, preferences, restoreBase.resolve("secret-staging")),
        trustedSourceBases = buildSet {
            addAll(appBackupSourceBases(paths.filesDir.apply { Files.createDirectories(toPath()) }))
            add(paths.workspacesDir.apply { Files.createDirectories(toPath()) }.toPath())
        },
        trustedRestoreBase = restoreBase.toPath(),
        appVersion = AppBuildInfo.versionName,
        configurationRevision = ProviderConfigurationRevision::current,
        journalAuthenticator = DesktopRestoreJournalAuthenticator(secrets),
        restoreFileOperations = DesktopRestoreFileOps,
        userSkillsRoot = fileSkillCatalog.userRoot.toPath(),
        avatarRoot = avatarRoot.toPath(),
        embeddingSpaceKey = embeddingSpaceKey,
        portraitRoot = portraitRoot.toPath(),
        recordingsRoot = paths.recordingsDir.toPath(),
    )
    val backupRuntime = BackupRuntime(dataSource, pending, codec, spool, syncTemp, beforeOpeningWriters = {
        LegacyRealtimeSessionRootRepair(
            database,
            listOf(paths.workspacesDir.toPath()),
            localDeviceId = { RealtimeIdentityManager(secrets).existingLocalDeviceId() },
        ).recover()
    })
    private val realtimeOwner = lazy {
        val transport = DesktopRealtimeTransport()
        val discovery = JmDnsPeerDiscovery(transport.paths)
        try {
            DefaultRealtimeSyncCoordinator(
                database = database,
                preferences = preferences,
                secretStore = secrets,
                transport = transport,
                discovery = discovery,
                casRoot = paths.noBackupFilesDir.resolve("realtime-sync-cas").toPath(),
                ownerRootResolver = { resolvePrivateRealtimeOwnerRoot(paths.workspacesDir.toPath(), it) },
                deviceName = runCatching { InetAddress.getLocalHost().hostName.substringBefore(".local") }
                    .getOrNull()?.takeIf { it.isNotBlank() } ?: deviceName,
                platform = "macOS",
                onDiagnosticEvent = AppDiagnostics::record,
                refreshPaths = transport::refreshPaths,
                clockMillis = clock,
                canStart = { !closed.get() && !restoring.get() && backupRuntime.isWriterGateOpen },
                onRemoteSessionDeleted = onRemoteSessionDeleted,
            )
        } catch (failure: Throwable) {
            runCatching { discovery.close() }
            runCatching { transport.close() }
            throw failure
        }
    }
    val realtimeSyncCoordinator: DefaultRealtimeSyncCoordinator by realtimeOwner
    private var realtimeWork: Job? = null

    internal fun startRealtimeWork() {
        if (closed.get() || !backupRuntime.isWriterGateOpen || realtimeWork?.isActive == true) return
        realtimeWork = scope.launch {
            runDesktopRealtimeWork(
                start = { realtimeSyncCoordinator.start() },
                refreshPaths = { realtimeSyncCoordinator.refreshNetworkPaths(false) },
                reportFailure = { action, code ->
                    AppDiagnostics.record("realtime_sync.event", mapOf(
                        "action" to action, "outcome" to "失败", "errorCode" to code,
                    ))
                },
            )
        }
    }

    private suspend fun pauseRealtimeWork() {
        realtimeWork?.cancelAndJoin()
        realtimeWork = null
        if (realtimeOwner.isInitialized()) realtimeSyncCoordinator.stop()
    }
    private val repository = lazy { BackupRepository(dataSource, codec, webDavBackupClient, pending, clock, spool) }
    val backupRepository: BackupRepository get() = synchronized(networkLock) {
        check(!closed.get())
        repository.value
    }
    private val scheduleBackend = DesktopScheduleBackend(scope, clock, ::fireSchedule)
    val scheduledTaskController = DefaultScheduledTaskController(
        database, dispatcher, scheduleBackend, clock = clock,
        requireHostWritable = {
            requireWritable()
        },
    )
    private val scheduleCallbacks = ScheduledTaskCallbacks(
        controller = { scheduledTaskController },
        isRestoreBlocking = { closed.get() || restoring.get() || !backupRuntime.isWriterGateOpen },
    )
    val syncSessionController = SyncSessionController(
        scope = scope,
        root = syncTemp,
        packages = RepositorySyncPackageStore(lazy { backupRepository }),
        lan = lan,
        hotspots = SyncHotspotFactory { error("桌面同步使用局域网") },
        deviceName = deviceName,
        canStart = { !closed.get() && !restoring.get() && backupRuntime.isWriterGateOpen },
        restart = ::applyPendingRestore,
        supportsHotspot = false,
    )

    internal fun requireWritable() {
        check(!closed.get() && !restoring.get()) { "桌面数据暂不可写" }
        backupRuntime.requireWriterGate()
    }

    internal suspend fun <T> withWritableOperation(operation: suspend () -> T): T = restoreMutex.withLock {
        requireWritable()
        operation()
    }

    internal suspend fun startSchedules() {
        requireWritable()
        scheduledTaskController.initialize()
    }

    private suspend fun fireSchedule(id: String) {
        scheduleCallbacks.fire(id, background = false)
    }

    /** 应用已授权的本地或 WebDAV 备份，并在重载后恢复排期。 */
    suspend fun applyPendingRestore() = restoreMutex.withLock {
        check(!closed.get())
        restoring.set(true)
        var failure: Throwable? = null
        try {
            pauseSkillStoreWork()
            scheduleBackend.pauseAndDrain()
            scheduledTaskController.awaitMutationDrain()
            pauseRealtimeWork()
            beforeRestore()
            backupRuntime.applyPendingInProcess {
                skillCatalog.scan(null)
                afterRestore()
            }
        } catch (error: Throwable) {
            failure = error
            throw error
        } finally {
            withContext(NonCancellable) {
                restoring.set(false)
                if (!closed.get() && backupRuntime.isWriterGateOpen) {
                    try {
                        startSkillStoreWork()
                        startRealtimeWork()
                        onRestoreSettled()
                        scheduleBackend.resumeTimers()
                        scheduledTaskController.initialize()
                    } catch (error: Throwable) {
                        val original = failure
                        if (original == null) throw error
                        if (original !== error) original.addSuppressed(error)
                    }
                }
            }
        }
    }

    override fun close() = runBlocking(Dispatchers.IO) { shutdown() }

    internal suspend fun stopWork() = closeDesktopResources(
        {
            if (closed.compareAndSet(false, true)) {
                closeDesktopResources({ scheduleBackend.close() }, { syncSessionController.close() }, { job.cancel() })
            }
        },
        { job.join() },
        { restoreMutex.withLock { if (realtimeOwner.isInitialized()) realtimeSyncCoordinator.close() } },
    )

    internal fun closeNetwork() = synchronized(networkLock) {
        if (networkClosed) return@synchronized
        networkClosed = true
        closeDesktopResourcesImmediately(
            {
                if (dav.isInitialized()) {
                    val (engine, client) = dav.value
                    closeDesktopResourcesImmediately({ client.close() }, { engine.close() })
                }
            },
            { stdioMcpPool.close() },
            { if (network.isInitialized()) network.value.close() },
            {
                if (updateHttp.isInitialized()) {
                    updateHttp.value.dispatcher.cancelAll()
                    updateHttp.value.connectionPool.evictAll()
                    updateHttp.value.dispatcher.executorService.shutdown()
                }
            },
        )
    }

    /** 宿主关闭数据库前等待回调与事务清理结束。 */
    suspend fun shutdown() = closeDesktopResources({ stopWork() }, { closeNetwork() })

    companion object {
        suspend fun open(
            paths: PlatformPaths,
            database: InfinityDatabase,
            secrets: SecretStore,
            dispatcher: SystemTurnDispatcher,
            preferences: DesktopKeyValueStoreFactory = DesktopKeyValueStoreFactory(paths.prefsDir),
            assets: PlatformAssets = DesktopPlatformAssets(),
            deviceName: String = "Infinity Deck Desktop",
            clock: () -> Long = System::currentTimeMillis,
            embeddingSpaceKey: () -> String? = { null },
            afterRestore: suspend () -> Unit = {},
            beforeRestore: suspend () -> Unit = {},
            onRestoreSettled: suspend () -> Unit = {},
            startSchedules: Boolean = true,
            lan: DesktopSyncLanProvider = DesktopSyncLanProvider(),
            avatarRoot: File = paths.filesDir.resolve("avatars"),
            portraitRoot: File = StoryPortraitStore.directoryIn(paths.filesDir),
            includePetAuthoring: Boolean = true,
            startRealtime: Boolean = true,
            startSkillStore: Boolean = true,
            onRemoteSessionDeleted: (suspend (String) -> Unit)? = null,
            enableSkillStoreAutoCheck: Boolean = secrets is MacKeychainSecretStore,
        ): DesktopWave4SysSyncRuntime {
            var opened: DesktopWave4SysSyncRuntime? = null
            return try {
                withContext(Dispatchers.IO) {
                    listOf(paths.filesDir, paths.noBackupFilesDir, paths.cacheDir, paths.workspacesDir).forEach {
                        Files.createDirectories(it.toPath())
                    }
                    val runtime = DesktopWave4SysSyncRuntime(
                        paths, database, preferences, secrets, assets, dispatcher, beforeRestore, afterRestore, onRestoreSettled,
                        lan, avatarRoot, portraitRoot, includePetAuthoring, deviceName, clock, embeddingSpaceKey, onRemoteSessionDeleted,
                        enableSkillStoreAutoCheck,
                    ).also { opened = it }
                    if (runtime.backupRuntime.recoverBeforeWriters() == BackupStartupState.Ready) {
                        if (startSchedules) runtime.startSchedules()
                        if (startRealtime) runtime.startRealtimeWork()
                        if (startSkillStore) runtime.startSkillStoreWork()
                    }
                    runtime
                }
            } catch (failure: Throwable) {
                opened?.let { runtime -> runCatching { runtime.close() }.onFailure(failure::addSuppressed) }
                throw failure
            }
        }
    }
}

internal suspend fun runDesktopRealtimeWork(
    start: suspend () -> Unit,
    refreshPaths: suspend () -> Unit,
    reportFailure: (action: String, code: String) -> Unit,
) {
    var retryDelayMillis = 1_000L
    while (currentCoroutineContext().isActive) {
        try {
            start()
            break
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            reportFailure("启动失败", "SYNC_START_FAILED")
            delay(retryDelayMillis)
            retryDelayMillis = (retryDelayMillis * 2).coerceAtMost(60_000L)
        }
    }
    while (currentCoroutineContext().isActive) {
        delay(10_000)
        try {
            refreshPaths()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            reportFailure("运行失败", "SYNC_RUNTIME_FAILED")
        }
    }
}

internal suspend fun monitorDesktopSkillStore(
    revisions: Flow<Long>,
    online: Flow<Boolean>,
    maybeAutoCheck: suspend () -> Unit,
    rescan: suspend () -> Unit,
): Unit = coroutineScope {
    launch {
        val ticks = flow {
            while (currentCoroutineContext().isActive) {
                emit(Unit)
                delay(15 * 60_000L)
            }
        }
        // 轮询与网络恢复只唤醒共享检查，开关和实际请求节流由商店仓库维护。
        combine(ticks, online.distinctUntilChanged()) { _, connected -> connected }.collect { connected ->
            if (connected) ignoreSkillStoreFailure(maybeAutoCheck)
        }
    }
    revisions.collect { ignoreSkillStoreFailure(rescan) }
}

private suspend fun ignoreSkillStoreFailure(action: suspend () -> Unit) {
    try {
        action()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // 保留现有目录快照，等待下一次检查或本地目录修订。
    }
}
