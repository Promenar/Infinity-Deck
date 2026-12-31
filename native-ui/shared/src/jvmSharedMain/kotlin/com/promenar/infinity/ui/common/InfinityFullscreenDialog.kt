package com.promenar.infinity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import com.promenar.infinity.platform.platformFullscreenDialogProperties
import com.promenar.infinity.platform.PlatformDialogWindowEffect
import com.promenar.infinity.platform.PlatformSystemBarEffect

/**
 * 铺满整屏的对话框：窗口延伸到系统栏下方、不压暗背后界面，并按 [systemBarColor] 的明暗
 * 设置状态栏与导航栏图标颜色。系统栏留白由内容自己处理：顶栏背景应延伸到状态栏下方，且与 [systemBarColor] 同色。
 */
@Composable
fun InfinityFullscreenDialog(
    onDismissRequest: () -> Unit,
    systemBarColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentTransition: Boolean = false,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = platformFullscreenDialogProperties(contentTransition),
    ) {
        PlatformDialogWindowEffect(dimAmount = 0f, fullscreen = true)
        PlatformSystemBarEffect(darkTheme = systemBarColor.luminance() <= 0.5f)
        CompositionLocalProvider(
            LocalRowHeightGroup provides null,
            LocalInfinityOverlayDismiss provides onDismissRequest,
        ) {
            Box(Modifier.fillMaxSize().infinityDismissOnEscape(onDismiss = onDismissRequest)) {
                content()
            }
        }
    }
}
