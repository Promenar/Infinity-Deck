package com.promenar.infinity.data.session

import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.storage.BoundRealPathDirectory
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.infra.util.Sha256Utils
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.Path

internal actual fun verifyPlatformSessionWorkspaceIdentity(path: Path, identity: String) {
    if (desktopSessionIdentityUsesXattr(path, identity)) return
    // 旧备份恢复会把身份写入根目录标记，后续文件访问可能已经另行写入 xattr。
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
        val canonical = PersistentFileIdentity.verifyMarker(marker, before.objectId)
        val legacy = PersistentFileIdentity.parseLegacyMarker(marker)?.let { (nonce, fileKey) ->
            "$nonce|${Sha256Utils.hash(fileKey)}"
        }
        if ((identity != canonical && identity != legacy) || before.objectId != directory.state().objectId) {
            throw SecurityException("工作区根身份与数据库认领不一致")
        }
    } finally { opened.asReversed().forEach(BoundRealPathDirectory::close) }
}

internal fun desktopSessionIdentityUsesXattr(path: Path, identity: String): Boolean {
    val current = PersistentFileIdentity.readExistingNio(path) ?: return false
    if (current == identity) return true
    val nonce = PersistentFileIdentity.nonce(current)
    val key = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS).fileKey() ?: return false
    return PersistentFileIdentity.encode(nonce, key) == current && "$nonce|${Sha256Utils.hash(key.toString())}" == identity
}
