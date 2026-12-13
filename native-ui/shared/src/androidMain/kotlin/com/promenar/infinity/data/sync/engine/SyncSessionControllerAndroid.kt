package com.promenar.infinity.data.sync.engine

import android.os.Build
import android.os.SystemClock
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.background.sync.SyncForegroundService
import com.promenar.infinity.data.backup.BackupStartupState
import com.promenar.infinity.data.backup.RestoreRelayActivity
import com.promenar.infinity.data.repository.BackupRepository
import com.promenar.infinity.data.sync.transport.*
import kotlinx.coroutines.*
import com.promenar.infinity.platform.LegacyApplication

internal actual fun createLegacySyncController(application: LegacyApplication, scope: CoroutineScope): SyncSessionController {
    val app = application as InfinityApplication
    return SyncSessionController(
        scope = scope,
        root = app.noBackupFilesDir.resolve(SyncSessionController.DIRECTORY).toPath(),
        packages = RepositorySyncPackageStore(lazy { BackupRepository(app) }),
        lan = AndroidSyncLanProvider(app),
        hotspots = SyncHotspotFactory { AndroidSyncHotspotController(app) },
        deviceName = Build.MODEL,
        now = SystemClock::elapsedRealtime,
        canStart = { app.startupState.value == BackupStartupState.Ready },
        foreground = { SyncForegroundService.start(app, it) },
        hotspotPermission = { AndroidSyncLanProvider.hotspotPermission() },
        restart = { withContext(Dispatchers.Main.immediate) { RestoreRelayActivity.requestRestart(app) } },
    )
}
