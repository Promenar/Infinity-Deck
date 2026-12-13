package com.promenar.infinity.ui.settings

import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.CoroutineScope

internal actual fun createPlatformMediaSettingsStore(
    app: LegacyApplication,
    scope: CoroutineScope,
    registry: MediaChannelRegistry?,
): MediaSettingsStore {
    val infinityApp = app as? InfinityApplication
        ?: error("Android 媒体设置仅支持在 InfinityApplication 上下文中初始化")
    return ApplicationMediaSettingsStore.create(
        pm = ProviderManager.getInstance(),
        comfy = infinityApp.comfyMedia,
        uiPreferences = infinityApp
            .getSharedPreferences(ApplicationMediaSettingsStore.UI_STATE_PREFS_NAME, 0)
            .asKeyValueStore(ApplicationMediaSettingsStore.UI_STATE_PREFS_NAME),
        scope = scope,
        registry = registry,
    )
}
