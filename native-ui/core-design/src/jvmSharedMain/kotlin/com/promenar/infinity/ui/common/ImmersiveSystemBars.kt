package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable

/**
 * 应用级沉浸：[enabled] 为 true 时隐藏所在窗口（对话框或 Activity）的状态栏与导航栏，
 * 从屏幕边缘滑动可临时唤出；离开组合或改为 false 时恢复。桌面端为空实现。
 */
@Composable
fun ImmersiveSystemBars(enabled: Boolean = true) {
    PlatformImmersiveSystemBarsEffect(enabled)
}

@Composable
internal expect fun PlatformImmersiveSystemBarsEffect(enabled: Boolean)
