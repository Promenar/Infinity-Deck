package com.promenar.infinity.ui.production

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.ui.graphics.vector.ImageVector
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.production_panel_title
import org.jetbrains.compose.resources.StringResource

/** 功能面板入口桌面端实现。 */
actual object ProductionPanelEntry {
    actual val title: StringResource = Res.string.production_panel_title
    actual val icon: ImageVector get() = Icons.Rounded.Movie
}
