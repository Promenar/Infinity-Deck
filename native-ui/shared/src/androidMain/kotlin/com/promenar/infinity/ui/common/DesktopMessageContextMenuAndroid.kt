package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun Modifier.desktopMessageContextMenu(
    actions: DesktopMessageContextMenuActions?,
): Modifier = this

@Composable
internal actual fun Modifier.desktopEditablePasteContextMenu(
    enabled: Boolean,
    allowImages: Boolean,
    onPasteImages: ((List<com.promenar.infinity.ui.chat.PlatformChatUri>) -> Unit)?,
    onPasteText: (String) -> Unit,
): Modifier = this
