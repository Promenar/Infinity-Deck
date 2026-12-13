package com.promenar.infinity.ui.browser

import com.promenar.infinity.data.browser.BROWSER_ACTION_TIMEOUT_MS
import com.promenar.infinity.data.browser.BROWSER_CONTROL_TIMEOUT_MS
import com.promenar.infinity.data.browser.BROWSER_HANDOFF_TIMEOUT_MS
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserActionKind
import com.promenar.infinity.data.browser.BrowserAgentAction
import com.promenar.infinity.data.browser.BrowserConsoleEntry
import com.promenar.infinity.data.browser.BrowserControl
import com.promenar.infinity.data.browser.BrowserDisplayMode
import com.promenar.infinity.data.browser.BrowserElement
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserMode
import com.promenar.infinity.data.browser.BrowserNetworkEntry
import com.promenar.infinity.data.browser.BrowserOperationLifetime
import com.promenar.infinity.data.browser.BrowserPagePool
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserSnapshot
import com.promenar.infinity.data.browser.BrowserTabState
import com.promenar.infinity.data.browser.BrowserTabs
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.data.browser.withBrowserTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 一个聊天的浏览器，操作权和显示模式由全部标签共享。仅在主线程调用。 */
class AgentBrowserSession internal constructor(
    private val tabFactory: PlatformBrowserTabFactory,
    private val script: String,
    private val developerScript: String,
    private val scope: CoroutineScope,
    private val pool: BrowserPagePool,
    private val onNewWindowTransport: ((Any?, () -> PlatformBrowserTab) -> Boolean)? = null,
) {
    val control = BrowserControl()
    private val tabs = BrowserTabs()
    private val pages = mutableMapOf<String, PlatformBrowserTab>()
    private val mutex = Mutex()
    private val operations = BrowserOperationLifetime()
    private val protectedPages = mutableSetOf<String>()
    internal var isDestroyed = false
        private set
    private var idleJob: Job? = null
    internal var lastExposedPlatformView: Any? = null

    init {
        tabs.create()
        publish()
    }

    val isAttached: Boolean get() = pages.values.any { it.isAttached }
    val waitingForUser: Boolean get() = control.state.value.mode in setOf(BrowserMode.USER, BrowserMode.HANDOFF)

    internal fun activeTabs(): Collection<PlatformBrowserTab> = pages.values

    internal fun currentTab(): PlatformBrowserTab = currentPage()

    /** 配额全被保护时返回 null，界面显示容量提示并允许关闭标签后重试。 */
    internal fun currentTabOrNull(): PlatformBrowserTab? {
        if (isDestroyed) return null
        return try {
            currentPage().also { page ->
                page.platformView?.let { lastExposedPlatformView = it }
                if (control.state.value.lastErrorCode == "BROWSER_CAPACITY") {
                    control.updatePage { state -> state.copy(lastErrorCode = null) }
                }
            }
        } catch (failure: BrowserActionException) {
            if (failure.code == "BROWSER_CAPACITY") {
                control.updatePage { it.copy(lastErrorCode = failure.code) }
                null
            } else {
                throw failure
            }
        }
    }

    private fun detachAll() {
        pages.values.filter { it.isAttached }.forEach { it.detach() }
    }

    fun takeOver() = control.userTakeOver(explicit = true)
    fun handBack() = control.handBack()
    fun goBack() = currentPage().goBack()
    fun goForward() = currentPage().goForward()
    fun reload() = currentPage().reload()
    fun userOpen(url: String) {
        currentPage().userOpen(url)
    }

    /** 界面入口会立即接手，挂起后续 Agent 动作；前台正在执行的回调仍可完成。 */
    fun setDisplayModeByUser(mode: BrowserDisplayMode) {
        control.userTakeOver(explicit = true)
        changeDisplayMode(mode)
    }

    fun newTabByUser(url: String = ""): String {
        control.userTakeOver(explicit = true)
        return createTab(url).id
    }

    fun switchTabByUser(tabId: String) {
        control.userTakeOver(explicit = true)
        selectTab(tabId)
    }

    fun closeTabByUser(tabId: String) {
        control.userTakeOver(explicit = true)
        removeTab(tabId)
    }

    suspend fun open(url: String): BrowserSnapshot = agent { currentPage().open(url) }
    suspend fun snapshot(includeText: Boolean, textOffset: Int): BrowserSnapshot = agent { readyPage().snapshot(includeText, textOffset) }
    suspend fun describe(ref: String): BrowserElement? = agent { readyPage().describe(ref)?.copy(browserTabId = tabs.currentId) }
    suspend fun click(element: BrowserElement): BrowserSnapshot = agent { checkedPage(element).click(element) }
    suspend fun type(element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot = agent { checkedPage(element).type(element, text, submit) }
    suspend fun handOff(element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot =
        agent(timeoutMs = BROWSER_HANDOFF_TIMEOUT_MS + BROWSER_ACTION_TIMEOUT_MS) {
            checkedPage(element).handOff(element, reason)
        }

    suspend fun evaluate(code: String): String = agent { readyPage().evaluate(code) }
    suspend fun console(levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry> = agent { readyPage().readConsole(levels, sinceLastRead) }
    suspend fun dom(selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String = agent { readyPage().dom(selector, limit, maxChars, textOnly) }
    suspend fun network(): List<BrowserNetworkEntry> = agent { readyPage().readNetwork() }
    suspend fun screenshot(): BrowserScreenshot = agent { readyPage().screenshot() }
    suspend fun listTabs(): BrowserUiState = agent { control.state.value }
    suspend fun setDisplayMode(mode: BrowserDisplayMode): BrowserUiState = agent {
        changeDisplayMode(mode)
        control.state.value
    }

    suspend fun newTab(url: String): BrowserUiState = agent {
        createTab(url)
        control.state.value
    }

    suspend fun switchTab(tabId: String): BrowserUiState = agent {
        selectTab(tabId)
        control.state.value
    }

    suspend fun closeTab(tabId: String): BrowserUiState = agent {
        removeTab(tabId)
        control.state.value
    }

    private suspend fun <T> agent(
        timeoutMs: Long = BROWSER_ACTION_TIMEOUT_MS,
        block: suspend () -> T,
    ): T = withBrowserTimeout(timeoutMs, "BROWSER_TIMEOUT", "浏览器操作超时。请检查当前标签页后重试。") {
        operations.run {
            mutex.withLock {
                if (!control.awaitAgentTurn(BROWSER_CONTROL_TIMEOUT_MS)) {
                    throw BrowserActionException("USER_TIMEOUT", "浏览器由用户操作。请在浏览器中交回操作权后重试。")
                }
                idleJob?.cancel()
                control.updatePage { it.copy(lastErrorCode = null) }
                control.agentStarted(BrowserAgentAction(BrowserActionKind.SNAPSHOT))
                tabs.currentId?.let { protectedPages += it }
                try {
                    block()
                } finally {
                    protectedPages.clear()
                    if (!isDestroyed) {
                        idleJob = scope.launch {
                            delay(6_000L)
                            control.agentIdle()
                        }
                    }
                }
            }
        }
    }

    private suspend fun checkedPage(element: BrowserElement): PlatformBrowserTab {
        if (element.browserTabId != null && element.browserTabId != tabs.currentId) {
            throw BrowserActionException("STALE_REF", "当前标签已变化，请重新读取 browser_snapshot。")
        }
        return readyPage()
    }

    private suspend fun readyPage(): PlatformBrowserTab = currentPage().also { it.awaitRestored() }
    private fun currentPage(): PlatformBrowserTab = obtainPage(tabs.currentId ?: throw BrowserActionException("NO_PAGE", "未打开标签页。"))

    private fun obtainPage(id: String): PlatformBrowserTab {
        if (isDestroyed) throw BrowserActionException("NO_PAGE", "浏览器会话已关闭。")
        pages[id]?.let {
            pool.touch(id)
            return it
        }
        val saved = tabs.require(id)
        pool.acquire(
            id,
            canRelease = {
                val page = pages[id]
                page != null && !page.isAttached && !page.busy && id !in protectedPages && !(waitingForUser && tabs.currentId == id)
            },
            release = { releasePage(id) },
        )
        try {
            val page = tabFactory.create(
                script = script,
                control = control,
                developerScript = developerScript,
                onPageChanged = { updatePage(id, it) },
                assertCurrent = {
                    if (tabs.currentId != id) {
                        throw BrowserActionException("STALE_REF", "当前标签已变化，请重新读取 browser_snapshot。")
                    }
                },
                onNewWindow = { transport -> handleNewWindow(transport) },
                onRenderGone = { releasePage(id) },
            )
            pages[id] = page
            page.applyDisplayMode(tabs.displayMode, reload = false)
            tabs.update(id) { it.copy(released = false) }
            if (saved.url.isNotBlank() && saved.url != "about:blank") page.restore(saved.url)
            publish()
            return page
        } catch (failure: Throwable) {
            pool.remove(id)
            throw failure
        }
    }

    private fun handleNewWindow(transport: Any?): Boolean {
        val handler = onNewWindowTransport ?: return false
        return try {
            handler(transport) {
                val tab = createTab("")
                obtainPage(tab.id)
            }
        } catch (_: BrowserActionException) {
            false
        }
    }

    private fun createTab(url: String): BrowserTabState {
        val previous = tabs.currentId
        val tab = tabs.create(url)
        detachAll()
        try {
            obtainPage(tab.id)
        } catch (failure: Throwable) {
            tabs.close(tab.id)
            previous?.let { tabs.select(it) }
            publish()
            throw failure
        }
        publish()
        return tabs.require(tab.id)
    }

    private fun selectTab(id: String) {
        tabs.require(id)
        val previous = tabs.currentId
        detachAll()
        tabs.select(id)
        try {
            obtainPage(id)
        } catch (failure: Throwable) {
            previous?.let { tabs.select(it) }
            publish()
            throw failure
        }
        publish()
    }

    private fun removeTab(id: String) {
        tabs.require(id)
        releasePage(id)
        tabs.close(id)
        // 保留一个空标签，现有 WebView 容器在最后一个页面关闭后仍有稳定挂载点。
        if (tabs.currentId == null) tabs.create()
        publish()
        currentPage()
    }

    private fun releasePage(id: String) {
        pages.remove(id)?.destroy()
        pool.remove(id)
        tabs.update(id) { it.copy(released = true, loading = false) }
        publish()
    }

    private fun changeDisplayMode(mode: BrowserDisplayMode) {
        if (tabs.displayMode == mode) return
        tabs.setDisplayMode(mode)
        // 非当前标签释放后按新模式恢复，避免同时重载全部页面。
        pages.keys.filter { it != tabs.currentId }.toList().forEach(::releasePage)
        pages[tabs.currentId]?.applyDisplayMode(mode)
        publish()
    }

    private fun updatePage(id: String, page: BrowserUiState) {
        tabs.update(id) { it.copy(title = page.title, url = page.url, loading = page.loading, released = false) }
        publish()
    }

    private fun publish() {
        val page = pages[tabs.currentId]?.pageState
        val tab = tabs.currentId?.let { tabs.require(it) }
        control.updatePage {
            it.copy(
                url = tab?.url.orEmpty(),
                title = tab?.title.orEmpty(),
                loading = tab?.loading ?: false,
                progress = page?.progress ?: 0,
                canGoBack = page?.canGoBack ?: false,
                canGoForward = page?.canGoForward ?: false,
                tabs = tabs.list(),
                currentTabId = tabs.currentId,
                displayMode = tabs.displayMode,
            )
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        operations.end("NO_PAGE", "浏览器会话已关闭。")
        idleJob?.cancel()
        pages.keys.toList().forEach(::releasePage)
        control.endHandoff()
    }
}
