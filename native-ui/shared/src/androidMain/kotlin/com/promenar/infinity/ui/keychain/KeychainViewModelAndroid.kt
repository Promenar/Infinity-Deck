package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformKeychainViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory =
    KeychainViewModel.factory((application as InfinityApplication).keychainRepository)

@Composable
internal actual fun rememberKeychainViewModelFactory(): ViewModelProvider.Factory? {
    val application = LocalContext.current.applicationContext as? LegacyApplication ?: return null
    return remember(application) { KeychainViewModel.factory(application) }
}
