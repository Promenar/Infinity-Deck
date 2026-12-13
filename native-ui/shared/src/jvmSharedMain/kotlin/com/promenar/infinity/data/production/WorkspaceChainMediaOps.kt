package com.promenar.infinity.data.production

import com.promenar.infinity.data.media.WorkspaceMediaMetadataReader
import com.promenar.infinity.data.storage.copyExternalStream
import com.promenar.infinity.data.storage.externalStreamHash
import com.promenar.infinity.domain.media.*
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal interface WorkspaceChainVideoOps {
    fun spec(available: MediaResolution.Available): MediaSpec
    suspend fun tailFrame(sessionId: String, video: String, target: String)
    suspend fun concatenate(sessionId: String, paths: List<String>, target: String): ChainConcatenation
}

/** 制作媒体始终通过工作区重新解析；编码器只接收已经绑定的媒体。 */
class WorkspaceChainMediaOps internal constructor(
    private val cacheDir: File,
    private val resolver: WorkspaceMediaResolver,
    private val store: WorkspaceMediaStore,
    private val metadata: WorkspaceMediaMetadataReader,
    private val publish: (suspend (String, String, File) -> Unit)? = null,
    videoFactory: ((WorkspaceChainMediaOps) -> WorkspaceChainVideoOps)? = null,
) : ChainMediaOps {
    private val video = videoFactory?.invoke(this)

    internal suspend fun resolve(session: String, path: String): MediaResolution.Available {
        ProductionManifestCodec.validatePath(path)
        return resolver.resolve(session, resolver.productionPath(session, path)) as? MediaResolution.Available
            ?: throw IllegalArgumentException("制作媒体不可读：$path")
    }

    override suspend fun spec(sessionId: String, path: String): MediaSpec = withContext(Dispatchers.IO) {
        val available = resolve(sessionId, path)
        if (available.ref.kind != MediaKind.IMAGE && video != null) {
            require(available.ref.kind in setOf(MediaKind.AUDIO, MediaKind.VIDEO)) { "需要视频或音频媒体。" }
            return@withContext video.spec(available)
        }
        val measured = resolver.open(available).use { input ->
            metadata.read(available.ref.kind, available.source) { input }
        }
        when (available.ref.kind) {
            MediaKind.IMAGE -> MediaSpec(
                width = requireNotNull(measured.width) { "无法读取图片宽度。" },
                height = requireNotNull(measured.height) { "无法读取图片高度。" },
            )
            MediaKind.AUDIO, MediaKind.VIDEO -> MediaSpec(
                width = measured.width ?: available.ref.width,
                height = measured.height ?: available.ref.height,
                durationSeconds = requireNotNull(measured.durationMs ?: available.ref.durationMs) { "无法读取媒体时长。" } / 1000.0,
            )
            MediaKind.FILE -> throw IllegalArgumentException("需要图片、音频或视频媒体。")
        }
    }

    override suspend fun copy(sessionId: String, source: String, target: String): Unit = withContext(Dispatchers.IO) {
        val input = resolve(sessionId, source)
        require(input.ref.kind == MediaKind.VIDEO) { "衔接起点必须是视频。" }
        val directory = Files.createTempDirectory(cacheDir.toPath(), "chain-copy-").toFile()
        try {
            val file = File(directory, "segment.mp4")
            resolver.open(input).use { stream -> file.outputStream().use { copyExternalStream(stream, it) } }
            saveFile(sessionId, target, file, "video/mp4")
        } finally { withContext(NonCancellable + Dispatchers.IO) { directory.deleteRecursively() } }
    }

    internal suspend fun saveFile(session: String, path: String, file: File, mime: String) {
        if (publish != null) return publish.invoke(session, path, file)
        val target = resolver.productionPath(session, path)
        val existing = resolver.resolve(session, target)
        if (existing is MediaResolution.Available) {
            val expected = file.inputStream().use { externalStreamHash(it) }
            require(resolver.open(existing).use { externalStreamHash(it) } == expected) { "链媒体目标已被其它内容占用。" }
            return
        }
        store.save(session, MediaPayload.Stream { file.inputStream() }, MediaOrigin.GENERATED, mime, file.name, target)
    }

    override suspend fun tailFrame(sessionId: String, video: String, target: String) =
        requireNotNull(this.video) { "当前平台未配置视频尾帧提取。" }.tailFrame(sessionId, video, target)

    override suspend fun concatenate(sessionId: String, paths: List<String>, target: String) =
        requireNotNull(video) { "当前平台未配置视频拼接。" }.concatenate(sessionId, paths, target)
}
