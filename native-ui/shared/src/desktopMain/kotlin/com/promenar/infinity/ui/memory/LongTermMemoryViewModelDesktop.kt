package com.promenar.infinity.ui.memory

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.desktop.DesktopWave3RagLibraryRuntime
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyLongTermMemoryViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory = error("桌面宿主请使用 LongTermMemoryViewModel.factory(runtime, database, preferences) 装配")

/** Desktop 装配工厂：对接 [DesktopWave3RagLibraryRuntime] 长期记忆仓储与偏好。 */
fun LongTermMemoryViewModel.Companion.factory(
    runtime: DesktopWave3RagLibraryRuntime,
    database: InfinityDatabase,
    preferences: KeyValueStoreFactory,
): ViewModelProvider.Factory = factory(
    repository = runtime.longTermMemoryRepository,
    agentDao = database.agentDao(),
    sessionDao = database.sessionDao(),
    preferences = preferences,
    source = MemorySessionSource(database, preferences.open(com.promenar.infinity.data.memory.LongTermMemoryPreferences.PREFERENCES_NAME), runtime.longTermMemoryAccess),
)
