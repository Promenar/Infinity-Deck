package com.promenar.infinity.ui.common

import androidx.compose.runtime.Composable

/** 独立窗口（对话框与上滑面板）返回调度桥：Android 切回当前窗口视图树上的返回调度器，桌面端直通。 */
@Composable
internal expect fun PlatformAdaptiveWindowBackHost(content: @Composable () -> Unit)

/**
 * 分层返回调度桥：[active] 为 false 时隔离被遮挡层内的系统返回处理器。
 * Android 保留 `OnBackPressedDispatcher` 与 `NavigationEventDispatcher` 隔离分发；
 * 桌面端协同 `BackHandler` 与 Esc 关闭路径。
 */
@Composable
internal expect fun PlatformAdaptiveBackHost(
    active: Boolean,
    content: @Composable () -> Unit,
)
