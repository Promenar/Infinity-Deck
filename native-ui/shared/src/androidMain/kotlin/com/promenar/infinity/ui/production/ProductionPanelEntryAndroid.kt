package com.promenar.infinity.ui.production

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.ui.graphics.vector.ImageVector
import com.promenar.infinity.R
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.production_panel_title
import org.jetbrains.compose.resources.StringResource

/** 功能面板入口 Android 实现：保留 `titleRes: Int` 兼容既有 Android 调用方。 */
actual object ProductionPanelEntry {
    actual val title: StringResource = Res.string.production_panel_title
    val titleRes: Int = R.string.production_panel_title
    actual val icon: ImageVector get() = Icons.Rounded.Movie
}
