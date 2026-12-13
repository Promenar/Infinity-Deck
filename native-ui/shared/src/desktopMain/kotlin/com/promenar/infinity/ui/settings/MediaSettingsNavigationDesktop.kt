package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModelProvider

@Composable
internal actual fun rememberPlatformMediaSettingsViewModelFactory(): ViewModelProvider.Factory? = null

@Composable
internal actual fun MediaSettingsResumeEffect(key: Any?, onResume: () -> Unit) {
    val latestOnResume by rememberUpdatedState(onResume)
    LaunchedEffect(key) {
        latestOnResume()
    }
}
