package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import com.promenar.infinity.platform.NoopPlatformHaptics
import com.promenar.infinity.platform.PlatformHaptics

@Composable
internal actual fun rememberPlatformInfinityHaptics(
    interaction: Boolean,
    status: Boolean,
    rich: Boolean,
    streaming: Boolean,
): InfinityHaptics = InfinityHaptics.None

@Composable
internal actual fun rememberPlatformHaptics(enabled: Boolean): PlatformHaptics = NoopPlatformHaptics
