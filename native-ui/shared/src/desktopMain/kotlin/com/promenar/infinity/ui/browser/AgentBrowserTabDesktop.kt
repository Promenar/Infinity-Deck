package com.promenar.infinity.ui.browser

import androidx.compose.ui.graphics.ImageBitmap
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
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.browser_handoff_field_badge
import com.promenar.infinity.ui.renderer.DesktopWkEmbeddedClient
import com.promenar.infinity.ui.renderer.decodeSkiaImageBitmap
import java.net.URI
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.getString

internal class DesktopBrowserTabFactory : PlatformBrowserTabFactory {
    override fun create(
        script: String,
        control: BrowserControl,
        developerScript: String,
        onPageChanged: (BrowserUiState) -> Unit,
        assertCurrent: () -> Unit,
        onNewWindow: (Any?) -> Boolean,
        onRenderGone: () -> Unit,
    ): PlatformBrowserTab = DesktopAgentBrowserTab(
        script = script,
        control = control,
        developerScript = developerScript,
        onPageChanged = onPageChanged,
        assertCurrent = assertCurrent,
        onRenderGone = onRenderGone,
    )
}

/**
 * macOS 原生 WKWebView Agent 浏览器标签页：
 * - 页面挂载在可见 AWT 窗口时优先绑定真实内嵌 [DesktopWkEmbeddedClient]，支持原生鼠标、滚轮、键盘与表单交互；
 * - 未挂载或无头运行时自动使用 [WkOffscreenClient] 执行 `agent-page.js` / `developer-page.js` 与 Retina PNG 截图；
 * - 切走页签或收起面板时仅隐藏内嵌视图（`setBounds(0,0,0,0)`），保留页面 DOM、登录态与历史记录。
 */
internal class DesktopAgentBrowserTab(
    private val script: String,
    val control: BrowserControl,
    private val developerScript: String,
    private val onPageChanged: (BrowserUiState) -> Unit,
    private val assertCurrent: () -> Unit,
    private val onRenderGone: () -> Unit,
    private val screenshotCapture: DesktopBrowserScreenshotCapture = DesktopBrowserScreenshotCapture(),
) : PlatformBrowserTab {
    private val tabScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backendMutex = Mutex()
    private val page = MutableStateFlow(BrowserUiState())
    override val pageState: BrowserUiState get() = page.value

    private val _previewBitmap = MutableStateFlow<ImageBitmap?>(null)
    val previewBitmap: StateFlow<ImageBitmap?> = _previewBitmap.asStateFlow()

    private val _embeddedActive = MutableStateFlow(false)
    val embeddedActive: StateFlow<Boolean> = _embeddedActive.asStateFlow()

    val console = BrowserConsoleBuffer()
    val network = BrowserNetworkBuffer()

    override var busy = false
        private set

    @Volatile private var attached = false
    @Volatile private var visible = false
    @Volatile private var destroyed = false
    @Volatile private var currentUrl = ""
    @Volatile private var mainFrameError: String? = null
    @Volatile private var displayMode = BrowserDisplayMode.DESKTOP
    @Volatile private var viewportWidthPt = DESKTOP_WIDTH.toDouble()
    @Volatile private var viewportHeightPt = DESKTOP_HEIGHT.toDouble()
    @Volatile private var lastBounds = Bounds(0.0, 0.0, 0.0, 0.0)
    @Volatile private var mountedWindowTitle: String? = null

    private var embeddedClient: DesktopWkEmbeddedClient? = null
    private var offscreenClient: WkOffscreenClient? = null

    private val key = "__nx" + UUID.randomUUID().toString().replace("-", "")
    private val operations = BrowserOperationLifetime()
    private val navigations = MutableStateFlow(0)
    private val errorSeq = MutableStateFlow(0)
    @Volatile private var lastLoadedTitle = ""
    @Volatile private var lastSyncedUrl = ""
    @Volatile private var historyIndex = 0
    @Volatile private var historyTop = 0
    private val pendingNavDirection = AtomicReference(NavDirection.NORMAL)

    private enum class NavDirection { NORMAL, BACK, FORWARD }

    override val isAttached: Boolean get() = attached
    private val waitingForUser: Boolean get() = control.state.value.mode.let { it == BrowserMode.USER || it == BrowserMode.HANDOFF }

    private data class Bounds(val x: Double, val y: Double, val w: Double, val h: Double)

    private fun updatePage(transform: (BrowserUiState) -> BrowserUiState) {
        if (destroyed) return
        val next = page.updateAndGet(transform)
        if (SwingUtilities.isEventDispatchThread()) {
            onPageChanged(next)
        } else {
            tabScope.launch(Dispatchers.Main.immediate) {
                if (!destroyed) onPageChanged(page.value)
            }
        }
    }

    /** 绑定到可见 macOS 窗口，建立或复用内嵌交互式 WKWebView。 */
    fun attachWindow(windowTitle: String?, xPt: Double, yPt: Double, wPt: Double, hPt: Double, occluded: Boolean) {
        if (destroyed) return
        attached = true
        lastBounds = Bounds(xPt, yPt, wPt, hPt)
        if (wPt > 1.0 && hPt > 1.0) {
            viewportWidthPt = wPt
            viewportHeightPt = hPt
        }
        visible = !occluded && wPt > 1.0 && hPt > 1.0

        val existing = embeddedClient
        if (existing != null && mountedWindowTitle == windowTitle) {
            applyEmbeddedBounds(existing, occluded)
            return
        }

        if (windowTitle.isNullOrBlank()) {
            _embeddedActive.value = false
            refreshOffscreenPreviewAsync()
            return
        }

        tabScope.launch {
            val (createdClient, urlToLoad) = backendMutex.withLock {
                if (destroyed) return@withLock null to null
                if (embeddedClient != null && mountedWindowTitle == windowTitle) {
                    applyEmbeddedBounds(embeddedClient!!, !attached || !visible)
                    return@withLock null to null
                }
                embeddedClient?.close()
                embeddedClient = null
                _embeddedActive.value = false
                val created = DesktopWkEmbeddedClient.tryCreate(
                    windowTitle = windowTitle,
                    above = true,
                    onScriptMessage = null,
                    onLifecycleEvent = ::handleEmbeddedEvent,
                )
                if (created == null || destroyed) {
                    created?.close()
                    _embeddedActive.value = false
                    return@withLock null to null
                }
                offscreenClient?.close()
                offscreenClient = null
                embeddedClient = created
                mountedWindowTitle = windowTitle
                _embeddedActive.value = true
                applyEmbeddedBounds(created, !attached || !visible)
                created to currentUrl
            }
            if (createdClient == null) {
                if (!_embeddedActive.value && !destroyed) refreshOffscreenPreviewIfNeeded()
                return@launch
            }
            if (!urlToLoad.isNullOrBlank() && urlToLoad != "about:blank") {
                runCatching { loadUrlOnEmbedded(createdClient, urlToLoad) }
            }
        }
    }

    fun updateBounds(xPt: Double, yPt: Double, wPt: Double, hPt: Double, occluded: Boolean) {
        if (destroyed) return
        lastBounds = Bounds(xPt, yPt, wPt, hPt)
        if (wPt > 1.0 && hPt > 1.0) {
            viewportWidthPt = wPt
            viewportHeightPt = hPt
        }
        visible = attached && !occluded && wPt > 1.0 && hPt > 1.0
        embeddedClient?.let { applyEmbeddedBounds(it, occluded) }
    }

    private fun applyEmbeddedBounds(client: DesktopWkEmbeddedClient, occluded: Boolean) {
        val b = lastBounds
        if (!attached || occluded || b.w <= 1.0 || b.h <= 1.0) {
            client.hide()
        } else {
            client.setBounds(b.x, b.y, b.w, b.h)
        }
    }

    override fun detach() {
        attached = false
        visible = false
        embeddedClient?.hide()
    }

    override fun restore(url: String) {
        currentUrl = url
        updatePage { it.copy(url = url, loading = true, progress = 15) }
        tabScope.launch {
            runCatching { loadUrlInternal(url) }
        }
    }

    override suspend fun awaitRestored() = operations.run { awaitLoad() }

    override fun goBack() {
        control.userTakeOver(explicit = false)
        pendingNavDirection.set(NavDirection.BACK)
        tabScope.launch {
            runCatching {
                evalRaw("window.history.back(); 'ok'")
                delay(250L)
                syncDocumentMetadata()
            }
        }
    }

    override fun goForward() {
        control.userTakeOver(explicit = false)
        pendingNavDirection.set(NavDirection.FORWARD)
        tabScope.launch {
            runCatching {
                evalRaw("window.history.forward(); 'ok'")
                delay(250L)
                syncDocumentMetadata()
            }
        }
    }

    override fun reload() {
        control.userTakeOver(explicit = false)
        tabScope.launch {
            val url = currentUrl
            if (url.isNotBlank() && url != "about:blank") {
                runCatching { loadUrlInternal(url) }
            }
        }
    }

    override fun userOpen(url: String) {
        control.userTakeOver(explicit = false)
        currentUrl = url
        updatePage { it.copy(url = url, loading = true, progress = 15) }
        tabScope.launch {
            runCatching { loadUrlInternal(url) }
        }
    }

    override fun applyDisplayMode(mode: BrowserDisplayMode, reload: Boolean) {
        if (displayMode == mode) return
        displayMode = mode
        val targetW = if (mode == BrowserDisplayMode.MOBILE) MOBILE_WIDTH else DESKTOP_WIDTH
        val targetH = if (mode == BrowserDisplayMode.MOBILE) MOBILE_HEIGHT else DESKTOP_HEIGHT
        if (embeddedClient == null) {
            viewportWidthPt = targetW.toDouble()
            viewportHeightPt = targetH.toDouble()
            tabScope.launch {
                backendMutex.withLock {
                    if (destroyed || embeddedClient != null) return@withLock
                    offscreenClient?.close()
                    offscreenClient = null
                }
                if (reload && currentUrl.isNotBlank() && currentUrl != "about:blank") {
                    runCatching { loadUrlInternal(currentUrl) }
                }
            }
        } else if (reload && currentUrl.isNotBlank() && currentUrl != "about:blank") {
            tabScope.launch { runCatching { loadUrlInternal(currentUrl) } }
        }
    }

    override suspend fun open(url: String): BrowserSnapshot =
        act(BrowserAgentAction(BrowserActionKind.OPEN, label = extractHost(url))) {
            loadUrlInternal(url)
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
            syncDocumentMetadata()
            refreshOffscreenPreviewIfNeeded()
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
            syncDocumentMetadata()
            refreshOffscreenPreviewIfNeeded()
            settledSnapshot()
        }

    override suspend fun handOff(element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot = operations.run {
        requireControl()
        requirePage()
        val badgeLabel = getString(Res.string.browser_handoff_field_badge)
        control.requestHandoff(reason, BrowserAgentAction(BrowserActionKind.TYPE, element.ref, element.name))
        try {
            call("highlight", buildJsonObject {
                put("ref", element.ref)
                put("color", BrowserTabDefaults.HANDOFF_COLOR)
                put("keep", true)
                put("label", badgeLabel)
            })
            refreshOffscreenPreviewIfNeeded()
            if (!control.awaitHandBack(BROWSER_HANDOFF_TIMEOUT_MS)) {
                throw BrowserActionException("USER_TIMEOUT", "人工交接已等待 10 分钟。请交回浏览器操作权后重试。")
            }
        } finally {
            withContext(NonCancellable) {
                control.endHandoff()
                if (!destroyed) {
                    withTimeoutOrNull(1_000L) {
                        try {
                            call("clearHighlight", JsonObject(emptyMap()))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // 页面失效时高亮随页面释放。
                        }
                    }
                }
            }
        }
        delay(BrowserTabDefaults.SETTLE_MS)
        requireControl()
        snapshotNow(includeText = false, textOffset = 0)
    }

    override suspend fun evaluate(code: String): String = act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_eval")) {
        developerCall("eval", buildJsonObject { put("code", code) })
    }

    override suspend fun readConsole(levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry> =
        act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_console")) {
            drainPageConsoleBuffer()
            console.read(levels, sinceLastRead)
        }

    override suspend fun dom(selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String =
        act(BrowserAgentAction(BrowserActionKind.SNAPSHOT, label = "browser_dom")) {
            developerCall("dom", buildJsonObject {
                put("selector", selector)
                put("limit", limit)
                put("maxChars", maxChars)
                put("textOnly", textOnly)
            })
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
        val (emb, off) = backendMutex.withLock { embeddedClient to offscreenClient }
        screenshotCapture.capture(
            embedded = emb,
            offscreen = off,
            widthPt = viewportWidthPt,
            heightPt = viewportHeightPt,
            attachedVisible = visible,
            requireCurrent = ::requireControl,
        )
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        attached = false
        visible = false
        operations.end("NO_PAGE", "标签页已关闭，请重新打开页面。")
        page.value = page.value.copy(loading = false)
        embeddedClient?.close()
        embeddedClient = null
        offscreenClient?.close()
        offscreenClient = null
        _embeddedActive.value = false
        tabScope.cancel()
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
        }
    }

    private fun requireControl() {
        assertCurrent()
        if (waitingForUser) throw BrowserActionException("USER_CONTROLLED", "用户已接手浏览器。请等待用户交回后重试。")
    }

    private fun requirePage() {
        if (destroyed) throw BrowserActionException("NO_PAGE", "The Agent browser page was closed.")
        val url = currentUrl.ifBlank { page.value.url }
        if (url.isBlank() || url == "about:blank") throw BrowserActionException("NO_PAGE", "No page is open in the Agent browser.")
    }

    private suspend fun loadUrlInternal(url: String) {
        val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
        if (scheme !in BrowserTabDefaults.WEB_SCHEMES) {
            throw BrowserActionException("INVALID_URL", "仅支持 http/https 网页地址。")
        }
        console.clear()
        network.clear()
        mainFrameError = null
        pendingNavDirection.set(NavDirection.NORMAL)
        currentUrl = url
        network.request("GET", url, true)
        updatePage { it.copy(url = url, loading = true, progress = 15) }

        val embedded = backendMutex.withLock { embeddedClient }
        if (embedded != null) {
            loadUrlOnEmbedded(embedded, url)
            return
        }

        val offscreen = ensureOffscreenClient()
        try {
            offscreen.loadWebUrl(url)
            val title = withBrowserTimeout(BrowserTabDefaults.LOAD_TIMEOUT_MS, "NAVIGATION_TIMEOUT", "页面加载超时，请检查目标服务后重试。") {
                offscreen.awaitEvent("loaded")
            }
            navigations.update { it + 1 }
            installConsoleHook()
            syncDocumentMetadata(fallbackTitle = title)
            refreshOffscreenPreviewIfNeeded()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: BrowserActionException) {
            updatePage { it.copy(loading = false, progress = 0) }
            throw failure
        } catch (failure: Throwable) {
            mainFrameError = failure.message ?: "load failed"
            updatePage { it.copy(loading = false, progress = 0) }
            throw BrowserActionException("LOAD_FAILED", "页面加载失败：${mainFrameError.orEmpty()}")
        }
    }

    private suspend fun loadUrlOnEmbedded(client: DesktopWkEmbeddedClient, url: String) {
        val beforeNav = navigations.value
        val beforeErr = errorSeq.value
        try {
            client.loadWebUrl(url)
            withBrowserTimeout(BrowserTabDefaults.LOAD_TIMEOUT_MS, "NAVIGATION_TIMEOUT", "页面加载超时，请检查目标服务后重试。") {
                combine(navigations, errorSeq) { n, e -> n > beforeNav || e > beforeErr }.first { it }
            }
            if (errorSeq.value > beforeErr) {
                throw BrowserActionException("LOAD_FAILED", "页面加载失败：${mainFrameError.orEmpty()}")
            }
            installConsoleHook()
            syncDocumentMetadata(fallbackTitle = lastLoadedTitle)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: BrowserActionException) {
            updatePage { it.copy(loading = false, progress = 0) }
            throw failure
        } catch (failure: Throwable) {
            mainFrameError = failure.message ?: "load failed"
            updatePage { it.copy(loading = false, progress = 0) }
            throw BrowserActionException("LOAD_FAILED", "页面加载失败：${mainFrameError.orEmpty()}")
        }
    }

    private suspend fun ensureOffscreenClient(): WkOffscreenClient = backendMutex.withLock {
        if (destroyed) throw BrowserActionException("NO_PAGE", "标签页已关闭。")
        offscreenClient?.let { return@withLock it }
        val w = if (displayMode == BrowserDisplayMode.MOBILE) MOBILE_WIDTH else DESKTOP_WIDTH
        val h = if (displayMode == BrowserDisplayMode.MOBILE) MOBILE_HEIGHT else DESKTOP_HEIGHT
        viewportWidthPt = w.toDouble()
        viewportHeightPt = h.toDouble()
        val created = try {
            WkOffscreenClient.create(w, h)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            throw BrowserActionException("BROWSER_INIT_FAILED", "无法初始化 macOS WebKit 视图：${failure.message.orEmpty()}")
        }
        offscreenClient = created
        created
    }

    private fun handleEmbeddedEvent(kind: String, payload: String) {
        when (kind) {
            "webFocus" -> if (payload == "true") {
                tabScope.launch(Dispatchers.Main.immediate) {
                    if (!destroyed) control.userTakeOver(explicit = false)
                }
            }
            "loaded" -> {
                lastLoadedTitle = payload
                navigations.update { it + 1 }
                tabScope.launch {
                    installConsoleHook()
                    syncDocumentMetadata(fallbackTitle = payload)
                }
            }
            "error" -> {
                mainFrameError = payload
                errorSeq.update { it + 1 }
                updatePage { it.copy(loading = false, progress = 0) }
            }
            "terminated" -> {
                operations.end("RENDERER_GONE", "页面渲染进程已结束，请用 browser_open 重新打开页面。")
                tabScope.launch(Dispatchers.Main.immediate) {
                    if (!destroyed) onRenderGone()
                }
            }
        }
    }

    private suspend fun installConsoleHook() {
        runCatching {
            evalRaw(CONSOLE_HOOK_JS)
        }
    }

    private suspend fun drainPageConsoleBuffer() {
        val raw = runCatching {
            evalRaw("(function(){var b=window.__nxConsoleBuf||[];window.__nxConsoleBuf=[];return JSON.stringify(b);})()")
        }.getOrNull() ?: return
        val items = runCatching { Json.parseToJsonElement(raw).jsonArray }.getOrNull() ?: return
        items.forEach { el ->
            val obj = el.jsonObject
            val level = (obj["level"] as? JsonPrimitive)?.contentOrNull ?: "log"
            val text = (obj["message"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            console.append(level, text, currentUrl, 0)
        }
    }

    private suspend fun syncDocumentMetadata(fallbackTitle: String = "") {
        val raw = runCatching {
            evalRaw(
                "(function(){return JSON.stringify({url:location.href||'',title:document.title||'',historyLen:history.length||1});})()",
            )
        }.getOrNull()
        val parsed = raw?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
        val resolvedUrl = (parsed?.get("url") as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() && it != "about:blank" }
            ?: currentUrl
        val resolvedTitle = (parsed?.get("title") as? JsonPrimitive)?.contentOrNull
            ?.ifBlank { fallbackTitle }
            ?: fallbackTitle
        val historyLen = (parsed?.get("historyLen") as? JsonPrimitive)?.intOrNull ?: 1
        currentUrl = resolvedUrl
        val direction = pendingNavDirection.getAndSet(NavDirection.NORMAL)
        when (direction) {
            NavDirection.BACK -> {
                if (historyIndex > 0) historyIndex -= 1
            }
            NavDirection.FORWARD -> {
                if (historyIndex < historyTop) historyIndex += 1
            }
            NavDirection.NORMAL -> {
                if (resolvedUrl.isNotBlank() && resolvedUrl != lastSyncedUrl) {
                    if (lastSyncedUrl.isEmpty()) {
                        historyIndex = (historyLen - 1).coerceAtLeast(0)
                        historyTop = historyIndex
                    } else {
                        historyIndex += 1
                        historyTop = historyIndex
                    }
                }
            }
        }
        if (resolvedUrl.isNotBlank()) {
            lastSyncedUrl = resolvedUrl
        }
        val canBack = historyIndex > 0
        val canForward = historyIndex < historyTop
        updatePage {
            it.copy(
                url = resolvedUrl,
                title = resolvedTitle,
                loading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward,
            )
        }
    }

    private fun refreshOffscreenPreviewAsync() {
        tabScope.launch { refreshOffscreenPreviewIfNeeded() }
    }

    private suspend fun refreshOffscreenPreviewIfNeeded() {
        if (destroyed || embeddedClient != null) return
        val offscreen = backendMutex.withLock { offscreenClient } ?: return
        val snap = runCatching { offscreen.snapshot(0.0, 0.0, viewportWidthPt, viewportHeightPt) }.getOrNull() ?: return
        val bitmap = withContext(Dispatchers.IO) { decodeSkiaImageBitmap(snap.png) }
        if (bitmap != null) _previewBitmap.value = bitmap
    }

    private suspend fun snapshotNow(includeText: Boolean, textOffset: Int): BrowserSnapshot {
        assertCurrent()
        return parseBrowserSnapshot(call("snapshot", buildJsonObject { put("includeText", includeText); put("textOffset", textOffset) }))
    }

    private suspend fun settledSnapshot(): BrowserSnapshot {
        var snapshot = snapshotNow(includeText = false, textOffset = 0)
        repeat(BrowserTabDefaults.SETTLE_RETRIES) {
            if (!snapshot.loading && snapshot.elements.isNotEmpty()) return snapshot
            delay(BrowserTabDefaults.SETTLE_MS)
            snapshot = snapshotNow(includeText = false, textOffset = 0)
        }
        return snapshot
    }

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

    private suspend fun developerCall(op: String, args: JsonObject): String {
        val payload = JsonObject(args + ("sensitivePattern" to JsonPrimitive(BrowserFieldPolicy.pageHintPattern)))
        val raw = evalRaw("$developerScript(${JsonPrimitive(op)},$payload)")
        checkBrowserScriptResult(raw)
        return raw ?: "null"
    }

    private suspend fun call(op: String, args: JsonObject): String? {
        if (destroyed) throw BrowserActionException("NO_PAGE", "The Agent browser page was closed.")
        val payload = JsonObject(args + ("sensitivePattern" to JsonPrimitive(BrowserFieldPolicy.pageHintPattern)))
        val source = "$script(${JsonPrimitive(key)},${JsonPrimitive(op)},$payload)"
        return evalRaw(source)
    }

    private suspend fun evalRaw(source: String): String? {
        if (destroyed) throw BrowserActionException("NO_PAGE", "标签页已释放，请重新读取页面。")
        val (emb, off) = backendMutex.withLock { embeddedClient to offscreenClient }
        return withBrowserTimeout(BrowserTabDefaults.SCRIPT_TIMEOUT_MS, "PAGE_UNRESPONSIVE", "页面未响应脚本，请重新打开标签页后重试。") {
            try {
                when {
                    emb != null -> emb.eval(source)
                    off != null -> off.eval(source)
                    else -> throw BrowserActionException("NO_PAGE", "当前标签尚未打开网页。")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: BrowserActionException) {
                throw failure
            } catch (failure: Throwable) {
                throw BrowserActionException("SCRIPT_ERROR", failure.message ?: "脚本执行失败。")
            }
        }
    }

    private fun extractHost(url: String): String = runCatching { URI(url).host.orEmpty() }.getOrDefault("")

    private companion object {
        const val MOBILE_WIDTH = 390
        const val MOBILE_HEIGHT = 844
        const val DESKTOP_WIDTH = 1280
        const val DESKTOP_HEIGHT = 800

        val CONSOLE_HOOK_JS = """
            (function(){
              if (window.__nxConsoleHooked) return;
              window.__nxConsoleHooked = true;
              window.__nxConsoleBuf = [];
              var levels = ['log','debug','info','warn','error'];
              levels.forEach(function(lv){
                var orig = console[lv];
                console[lv] = function(){
                  try {
                    var msg = Array.prototype.slice.call(arguments).map(function(a){
                      return typeof a === 'string' ? a : JSON.stringify(a);
                    }).join(' ');
                    var mapped = lv === 'warn' ? 'warning' : (lv === 'info' ? 'log' : lv);
                    window.__nxConsoleBuf.push({level: mapped, message: msg});
                    if (window.__nxConsoleBuf.length > 200) window.__nxConsoleBuf.shift();
                  } catch(_) {}
                  if (orig) return orig.apply(console, arguments);
                };
              });
            })();
        """.trimIndent()
    }
}
