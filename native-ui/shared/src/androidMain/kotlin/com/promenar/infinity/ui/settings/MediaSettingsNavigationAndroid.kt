package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.promenar.infinity.InfinityApplication

@Composable
internal actual fun rememberPlatformMediaSettingsViewModelFactory(): ViewModelProvider.Factory? {
    val app = LocalContext.current.applicationContext as? InfinityApplication ?: return null
    return remember(app) { MediaSettingsViewModel.factory(app) }
}

@Composable
internal actual fun MediaSettingsResumeEffect(key: Any?, onResume: () -> Unit) {
    val latestOnResume by rememberUpdatedState(onResume)
    LifecycleResumeEffect(key) {
        latestOnResume()
        onPauseOrDispose { }
    }
}
