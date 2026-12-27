package com.promenar.infinity.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
internal data class UsageColors(
    val input: Color,
    val output: Color,
    val divider: Color,
    val panel: Color,
)

/** 曲线使用两道光谱，容器和文字始终由当前外观提供。 */
internal val MaterialTheme.usageColors: UsageColors
    @Composable get() {
        val scheme = colorScheme
        val dark = infinityDomainColors.isDark
        val preferences = LocalInfinityThemePreferences.current
        val standard = preferences == null || (
            preferences.colorSource == InfinityColorSource.INFINITY &&
                preferences.primaryColor == InfinityDefaultPrimaryColor &&
                preferences.schemeStyle == InfinitySchemeStyle.TONAL_SPOT
            )
        val cyan = if (dark) Color(0xFF6DE6F6) else Color(0xFF006D87)
        val violet = if (dark) Color(0xFFA99EFF) else Color(0xFF6248C2)
        return UsageColors(
            input = if (standard) cyan else scheme.primary,
            output = if (standard) violet else scheme.tertiary,
            divider = lerp(scheme.background, scheme.outlineVariant, if (dark) .62f else .78f),
            panel = if (isSilver) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
        )
    }
