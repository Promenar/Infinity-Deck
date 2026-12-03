package com.promenar.infinity.ui.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import com.promenar.infinity.ui.theme.InfinityLightColorScheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** 静态画布缩略图的缓存键：会话、画布、版本、深浅主题与源码内容指纹共同唯一标识一张快照。 */
data class CanvasThumbnailKey(
    val sessionId: String,
    val canvasId: String,
    val version: Int,
    val isDark: Boolean,
    val contentSha256: String,
)

private data class ThumbnailSlotKey(
    val sessionId: String,
    val canvasId: String,
    val version: Int,
    val isDark: Boolean,
)

internal data class ThumbnailViewportSize(
    val viewportWidthPx: Int,
    val viewportHeightPx: Int,
    val bitmapWidthPx: Int,
    val bitmapHeightPx: Int,
)

private const val THUMBNAIL_LOGICAL_WIDTH_DP = 400f
private const val THUMBNAIL_LOGICAL_HEIGHT_DP = 280f
private const val MAX_THUMBNAIL_BITMAP_WIDTH_PX = 960
private const val MIN_THUMBNAIL_BITMAP_WIDTH_PX = 400
private const val THUMBNAIL_WEBP_QUALITY = 88
private const val THUMBNAIL_CAPTURE_TIMEOUT_MS = 3_000L
private const val THUMBNAIL_VISUAL_STATE_TIMEOUT_MS = 800L
private const val THUMBNAIL_HOST_ATTACH_TIMEOUT_MS = 1_500L
private const val THUMBNAIL_SCRIPT_SETTLE_DELAY_MS = 180L
private const val THUMBNAIL_WEBP_SUFFIX = ".webp"

private fun ComposeColor.toCssHex(): String =
    String.format(Locale.US, "#%06X", toArgb() and 0xFFFFFF)

private fun paletteFromScheme(
    scheme: androidx.compose.material3.ColorScheme,
    isDark: Boolean,
): RichContentPalette = RichContentPalette(
    background = scheme.background.toCssHex(),
    foreground = scheme.onBackground.toCssHex(),
    surface = scheme.surfaceContainer.toCssHex(),
    outline = scheme.outline.toCssHex(),
    primary = scheme.primary.toCssHex(),
    error = scheme.error.toCssHex(),
    codeBackground = scheme.surfaceContainerLow.toCssHex(),
    codeForeground = scheme.secondary.toCssHex(),
    isDark = isDark,
)

private val DEFAULT_DARK_PALETTE = paletteFromScheme(InfinityDarkColorScheme, isDark = true)
private val DEFAULT_LIGHT_PALETTE = paletteFromScheme(InfinityLightColorScheme, isDark = false)

internal fun computeThumbnailViewportSize(density: Float): ThumbnailViewportSize {
    val safeDensity = density.takeIf { it.isFinite() && it > 0f } ?: 2f
    val viewportWidth = (THUMBNAIL_LOGICAL_WIDTH_DP * safeDensity).roundToInt().coerceIn(400, 1_600)
    val viewportHeight = (THUMBNAIL_LOGICAL_HEIGHT_DP * safeDensity).roundToInt().coerceIn(280, 1_120)
    val bitmapWidth = viewportWidth.coerceIn(MIN_THUMBNAIL_BITMAP_WIDTH_PX, MAX_THUMBNAIL_BITMAP_WIDTH_PX)
    val bitmapHeight = (bitmapWidth * THUMBNAIL_LOGICAL_HEIGHT_DP / THUMBNAIL_LOGICAL_WIDTH_DP).roundToInt().coerceAtLeast(1)
    return ThumbnailViewportSize(
        viewportWidthPx = viewportWidth,
        viewportHeightPx = viewportHeight,
        bitmapWidthPx = bitmapWidth,
        bitmapHeightPx = bitmapHeight,
    )
}

internal fun sanitizeCanvasThumbnailSegment(canvasId: String): String {
    val sanitized = buildString(canvasId.length) {
        for (ch in canvasId) {
            if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.') {
                append(ch)
            } else {
                append('_')
            }
        }
    }.trim('.')
    return sanitized.ifEmpty { "canvas" }
}

internal fun thumbnailShortSha16(contentSha256: String): String {
    val normalized = contentSha256.lowercase(Locale.US).filter { it in '0'..'9' || it in 'a'..'f' }
    return if (normalized.isEmpty()) "0000000000000000" else normalized.take(16)
}

internal fun canvasThumbnailSessionDir(root: File, sessionId: String): File =
    File(root, canvasSha256Hex(sessionId))

internal fun canvasThumbnailFilePrefix(canvasId: String, version: Int, isDark: Boolean): String =
    "${sanitizeCanvasThumbnailSegment(canvasId)}_v${version}_${if (isDark) "dark" else "light"}_"

/** 规范化缩略图落盘路径：`<root>/<sha256(sessionId)>/<canvasId>_v<version>_<dark|light>_<sha16>.webp`。 */
internal fun canvasThumbnailCacheFile(root: File, key: CanvasThumbnailKey): File {
    val sessionDir = canvasThumbnailSessionDir(root, key.sessionId)
    val fileName = "${canvasThumbnailFilePrefix(key.canvasId, key.version, key.isDark)}${thumbnailShortSha16(key.contentSha256)}$THUMBNAIL_WEBP_SUFFIX"
    return File(sessionDir, fileName)
}

/**
 * 画布缩略图磁盘存储：
 * - 按会话 SHA-256 分目录存储 WebP 有损高清快照（质量 88）；
 * - 临时文件原子落盘，避免崩溃或中断留下半截损坏文件；
 * - 超配额时按最后修改时间 LRU 淘汰最旧快照。
 */
class CanvasThumbnailDiskStore(
    private val root: File,
    private val maxTotalBytes: Long = 32L * 1024 * 1024,
) {
    private val lock = Any()

    fun read(key: CanvasThumbnailKey): Bitmap? {
        val file = synchronized(lock) {
            val candidate = canvasThumbnailCacheFile(root, key)
            if (!candidate.isFile) return null
            candidate.setLastModified(System.currentTimeMillis())
            candidate
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun write(key: CanvasThumbnailKey, bitmap: Bitmap) {
        val bytes = encodeWebpBytes(bitmap) ?: return
        writeBytes(key, bytes)
    }

    fun evictSession(sessionId: String) {
        synchronized(lock) {
            val dir = canvasThumbnailSessionDir(root, sessionId)
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
    }

    /** 按 `(sessionId, canvasId, version, isDark)` 匹配最新磁盘快照并解码，避免重复读取 HTML。 */
    internal fun readLatest(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): Pair<CanvasThumbnailKey, Bitmap>? {
        val match = synchronized(lock) {
            val file = findLatestFileLocked(sessionId, canvasId, version, isDark) ?: return null
            file.setLastModified(System.currentTimeMillis())
            val prefix = canvasThumbnailFilePrefix(canvasId, version, isDark)
            val sha16 = file.name.removePrefix(prefix).removeSuffix(THUMBNAIL_WEBP_SUFFIX)
            CanvasThumbnailKey(sessionId, canvasId, version, isDark, sha16) to file
        }
        val bitmap = runCatching { BitmapFactory.decodeFile(match.second.absolutePath) }.getOrNull() ?: return null
        return match.first to bitmap
    }

    internal fun findLatestFile(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): File? = synchronized(lock) { findLatestFileLocked(sessionId, canvasId, version, isDark) }

    internal fun writeBytes(key: CanvasThumbnailKey, bytes: ByteArray): File = synchronized(lock) {
        val target = canvasThumbnailCacheFile(root, key)
        val parent = target.parentFile ?: root
        if (!parent.exists()) parent.mkdirs()
        val tempFile = File(parent, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            tempFile.writeBytes(bytes)
            moveAtomically(tempFile, target)
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
        enforceQuotaLocked(protectedFile = target)
        target
    }

    internal fun readBytes(key: CanvasThumbnailKey): ByteArray? = synchronized(lock) {
        val target = canvasThumbnailCacheFile(root, key)
        if (!target.isFile) return null
        target.setLastModified(System.currentTimeMillis())
        runCatching { target.readBytes() }.getOrNull()
    }

    internal fun totalBytes(): Long = synchronized(lock) {
        collectWebpFilesLocked().sumOf { it.length() }
    }

    private fun findLatestFileLocked(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): File? {
        val dir = canvasThumbnailSessionDir(root, sessionId)
        if (!dir.isDirectory) return null
        val prefix = canvasThumbnailFilePrefix(canvasId, version, isDark)
        val matches = dir.listFiles { file ->
            file.isFile && file.name.startsWith(prefix) && file.name.endsWith(THUMBNAIL_WEBP_SUFFIX)
        } ?: return null
        return matches.maxWithOrNull(compareBy<File> { it.lastModified() }.thenBy { it.name })
    }

    private fun moveAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: Exception) {
            try {
                Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                if (target.exists()) target.delete()
                if (!source.renameTo(target)) {
                    source.copyTo(target, overwrite = true)
                    source.delete()
                }
            }
        }
    }

    private fun enforceQuotaLocked(protectedFile: File? = null) {
        if (maxTotalBytes <= 0L) return
        val files = collectWebpFilesLocked()
        var total = files.sumOf { it.length() }
        if (total <= maxTotalBytes) return
        val ordered = files.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
        for (file in ordered) {
            if (total <= maxTotalBytes) break
            if (protectedFile != null && file.absolutePath == protectedFile.absolutePath) continue
            val size = file.length()
            if (file.delete()) {
                total -= size
                val parent = file.parentFile
                if (parent != null && parent != root && parent.list()?.isEmpty() == true) {
                    parent.delete()
                }
            }
        }
    }

    private fun collectWebpFilesLocked(): List<File> {
        if (!root.exists()) return emptyList()
        val result = ArrayList<File>()
        root.walkTopDown().forEach { file ->
            if (file.isFile && file.name.endsWith(THUMBNAIL_WEBP_SUFFIX)) {
                result.add(file)
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun encodeWebpBytes(bitmap: Bitmap): ByteArray? = runCatching {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        ByteArrayOutputStream().use { out ->
            if (bitmap.compress(format, THUMBNAIL_WEBP_QUALITY, out)) out.toByteArray() else null
        }
    }.getOrNull()
}

/**
 * 线程安全的画布缩略图内存 LRU 缓存（按像素字节计费，默认上限 20 MiB）。
 * 使用纯 Kotlin 双向访问序映射，同时维护 `(sessionId, canvasId, version, isDark)` 最新槽位索引以实现首帧零读盘命中。
 */
class CanvasThumbnailMemoryCache(
    private val maxBytes: Int = 20 * 1024 * 1024,
) {
    private data class Entry(
        val bitmap: ImageBitmap,
        val bytes: Int,
    )

    private val lock = Any()
    private val entries = LinkedHashMap<CanvasThumbnailKey, Entry>(16, 0.75f, true)
    private val latestBySlot = HashMap<ThumbnailSlotKey, CanvasThumbnailKey>()
    private var currentBytes: Int = 0

    fun get(key: CanvasThumbnailKey): ImageBitmap? = synchronized(lock) {
        entries[key]?.bitmap
    }

    fun peekLatest(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): ImageBitmap? = synchronized(lock) {
        val slot = ThumbnailSlotKey(sessionId, canvasId, version, isDark)
        val latestKey = latestBySlot[slot] ?: return null
        entries[latestKey]?.bitmap
    }

    fun put(key: CanvasThumbnailKey, bitmap: ImageBitmap) {
        val sizeBytes = estimateBitmapBytes(bitmap)
        synchronized(lock) {
            val previous = entries.remove(key)
            if (previous != null) {
                currentBytes -= previous.bytes
            }
            if (maxBytes <= 0 || sizeBytes > maxBytes) {
                val slot = key.toSlot()
                if (latestBySlot[slot] == key) latestBySlot.remove(slot)
                return
            }
            entries[key] = Entry(bitmap, sizeBytes)
            currentBytes += sizeBytes
            latestBySlot[key.toSlot()] = key
            trimToMaxLocked()
        }
    }

    fun evictSession(sessionId: String) {
        synchronized(lock) {
            val iterator = entries.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key.sessionId == sessionId) {
                    currentBytes -= entry.value.bytes
                    iterator.remove()
                }
            }
            val slotIterator = latestBySlot.entries.iterator()
            while (slotIterator.hasNext()) {
                if (slotIterator.next().key.sessionId == sessionId) {
                    slotIterator.remove()
                }
            }
            if (currentBytes < 0) currentBytes = 0
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            latestBySlot.clear()
            currentBytes = 0
        }
    }

    internal fun sizeBytes(): Int = synchronized(lock) { currentBytes }

    internal fun count(): Int = synchronized(lock) { entries.size }

    private fun trimToMaxLocked() {
        val iterator = entries.entries.iterator()
        while (currentBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            currentBytes -= eldest.value.bytes
            iterator.remove()
            val slot = eldest.key.toSlot()
            if (latestBySlot[slot] == eldest.key) {
                latestBySlot.remove(slot)
            }
        }
        if (currentBytes < 0) currentBytes = 0
    }

    private fun CanvasThumbnailKey.toSlot() = ThumbnailSlotKey(sessionId, canvasId, version, isDark)

    private fun estimateBitmapBytes(bitmap: ImageBitmap): Int {
        val pixels = bitmap.width.toLong().coerceAtLeast(1L) * bitmap.height.toLong().coerceAtLeast(1L)
        return (pixels * 4L).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
    }
}

/**
 * 画布缩略图总控：
 * - 三级读取：内存 LRU 首帧同步命中 -> 磁盘 WebP 异步解码回填 -> 单例离屏附窗 WebView 串行抓图；
 * - 抓图完成后立刻重置为 `about:blank` 终止脚本与动画帧，列表静置零空转。
 */
@Stable
class CanvasThumbnailController(context: Context) {
    private val appContext: Context = context.applicationContext
    private val diskStore = CanvasThumbnailDiskStore(File(appContext.cacheDir, "canvas_thumbnails"))
    private val memoryCache = CanvasThumbnailMemoryCache()
    private val renderMutex = Mutex()
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sessionEpochs = ConcurrentHashMap<String, AtomicLong>()
    private val visualStateRequestId = AtomicLong(1L)

    @Volatile
    private var darkPalette: RichContentPalette = DEFAULT_DARK_PALETTE

    @Volatile
    private var lightPalette: RichContentPalette = DEFAULT_LIGHT_PALETTE

    @Volatile
    private var disposed: Boolean = false

    private val _hostRequested = mutableStateOf(false)
    internal val hostRequestedState get() = _hostRequested

    @Volatile
    private var hostContainer: OffscreenThumbnailContainer? = null

    @Volatile
    private var hostViewportSize: ThumbnailViewportSize = computeThumbnailViewportSize(
        appContext.resources.displayMetrics.density,
    )

    private val hostLock = Any()
    private var hostAttachedDeferred: CompletableDeferred<OffscreenThumbnailContainer>? = null

    // 仅在主线程访问：复用的唯一离屏画布 WebView 及其沙箱客户端。
    private var offscreenWebView: CanvasNativeWebView? = null
    private var offscreenClient: CanvasWebViewClient? = null
    private var offscreenWebViewIsDark: Boolean? = null

    internal fun updatePalette(palette: RichContentPalette) {
        if (palette.isDark) {
            darkPalette = palette
        } else {
            lightPalette = palette
        }
    }

    fun peek(key: CanvasThumbnailKey): ImageBitmap? = memoryCache.get(key)

    fun peekLatest(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): ImageBitmap? = memoryCache.peekLatest(sessionId, canvasId, version, isDark)

    suspend fun loadOrRender(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
        htmlAndHashProvider: suspend () -> Pair<String, String>?,
        deferBeforeRenderMs: Long = 260L,
    ): ImageBitmap? {
        if (disposed) return null
        val epoch = currentSessionEpoch(sessionId)

        // 1) 首帧零开销内存槽位命中。
        peekLatest(sessionId, canvasId, version, isDark)?.let { return it }

        // 2) 磁盘 WebP 槽位命中：无需读取 HTML，也无需拉起 WebView。
        val diskLatest = withContext(Dispatchers.IO) {
            diskStore.readLatest(sessionId, canvasId, version, isDark)
        }
        if (diskLatest != null) {
            val imageBitmap = diskLatest.second.asImageBitmap()
            if (isSessionEpochValid(sessionId, epoch)) {
                memoryCache.put(diskLatest.first, imageBitmap)
            }
            return imageBitmap
        }

        // 3) 仅在内存与磁盘都未命中时再按需读取 HTML 与内容哈希。
        val (html, rawSha) = htmlAndHashProvider() ?: return null
        val contentSha = rawSha.ifBlank { canvasSha256Hex(html) }
        val key = CanvasThumbnailKey(sessionId, canvasId, version, isDark, contentSha)

        memoryCache.get(key)?.let { return it }

        val exactDisk = withContext(Dispatchers.IO) { diskStore.read(key) }
        if (exactDisk != null) {
            val imageBitmap = exactDisk.asImageBitmap()
            if (isSessionEpochValid(sessionId, epoch)) {
                memoryCache.put(key, imageBitmap)
            }
            return imageBitmap
        }

        // 4) 避开切页进场动效窗口，进入单一离屏 WebView 串行抓图队列。
        return renderAndCache(key, html, epoch, deferBeforeRenderMs)
    }

    fun prewarm(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
        html: String,
        contentSha256: String,
    ) {
        if (disposed) return
        val normalizedSha = contentSha256.ifBlank { canvasSha256Hex(html) }
        val key = CanvasThumbnailKey(sessionId, canvasId, version, isDark, normalizedSha)
        if (memoryCache.get(key) != null) return
        val epoch = currentSessionEpoch(sessionId)
        controllerScope.launch {
            runCatching {
                val diskBitmap = withContext(Dispatchers.IO) { diskStore.read(key) }
                if (diskBitmap != null) {
                    if (isSessionEpochValid(sessionId, epoch)) {
                        memoryCache.put(key, diskBitmap.asImageBitmap())
                    }
                    return@launch
                }
                renderAndCache(key, html, epoch, deferBeforeRenderMs = 0L)
            }
        }
    }

    fun evictSession(sessionId: String) {
        sessionEpochs.computeIfAbsent(sessionId) { AtomicLong(0L) }.incrementAndGet()
        memoryCache.evictSession(sessionId)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            controllerScope.launch(Dispatchers.IO) {
                runCatching { diskStore.evictSession(sessionId) }
            }
        } else {
            runCatching { diskStore.evictSession(sessionId) }
        }
    }

    /** Activity 销毁时释放离屏复用 WebView 并取消后台任务，避免窗口引用泄漏。 */
    fun dispose() {
        if (disposed) return
        disposed = true
        controllerScope.cancel()
        val releaseBlock = {
            destroyOffscreenWebViewOnMain()
            synchronized(hostLock) {
                hostContainer = null
                hostAttachedDeferred?.cancel()
                hostAttachedDeferred = null
            }
            _hostRequested.value = false
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releaseBlock()
        } else {
            android.os.Handler(Looper.getMainLooper()).post(releaseBlock)
        }
    }

    internal fun createHostContainer(
        context: Context,
        viewportSize: ThumbnailViewportSize,
    ): OffscreenThumbnailContainer {
        hostViewportSize = viewportSize
        val container = OffscreenThumbnailContainer(context).apply {
            layoutParams = ViewGroup.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        synchronized(hostLock) {
            hostContainer = container
            hostAttachedDeferred?.complete(container)
        }
        return container
    }

    internal fun updateHostContainerSize(
        container: OffscreenThumbnailContainer,
        viewportSize: ThumbnailViewportSize,
    ) {
        hostViewportSize = viewportSize
        val params = container.layoutParams
        if (params == null || params.width != viewportSize.viewportWidthPx || params.height != viewportSize.viewportHeightPx) {
            container.layoutParams = ViewGroup.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
        }
        offscreenWebView?.let { webView ->
            val wvParams = webView.layoutParams
            if (wvParams == null || wvParams.width != viewportSize.viewportWidthPx || wvParams.height != viewportSize.viewportHeightPx) {
                webView.layoutParams = FrameLayout.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
            }
        }
    }

    internal fun detachHostContainer(container: OffscreenThumbnailContainer) {
        destroyOffscreenWebViewOnMain()
        synchronized(hostLock) {
            if (hostContainer === container) {
                hostContainer = null
                hostAttachedDeferred = null
            }
        }
    }

    private suspend fun renderAndCache(
        key: CanvasThumbnailKey,
        html: String,
        epoch: Long,
        deferBeforeRenderMs: Long,
    ): ImageBitmap? {
        if (deferBeforeRenderMs > 0L) {
            delay(deferBeforeRenderMs)
        }
        if (disposed || !isSessionEpochValid(key.sessionId, epoch)) return null

        return renderMutex.withLock {
            if (disposed || !isSessionEpochValid(key.sessionId, epoch)) return@withLock null
            memoryCache.get(key)?.let { return@withLock it }
            val existingDisk = withContext(Dispatchers.IO) { diskStore.read(key) }
            if (existingDisk != null) {
                val imageBitmap = existingDisk.asImageBitmap()
                if (isSessionEpochValid(key.sessionId, epoch)) {
                    memoryCache.put(key, imageBitmap)
                }
                return@withLock imageBitmap
            }

            val palette = if (key.isDark) darkPalette else lightPalette
            val prepared = prepareCanvasDocument(source = html, palette = palette, bridgeEnabled = false)
            val bitmap = captureOffscreenBitmap(prepared, palette) ?: return@withLock null
            val imageBitmap = bitmap.asImageBitmap()
            if (isSessionEpochValid(key.sessionId, epoch)) {
                memoryCache.put(key, imageBitmap)
                controllerScope.launch(Dispatchers.IO) {
                    if (!disposed && isSessionEpochValid(key.sessionId, epoch)) {
                        runCatching { diskStore.write(key, bitmap) }
                    }
                }
            }
            imageBitmap
        }
    }

    private suspend fun awaitHostContainer(): OffscreenThumbnailContainer? {
        hostContainer?.let { return it }
        val deferred = synchronized(hostLock) {
            hostContainer?.let { return it }
            val existing = hostAttachedDeferred
            if (existing != null && !existing.isCancelled) {
                existing
            } else {
                CompletableDeferred<OffscreenThumbnailContainer>().also { hostAttachedDeferred = it }
            }
        }
        withContext(Dispatchers.Main.immediate) {
            if (!disposed) _hostRequested.value = true
        }
        return withTimeoutOrNull(THUMBNAIL_HOST_ATTACH_TIMEOUT_MS) {
            deferred.await()
        }
    }

    private suspend fun captureOffscreenBitmap(
        prepared: PreparedCanvasDocument,
        palette: RichContentPalette,
    ): Bitmap? {
        val container = awaitHostContainer() ?: return null
        val backgroundArgb = parseCssHexColor(
            palette.background,
            if (palette.isDark) InfinityDarkColorScheme.background.toArgb() else AndroidColor.WHITE,
        )
        val pageFinished = CompletableDeferred<Unit>()
        var expectedUrl: String? = null
        var activeWebView: CanvasNativeWebView? = null
        var activeClient: CanvasWebViewClient? = null

        try {
            val viewport = withContext(Dispatchers.Main.immediate) {
                if (disposed) return@withContext null
                val size = hostViewportSize
                val (webView, client) = obtainOrCreateOffscreenWebViewOnMain(container, palette.isDark, size)
                activeWebView = webView
                activeClient = client
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    webView.settings.isAlgorithmicDarkeningAllowed = prepared.theme.algorithmicDarkening
                }
                webView.setBackgroundColor(backgroundArgb)
                webView.scrollTo(0, 0)
                client.onPageFinishedListener = { _, finishedUrl ->
                    if (finishedUrl != null && finishedUrl == expectedUrl && !pageFinished.isCompleted) {
                        pageFinished.complete(Unit)
                    }
                }
                expectedUrl = client.loadPrepared(webView, prepared)
                size
            } ?: return null

            val webView = activeWebView ?: return null

            // 等待页面加载完成 + Chromium 视觉状态提交 + 180ms 首帧脚本稳定窗口（3000ms 总超时保护）。
            withTimeoutOrNull(THUMBNAIL_CAPTURE_TIMEOUT_MS) {
                pageFinished.await()
                val visualReady = CompletableDeferred<Unit>()
                withContext(Dispatchers.Main.immediate) {
                    if (!disposed) {
                        val requestId = visualStateRequestId.getAndIncrement()
                        webView.postVisualStateCallback(
                            requestId,
                            object : WebView.VisualStateCallback() {
                                override fun onComplete(completedId: Long) {
                                    if (!visualReady.isCompleted) visualReady.complete(Unit)
                                }
                            },
                        )
                    }
                }
                withTimeoutOrNull(THUMBNAIL_VISUAL_STATE_TIMEOUT_MS) { visualReady.await() }
                delay(THUMBNAIL_SCRIPT_SETTLE_DELAY_MS)
            }

            // 无论是否超时，只要目标文档已开始呈现，都在主线程抓取当前帧。
            return withContext(Dispatchers.Main.immediate) {
                if (disposed) return@withContext null
                val currentUrl = webView.url
                if (currentUrl == null || currentUrl == "about:blank") return@withContext null
                drawWebViewToBitmap(webView, viewport, backgroundArgb)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            return null
        } finally {
            // 抓图结束或异常退出后立即重置为空白页，彻底终止页面 JS 与 requestAnimationFrame。
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                activeClient?.resetForBlank()
                activeWebView?.let { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                    }
                }
            }
        }
    }

    private fun obtainOrCreateOffscreenWebViewOnMain(
        container: OffscreenThumbnailContainer,
        isDark: Boolean,
        viewport: ThumbnailViewportSize,
    ): Pair<CanvasNativeWebView, CanvasWebViewClient> {
        val existing = offscreenWebView
        val existingClient = offscreenClient
        if (existing != null && existingClient != null && offscreenWebViewIsDark == isDark) {
            if (existing.parent !== container) {
                (existing.parent as? ViewGroup)?.removeView(existing)
                container.addView(
                    existing,
                    FrameLayout.LayoutParams(viewport.viewportWidthPx, viewport.viewportHeightPx),
                )
            }
            ensureLaidOut(existing, viewport)
            return existing to existingClient
        }

        destroyOffscreenWebViewOnMain()
        val scriptsAllowed = CanvasWebViewSupport.scriptsAllowed()
        val webTheme = if (isDark) {
            androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
        } else {
            androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar
        }
        val client = CanvasWebViewClient(onInsertText = {}, onScreenLink = {})
        val webView = CanvasNativeWebView(ContextThemeWrapper(container.context, webTheme)).apply {
            configure(client, scriptsAllowed)
            interactive = false
            isFocusable = false
            isFocusableInTouchMode = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }
        container.removeAllViews()
        container.addView(
            webView,
            FrameLayout.LayoutParams(viewport.viewportWidthPx, viewport.viewportHeightPx),
        )
        ensureLaidOut(webView, viewport)
        offscreenWebView = webView
        offscreenClient = client
        offscreenWebViewIsDark = isDark
        return webView to client
    }

    private fun ensureLaidOut(webView: CanvasNativeWebView, viewport: ThumbnailViewportSize) {
        if (webView.width != viewport.viewportWidthPx || webView.height != viewport.viewportHeightPx) {
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(viewport.viewportWidthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(viewport.viewportHeightPx, View.MeasureSpec.EXACTLY),
            )
            webView.layout(0, 0, viewport.viewportWidthPx, viewport.viewportHeightPx)
        }
    }

    private fun drawWebViewToBitmap(
        webView: CanvasNativeWebView,
        viewport: ThumbnailViewportSize,
        backgroundArgb: Int,
    ): Bitmap? {
        ensureLaidOut(webView, viewport)
        if (webView.width <= 0 || webView.height <= 0) return null
        val bitmap = Bitmap.createBitmap(
            viewport.bitmapWidthPx,
            viewport.bitmapHeightPx,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundArgb)
        val scaleX = viewport.bitmapWidthPx.toFloat() / webView.width.toFloat()
        val scaleY = viewport.bitmapHeightPx.toFloat() / webView.height.toFloat()
        canvas.scale(scaleX, scaleY)
        webView.draw(canvas)
        return bitmap
    }

    private fun destroyOffscreenWebViewOnMain() {
        offscreenClient?.dispose()
        offscreenClient = null
        offscreenWebView?.let { webView ->
            runCatching {
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.stopLoading()
                webView.removeAllViews()
                webView.destroy()
            }
        }
        offscreenWebView = null
        offscreenWebViewIsDark = null
    }

    private fun currentSessionEpoch(sessionId: String): Long =
        sessionEpochs.computeIfAbsent(sessionId) { AtomicLong(0L) }.get()

    private fun isSessionEpochValid(sessionId: String, expectedEpoch: Long): Boolean =
        currentSessionEpoch(sessionId) == expectedEpoch

    private fun parseCssHexColor(cssHex: String, fallback: Int): Int =
        runCatching { AndroidColor.parseColor(cssHex) }.getOrDefault(fallback)
}

/** 离屏抓图托管容器：拦截一切触摸并退出无障碍树，只负责向唯一复用 WebView 提供真实窗口附着环境。 */
internal class OffscreenThumbnailContainer(context: Context) : FrameLayout(context) {
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
}

val LocalCanvasThumbnailController = staticCompositionLocalOf<CanvasThumbnailController?> { null }

/**
 * 挂载于根容器中的离屏画布缩略图宿主：
 * - 零布局占地（对父容器报告 0×0），不参与触摸与无障碍树；
 * - 通过 `translationX = -20_000f` 与 `alpha = 0.01f` 移出视口外同时保持 Chromium 硬件合成与视觉状态回调正常运作；
 * - 仅在首次真正触发离屏渲染后按需挂载唯一复用的 `CanvasNativeWebView`。
 */
@Composable
fun CanvasThumbnailOffscreenHost(
    controller: CanvasThumbnailController,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) return
    val palette = rememberRichContentPalette()
    LaunchedEffect(controller, palette) {
        controller.updatePalette(palette)
    }
    val hostRequested by controller.hostRequestedState
    if (!hostRequested) return
    val density = LocalDensity.current
    val viewportSize = remember(density.density) { computeThumbnailViewportSize(density.density) }
    val widthDp = with(density) { viewportSize.viewportWidthPx.toDp() }
    val heightDp = with(density) { viewportSize.viewportHeightPx.toDp() }
    Layout(
        content = {
            AndroidView(
                factory = { ctx -> controller.createHostContainer(ctx, viewportSize) },
                update = { container -> controller.updateHostContainerSize(container, viewportSize) },
                onRelease = { container -> controller.detachHostContainer(container) },
                modifier = Modifier.requiredSize(width = widthDp, height = heightDp),
            )
        },
        modifier = modifier
            .graphicsLayer {
                translationX = -20_000f
                alpha = 0.01f
            }
            .clearAndSetSemantics {},
    ) { measurables, _ ->
        val childConstraints = Constraints.fixed(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
        val placeables = measurables.map { it.measure(childConstraints) }
        layout(0, 0) {
            placeables.forEach { it.place(0, 0) }
        }
    }
}
