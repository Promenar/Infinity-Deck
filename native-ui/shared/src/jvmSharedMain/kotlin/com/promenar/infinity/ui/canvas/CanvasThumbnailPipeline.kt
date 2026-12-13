package com.promenar.infinity.ui.canvas

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.rememberRichContentPalette
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import com.promenar.infinity.ui.theme.InfinityLightColorScheme
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

internal const val THUMBNAIL_LOGICAL_WIDTH_DP = 400f
internal const val THUMBNAIL_LOGICAL_HEIGHT_DP = 280f
private const val MAX_THUMBNAIL_BITMAP_WIDTH_PX = 960
private const val MIN_THUMBNAIL_BITMAP_WIDTH_PX = 400
internal const val THUMBNAIL_WEBP_QUALITY = 88
internal const val THUMBNAIL_CAPTURE_TIMEOUT_MS = 3_000L
internal const val THUMBNAIL_VISUAL_STATE_TIMEOUT_MS = 800L
internal const val THUMBNAIL_HOST_ATTACH_TIMEOUT_MS = 1_500L
internal const val THUMBNAIL_SCRIPT_SETTLE_DELAY_MS = 180L
private const val THUMBNAIL_WEBP_SUFFIX = ".webp"

private fun ComposeColor.toCssHex(): String =
    String.format(Locale.US, "#%06X", toArgb() and 0xFFFFFF)

private fun paletteFromScheme(
    scheme: ColorScheme,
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

internal fun parseCssHexArgb(cssHex: String, fallback: Int): Int {
    val cleaned = cssHex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> (0xFF000000L or parsed).toInt()
        8 -> parsed.toInt()
        else -> fallback
    }
}

internal expect fun decodeCanvasThumbnailFile(file: File): ImageBitmap?

internal expect fun encodeCanvasThumbnailWebp(bitmap: ImageBitmap, quality: Int): ByteArray?

internal expect fun isPlatformMainThread(): Boolean

/** 跨端离屏画布缩略图渲染器抽象：Android 使用附窗离屏 WebView，桌面端使用 macOS 离屏 WKWebView。 */
internal interface PlatformCanvasThumbnailRenderer {
    suspend fun capture(prepared: PreparedCanvasDocument, palette: RichContentPalette): ImageBitmap?
    fun dispose()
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

    fun readImage(key: CanvasThumbnailKey): ImageBitmap? {
        val file = synchronized(lock) {
            val candidate = canvasThumbnailCacheFile(root, key)
            if (!candidate.isFile) return null
            candidate.setLastModified(System.currentTimeMillis())
            candidate
        }
        return decodeCanvasThumbnailFile(file)
    }

    fun writeImage(key: CanvasThumbnailKey, bitmap: ImageBitmap) {
        val bytes = encodeCanvasThumbnailWebp(bitmap, THUMBNAIL_WEBP_QUALITY) ?: return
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
    internal fun readLatestImage(
        sessionId: String,
        canvasId: String,
        version: Int,
        isDark: Boolean,
    ): Pair<CanvasThumbnailKey, ImageBitmap>? {
        val match = synchronized(lock) {
            val file = findLatestFileLocked(sessionId, canvasId, version, isDark) ?: return null
            file.setLastModified(System.currentTimeMillis())
            val prefix = canvasThumbnailFilePrefix(canvasId, version, isDark)
            val sha16 = file.name.removePrefix(prefix).removeSuffix(THUMBNAIL_WEBP_SUFFIX)
            CanvasThumbnailKey(sessionId, canvasId, version, isDark, sha16) to file
        }
        val bitmap = decodeCanvasThumbnailFile(match.second) ?: return null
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
 * - 三级读取：内存 LRU 首帧同步命中 -> 磁盘 WebP 异步解码回填 -> 平台离屏 WebView 串行抓图；
 * - 抓图完成后立刻释放或重置离屏实例，列表静置零空转。
 */
@Stable
class CanvasThumbnailController internal constructor(
    cacheRoot: File,
    internal val platformRenderer: PlatformCanvasThumbnailRenderer,
) {
    private val diskStore = CanvasThumbnailDiskStore(cacheRoot)
    private val memoryCache = CanvasThumbnailMemoryCache()
    private val renderMutex = Mutex()
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sessionEpochs = ConcurrentHashMap<String, AtomicLong>()

    @Volatile
    private var darkPalette: RichContentPalette = DEFAULT_DARK_PALETTE

    @Volatile
    private var lightPalette: RichContentPalette = DEFAULT_LIGHT_PALETTE

    @Volatile
    private var disposed: Boolean = false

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
            diskStore.readLatestImage(sessionId, canvasId, version, isDark)
        }
        if (diskLatest != null) {
            val imageBitmap = diskLatest.second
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

        val exactDisk = withContext(Dispatchers.IO) { diskStore.readImage(key) }
        if (exactDisk != null) {
            if (isSessionEpochValid(sessionId, epoch)) {
                memoryCache.put(key, exactDisk)
            }
            return exactDisk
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
                val diskBitmap = withContext(Dispatchers.IO) { diskStore.readImage(key) }
                if (diskBitmap != null) {
                    if (isSessionEpochValid(sessionId, epoch)) {
                        memoryCache.put(key, diskBitmap)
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
        if (isPlatformMainThread()) {
            controllerScope.launch(Dispatchers.IO) {
                runCatching { diskStore.evictSession(sessionId) }
            }
        } else {
            runCatching { diskStore.evictSession(sessionId) }
        }
    }

    /** 宿主销毁时释放离屏复用 WebView 并取消后台任务，避免窗口引用泄漏。 */
    fun dispose() {
        if (disposed) return
        disposed = true
        controllerScope.cancel()
        platformRenderer.dispose()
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
            val existingDisk = withContext(Dispatchers.IO) { diskStore.readImage(key) }
            if (existingDisk != null) {
                if (isSessionEpochValid(key.sessionId, epoch)) {
                    memoryCache.put(key, existingDisk)
                }
                return@withLock existingDisk
            }

            val palette = if (key.isDark) darkPalette else lightPalette
            val prepared = prepareCanvasDocument(source = html, palette = palette, bridgeEnabled = false)
            val imageBitmap = platformRenderer.capture(prepared, palette) ?: return@withLock null
            if (isSessionEpochValid(key.sessionId, epoch)) {
                memoryCache.put(key, imageBitmap)
                controllerScope.launch(Dispatchers.IO) {
                    if (!disposed && isSessionEpochValid(key.sessionId, epoch)) {
                        runCatching { diskStore.writeImage(key, imageBitmap) }
                    }
                }
            }
            imageBitmap
        }
    }

    private fun currentSessionEpoch(sessionId: String): Long =
        sessionEpochs.computeIfAbsent(sessionId) { AtomicLong(0L) }.get()

    private fun isSessionEpochValid(sessionId: String, expectedEpoch: Long): Boolean =
        currentSessionEpoch(sessionId) == expectedEpoch
}

val LocalCanvasThumbnailController = staticCompositionLocalOf<CanvasThumbnailController?> { null }

/** 挂载于根容器中的离屏画布缩略图宿主：同步当前主题色板并按平台承载离屏抓图容器。 */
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
    PlatformCanvasThumbnailOffscreenHost(controller = controller, modifier = modifier)
}

@Composable
internal expect fun PlatformCanvasThumbnailOffscreenHost(
    controller: CanvasThumbnailController,
    modifier: Modifier,
)
