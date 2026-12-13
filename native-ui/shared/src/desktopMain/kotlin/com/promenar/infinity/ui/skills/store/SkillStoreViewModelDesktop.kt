package com.promenar.infinity.ui.skills.store

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacySkillStoreViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过 SkillStoreViewModel.factory(repository, catalog) 装配")
