package com.promenar.infinity.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig

val LocalInfinityDomainColors = staticCompositionLocalOf { InfinityDarkDomainColors }
val LocalInfinityThemePreferences = staticCompositionLocalOf<InfinityThemePreferences?> { null }
val LocalDesktopReduceMotion = staticCompositionLocalOf { false }

val MaterialTheme.infinityDomainColors: InfinityDomainColors
    @Composable
    @ReadOnlyComposable
    get() = LocalInfinityDomainColors.current

fun desktopInfinityColorScheme(
    dark: Boolean,
    preferences: InfinityThemePreferences? = null,
    dynamicColor: Boolean = false,
): ColorScheme {
    val style = preferences?.schemeStyle ?: InfinitySchemeStyle.TONAL_SPOT
    val seed = when {
        // macOS 系统外观可跟随深浅色，动态取色统一回退到产品默认种子。
        preferences?.colorSource == InfinityColorSource.DYNAMIC || (preferences == null && dynamicColor) ->
            InfinityIceBlueSeed
        preferences == null -> InfinityIceBlueSeed
        else -> preferences.primaryColor?.let { Color(it.toULong()) }
    }
    val scheme = when {
        seed != null -> seededColorScheme(seed, dark, style)
        style != InfinitySchemeStyle.TONAL_SPOT -> seededColorScheme(InfinityIndigoSeed, dark, style)
        dark -> InfinityDarkColorScheme
        else -> InfinityLightColorScheme
    }
    return scheme.withPureBlackSurface(dark && (preferences?.pureBlack ?: true))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinityTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    preferences: InfinityThemePreferences? = null,
    content: @Composable () -> Unit,
) {
    val dark = when (preferences?.mode) {
        InfinityThemeMode.DARK -> true
        InfinityThemeMode.LIGHT -> false
        InfinityThemeMode.SYSTEM, null -> darkTheme
    }
    val scheme = remember(dark, preferences, dynamicColor) {
        desktopInfinityColorScheme(dark, preferences, dynamicColor)
    }
    val density = LocalDensity.current
    val textScale = if (preferences?.textScaleEnabled == true) preferences.textScale.coerceIn(0.8f, 1.4f) else 1f
    val scaled = remember(density, textScale) { Density(density.density, density.fontScale * textScale) }

    CompositionLocalProvider(
        LocalInfinityThemePreferences provides preferences,
        LocalInfinityDomainColors provides if (dark) InfinityDarkDomainColors else InfinityLightDomainColors,
        LocalInfinityMotionStyles provides (preferences?.motion ?: InfinityMotionStyles()),
        LocalChatWallpaperConfig provides (preferences?.wallpaper ?: ChatWallpaperConfig()),
        LocalDensity provides scaled,
    ) {
        MaterialTheme(colorScheme = scheme, typography = InfinityTypography, shapes = InfinityShapes) {
            CompositionLocalProvider(
                LocalIndication provides InfinityIndication,
                LocalRippleConfiguration provides InfinityRippleConfiguration,
                content = content,
            )
        }
    }
}
