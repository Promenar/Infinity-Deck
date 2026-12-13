package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformGitCredentialSettingsViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return GitCredentialSettingsViewModel.factory(
        store = { app.gitCredentialStore },
        githubLogin = app.gitHubDeviceLogin,
    )
}

@Composable
internal actual fun rememberGitCredentialSettingsViewModelFactory(): ViewModelProvider.Factory? {
    val application = LocalContext.current.applicationContext as Application
    return remember(application) { GitCredentialSettingsViewModel.factory(application) }
}
