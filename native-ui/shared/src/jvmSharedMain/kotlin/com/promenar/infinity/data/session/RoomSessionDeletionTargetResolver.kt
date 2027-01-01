package com.promenar.infinity.data.session

import com.promenar.infinity.data.local.db.InfinityDatabase
import java.io.File
import java.nio.file.Path

/** 将 Session 对工作区的数据库认领解析为唯一、可验证的物理根。 */
class RoomSessionDeletionTargetResolver(
    private val database: InfinityDatabase,
    private val workspaceParent: Path,
    private val verifyIdentity: (Path, String) -> Unit = { path, identity ->
        verifyPlatformSessionWorkspaceIdentity(path, identity)
    },
    private val rootPolicy: SessionWorkspaceRootPolicy = SessionWorkspaceRootPolicy(workspaceParent),
) {
    init {
        require(workspaceParent.toAbsolutePath().normalize() == rootPolicy.workspaceParent.toAbsolutePath().normalize()) {
            "工作区父目录与根策略不一致"
        }
    }

    suspend fun resolve(sessionId: String): SessionDeletionTarget? {
        val session = database.sessionDao().getById(sessionId) ?: return null
        val rootUuid = session.workspaceRootUuid?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("会话缺少工作区根 UUID")
        val root = database.fileEntryDao().getAnyStateByUuidForLifecycle(rootUuid, rootUuid)
            ?: throw SecurityException("会话工作区根记录不存在")
        check(root.uuid == root.workspaceRootUuid && root.parentUuid == null && root.isDirectory &&
            root.materializedPath == "/" && !root.inRecycleBin) { "会话工作区根记录无效" }
        val declared = session.workspacePath?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("会话缺少工作区路径")
        // 统一委托给 SessionWorkspaceRootPolicy 核验并重绑定主工作区父目录、登记的附加私有父目录及已验主备份恢复容器，
        // 兼容 Android /data/data 与 /data/user/0 别名并拒绝符号链接与越界路径。
        val verified = rootPolicy.verifyPhysicalRoot(File(declared).toPath())
        val path = verified.physicalRoot
        if (!SessionWorkspaceRootPolicy.isSameLocation(File(root.physicalRootPath).toPath(), path)) {
            throw SecurityException("会话与根记录的物理路径不一致")
        }
        if (database.fileEntryDao().countOtherSessionsForRoot(rootUuid, sessionId) != 0 ||
            database.fileEntryDao().countOtherSessionsForPhysicalRoot(path.toFile().canonicalPath, sessionId) != 0 ||
            hasOtherSessionOnSamePhysicalRoot(sessionId, path)
        ) {
            throw SecurityException("工作区根并非当前会话唯一所有")
        }
        val identity = root.hash.takeIf { it.isNotBlank() }
            ?: throw SecurityException("工作区根缺少身份")
        verifyIdentity(path, identity)
        val files = database.fileEntryDao().getAllStatesByWorkspaceRootForCleanup(rootUuid)
        check(files.count { it.uuid == rootUuid } == 1) { "工作区根记录不唯一" }
        validateVersionPaths(path, rootUuid)
        return SessionDeletionTarget(
            sessionId = sessionId,
            workspaceRootUuid = rootUuid,
            physicalRoot = path,
            rootIdentity = identity,
            fileUuids = files.map { it.uuid }.distinct(),
            sourceRelativePath = verified.sourceRelativePath,
        )
    }

    private suspend fun hasOtherSessionOnSamePhysicalRoot(sessionId: String, targetRoot: Path): Boolean {
        val otherSessions = database.sessionDao().getAllForBackup().filter { it.id != sessionId }
        if (otherSessions.any { row ->
                val raw = row.workspacePath?.takeIf(String::isNotBlank) ?: return@any false
                runCatching { SessionWorkspaceRootPolicy.isSameLocation(File(raw).toPath(), targetRoot) }.getOrDefault(false)
            }
        ) return true
        val otherRootIds = otherSessions.mapNotNullTo(hashSetOf()) { it.workspaceRootUuid }
        if (otherRootIds.isEmpty()) return false
        return database.fileEntryDao().getAllWorkspaceRootsForMaintenance().any { otherRoot ->
            otherRoot.uuid in otherRootIds &&
                runCatching { SessionWorkspaceRootPolicy.isSameLocation(File(otherRoot.physicalRootPath).toPath(), targetRoot) }
                    .getOrDefault(false)
        }
    }

    private suspend fun validateVersionPaths(root: Path, rootUuid: String) {
        val allowed = listOf(".infinity_versions", ".nexara_versions").map { root.resolve(it).resolve(rootUuid).normalize() }
        database.fileVersionDao().getByRoot(rootUuid).forEach { version ->
            // 版本快照路径同样可能以 /data/data 与 /data/user/0 别名形式落库，兼顾 canonical 与 bind-mount 判定
            val snapshot = File(version.contentPath).canonicalFile.toPath().normalize()
            val withinAllowed = allowed.any { allowedRoot ->
                snapshot.startsWith(allowedRoot) || isWithinSameDirectoryRoot(snapshot, allowedRoot)
            }
            if (!withinAllowed) {
                throw SecurityException("版本快照路径越出当前工作区")
            }
        }
    }

    private fun isWithinSameDirectoryRoot(candidate: Path, allowedRoot: Path): Boolean {
        var cursor: Path? = candidate
        while (cursor != null) {
            if (SessionWorkspaceRootPolicy.sameDirectory(cursor, allowedRoot)) return true
            cursor = cursor.parent
        }
        return false
    }
}
