package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun legacyAgentSkillsViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return viewModelFactory {
        initializer {
            AgentSkillsViewModel(
                store = app.agentSkillStore,
                openInput = { uri -> app.contentResolver.openInputStream(uri) },
                catalog = app.skillCatalog,
                remoteChanges = app.settingsRemoteSyncBridge.changes("settings/skills"),
            )
        }
    }
}
