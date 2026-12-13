package com.promenar.infinity.ui.browser

import android.content.Context
import android.os.Message
import android.view.ViewGroup
import android.webkit.WebView
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserPagePool
import kotlinx.coroutines.CoroutineScope

internal fun androidNewWindowTransportHandler(rawMessage: Any?, createTab: () -> PlatformBrowserTab): Boolean {
    val message = rawMessage as? Message ?: return false
    val transport = message.obj as? WebView.WebViewTransport ?: return false
    val tab = createTab() as? AgentBrowserTab ?: return false
    transport.webView = tab.webView
    message.sendToTarget()
    return true
}

/** Android 兼容构造入口：供既有测试与宿主传入 Application Context 直接构建会话。 */
internal fun AgentBrowserSession(
    app: Context,
    script: String,
    developerScript: String,
    scope: CoroutineScope,
    pool: BrowserPagePool,
): AgentBrowserSession = AgentBrowserSession(
    tabFactory = AndroidBrowserTabFactory(app),
    script = script,
    developerScript = developerScript,
    scope = scope,
    pool = pool,
    onNewWindowTransport = ::androidNewWindowTransportHandler,
)

/** 供现有 Android 界面挂载；切换标签会触发 control.state，界面可重新取得当前 WebView。 */
val AgentBrowserSession.webView: WebView
    get() {
        // 兼容界面 onRelease 的 parent 查询；销毁后仅返回已经分离的旧实例，绝不重建。
        if (isDestroyed) {
            return (lastExposedPlatformView as? WebView)
                ?: throw BrowserActionException("NO_PAGE", "浏览器会话已关闭。")
        }
        val tab = currentTab() as? AgentBrowserTab
            ?: throw BrowserActionException("NO_PAGE", "当前会话未绑定 Android WebView。")
        return tab.webView.also { lastExposedPlatformView = it }
    }

/** 配额全被保护时返回 null，界面显示容量提示并允许关闭标签后重试。 */
fun AgentBrowserSession.currentWebViewOrNull(): WebView? {
    val tab = currentTabOrNull() as? AgentBrowserTab ?: return null
    return tab.webView.also { lastExposedPlatformView = it }
}

internal fun AgentBrowserSession.attach(parent: ViewGroup, viewport: BrowserComposeViewport) {
    val tab = currentTab() as? AgentBrowserTab ?: return
    tab.attach(parent, viewport)
}

fun AgentBrowserSession.allowWindowCapture(parent: ViewGroup, allowed: Boolean) {
    activeTabs()
        .filterIsInstance<AgentBrowserTab>()
        .firstOrNull { it.webView.parent === parent }
        ?.allowWindowCapture(parent, allowed)
}

fun AgentBrowserSession.detach(parent: ViewGroup) {
    activeTabs()
        .filterIsInstance<AgentBrowserTab>()
        .firstOrNull { it.webView.parent === parent }
        ?.detach()
}
