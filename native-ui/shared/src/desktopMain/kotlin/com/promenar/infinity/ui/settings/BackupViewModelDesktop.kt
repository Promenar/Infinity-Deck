package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.desktop.DesktopWave4SysSyncRuntime
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyBackupViewModelDependencies(
    application: LegacyApplication,
    decorateOperations: (BackupOperations) -> BackupOperations,
): LegacyBackupViewModelDependencies =
    error("桌面端请通过 BackupViewModel.factory(repository, preferences, secrets, onApplyPendingRestore) 装配")

/** 桌面端便捷装配：授权待恢复包后直接走同进程 [DesktopWave4SysSyncRuntime.applyPendingRestore]。 */
internal fun BackupViewModel.Companion.desktopFactory(
    runtime: DesktopWave4SysSyncRuntime,
    preferences: KeyValueStoreFactory,
    secrets: SecretStore,
): ViewModelProvider.Factory = factory(
    repository = { runtime.backupRepository },
    preferences = preferences.open(BackupViewModel.PREFS_NAME),
    secrets = secrets,
    onApplyPendingRestore = runtime::applyPendingRestore,
)
