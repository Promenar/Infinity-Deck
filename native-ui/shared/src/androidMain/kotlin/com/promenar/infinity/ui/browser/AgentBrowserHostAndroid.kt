package com.promenar.infinity.ui.browser

import android.content.Context
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.promenar.infinity.data.browser.BrowserAvailability
import com.promenar.infinity.platform.PlatformAssets
import com.promenar.infinity.platform.normalizedAssetPath
import java.io.InputStream

private class ContextBrowserAssets(
    private val context: Context,
) : PlatformAssets {
    override fun open(relativePath: String): InputStream =
        context.assets.open(normalizedAssetPath(relativePath))

    override fun exists(relativePath: String): Boolean =
        runCatching { open(relativePath).use { true } }.getOrDefault(false)

    override fun list(relativeDir: String): List<String> =
        context.assets.list(normalizedAssetPath(relativeDir))?.toList().orEmpty()
}

/** Android 兼容构造入口：由 `InfinityApplication` 以应用 Context 初始化。 */
fun AgentBrowserHost(app: Context): AgentBrowserHost = AgentBrowserHost(
    assets = ContextBrowserAssets(app),
    tabFactory = AndroidBrowserTabFactory(app),
    availabilityProvider = { browserAvailability(app) },
    onNewWindowTransport = ::androidNewWindowTransportHandler,
)

/** 浏览器依赖 WebView 多配置文件隔离 Cookie 与存储；不支持时整个功能不可用。 */
fun browserAvailability(context: Context): BrowserAvailability {
    val provider = runCatching { WebViewCompat.getCurrentWebViewPackage(context) }.getOrNull()
        ?: return BrowserAvailability.Unsupported(null)
    val supported = runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
    return if (supported) BrowserAvailability.Supported else BrowserAvailability.Unsupported(provider.versionName)
}
