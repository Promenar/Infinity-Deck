package com.promenar.infinity.ui.browser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.data.browser.BrowserActionException
import com.promenar.infinity.data.browser.BrowserConsoleEntry
import com.promenar.infinity.data.browser.BrowserControl
import com.promenar.infinity.data.browser.BrowserDisplayMode
import com.promenar.infinity.data.browser.BrowserElement
import com.promenar.infinity.data.browser.BrowserHandoffReason
import com.promenar.infinity.data.browser.BrowserNetworkEntry
import com.promenar.infinity.data.browser.BrowserScreenshot
import com.promenar.infinity.data.browser.BrowserSnapshot
import com.promenar.infinity.data.browser.BrowserUiState
import com.promenar.infinity.ui.theme.InfinityBrowserAgentHighlight
import com.promenar.infinity.ui.theme.InfinityBrowserHandoffHighlight
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** 跨端 Agent 浏览器标签页抽象：Android 由 WebView 承载，桌面端由 macOS 原生 WKWebView 承载。 */
internal interface PlatformBrowserTab {
    val pageState: BrowserUiState
    val busy: Boolean
    val isAttached: Boolean
    val platformView: Any? get() = null

    fun restore(url: String)
    suspend fun awaitRestored()
    fun goBack()
    fun goForward()
    fun reload()
    fun userOpen(url: String)
    fun applyDisplayMode(mode: BrowserDisplayMode, reload: Boolean = true)

    suspend fun open(url: String): BrowserSnapshot
    suspend fun snapshot(includeText: Boolean, textOffset: Int): BrowserSnapshot
    suspend fun describe(ref: String): BrowserElement?
    suspend fun click(element: BrowserElement): BrowserSnapshot
    suspend fun type(element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot
    suspend fun handOff(element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot
    suspend fun evaluate(code: String): String
    suspend fun readConsole(levels: Set<String>, sinceLastRead: Boolean): List<BrowserConsoleEntry>
    suspend fun dom(selector: String, limit: Int, maxChars: Int, textOnly: Boolean): String
    suspend fun readNetwork(): List<BrowserNetworkEntry>
    suspend fun screenshot(): BrowserScreenshot

    fun detach()
    fun destroy()
}

internal fun interface PlatformBrowserTabFactory {
    fun create(
        script: String,
        control: BrowserControl,
        developerScript: String,
        onPageChanged: (BrowserUiState) -> Unit,
        assertCurrent: () -> Unit,
        onNewWindow: (Any?) -> Boolean,
        onRenderGone: () -> Unit,
    ): PlatformBrowserTab
}

internal object BrowserTabDefaults {
    val WEB_SCHEMES = setOf("http", "https")
    val AGENT_COLOR: String = InfinityBrowserAgentHighlight.toBrowserCssHex()
    val HANDOFF_COLOR: String = InfinityBrowserHandoffHighlight.toBrowserCssHex()
    const val HIGHLIGHT_LEAD_MS = 450L
    const val SETTLE_MS = 600L
    const val SETTLE_RETRIES = 5
    const val OPEN_START_TIMEOUT_MS = 8_000L
    const val ACTION_START_TIMEOUT_MS = 1_500L
    const val SUBMIT_START_TIMEOUT_MS = 3_000L
    const val LOAD_TIMEOUT_MS = 25_000L
    const val SCRIPT_TIMEOUT_MS = 10_000L
}

private fun Color.toBrowserCssHex(): String = String.format(Locale.US, "#%06X", toArgb() and 0xFFFFFF)

internal fun checkBrowserScriptResult(raw: String?) {
    val result = runCatching { Json.parseToJsonElement(raw ?: "null").jsonObject }.getOrNull()
        ?: throw BrowserActionException("SCRIPT_ERROR", "The browser script returned no result.")
    if ((result["ok"] as? JsonPrimitive)?.booleanOrNull == true) return
    val code = (result["error"] as? JsonPrimitive)?.contentOrNull ?: "SCRIPT_ERROR"
    val message = (result["message"] as? JsonPrimitive)?.contentOrNull ?: "The browser action failed."
    throw BrowserActionException(code, message)
}

/** 保留当前 WebView 的 Chromium 版本，使桌面 UA 随系统更新。 */
internal fun desktopBrowserUserAgent(mobile: String): String {
    val version = Regex("Chrome/[0-9.]+").find(mobile)?.value ?: "Chrome"
    return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $version Safari/537.36"
}
