package com.promenar.infinity.ui.settings

import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.platform.LegacyApplication
import kotlinx.coroutines.CoroutineScope

internal actual fun createPlatformMediaSettingsStore(
    app: LegacyApplication,
    scope: CoroutineScope,
    registry: MediaChannelRegistry?,
): MediaSettingsStore {
    throw UnsupportedOperationException("桌面端请通过 ApplicationMediaSettingsStore.create(graph, scope) 初始化媒体设置存储")
}

/** 桌面端媒体设置存储入口：直连 [DesktopAppGraph] 的供应商、ComfyUI 与偏好存储。 */
internal fun ApplicationMediaSettingsStore.Companion.create(
    graph: DesktopAppGraph,
    scope: CoroutineScope,
    registry: MediaChannelRegistry? = null,
): MediaSettingsStore = create(
    pm = graph.providerManager,
    comfy = graph.comfyModule,
    uiPreferences = graph.platformServices.preferences.open(ApplicationMediaSettingsStore.UI_STATE_PREFS_NAME),
    scope = scope,
    registry = registry,
)
