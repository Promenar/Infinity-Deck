package com.promenar.infinity.platform

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
internal actual fun rememberPlatformSystemLocale(): Locale =
    LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@Composable
internal actual fun formatPlatformShortFileSize(bytes: Long): String =
    Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal actual fun formatPlatformAbbrevDateTime(millis: Long, includeYear: Boolean): String {
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or
        if (includeYear) 0 else DateUtils.FORMAT_NO_YEAR
    return DateUtils.formatDateTime(LocalContext.current, millis, flags)
}
