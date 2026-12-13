package com.promenar.infinity.data.workspace

import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.storage.ExternalMountPaths
import com.promenar.infinity.data.storage.isUserSkills
import com.promenar.infinity.data.storage.isWorkspaceRoot
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalMount
import java.io.File

internal data class WorkspaceFileTarget(
    val sessionId: String,
    val root: FileEntry?,
    val directory: File?,
    val mount: ExternalMount?,
    val workspaceMount: ExternalMount? = null,
    val destination: WorkspaceFileDestinationBinding? = null,
    val directoryBackend: ExternalFolderBackend? = null,
    val privatePathPrefix: String? = null,
    val linuxNamespace: Boolean = false,
    val sourceIdentity: String? = null,
    val accessPrefix: String = "",
) {
    val identity: List<String?> get() = listOf(root?.uuid, root?.hash, root?.physicalRootPath, directory?.path, mount?.id, mount?.sourceType, mount?.sourceId, mount?.readOnly?.toString(), workspaceMount?.id, workspaceMount?.readOnly?.toString(), destination?.workspaceId, destination?.destination?.name, linuxNamespace.toString(), sourceIdentity)
    val mountIds: Map<String, String> get() = listOfNotNull(workspaceMount, mount).associate { it.alias to it.id }
    fun relative(path: String): String = privatePathPrefix?.let { prefix ->
        if (path == prefix || path.startsWith("$prefix/")) path.removePrefix(prefix).ifEmpty { "/" }
        else com.promenar.infinity.domain.storage.ExternalFolderPaths.normalize(path)
    } ?: ExternalMountPaths.parse(path)?.second
        ?: com.promenar.infinity.domain.storage.ExternalFolderPaths.normalize(path)
    fun materialized(path: String): String = if (root != null || directoryBackend != null) relative(path) else path
    fun accessPath(path: String): String = if (privatePathPrefix != null && (path == privatePathPrefix || path.startsWith("$privatePathPrefix/"))) {
        (accessPrefix + relative(path).takeUnless { it == "/" }.orEmpty()).ifEmpty { "/" }
    } else if (!path.startsWith('/')) {
        com.promenar.infinity.domain.storage.ExternalFolderPaths.normalize(path)
    } else path
    val virtualRoot: String get() = privatePathPrefix ?: when {
        mount == null || mount.isWorkspaceRoot -> "/"
        mount.isUserSkills -> "/skills"
        else -> "/mnt/${mount.alias}"
    }
}
