package com.promenar.infinity.ui.common

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner

@Composable
internal actual fun PlatformAdaptiveWindowBackHost(content: @Composable () -> Unit) {
    val view = LocalView.current
    val owner = remember(view) { view.findViewTreeOnBackPressedDispatcherOwner() }
    val events = remember(view) { view.findViewTreeNavigationEventDispatcherOwner() }
    val provided = listOfNotNull(
        owner?.let { LocalOnBackPressedDispatcherOwner provides it },
        events?.let { LocalNavigationEventDispatcherOwner provides it },
    )
    CompositionLocalProvider(*provided.toTypedArray(), content = content)
}

@Composable
internal actual fun PlatformAdaptiveBackHost(
    active: Boolean,
    content: @Composable () -> Unit,
) {
    val parent = LocalOnBackPressedDispatcherOwner.current
    val parentEvents = LocalNavigationEventDispatcherOwner.current
    if (parent == null && parentEvents == null) {
        content()
        return
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val inert = remember(lifecycleOwner) {
        // 两个调度器都是没有输入来源的根调度器，系统返回不会派发到这里。
        object : OnBackPressedDispatcherOwner, NavigationEventDispatcherOwner {
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val navigationEventDispatcher = NavigationEventDispatcher()
            override val lifecycle: Lifecycle get() = lifecycleOwner.lifecycle
        }
    }
    val provided = listOfNotNull(
        parent?.let { LocalOnBackPressedDispatcherOwner provides if (active) it else inert },
        parentEvents?.let { LocalNavigationEventDispatcherOwner provides if (active) it else inert },
    )
    CompositionLocalProvider(*provided.toTypedArray(), content = content)
}
