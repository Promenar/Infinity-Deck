package com.promenar.infinity.ui.skills

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacySkillCatalogViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过 SkillCatalogViewModel.factory(catalog, resolveWorkspace) 装配")
