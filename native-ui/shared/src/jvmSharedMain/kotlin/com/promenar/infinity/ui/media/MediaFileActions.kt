package com.promenar.infinity.ui.media

import androidx.compose.runtime.Composable
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException

/** 保存到系统媒体库时的集合。 */
enum class MediaSaveCollection { PICTURES, MOVIES, DOWNLOADS }

/** 保存目标：集合、相对目录与写入的 MIME。 */
data class MediaSaveTarget(
    val collection: MediaSaveCollection,
    val relativePath: String,
    val mimeType: String,
)

internal const val GENERIC_MEDIA_MIME = "application/octet-stream"

/** 目录与 Environment.DIRECTORY_PICTURES/MOVIES/DOWNLOADS 一致，写成常量以便 JVM 测试。图片、视频写入 `Pictures/Infinity Deck`、`Movies/Infinity Deck`；音频与其它文件（含类别与 MIME 不符者）写入 `Download/Infinity Deck`。 */
fun mediaSaveTarget(kind: MediaKind, mimeType: String): MediaSaveTarget {
    val mime = mimeType.trim().lowercase().takeIf { it.contains('/') && !it.contains('*') } ?: GENERIC_MEDIA_MIME
    return when {
        kind == MediaKind.IMAGE && mime.startsWith("image/") ->
            MediaSaveTarget(MediaSaveCollection.PICTURES, "Pictures/Infinity Deck", mime)
        kind == MediaKind.VIDEO && mime.startsWith("video/") ->
            MediaSaveTarget(MediaSaveCollection.MOVIES, "Movies/Infinity Deck", mime)
        else -> MediaSaveTarget(MediaSaveCollection.DOWNLOADS, "Download/Infinity Deck", mime)
    }
}

/** 分享与“用其它应用打开”的来源路线。 */
sealed interface MediaShareRoute {
    /** 应用可直接对外共享的真实文件。 */
    data class Direct(val file: File) : MediaShareRoute

    /** 共享存储真实路径、SAF 等：先复制到缓存分享子目录。 */
    data object CopyToCache : MediaShareRoute
}

/** [providerRoots] 为应用可直接共享的目录列表（如 Android `file_paths.xml` 登记目录）。 */
fun mediaShareRoute(source: MediaSource, providerRoots: List<File>): MediaShareRoute {
    val file = (source as? MediaSource.LocalFile)?.file ?: return MediaShareRoute.CopyToCache
    val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return MediaShareRoute.CopyToCache
    val covered = providerRoots.any { root ->
        val canonicalRoot = runCatching { root.canonicalFile }.getOrNull() ?: return@any false
        canonical.path.startsWith(canonicalRoot.path + File.separator)
    }
    return if (covered) MediaShareRoute.Direct(canonical) else MediaShareRoute.CopyToCache
}

/** 分享缓存里早于 [maxAgeMs] 的条目；分享目录按“随机子目录/原文件名”组织。 */
fun staleShareEntries(entries: List<File>, nowMs: Long, maxAgeMs: Long): List<File> =
    entries.filter { nowMs - it.lastModified() >= maxAgeMs }

enum class MediaActionFailure { UNAVAILABLE, READ_FAILED, WRITE_FAILED, NO_APP }

sealed interface MediaActionResult {
    data class Saved(val location: String) : MediaActionResult
    data object Launched : MediaActionResult
    data class Copied(val text: String) : MediaActionResult
    data object Cancelled : MediaActionResult
    data class Failed(val failure: MediaActionFailure, val detail: String? = null) : MediaActionResult
}

/** 平台侧媒体文件动作实现（Android 走 MediaStore/FileProvider/Intent，Desktop 走另存为/访达/剪贴板/默认应用）。 */
interface MediaFileActionsPlatform {
    suspend fun save(available: MediaResolution.Available): MediaActionResult
    suspend fun share(available: MediaResolution.Available): MediaActionResult
    suspend fun openWith(available: MediaResolution.Available): MediaActionResult
    suspend fun revealInFileManager(available: MediaResolution.Available): MediaActionResult
    suspend fun copyPath(available: MediaResolution.Available): MediaActionResult
}

/** 跨端读取媒体字节流：真实文件直读，内容 URI 每次先重新解析再 open，确保对象身份与会话绑定一致。 */
internal suspend fun openWorkspaceMediaSource(
    resolver: WorkspaceMediaResolver,
    sessionId: String,
    available: MediaResolution.Available,
): InputStream = try {
    when (val source = available.source) {
        is MediaSource.LocalFile -> source.file.inputStream()
        is MediaSource.ContentUri -> {
            val fresh = resolver.resolve(sessionId, available.ref.path) as? MediaResolution.Available
                ?: throw IOException("文件已不可用")
            if (fresh.source is MediaSource.LocalFile) fresh.source.file.inputStream() else resolver.open(fresh)
        }
    }
} catch (error: Throwable) {
    if (error is CancellationException) throw error
    throw MediaSourceReadException(error)
}

internal class MediaSourceReadException(cause: Throwable) : IOException(cause.message, cause)

/** 保存、分享、用其它应用打开、在文件管理器显示与复制路径；字节复制在 IO 线程流式进行。 */
class MediaFileActions(
    private val platform: MediaFileActionsPlatform,
) {
    suspend fun save(available: MediaResolution.Available): MediaActionResult =
        platform.save(available)

    suspend fun share(available: MediaResolution.Available): MediaActionResult =
        platform.share(available)

    suspend fun openWith(available: MediaResolution.Available): MediaActionResult =
        platform.openWith(available)

    suspend fun revealInFileManager(available: MediaResolution.Available): MediaActionResult =
        platform.revealInFileManager(available)

    suspend fun copyPath(available: MediaResolution.Available): MediaActionResult =
        platform.copyPath(available)

    companion object {
        internal const val COPY_BUFFER = 64 * 1024
        internal const val SHARE_DIR = "workspace-media-share"
        internal const val SHARE_MAX_AGE_MS = 60 * 60 * 1000L

        fun shareDirectory(cacheDir: File): File = File(cacheDir, SHARE_DIR)

        /** 删除分享缓存中超过保留期的副本；分享时与进程内首次进入会话时调用。 */
        fun cleanupShareCache(cacheDir: File, maxAgeMs: Long = SHARE_MAX_AGE_MS) {
            val entries = shareDirectory(cacheDir).listFiles()?.toList().orEmpty()
            staleShareEntries(entries, System.currentTimeMillis(), maxAgeMs).forEach { it.deleteRecursively() }
        }

        internal fun safeFileName(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").take(120).ifBlank { "media" }
    }
}

@Composable
internal expect fun rememberPlatformMediaFileActions(environment: WorkspaceMediaEnvironment): MediaFileActions
