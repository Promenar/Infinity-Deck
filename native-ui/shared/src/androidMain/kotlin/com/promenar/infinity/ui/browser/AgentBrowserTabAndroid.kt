package com.promenar.infinity.ui.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import com.promenar.infinity.R
import com.promenar.infinity.data.browser.BROWSER_HANDOFF_TIMEOUT_MS
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserActionKind
import com.promenar.infinity.data.browser.BrowserAgentAction
import com.promenar.infinity.data.browser.BrowserConsoleBuffer
import com.promenar.infinity.data.browser.BrowserConsoleEntry
import com.promenar.infinity.data.browser.BrowserControl
import com.promenar.infinity.data.browser.BrowserDisplayMode
import com.promenar.infinity.data.browser.BrowserElement
import com.promenar.infinity.data.browser.BrowserFieldPolicy
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserMode
import com.promenar.infinity.data.browser.BrowserNetworkBuffer
import com.promenar.infinity.data.browser.BrowserNetworkEntry
import com.promenar.infinity.data.browser.BrowserOperationLifetime
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserSnapshot
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.data.browser.parseBrowserElement
import com.promenar.infinity.data.browser.parseBrowserSnapshot
import com.promenar.infinity.data.browser.withBrowserTimeout
import com.promenar.infinity.data.tailnet.WebViewTailnetProxy
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal class AndroidBrowserTabFactory(
    private val app: Context,
) : PlatformBrowserTabFactory {
    override fun create(
        script: String,
        control: BrowserControl,
        developerScript: String,
        onPageChanged: (BrowserUiState) -> Unit,
        assertCurrent: () -> Unit,
        onNewWindow: (Any?) -> Boolean,
        onRenderGone: () -> Unit,
    ): PlatformBrowserTab = AgentBrowserTab(
        app = app,
        script = script,
        control = control,
        developerScript = developerScript,
        onPageChanged = onPageChanged,
        assertCurrent = assertCurrent,
        onNewWindow = { message -> onNewWindow(message) },
        onRenderGone = onRenderGone,
    )
}

/**
 * 一个标签页的 Agent 浏览器页面。WebView 在应用 Context 上创建，挂到界面时换成 Activity Context，
 * 离屏时按最近一次的尺寸手动布局，让 Agent 在聊天页也能读取与操作页面。只在主线程使用。
 */
@SuppressLint("SetJavaScriptEnabled")
internal class AgentBrowserTab(
    private val app: Context,
    private val script: String,
    val control: BrowserControl,
    private val developerScript: String,
    private val onPageChanged: (BrowserUiState) -> Unit,
    private val assertCurrent: () -> Unit,
    private val onNewWindow: (Message) -> Boolean,
    private val onRenderGone: () -> Unit,
    private val screenshotCapture: BrowserScreenshotCapture = BrowserScreenshotCapture(),
) : PlatformBrowserTab {
    private val page = MutableStateFlow(BrowserUiState())
    override val pageState: BrowserUiState get() = page.value
    val console = BrowserConsoleBuffer()
    val network = BrowserNetworkBuffer()
    override var busy = false
        private set
    private var mobileUserAgent = ""
    private var displayMode = BrowserDisplayMode.MOBILE

    private fun updatePage(transform: (BrowserUiState) -> BrowserUiState) {
        if (destroyed) return
        page.value = transform(page.value)
        onPageChanged(page.value)
    }

    private val detachedContext = themed(app)
    private val contextWrapper = MutableContextWrapper(detachedContext)
    private val key = "__nx" + UUID.randomUUID().toString().replace("-", "")
    private val operations = BrowserOperationLifetime()
    private var rendererGone = false
    private val navigations = MutableStateFlow(0)
    private var mainFrameError: String? = null
    private var destroyed = false
    private var mountedActivity: Activity? = null
    private var mountedParent: ViewGroup? = null
    private var mountedViewport: BrowserComposeViewport? = null
    private var mountGeneration = 0L
    private var windowCaptureAllowed = false
    private var lastWidth = app.resources.displayMetrics.widthPixels
    private var lastHeight = app.resources.displayMetrics.heightPixels

    val webView: WebView = AgentWebView(contextWrapper).also { view ->
        // 配置文件必须在加载任何内容之前设置。
        ProfileStore.getInstance().getOrCreateProfile(AgentBrowserHost.PROFILE_NAME)
        WebViewCompat.setProfile(view, AgentBrowserHost.PROFILE_NAME)
        configure(view)
        layoutDetached(view)
    }

    override val platformView: Any get() = webView
    override val isAttached: Boolean get() = webView.parent != null
    val waitingForUser: Boolean get() = control.state.value.mode.let { it == BrowserMode.USER || it == BrowserMode.HANDOFF }

    /** 交给界面挂载；Activity Context 让下拉框、JS 对话框等页面弹窗可以显示。 */
    fun attach(parent: ViewGroup, viewport: BrowserComposeViewport) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        mountGeneration++
        mountedActivity = browserActivity(parent.context)
        mountedParent = parent
        mountedViewport = viewport
        windowCaptureAllowed = false
        contextWrapper.baseContext = themed(parent.context)
        parent.addView(webView)
    }

    override fun detach() {
        mountGeneration++
        mountedActivity = null
        mountedParent = null
        mountedViewport = null
        windowCaptureAllowed = false
        (webView.parent as? ViewGroup)?.removeView(webView)
        contextWrapper.baseContext = detachedContext
        if (!destroyed) layoutDetached(webView)
    }

    fun allowWindowCapture(parent: ViewGroup, allowed: Boolean) {
        if (mountedParent === parent && windowCaptureAllowed != allowed) {
            windowCaptureAllowed = allowed
            mountGeneration++
        }
    }

    override fun restore(url: String) {
        updatePage { it.copy(url = url, loading = true) }
        webView.loadUrl(url)
    }

    override suspend fun awaitRestored() = operations.run { awaitLoad() }
    fun takeOver() = control.userTakeOver(explicit = true)
    fun handBack() = control.handBack()

    // 用户点导航按钮与触摸网页一样视为接手，Agent 正在操作时会暂停等待交回。
    override fun goBack() { if (webView.canGoBack()) { control.userTakeOver(explicit = false); webView.goBack() } }
    override fun goForward() { if (webView.canGoForward()) { control.userTakeOver(explicit = false); webView.goForward() } }
    override fun reload() { control.userTakeOver(explicit = false); webView.reload() }
    override fun userOpen(url: String) { control.userTakeOver(explicit = false); webView.loadUrl(url) }

    override fun applyDisplayMode(mode: BrowserDisplayMode, reload: Boolean) {
        if (displayMode == mode) return
        displayMode = mode
        webView.settings.apply {
            userAgentString = if (mode == BrowserDisplayMode.MOBILE) mobileUserAgent else desktopBrowserUserAgent(mobileUserAgent)
            useWideViewPort = mode == BrowserDisplayMode.DESKTOP
            loadWithOverviewMode = mode == BrowserDisplayMode.DESKTOP
        }
        if (reload && !webView.url.isNullOrBlank()) webView.reload()
    }

    override suspend fun evaluate(code: String): String = act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_eval")) {
        developerCall("eval", buildJsonObject { put("code", code) })
    }

    override suspend fun readConsole(levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry> =
        act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_console")) { console.read(levels, sinceLastRead) }

    override suspend fun dom(selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String =
        act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_dom")) {
            developerCall("dom", buildJsonObject { put("selector", selector); put("limit", limit); put("maxChars", maxChars); put("textOnly", textOnly) })
        }

    override suspend fun readNetwork(): List<BrowserNetworkEntry> = act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_network")) {
        val raw = developerCall("network", JsonObject(emptyMap()))
        val timing = runCatching {
            Json.parseToJsonElement(raw).jsonObject["entries"]!!.jsonArray.map {
                Json.decodeFromJsonElement(BrowserNetworkEntry.serializer(), it)
            }
        }.getOrDefault(emptyList())
        network.read() + timing
    }

    override suspend fun screenshot(): BrowserScreenshot = act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_screenshot")) {
        screenshotCapture.capture(webView, source = {
            if (destroyed || !windowCaptureAllowed || webView.parent !== mountedParent) null
            else mountedViewport?.let { browserWindowCaptureSource(webView, mountedActivity, mountGeneration, it) }
        }, requireCurrent = ::requireControl)
    }

    private suspend fun developerCall(op: String, args: JsonObject): String {
        val payload = JsonObject(args + ("sensitivePattern" to JsonPrimitive(BrowserFieldPolicy.pageHintPattern)))
        val raw = evaluateSource("$developerScript(${JsonPrimitive(op)},$payload)")
        checkBrowserScriptResult(raw)
        return raw ?: "null"
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        operations.end("NO_PAGE", "标签页已关闭，请重新打开页面。")
        page.value = page.value.copy(loading = false)
        detach()
        if (!rendererGone) webView.stopLoading()
        webView.destroy()
    }

    override suspend fun open(url: String): BrowserSnapshot =
        act(BrowserAgentAction(BrowserActionKind.OPEN, label = Uri.parse(url).host.orEmpty())) {
            val before = navigations.value
            mainFrameError = null
            webView.loadUrl(url)
            if (!awaitNavigation(before, BrowserTabDefaults.OPEN_START_TIMEOUT_MS) &&
                (page.value.loading || webView.url != url)
            ) {
                throw BrowserActionException("NAVIGATION_TIMEOUT", "页面未开始导航，请检查网址或本机服务后重试。")
            }
            mainFrameError?.let { throw BrowserActionException("LOAD_FAILED", "页面加载失败：$it") }
            settledSnapshot()
        }

    override suspend fun snapshot(includeText: Boolean, textOffset: Int): BrowserSnapshot =
        act(BrowserAgentAction(BrowserActionKind.SNAPSHOT)) { snapshotNow(includeText, textOffset) }

    override suspend fun describe(ref: String): BrowserElement? = act(BrowserAgentAction(BrowserActionKind.SNAPSHOT)) {
        parseBrowserElement(call("describe", buildJsonObject { put("ref", ref) }))
    }

    override suspend fun click(element: BrowserElement): BrowserSnapshot =
        act(BrowserAgentAction(BrowserActionKind.CLICK, element.ref, element.name)) {
            checkBrowserScriptResult(call("highlight", buildJsonObject { put("ref", element.ref); put("color", BrowserTabDefaults.AGENT_COLOR) }))
            delay(BrowserTabDefaults.HIGHLIGHT_LEAD_MS)
            requireControl()
            val before = navigations.value
            checkBrowserScriptResult(call("click", buildJsonObject { put("ref", element.ref) }))
            awaitNavigation(before, BrowserTabDefaults.ACTION_START_TIMEOUT_MS)
            settledSnapshot()
        }

    override suspend fun type(element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot =
        act(BrowserAgentAction(BrowserActionKind.TYPE, element.ref, text)) {
            checkBrowserScriptResult(call("highlight", buildJsonObject { put("ref", element.ref); put("color", BrowserTabDefaults.AGENT_COLOR) }))
            delay(BrowserTabDefaults.HIGHLIGHT_LEAD_MS)
            requireControl()
            val before = navigations.value
            checkBrowserScriptResult(call("type", buildJsonObject { put("ref", element.ref); put("text", text); put("submit", submit) }))
            if (submit) awaitNavigation(before, BrowserTabDefaults.SUBMIT_START_TIMEOUT_MS) else delay(BrowserTabDefaults.SETTLE_MS)
            settledSnapshot()
        }

    override suspend fun handOff(element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot = operations.run {
        requireControl()
        requirePage()
        control.requestHandoff(reason, BrowserAgentAction(BrowserActionKind.TYPE, element.ref, element.name))
        try {
            call("highlight", buildJsonObject {
                put("ref", element.ref); put("color", BrowserTabDefaults.HANDOFF_COLOR); put("keep", true)
                put("label", app.getString(R.string.browser_handoff_field_badge))
            })
            if (!control.awaitHandBack(BROWSER_HANDOFF_TIMEOUT_MS)) {
                throw BrowserActionException("USER_TIMEOUT", "人工交接已等待 10 分钟。请交回浏览器操作权后重试。")
            }
        } finally {
            withContext(NonCancellable) {
                control.endHandoff()
                if (!destroyed) withTimeoutOrNull(1_000L) {
                    try {
                        call("clearHighlight", JsonObject(emptyMap()))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // 页面失效时，高亮随页面释放。
                    }
                }
            }
        }
        delay(BrowserTabDefaults.SETTLE_MS)
        requireControl()
        snapshotNow(includeText = false, textOffset = 0)
    }

    private suspend fun <T> act(action: BrowserAgentAction, block: suspend () -> T): T = operations.run {
        requireControl()
        if (action.kind != BrowserActionKind.OPEN) requirePage()
        busy = true
        control.agentStarted(action)
        try {
            block()
        } finally {
            busy = false
            // 空闲计时由会话统一安排。
        }
    }

    private fun requireControl() {
        assertCurrent()
        if (waitingForUser) throw BrowserActionException("USER_CONTROLLED", "用户已接手浏览器。请等待用户交回后重试。")
    }

    private fun requirePage() {
        if (destroyed) throw BrowserActionException("NO_PAGE", "The Agent browser page was closed.")
        val url = webView.url
        if (url.isNullOrBlank() || url == "about:blank") throw BrowserActionException("NO_PAGE", "No page is open in the Agent browser.")
    }

    private suspend fun snapshotNow(includeText: Boolean, textOffset: Int): BrowserSnapshot {
        assertCurrent()
        return parseBrowserSnapshot(call("snapshot", buildJsonObject { put("includeText", includeText); put("textOffset", textOffset) }))
    }

    /** 加载完成事件可能早于脚本渲染出内容；页面仍在加载或还没有可操作元素时稍等再读。 */
    private suspend fun settledSnapshot(): BrowserSnapshot {
        var snapshot = snapshotNow(includeText = false, textOffset = 0)
        repeat(BrowserTabDefaults.SETTLE_RETRIES) {
            if (!snapshot.loading && snapshot.elements.isNotEmpty()) return snapshot
            delay(BrowserTabDefaults.SETTLE_MS)
            snapshot = snapshotNow(includeText = false, textOffset = 0)
        }
        return snapshot
    }

    /** 有导航就等它加载完成；只是页面内更新时稍等脚本渲染。 */
    private suspend fun awaitNavigation(before: Int, startTimeoutMs: Long): Boolean {
        val started = withTimeoutOrNull(startTimeoutMs) { navigations.first { it > before } } != null
        if (started) awaitLoad()
        delay(BrowserTabDefaults.SETTLE_MS)
        return started
    }

    private suspend fun awaitLoad() {
        if (!page.value.loading) return
        withBrowserTimeout(BrowserTabDefaults.LOAD_TIMEOUT_MS, "NAVIGATION_TIMEOUT", "页面加载超时，请检查目标服务后重试。") {
            page.first { !it.loading }
        }
    }

    private suspend fun call(op: String, args: JsonObject): String? {
        if (destroyed) throw BrowserActionException("NO_PAGE", "The Agent browser page was closed.")
        val payload = JsonObject(args + ("sensitivePattern" to JsonPrimitive(BrowserFieldPolicy.pageHintPattern)))
        val source = "$script(${JsonPrimitive(key)},${JsonPrimitive(op)},$payload)"
        return evaluateSource(source)
    }

    private suspend fun evaluateSource(source: String): String? {
        if (destroyed) throw BrowserActionException("NO_PAGE", "标签页已释放，请重新读取页面。")
        return withBrowserTimeout(BrowserTabDefaults.SCRIPT_TIMEOUT_MS, "PAGE_UNRESPONSIVE", "页面未响应脚本，请重新打开标签页后重试。") {
            suspendCancellableCoroutine { continuation ->
                webView.evaluateJavascript(source, ValueCallback { if (continuation.isActive) continuation.resume(it) })
            }
        }
    }

    private fun layoutDetached(view: WebView) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(lastWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(lastHeight, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, lastWidth, lastHeight)
    }

    @Suppress("DEPRECATION")
    private fun configure(view: WebView) {
        view.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setGeolocationEnabled(false)
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            mediaPlaybackRequiresUserGesture = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = false
            loadWithOverviewMode = false
            saveFormData = false
        }
        mobileUserAgent = view.settings.userAgentString
        WebViewCompat.getProfile(view).cookieManager.setAcceptThirdPartyCookies(view, false)
        view.setDownloadListener { _, _, _, _, _ -> }
        view.webViewClient = Client()
        view.webChromeClient = Chrome()
    }

    private inner class AgentWebView(context: Context) : WebView(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            // Agent 操作时用户触碰页面即视为接手。
            if (event.actionMasked == MotionEvent.ACTION_DOWN) control.userTakeOver(explicit = false)
            return super.dispatchTouchEvent(event)
        }

        override fun onDetachedFromWindow() {
            mountGeneration++
            super.onDetachedFromWindow()
        }

        override fun onVisibilityAggregated(isVisible: Boolean) {
            mountGeneration++
            super.onVisibilityAggregated(isVisible)
        }

        override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
            mountGeneration++
            super.onWindowFocusChanged(hasWindowFocus)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0 && parent != null) {
                lastWidth = w
                lastHeight = h
            }
        }
    }

    private inner class Client : WebViewClient() {
        /** 只放行网页导航；intent:、market:、tel: 等外部协议一律不交给系统。 */
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.url.scheme?.lowercase() !in BrowserTabDefaults.WEB_SCHEMES

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            network.request(request.method, request.url.toString(), request.isForMainFrame)
            return null
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            network.response(request.method, request.url.toString(), request.isForMainFrame, response.statusCode)
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            console.clear()
            network.clear()
            mainFrameError = null
            updatePage { it.copy(url = url ?: it.url, loading = true, progress = 0, canGoBack = view.canGoBack(), canGoForward = view.canGoForward()) }
            navigations.value += 1
        }

        override fun onPageFinished(view: WebView, url: String?) {
            updatePage { it.copy(url = url ?: it.url, title = view.title.orEmpty(), loading = false, progress = 100, canGoBack = view.canGoBack(), canGoForward = view.canGoForward()) }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            updatePage { it.copy(url = url ?: it.url, canGoBack = view.canGoBack(), canGoForward = view.canGoForward()) }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) mainFrameError = error.description?.toString() ?: "error ${error.errorCode}"
        }

        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String?, realm: String?) {
            // 内置 Tailscale 代理的 407 质询只在此应答；网站自身的认证质询照旧取消。
            if (WebViewTailnetProxy.installed?.proceedIfProxyChallenge(handler, host, realm) == true) return
            super.onReceivedHttpAuthRequest(view, handler, host, realm)
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // 渲染进程退出后该 WebView 不可再用；交给宿主销毁，下次打开时重建。
            rendererGone = true
            operations.end("RENDERER_GONE", "页面渲染进程已结束，请用 browser_open 重新打开页面。")
            onRenderGone()
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = updatePage { it.copy(progress = newProgress) }
        override fun onReceivedTitle(view: WebView, title: String?) = updatePage { it.copy(title = title.orEmpty()) }
        override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback) = callback.invoke(origin, false, false)
        override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean = false
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean = onNewWindow(resultMsg)
        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
            val level = when (message.messageLevel()) {
                ConsoleMessage.MessageLevel.DEBUG -> "debug"
                ConsoleMessage.MessageLevel.WARNING -> "warning"
                ConsoleMessage.MessageLevel.ERROR -> "error"
                ConsoleMessage.MessageLevel.TIP -> "tip"
                else -> "log"
            }
            console.append(level, message.message().orEmpty(), message.sourceId().orEmpty(), message.lineNumber())
            return true
        }

        // 离屏时没有可承载对话框的 Activity：提示框直接确认，确认与输入框按取消处理，离开页面允许。
        override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
            if (isAttached) false else true.also { result.confirm() }

        override fun onJsConfirm(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
            if (isAttached) false else true.also { result.cancel() }

        override fun onJsPrompt(view: WebView, url: String?, message: String?, defaultValue: String?, result: JsPromptResult): Boolean =
            if (isAttached) false else true.also { result.cancel() }

        override fun onJsBeforeUnload(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
            if (isAttached) false else true.also { result.confirm() }
    }

    private companion object {
        fun themed(context: Context) = ContextThemeWrapper(context, androidx.appcompat.R.style.Theme_AppCompat_DayNight_NoActionBar)
    }
}
