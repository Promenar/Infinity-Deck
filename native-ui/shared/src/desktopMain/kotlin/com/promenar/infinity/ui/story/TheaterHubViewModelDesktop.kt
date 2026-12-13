package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformTheaterHubViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    error("桌面端请通过 DesktopTheaterWorkspaceHost(graph) 或 TheaterHubViewModel.factory(host) 创建 TheaterHubViewModel")
