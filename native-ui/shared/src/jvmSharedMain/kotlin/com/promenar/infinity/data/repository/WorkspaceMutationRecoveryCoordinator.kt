package com.promenar.infinity.data.repository

import com.promenar.infinity.data.local.db.entity.WorkspaceMutationEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationType
import com.promenar.infinity.data.session.SessionWorkspaceRootPolicy
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

class WorkspaceMutationRecoveryException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/** 启动前收敛 v3 journal；任一歧义都抛错，阻止应用进入可写态。 */
class WorkspaceMutationRecoveryCoordinator(
    private val workspaceParent: Path,
    private val loadUnfinished: suspend () -> List<WorkspaceMutationEntity>,
    private val sessionExists: suspend (String) -> Boolean,
    private val deletePrepared: suspend (String) -> Unit,
    private val deleteCommitted: suspend (String) -> Unit,
    private val verifyRootIdentity: (Path, String) -> Unit,
    private val identityMarkerName: String = ".infinity_root_identity",
    /**
     * 在同一数据库事务内比较完整 journal 快照、会话存在性及根绑定；调用只读复核后按原阶段 CAS 删除。
     * 未提供该事务端口时拒绝放弃，不能退回按 operationId 盲删。
     */
    private val abandonUnchanged: suspend (WorkspaceMutationEntity, Boolean, () -> Unit) -> Boolean = { _, _, _ -> false },
    private val identityIsExternal: Boolean = false,
    private val afterRootDeleted: (String) -> Unit = {},
    private val hasExternalRootIdentity: (Path) -> Boolean = { false },
    private val rootPolicy: SessionWorkspaceRootPolicy = SessionWorkspaceRootPolicy(workspaceParent),
) {
    init {
        require(workspaceParent.toAbsolutePath().normalize() == rootPolicy.workspaceParent.toAbsolutePath().normalize()) {
            "工作区父目录与根策略不一致"
        }
    }
    suspend fun recoverOrThrow() = withContext(Dispatchers.IO) {
        val entities = loadUnfinished()
        // 无法解析的 DELETE 无法证明属于文件还是会话；交给调用方按根或子系统隔离。
        entities.filter { it.operationType == WorkspaceMutationType.DELETE }.forEach { entity ->
            if (WorkspaceMutationPayloadCodec.decode(entity.payloadVersion, entity.payload) is WorkspaceMutationPayloadResult.Invalid) {
                conflict("DELETE journal 无法确定恢复范围")
            }
        }
        val deletions = entities.filter(::isSessionDelete)
        if (deletions.isEmpty()) return@withContext
        val parent = validateParent()
        deletions.forEach { entity -> recoverOne(parent, entity) }
    }

    suspend fun recoverSessionOrThrow(sessionId: String) = withContext(Dispatchers.IO) {
        require(sessionId.isNotBlank()) { "会话标识不能为空" }
        val entities = loadUnfinished().filter { sessionIdOrNull(it) == sessionId }
        if (entities.isEmpty()) return@withContext
        val parent = validateParent()
        entities.forEach { entity -> recoverOne(parent, entity) }
    }

    /** 仅定位候选范围；损坏摘要仍能定位的记录必须交给该会话的严格恢复校验。 */
    fun sessionIdOrNull(entity: WorkspaceMutationEntity): String? {
        if (entity.operationType != WorkspaceMutationType.DELETE) return null
        val payload = (WorkspaceMutationPayloadCodec.decode(entity.payloadVersion, entity.payload)
            as? WorkspaceMutationPayloadResult.Valid)?.payload ?: return null
        val target = payload.targetRelativePath ?: return null
        if (!isStagePath(target)) return null
        return payload.databaseTargetUuid?.takeIf(String::isNotBlank)
    }

    /** 只清理无暂存残留且数据库与源布局稳定的 journal；不回滚、不删除任何用户节点。 */
    suspend fun abandonSessionOrThrow(sessionId: String) = withContext(Dispatchers.IO) {
        require(sessionId.isNotBlank()) { "会话标识不能为空" }
        val entities = loadUnfinished().filter { sessionIdOrNull(it) == sessionId }
        if (entities.isEmpty()) return@withContext
        val parent = validateParent()
        entities.forEach { entity ->
            if (Sha256Utils.hash(entity.payload) != entity.payloadDigest) conflict("journal payload 摘要不匹配")
            val payload = (WorkspaceMutationPayloadCodec.decode(entity.payloadVersion, entity.payload)
                as? WorkspaceMutationPayloadResult.Valid)?.payload ?: conflict("journal payload 无效")
            val identity = payload.expectedSha256?.takeIf(String::isNotBlank) ?: conflict("journal 缺少根身份")
            val targetRelative = payload.targetRelativePath ?: conflict("journal 缺少目标路径")
            if (!entity.operationId.matches(Regex("[A-Za-z0-9-]{1,64}")) ||
                !isStageTarget(targetRelative, entity.operationId)) {
                conflict("journal stage 目标与 operationId 不匹配")
            }
            val expectedSessionExists = sessionExists(sessionId)
            val allowMissingRestoreContainer = entity.state == WorkspaceMutationStage.DB_COMMITTED && !expectedSessionExists
            val source = resolveJournalSource(payload.sourceRelativePath, allowMissingRestoreContainer)
            val target = resolveSafe(parent, targetRelative, allowReserved = true)
            WorkspaceMutationCoordinator.withBoundRoot(source, identity) {
                fun verifyLayout(): Map<String, WorkspaceJournalLayout.LayoutNode>? {
                    if (existsNoFollow(target)) conflict("会话 journal 仍有暂存节点，不能安全放弃")
                    if (entity.state == WorkspaceMutationStage.PREPARED) {
                        if (!expectedSessionExists || !existsNoFollow(source)) conflict("PREPARED journal 的会话或源目录不存在")
                        verifyDirectory(source, identity)
                        return WorkspaceJournalLayout.ordinaryLayout(source)
                    }
                    if (expectedSessionExists || existsNoFollow(source)) {
                        conflict("DB_COMMITTED journal 的会话或源目录仍存在")
                    }
                    return null
                }
                val layout = verifyLayout()
                var verified = false
                val deleted = abandonUnchanged(entity, expectedSessionExists) {
                    val currentParent = validateParent()
                    val currentSource = resolveJournalSource(payload.sourceRelativePath, allowMissingRestoreContainer)
                    val currentTarget = resolveSafe(currentParent, targetRelative, allowReserved = true)
                    if (currentParent != parent || currentSource != source || currentTarget != target) {
                        conflict("会话 journal 的物理布局在检查后发生变化")
                    }
                    if (verifyLayout() != layout) conflict("会话 journal 的物理布局在检查后发生变化")
                    verified = true
                }
                if (!deleted || !verified) conflict("会话 journal 或数据库状态发生变化，未完成安全放弃")
            }
        }
    }

    private fun isSessionDelete(entity: WorkspaceMutationEntity): Boolean {
        if (entity.operationType != WorkspaceMutationType.DELETE) return false
        val payload = (WorkspaceMutationPayloadCodec.decode(entity.payloadVersion, entity.payload)
            as? WorkspaceMutationPayloadResult.Valid)?.payload ?: return false
        return payload.targetRelativePath?.let(::isStagePath) == true
    }

    private suspend fun recoverOne(parent: Path, entity: WorkspaceMutationEntity) {
        if (entity.operationType != WorkspaceMutationType.DELETE) conflict("不支持自动恢复的 journal 类型")
        if (Sha256Utils.hash(entity.payload) != entity.payloadDigest) conflict("journal payload 摘要不匹配")
        val payload = when (val decoded = WorkspaceMutationPayloadCodec.decode(entity.payloadVersion, entity.payload)) {
            is WorkspaceMutationPayloadResult.Valid -> decoded.payload
            is WorkspaceMutationPayloadResult.Invalid -> conflict(decoded.error.message)
        }
        val sessionId = payload.databaseTargetUuid?.takeIf { it.isNotBlank() }
            ?: conflict("journal 缺少会话标识")
        val expectedIdentity = payload.expectedSha256?.takeIf { it.isNotBlank() }
            ?: conflict("journal 缺少根身份")
        val expectedTargetRelative = payload.targetRelativePath ?: conflict("journal 缺少目标路径")
        if (!isStageTarget(expectedTargetRelative, entity.operationId)) {
            conflict("journal stage 目标与 operationId 不匹配")
        }
        val dbExists = sessionExists(sessionId)
        val allowMissingRestoreContainer = entity.state == WorkspaceMutationStage.DB_COMMITTED && !dbExists
        val source = resolveJournalSource(payload.sourceRelativePath, allowMissingRestoreContainer)
        val target = resolveSafe(
            parent,
            expectedTargetRelative,
            allowReserved = true,
        )
        if (!com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.sessionStagingDirectories.any { target.startsWith(parent.resolve(it)) } || target.nameCount != parent.nameCount + 2) {
            conflict("journal stage 目标不在保留目录")
        }
        val sourceExists = existsNoFollow(source)
        val targetExists = existsNoFollow(target)
        var legacyTerminalStage = false
        if (sourceExists) verifyDirectory(source, expectedIdentity)
        if (targetExists) {
            verifyOrdinaryDirectory(target)
            legacyTerminalStage = !payload.rootIdentityExternal && entity.state == WorkspaceMutationStage.DB_COMMITTED &&
                !dbExists && identityMarkers().none { existsNoFollow(target.resolve(it)) } &&
                Files.newDirectoryStream(target).use { !it.iterator().hasNext() } &&
                (!identityIsExternal || !hasExternalRootIdentity(target))
            if (!legacyTerminalStage) verifyIdentity(target, expectedIdentity)
        }

        when (entity.state) {
            WorkspaceMutationStage.PREPARED -> when {
                !dbExists -> conflict("PREPARED journal 的会话已消失")
                sourceExists && !targetExists -> deletePrepared(entity.operationId)
                !sourceExists && targetExists -> {
                    Files.move(target, source, StandardCopyOption.ATOMIC_MOVE)
                    deletePrepared(entity.operationId)
                }
                else -> conflict("PREPARED journal 文件布局冲突")
            }
            WorkspaceMutationStage.DB_COMMITTED -> when {
                dbExists -> conflict("DB_COMMITTED journal 的会话仍存在")
                sourceExists && targetExists -> conflict("DB_COMMITTED journal 同时存在 source 与 target")
                targetExists -> {
                    // 旧终态只授予空目录rmdir，检查后出现新内容时保留现场，不进入递归删除。
                    if (legacyTerminalStage) Files.delete(target) else deleteTreeKeepingIdentityUntilLast(target)
                    afterRootDeleted(expectedIdentity)
                    deleteCommitted(entity.operationId)
                }
                !sourceExists -> {
                    afterRootDeleted(expectedIdentity)
                    deleteCommitted(entity.operationId)
                }
                else -> {
                    Files.createDirectories(target.parent)
                    if (Files.isSymbolicLink(target.parent)) conflict("删除 stage 目录不可为符号链接")
                    Files.move(source, target, StandardCopyOption.ATOMIC_MOVE)
                    deleteTreeKeepingIdentityUntilLast(target)
                    afterRootDeleted(expectedIdentity)
                    deleteCommitted(entity.operationId)
                }
            }
        }
    }

    private fun resolveJournalSource(raw: String, allowMissingRestoreContainer: Boolean = false): Path = try {
        rootPolicy.resolveJournalSource(raw, allowMissingRestoreContainer)
    } catch (failure: SecurityException) {
        conflict(failure.message ?: "journal 路径无效")
    }

    private fun validateParent(): Path = try {
        rootPolicy.requireWorkspaceParent()
    } catch (failure: SecurityException) {
        conflict(failure.message ?: "工作区父目录无效")
    }

    private fun resolveSafe(parent: Path, raw: String, allowReserved: Boolean): Path {
        if (raw.isBlank() || '\u0000' in raw || raw.startsWith('/') || raw.contains('\\')) {
            conflict("journal 相对路径无效")
        }
        val parts = raw.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) conflict("journal 路径越界")
        if (!allowReserved && com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.isReservedName(parts.first())) conflict("journal source 使用保留目录")
        val resolved = parts.fold(parent) { path, part -> path.resolve(part) }.normalize()
        if (!resolved.startsWith(parent)) conflict("journal 路径越界")
        var ancestor = parent
        parts.dropLast(1).forEach { part ->
            ancestor = ancestor.resolve(part)
            if (existsNoFollow(ancestor) && (Files.isSymbolicLink(ancestor) ||
                    !Files.isDirectory(ancestor, LinkOption.NOFOLLOW_LINKS))) {
                conflict("journal 路径经过符号链接或非目录节点")
            }
        }
        return resolved
    }

    private fun verifyDirectory(path: Path, expectedIdentity: String) {
        verifyOrdinaryDirectory(path)
        verifyIdentity(path, expectedIdentity)
    }

    private fun verifyOrdinaryDirectory(path: Path) {
        if (Files.isSymbolicLink(path) || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            conflict("journal 目标不是普通目录")
        }
    }

    private fun verifyIdentity(path: Path, expectedIdentity: String) {
        try {
            verifyRootIdentity(path, expectedIdentity)
        } catch (failure: Throwable) {
            throw WorkspaceMutationRecoveryException("工作区根身份验证失败", failure)
        }
    }

    private fun existsNoFollow(path: Path): Boolean = Files.exists(path, LinkOption.NOFOLLOW_LINKS)

    private fun deleteTreeKeepingIdentityUntilLast(root: Path) {
        val identityMarkers = identityMarkers().map(root::resolve)
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (file !in identityMarkers) Files.delete(file)
                return FileVisitResult.CONTINUE
            }
            override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
                if (exc != null) throw exc
                if (dir != root) Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
        identityMarkers.forEach { Files.deleteIfExists(it) }
        Files.delete(root)
    }

    private fun identityMarkers(): List<String> =
        (listOf(identityMarkerName) + com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.rootIdentityNames).distinct()

    private fun isStagePath(path: String): Boolean =
        com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.sessionStagingDirectories.any { path.startsWith("$it/") }

    private fun isStageTarget(path: String, operationId: String): Boolean =
        com.promenar.infinity.domain.workspace.WorkspaceInternalPaths.sessionStagingDirectories.any { path == "$it/$operationId" }

    private fun conflict(message: String): Nothing = throw WorkspaceMutationRecoveryException(message)

    companion object {
        const val STAGING_DIRECTORY = com.promenar.infinity.data.session.SESSION_DELETION_STAGING_DIRECTORY
    }
}
