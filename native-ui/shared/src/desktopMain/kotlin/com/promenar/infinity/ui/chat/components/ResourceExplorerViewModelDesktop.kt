package com.promenar.infinity.ui.chat.components

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformResourceExplorerViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过显式依赖注入构造 ResourceExplorerViewModel")
