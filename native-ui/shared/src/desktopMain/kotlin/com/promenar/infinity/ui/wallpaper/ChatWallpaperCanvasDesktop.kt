package com.promenar.infinity.ui.wallpaper

import androidx.compose.runtime.Composable
import com.promenar.infinity.data.wallpaper.WallpaperAssetStore

@Composable
internal actual fun rememberPlatformWallpaperAssetStore(): WallpaperAssetStore? =
    LocalWallpaperAssetStore.current
