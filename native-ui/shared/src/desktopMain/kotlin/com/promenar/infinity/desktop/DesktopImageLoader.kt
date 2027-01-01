package com.promenar.infinity.desktop

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.svg.SvgDecoder
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaUnavailableReason
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.ui.media.WorkspaceMediaFetcher
import com.promenar.infinity.ui.media.WorkspaceMediaKeyer
import com.promenar.infinity.ui.media.WorkspaceMediaUriMapper
import java.io.InputStream

/**
 * macOS 桌面端全局 Coil 3 [SingletonImageLoader] 注册与动态工作区媒体解析器绑定中心。
 *
 * 与 Android 端 `InfinityApplication.newImageLoader` 保持能力对齐：
 * - 显式配置有界内存缓存（96 MiB）与有界磁盘缓存（128 MiB）；
 * - 注册 [WorkspaceMediaUriMapper]、[WorkspaceMediaKeyer]、[WorkspaceMediaFetcher.Factory]
 *   与 [SvgDecoder.Factory]；
 * - 完整保留 Coil 3 内置的 ServiceLoader 网络组件（OkHttp）与本地文件/Skia 图像解码管线；
 * - 通过按宿主身份维护的解析器栈支持多实例切换（主应用、无头原型渲染与单元测试），关闭旧图后自动解绑。
 */
object DesktopImageLoader {
    private const val MEMORY_CACHE_MAX_BYTES = 96L * 1024L * 1024L
    private const val DISK_CACHE_MAX_BYTES = 128L * 1024L * 1024L

    private val lock = Any()
    private val resolverStack = mutableListOf<Triple<Any, WorkspaceMediaResolver, java.io.File?>>()
    // 按规范目录路径复用磁盘缓存句柄，隔离 --base-dir / --ephemeral / 单测目录且避免同目录 journal 竞争。
    private val diskCachesByPath = java.util.concurrent.ConcurrentHashMap<String, DiskCache>()

    private fun resolveDiskCache(cachesDir: java.io.File?): DiskCache {
        val baseDir = cachesDir ?: DesktopAppPaths.default().cachesDir
        val dir = baseDir.resolve("coil_image_cache").apply { mkdirs() }
        val key = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
        return diskCachesByPath.computeIfAbsent(key) {
            DiskCache.Builder()
                .directory(dir)
                .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                .build()
        }
    }

    private val unavailableResolver = object : WorkspaceMediaResolver {
        override suspend fun resolve(sessionId: String, path: String): MediaResolution =
            MediaResolution.Unavailable(path, MediaUnavailableReason.UNREADABLE)

        override suspend fun open(resolution: MediaResolution.Available): InputStream =
            throw IllegalStateException("桌面工作区媒体解析器尚未绑定")
    }

    /** 在桌面应用最早启动阶段调用：于任意 Coil API 首次读取前注册全局 [SingletonImageLoader]。 */
    fun install() {
        registerSingletonFactory()
    }

    /** 绑定当前活跃 [DesktopAppGraph] 的工作区媒体解析器与隔离缓存目录，并确保全局单例已注册。 */
    internal fun bindWorkspaceMediaResolver(
        owner: Any,
        resolver: WorkspaceMediaResolver,
        cachesDir: java.io.File? = null,
    ) {
        synchronized(lock) {
            resolverStack.removeAll { it.first === owner }
            resolverStack.add(Triple(owner, resolver, cachesDir))
        }
        registerSingletonFactory()
    }

    /** 在 [DesktopAppGraph.close] 时按宿主身份解绑，避免已关闭实例残留引用。 */
    internal fun unbindWorkspaceMediaResolver(owner: Any) {
        synchronized(lock) {
            resolverStack.removeAll { it.first === owner }
        }
    }

    internal fun currentWorkspaceMediaResolver(): WorkspaceMediaResolver =
        synchronized(lock) { resolverStack.lastOrNull()?.second } ?: unavailableResolver

    private fun currentCachesDir(): java.io.File? =
        synchronized(lock) { resolverStack.lastOrNull()?.third }

    /** 构建带工作区媒体、SVG 与有界缓存的桌面端 [ImageLoader]，供单例工厂与单测共用。 */
    internal fun createImageLoader(
        context: PlatformContext,
        resolverProvider: () -> WorkspaceMediaResolver = ::currentWorkspaceMediaResolver,
        cachesDir: java.io.File? = currentCachesDir(),
    ): ImageLoader = ImageLoader.Builder(context)
        .memoryCache {
            MemoryCache.Builder()
                .maxSizeBytes(MEMORY_CACHE_MAX_BYTES)
                .build()
        }
        .diskCache { resolveDiskCache(cachesDir) }
        .components {
            // 工作区媒体：字符串地址映射、带内容身份的缓存键与经解析器读取的取数器。
            add(WorkspaceMediaUriMapper())
            add(WorkspaceMediaKeyer())
            add(WorkspaceMediaFetcher.Factory(resolverProvider))
            add(SvgDecoder.Factory())
        }
        .build()

    private fun registerSingletonFactory() {
        val factory = SingletonImageLoader.Factory { context ->
            createImageLoader(context)
        }
        try {
            SingletonImageLoader.setSafe(factory)
        } catch (_: IllegalStateException) {
            // 兼容单测 JVM 中早先无图用例已触发默认 SingletonImageLoader 的场景，升级为完整桌面实例。
            SingletonImageLoader.setUnsafe(factory)
        }
    }
}
