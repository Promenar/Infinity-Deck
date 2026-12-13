package com.promenar.infinity.ui.canvas

import androidx.annotation.VisibleForTesting
import com.promenar.infinity.ui.renderer.RichContentPalette
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.DataNode

internal const val MAX_CANVAS_INSERT_CHARS = 8_000
private const val MAX_CANVAS_DRAFT_CHARS = 64_000
internal const val CANVAS_CSP = "default-src 'none'; script-src 'unsafe-inline'; " +
    "style-src 'unsafe-inline'; img-src data:; font-src data:; media-src data:; " +
    "connect-src 'none'; frame-src 'none'; child-src 'none'; object-src 'none'; " +
    "worker-src 'none'; base-uri 'none'; form-action 'none'"
internal const val CANVAS_RESPONSE_CSP = "$CANVAS_CSP; sandbox allow-scripts"
internal val CANVAS_SECURITY_HEADERS = mapOf(
    "Content-Security-Policy" to CANVAS_RESPONSE_CSP,
    "Connection-Allowlist" to "()",
    "Cache-Control" to "no-store",
    "X-Content-Type-Options" to "nosniff",
    "Referrer-Policy" to "no-referrer",
    "X-DNS-Prefetch-Control" to "off",
)

/** Chromium 152 在 Android WebView 发布原生连接白名单；未知提供程序使用静态预览。 */
internal fun supportsCanvasNetworkIsolation(packageName: String?, versionName: String?): Boolean {
    val officialPackages = setOf("com.google.android.webview", "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary", "com.google.android.webview.beta", "com.google.android.webview.dev", "com.google.android.webview.canary")
    return packageName in officialPackages && (versionName?.substringBefore('.')?.toIntOrNull() ?: 0) >= 152
}

/** 消息端口只交付给主框架；令牌、文档地址与存活状态共同限制其有效期。 */
internal class CanvasBridgeGate(
    private val documentUrl: String,
    private val token: String,
    private val enabled: Boolean,
) {
    private var active = true

    fun revoke() { active = false }

    fun accept(payload: String?, currentUrl: String?): String? {
        if (!active || !enabled || currentUrl != documentUrl || payload == null || payload.length > MAX_CANVAS_INSERT_CHARS * 6 + 1_024) return null
        val value = runCatching { Json.parseToJsonElement(payload) as? JsonObject }.getOrNull() ?: return null
        fun text(key: String): String? = (value[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        if (text("token") != token || text("url") != documentUrl ||
            (value["mainFrame"] as? JsonPrimitive)?.booleanOrNull != true
        ) return null
        return text("text")?.takeIf { it.isNotBlank() && it.length <= MAX_CANVAS_INSERT_CHARS }
    }
}

/** 草稿读取与写入在主线程完成，切换会话后的旧页面不能写入新会话。 */
internal fun appendCanvasDraft(expectedSessionId: String, currentSessionId: String?, draft: String, text: String): String? {
    if (expectedSessionId != currentSessionId || text.isBlank() || text.length > MAX_CANVAS_INSERT_CHARS) return null
    val separator = if (draft.isEmpty() || draft.endsWith('\n')) "" else "\n"
    if (draft.length + separator.length + text.length > MAX_CANVAS_DRAFT_CHARS) return null
    return draft + separator + text
}

/** 离主线程预处理完成的画布文档，携带主题计算结果与可安全复用的清洗模板。 */
internal data class PreparedCanvasDocument(
    val source: String,
    val theme: CanvasTheme,
    val bridgeEnabled: Boolean,
    val sanitizedTemplate: String,
    val contentSha256: String,
    internal val hasBridgePlaceholder: Boolean,
) {
    /** 为本次独立文档会话物化最终安全 HTML；只读文档零开销直接复用，桥接文档替换全新随机令牌。 */
    internal fun materializeHtml(token: String): String = when {
        !bridgeEnabled -> sanitizedTemplate
        hasBridgePlaceholder -> sanitizedTemplate.replace(CanvasDocumentPrepareCache.bridgeTokenPlaceholder, token)
        else -> secureCanvasDocument(source, theme.style, token, bridgeEnabled = true)
    }
}

internal fun canvasSha256Hex(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    val chars = CharArray(digest.size * 2)
    val hex = "0123456789abcdef"
    for (i in digest.indices) {
        val value = digest[i].toInt() and 0xFF
        chars[i * 2] = hex[value ushr 4]
        chars[i * 2 + 1] = hex[value and 0x0F]
    }
    return String(chars)
}

/**
 * 线程安全的画布文档预处理 LRU 缓存（上限 24 条）：
 * - 只读预览/缩略图（bridgeEnabled = false）直接复用完整安全 HTML，彻底跳过重复 Jsoup 解析；
 * - 可交互画布（bridgeEnabled = true）仅缓存以不可预测进程级占位符生成的清洗模板，每次会话注册仍写入全新独立随机令牌与来源 URL。
 */
private object CanvasDocumentPrepareCache {
    private const val MAX_SANITIZE_ENTRIES = 24
    private const val MAX_THEME_ENTRIES = 32
    val bridgeTokenPlaceholder: String = "__INFINITY_CANVAS_BRIDGE_TOKEN_${UUID.randomUUID()}_${UUID.randomUUID()}__"

    private data class SanitizeKey(
        val htmlSha256: String,
        val styleHash: String,
        val bridgeEnabled: Boolean,
    )

    private data class ThemeKey(
        val htmlSha256: String,
        val palette: RichContentPalette,
    )

    internal data class SanitizedTemplate(
        val html: String,
        val hasPlaceholder: Boolean,
    )

    private val lock = Any()
    private val sanitizeEntries = object : LinkedHashMap<SanitizeKey, SanitizedTemplate>(MAX_SANITIZE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SanitizeKey, SanitizedTemplate>?): Boolean =
            size > MAX_SANITIZE_ENTRIES
    }
    private val themeEntries = object : LinkedHashMap<ThemeKey, CanvasTheme>(MAX_THEME_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ThemeKey, CanvasTheme>?): Boolean =
            size > MAX_THEME_ENTRIES
    }
    val parseCounter = AtomicInteger(0)

    fun peekPrepared(source: String, palette: RichContentPalette, bridgeEnabled: Boolean): PreparedCanvasDocument? {
        val isEmpty = synchronized(lock) { sanitizeEntries.isEmpty() || themeEntries.isEmpty() }
        if (isEmpty) return null
        val htmlSha256 = canvasSha256Hex(source)
        val theme = synchronized(lock) { themeEntries[ThemeKey(htmlSha256, palette)] } ?: return null
        val styleHash = canvasSha256Hex(theme.style)
        val template = synchronized(lock) { sanitizeEntries[SanitizeKey(htmlSha256, styleHash, bridgeEnabled)] } ?: return null
        return PreparedCanvasDocument(
            source = source,
            theme = theme,
            bridgeEnabled = bridgeEnabled,
            sanitizedTemplate = template.html,
            contentSha256 = htmlSha256,
            hasBridgePlaceholder = template.hasPlaceholder,
        )
    }

    fun getOrComputeTheme(source: String, htmlSha256: String, palette: RichContentPalette): CanvasTheme {
        val key = ThemeKey(htmlSha256, palette)
        synchronized(lock) { themeEntries[key] }?.let { return it }
        val computed = canvasTheme(palette, source)
        synchronized(lock) { themeEntries[key] = computed }
        return computed
    }

    fun getOrCreateTemplate(
        source: String,
        htmlSha256: String,
        style: String,
        bridgeEnabled: Boolean,
    ): SanitizedTemplate {
        val styleHash = canvasSha256Hex(style)
        val key = SanitizeKey(htmlSha256, styleHash, bridgeEnabled)
        synchronized(lock) { sanitizeEntries[key] }?.let { return it }

        if (!bridgeEnabled) {
            val sanitized = secureCanvasDocument(source, style, token = "", bridgeEnabled = false)
            val entry = SanitizedTemplate(html = sanitized, hasPlaceholder = false)
            synchronized(lock) { sanitizeEntries[key] = entry }
            return entry
        }

        // 防御性检查：若源码或样式碰巧出现占位符，则退回按次现算，不写入模板缓存。
        if (source.contains(bridgeTokenPlaceholder) || style.contains(bridgeTokenPlaceholder)) {
            return SanitizedTemplate(html = "", hasPlaceholder = false)
        }
        val templateHtml = secureCanvasDocument(source, style, token = bridgeTokenPlaceholder, bridgeEnabled = true)
        val entry = SanitizedTemplate(html = templateHtml, hasPlaceholder = true)
        synchronized(lock) { sanitizeEntries[key] = entry }
        return entry
    }

    fun clear() {
        synchronized(lock) {
            sanitizeEntries.clear()
            themeEntries.clear()
        }
        parseCounter.set(0)
    }

    fun sanitizeSize(): Int = synchronized(lock) { sanitizeEntries.size }
}

/** 同步探测预处理 LRU 缓存；命中时首帧可直接加载，避免主线程执行正则与 Jsoup 解析。 */
internal fun peekPreparedCanvasDocument(
    source: String,
    palette: RichContentPalette,
    bridgeEnabled: Boolean,
): PreparedCanvasDocument? = CanvasDocumentPrepareCache.peekPrepared(source, palette, bridgeEnabled)

/** 在默认计算调度器上完成画布主题判定与安全 HTML 清洗。 */
internal suspend fun prepareCanvasDocument(
    source: String,
    palette: RichContentPalette,
    bridgeEnabled: Boolean,
): PreparedCanvasDocument = withContext(Dispatchers.Default) {
    val htmlSha256 = canvasSha256Hex(source)
    val theme = CanvasDocumentPrepareCache.getOrComputeTheme(source, htmlSha256, palette)
    val template = CanvasDocumentPrepareCache.getOrCreateTemplate(source, htmlSha256, theme.style, bridgeEnabled)
    PreparedCanvasDocument(
        source = source,
        theme = theme,
        bridgeEnabled = bridgeEnabled,
        sanitizedTemplate = template.html,
        contentSha256 = htmlSha256,
        hasBridgePlaceholder = template.hasPlaceholder,
    )
}

@VisibleForTesting
internal fun clearCanvasDocumentCacheForTesting() {
    CanvasDocumentPrepareCache.clear()
}

@VisibleForTesting
internal fun canvasSanitizeCacheSizeForTesting(): Int = CanvasDocumentPrepareCache.sanitizeSize()

@VisibleForTesting
internal fun canvasSanitizeParseCountForTesting(): Int = CanvasDocumentPrepareCache.parseCounter.get()

/** 每次内容变化分配独立来源，旧页面与新页面不共享端口、存储或文档地址。 */
internal class CanvasDocumentSession {
    private data class Document(val key: Triple<String, String, Boolean>, val url: String, val token: String, val html: String, val bridge: Boolean)
    @Volatile private var document: Document? = null
    val currentUrl: String? get() = document?.url
    val currentToken: String? get() = document?.token
    val bridgeEnabled: Boolean get() = document?.bridge == true

    fun register(source: String, style: String, bridgeEnabled: Boolean): String {
        val key = Triple(source, style, bridgeEnabled)
        document?.takeIf { it.key == key }?.let { return it.url }
        val url = "https://canvas-${UUID.randomUUID()}.invalid/index.html"
        val token = UUID.randomUUID().toString()
        val template = CanvasDocumentPrepareCache.getOrCreateTemplate(
            source = source,
            htmlSha256 = canvasSha256Hex(source),
            style = style,
            bridgeEnabled = bridgeEnabled,
        )
        val html = when {
            !bridgeEnabled -> template.html
            template.hasPlaceholder -> template.html.replace(CanvasDocumentPrepareCache.bridgeTokenPlaceholder, token)
            else -> secureCanvasDocument(source, style, token, bridgeEnabled = true)
        }
        document = Document(key, url, token, html, bridgeEnabled)
        return url
    }

    /** 将离主线程已准备好的文档注册为当前独立来源，主线程不再执行 Jsoup 解析。 */
    fun registerPrepared(prepared: PreparedCanvasDocument): String {
        val key = Triple(prepared.source, prepared.theme.style, prepared.bridgeEnabled)
        document?.takeIf { it.key == key }?.let { return it.url }
        val url = "https://canvas-${UUID.randomUUID()}.invalid/index.html"
        val token = UUID.randomUUID().toString()
        val html = prepared.materializeHtml(token)
        document = Document(key, url, token, html, prepared.bridgeEnabled)
        return url
    }

    fun contentFor(url: String, isMainFrame: Boolean): String? = document?.takeIf { isMainFrame && it.url == url }?.html

    fun clear() { document = null }
}

private fun secureCanvasDocument(source: String, style: String, token: String, bridgeEnabled: Boolean): String {
    CanvasDocumentPrepareCache.parseCounter.incrementAndGet()
    val document = Jsoup.parse(source)
    document.outputSettings().prettyPrint(false)
    document.select("base,iframe,frame,frameset,object,embed,meta[http-equiv],meta[name=viewport],script[src],script[type=speculationrules],link").remove()
    document.head().prependElement("style").appendChild(DataNode(style))
    document.head().prependElement("script").appendChild(DataNode(canvasBootstrap(token, bridgeEnabled)))
    document.head().prependElement("meta").attr("name", "viewport").attr("content", "width=device-width, initial-scale=1.0, user-scalable=yes")
    document.head().prependElement("meta").attr("name", "referrer").attr("content", "no-referrer")
    document.head().prependElement("meta").attr("http-equiv", "Content-Security-Policy").attr("content", CANVAS_CSP)
    return document.outerHtml()
}

private fun canvasBootstrap(token: String, enabled: Boolean): String = """
    (() => {
      'use strict';
      // 阻断不受资源请求回调约束的实时通信；画布不创建子框架或工作线程。
      for (const name of ['RTCPeerConnection', 'webkitRTCPeerConnection', 'RTCIceGatherer']) {
        Object.defineProperty(window, name, { value: undefined, writable: false, configurable: false });
      }
      if (window.top !== window || ${!enabled}) return;
      let port = null;
      const queued = [];
      const serialize = JSON.stringify.bind(JSON);
      const send = text => serialize({ token: '$token', url: location.href, mainFrame: window.top === window, text });
      window.addEventListener('message', event => {
        if (event.data !== '$token' || port || event.ports.length !== 1) return;
        port = event.ports[0];
        for (const text of queued.splice(0)) port.postMessage(send(text));
      });
      Object.defineProperty(window, 'infinity', { configurable: false, writable: false, value: Object.freeze({
        insertText(text) {
          if (window.top !== window || typeof text !== 'string' || !text.trim() || text.length > $MAX_CANVAS_INSERT_CHARS) return false;
          if (port) port.postMessage(send(text));
          else if (queued.length < 8) queued.push(text);
          else return false;
          return true;
        }
      }) });
    })();
""".trimIndent()
