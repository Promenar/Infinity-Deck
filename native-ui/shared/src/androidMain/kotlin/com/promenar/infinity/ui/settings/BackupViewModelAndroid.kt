package com.promenar.infinity.ui.settings

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.backup.RestoreRelayActivity
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.legacyPreferences
import kotlinx.coroutines.Dispatchers

internal actual fun legacyBackupViewModelDependencies(
    application: LegacyApplication,
    decorateOperations: (BackupOperations) -> BackupOperations,
): LegacyBackupViewModelDependencies {
    val app = application as InfinityApplication
    return LegacyBackupViewModelDependencies(
        operations = decorateOperations(LazyBackupOperations(Dispatchers.IO) {
            RepositoryBackupOperations(BackupRepository(application))
        }),
        settings = KeyValueStoreBackupSettingsStore(
            legacyPreferences(application).open(BackupViewModel.PREFS_NAME),
        ),
        secrets = app.secretStore,
        restartRequester = BackupRestartRequester { RestoreRelayActivity.requestRestart(application) },
        initialRestoreSummary = app.backupRestoreResult.value?.summary,
    )
}
