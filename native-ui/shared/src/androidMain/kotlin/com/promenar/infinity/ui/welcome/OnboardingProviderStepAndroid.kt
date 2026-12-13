package com.promenar.infinity.ui.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal actual fun rememberOnboardingPlatformFallbackLanguage(): String {
    val configuration = LocalConfiguration.current
    return remember(configuration) {
        configuration.locales[0]?.language.orEmpty()
    }
}
