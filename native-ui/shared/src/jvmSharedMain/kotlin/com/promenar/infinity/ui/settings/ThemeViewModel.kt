package com.promenar.infinity.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.theme.ChatStreamScrollMode
import com.promenar.infinity.ui.theme.ComposerGlowStyle
import com.promenar.infinity.ui.theme.ComposerSurfaceStyle
import com.promenar.infinity.ui.theme.DesktopScreensaverDisplayScope
import com.promenar.infinity.ui.theme.EmptyChatStyle
import com.promenar.infinity.ui.theme.GenerationIndicatorStyle
import com.promenar.infinity.ui.theme.InfinityColorSource
import com.promenar.infinity.ui.theme.InfinitySchemeStyle
import com.promenar.infinity.ui.theme.InfinityAppearance
import com.promenar.infinity.ui.theme.InfinityThemeMode
import com.promenar.infinity.ui.theme.InfinityThemePreferences
import com.promenar.infinity.ui.theme.OledScreensaverBrightness
import com.promenar.infinity.ui.theme.OledScreensaverTrigger
import com.promenar.infinity.ui.theme.ThemePreferenceStore
import com.promenar.infinity.ui.theme.TouchLockUnlock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

data class ThemeUiState(
    val preferences: InfinityThemePreferences = InfinityThemePreferences(),
    val dynamicColorAvailable: Boolean = false,
)

class ThemeViewModel(
    private val store: ThemePreferenceStore,
    val dynamicColorAvailable: Boolean = defaultPlatformCapabilities().supportsSystemDynamicColor,
    val wallpaperAssetStore: WallpaperAssetStore? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ThemeUiState(
            preferences = store.state.value,
            dynamicColorAvailable = dynamicColorAvailable,
        ),
    )
    val uiState: StateFlow<ThemeUiState> = _uiState.asStateFlow()

    init {
        store.state.onEach { prefs ->
            _uiState.value = _uiState.value.copy(preferences = prefs)
        }.launchIn(viewModelScope)
    }

    fun setAppearance(appearance: InfinityAppearance) = store.setAppearance(appearance)

    fun setThemeMode(mode: InfinityThemeMode) {
        store.setMode(mode)
    }

    fun setColorSource(source: InfinityColorSource) {
        if (source == InfinityColorSource.DYNAMIC && !dynamicColorAvailable) {
            return
        }
        store.setColorSource(source)
    }

    fun setPrimaryColor(color: Long?) {
        store.setPrimaryColor(color)
        store.setColorSource(InfinityColorSource.INFINITY)
    }

    /** 应用自定义取色：作为种子色写入，并记进最近使用。 */
    fun applyCustomColor(argb: Int) {
        store.rememberCustomColor(argb)
        setPrimaryColor(Color(argb).value.toLong())
    }

    fun setSchemeStyle(style: InfinitySchemeStyle) {
        store.setSchemeStyle(style)
    }

    fun setComposerGlowStyle(style: ComposerGlowStyle) {
        store.setComposerGlowStyle(style)
    }

    fun setGenerationIndicatorStyle(style: GenerationIndicatorStyle) {
        store.setGenerationIndicatorStyle(style)
    }

    fun setTheaterComposerGlowStyle(style: ComposerGlowStyle?) {
        store.setTheaterComposerGlowStyle(style)
    }

    fun setTheaterGenerationIndicatorStyle(style: GenerationIndicatorStyle?) {
        store.setTheaterGenerationIndicatorStyle(style)
    }

    fun setEmptyChatStyle(style: EmptyChatStyle) {
        store.setEmptyChatStyle(style)
    }

    fun setRunDockScope(enabled: Boolean) {
        store.setRunDockScope(enabled)
    }

    fun setScopeDigits(enabled: Boolean) {
        store.setScopeDigits(enabled)
    }

    fun setComposerSurfaceStyle(style: ComposerSurfaceStyle) {
        store.setComposerSurfaceStyle(style)
    }

    fun setGlassLightInfiltration(enabled: Boolean) {
        store.setGlassLightInfiltration(enabled)
    }

    fun setPureBlack(enabled: Boolean) {
        store.setPureBlack(enabled)
    }

    fun setTextScaleEnabled(enabled: Boolean) {
        store.setTextScale(enabled)
    }

    fun setTextScale(scale: Float) {
        store.setTextScale(store.state.value.textScaleEnabled, scale)
    }

    fun setCollapseFinishedTurns(enabled: Boolean) {
        store.setCollapseFinishedTurns(enabled)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        store.setHapticsEnabled(enabled)
    }

    fun setStatusHapticsEnabled(enabled: Boolean) {
        store.setStatusHapticsEnabled(enabled)
    }

    fun setRichHapticsEnabled(enabled: Boolean) {
        store.setRichHapticsEnabled(enabled)
    }

    fun setStreamingHapticsEnabled(enabled: Boolean) {
        store.setStreamingHapticsEnabled(enabled)
    }

    fun setTouchLockUnlock(unlock: TouchLockUnlock) {
        store.setTouchLockUnlock(unlock)
    }

    fun setScreensaverEnabled(enabled: Boolean) {
        store.setScreensaverEnabled(enabled)
    }

    fun setScreensaverTrigger(trigger: OledScreensaverTrigger) {
        store.setScreensaverTrigger(trigger)
    }

    fun setScreensaverDisplayScope(scope: DesktopScreensaverDisplayScope) {
        store.setScreensaverDisplayScope(scope)
    }

    fun setScreensaverIdleMinutes(minutes: Int) {
        store.setScreensaverIdleMinutes(minutes)
    }

    fun setScreensaverShowClock(showClock: Boolean) {
        store.setScreensaverShowClock(showClock)
    }

    fun setScreensaverBrightness(brightness: OledScreensaverBrightness) {
        store.setScreensaverBrightness(brightness)
    }

    fun setTurnTopAnchorEnabled(enabled: Boolean) {
        store.setTurnTopAnchorEnabled(enabled)
    }

    fun setAgentStreamScrollMode(mode: ChatStreamScrollMode) {
        store.setAgentStreamScrollMode(mode)
    }

    fun setChatStreamScrollMode(mode: ChatStreamScrollMode) {
        store.setChatStreamScrollMode(mode)
    }

    companion object {
        fun provideFactory(
            store: ThemePreferenceStore,
            dynamicColorAvailable: Boolean = defaultPlatformCapabilities().supportsSystemDynamicColor,
            wallpaperAssetStore: WallpaperAssetStore? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ThemeViewModel(store, dynamicColorAvailable, wallpaperAssetStore) }
        }
    }
}
