package com.promenar.infinity.ui.skills.store

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacySkillStoreViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return SkillStoreViewModel.factory(app.skillStore, app.skillCatalog)
}
