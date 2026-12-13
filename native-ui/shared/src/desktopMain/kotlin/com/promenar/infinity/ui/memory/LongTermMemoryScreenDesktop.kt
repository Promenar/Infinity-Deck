package com.promenar.infinity.ui.memory

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.PlatformFormatters
import com.promenar.infinity.ui.settings.rememberAppDisplayLocale

@Composable
internal actual fun formatLongTermMemoryRelativeDay(timeMs: Long, nowMs: Long): String =
    PlatformFormatters.formatRelativeTime(timeMs, nowMs, rememberAppDisplayLocale())

@Composable
internal actual fun formatLongTermMemoryCreatedTime(timeMs: Long): String =
    PlatformFormatters.formatDateTime(timeMs, rememberAppDisplayLocale())
