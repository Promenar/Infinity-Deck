package com.promenar.infinity.desktop

import com.promenar.infinity.data.git.remote.SecretGitCredentialStore
import com.promenar.infinity.data.keychain.DefaultKeychainRepository
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.DesktopDatabaseHandle
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.security.SecretStore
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf

class DesktopAppGraph private constructor(
    val paths: DesktopAppPaths,
    val databaseHandle: DesktopDatabaseHandle,
    val secretStore: SecretStore,
) : AutoCloseable {
    val database: InfinityDatabase = databaseHandle.database
    val sshHostStore = RoomSshHostStore(database.sshHostDao(), secretStore, database.keychainDao())
    val keychainRepository = DefaultKeychainRepository(
        database.keychainDao(), database.sshHostDao(), sshHostStore, secretStore,
        SecretGitCredentialStore(secretStore), flowOf(emptyList()),
    )
    val storyCatalogRepository = StoryCatalogRepository(
        database, paths.portraitsDir.resolve("avatars"), StoryPortraitStore(paths.portraitsDir),
    )
    val storyRoomManager = StoryRoomManager(database, storyCatalogRepository)
    val storyAccessPolicy = StoryAccessPolicy(database)
    internal val storyRunStore = StoryRunStore(database, storyAccessPolicy, System::currentTimeMillis)
    val storySnapshotService = StoryRoomSnapshotService(database, access = storyAccessPolicy)
    internal val syncLanProvider = DesktopSyncLanProvider()
    val seatbeltExecutor = MacSeatbeltExecutor()
    internal val recordingStore = RecordingStore(paths.recordingsDir)

    // 数据库句柄负责按序关闭 Room、文件锁和进程内路径占用。
    override fun close() = databaseHandle.close()

    companion object {
        fun create(
            paths: DesktopAppPaths = DesktopAppPaths.default(),
            secretStore: SecretStore = MacKeychainSecretStore(indexFile = paths.dataDir.resolve("secret-index.json")),
            queryDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): DesktopAppGraph {
            paths.ensureCreated()
            InfinityLogger.init(paths.logsDir)
            val handle = DesktopDatabaseFactory.open(paths.databaseFile, queryDispatcher)
            try {
                return DesktopAppGraph(paths, handle, secretStore)
            } catch (failure: Throwable) {
                runCatching { handle.close() }.onFailure(failure::addSuppressed)
                throw failure
            }
        }
    }
}
