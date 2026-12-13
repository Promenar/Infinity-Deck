package com.promenar.infinity.ui.browser

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.webkit.WebViewCompat
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.browser_capacity_title
import com.promenar.infinity.resources.browser_dev_capacity
import kotlin.math.ceil
import kotlin.math.floor
import org.jetbrains.compose.resources.stringResource

@Composable
internal actual fun rememberPlatformAgentBrowserHost(): AgentBrowserHost {
    val context = LocalContext.current
    return remember(context) { (context.applicationContext as InfinityApplication).agentBrowser }
}

@Composable
internal actual fun rememberPlatformOpenWebViewUpdate(): () -> Unit {
    val context = LocalContext.current
    return remember(context) { { openWebViewStore(context) } }
}

internal fun handoffTitle(reason: BrowserHandoffReason): Int = when (reason) {
    BrowserHandoffReason.LOGIN -> R.string.browser_handoff_login
    BrowserHandoffReason.PAYMENT -> R.string.browser_handoff_payment
    BrowserHandoffReason.VERIFICATION -> R.string.browser_handoff_verification
}

/**
 * 把会话当前标签的 WebView 挂进一个容器；切换标签后重新挂载，离开组合时交还给会话离屏保持。
 * 页面配额已满、当前标签拿不到 WebView 时显示配额提示。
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
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val allowCapture = LocalBrowserWindowCaptureAllowed.current && !LocalBrowserWindowOccluded.current &&
        lifecycle == Lifecycle.State.RESUMED
    key(session, currentTabId) {
        val viewport = remember { BrowserComposeViewport() }
        if (session.currentWebViewOrNull() == null) {
            BrowserNotice(
                title = stringResource(Res.string.browser_capacity_title),
                detail = stringResource(Res.string.browser_dev_capacity),
            )
        } else {
            AndroidView(
                factory = { FrameLayout(it) },
                modifier = modifier.onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInWindow()
                    viewport.update(
                        Rect(
                            ceil(bounds.left).toInt(),
                            ceil(bounds.top).toInt(),
                            floor(bounds.right).toInt(),
                            floor(bounds.bottom).toInt(),
                        ).takeUnless(Rect::isEmpty),
                    )
                },
                update = { container ->
                    val page = session.currentWebViewOrNull()
                    if (page != null && page.parent !== container && (allowCapture || page.parent == null)) {
                        session.detach(container)
                        session.attach(container, viewport)
                    }
                    session.allowWindowCapture(container, allowCapture)
                },
                onRelease = { container -> session.detach(container) },
            )
        }
    }
}

private fun openWebViewStore(context: Context) {
    val pkg = runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.packageName }.getOrNull() ?: "com.google.android.webview"
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (_: ActivityNotFoundException) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
