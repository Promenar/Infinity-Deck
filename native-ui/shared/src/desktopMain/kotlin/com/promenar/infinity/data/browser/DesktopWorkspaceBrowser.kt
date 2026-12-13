package com.promenar.infinity.data.browser

import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.platform.PlatformAssets
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** 每个会话拥有单独的非持久 WebKit 页面；DOM 引用随页面生命周期释放。 */
class DesktopWorkspaceBrowser(private val assets: PlatformAssets) : BrowserController {
    private data class Page(val view: WkOffscreenClient, val key: String, var generation: String = UUID.randomUUID().toString())
    private val mutex = Mutex()
    private val pages = linkedMapOf<String, Page>()
    private val script by lazy { assets.readText("browser/agent-page.js").trim() }
    private var closed = false

    override fun availability(): BrowserAvailability =
        if (runCatching { WkBridgeNative.load() }.isSuccess) BrowserAvailability.Supported
        else BrowserAvailability.Unsupported(null)

    override suspend fun open(sessionId: String, url: String): BrowserSnapshot = mutex.withLock {
        check(!closed) { "浏览器已关闭" }
        val address = BrowserArguments.url(buildJsonObject { put("url", url) })
        val page = Page(WkOffscreenClient.create(WIDTH, HEIGHT), UUID.randomUUID().toString())
        try {
            page.view.loadWebUrl(address)
            page.view.awaitEvent("loaded")
            val snapshot = snapshot(page, false, 0)
            pages.remove(sessionId)?.view?.close()
            if (pages.size >= MAX_PAGES) pages.remove(pages.keys.first())?.view?.close()
            pages[sessionId] = page
            snapshot
        } catch (failure: Throwable) {
            page.view.close()
            throw failure
        }
    }

    override suspend fun snapshot(sessionId: String, includeText: Boolean, textOffset: Int): BrowserSnapshot =
        mutex.withLock { snapshot(requirePage(sessionId), includeText, textOffset) }

    override suspend fun describe(sessionId: String, ref: String): BrowserElement? = mutex.withLock {
        describe(requirePage(sessionId), ref)
    }

    override suspend fun click(sessionId: String, element: BrowserElement): BrowserSnapshot =
        action(sessionId, element, "click", JsonObject(emptyMap()))

    override suspend fun type(sessionId: String, element: BrowserElement, text: String, submit: Boolean): BrowserSnapshot =
        action(sessionId, element, "type", buildJsonObject {
            put("text", BrowserArguments.text(buildJsonObject { put("text", text) }))
            put("submit", submit)
        })

    override suspend fun screenshot(sessionId: String): ByteArray = mutex.withLock {
        requirePage(sessionId).view.snapshot(0.0, 0.0, WIDTH.toDouble(), HEIGHT.toDouble()).png
    }

    override suspend fun handOff(sessionId: String, element: BrowserElement, reason: BrowserHandoffReason): BrowserSnapshot =
        throw BrowserActionException("USER_HANDOFF_REQUIRED", "请在可交互的浏览器窗口中完成敏感操作。")

    suspend fun closeSession(sessionId: String) = mutex.withLock { pages.remove(sessionId)?.view?.close(); Unit }

    suspend fun shutdown() = mutex.withLock {
        closed = true
        pages.values.forEach { it.view.close() }
        pages.clear()
    }

    private suspend fun action(sessionId: String, element: BrowserElement, operation: String, arguments: JsonObject) =
        mutex.withLock {
            val page = requirePage(sessionId)
            val current = describe(page, element.ref)
            if (current == null || current.browserTabId != element.browserTabId) {
                throw BrowserActionException("STALE_REF", "请从当前页面快照重新选择元素。")
            }
            if (BrowserFieldPolicy.classify(current) != null) {
                throw BrowserActionException("SENSITIVE_FIELD", "敏感字段需要由用户填写。")
            }
            val result = Json.parseToJsonElement(call(page, operation,
                JsonObject(arguments + ("ref" to JsonPrimitive(current.ref))))).jsonObject
            if ((result["ok"] as? JsonPrimitive)?.booleanOrNull != true) {
                throw BrowserActionException((result["error"] as? JsonPrimitive)?.contentOrNull ?: "SCRIPT_ERROR",
                    "浏览器未能完成操作，请重新读取页面。")
            }
            snapshot(page, false, 0)
        }

    private suspend fun describe(page: Page, ref: String): BrowserElement? {
        verifyPage(page)
        val args = buildJsonObject { put("ref", ref) }
        BrowserArguments.ref(args)
        return parseBrowserElement(call(page, "describe", args))?.copy(browserTabId = page.generation)
    }

    private suspend fun snapshot(page: Page, includeText: Boolean, offset: Int): BrowserSnapshot {
        require(offset >= 0)
        verifyPage(page)
        val snapshot = parseBrowserSnapshot(call(page, "snapshot", buildJsonObject {
            put("includeText", includeText)
            put("textOffset", offset)
        }))
        return snapshot.copy(elements = snapshot.elements.map { it.copy(browserTabId = page.generation) })
    }

    private suspend fun verifyPage(page: Page) {
        // 一次真实文档导航会清空 window 标记，拒绝沿用上个文档的 e1 等短引用。
        val candidate = UUID.randomUUID().toString()
        page.generation = page.view.eval(
            "(window[${JsonPrimitive(page.key + "-document")}] ||= ${JsonPrimitive(candidate)})",
        )
    }

    private suspend fun call(page: Page, operation: String, arguments: JsonObject): String {
        val payload = JsonObject(arguments + ("sensitivePattern" to JsonPrimitive(BrowserFieldPolicy.pageHintPattern)))
        return page.view.eval("$script(${JsonPrimitive(page.key)},${JsonPrimitive(operation)},$payload)")
    }

    private fun requirePage(sessionId: String): Page =
        pages[sessionId] ?: throw BrowserActionException("NO_PAGE", "当前会话尚未打开网页。")

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 800
        const val MAX_PAGES = 8
    }
}
