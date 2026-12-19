package com.promenar.infinity.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import java.awt.Cursor

private val HorizontalResizePointerIcon: PointerIcon =
    PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR))

actual fun Modifier.infinityPointerHorizontalResize(enabled: Boolean): Modifier =
    if (enabled) pointerHoverIcon(HorizontalResizePointerIcon) else this
