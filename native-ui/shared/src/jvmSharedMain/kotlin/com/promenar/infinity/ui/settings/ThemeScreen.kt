package com.promenar.infinity.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.promenar.infinity.ui.theme.LocalDeckSurfaces
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_agent_scroll_setting_summary
import com.promenar.infinity.resources.chat_agent_scroll_setting_title
import com.promenar.infinity.resources.chat_pure_scroll_setting_summary
import com.promenar.infinity.resources.chat_pure_scroll_setting_title
import com.promenar.infinity.resources.chat_scroll_mode_follow_tail
import com.promenar.infinity.resources.chat_scroll_mode_stay_at_start
import com.promenar.infinity.resources.chat_turn_anchor_setting_summary
import com.promenar.infinity.resources.chat_turn_anchor_setting_title
import com.promenar.infinity.resources.haptics_setting_summary
import com.promenar.infinity.resources.haptics_setting_title
import com.promenar.infinity.resources.haptics_settings_section
import com.promenar.infinity.resources.motion_section_title
import com.promenar.infinity.resources.screensaver_brightness_desktop_title
import com.promenar.infinity.resources.screensaver_brightness_dim
import com.promenar.infinity.resources.screensaver_brightness_standard
import com.promenar.infinity.resources.screensaver_brightness_system
import com.promenar.infinity.resources.screensaver_brightness_title
import com.promenar.infinity.resources.screensaver_brightness_ultra_dim
import com.promenar.infinity.resources.screensaver_display_scope_all
import com.promenar.infinity.resources.screensaver_display_scope_external
import com.promenar.infinity.resources.screensaver_display_scope_primary
import com.promenar.infinity.resources.screensaver_display_scope_title
import com.promenar.infinity.resources.screensaver_enable_title
import com.promenar.infinity.resources.screensaver_idle_minutes_fmt
import com.promenar.infinity.resources.screensaver_idle_title
import com.promenar.infinity.resources.screensaver_launch_action_label
import com.promenar.infinity.resources.screensaver_launch_now_title
import com.promenar.infinity.resources.screensaver_preview_title
import com.promenar.infinity.resources.screensaver_section_title
import com.promenar.infinity.resources.screensaver_show_clock_title
import com.promenar.infinity.resources.screensaver_trigger_always
import com.promenar.infinity.resources.screensaver_trigger_charging
import com.promenar.infinity.resources.screensaver_trigger_title
import com.promenar.infinity.resources.screensaver_trigger_wireless
import com.promenar.infinity.resources.settings_batch1_color_description
import com.promenar.infinity.resources.settings_batch1_display_style
import com.promenar.infinity.resources.settings_batch1_dynamic_color_summary
import com.promenar.infinity.resources.settings_batch1_dynamic_color_unavailable_summary
import com.promenar.infinity.resources.settings_batch1_text_scale_value
import com.promenar.infinity.resources.settings_theme_dark
import com.promenar.infinity.resources.settings_theme_light
import com.promenar.infinity.resources.settings_theme_system
import com.promenar.infinity.resources.theme_appearance
import com.promenar.infinity.resources.theme_appearance_classic
import com.promenar.infinity.resources.theme_appearance_silver
import com.promenar.infinity.resources.theme_accent_color
import com.promenar.infinity.resources.theme_custom_color
import com.promenar.infinity.resources.theme_dark_mode
import com.promenar.infinity.resources.theme_dynamic_color
import com.promenar.infinity.resources.theme_mode
import com.promenar.infinity.resources.theme_pure_black
import com.promenar.infinity.resources.theme_scheme_bright
import com.promenar.infinity.resources.theme_scheme_fidelity
import com.promenar.infinity.resources.theme_scheme_style
import com.promenar.infinity.resources.theme_scheme_style_dynamic_note
import com.promenar.infinity.resources.theme_scheme_tonal_spot
import com.promenar.infinity.resources.theme_text
import com.promenar.infinity.resources.theme_text_scale
import com.promenar.infinity.resources.theme_text_scale_desc
import com.promenar.infinity.resources.theme_title
import com.promenar.infinity.resources.touch_lock_setting_title
import com.promenar.infinity.resources.touch_lock_unlock_hold
import com.promenar.infinity.resources.touch_lock_unlock_slide
import com.promenar.infinity.resources.turn_collapse_setting_summary
import com.promenar.infinity.resources.turn_collapse_setting_title
import com.promenar.infinity.resources.turn_collapse_settings_section
import com.promenar.infinity.resources.wallpaper_entry_active_badge
import com.promenar.infinity.resources.wallpaper_title
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityDropdownMenu
import com.promenar.infinity.ui.common.InfinityMenuItem
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNumericSetting
import com.promenar.infinity.ui.common.InfinityScrollingLine
import com.promenar.infinity.ui.common.InfinitySegment
import com.promenar.infinity.ui.common.InfinitySegmentedControl
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinityHaptics
import com.promenar.infinity.ui.common.SettingsToggle
import com.promenar.infinity.ui.common.UnavailableReasons
import com.promenar.infinity.ui.common.infinityMenuHost
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.common.pressFeedback
import com.promenar.infinity.ui.screensaver.LocalOledScreensaverPreviewLauncher
import com.promenar.infinity.ui.theme.ChatStreamScrollMode
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.DesktopScreensaverDisplayScope
import com.promenar.infinity.ui.theme.EmptyChatStyle
import com.promenar.infinity.ui.theme.GenerationIndicatorStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import com.promenar.infinity.ui.theme.InfinityLightColorScheme
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityPresetColors
import com.promenar.infinity.ui.theme.InfinityPureWhite
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.InfinitySpacing
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverPreferences
import com.promenar.infinity.ui.theme.OledScreensaverTrigger
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.theme.TouchLockUnlock
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import com.promenar.infinity.ui.wallpaper.ChatWallpaperLayer
import com.promenar.infinity.ui.wallpaper.LocalWallpaperAssetStore
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
fun ThemeScreen(
    store: ThemePreferenceStore,
    onNavigateBack: () -> Unit,
    onOpenWallpaper: () -> Unit = {},
    wallpaperAssetStore: WallpaperAssetStore? = null,
    dynamicColorAvailable: Boolean = LocalPlatformCapabilities.current.supportsSystemDynamicColor,
) {
    val viewModel: ThemeViewModel = viewModel(
        factory = ThemeViewModel.provideFactory(
            store = store,
            dynamicColorAvailable = dynamicColorAvailable,
            wallpaperAssetStore = wallpaperAssetStore,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveWallpaperStore = wallpaperAssetStore ?: LocalWallpaperAssetStore.current

    CompositionLocalProvider(LocalWallpaperAssetStore provides effectiveWallpaperStore) {
        ThemeScreenContent(
            state = state,
            onModeSelect = viewModel::setThemeMode,
            onAppearanceSelect = viewModel::setAppearance,
            onColorSourceSelect = viewModel::setColorSource,
            onNavigateBack = onNavigateBack,
            onOpenWallpaper = onOpenWallpaper,
            onPrimaryColorSelect = viewModel::setPrimaryColor,
            onPureBlackChange = viewModel::setPureBlack,
            onTextScaleEnabledChange = viewModel::setTextScaleEnabled,
            onTextScaleChange = viewModel::setTextScale,
            onCollapseFinishedTurnsChange = viewModel::setCollapseFinishedTurns,
            onTurnTopAnchorChange = viewModel::setTurnTopAnchorEnabled,
            onAgentStreamScrollModeSelect = viewModel::setAgentStreamScrollMode,
            onChatStreamScrollModeSelect = viewModel::setChatStreamScrollMode,
            onHapticsChange = viewModel::setHapticsEnabled,
            onTouchLockUnlockChange = viewModel::setTouchLockUnlock,
            onScreensaverEnabledChange = viewModel::setScreensaverEnabled,
            onScreensaverTriggerSelect = viewModel::setScreensaverTrigger,
            onScreensaverDisplayScopeSelect = viewModel::setScreensaverDisplayScope,
            onScreensaverIdleMinutesSelect = viewModel::setScreensaverIdleMinutes,
            onScreensaverShowClockChange = viewModel::setScreensaverShowClock,
            onScreensaverBrightnessSelect = viewModel::setScreensaverBrightness,
            onCustomColorApply = viewModel::applyCustomColor,
            onSchemeStyleSelect = viewModel::setSchemeStyle,
            onComposerGlowSelect = viewModel::setComposerGlowStyle,
            onIndicatorSelect = viewModel::setGenerationIndicatorStyle,
            onTheaterComposerGlowSelect = viewModel::setTheaterComposerGlowStyle,
            onTheaterIndicatorSelect = viewModel::setTheaterGenerationIndicatorStyle,
            onEmptyChatSelect = viewModel::setEmptyChatStyle,
            onRunDockScopeChange = viewModel::setRunDockScope,
            onScopeDigitsChange = viewModel::setScopeDigits,
            onComposerSurfaceSelect = viewModel::setComposerSurfaceStyle,
            onGlassLightInfiltrationChange = viewModel::setGlassLightInfiltration,
        )
    }
}

@Composable
fun ThemeScreenContent(
    state: ThemeUiState,
    onModeSelect: (InfinityThemeMode) -> Unit,
    onColorSourceSelect: (InfinityColorSource) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenWallpaper: () -> Unit = {},
    onPrimaryColorSelect: (Long?) -> Unit = {},
    onPureBlackChange: (Boolean) -> Unit = {},
    onTextScaleEnabledChange: (Boolean) -> Unit = {},
    onTextScaleChange: (Float) -> Unit = {},
    onCollapseFinishedTurnsChange: (Boolean) -> Unit = {},
    onTurnTopAnchorChange: (Boolean) -> Unit = {},
    onAgentStreamScrollModeSelect: (ChatStreamScrollMode) -> Unit = {},
    onChatStreamScrollModeSelect: (ChatStreamScrollMode) -> Unit = {},
    onHapticsChange: (Boolean) -> Unit = {},
    onTouchLockUnlockChange: (TouchLockUnlock) -> Unit = {},
    onScreensaverEnabledChange: (Boolean) -> Unit = {},
    onScreensaverTriggerSelect: (OledScreensaverTrigger) -> Unit = {},
    onScreensaverDisplayScopeSelect: (DesktopScreensaverDisplayScope) -> Unit = {},
    onScreensaverIdleMinutesSelect: (Int) -> Unit = {},
    onScreensaverShowClockChange: (Boolean) -> Unit = {},
    onScreensaverBrightnessSelect: (OledScreensaverBrightness) -> Unit = {},
    onPreviewScreensaver: (() -> Unit)? = null,
    onCustomColorApply: (Int) -> Unit = {},
    onSchemeStyleSelect: (InfinitySchemeStyle) -> Unit = {},
    onComposerGlowSelect: (ComposerGlowStyle) -> Unit = {},
    onIndicatorSelect: (GenerationIndicatorStyle) -> Unit = {},
    onTheaterComposerGlowSelect: (ComposerGlowStyle?) -> Unit = {},
    onTheaterIndicatorSelect: (GenerationIndicatorStyle?) -> Unit = {},
    onEmptyChatSelect: (EmptyChatStyle) -> Unit = {},
    onRunDockScopeChange: (Boolean) -> Unit = {},
    onScopeDigitsChange: (Boolean) -> Unit = {},
    onComposerSurfaceSelect: (ComposerSurfaceStyle) -> Unit = {},
    onGlassLightInfiltrationChange: (Boolean) -> Unit = {},
    onAppearanceSelect: (InfinityAppearance) -> Unit = {},
) {
    val capabilities = LocalPlatformCapabilities.current
    val showDynamicColorOption = !capabilities.isDesktop || capabilities.supportsSystemDynamicColor
    val preferences = state.preferences
    val dynamicColorChecked = showDynamicColorOption &&
        state.dynamicColorAvailable &&
        preferences.colorSource == InfinityColorSource.DYNAMIC

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.theme_title),
        onBack = onNavigateBack,
    ) { contentPadding ->
        LazyColumn(modifier = Modifier.fillMaxWidth(), contentPadding = contentPadding) {
            item("mode") {
                InfinitySettingsSection(
                    ordinal = 1,
                    title = stringResource(Res.string.settings_batch1_display_style),
                ) {
                    ThemeAppearanceSelector(preferences.appearance, onAppearanceSelect)
                    ThemeModeSelector(
                        selectedMode = preferences.mode,
                        onModeSelect = onModeSelect,
                    )
                    ThemeWallpaperEntryRow(
                        config = preferences.wallpaper,
                        onClick = onOpenWallpaper,
                    )
                }
            }

            item("color") {
                InfinitySettingsSection(
                    ordinal = 2,
                    title = stringResource(Res.string.theme_accent_color),
                ) {
                    ColorPaletteRow(
                        selectedColor = preferences.primaryColor,
                        recentCustomColors = preferences.recentCustomColors,
                        onColorSelect = onPrimaryColorSelect,
                        onCustomColorApply = onCustomColorApply,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                    SchemeStyleSelector(
                        selected = preferences.schemeStyle,
                        enabled = !dynamicColorChecked,
                        onSelect = onSchemeStyleSelect,
                    )
                    if (showDynamicColorOption) {
                        SettingsToggle(
                            title = stringResource(Res.string.theme_dynamic_color),
                            description = stringResource(
                                if (state.dynamicColorAvailable) Res.string.settings_batch1_dynamic_color_summary
                                else Res.string.settings_batch1_dynamic_color_unavailable_summary,
                            ),
                            checked = dynamicColorChecked,
                            enabled = state.dynamicColorAvailable,
                            onCheckedChange = { enabled ->
                                onColorSourceSelect(
                                    if (enabled) InfinityColorSource.DYNAMIC else InfinityColorSource.INFINITY,
                                )
                            },
                            modifier = Modifier.testTag("theme_dynamic_color_switch"),
                        )
                    }
                }
            }

            item("motion") {
                InfinitySettingsSection(
                    ordinal = 3,
                    title = stringResource(Res.string.motion_section_title),
                ) {
                    MotionStyleRows(
                        motion = preferences.motion,
                        onComposerSelect = onComposerGlowSelect,
                        onIndicatorSelect = onIndicatorSelect,
                        onEmptyChatSelect = onEmptyChatSelect,
                        onRunDockScopeChange = onRunDockScopeChange,
                        onScopeDigitsChange = onScopeDigitsChange,
                        onSurfaceSelect = onComposerSurfaceSelect,
                        onGlassInfiltrationChange = onGlassLightInfiltrationChange,
                        onTheaterComposerSelect = onTheaterComposerGlowSelect,
                        onTheaterIndicatorSelect = onTheaterIndicatorSelect,
                    )
                }
            }

            item("pure-black") {
                val pureBlackReason = UnavailableReasons.pureBlackResource(preferences.mode)
                InfinitySettingsSection(
                    ordinal = 4,
                    title = stringResource(Res.string.theme_dark_mode),
                ) {
                    SettingsToggle(
                        title = stringResource(Res.string.theme_pure_black),
                        description = pureBlackReason?.let { stringResource(it) },
                        checked = preferences.pureBlack,
                        onCheckedChange = onPureBlackChange,
                        enabled = pureBlackReason == null,
                    )
                }
            }

            item("text-scale") {
                InfinitySettingsSection(
                    ordinal = 5,
                    title = stringResource(Res.string.theme_text),
                ) {
                    SettingsToggle(
                        title = stringResource(Res.string.theme_text_scale),
                        checked = preferences.textScaleEnabled,
                        onCheckedChange = onTextScaleEnabledChange,
                    )
                    val textScaleReason = UnavailableReasons.textScaleValueResource(preferences.textScaleEnabled)
                    InfinityNumericSetting(
                        title = stringResource(Res.string.settings_batch1_text_scale_value),
                        value = (preferences.textScale * 100).roundToInt(),
                        spec = InterfaceTextScaleSpec,
                        subtitle = textScaleReason?.let { stringResource(it) },
                        enabled = textScaleReason == null,
                        description = stringResource(Res.string.theme_text_scale_desc),
                        onValueChange = { onTextScaleChange((it / 100.0).toFloat()) },
                    )
                }
            }
            item("chat") {
                InfinitySettingsSection(
                    ordinal = 6,
                    title = stringResource(Res.string.turn_collapse_settings_section),
                ) {
                    SettingsToggle(
                        title = stringResource(Res.string.turn_collapse_setting_title),
                        description = stringResource(Res.string.turn_collapse_setting_summary),
                        checked = preferences.collapseFinishedTurns,
                        onCheckedChange = onCollapseFinishedTurnsChange,
                        modifier = Modifier.testTag("theme_collapse_finished_turns_switch"),
                    )
                    SettingsToggle(
                        title = stringResource(Res.string.chat_turn_anchor_setting_title),
                        description = stringResource(Res.string.chat_turn_anchor_setting_summary),
                        checked = preferences.turnTopAnchorEnabled,
                        onCheckedChange = onTurnTopAnchorChange,
                        modifier = Modifier.testTag("theme_turn_top_anchor_switch"),
                    )
                    ChatStreamScrollModeSelector(
                        isAgentMode = true,
                        selected = preferences.agentStreamScrollMode,
                        onSelect = onAgentStreamScrollModeSelect,
                    )
                    ChatStreamScrollModeSelector(
                        isAgentMode = false,
                        selected = preferences.chatStreamScrollMode,
                        onSelect = onChatStreamScrollModeSelect,
                    )
                }
            }
            if (!capabilities.isDesktop) {
                item("touch-lock") {
                    InfinitySettingsSection(
                        ordinal = 7,
                        title = stringResource(Res.string.touch_lock_setting_title),
                    ) {
                        TouchLockUnlockSelector(preferences.touchLockUnlock, onTouchLockUnlockChange)
                    }
                }
            }
            item("oled-screensaver") {
                val previewLauncher = onPreviewScreensaver ?: LocalOledScreensaverPreviewLauncher.current
                OledScreensaverSettingsSection(
                    prefs = preferences.oledScreensaver,
                    isDesktop = capabilities.isDesktop,
                    onEnabledChange = onScreensaverEnabledChange,
                    onTriggerSelect = onScreensaverTriggerSelect,
                    onDisplayScopeSelect = onScreensaverDisplayScopeSelect,
                    onIdleMinutesSelect = onScreensaverIdleMinutesSelect,
                    onShowClockChange = onScreensaverShowClockChange,
                    onBrightnessSelect = onScreensaverBrightnessSelect,
                    onPreview = previewLauncher,
                )
            }
            if (capabilities.supportsHaptics) {
                item("haptics") {
                    InfinitySettingsSection(
                        ordinal = if (capabilities.isDesktop) 8 else 9,
                        title = stringResource(Res.string.haptics_settings_section),
                    ) {
                        val haptics = LocalInfinityHaptics.current
                        SettingsToggle(
                            title = stringResource(Res.string.haptics_setting_title),
                            description = stringResource(Res.string.haptics_setting_summary),
                            checked = preferences.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) haptics.confirmEnabled()
                                onHapticsChange(enabled)
                            },
                            modifier = Modifier.testTag("theme_haptics_switch"),
                        )
                    }
                }
            }
            item("bottom-space") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

/** 双端 OLED 待机屏保设置组：闭合枚举收口为单行下拉，无平铺单选与冗余脚注，即时动作采用微边按钮。 */
@Composable
private fun OledScreensaverSettingsSection(
    prefs: OledScreensaverPreferences,
    isDesktop: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onTriggerSelect: (OledScreensaverTrigger) -> Unit,
    onDisplayScopeSelect: (DesktopScreensaverDisplayScope) -> Unit,
    onIdleMinutesSelect: (Int) -> Unit,
    onShowClockChange: (Boolean) -> Unit,
    onBrightnessSelect: (OledScreensaverBrightness) -> Unit,
    onPreview: (() -> Unit)?,
) {
    var triggerMenuOpen by remember { mutableStateOf(false) }
    var scopeMenuOpen by remember { mutableStateOf(false) }
    var idleMenuOpen by remember { mutableStateOf(false) }
    var brightnessMenuOpen by remember { mutableStateOf(false) }

    val triggerOptions = listOf(
        OledScreensaverTrigger.CHARGING to Res.string.screensaver_trigger_charging,
        OledScreensaverTrigger.WIRELESS_CHARGING to Res.string.screensaver_trigger_wireless,
        OledScreensaverTrigger.ALWAYS to Res.string.screensaver_trigger_always,
    )
    val displayScopeOptions = listOf(
        DesktopScreensaverDisplayScope.ALL_DISPLAYS to Res.string.screensaver_display_scope_all,
        DesktopScreensaverDisplayScope.EXTERNAL_ONLY to Res.string.screensaver_display_scope_external,
        DesktopScreensaverDisplayScope.PRIMARY_ONLY to Res.string.screensaver_display_scope_primary,
    )
    val brightnessOptions = listOf(
        OledScreensaverBrightness.ULTRA_DIM to Res.string.screensaver_brightness_ultra_dim,
        OledScreensaverBrightness.DIM to Res.string.screensaver_brightness_dim,
        OledScreensaverBrightness.SYSTEM to if (isDesktop) {
            Res.string.screensaver_brightness_standard
        } else {
            Res.string.screensaver_brightness_system
        },
    )
    val uniformRow = Modifier.heightIn(min = 48.dp)

    InfinitySettingsSection(
        ordinal = if (isDesktop) 7 else 8,
        title = stringResource(Res.string.screensaver_section_title),
    ) {
        SettingsToggle(
            title = stringResource(Res.string.screensaver_enable_title),
            checked = prefs.enabled,
            onCheckedChange = onEnabledChange,
            modifier = uniformRow.testTag("theme_screensaver_enabled_switch"),
        )
        if (isDesktop) {
            ThemeDropdownSettingRow(
                title = stringResource(Res.string.screensaver_display_scope_title),
                value = stringResource(displayScopeOptions.first { it.first == prefs.displayScope }.second),
                expanded = scopeMenuOpen,
                onOpen = { scopeMenuOpen = true },
                onDismiss = { scopeMenuOpen = false },
                enabled = prefs.enabled,
                modifier = uniformRow.testTag("theme_screensaver_scope_picker"),
            ) {
                displayScopeOptions.forEach { (option, labelRes) ->
                    InfinityMenuItem(
                        text = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = prefs.displayScope == option,
                        onClick = {
                            onDisplayScopeSelect(option)
                            scopeMenuOpen = false
                        },
                        modifier = Modifier.testTag("theme_screensaver_scope_${option.name.lowercase()}"),
                    )
                }
            }
        } else {
            ThemeDropdownSettingRow(
                title = stringResource(Res.string.screensaver_trigger_title),
                value = stringResource(triggerOptions.first { it.first == prefs.trigger }.second),
                expanded = triggerMenuOpen,
                onOpen = { triggerMenuOpen = true },
                onDismiss = { triggerMenuOpen = false },
                enabled = prefs.enabled,
                modifier = uniformRow.testTag("theme_screensaver_trigger_picker"),
            ) {
                triggerOptions.forEach { (option, labelRes) ->
                    InfinityMenuItem(
                        text = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        selected = prefs.trigger == option,
                        onClick = {
                            onTriggerSelect(option)
                            triggerMenuOpen = false
                        },
                        modifier = Modifier.testTag("theme_screensaver_trigger_${option.name.lowercase()}"),
                    )
                }
            }
        }
        ThemeDropdownSettingRow(
            title = stringResource(Res.string.screensaver_idle_title),
            value = stringResource(Res.string.screensaver_idle_minutes_fmt, prefs.normalizedIdleTimeoutMinutes),
            expanded = idleMenuOpen,
            onOpen = { idleMenuOpen = true },
            onDismiss = { idleMenuOpen = false },
            enabled = prefs.enabled,
            modifier = uniformRow.testTag("theme_screensaver_idle_picker"),
        ) {
            OledScreensaverPreferences.ALLOWED_IDLE_TIMEOUT_MINUTES.forEach { minutes ->
                InfinityMenuItem(
                    text = {
                        Text(
                            text = stringResource(Res.string.screensaver_idle_minutes_fmt, minutes),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    selected = prefs.normalizedIdleTimeoutMinutes == minutes,
                    onClick = {
                        onIdleMinutesSelect(minutes)
                        idleMenuOpen = false
                    },
                    modifier = Modifier.testTag("theme_screensaver_idle_${minutes}m"),
                )
            }
        }
        SettingsToggle(
            title = stringResource(Res.string.screensaver_show_clock_title),
            checked = prefs.showClock,
            onCheckedChange = onShowClockChange,
            enabled = prefs.enabled,
            modifier = uniformRow.testTag("theme_screensaver_show_clock_switch"),
        )
        ThemeDropdownSettingRow(
            title = stringResource(
                if (isDesktop) Res.string.screensaver_brightness_desktop_title else Res.string.screensaver_brightness_title,
            ),
            value = stringResource(brightnessOptions.first { it.first == prefs.brightness }.second),
            expanded = brightnessMenuOpen,
            onOpen = { brightnessMenuOpen = true },
            onDismiss = { brightnessMenuOpen = false },
            enabled = prefs.enabled,
            modifier = uniformRow.testTag("theme_screensaver_brightness_picker"),
        ) {
            brightnessOptions.forEach { (option, labelRes) ->
                InfinityMenuItem(
                    text = {
                        Text(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    selected = prefs.brightness == option,
                    onClick = {
                        onBrightnessSelect(option)
                        brightnessMenuOpen = false
                    },
                    modifier = Modifier.testTag("theme_screensaver_brightness_${option.name.lowercase()}"),
                )
            }
        }
        if (onPreview != null) {
            InfinitySettingsItem(
                title = stringResource(
                    if (isDesktop) Res.string.screensaver_launch_now_title else Res.string.screensaver_preview_title,
                ),
                onClick = onPreview,
                modifier = uniformRow.testTag("theme_screensaver_preview_row"),
                trailingContent = {
                    InfinityButton(
                        text = stringResource(Res.string.screensaver_launch_action_label),
                        onClick = onPreview,
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                    )
                },
            )
        }
    }
}

/** 外观设置闭合单选下拉行：行尾紧贴展开 [InfinityDropdownMenu]，保留原有取值无障碍语义。 */
@Composable
private fun ThemeDropdownSettingRow(
    title: String,
    value: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    menuContent: @Composable ColumnScope.() -> Unit,
) {
    val effectiveExpanded = expanded && enabled
    val animationsEnabled = rememberAnimationsEnabled()
    val chevronRotation by animateFloatAsState(
        targetValue = if (effectiveExpanded) 180f else 0f,
        animationSpec = tween(if (animationsEnabled) InfinityMotion.DurationShort else 0),
        label = "theme_dropdown_chevron",
    )
    InfinitySettingsItem(
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        onClick = onOpen,
        modifier = modifier
            .semantics { stateDescription = value }
            .infinityMenuHost(active = effectiveExpanded),
        trailingContent = {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InfinityScrollingLine(Modifier.widthIn(max = 160.dp)) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (effectiveExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    val isDesktopDropdown = LocalPlatformCapabilities.current.isDesktop
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = if (effectiveExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .then(if (isDesktopDropdown) Modifier.offset(x = 3.dp) else Modifier)
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }
                InfinityDropdownMenu(
                    expanded = effectiveExpanded,
                    onDismissRequest = onDismiss,
                    alignToAnchorEnd = true,
                    content = menuContent,
                )
            }
        },
    )
}

@Composable
private fun ThemeAppearanceSelector(
    selected: InfinityAppearance,
    onSelect: (InfinityAppearance) -> Unit,
) {
    val label = stringResource(Res.string.theme_appearance)
    InfinitySegmentedControl(
        segments = listOf(
            InfinitySegment(InfinityAppearance.CLASSIC, stringResource(Res.string.theme_appearance_classic), tag = "theme_appearance_classic"),
            InfinitySegment(InfinityAppearance.SILVER, stringResource(Res.string.theme_appearance_silver), tag = "theme_appearance_silver"),
        ),
        selected = selected,
        onSelect = onSelect,
        fillWidth = true,
        contentPadding = PaddingValues(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        modifier = Modifier.testTag("theme_appearance_selector").semantics { contentDescription = label },
    )
}

@Composable
private fun ThemeModeSelector(
    selectedMode: InfinityThemeMode,
    onModeSelect: (InfinityThemeMode) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val modes = listOf(
        Triple(InfinityThemeMode.SYSTEM, Icons.Rounded.BrightnessAuto, Res.string.settings_theme_system),
        Triple(InfinityThemeMode.LIGHT, Icons.Rounded.LightMode, Res.string.settings_theme_light),
        Triple(InfinityThemeMode.DARK, Icons.Rounded.DarkMode, Res.string.settings_theme_dark),
    )
    ThemeDropdownSettingRow(
        title = stringResource(Res.string.theme_mode),
        value = stringResource(modes.first { it.first == selectedMode }.third),
        expanded = menuOpen,
        onOpen = { menuOpen = true },
        onDismiss = { menuOpen = false },
        modifier = Modifier.testTag("theme_mode_picker"),
    ) {
        modes.forEach { (mode, icon, titleRes) ->
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(titleRes),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                selected = selectedMode == mode,
                onClick = {
                    onModeSelect(mode)
                    menuOpen = false
                },
                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
            )
        }
    }
}

/** 外观设置中的「聊天壁纸」缩略图入口行：实时反映当前壁纸预览与开关状态。 */
@Composable
private fun ThemeWallpaperEntryRow(
    config: ChatWallpaperConfig,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("theme_wallpaper_entry"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 52.dp)
                .clip(InfinityShapeTokens.Chip)
                .border(
                    width = 0.8.dp,
                    color = if (dark) InfinityPureWhite.copy(alpha = 0.16f) else scheme.outlineVariant.copy(alpha = 0.65f),
                    shape = InfinityShapeTokens.Chip,
                )
                .background(if (dark) LocalDeckSurfaces.current.dialogContainer else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (config.isActive) {
                ChatWallpaperLayer(
                    config = config.copy(blurDp = 0, dimFraction = (config.clampedDimFraction * 0.65f).coerceAtMost(0.45f)),
                    dark = dark,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Wallpaper,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(Res.string.wallpaper_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            InfinityMetaLine(
                segments = config.summarySegments(),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (config.isActive) {
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer.copy(alpha = if (dark) 0.45f else 0.72f),
            ) {
                Text(
                    text = stringResource(Res.string.wallpaper_entry_active_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dark) scheme.primary else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 触摸锁的解锁方式：两项短词互斥，以单行分段胶囊直接切换。 */
@Composable
private fun TouchLockUnlockSelector(
    selected: TouchLockUnlock,
    onSelect: (TouchLockUnlock) -> Unit,
) {
    val options = listOf(
        TouchLockUnlock.HOLD to Res.string.touch_lock_unlock_hold,
        TouchLockUnlock.SLIDE to Res.string.touch_lock_unlock_slide,
    )
    InfinitySegmentedControl(
        segments = options.map { (option, titleRes) ->
            InfinitySegment(
                value = option,
                label = stringResource(titleRes),
                tag = "theme_touch_lock_${option.name.lowercase()}",
            )
        },
        selected = selected,
        onSelect = onSelect,
        fillWidth = true,
        contentPadding = PaddingValues(horizontal = InfinitySpacing.RowHorizontal, vertical = 10.dp),
        modifier = Modifier.testTag("theme_touch_lock_selector"),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPaletteRow(
    selectedColor: Long?,
    recentCustomColors: List<Int>,
    onColorSelect: (Long?) -> Unit,
    onCustomColorApply: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    val presetValues = remember { InfinityPresetColors.map { it.value.toLong() } }
    val customSelected = selectedColor != null && selectedColor !in presetValues
    // 内置配色色块始终显示内置淡紫的主色，不随当前已选的强调色变化。
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val defaultColor = if (dark) InfinityDarkColorScheme.primary else InfinityLightColorScheme.primary
    // 内置配色、预设与自定义共 13 个色块，每行 5 个；末行用空位补齐，色块上下对齐。
    val columns = 5
    val swatches = InfinityPresetColors.size + 2
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
        maxItemsInEachRow = columns,
    ) {
        ColorChoice(
            color = defaultColor,
            selected = selectedColor == null,
            onClick = { onColorSelect(null) },
        )
        InfinityPresetColors.forEach { color ->
            ColorChoice(
                color = color,
                selected = selectedColor == color.value.toLong(),
                onClick = { onColorSelect(color.value.toLong()) },
            )
        }
        CustomColorChoice(
            color = selectedColor?.takeIf { customSelected }?.let { Color(it.toULong()) },
            onClick = { showPicker = true },
        )
        repeat((columns - swatches % columns) % columns) { Box(Modifier.size(48.dp)) }
    }
    val initial = (selectedColor?.let { Color(it.toULong()) } ?: defaultColor).toArgb()
    ThemeColorPickerSheet(
        show = showPicker,
        initialArgb = initial,
        recentColors = recentCustomColors,
        onApply = { argb ->
            onCustomColorApply(argb)
            showPicker = false
        },
        onDismiss = { showPicker = false },
    )
}

/** 自定义色块：未选自定义色时画一圈色相环，选中后显示该颜色并打勾。 */
@Composable
private fun CustomColorChoice(color: Color?, onClick: () -> Unit) {
    val label = stringResource(Res.string.theme_custom_color)
    val haptics = LocalInfinityHaptics.current
    val rainbow = remember { (0..6).map { Color.hsv(it * 60f % 360f, 0.85f, 1f) } }
    // 48dp 外盒撑触控区，按压反馈画在 34dp 圆内。
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }
            .selectable(
                selected = color != null,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = { haptics.select(false); onClick() },
            )
            .testTag("theme_custom_color"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(34.dp).pressFeedback(interaction, CircleShape)
                .background(if (color != null) SolidColor(color) else Brush.sweepGradient(rainbow))
                .then(if (color != null) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (color != null) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(18.dp))
            } else {
                Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** 对话流式输出超出一屏后的跟随策略选择器：按智能体 / 纯对话模式各自独立配置。 */
@Composable
private fun ChatStreamScrollModeSelector(
    isAgentMode: Boolean,
    selected: ChatStreamScrollMode,
    onSelect: (ChatStreamScrollMode) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val titleRes = if (isAgentMode) Res.string.chat_agent_scroll_setting_title else Res.string.chat_pure_scroll_setting_title
    val subtitleRes = if (isAgentMode) Res.string.chat_agent_scroll_setting_summary else Res.string.chat_pure_scroll_setting_summary
    val tagPrefix = if (isAgentMode) "theme_agent_scroll_mode" else "theme_chat_scroll_mode"
    val options = if (isAgentMode) {
        listOf(
            ChatStreamScrollMode.FOLLOW_TAIL to Res.string.chat_scroll_mode_follow_tail,
            ChatStreamScrollMode.STAY_AT_TURN_START to Res.string.chat_scroll_mode_stay_at_start,
        )
    } else {
        listOf(
            ChatStreamScrollMode.STAY_AT_TURN_START to Res.string.chat_scroll_mode_stay_at_start,
            ChatStreamScrollMode.FOLLOW_TAIL to Res.string.chat_scroll_mode_follow_tail,
        )
    }
    ThemeDropdownSettingRow(
        title = stringResource(titleRes),
        subtitle = stringResource(subtitleRes),
        value = stringResource(options.first { it.first == selected }.second),
        expanded = menuOpen,
        onOpen = { menuOpen = true },
        onDismiss = { menuOpen = false },
        modifier = Modifier.testTag("${tagPrefix}_picker"),
    ) {
        options.forEach { (mode, labelRes) ->
            val icon = when (mode) {
                ChatStreamScrollMode.FOLLOW_TAIL -> Icons.Rounded.ArrowDownward
                ChatStreamScrollMode.STAY_AT_TURN_START -> Icons.Rounded.AutoStories
            }
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(labelRes),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                selected = selected == mode,
                onClick = {
                    onSelect(mode)
                    menuOpen = false
                },
                modifier = Modifier.testTag("${tagPrefix}_${mode.name.lowercase()}"),
            )
        }
    }
}

/** 配色风格：决定种子色如何展开成整套配色（柔和 / 标准 / 明亮）；跟随系统取色时不可用。 */
@Composable
private fun SchemeStyleSelector(selected: InfinitySchemeStyle, enabled: Boolean, onSelect: (InfinitySchemeStyle) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val options = listOf(
        InfinitySchemeStyle.TONAL_SPOT to Res.string.theme_scheme_tonal_spot,
        InfinitySchemeStyle.FIDELITY to Res.string.theme_scheme_fidelity,
        InfinitySchemeStyle.BRIGHT to Res.string.theme_scheme_bright,
    )
    ThemeDropdownSettingRow(
        title = stringResource(Res.string.theme_scheme_style),
        value = stringResource(options.first { it.first == selected }.second),
        subtitle = if (enabled) null else stringResource(Res.string.theme_scheme_style_dynamic_note),
        enabled = enabled,
        expanded = menuOpen,
        onOpen = { menuOpen = true },
        onDismiss = { menuOpen = false },
        modifier = Modifier.testTag("theme_scheme_style_picker"),
    ) {
        options.forEach { (style, titleRes) ->
            val styleIcon = when (style) {
                InfinitySchemeStyle.TONAL_SPOT -> Icons.Rounded.Palette
                InfinitySchemeStyle.FIDELITY -> Icons.Rounded.Brush
                InfinitySchemeStyle.BRIGHT -> Icons.Rounded.WbSunny
            }
            InfinityMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = styleIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(titleRes),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                selected = selected == style,
                onClick = {
                    onSelect(style)
                    menuOpen = false
                },
                modifier = Modifier.testTag("theme_scheme_${style.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun ColorChoice(color: Color, selected: Boolean, onClick: () -> Unit) {
    val colorLabel = stringResource(Res.string.settings_batch1_color_description, "%06X".format(color.toArgb() and 0xFFFFFF))
    val haptics = LocalInfinityHaptics.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.size(48.dp).semantics { contentDescription = colorLabel }
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = { haptics.select(selected); onClick() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(34.dp).pressFeedback(interaction, CircleShape).background(color)
                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(18.dp))
            }
        }
    }
}
