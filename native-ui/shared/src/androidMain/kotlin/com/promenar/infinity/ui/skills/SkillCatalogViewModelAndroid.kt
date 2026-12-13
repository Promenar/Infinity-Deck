package com.promenar.infinity.ui.skills

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacySkillCatalogViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return SkillCatalogViewModel.factory(app.skillCatalog, app.sessionWorkspaceResolver::resolve)
}
