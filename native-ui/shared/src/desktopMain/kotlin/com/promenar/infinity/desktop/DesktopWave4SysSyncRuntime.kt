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
import com.promenar.infinity.data.remote.mcp.McpClient
import com.promenar.infinity.data.remote.mcp.McpConnectionSettings
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.remote.webdav.createDefaultWebDavOkHttpClient
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.data.schedule.DefaultScheduledTaskController
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.skills.BuiltinSkillCatalog
import com.promenar.infinity.data.skills.FileSkillCatalog
import com.promenar.infinity.data.skills.store.SkillChannel
import com.promenar.infinity.data.skills.store.SkillStoreRepository
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.data.sync.engine.RepositorySyncPackageStore
import com.promenar.infinity.data.sync.engine.SyncSessionController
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
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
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
    private val afterRestore: suspend () -> Unit,
    deviceName: String,
    clock: () -> Long,
    embeddingSpaceKey: () -> String?,
) : AutoCloseable {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private val closed = AtomicBoolean()
    private val restoring = AtomicBoolean()
    private val restoreMutex = Mutex()
    private val settings = preferences.open("infinity_settings")
    private val networkLock = Any()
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

    val mcpConnectionSettings = McpConnectionSettings(settings, secrets)
    fun mcpClient(serverUrl: String, serverId: String? = null, isCurrent: () -> Boolean = { true }): McpClient =
        synchronized(networkLock) {
            check(!closed.get())
            McpClient(network.value, serverUrl, mcpConnectionSettings, serverId) { !closed.get() && isCurrent() }
        }

    val fileSkillCatalog = FileSkillCatalog(paths.filesDir.resolve("agent_skills"), settings, paths.noBackupFilesDir.resolve("skill_state"))
    val builtinSkillCatalog = BuiltinSkillCatalog(fileSkillCatalog, assets, includePetAuthoring = true)
    val skillCatalog = builtinSkillCatalog
    val skillCatalogPort: SkillCatalogPort = object : SkillCatalogPort {
        override fun getAllCustomSkills() = database.skillDao().getAllCustomSkills()
    }
    private val store = lazy {
        SkillStoreRepository(
            network.value, skillCatalog, settings, paths.cacheDir.resolve("skill_store"),
            SkillChannel.SIDELOAD, AppBuildInfo.versionCode,
        )
    }
    val skillStoreRepository: SkillStoreRepository get() = synchronized(networkLock) {
        check(!closed.get())
        store.value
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
        avatarRoot = paths.filesDir.resolve("avatars").toPath(),
        embeddingSpaceKey = embeddingSpaceKey,
        portraitRoot = StoryPortraitStore.directoryIn(paths.filesDir).toPath(),
    )
    val backupRuntime = BackupRuntime(dataSource, pending, codec, spool, syncTemp)
    private val repository = lazy { BackupRepository(dataSource, codec, webDavBackupClient, pending, clock, spool) }
    val backupRepository: BackupRepository get() = synchronized(networkLock) {
        check(!closed.get())
        repository.value
    }
    private val scheduleBackend = DesktopScheduleBackend(scope, clock, ::fireSchedule)
    val scheduledTaskController = DefaultScheduledTaskController(
        database, dispatcher, scheduleBackend, clock = clock,
        requireHostWritable = {
            check(!closed.get() && !restoring.get())
            backupRuntime.requireWriterGate()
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
        lan = DesktopSyncLanProvider(),
        hotspots = SyncHotspotFactory { error("桌面同步使用局域网") },
        deviceName = deviceName,
        canStart = { !closed.get() && !restoring.get() && backupRuntime.isWriterGateOpen },
        restart = ::applyPendingRestore,
        supportsHotspot = false,
    )

    private suspend fun fireSchedule(id: String) {
        scheduleCallbacks.fire(id, background = false)
    }

    /** 应用已授权的本地或 WebDAV 备份，并在重载后恢复排期。 */
    suspend fun applyPendingRestore() = restoreMutex.withLock {
        check(!closed.get())
        restoring.set(true)
        try {
            scheduleBackend.pauseAndDrain()
            scheduledTaskController.awaitMutationDrain()
            backupRuntime.applyPendingInProcess {
                skillCatalog.scan(null)
                afterRestore()
            }
        } finally {
            withContext(NonCancellable) {
                restoring.set(false)
                if (!closed.get() && backupRuntime.isWriterGateOpen) {
                    scheduleBackend.resumeTimers()
                    scheduledTaskController.initialize()
                }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try {
            scheduleBackend.close()
            syncSessionController.close()
        } finally {
            job.cancel()
            closeNetwork()
        }
    }

    private fun closeNetwork() = synchronized(networkLock) {
        try {
            if (dav.isInitialized()) {
                val (engine, client) = dav.value
                try { client.close() } finally { engine.close() }
            }
        } finally {
            try {
                if (network.isInitialized()) network.value.close()
            } finally {
                if (updateHttp.isInitialized()) {
                    updateHttp.value.dispatcher.cancelAll()
                    updateHttp.value.connectionPool.evictAll()
                    updateHttp.value.dispatcher.executorService.shutdown()
                }
            }
        }
    }

    /** 宿主需要立即关闭数据库时，先等待回调与事务清理结束。 */
    suspend fun shutdown() {
        close()
        job.join()
        restoreMutex.withLock { }
    }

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
        ): DesktopWave4SysSyncRuntime {
            var opened: DesktopWave4SysSyncRuntime? = null
            return try {
                withContext(Dispatchers.IO) {
                    listOf(paths.filesDir, paths.noBackupFilesDir, paths.cacheDir, paths.workspacesDir).forEach {
                        Files.createDirectories(it.toPath())
                    }
                    val runtime = DesktopWave4SysSyncRuntime(
                        paths, database, preferences, secrets, assets, dispatcher, afterRestore, deviceName, clock, embeddingSpaceKey,
                    ).also { opened = it }
                    if (runtime.backupRuntime.recoverBeforeWriters() == BackupStartupState.Ready) {
                        runtime.scheduledTaskController.initialize()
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
