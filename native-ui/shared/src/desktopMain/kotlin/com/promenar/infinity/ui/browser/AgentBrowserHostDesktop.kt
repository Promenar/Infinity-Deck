package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BrowserAvailability
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.platform.DesktopPlatformAssets
import com.promenar.infinity.platform.PlatformAssets

/** 检查 macOS 原生 WebKit 桥 (`libwkbridge.dylib`) 是否可用。 */
fun desktopBrowserAvailability(): BrowserAvailability =
    if (runCatching { WkBridgeNative.load() }.isSuccess) {
        BrowserAvailability.Supported
    } else {
        BrowserAvailability.Unsupported(null)
    }

/** 创建桌面端 Agent 浏览器宿主，接入真实 macOS WKWebView 内嵌与离屏运行时。 */
fun createDesktopAgentBrowserHost(
    assets: PlatformAssets = DesktopPlatformAssets(),
): AgentBrowserHost = AgentBrowserHost(
    assets = assets,
    tabFactory = DesktopBrowserTabFactory(),
    availabilityProvider = ::desktopBrowserAvailability,
)

internal object DefaultDesktopAgentBrowserHost {
    val instance: AgentBrowserHost by lazy { createDesktopAgentBrowserHost() }
}
