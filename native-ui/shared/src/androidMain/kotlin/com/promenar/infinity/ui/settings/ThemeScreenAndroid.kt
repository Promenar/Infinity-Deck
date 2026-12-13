package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.promenar.infinity.InfinityApplication

/** Android 顶层兼容入口：从 [InfinityApplication] 装配共享偏好与壁纸仓储。 */
@Composable
fun ThemeScreen(
    onNavigateBack: () -> Unit,
    onOpenWallpaper: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as InfinityApplication
    ThemeScreen(
        store = app.themePreferenceStore,
        onNavigateBack = onNavigateBack,
        onOpenWallpaper = onOpenWallpaper,
        wallpaperAssetStore = app.wallpaperAssetStore,
    )
}
