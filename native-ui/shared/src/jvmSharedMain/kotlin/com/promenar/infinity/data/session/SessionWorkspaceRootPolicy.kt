package com.promenar.infinity.data.session

import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/**
 * 统一界定会话私有工作区可被安全删除、暂存与恢复的受信物理父级：
 * 1) 主专用父目录（Desktop: workspaces/；Android: files/session_workspaces/）；
 * 2) 宿主显式登记的附加应用私有父目录（如 Android 历史/实时同步目录 files/workspaces/）；
 * 3) 备份恢复运行目录下的已验主容器（no-backup/backup-restore-runtime-v1/restore-<txId>/，核验 .restore-owner 且排除恢复清理态）。
 */
class SessionWorkspaceRootPolicy(
    val workspaceParent: Path,
    val restoreParent: Path? = null,
    val additionalParents: Map<String, Path> = emptyMap(),
) {
    init {
        additionalParents.keys.forEach { key ->
            require(SAFE_PARENT_KEY.matches(key) && key != RESTORE_NAMESPACE && key != PARENT_NAMESPACE) {
                "附加工作区父目录键名无效: $key"
            }
        }
    }

    data class VerifiedRoot(
        val physicalRoot: Path,
        val sourceRelativePath: String,
    )

    fun requireWorkspaceParent(): Path = requireTrustedDirectory(workspaceParent, "工作区父目录无效")

    /**
     * 校验声明的会话工作区物理根路径，并按受信父目录重绑定挂载路径（兼容 Android /data/data 与 /data/user/0 bind-mount 别名，
     * 避免跨别名执行 ATOMIC_MOVE 触发 EXDEV）。
     */
    fun verifyPhysicalRoot(declaredPath: Path): VerifiedRoot {
        val absolute = declaredPath.toAbsolutePath().normalize()
        if (Files.isSymbolicLink(absolute)) {
            throw SecurityException("会话工作区根为符号链接")
        }
        val real = try {
            absolute.toRealPath(NOFOLLOW_LINKS)
        } catch (failure: Exception) {
            throw SecurityException("会话工作区根不在应用专用父目录或类型无效", failure)
        }
        if (Files.isSymbolicLink(real) || !Files.isDirectory(real, NOFOLLOW_LINKS)) {
            throw SecurityException("会话工作区根不在应用专用父目录或类型无效")
        }
        val expectedKey = fileKey(real)
        val rootName = real.fileName?.toString()
            ?: throw SecurityException("会话工作区根不在应用专用父目录或类型无效")
        validateLeafName(rootName)

        val primaryParent = requireWorkspaceParent()
        val restoreBase = restoreParent?.let(::trustedExistingDirectoryOrNull)
        val realParent = real.parent
            ?: throw SecurityException("会话工作区根不在应用专用父目录或类型无效")

        // 1) 主工作区父目录（兼容旧记录通过父目录别名指向同一主父目录；返回前强绑定回真实主父目录并核验无符号链接祖先）
        if (sameDirectory(realParent, primaryParent)) {
            val rebound = primaryParent.resolve(rootName).normalize()
            verifyReboundRoot(rebound, primaryParent, real, expectedKey)
            return VerifiedRoot(rebound, rootName)
        }

        // 非主父目录路径（附加父目录与备份恢复容器）额外禁止声明路径本身经过任何可写祖先符号链接。
        rejectWritableSymlinkAncestors(absolute)

        // 2) 宿主登记的附加应用私有父目录（拒绝与主父目录、恢复目录或其它附加父目录重叠）
        val validAdditional = resolveDistinctAdditionalParents(primaryParent, restoreBase)
        val matchedParents = validAdditional.filter { (_, candidate) -> sameDirectory(realParent, candidate) }
        if (matchedParents.size > 1) {
            throw SecurityException("会话工作区根匹配多个受信父目录")
        }
        matchedParents.singleOrNull()?.let { (key, candidate) ->
            val rebound = candidate.resolve(rootName).normalize()
            verifyReboundRoot(rebound, candidate, real, expectedKey)
            return VerifiedRoot(rebound, "$PARENT_NAMESPACE/$key/$rootName")
        }

        // 3) 备份恢复受信容器（backup-restore-runtime-v1/restore-<txId>/<rootName>）
        if (restoreBase != null) {
            val containerName = realParent.fileName?.toString()
            if (containerName != null &&
                RESTORE_CONTAINER.matches(containerName) &&
                !Files.isSymbolicLink(realParent) &&
                Files.isDirectory(realParent, NOFOLLOW_LINKS) &&
                sameDirectory(realParent.parent, restoreBase)
            ) {
                val reboundContainer = restoreBase.resolve(containerName).normalize()
                if (reboundContainer.parent == restoreBase &&
                    !Files.isSymbolicLink(reboundContainer) &&
                    Files.isDirectory(reboundContainer, NOFOLLOW_LINKS) &&
                    sameDirectory(reboundContainer, realParent) &&
                    isOwnedRestoreContainer(reboundContainer, containerName)
                ) {
                    if (rootName.startsWith(RESTORE_RESERVED_PREFIX, ignoreCase = true)) {
                        throw SecurityException("会话工作区根使用备份保留名称")
                    }
                    val rebound = reboundContainer.resolve(rootName).normalize()
                    verifyReboundRoot(rebound, reboundContainer, real, expectedKey)
                    return VerifiedRoot(rebound, "$RESTORE_NAMESPACE/$containerName/$rootName")
                }
            }
        }

        throw SecurityException("会话工作区根不在应用专用父目录或类型无效")
    }

    /**
     * 按 journal 中的 sourceRelativePath 解析回受信物理根路径（启动恢复、回滚与安全放弃共用）。
     * 即使 source 目录已移入 staging，仍逐层核验父容器与所有权，拒绝越界与符号链接。
     * [allowMissingRestoreContainer] 仅用于已确认 DB_COMMITTED 且会话已消失时的终态收敛，避免旧恢复容器回收后形成永久死锁。
     */
    fun resolveJournalSource(raw: String, allowMissingRestoreContainer: Boolean = false): Path {
        if (raw.isBlank() || '\u0000' in raw || raw.startsWith('/') || raw.contains('\\')) {
            throw SecurityException("journal 相对路径无效")
        }
        val parts = raw.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) {
            throw SecurityException("journal 路径越界")
        }
        return when (parts.size) {
            1 -> {
                val rootName = parts[0]
                validateLeafName(rootName)
                val primary = requireWorkspaceParent()
                val resolved = primary.resolve(rootName).normalize()
                if (resolved.parent != primary) throw SecurityException("journal 路径越界")
                resolved
            }
            3 -> when (parts[0]) {
                RESTORE_NAMESPACE -> {
                    val containerName = parts[1]
                    val rootName = parts[2]
                    if (!RESTORE_CONTAINER.matches(containerName)) {
                        throw SecurityException("journal 备份恢复容器名无效")
                    }
                    validateLeafName(rootName)
                    if (rootName.startsWith(RESTORE_RESERVED_PREFIX, ignoreCase = true)) {
                        throw SecurityException("journal source 使用备份保留名称")
                    }
                    val restoreBase = restoreParent?.let { requireTrustedDirectory(it, "备份恢复父目录无效") }
                        ?: throw SecurityException("未配置备份恢复父目录")
                    if (Files.exists(restoreBase.resolve(RESTORE_JOURNAL_FILE), NOFOLLOW_LINKS)) {
                        throw SecurityException("备份恢复尚未完成，拒绝访问恢复容器")
                    }
                    val container = restoreBase.resolve(containerName).normalize()
                    if (container.parent != restoreBase) throw SecurityException("journal 路径越界")
                    if (Files.notExists(container, NOFOLLOW_LINKS)) {
                        if (!allowMissingRestoreContainer) {
                            throw SecurityException("journal 备份恢复容器无效或未通过所有权核验")
                        }
                        val resolved = container.resolve(rootName).normalize()
                        if (resolved.parent != container) throw SecurityException("journal 路径越界")
                        return resolved
                    }
                    if (Files.isSymbolicLink(container) ||
                        !Files.isDirectory(container, NOFOLLOW_LINKS) ||
                        !isOwnedRestoreContainer(container, containerName)
                    ) {
                        throw SecurityException("journal 备份恢复容器无效或未通过所有权核验")
                    }
                    val resolved = container.resolve(rootName).normalize()
                    if (resolved.parent != container) throw SecurityException("journal 路径越界")
                    resolved
                }
                PARENT_NAMESPACE -> {
                    val key = parts[1]
                    val rootName = parts[2]
                    validateLeafName(rootName)
                    val configured = additionalParents[key]
                        ?: throw SecurityException("journal 引用未登记的工作区父目录")
                    val primary = requireWorkspaceParent()
                    val restoreBase = restoreParent?.let(::trustedExistingDirectoryOrNull)
                    val parent = requireTrustedDirectory(configured, "附加工作区父目录无效")
                    if (overlapsDirectory(parent, primary) || overlapsDirectory(parent, restoreBase)) {
                        throw SecurityException("附加工作区父目录与受保护目录冲突")
                    }
                    val duplicates = additionalParents.entries.count { (otherKey, otherPath) ->
                        otherKey != key && trustedExistingDirectoryOrNull(otherPath)?.let { overlapsDirectory(it, parent) } == true
                    }
                    if (duplicates > 0) throw SecurityException("附加工作区父目录存在重复绑定")
                    val resolved = parent.resolve(rootName).normalize()
                    if (resolved.parent != parent) throw SecurityException("journal 路径越界")
                    resolved
                }
                else -> throw SecurityException("journal 源路径命名空间无效")
            }
            else -> throw SecurityException("journal 源路径层级无效")
        }
    }

    private fun resolveDistinctAdditionalParents(primary: Path, restoreBase: Path?): List<Pair<String, Path>> {
        val resolved = mutableListOf<Pair<String, Path>>()
        for ((key, path) in additionalParents) {
            val candidate = trustedExistingDirectoryOrNull(path) ?: continue
            if (sameDirectory(candidate, primary)) continue
            if (overlapsDirectory(candidate, primary) || overlapsDirectory(candidate, restoreBase)) {
                throw SecurityException("附加工作区父目录与受保护目录冲突")
            }
            if (resolved.any { (_, existing) -> overlapsDirectory(existing, candidate) }) {
                throw SecurityException("附加工作区父目录存在重复绑定")
            }
            resolved += key to candidate
        }
        return resolved
    }

    private fun overlapsDirectory(left: Path, right: Path?): Boolean {
        if (right == null) return false
        return isAncestorOrSame(left, right) || isAncestorOrSame(right, left)
    }

    private fun isAncestorOrSame(ancestor: Path, descendant: Path): Boolean {
        var cursor: Path? = descendant
        while (cursor != null) {
            if (sameDirectory(cursor, ancestor)) return true
            cursor = cursor.parent
        }
        return false
    }

    private fun verifyReboundRoot(rebound: Path, expectedParent: Path, real: Path, expectedKey: Any) {
        if (rebound.parent != expectedParent) throw SecurityException("会话工作区根不在应用专用父目录或类型无效")
        rejectWritableSymlinkAncestors(rebound)
        if (Files.isSymbolicLink(rebound) || !Files.isDirectory(rebound, NOFOLLOW_LINKS) ||
            fileKey(rebound) != expectedKey || fileKey(real) != expectedKey
        ) {
            throw SecurityException("会话工作区根在路径核验期间发生变化")
        }
    }

    private fun validateLeafName(name: String) {
        if (name.isBlank() || name == "." || name == ".." ||
            '/' in name || '\\' in name || '\u0000' in name ||
            WorkspaceInternalPaths.isReservedName(name)
        ) {
            throw SecurityException("journal source 使用无效或保留目录名")
        }
    }

    private fun trustedExistingDirectoryOrNull(path: Path): Path? {
        val normalized = path.toAbsolutePath().normalize()
        if (Files.isSymbolicLink(normalized) || !Files.isDirectory(normalized, NOFOLLOW_LINKS)) return null
        return try {
            rejectWritableSymlinkAncestors(normalized)
            val real = normalized.toRealPath(NOFOLLOW_LINKS)
            if (Files.isSymbolicLink(real) || !Files.isDirectory(real, NOFOLLOW_LINKS)) null else real
        } catch (_: Exception) {
            null
        }
    }

    private fun requireTrustedDirectory(path: Path, message: String): Path {
        val normalized = path.toAbsolutePath().normalize()
        if (Files.isSymbolicLink(normalized) || !Files.isDirectory(normalized, NOFOLLOW_LINKS)) {
            throw SecurityException(message)
        }
        rejectWritableSymlinkAncestors(normalized)
        val real = try {
            normalized.toRealPath(NOFOLLOW_LINKS)
        } catch (failure: Exception) {
            throw SecurityException(message, failure)
        }
        if (Files.isSymbolicLink(real) || !Files.isDirectory(real, NOFOLLOW_LINKS)) {
            throw SecurityException(message)
        }
        return real
    }

    private fun isOwnedRestoreContainer(container: Path, containerName: String): Boolean {
        val expectedTxId = containerName.removePrefix("restore-")
        if (expectedTxId.isBlank()) return false
        val restoreBase = container.parent ?: return false
        if (Files.exists(restoreBase.resolve(RESTORE_JOURNAL_FILE), NOFOLLOW_LINKS)) return false
        if (Files.exists(container.resolve(RESTORE_OLD_CLEANUP_MARKER), NOFOLLOW_LINKS)) return false
        val marker = container.resolve(RESTORE_OWNER_MARKER)
        return runCatching {
            val before = Files.readAttributes(marker, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            val beforeKey = before.fileKey() ?: return@runCatching false
            if (!before.isRegularFile || before.isSymbolicLink || before.size() !in 1..MAX_OWNER_MARKER_BYTES) {
                return@runCatching false
            }
            FileChannel.open(marker, StandardOpenOption.READ, NOFOLLOW_LINKS).use { channel ->
                val buffer = ByteBuffer.allocate((MAX_OWNER_MARKER_BYTES + 1).toInt())
                var total = 0L
                while (true) {
                    val read = channel.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_OWNER_MARKER_BYTES) return@use false
                }
                val after = Files.readAttributes(marker, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                if (after.fileKey() != beforeKey || before.size() != after.size() || total != after.size()) {
                    return@use false
                }
                val bytes = ByteArray(total.toInt())
                buffer.flip()
                buffer.get(bytes)
                bytes.toString(Charsets.UTF_8) == expectedTxId
            }
        }.getOrDefault(false)
    }

    companion object {
        const val RESTORE_NAMESPACE = "backup-restore"
        const val PARENT_NAMESPACE = "parent"
        const val RESTORE_RUNTIME_DIRECTORY = "backup-restore-runtime-v1"
        const val RESTORE_JOURNAL_FILE = ".restore-journal.json"
        private const val RESTORE_OWNER_MARKER = ".restore-owner"
        private const val RESTORE_OLD_CLEANUP_MARKER = ".restore-cleanup-owner"
        private const val RESTORE_RESERVED_PREFIX = ".restore"
        private const val MAX_OWNER_MARKER_BYTES = 128L
        private val RESTORE_CONTAINER = Regex("restore-[A-Za-z0-9-]{1,72}")
        private val SAFE_PARENT_KEY = Regex("[A-Za-z0-9_-]{1,64}")

        /** 逐级扫描路径祖先；仅允许不可写的系统只读别名，拒绝一切可替换的符号链接祖先。 */
        internal fun rejectWritableSymlinkAncestors(path: Path) {
            var current: Path? = path.root
            path.forEach { segment ->
                current = current!!.resolve(segment)
                if (Files.isSymbolicLink(current)) {
                    val parent = current!!.parent
                    if (parent == null || Files.isWritable(parent)) {
                        throw SecurityException("受信路径祖先包含可替换的符号链接")
                    }
                }
            }
        }

        internal fun sameDirectory(left: Path?, right: Path?): Boolean {
            if (left == null || right == null) return false
            if (left.toAbsolutePath().normalize() == right.toAbsolutePath().normalize()) return true
            return runCatching { Files.isSameFile(left, right) }.getOrDefault(false)
        }

        /**
         * 比较两个路径是否指向同一物理位置；兼容 Android /data/data 与 /data/user/0 bind-mount 别名，
         * 并在叶目录已被 stage 移走时退回比较同目录名 + 同父目录 inode。
         */
        internal fun isSameLocation(left: Path, right: Path): Boolean {
            val lNorm = left.toAbsolutePath().normalize()
            val rNorm = right.toAbsolutePath().normalize()
            if (lNorm == rNorm) return true
            val lCanon = runCatching { lNorm.toFile().canonicalFile.toPath().normalize() }.getOrNull()
            val rCanon = runCatching { rNorm.toFile().canonicalFile.toPath().normalize() }.getOrNull()
            if (lCanon != null && lCanon == rCanon) return true
            if (runCatching { Files.isSameFile(lNorm, rNorm) }.getOrDefault(false)) return true
            val lName = lNorm.fileName ?: return false
            val rName = rNorm.fileName ?: return false
            if (lName != rName) return false
            return sameDirectory(lNorm.parent, rNorm.parent)
        }

        private fun fileKey(path: Path): Any = Files.readAttributes(
            path,
            BasicFileAttributes::class.java,
            NOFOLLOW_LINKS,
        ).fileKey() ?: throw SecurityException("工作区目录缺少稳定 fileKey")
    }
}
