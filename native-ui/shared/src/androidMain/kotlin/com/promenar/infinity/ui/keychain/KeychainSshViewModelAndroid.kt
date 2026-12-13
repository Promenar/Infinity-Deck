package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.keychain.sshKeyDeployment
import com.promenar.infinity.platform.LegacyApplication

internal actual fun platformKeychainSshViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return KeychainSshViewModel.factory(app.keychainRepository, app.sshHostStore) {
        sshKeyDeployment(app.sshHostStore, app.sshRuntime, app.sshUserPrompts)
    }
}

@Composable
internal actual fun rememberKeychainSshViewModelFactory(): ViewModelProvider.Factory? {
    val application = LocalContext.current.applicationContext as? LegacyApplication ?: return null
    return remember(application) { KeychainSshViewModel.factory(application) }
}
