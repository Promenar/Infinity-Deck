package com.promenar.infinity.ui.renderer

import android.webkit.WebView
import androidx.annotation.VisibleForTesting
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup

internal const val RICH_CONTENT_CSP = "default-src 'none'; " +
    "script-src https: 'unsafe-inline' 'unsafe-eval'; style-src https: 'unsafe-inline'; " +
    "img-src https: data:; font-src https: data:; connect-src https:; " +
    "media-src https://workspace-media.infinity.invalid; " +
    "frame-src 'none'; object-src 'none'; worker-src 'none'; base-uri 'none'; form-action 'none'"

internal fun richContentSha256Hex(text: String): String {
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

/** 富内容安全清洗结果的线程安全 LRU 缓存（上限 32 条），配合离主线程预处理避免主线程重复 Jsoup 解析。 */
private object RichContentSanitizeCache {
    private const val MAX_ENTRIES = 32

    private data class Key(val sha256: String, val length: Int)

    private val lock = Any()
    private val entries = object : LinkedHashMap<Key, String>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, String>?): Boolean =
            size > MAX_ENTRIES
    }
    val parseCounter = AtomicInteger(0)

    fun peek(html: String): String? {
        val empty = synchronized(lock) { entries.isEmpty() }
        if (empty) return null
        val key = Key(richContentSha256Hex(html), html.length)
        return synchronized(lock) { entries[key] }
    }

    fun getOrCompute(html: String, compute: () -> String): String {
        val key = Key(richContentSha256Hex(html), html.length)
        synchronized(lock) { entries[key] }?.let { return it }
        val sanitized = compute()
        synchronized(lock) { entries[key] = sanitized }
        return sanitized
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
        parseCounter.set(0)
    }

    fun size(): Int = synchronized(lock) { entries.size }
}

internal fun peekSecuredRichContentDocument(html: String): String? =
    RichContentSanitizeCache.peek(html)

internal fun secureRichContentDocument(html: String): String =
    RichContentSanitizeCache.getOrCompute(html) {
        RichContentSanitizeCache.parseCounter.incrementAndGet()
        val document = Jsoup.parse(html)
        document.outputSettings().prettyPrint(false)
        document.head().prependElement("meta").attr("http-equiv", "Content-Security-Policy").attr("content", RICH_CONTENT_CSP)
        document.head().prependElement("meta").attr("name", "referrer").attr("content", "no-referrer")
        document.outerHtml()
    }

/** 在默认计算调度器上执行 Jsoup 安全清洗并写入 LRU 缓存。 */
internal suspend fun prepareRichContentDocument(html: String): String =
    withContext(Dispatchers.Default) { secureRichContentDocument(html) }

@VisibleForTesting
internal fun clearRichContentDocumentCacheForTesting() {
    RichContentSanitizeCache.clear()
}

@VisibleForTesting
internal fun richContentDocumentCacheSizeForTesting(): Int = RichContentSanitizeCache.size()

@VisibleForTesting
internal fun richContentDocumentParseCountForTesting(): Int = RichContentSanitizeCache.parseCounter.get()

internal fun WebView.loadRichContent(html: String) {
    val client = checkNotNull(webViewClient as? RichContentWebViewClient) { "富内容必须使用安全客户端" }
    client.loadDocument(this, html)
}
