package com.promenar.infinity.ui.common.network

import androidx.compose.runtime.Composable
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion

@Composable
internal actual fun platformRememberAnimationsEnabled(): Boolean =
    !LocalDesktopReduceMotion.current
