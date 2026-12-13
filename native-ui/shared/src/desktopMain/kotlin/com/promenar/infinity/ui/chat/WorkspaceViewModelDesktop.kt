package com.promenar.infinity.ui.chat

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformWorkspaceViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    viewModelFactory {
        initializer { WorkspaceViewModel() }
    }
