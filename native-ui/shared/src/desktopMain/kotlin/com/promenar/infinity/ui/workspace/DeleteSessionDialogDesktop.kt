package com.promenar.infinity.ui.workspace

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.PlatformFormatters

@Composable
internal actual fun formatDeleteSessionFileSize(bytes: Long): String =
    PlatformFormatters.formatFileSize(bytes)
