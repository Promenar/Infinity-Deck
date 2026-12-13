package com.promenar.infinity.data.workspace

import com.promenar.infinity.domain.storage.ExternalFolderPaths

/** `/session` 独立于主工作区和用户挂载，UUID 前缀防止私有条目被当作主工作区旧 UUID。 */
object SessionPrivateWorkspacePaths {
    const val DIRECTORY_NAME = "session_workspaces"
    const val ROOT = "/session"
    private const val UUID_PREFIX = "session:"
    fun relative(path: String): String? {
        val normalized = ExternalFolderPaths.normalize(path)
        return when {
            normalized == ROOT -> "/"
            normalized.startsWith("$ROOT/") -> normalized.removePrefix(ROOT)
            else -> null
        }
    }
    fun contains(path: String) = relative(path) != null
    fun virtual(relative: String) = ROOT + ExternalFolderPaths.normalize(relative).takeUnless { it == "/" }.orEmpty()
    fun uuid(uuid: String) = UUID_PREFIX + uuid
    fun privateUuid(uuid: String): String? = uuid.takeIf { it.startsWith(UUID_PREFIX) }?.removePrefix(UUID_PREFIX)
}
