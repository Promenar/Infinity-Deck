package com.promenar.infinity.ui.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.R
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.theme.InfinityTypography
import java.io.ByteArrayInputStream
import kotlinx.coroutines.delay

internal const val CANVAS_VISUAL_READY_TIMEOUT_MS = 1_200L
internal const val CANVAS_VEIL_FADE_DURATION_MS = 120

private class CanvasWebViewRef(var view: CanvasNativeWebView? = null)

/** 根据宿主生命周期同步暂停或恢复画布 WebView，避免含 `requestAnimationFrame` 的画布退后台后继续空转 GPU。 */
internal fun dispatchCanvasWebViewLifecycleEvent(
    event: Lifecycle.Event,
    onPause: () -> Unit,
    onResume: () -> Unit,
) {
    when (event) {
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> onPause()
        Lifecycle.Event.ON_RESUME -> onResume()
        else -> Unit
    }
}

/** 进程级缓存当前 WebView 提供程序是否满足画布原生连接隔离要求，避免每张画布卡片重复跨进程 IPC 查询。 */
object CanvasWebViewSupport {
    @Volatile
    private var cachedScriptsAllowed: Boolean? = null

    @Volatile
    private var packageInfoProvider: () -> Pair<String?, String?>? = {
        val provider = WebView.getCurrentWebViewPackage()
        provider?.let { it.packageName to it.versionName }
    }

    fun scriptsAllowed(): Boolean {
        cachedScriptsAllowed?.let { return it }
        synchronized(this) {
            cachedScriptsAllowed?.let { return it }
            val supported = runCatching {
                val info = packageInfoProvider()
                supportsCanvasNetworkIsolation(info?.first, info?.second)
            }.getOrDefault(false)
            cachedScriptsAllowed = supported
            return supported
        }
    }

    @VisibleForTesting
    internal fun setPackageInfoProviderForTesting(provider: () -> Pair<String?, String?>?) {
        synchronized(this) {
            packageInfoProvider = provider
            cachedScriptsAllowed = null
        }
    }

    @VisibleForTesting
    internal fun resetForTesting() {
        synchronized(this) {
            packageInfoProvider = {
                val provider = WebView.getCurrentWebViewPackage()
                provider?.let { it.packageName to it.versionName }
            }
            cachedScriptsAllowed = null
        }
    }
}

/** 画布独占实例，不借用富内容池；预览完全让出触摸，只有全屏可交互。 */
@Composable
fun CanvasWebView(
    html: String,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    readOnly: Boolean = false,
    onInsertText: (String) -> Unit = {},
    /** 原型屏间链接（`infinity-screen:<屏幕 ID>`）被点按时回调；为空时这类链接与其它导航一样被拦下。 */
    onScreenLink: ((String) -> Unit)? = null,
    /** 首帧揭幕前的遮罩幕布是否居中显示柔和加载态，适用于全屏查看衔接文档加载过渡。 */
    showLoadingIndicator: Boolean = false,
) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
        return
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scriptsAllowed = remember { CanvasWebViewSupport.scriptsAllowed() }
    val palette = rememberRichContentPalette()
    val currentInsert by rememberUpdatedState(onInsertText)
    val currentScreenLink by rememberUpdatedState(onScreenLink)
    // 主题切换会重建 WebView，旧实例释放时会废弃它的 client，所以 client 随主题一起重建。
    val client = remember(palette.isDark) { CanvasWebViewClient(onInsertText = { currentInsert(it) }, onScreenLink = { id -> currentScreenLink?.invoke(id) }) }
    val bridgeEnabled = scriptsAllowed && interactive && !readOnly
    val prepareKey = Triple(html, palette, bridgeEnabled)
    val cachedPrepared = remember(html, palette, bridgeEnabled) {
        peekPreparedCanvasDocument(html, palette, bridgeEnabled)
    }
    val asyncPrepared by produceState<Pair<Triple<String, RichContentPalette, Boolean>, PreparedCanvasDocument>?>(
        initialValue = null,
        html,
        palette,
        bridgeEnabled,
    ) {
        if (cachedPrepared == null) {
            val computed = prepareCanvasDocument(html, palette, bridgeEnabled)
            value = prepareKey to computed
        }
    }
    val prepared = cachedPrepared ?: asyncPrepared?.takeIf { it.first == prepareKey }?.second
    val background = MaterialTheme.colorScheme.background.toArgb()

    // 让全屏 Dialog 入场首帧顺滑渲染，下一帧再挂载原生 WebView，避免在入场首帧同步阻塞 250ms+。
    var mountWebView by remember(palette.isDark) { mutableStateOf(false) }
    LaunchedEffect(palette.isDark) {
        withFrameNanos { }
        mountWebView = true
    }

    // 仅在 Chromium 真正提交首帧视觉画面后再平滑淡出幕布，彻底消除 1–2 帧整屏纯黑闪断。
    var visualReady by remember(palette.isDark) { mutableStateOf(false) }
    var activeLoadUrl by remember(palette.isDark) { mutableStateOf<String?>(null) }
    DisposableEffect(client) {
        client.onDocumentLoadStarted = { url ->
            visualReady = false
            activeLoadUrl = url
        }
        client.onVisualReadyListener = { readyUrl ->
            if (readyUrl == client.currentUrl) {
                visualReady = true
            }
        }
        onDispose {
            client.onDocumentLoadStarted = null
            client.onVisualReadyListener = null
        }
    }
    LaunchedEffect(palette.isDark, activeLoadUrl, visualReady) {
        if (activeLoadUrl != null && !visualReady) {
            delay(CANVAS_VISUAL_READY_TIMEOUT_MS)
            visualReady = true
        }
    }

    val webViewRef = remember(palette.isDark) { CanvasWebViewRef() }
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val view = webViewRef.view ?: return@LifecycleEventObserver
            dispatchCanvasWebViewLifecycleEvent(
                event = event,
                onPause = { runCatching { view.onPause() } },
                onResume = { runCatching { view.onResume() } },
            )
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val veilAlphaState = animateFloatAsState(
        targetValue = if (visualReady) 0f else 1f,
        animationSpec = tween(durationMillis = CANVAS_VEIL_FADE_DURATION_MS),
        label = "canvas_webview_veil",
    )
    val showVeil by remember(palette.isDark) {
        derivedStateOf { veilAlphaState.value > 0.001f }
    }

    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        if (!scriptsAllowed) {
            Text(stringResource(R.string.canvas_scripts_unavailable), style = InfinityTypography.bodySmall, modifier = Modifier.padding(12.dp))
        }
        // WebView 按所在 Context 主题报告 prefers-color-scheme 并决定能否算法变暗；Activity 主题恒为暗色，这里随应用主题包一层。
        key(palette.isDark) {
            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                if (mountWebView) {
                    AndroidView(
                        factory = {
                            val webTheme = if (palette.isDark) androidx.appcompat.R.style.Theme_AppCompat_NoActionBar else androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar
                            CanvasNativeWebView(ContextThemeWrapper(context, webTheme)).apply {
                                configure(client, scriptsAllowed)
                                setBackgroundColor(background)
                                webViewRef.view = this
                                if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                    runCatching { onPause() }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { view ->
                            if (webViewRef.view === view) webViewRef.view = null
                            client.dispose()
                            view.stopLoading()
                            view.removeAllViews()
                            view.destroy()
                        },
                        update = { view ->
                            view.interactive = interactive
                            view.isFocusable = interactive
                            view.isFocusableInTouchMode = interactive
                            view.importantForAccessibility = if (interactive) WebView.IMPORTANT_FOR_ACCESSIBILITY_AUTO else WebView.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                            view.setBackgroundColor(background)
                            val currentPrepared = prepared
                            if (currentPrepared != null) {
                                // 没有暗色适配的页面在暗色主题下由系统变暗；Android 12 不支持时保持浅色页面，仍可读。
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    view.settings.isAlgorithmicDarkeningAllowed = currentPrepared.theme.algorithmicDarkening
                                }
                                client.loadPrepared(view, currentPrepared)
                            }
                        },
                    )
                }
                if (showVeil) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = veilAlphaState.value }
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (showLoadingIndicator) {
                            CanvasLoading()
                        }
                    }
                }
            }
        }
    }
}

internal class CanvasNativeWebView(context: Context) : WebView(context) {
    var interactive: Boolean = true
    override fun dispatchTouchEvent(event: MotionEvent): Boolean = interactive && super.dispatchTouchEvent(event)
    override fun onGenericMotionEvent(event: MotionEvent): Boolean = interactive && super.onGenericMotionEvent(event)

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    fun configure(client: CanvasWebViewClient, scriptsAllowed: Boolean) {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        settings.apply {
            javaScriptEnabled = scriptsAllowed
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            blockNetworkLoads = true
            blockNetworkImage = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            domStorageEnabled = false
            databaseEnabled = false
            setGeolocationEnabled(false)
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = true
            cacheMode = WebSettings.LOAD_NO_CACHE
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        setDownloadListener { _, _, _, _, _ -> }
        webViewClient = client
        webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) { request.deny() }
        }
    }
}

internal class CanvasWebViewClient(
    private val onInsertText: (String) -> Unit,
    private val onScreenLink: (String) -> Unit,
    private val postVisualState: (WebView, Long, () -> Unit) -> Unit = { view, requestId, onComplete ->
        view.postVisualStateCallback(
            requestId,
            object : WebView.VisualStateCallback() {
                override fun onComplete(completedId: Long) {
                    onComplete()
                }
            },
        )
    },
) : WebViewClient() {
    private val documents = CanvasDocumentSession()
    private var gate: CanvasBridgeGate? = null
    private var nativePort: WebMessagePort? = null
    private var connectedUrl: String? = null
    private var disposed = false
    private var visualStateRequestSeq = 0L
    private var visualReadyNotifiedUrl: String? = null
    val currentUrl: String? get() = documents.currentUrl
    @Volatile var onPageFinishedListener: ((WebView, String?) -> Unit)? = null
    @Volatile var onDocumentLoadStarted: ((String) -> Unit)? = null
    @Volatile var onVisualReadyListener: ((String) -> Unit)? = null

    fun load(view: WebView, source: String, style: String, bridgeEnabled: Boolean) {
        val previous = documents.currentUrl
        val url = documents.register(source, style, bridgeEnabled)
        if (previous != url) {
            visualReadyNotifiedUrl = null
            disconnect()
            onDocumentLoadStarted?.invoke(url)
            view.loadUrl(url)
        }
    }

    /** 加载离主线程预处理完成的画布文档，并返回本次注册的主框架地址。 */
    fun loadPrepared(view: WebView, prepared: PreparedCanvasDocument): String {
        val previous = documents.currentUrl
        val url = documents.registerPrepared(prepared)
        if (previous != url) {
            visualReadyNotifiedUrl = null
            disconnect()
            onDocumentLoadStarted?.invoke(url)
            view.loadUrl(url)
        }
        return url
    }

    /** 离屏快照复用场景在重置为 about:blank 前清空当前文档引用，确保下次重新加载相同内容仍会导航。 */
    fun resetForBlank() {
        onPageFinishedListener = null
        onDocumentLoadStarted = null
        onVisualReadyListener = null
        visualReadyNotifiedUrl = null
        disconnect()
        documents.clear()
    }

    fun dispose() {
        disposed = true
        onPageFinishedListener = null
        onDocumentLoadStarted = null
        onVisualReadyListener = null
        visualReadyNotifiedUrl = null
        disconnect()
        documents.clear()
    }

    private fun disconnect() {
        gate?.revoke()
        gate = null
        nativePort?.close()
        nativePort = null
        connectedUrl = null
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        disconnect()
        val expected = documents.currentUrl
        if (expected == null && url == "about:blank") return
        if (url != expected) view.stopLoading()
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        if (disposed) return
        onPageFinishedListener?.invoke(view, url)
        val readyListener = onVisualReadyListener ?: return
        if (url == null || url != documents.currentUrl || url == visualReadyNotifiedUrl) return
        val requestId = ++visualStateRequestSeq
        val notifyReady = {
            if (!disposed && url == documents.currentUrl && url != visualReadyNotifiedUrl) {
                visualReadyNotifiedUrl = url
                readyListener(url)
            }
        }
        val posted = runCatching {
            postVisualState(view, requestId, notifyReady)
        }.isSuccess
        if (!posted) {
            notifyReady()
        }
    }

    override fun onPageCommitVisible(view: WebView, url: String?) {
        if (disposed || !documents.bridgeEnabled || url == null || url != documents.currentUrl || view.url != url || connectedUrl == url) return
        val token = documents.currentToken ?: return
        val currentGate = CanvasBridgeGate(url, token, enabled = true)
        val ports = view.createWebMessageChannel()
        gate = currentGate
        connectedUrl = url
        nativePort = ports[0]
        ports[0].setWebMessageCallback(object : WebMessagePort.WebMessageCallback() {
            override fun onMessage(port: WebMessagePort, message: WebMessage) {
                if (disposed || gate !== currentGate) return
                currentGate.accept(message.data, view.url)?.let(onInsertText)
            }
        })
        // sandbox 使用不透明来源；精确主文档 URL 与端口租期约束交付，子文档无法访问父接口。
        view.postWebMessage(WebMessage(token, arrayOf(ports[1])), Uri.parse("*"))
    }

    // 一切导航都拦下；只有主框架里的原型屏间链接转交宿主切屏。
    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        if (!disposed && request?.isForMainFrame == true) {
            com.promenar.infinity.data.canvas.CanvasScreenLinks.screenId(request.url.toString())?.let(onScreenLink)
        }
        return true
    }
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean = true

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse {
        val html = if (request.method == "GET") documents.contentFor(request.url.toString(), request.isForMainFrame) else null
        return if (html != null) WebResourceResponse("text/html", "UTF-8", 200, "OK", headers, ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))) else denied()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun shouldInterceptRequest(view: WebView?, url: String?): WebResourceResponse = denied()

    private fun denied() = WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", headers, ByteArrayInputStream(ByteArray(0)))
    private val headers = CANVAS_SECURITY_HEADERS
}
