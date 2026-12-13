package com.promenar.infinity.data.files

import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.data.storage.platformExternalFolderBackend
import com.promenar.infinity.data.storage.RealPathFileSystem
import com.promenar.infinity.domain.storage.ExternalFolderBackend
import com.promenar.infinity.domain.storage.ExternalFolderEntry
import com.promenar.infinity.domain.storage.ReadOnlyExternalFolderBackend
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun userSkillsBackend(
    root: File,
    fileSystem: RealPathFileSystem = defaultRealPathFileSystem(),
): ExternalFolderBackend {
    val base = platformExternalFolderBackend(root, fileSystem, migrateTemporariesOnAccess = false)
    val browse = object : ExternalFolderBackend by base {
        // 首次安装技能前目录可能尚不存在。浏览空技能库不会创建目录。
        override suspend fun stat(path: String): ExternalFolderEntry? = withContext(Dispatchers.IO) {
            if (Files.notExists(root.toPath(), NOFOLLOW_LINKS)) {
                if (normalizeFilePath(path) == "/") ExternalFolderEntry("/", "", true, 0, 0) else null
            } else base.stat(path)
        }

        override suspend fun list(path: String): List<ExternalFolderEntry> = withContext(Dispatchers.IO) {
            if (normalizeFilePath(path) == "/" && Files.notExists(root.toPath(), NOFOLLOW_LINKS)) emptyList()
            else base.list(path)
        }
    }
    return ReadOnlyExternalFolderBackend(browse, "资源管理器中的用户技能库为只读")
}
