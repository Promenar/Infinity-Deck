package com.promenar.infinity.ui.wallpaper

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore

@Composable
internal actual fun rememberPlatformWallpaperAssetStore(): WallpaperAssetStore? {
    LocalWallpaperAssetStore.current?.let { return it }
    if (LocalInspectionMode.current) return null
    return (LocalContext.current.applicationContext as? InfinityApplication)?.wallpaperAssetStore
}
