package com.promenar.infinity.ui.document.external

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.PlatformFormatters

@Composable
internal actual fun formatExternalDocumentSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)

@Composable
internal actual fun formatExternalDocumentRelativeTime(timestampMs: Long): String =
    PlatformFormatters.formatRelativeTime(timestampMs)
