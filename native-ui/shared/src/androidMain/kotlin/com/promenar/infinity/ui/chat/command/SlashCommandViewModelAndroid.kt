package com.promenar.infinity.ui.chat.command

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformSlashCommandViewModelFactory(application: LegacyApplication): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val app = application as InfinityApplication
            return SlashCommandViewModel(app.skillCatalog, app.sessionWorkspaceResolver::resolve) as T
        }
    }

@Composable
internal actual fun rememberSlashCommandViewModel(): SlashCommandViewModel {
    val application = LocalContext.current.applicationContext as Application
    return viewModel(factory = SlashCommandViewModel.factory(application))
}
