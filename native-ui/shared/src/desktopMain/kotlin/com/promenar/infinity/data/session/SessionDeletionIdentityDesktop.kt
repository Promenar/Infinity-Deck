package com.promenar.infinity.data.session

import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.storage.BoundRealPathDirectory
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import java.nio.file.Path

internal actual fun verifyPlatformSessionWorkspaceIdentity(path: Path, identity: String) {
    val opened = mutableListOf<BoundRealPathDirectory>()
    try {
        var directory = defaultRealPathFileSystem().openFileSystemRoot().also(opened::add)
        for (part in path.toAbsolutePath().normalize()) {
            directory = directory.openDirectory(part.toString()).also(opened::add)
        }
        val candidates = WorkspaceInternalPaths.rootIdentityNames.filter { directory.stat(it) != null }
        check(candidates.size == 1) { "工作区根缺少唯一可验证的身份标记" }
        val before = directory.state()
        val marker = directory.openRead(candidates.single()).use { source ->
            val bytes = source.input.readNBytes(1025)
            check(bytes.size <= 1024) { "工作区根身份标记超过上限" }
            bytes.decodeToString()
        }
        if (PersistentFileIdentity.verifyMarker(marker, before.objectId) != identity ||
            before.objectId != directory.state().objectId) throw SecurityException("工作区根身份与数据库认领不一致")
    } finally { opened.asReversed().forEach(BoundRealPathDirectory::close) }
}
