package com.promenar.infinity.data.backup

import androidx.core.content.ContextCompat
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.recording.recordingSessionsDirectory

internal actual fun createLegacyBackupRuntime(
    context: LegacyContext,
    database: InfinityDatabase,
    liveSecretStore: SecretStore,
    userSkillsRoot: java.nio.file.Path?,
): BackupRuntime {
    val appContext = context.applicationContext
    val restoreBase = requireNotNull(ContextCompat.getNoBackupFilesDir(appContext)) {
        "noBackupFilesDir 不可用"
    }.resolve("backup-restore-runtime-v1")
        .also { it.mkdirs() }.toPath()
    val preferenceStore = AndroidTransactionalBackupPreferenceStore(appContext)
    val secretStore = AndroidTransactionalBackupSecretStore(appContext, liveSecretStore)
    val dataSource = RoomBackupDataSource(
        database = database,
        preferences = preferenceStore,
        secrets = secretStore,
        trustedSourceBases = appBackupSourceBases(appContext.filesDir),
        trustedRestoreBase = restoreBase,
        appVersion = BuildConfig.VERSION_NAME,
        journalAuthenticator = AndroidRestoreJournalAuthenticator(),
        userSkillsRoot = userSkillsRoot ?: appContext.filesDir.resolve("agent_skills").toPath(),
        avatarRoot = appContext.filesDir.resolve("avatars").toPath(),
        portraitRoot = StoryPortraitStore.directoryIn(appContext.filesDir).toPath(),
        embeddingSpaceKey = { (appContext as? com.promenar.infinity.InfinityApplication)?.embeddingClient?.vectorSpaceKey() },
        recordingsRoot = appContext.recordingSessionsDirectory().toPath(),
    )
    return BackupRuntime(
        dataSource = dataSource,
        pendingStore = AndroidPendingRestoreStore(appContext),
        codec = DefaultBackupPackageCodec(),
        cacheDirectory = appContext.cacheDir.resolve("backup-stream-v3").toPath(),
        syncTempDirectory = appContext.noBackupFilesDir
            .resolve(com.promenar.infinity.data.sync.engine.SyncSessionController.DIRECTORY).toPath(),
    )
}
