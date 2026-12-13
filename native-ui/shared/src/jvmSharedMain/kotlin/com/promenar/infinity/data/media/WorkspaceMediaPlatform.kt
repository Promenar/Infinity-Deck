package com.promenar.infinity.data.media

import com.promenar.infinity.platform.LegacyContext
import java.io.File
import java.io.InputStream

internal interface WorkspaceMediaPlatform {
    val filesDir: File
    val cacheDir: File
    val metadata: WorkspaceMediaMetadataReader
    suspend fun documentUri(root: String, relative: String): String?
    suspend fun privateDiskEntry(
        workspace: com.promenar.infinity.domain.repository.IWorkspaceRepository,
        root: String,
        path: String,
    ): com.promenar.infinity.data.local.db.entity.FileEntry? = workspace.getByMaterializedPath(root, path)
    fun openContent(uri: String): InputStream?
}

internal expect fun platformWorkspaceMedia(context: LegacyContext): WorkspaceMediaPlatform
