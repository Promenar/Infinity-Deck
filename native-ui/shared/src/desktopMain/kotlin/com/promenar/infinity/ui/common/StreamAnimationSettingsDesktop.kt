package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion

@Composable
internal actual fun rememberPlatformStreamAnimationsEnabled(): Boolean? =
    if (LocalInspectionMode.current) false else !LocalDesktopReduceMotion.current
