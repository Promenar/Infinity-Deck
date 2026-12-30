package com.promenar.infinity.ui.memory

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.memory.LongTermMemoryPreferences
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.asKeyValueStore

/** Android 兼容工厂：从 [InfinityApplication] 装配长期记忆仓储与同名偏好。 */
internal actual fun legacyLongTermMemoryViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    val store = app.getSharedPreferences(LongTermMemoryPreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .asKeyValueStore(LongTermMemoryPreferences.PREFERENCES_NAME)
    return LongTermMemoryViewModel.factory(
        repository = app.longTermMemoryRepository,
        agentDao = app.database.agentDao(),
        sessionDao = app.database.sessionDao(),
        settings = store,
        source = MemorySessionSource(app.database, store, app.longTermMemoryAccess),
    )
}
