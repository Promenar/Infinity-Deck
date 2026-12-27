package com.promenar.infinity.ui.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.browser_capacity_title
import com.promenar.infinity.resources.browser_dev_capacity
import com.promenar.infinity.ui.renderer.LocalDesktopWindowTitle
import com.promenar.infinity.ui.renderer.resolveDesktopHostWindowTitle
import org.jetbrains.compose.resources.stringResource

/** 独立预览或未注入 [LocalAgentBrowserHost] 时的兼容兜底；主会话路由已由 `ChatDesktopEntry` 提供 `graph.agentBrowser`。 */
@Composable
internal actual fun rememberPlatformAgentBrowserHost(): AgentBrowserHost = remember {
    DefaultDesktopAgentBrowserHost.instance
}

@Composable
internal actual fun rememberPlatformOpenWebViewUpdate(): () -> Unit {
    val uiActions = LocalPlatformUiActions.current
    return remember(uiActions) {
        { uiActions.openExternalUrl("https://webkit.org/") }
    }
}

private data class DesktopViewportBounds(val x: Double = 0.0, val y: Double = 0.0, val w: Double = 0.0, val h: Double = 0.0)

/**
 * macOS 原生 WKWebView 宿主页：
 * - 将当前标签页绑定至宿主 AWT/NSWindow，实时同步 Compose 窗口坐标到原生 `WkBridgeNative.setBounds`；
 * - 弹层/抽屉遮挡时同步 `WkBridgeNative.setOverlayActive(true)` 并隐藏内嵌视图，确保上层 Compose 交互不被截获；
 * - 无头环境或未命中原生窗口时自动回退显示真实离屏 WKWebView 的高清快照。
 */
@Composable
internal actual fun PlatformBrowserWebViewHost(
    session: AgentBrowserSession,
    currentTabId: String?,
    modifier: Modifier,
) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest))
        return
    }
    val density = LocalDensity.current
    val preferredTitle = LocalDesktopWindowTitle.current
    val occluded = LocalBrowserWindowOccluded.current

    LaunchedEffect(occluded) {
        runCatching { WkBridgeNative.setOverlayActive(occluded) }
    }

    key(session, currentTabId) {
        val tab = remember(session, currentTabId) { session.currentTabOrNull() as? DesktopAgentBrowserTab }
        if (tab == null) {
            BrowserNotice(
                title = stringResource(Res.string.browser_capacity_title),
                detail = stringResource(Res.string.browser_dev_capacity),
            )
            return@key
        }

        val embeddedActive by tab.embeddedActive.collectAsState()
        val previewBitmap by tab.previewBitmap.collectAsState()
        var lastBoundsPt by remember { mutableStateOf(DesktopViewportBounds()) }

        LaunchedEffect(tab, occluded, lastBoundsPt) {
            tab.updateBounds(lastBoundsPt.x, lastBoundsPt.y, lastBoundsPt.w, lastBoundsPt.h, occluded)
        }

        DisposableEffect(tab) {
            onDispose {
                tab.detach()
                runCatching { WkBridgeNative.setOverlayActive(false) }
            }
        }

        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .onGloballyPositioned { coordinates ->
                    val rect = coordinates.boundsInWindow()
                    val scale = density.density.toDouble().coerceAtLeast(1.0)
                    val next = DesktopViewportBounds(
                        x = rect.left / scale,
                        y = rect.top / scale,
                        w = rect.width / scale,
                        h = rect.height / scale,
                    )
                    if (next != lastBoundsPt) {
                        lastBoundsPt = next
                    }
                    val windowTitle = resolveDesktopHostWindowTitle(preferredTitle)
                    tab.attachWindow(windowTitle, next.x, next.y, next.w, next.h, occluded)
                },
            contentAlignment = Alignment.Center,
        ) {
            val fallback = previewBitmap
            if (!embeddedActive && fallback != null) {
                Image(
                    bitmap = fallback,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
