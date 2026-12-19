package com.promenar.infinity.data.repository

import androidx.core.content.ContextCompat
import com.promenar.infinity.BuildConfig
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.backup.AndroidPendingRestoreStore
import com.promenar.infinity.data.backup.appBackupSourceBases
import com.promenar.infinity.data.backup.AndroidRestoreJournalAuthenticator
import com.promenar.infinity.data.backup.AndroidTransactionalBackupPreferenceStore
import com.promenar.infinity.data.backup.AndroidTransactionalBackupSecretStore
import com.promenar.infinity.data.backup.BackupDataSource
import com.promenar.infinity.data.backup.RoomBackupDataSource
import com.promenar.infinity.data.manager.ProviderConfigurationRevision
import com.promenar.infinity.data.remote.webdav.KtorWebDavBackupClient
import com.promenar.infinity.data.story.catalog.StoryPortraitStore
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.recording.recordingSessionsDirectory

internal actual fun legacyBackupRepositoryDependencies(context: LegacyContext): LegacyBackupRepositoryDependencies =
    LegacyBackupRepositoryDependencies(
        dataSource = createDataSource(context),
        webDav = KtorWebDavBackupClient(
            engine = io.ktor.client.engine.okhttp.OkHttp.create {
                preconfigured = (context.applicationContext as? com.promenar.infinity.InfinityApplication)?.gitHttpsOutboundClient
                    ?: com.promenar.infinity.data.remote.webdav.createDefaultWebDavOkHttpClient()
            },
        ),
        pendingStore = AndroidPendingRestoreStore(context),
        cacheDirectory = context.applicationContext.cacheDir.resolve("backup-stream-v3").toPath(),
    )

private fun createDataSource(context: LegacyContext): BackupDataSource {
    val app = context.applicationContext as InfinityApplication
    val restoreBase = requireNotNull(ContextCompat.getNoBackupFilesDir(app))
        .resolve("backup-restore-runtime-v1").also { it.mkdirs() }.toPath()
    return RoomBackupDataSource(
        database = app.database,
        preferences = AndroidTransactionalBackupPreferenceStore(app),
        secrets = AndroidTransactionalBackupSecretStore(app, app.secretStore),
        trustedSourceBases = appBackupSourceBases(app.filesDir),
        trustedRestoreBase = restoreBase,
        appVersion = BuildConfig.VERSION_NAME,
        configurationRevision = ProviderConfigurationRevision::current,
        journalAuthenticator = AndroidRestoreJournalAuthenticator(),
        userSkillsRoot = app.filesDir.resolve("agent_skills").toPath(),
        avatarRoot = app.filesDir.resolve("avatars").toPath(),
        portraitRoot = StoryPortraitStore.directoryIn(app.filesDir).toPath(),
        embeddingSpaceKey = { app.embeddingClient.vectorSpaceKey() },
        recordingsRoot = app.recordingSessionsDirectory().toPath(),
    )
}
