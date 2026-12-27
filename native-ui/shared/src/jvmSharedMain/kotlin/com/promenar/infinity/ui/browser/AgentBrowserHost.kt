package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserAvailability
import com.promenar.infinity.data.browser.BrowserConsoleEntry
import com.promenar.infinity.data.browser.BrowserController
import com.promenar.infinity.data.browser.BrowserDisplayMode
import com.promenar.infinity.data.browser.BrowserElement
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserNetworkEntry
import com.promenar.infinity.data.browser.BrowserPagePool
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserSessionEpochs
import com.promenar.infinity.data.browser.BrowserSnapshot
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.data.browser.withBrowserTimeout
import com.promenar.infinity.platform.PlatformAssets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 应用级 Agent 浏览器宿主：会话保存标签元数据，全局最多保留 [MAX_WEBVIEWS] 个底层页面视图。
 * Android 由 WebView 多配置文件承载，桌面端由 macOS 原生 WKWebView 承载。
 */
class AgentBrowserHost internal constructor(
    private val assets: PlatformAssets,
    private val tabFactory: PlatformBrowserTabFactory,
    private val availabilityProvider: () -> BrowserAvailability,
    private val onNewWindowTransport: ((Any?, () -> PlatformBrowserTab) -> Boolean)? = null,
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : BrowserController {
    private val main = mainDispatcher
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val sessions = LinkedHashMap<String, AgentBrowserSession>(4, 0.75f, true)
    private val pool = BrowserPagePool(MAX_WEBVIEWS)
    private val epochs = BrowserSessionEpochs()
    private val _sessionIds = MutableStateFlow<Set<String>>(emptySet())
    private val shutdownMutex = Mutex()
    @Volatile private var shutDown = false

    /** 已打开浏览器的聊天会话，界面据此显示浏览器入口。 */
    val sessionIds: StateFlow<Set<String>> = _sessionIds.asStateFlow()

    private val scripts = scope.async(Dispatchers.IO) {
        assets.readText("browser/agent-page.js") to assets.readText("browser/developer-page.js")
    }
    private var loadedScripts: Pair<String, String>? = null
    private val availability by lazy { availabilityProvider() }

    override fun availability(): BrowserAvailability = availability

    /** 仅主线程调用；会话未打开过浏览器时为空。 */
    fun session(sessionId: String): AgentBrowserSession? = sessions[sessionId]

    fun state(sessionId: String): StateFlow<BrowserUiState>? = sessions[sessionId]?.control?.state

    fun close(sessionId: String) {
        epochs.close(sessionId)
        sessions.remove(sessionId)?.destroy()
        _sessionIds.update { it - sessionId }
    }

    /** 在主调度器上销毁全部会话、推进代数并取消宿主协程作用域；重复调用幂等。 */
    suspend fun shutdown() {
        shutdownMutex.withLock {
            if (shutDown) return
            shutDown = true
            try {
                withContext(NonCancellable + main) {
                    val snapshot = sessions.entries.toList()
                    sessions.clear()
                    snapshot.forEach { (sessionId, session) ->
                        epochs.close(sessionId)
                        try {
                            session.destroy()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // 单个会话清理失败不阻断其余标签页与作用域释放。
                        }
                    }
                    _sessionIds.value = emptySet()
                }
            } finally {
                withContext(NonCancellable) {
                    scope.coroutineContext[Job]?.cancelAndJoin()
                }
            }
        }
    }

    /** 用户从地址栏打开网址，会话还没有浏览器时一并创建；仅主线程调用。 */
    fun openByUser(sessionId: String, url: String) = userAction(sessionId) { it.userOpen(url) }

    override suspend fun open(sessionId: String, url: String): BrowserSnapshot = withContext(main) { obtainReady(sessionId).open(url) }

    override suspend fun snapshot(sessionId: String, includeText: Boolean, textOffset: Int): BrowserSnapshot =
        withContext(main) { existing(sessionId).snapshot(includeText, textOffset) }

    override suspend fun describe(sessionId: String, ref: String): BrowserElement? =
        withContext(main) { existing(sessionId).describe(ref) }

    override suspend fun click(sessionId: String, element: BrowserElement): BrowserSnapshot =
        withContext(main) { existing(sessionId).click(element) }

    override suspend fun type(sessionId: String, element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot =
        withContext(main) { existing(sessionId).type(element, text, submit) }

    override suspend fun handOff(sessionId: String, element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot =
        withContext(main) { existing(sessionId).handOff(element, reason) }

    override suspend fun evaluate(sessionId: String, code: String): String = withContext(main) { existing(sessionId).evaluate(code) }
    override suspend fun console(sessionId: String, levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry> =
        withContext(main) { existing(sessionId).console(levels, sinceLastRead) }

    override suspend fun dom(sessionId: String, selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String =
        withContext(main) { existing(sessionId).dom(selector, limit, maxChars, textOnly) }

    override suspend fun network(sessionId: String): List<BrowserNetworkEntry> = withContext(main) { existing(sessionId).network() }
    override suspend fun screenshot(sessionId: String): ByteArray = captureScreenshot(sessionId).png

    override suspend fun captureScreenshot(sessionId: String): BrowserScreenshot = withContext(main) { existing(sessionId).screenshot() }
    override suspend fun setDisplayMode(sessionId: String, mode: BrowserDisplayMode): BrowserUiState =
        withContext(main) { obtainReady(sessionId).setDisplayMode(mode) }

    override suspend fun listTabs(sessionId: String): BrowserUiState = withContext(main) { obtainReady(sessionId).listTabs() }
    override suspend fun newTab(sessionId: String, url: String): BrowserUiState = withContext(main) { obtainReady(sessionId).newTab(url) }
    override suspend fun switchTab(sessionId: String, tabId: String): BrowserUiState = withContext(main) { existing(sessionId).switchTab(tabId) }
    override suspend fun closeTab(sessionId: String, tabId: String): BrowserUiState = withContext(main) { existing(sessionId).closeTab(tabId) }

    /** 界面入口返回 Job；脚本在 IO 预载，标签与模式结果从 state 观察。 */
    fun setDisplayModeByUser(sessionId: String, mode: BrowserDisplayMode) = userAction(sessionId) { it.setDisplayModeByUser(mode) }
    fun newTabByUser(sessionId: String, url: String = "") = userAction(sessionId) { it.newTabByUser(url) }
    fun switchTabByUser(sessionId: String, tabId: String) = userAction(sessionId) { it.switchTabByUser(tabId) }
    fun closeTabByUser(sessionId: String, tabId: String) = userAction(sessionId) { it.closeTabByUser(tabId) }

    private fun userAction(sessionId: String, action: (AgentBrowserSession) -> Unit): Job {
        val epoch = epochs.capture(sessionId)
        return scope.launch {
            try {
                if (shutDown) return@launch
                loadScripts()
                if (shutDown || !epochs.isCurrent(sessionId, epoch)) return@launch
                val session = obtain(sessionId)
                action(session)
                session.control.updatePage { it.copy(lastErrorCode = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: BrowserActionException) {
                sessions[sessionId]?.control?.updatePage { it.copy(lastErrorCode = failure.code) }
            } catch (_: Exception) {
                sessions[sessionId]?.control?.updatePage { it.copy(lastErrorCode = "BROWSER_FAILED") }
            }
        }
    }

    private suspend fun obtainReady(sessionId: String): AgentBrowserSession {
        ensureOpen()
        val epoch = epochs.capture(sessionId)
        loadScripts()
        ensureOpen()
        if (!epochs.isCurrent(sessionId, epoch)) throw BrowserActionException("NO_PAGE", "浏览器会话已关闭。")
        return obtain(sessionId)
    }

    private suspend fun loadScripts() {
        if (loadedScripts != null) return
        loadedScripts = withBrowserTimeout(5_000L, "BROWSER_INITIALIZING", "浏览器脚本加载超时，请稍后重试。") {
            try {
                scripts.await()
            } catch (cancelled: CancellationException) {
                if (shutDown) throw BrowserActionException("NO_PAGE", "浏览器宿主已关闭。")
                throw cancelled
            } catch (_: Exception) {
                throw BrowserActionException("BROWSER_INIT_FAILED", "无法读取浏览器脚本，请重启应用后重试。")
            }
        }
    }

    private fun existing(sessionId: String): AgentBrowserSession {
        ensureOpen()
        return sessions[sessionId] ?: throw BrowserActionException("NO_PAGE", "No page is open in the Agent browser.")
    }

    private fun obtain(sessionId: String): AgentBrowserSession {
        ensureOpen()
        sessions[sessionId]?.let { return it }
        val source = loadedScripts ?: throw BrowserActionException("BROWSER_INITIALIZING", "浏览器脚本正在加载。")
        val session = AgentBrowserSession(
            tabFactory = tabFactory,
            script = source.first,
            developerScript = source.second,
            scope = scope,
            pool = pool,
            onNewWindowTransport = onNewWindowTransport,
        )
        sessions[sessionId] = session
        _sessionIds.update { it + sessionId }
        return session
    }

    private fun ensureOpen() {
        if (shutDown) throw BrowserActionException("NO_PAGE", "浏览器宿主已关闭。")
    }

    companion object {
        const val MAX_WEBVIEWS = 6
        const val PROFILE_NAME = "infinity-agent-browser"
    }
}
