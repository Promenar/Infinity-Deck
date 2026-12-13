package com.promenar.infinity.data.story.agent

import android.content.Context
import android.net.Uri
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class TheaterWorkspaceMedia(
    context: Context,
    private val resolver: WorkspaceMediaResolver,
    private val stagingDirectory: File,
    private val inspectVideo: (File) -> StoryVideoMetadata = { readVideoMetadata(context, Uri.fromFile(it)) },
) {
    data class Probe(
        val container: String,
        val width: Int,
        val height: Int,
        val durationMs: Long?,
        val hasAlpha: Boolean,
        val video: Boolean,
        val animated: Boolean,
        val sizeBytes: Int,
    )

    suspend fun <T> stage(sessionId: String, rawPath: String, use: suspend (File, ByteArray, Probe) -> T): T =
        withContext(Dispatchers.IO) {
            val path = workspaceVirtualPath(rawPath)
            val available = resolver.resolve(sessionId, path) as? MediaResolution.Available
                ?: theaterFailure("工作区媒体不可读")
            val local = (available.source as? MediaSource.LocalFile)?.file
                ?: theaterFailure("工作区媒体须为可验证的普通文件")
            val localPath = local.toPath().toAbsolutePath().normalize()
            val isHostPath = path.startsWith('/') && (localPath.toString() == path || available.ref.path == localPath.toString())
            if (isHostPath || !Files.isRegularFile(localPath, NOFOLLOW_LINKS) ||
                generateSequence(localPath) { it.parent }.any { Files.isSymbolicLink(it) }) {
                theaterFailure("工作区媒体须为无符号链接的普通文件")
            }
            val file = File.createTempFile("theater-media-", ".tmp", stagingDirectory)
            try {
                resolver.open(available).use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > StoryPortraitStore.MAX_VIDEO_BYTES) theaterFailure("工作区媒体超过 24 MB")
                            output.write(buffer, 0, count)
                        }
                    }
                }
                val bytes = readStoryMedia(file, StoryPortraitStore.MAX_VIDEO_BYTES)
                use(file, bytes, probe(file, bytes))
            } finally {
                file.delete()
            }
        }

    private fun probe(file: File, bytes: ByteArray): Probe {
        val format = StoryPortraitContainer.detect(bytes)
        require(bytes.size <= StoryPortraitStore.limitForExtension(format.extension)) { "媒体大小超出限制" }
        if (format.video) {
            val video = inspectVideo(file)
            return Probe(format.extension, video.width, video.height, video.durationMs, false, true, false, bytes.size)
        }
        val animation = format.animation
        if (animation != null) {
            StoryPortraitStore.validateDimensions(animation.width, animation.height)
            val duration = animation.durationMs
            return Probe(format.extension, animation.width, animation.height, duration, animation.hasAlpha, false, true, bytes.size)
        }
        val bitmap = decodeStoryImage(bytes)
        try {
            return Probe(format.extension, bitmap.width, bitmap.height, null, bitmap.hasTransparentPixels(), false, false, bytes.size)
        } finally {
            bitmap.recycle()
        }
    }
}

internal fun workspaceVirtualPath(raw: String): String {
    val path = raw.trim()
    val components = path.removePrefix("/").split('/')
    val virtualRoots = setOf("media", "mnt", "workspace", "session")
    val virtualAbsolute = (components.first() in virtualRoots && components.size >= 2) ||
        path.startsWith("/home/session/")
    if (components.any { it.isBlank() || it == "." || it == ".." } ||
        path.any { it.isISOControl() || it == '\\' || it == ':' || it == '%' } ||
        (path.startsWith('/') && !virtualAbsolute)) {
        theaterFailure("请使用当前会话的工作区虚拟路径或相对路径")
    }
    return path
}
