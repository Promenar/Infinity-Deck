package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyAgentSkillsViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    error("桌面端请通过 AgentSkillsViewModel.factory(store, catalog) 装配")
