package com.promenar.infinity.ui.sync

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyCrossDeviceSyncViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过 CrossDeviceSyncViewModel.factory(controller) 装配")
