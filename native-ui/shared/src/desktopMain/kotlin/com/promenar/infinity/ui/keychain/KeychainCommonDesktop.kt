package com.promenar.infinity.ui.keychain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal actual fun keychainDate(millis: Long): String {
    val locale = rememberAppDisplayLocale()
    return remember(millis, locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(millis))
    }
}

@Composable
internal actual fun keychainDateTime(millis: Long): String {
    val locale = rememberAppDisplayLocale()
    return remember(millis, locale) {
        PlatformFormatters.formatDateTime(millis, locale)
    }
}
