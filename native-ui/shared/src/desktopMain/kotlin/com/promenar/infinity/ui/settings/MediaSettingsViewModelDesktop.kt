package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry

/** 桌面端媒体设置 ViewModel 工厂：直连 [DesktopAppGraph]，供桌面壳注入 [LocalMediaSettingsViewModelFactory]。 */
fun createDesktopMediaSettingsViewModelFactory(
    graph: DesktopAppGraph,
    registry: MediaChannelRegistry? = null,
): ViewModelProvider.Factory = MediaSettingsViewModel.factory { scope ->
    ApplicationMediaSettingsStore.create(graph, scope, registry)
}

internal fun MediaSettingsViewModel.Companion.desktopFactory(
    graph: DesktopAppGraph,
    registry: MediaChannelRegistry? = null,
): ViewModelProvider.Factory = createDesktopMediaSettingsViewModelFactory(graph, registry)
