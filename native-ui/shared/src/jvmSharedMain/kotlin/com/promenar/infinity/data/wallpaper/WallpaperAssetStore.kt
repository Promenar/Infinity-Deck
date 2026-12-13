package com.promenar.infinity.data.wallpaper

import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.LegacyImageUri
import com.promenar.infinity.platform.PlatformPaths
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WallpaperImportResult(
    val fileName: String,
    val extractedAccentArgb: Int,
)

data class ImportedWallpaperEntry(
    val fileName: String,
    val file: File,
    val lastModifiedMillis: Long,
)

data class WallpaperPixels(val width: Int, val height: Int, val argb: IntArray) {
    init {
        require(width > 0 && height > 0 && width.toLong() * height == argb.size.toLong())
    }
}

enum class WallpaperEncoding(val extension: String) { WEBP("webp"), JPEG("jpg") }

interface WallpaperImageCodec {
    fun decode(file: File, maxDimension: Int): WallpaperPixels?
    fun encode(image: WallpaperPixels, format: WallpaperEncoding, quality: Int, output: OutputStream): Boolean
}

expect class LegacyWallpaperBitmap

internal class LegacyWallpaperAccess(
    val paths: PlatformPaths,
    val codec: WallpaperImageCodec,
    val decodeUri: (LegacyImageUri, Int) -> WallpaperPixels,
    val decodeBitmap: (LegacyWallpaperBitmap, Int) -> WallpaperPixels,
)

internal expect fun legacyWallpaperAccess(context: LegacyContext): LegacyWallpaperAccess
internal expect fun wallpaperUriScheme(uri: LegacyImageUri): String?

/** 统一维护私有壁纸库、颜色和模糊缓存，图片编解码由平台提供。 */
class WallpaperAssetStore private constructor(
    private val paths: PlatformPaths,
    private val codec: WallpaperImageCodec,
    private val legacy: LegacyWallpaperAccess?,
) {
    constructor(paths: PlatformPaths, codec: WallpaperImageCodec) : this(paths, codec, null)

    constructor(context: LegacyContext) : this(legacyWallpaperAccess(context))

    private constructor(access: LegacyWallpaperAccess) : this(access.paths, access.codec, access)

    private val wallpaperDir: File
        get() = paths.wallpapersDir.apply { mkdirs() }

    private val blurCacheDir: File
        get() = paths.cacheDir.resolve("wallpaper-blur").apply { mkdirs() }

    suspend fun importFromUri(uri: LegacyImageUri): Result<WallpaperImportResult> = importImage(
        scheme = wallpaperUriScheme(uri),
        decode = { checkNotNull(legacy).decodeUri(uri, MAX_STORED_DIMENSION) },
    )

    suspend fun importFromBitmap(source: LegacyWallpaperBitmap): Result<WallpaperImportResult> = importImage(
        decode = { checkNotNull(legacy).decodeBitmap(source, MAX_STORED_DIMENSION) },
    )

    suspend fun importFromFile(file: File): Result<WallpaperImportResult> = importImage {
        codec.decode(file, MAX_STORED_DIMENSION) ?: throw IOException("无法解码壁纸")
    }

    private suspend fun importImage(
        scheme: String? = null,
        decode: () -> WallpaperPixels,
    ): Result<WallpaperImportResult> = withContext(Dispatchers.IO) {
        runCatching { persist(decode()) }.onFailure { error ->
            if (error is CancellationException) throw error
            if (scheme != null) InfinityLogger.diagnostic(
                "wallpaper.import_failed",
                mapOf("scheme" to scheme, "errorType" to error::class.java.simpleName),
            )
            InfinityLogger.logError(TAG, error)
        }
    }

    /** 列出本机私有壁纸库中保存的已导入自定义壁纸（按最新修改时间降序）。 */
    suspend fun listImportedWallpapers(): List<ImportedWallpaperEntry> = withContext(Dispatchers.IO) {
        val dir = wallpaperDir.canonicalFile
        dir.listFiles()
            ?.asSequence()
            ?.filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    !file.name.endsWith(".tmp") &&
                    ChatWallpaperConfig.isSafeImageFileName(file.name)
            }
            ?.map { file ->
                ImportedWallpaperEntry(
                    fileName = file.name,
                    file = file,
                    lastModifiedMillis = file.lastModified(),
                )
            }
            ?.sortedByDescending { it.lastModifiedMillis }
            ?.toList()
            .orEmpty()
    }

    /** 从已有本地壁纸文件重新采样主视觉强调色（切换历史已导入图片时使用）。 */
    suspend fun extractAccentForFile(fileName: String): Int? = withContext(Dispatchers.IO) {
        val file = resolveOriginalFile(fileName) ?: return@withContext null
        runCatching {
            val image = codec.decode(file, COLOR_SAMPLE_MAX_DIMENSION) ?: return@runCatching null
            WallpaperColorExtractor.extractAccentArgb(image.argb)
        }.getOrNull()
    }

    /** 安全删除单张已导入壁纸及其全部关联模糊缓存。 */
    suspend fun deleteImportedWallpaper(fileName: String): Boolean = withContext(Dispatchers.IO) {
        if (!ChatWallpaperConfig.isSafeImageFileName(fileName)) return@withContext false
        val target = resolveOriginalFile(fileName)
        val deleted = target?.let { runCatching { it.delete() }.getOrDefault(false) } ?: false
        deleteBlurCachesFor(fileName)
        deleted
    }

    /** 保留最近 [maxCount] 张已导入壁纸（始终保留当前使用的 [keepFileName]），清理超出上限的旧图及对应缓存。 */
    suspend fun enforceLibraryLimit(
        keepFileName: String? = null,
        maxCount: Int = MAX_LIBRARY_IMAGES,
    ) = withContext(Dispatchers.IO) {
        val safeKeep = keepFileName?.takeIf(ChatWallpaperConfig::isSafeImageFileName)
        val entries = listImportedWallpapers()
        if (entries.size <= maxCount) {
            pruneOrphanBlurCaches(entries.map { it.fileName }.toSet())
            return@withContext
        }
        val kept = LinkedHashSet<String>(maxCount)
        if (safeKeep != null && entries.any { it.fileName == safeKeep }) {
            kept.add(safeKeep)
        }
        for (entry in entries) {
            if (kept.size >= maxCount) break
            kept.add(entry.fileName)
        }
        entries.filter { it.fileName !in kept }.forEach { stale ->
            runCatching { stale.file.delete() }
            deleteBlurCachesFor(stale.fileName)
        }
        pruneOrphanBlurCaches(kept)
    }

    fun resolveOriginalFile(fileName: String): File? {
        if (!ChatWallpaperConfig.isSafeImageFileName(fileName)) return null
        val dir = wallpaperDir.canonicalFile
        val target = File(dir, fileName).canonicalFile
        if (target.parentFile != dir || !target.isFile) return null
        return target
    }

    /**
     * 解析指定模糊半径的展示文件：
     * - `blurDp <= 0` 直接返回原图；
     * - `blurDp > 0` 命中缓存立刻返回，未命中则在 IO 线程降采样预烘焙后原子落盘。
     */
    suspend fun resolveDisplayFile(fileName: String, blurDp: Int): File? = withContext(Dispatchers.IO) {
        val original = resolveOriginalFile(fileName) ?: return@withContext null
        val clamped = blurDp.coerceIn(ChatWallpaperConfig.MIN_BLUR_DP, ChatWallpaperConfig.MAX_BLUR_DP)
        if (clamped <= 0) return@withContext original

        val cacheFile = blurCacheFileFor(fileName, clamped)
        if (cacheFile.isFile && cacheFile.length() > 0L) return@withContext cacheFile

        bakeBlurredCopy(original, cacheFile, clamped)
        cacheFile.takeIf { it.isFile && it.length() > 0L } ?: original
    }

    /** 清理不再引用的历史自定义壁纸与旧模糊缓存（仅在显式全量重置时调用）。 */
    suspend fun pruneUnused(keepFileName: String?) = withContext(Dispatchers.IO) {
        val safeKeep = keepFileName?.takeIf(ChatWallpaperConfig::isSafeImageFileName)
        wallpaperDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != safeKeep) {
                runCatching { file.delete() }
            }
        }
        pruneOrphanBlurCaches(safeKeep?.let { setOf(it) }.orEmpty())
    }

    private fun deleteBlurCachesFor(fileName: String) {
        val prefix = "${fileName.substringBeforeLast('.')}-b"
        blurCacheDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith(prefix)) {
                runCatching { file.delete() }
            }
        }
    }

    private fun pruneOrphanBlurCaches(validFileNames: Set<String>) {
        val validPrefixes = validFileNames.map { "${it.substringBeforeLast('.')}-b" }
        blurCacheDir.listFiles()?.forEach { file ->
            if (file.isFile && validPrefixes.none { file.name.startsWith(it) }) {
                runCatching { file.delete() }
            }
        }
    }

    private fun blurCacheFileFor(fileName: String, blurDp: Int): File {
        val stem = fileName.substringBeforeLast('.')
        return File(blurCacheDir, "${stem}-b${blurDp}.webp")
    }

    private fun persist(image: WallpaperPixels): WallpaperImportResult {
        val id = UUID.randomUUID()
        for (format in WallpaperEncoding.entries) {
            val name = "wp-$id.${format.extension}"
            val file = wallpaperDir.resolve(name)
            val quality = if (format == WallpaperEncoding.WEBP) 88 else 90
            if (writeAtomically(image, file, format, quality)) {
                val colorImage = runCatching { codec.decode(file, COLOR_SAMPLE_MAX_DIMENSION) }.getOrNull() ?: image
                return WallpaperImportResult(name, WallpaperColorExtractor.extractAccentArgb(colorImage.argb))
            }
        }
        throw IOException("无法编码壁纸")
    }

    private fun bakeBlurredCopy(original: File, destination: File, blurDp: Int) {
        val image = codec.decode(original, BLUR_WORKING_MAX_DIMENSION) ?: return
        // 将显示半径折算到约 640 像素的工作图。
        val radius = (blurDp * 1.6f).roundToInt().coerceIn(2, 48)
        WallpaperStackBlur.blurInPlace(image.argb, image.width, image.height, radius)
        if (!writeAtomically(image, destination, WallpaperEncoding.WEBP, 84)) {
            writeAtomically(image, destination, WallpaperEncoding.JPEG, 84)
        }
    }

    private fun writeAtomically(
        image: WallpaperPixels, destination: File, format: WallpaperEncoding, quality: Int,
    ): Boolean {
        var temporary: File? = null
        return try {
            val parent = requireNotNull(destination.parentFile).apply { mkdirs() }
            val staged = File.createTempFile("wallpaper-", ".tmp", parent)
            temporary = staged
            val encoded = runCatching {
                staged.outputStream().use { codec.encode(image, format, quality, it) }
            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)
            if (!encoded || staged.length() == 0L) return false
            Files.move(staged.toPath(), destination.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            true
        } catch (_: IOException) {
            false
        } finally {
            temporary?.delete()
        }
    }

    companion object {
        private const val TAG = "WallpaperAssetStore"
        private const val MAX_STORED_DIMENSION = 2048
        private const val BLUR_WORKING_MAX_DIMENSION = 640
        private const val COLOR_SAMPLE_MAX_DIMENSION = 160
        const val MAX_LIBRARY_IMAGES = 12

        internal fun computeSampleSize(width: Int, height: Int, targetMaxDimension: Int): Int {
            var sample = 1
            val longest = max(width, height)
            while (longest / (sample * 2) >= targetMaxDimension) {
                sample *= 2
            }
            return sample
        }
    }
}
