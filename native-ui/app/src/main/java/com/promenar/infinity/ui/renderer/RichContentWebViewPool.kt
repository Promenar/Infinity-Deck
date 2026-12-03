package com.promenar.infinity.ui.renderer

import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView

object RichContentWebViewPool {
    private const val MAX_POOL_SIZE = 3
    private val pool = ArrayDeque<WebView>(MAX_POOL_SIZE)
    private var totalCreated = 0

    /** 主线程空闲期预热 1 个隔离配置好的 WebView 实例；仅持有 applicationContext，避免泄漏 Activity。 */
    fun prewarm(context: Context) {
        if (Looper.myLooper() != Looper.getMainLooper()) return
        if (pool.isNotEmpty()) return
        runCatching {
            val appContext = context.applicationContext
            val webView = createWebView(appContext).apply {
                visibility = View.GONE
            }
            totalCreated++
            pool.addLast(webView)
        }
    }

    fun acquire(context: Context): WebView {
        val webView = pool.removeFirstOrNull()
        if (webView != null) {
            (webView.parent as? ViewGroup)?.removeView(webView)
            (webView.context as? MutableContextWrapper)?.baseContext = context
            webView.visibility = View.VISIBLE
            return webView
        }
        totalCreated++
        return createWebView(context)
    }

    fun release(webView: WebView) {
        val appContext = webView.context.applicationContext
        (webView.parent as? ViewGroup)?.removeView(webView)
        (webView.context as? MutableContextWrapper)?.baseContext = appContext
        webView.visibility = View.GONE
        webView.stopLoading()
        webView.webViewClient = RichContentWebViewClient(appContext)
        webView.loadUrl("about:blank")
        webView.clearHistory()
        if (pool.size < MAX_POOL_SIZE) {
            pool.addLast(webView)
        } else {
            webView.destroy()
        }
    }

    fun destroyAll() {
        pool.forEach { it.destroy() }
        pool.clear()
    }

    @Suppress("DEPRECATION")
    private fun createWebView(context: Context): WebView {
        val appContext = context.applicationContext
        return WebView(MutableContextWrapper(context)).apply {
            // 使用 MATCH_PARENT 而非 WRAP_CONTENT，避免 WebView 内部测量时
            // scrollHeight 返回无约束视口高度（数千 px），被 maxHeight 钳制后造成大面积空白
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            // 所有资源由安全客户端返回，禁止 Chromium 自行联网绕过 DNS/重定向门禁。
            settings.blockNetworkLoads = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.domStorageEnabled = false
            settings.databaseEnabled = false
            settings.setGeolocationEnabled(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = true
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            setBackgroundColor(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            webViewClient = RichContentWebViewClient(appContext)
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest) { request.deny() }
            }
        }
    }
}
