package com.promenar.infinity.ui.welcome

import androidx.compose.runtime.Composable
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale

@Composable
internal actual fun rememberOnboardingPlatformFallbackLanguage(): String =
    rememberAppDisplayLocale().language
