package com.promenar.infinity.data.story.agent

import com.promenar.infinity.ui.avatar.NormalizedCropRect
import java.io.File

internal interface StoryWorkspaceMedia {
    suspend fun <T> stage(
        sessionId: String, rawPath: String, use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T,
    ): T

    fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray
}

internal data class StoryWorkspaceMediaProbe(
    val container: String,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val hasAlpha: Boolean,
    val video: Boolean,
    val animated: Boolean,
    val sizeBytes: Int,
)

internal fun workspaceVirtualPath(raw: String): String {
    val path = com.promenar.infinity.data.workspace.LinuxSessionPaths.restoreMediaPath(raw.trim())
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
