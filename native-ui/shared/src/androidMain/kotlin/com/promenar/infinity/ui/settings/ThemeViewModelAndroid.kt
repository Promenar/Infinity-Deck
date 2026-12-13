package com.promenar.infinity.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication

/** Android 兼容工厂：从 [InfinityApplication] 装配共享主题偏好与壁纸仓储。 */
fun ThemeViewModel.Companion.factory(application: Application): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    return provideFactory(
        store = app.themePreferenceStore,
        wallpaperAssetStore = app.wallpaperAssetStore,
    )
}
