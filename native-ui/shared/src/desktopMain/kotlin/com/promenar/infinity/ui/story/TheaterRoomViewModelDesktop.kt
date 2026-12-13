package com.promenar.infinity.ui.story

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformTheaterRoomViewModelFactory(
    application: LegacyApplication,
    sessionId: String,
): ViewModelProvider.Factory =
    error("桌面端请通过 DesktopTheaterWorkspaceHost(graph) 或 TheaterRoomViewModel.factory(host, sessionId) 创建 TheaterRoomViewModel")
