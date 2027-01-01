package com.promenar.infinity.ui.common.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalView

/**
 * Android 端屏幕绝对坐标换算：
 * 以已裁剪视口的 `coords.boundsInRoot()` 平移 `LocalView.getLocationOnScreen`，
 * 避免对 `boundsInWindow()` 再次叠加屏幕坐标导致双重偏移，同时对齐 Activity 与 Dialog/Sheet 跨窗口坐标系。
 */
@Composable
actual fun rememberScreenBoundsConverter(): (LayoutCoordinates) -> Rect {
    val view = LocalView.current
    val location = remember(view) { IntArray(2) }
    return remember(view) {
        { coords ->
            if (!coords.isAttached) {
                Rect.Zero
            } else {
                val rootBounds = coords.boundsInRoot()
                if (rootBounds.isEmpty) {
                    Rect.Zero
                } else {
                    view.getLocationOnScreen(location)
                    rootBoundsToScreenRect(rootBounds, location[0], location[1])
                }
            }
        }
    }
}
