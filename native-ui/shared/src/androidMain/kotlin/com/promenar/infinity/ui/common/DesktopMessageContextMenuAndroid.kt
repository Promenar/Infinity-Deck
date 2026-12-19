package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun Modifier.desktopMessageContextMenu(
    actions: DesktopMessageContextMenuActions?,
): Modifier = this
