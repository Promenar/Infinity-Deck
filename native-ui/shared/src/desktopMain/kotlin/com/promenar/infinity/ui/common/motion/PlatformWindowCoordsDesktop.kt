package com.promenar.infinity.ui.common.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot

/** Desktop 同窗内直接返回已裁剪视口的 `coords.boundsInRoot()`。 */
@Composable
actual fun rememberScreenBoundsConverter(): (LayoutCoordinates) -> Rect = remember {
    { coords ->
        if (!coords.isAttached) Rect.Zero else coords.boundsInRoot()
    }
}
