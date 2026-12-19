package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
actual fun rememberPlatformSystemLocale(): Locale = Locale.getDefault()

@Composable
actual fun formatPlatformShortFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)

@Composable
actual fun formatPlatformAbbrevDateTime(millis: Long, includeYear: Boolean): String {
    val locale = rememberPlatformDisplayLocale()
    if (includeYear) return PlatformFormatters.formatDateTime(millis, locale)
    val pattern = if (locale.language == "zh") "M月d日 HH:mm" else "MMM d, HH:mm"
    return DateTimeFormatter.ofPattern(pattern, locale)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))
}
