package com.promenar.infinity.platform

/**
 * Infinity Voice 跨端平台能力集：
 * 基于各端系统基线开启本地 GGUF 摘要推理，并在桌面端启用 WKWebView 渲染支持。
 */
public fun voicePlatformCapabilities(): PlatformCapabilities {
    val baseline = PlatformCapabilitiesBaseline.capabilities()
    return baseline.copy(
        supportsLocalGgufInference = true,
        supportsWkWebViewBrowser = baseline.isDesktop,
    )
}
