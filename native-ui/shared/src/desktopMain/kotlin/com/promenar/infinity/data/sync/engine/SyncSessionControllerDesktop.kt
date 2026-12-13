package com.promenar.infinity.data.sync.engine

import com.promenar.infinity.platform.LegacyApplication
import kotlinx.coroutines.CoroutineScope

internal actual fun createLegacySyncController(application: LegacyApplication, scope: CoroutineScope): SyncSessionController =
    error("桌面宿主应通过同步运行时门面装配")
