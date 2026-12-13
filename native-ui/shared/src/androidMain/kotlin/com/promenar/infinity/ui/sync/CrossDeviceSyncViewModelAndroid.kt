package com.promenar.infinity.ui.sync

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyCrossDeviceSyncViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory {
    val controller = (application as InfinityApplication).crossDeviceSyncController
    return CrossDeviceSyncViewModel.factory(controller)
}
