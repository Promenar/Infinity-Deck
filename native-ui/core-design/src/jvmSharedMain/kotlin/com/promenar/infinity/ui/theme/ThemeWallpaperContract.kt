package com.promenar.infinity.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.promenar.infinity.platform.KeyValueEditor

/**
 * 可插拔的宿主背景/壁纸配置契约（例如 Infinity Deck 的聊天壁纸）。
 * `:core-design` 只持有抽象状态与可选适配器，不引入任何壁纸预设资产、图片存储或渲染画布。
 */
@Immutable
interface ThemeWallpaperSpec {
    val isActive: Boolean get() = false
}

/** 未安装壁纸模块时的零开销默认配置。 */
@Immutable
data object NoThemeWallpaper : ThemeWallpaperSpec

/** 通用背景/壁纸状态注入点；宿主可通过 [ThemeWallpaperAdapter.ProvideLocals] 同步桥接自有 CompositionLocal。 */
val LocalThemeWallpaper = staticCompositionLocalOf<ThemeWallpaperSpec> { NoThemeWallpaper }

/** 宿主壁纸偏好的持久化与组合注入适配器。 */
interface ThemeWallpaperAdapter {
    val default: ThemeWallpaperSpec
    val preferenceKeys: Set<String>
    fun read(snapshot: Map<String, Any?>): ThemeWallpaperSpec
    fun write(editor: KeyValueEditor, value: ThemeWallpaperSpec): ThemeWallpaperSpec

    @Composable
    fun ProvideLocals(value: ThemeWallpaperSpec, content: @Composable () -> Unit) {
        content()
    }
}

object NoopThemeWallpaperAdapter : ThemeWallpaperAdapter {
    override val default: ThemeWallpaperSpec = NoThemeWallpaper
    override val preferenceKeys: Set<String> = emptySet()
    override fun read(snapshot: Map<String, Any?>): ThemeWallpaperSpec = NoThemeWallpaper
    override fun write(editor: KeyValueEditor, value: ThemeWallpaperSpec): ThemeWallpaperSpec = value
}

/** 全局壁纸适配器注册表：Infinity Deck 启动或加载 `ChatWallpaperConfig` 时注册，Infinity Voice 保持零耦合。 */
object ThemeWallpaperRegistry {
    @Volatile
    private var currentAdapter: ThemeWallpaperAdapter = NoopThemeWallpaperAdapter

    val isRegistered: Boolean
        get() = currentAdapter !== NoopThemeWallpaperAdapter

    fun register(adapter: ThemeWallpaperAdapter) {
        currentAdapter = adapter
    }

    fun current(): ThemeWallpaperAdapter = currentAdapter

    fun resetForTesting() {
        currentAdapter = NoopThemeWallpaperAdapter
    }
}
