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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.platform.LocalPlatformHaptics
import com.promenar.infinity.platform.PlatformSystemBarEffect
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.rememberPlatformHaptics
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.rememberPlatformInfinityHaptics
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import com.promenar.infinity.ui.wallpaper.LocalChatWallpaperConfig

val LocalInfinityDomainColors = staticCompositionLocalOf { InfinityDarkDomainColors }

/** 应用当前的外观偏好；静态预览未传入时为 null。 */
val LocalInfinityThemePreferences = staticCompositionLocalOf<InfinityThemePreferences?> { null }

/** 桌面端减弱动态效果开关；移动端固定为 false 并改由系统动画缩放控制。 */
val LocalDesktopReduceMotion = staticCompositionLocalOf { false }

val MaterialTheme.infinityDomainColors: InfinityDomainColors
    @Composable
    @ReadOnlyComposable
    get() = LocalInfinityDomainColors.current

@Composable
internal expect fun platformDynamicColorScheme(dark: Boolean): ColorScheme?

private fun dynamicDomainColors(colorScheme: ColorScheme, dark: Boolean): InfinityDomainColors = InfinityDomainColors(
    success = colorScheme.tertiary,
    onSuccess = colorScheme.onTertiary,
    successContainer = colorScheme.tertiaryContainer,
    onSuccessContainer = colorScheme.onTertiaryContainer,
    warning = colorScheme.secondary,
    onWarning = colorScheme.onSecondary,
    warningContainer = colorScheme.secondaryContainer,
    onWarningContainer = colorScheme.onSecondaryContainer,
    info = colorScheme.primary,
    onInfo = colorScheme.onPrimary,
    infoContainer = colorScheme.primaryContainer,
    onInfoContainer = colorScheme.onPrimaryContainer,
    overlayContent = InfinityDarkDomainColors.overlayContent,
    ragReady = colorScheme.tertiary,
    ragIndexing = colorScheme.primary,
    ragError = colorScheme.error,
    ragPending = colorScheme.outline,
    codeKeyword = colorScheme.tertiary,
    codeDeclaration = colorScheme.primary,
    codeLiteral = colorScheme.secondary,
    codeFunction = colorScheme.tertiary,
    codeString = colorScheme.primary,
    codeComment = colorScheme.onSurfaceVariant,
    signalOn = if (dark) InfinityDarkSignalOn else InfinityLightSignalOn,
    signalPending = if (dark) InfinityDarkSignalPending else InfinityLightSignalPending,
    signalDown = if (dark) InfinityDarkSignalDown else InfinityLightSignalDown,
    isDark = dark,
)

/** 会话、侧栏和浮层共用的深色材质。亮色容器继续使用色板自身的表面层级。 */
@androidx.compose.runtime.Immutable
internal data class DeckSurfaces(
    val glassTint: Color = InfinityObsidianGlassTint,
    val solidContainer: Color = InfinityObsidianSolidContainer,
    val solidChip: Color = InfinityObsidianSolidChip,
    val dialogContainer: Color = InfinityObsidianDialogContainer,
    val dialogChip: Color = InfinityObsidianDialogChip,
    val menuContainer: Color = InfinityObsidianMenuContainer,
    val menuSelected: Color = InfinityObsidianMenuSelected,
    val lightGlassTint: Color = InfinityPureWhite,
)

internal val ClassicSurfaces = DeckSurfaces()
internal val SilverSurfaces = DeckSurfaces(
    glassTint = Color(0xFF08111F),
    solidContainer = Color(0xFF0C131F),
    solidChip = Color(0xFF152030),
    dialogContainer = Color(0xFF111B29),
    dialogChip = Color(0xFF192539),
    menuContainer = Color(0xFF152030),
    menuSelected = Color(0xFF24374F),
    lightGlassTint = Color(0xFFF5F9FF),
)
private val PureBlackSurfaces = DeckSurfaces(
    glassTint = InfinityPureBlack,
    solidContainer = InfinityPureBlack,
    solidChip = PureBlackInset,
    dialogContainer = InfinityPureBlack,
    dialogChip = PureBlackInset,
    menuContainer = InfinityPureBlack,
    menuSelected = Color(0xFF202020),
)

internal fun resolveDeckSurfaces(appearance: InfinityAppearance?, scheme: ColorScheme): DeckSurfaces = when {
    scheme.isPureBlack -> PureBlackSurfaces
    appearance == InfinityAppearance.SILVER -> SilverSurfaces
    else -> ClassicSurfaces
}

internal val LocalDeckSurfaces = staticCompositionLocalOf { ClassicSurfaces }

internal val MaterialTheme.isSilver: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalInfinityThemePreferences.current?.appearance == InfinityAppearance.SILVER

/** 先生成用户选定的色对，只在默认冰蓝下采用原型的强调色。纯黑覆盖始终最后应用。 */
internal fun ColorScheme.withAppearance(preferences: InfinityThemePreferences?, dark: Boolean): ColorScheme {
    if (preferences?.appearance != InfinityAppearance.SILVER) return this
    val standard = preferences.colorSource == InfinityColorSource.INFINITY &&
        preferences.primaryColor == InfinityDefaultPrimaryColor &&
        preferences.schemeStyle == InfinitySchemeStyle.TONAL_SPOT
    val ink = if (dark) Color(0xFFE9F1FD) else Color(0xFF16243A)
    val accent = if (!standard) primary else if (dark) Color(0xFF9ECCFF) else Color(0xFF265EB9)
    return copy(
        primary = accent,
        surfaceTint = accent,
        onPrimary = if (!standard) onPrimary else if (dark) Color(0xFF0D2D50) else Color.White,
        primaryContainer = if (!standard) primaryContainer else if (dark) Color(0xFF1D385D) else Color(0xFFDCEBFF),
        onPrimaryContainer = if (!standard) onPrimaryContainer else if (dark) Color(0xFFCFE6FF) else Color(0xFF103469),
        secondaryContainer = if (!standard) secondaryContainer else if (dark) Color(0xFF1B3352) else Color(0xFFDDEBFF),
        onSecondaryContainer = if (!standard) onSecondaryContainer else if (dark) Color(0xFFB8D9FF) else Color(0xFF184B96),
        background = if (dark) Color(0xFF080E17) else Color(0xFFEFF4FB),
        onBackground = ink,
        surface = if (dark) Color(0xFF0C131F) else Color(0xFFFAFCFF),
        onSurface = ink,
        surfaceVariant = if (dark) Color(0xFF202F44) else Color(0xFFE5EEFB),
        onSurfaceVariant = if (dark) Color(0xFFA1B2C8) else Color(0xFF52647C),
        surfaceDim = if (dark) Color(0xFF080E17) else Color(0xFFD9E3F0),
        surfaceBright = if (dark) Color(0xFF2C3D54) else Color.White,
        surfaceContainerLowest = if (dark) Color(0xFF0A111C) else Color.White,
        surfaceContainerLow = if (dark) Color(0xFF111B29) else Color.White,
        surfaceContainer = if (dark) Color(0xFF152030) else Color(0xFFF9FBFF),
        surfaceContainerHigh = if (dark) Color(0xFF192539) else Color(0xFFEDF3FC),
        surfaceContainerHighest = if (dark) Color(0xFF202F44) else Color(0xFFE5EEFB),
        outline = if (dark) Color(0xFF8395AE) else Color(0xFF667990),
        outlineVariant = if (dark) Color(0xFF34455B) else Color(0xFFC0CFE3),
    )
}

/** 桌面端与原生窗口底色解析共用配色计算；系统动态取色不可用时统一回退冰蓝种子。 */
fun desktopInfinityColorScheme(
    dark: Boolean,
    preferences: InfinityThemePreferences? = null,
    dynamicColor: Boolean = false,
): ColorScheme {
    val style = preferences?.schemeStyle ?: InfinitySchemeStyle.TONAL_SPOT
    val seed = when {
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
    return scheme.withAppearance(preferences, dark).withPureBlackSurface(dark && (preferences?.pureBlack ?: true))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinityTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    preferences: InfinityThemePreferences? = null,
    content: @Composable () -> Unit,
) {
    val capabilities = LocalPlatformCapabilities.current
    val useDarkTheme = when (preferences?.mode) {
        InfinityThemeMode.SYSTEM -> darkTheme
        InfinityThemeMode.LIGHT -> false
        InfinityThemeMode.DARK -> true
        null -> if (capabilities.isDesktop) darkTheme else true
    }
    val useDynamicColor = preferences?.colorSource == InfinityColorSource.DYNAMIC ||
        (preferences == null && dynamicColor)
    val dynamicActive = useDynamicColor && capabilities.supportsSystemDynamicColor
    val colorScheme = infinityColorScheme(
        preferences = preferences,
        dark = useDarkTheme,
        useDynamicColor = useDynamicColor,
        supportsSystemDynamicColor = capabilities.supportsSystemDynamicColor,
        isDesktop = capabilities.isDesktop,
    )
    val domainColors = remember(colorScheme, dynamicActive, useDarkTheme) {
        when {
            dynamicActive -> dynamicDomainColors(colorScheme, useDarkTheme)
            useDarkTheme -> InfinityDarkDomainColors
            else -> InfinityLightDomainColors
        }
    }

    PlatformSystemBarEffect(darkTheme = useDarkTheme)

    val currentDensity = LocalDensity.current
    val textScale = if (preferences?.textScaleEnabled == true) {
        preferences.textScale.coerceIn(0.8f, 1.4f)
    } else {
        1f
    }
    val scaledDensity = remember(currentDensity, textScale) {
        Density(currentDensity.density, currentDensity.fontScale * textScale)
    }

    val hapticsEnabled = preferences?.hapticsEnabled ?: false
    val haptics = rememberPlatformInfinityHaptics(
        interaction = hapticsEnabled,
        status = hapticsEnabled,
        rich = hapticsEnabled,
        streaming = hapticsEnabled,
    )
    val platformHaptics = rememberPlatformHaptics(enabled = hapticsEnabled)

    CompositionLocalProvider(
        LocalInfinityThemePreferences provides preferences,
        LocalDeckSurfaces provides resolveDeckSurfaces(preferences?.appearance, colorScheme),
        LocalInfinityDomainColors provides domainColors,
        LocalInfinityMotionStyles provides (preferences?.motion ?: InfinityMotionStyles()),
        LocalChatWallpaperConfig provides (preferences?.wallpaper ?: ChatWallpaperConfig()),
        LocalDensity provides scaledDensity,
        LocalPlatformHaptics provides platformHaptics,
        LocalInfinityHaptics provides haptics,
        // 长按菜单、文本选择等组件内置的触感同样服从应用开关。
        LocalHapticFeedback provides
            if (preferences != null && !hapticsEnabled) SilentHapticFeedback else LocalHapticFeedback.current,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InfinityTypography,
            shapes = InfinityShapes,
        ) {
            // 无底色的点击区沿用内容明度反馈，带形状的按钮和列表组单独声明状态层。
            CompositionLocalProvider(
                LocalIndication provides InfinityContentIndication(capabilities.isDesktop, rememberAnimationsEnabled()),
                LocalRippleConfiguration provides InfinityRippleConfiguration,
                content = content,
            )
        }
    }
}

/** 按偏好生成配色：系统取色、种子色（预设或自定义）或内置淡紫；深色且开启纯黑时背景与表面换成纯黑。 */
@Composable
private fun infinityColorScheme(
    preferences: InfinityThemePreferences?,
    dark: Boolean,
    useDynamicColor: Boolean,
    supportsSystemDynamicColor: Boolean,
    isDesktop: Boolean,
): ColorScheme {
    if (isDesktop && !supportsSystemDynamicColor) {
        return remember(dark, preferences, useDynamicColor) {
            desktopInfinityColorScheme(dark = dark, preferences = preferences, dynamicColor = useDynamicColor)
        }
    }
    val dynamicScheme = if (useDynamicColor && supportsSystemDynamicColor) {
        platformDynamicColorScheme(dark)
    } else {
        null
    }
    val seedColor = preferences?.primaryColor?.let { Color(it.toULong()) }
    return when {
        dynamicScheme != null -> dynamicScheme
        seedColor != null -> seededColorScheme(seedColor, dark, preferences?.schemeStyle ?: InfinitySchemeStyle.TONAL_SPOT)
        // 内置配色选了非柔和的配色风格时，以内置淡紫的种子按该风格生成。
        preferences != null && preferences.schemeStyle != InfinitySchemeStyle.TONAL_SPOT ->
            seededColorScheme(InfinityIndigoSeed, dark, preferences.schemeStyle)
        dark -> InfinityDarkColorScheme
        else -> InfinityLightColorScheme
    }.withAppearance(preferences, dark).withPureBlackSurface(dark && preferences?.pureBlack == true)
}

/**
 * 固定深色加纯黑背景的外观，首次引导用：不管用户选的是浅色还是深色都一样，主色跟随当前主题色（系统取色、预设或自定义色）。
 * 只在这一块内容里换配色，系统栏图标在显示期间切成浅色，离开后恢复。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfinityPureDarkTheme(content: @Composable () -> Unit) {
    val capabilities = LocalPlatformCapabilities.current
    val preferences = LocalInfinityThemePreferences.current
    val dynamic = preferences?.colorSource == InfinityColorSource.DYNAMIC
    val dynamicActive = dynamic && capabilities.supportsSystemDynamicColor
    val colorScheme = infinityColorScheme(
        preferences = preferences,
        dark = true,
        useDynamicColor = dynamic,
        supportsSystemDynamicColor = capabilities.supportsSystemDynamicColor,
        isDesktop = capabilities.isDesktop,
    ).withPureBlackSurface(true)
    val domainColors = remember(colorScheme, dynamicActive) {
        if (dynamicActive) dynamicDomainColors(colorScheme, true) else InfinityDarkDomainColors
    }
    PlatformSystemBarEffect(darkTheme = true)
    CompositionLocalProvider(
        LocalInfinityDomainColors provides domainColors,
        LocalDeckSurfaces provides resolveDeckSurfaces(preferences?.appearance, colorScheme),
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = InfinityTypography, shapes = InfinityShapes) {
            CompositionLocalProvider(
                LocalIndication provides InfinityContentIndication(capabilities.isDesktop, rememberAnimationsEnabled()),
                LocalRippleConfiguration provides InfinityRippleConfiguration,
                content = content,
            )
        }
    }
}

private object SilentHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/** 光学左渐隐雾带的 2dp 左侧微光轴（归属主题表面原语，避免业务层散落自定义绘制）。 */
internal fun Modifier.infinityOpticalLeftRail(
    brush: Brush,
    width: Dp = 2.dp,
): Modifier = drawBehind {
    drawRect(
        brush = brush,
        topLeft = Offset.Zero,
        size = Size(width.toPx(), size.height),
    )
}
