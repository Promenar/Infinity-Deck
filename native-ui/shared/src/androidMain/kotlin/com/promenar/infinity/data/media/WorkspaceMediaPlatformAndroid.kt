package com.promenar.infinity.data.media

import android.content.Context
import androidx.core.net.toUri
import com.promenar.infinity.data.storage.SafExternalFolderBackend
import java.io.File

internal actual fun platformWorkspaceMedia(context: Context): WorkspaceMediaPlatform =
    object : WorkspaceMediaPlatform {
        override val filesDir: File get() = context.filesDir
        override val cacheDir: File get() = context.cacheDir
        override val metadata = MediaMetadataReader(context)

        override suspend fun documentUri(root: String, relative: String): String? =
            SafExternalFolderBackend(context.contentResolver, root.toUri()).documentUri(relative)?.toString()

        override suspend fun privateDiskEntry(
            workspace: com.promenar.infinity.domain.repository.IWorkspaceRepository,
            root: String,
            path: String,
        ): com.promenar.infinity.data.local.db.entity.FileEntry? =
            if (workspace is com.promenar.infinity.data.repository.WorkspaceRepository) workspace.privateDiskEntry(root, path)
            else workspace.getByMaterializedPath(root, path)

        override fun openContent(uri: String) = context.contentResolver.openInputStream(uri.toUri())
    }
