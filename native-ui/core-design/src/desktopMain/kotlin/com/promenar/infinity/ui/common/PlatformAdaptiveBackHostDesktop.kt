package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
internal actual fun PlatformAdaptiveWindowBackHost(content: @Composable () -> Unit) {
    content()
}

@Composable
internal actual fun PlatformAdaptiveBackHost(
    active: Boolean,
    content: @Composable () -> Unit,
) {
    if (active) {
        content()
    } else {
        CompositionLocalProvider(LocalInfinityOverlayDismiss provides null, content = content)
    }
}
