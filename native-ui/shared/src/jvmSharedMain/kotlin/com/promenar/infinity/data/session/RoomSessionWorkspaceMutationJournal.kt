package com.promenar.infinity.data.session

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayload
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationType
import com.promenar.infinity.infra.util.Sha256Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID

class RoomSessionWorkspaceMutationJournal(
    private val database: InfinityDatabase,
    private val workspaceParent: Path,
    private val operationIdFactory: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
    private val verifyIdentity: (Path, String) -> Unit = { path, identity ->
        verifyPlatformSessionWorkspaceIdentity(path, identity)
    },
    private val afterIdentityMarkerDeleted: () -> Unit = {},
    private val afterRootDeleted: (String) -> Unit = {},
    private val identityIsExternal: Boolean = false,
    private val usesExternalIdentity: ((Path, String) -> Boolean)? = null,
    private val rootPolicy: SessionWorkspaceRootPolicy = SessionWorkspaceRootPolicy(workspaceParent),
) : SessionWorkspaceMutationJournal {
    init {
        require(workspaceParent.toAbsolutePath().normalize() == rootPolicy.workspaceParent.toAbsolutePath().normalize()) {
            "工作区父目录与根策略不一致"
        }
    }

    override suspend fun stage(target: SessionDeletionTarget): StagedSessionWorkspaceMutation =
        withContext(Dispatchers.IO) {
            val (parent, verified) = validateTarget(target)
            val operationId = operationIdFactory().also(::validateOperationId)
            val targetRelative = "${SESSION_DELETION_STAGING_DIRECTORY}/$operationId"
            val stagedPath = parent.resolve(targetRelative).normalize()
            check(!Files.exists(stagedPath, LinkOption.NOFOLLOW_LINKS)) { "删除 stage 目标已存在" }
            val payload = WorkspaceMutationPayload(
                sourceRelativePath = verified.sourceRelativePath,
                targetRelativePath = targetRelative,
                databaseTargetUuid = target.sessionId,
                expectedSha256 = target.rootIdentity,
                rootIdentityExternal = usesExternalIdentity?.invoke(verified.physicalRoot, target.rootIdentity) ?: identityIsExternal,
            )
            val raw = WorkspaceMutationPayloadCodec.encode(payload)
            val now = clock()
            database.runInDatabaseTransaction {
                val session = database.sessionDao().getById(target.sessionId)
                check(session != null && session.workspaceRootUuid == target.workspaceRootUuid) { "会话工作区绑定已变化" }
                database.workspaceMutationDao().insert(
                    WorkspaceMutationEntity(
                        operationId = operationId,
                        workspaceRootUuid = target.workspaceRootUuid,
                        operationType = WorkspaceMutationType.DELETE,
                        payload = raw,
                        payloadDigest = Sha256Utils.hash(raw),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            try {
                Files.createDirectories(stagedPath.parent)
                if (Files.isSymbolicLink(stagedPath.parent)) throw SecurityException("删除 stage 目录不可为符号链接")
                Files.move(verified.physicalRoot, stagedPath, StandardCopyOption.ATOMIC_MOVE)
            } catch (failure: Throwable) {
                withContext(NonCancellable) {
                    // 仅当源仍在原位且未形成暂存目录时撤销本次 PREPARED，避免 EXDEV/IO 异常遗留悬挂记录阻断备份恢复。
                    if (!exists(stagedPath) && exists(verified.physicalRoot)) {
                        runCatching { database.workspaceMutationDao().deletePrepared(operationId) }
                            .exceptionOrNull()?.let(failure::addSuppressed)
                    }
                }
                throw failure
            }
            StagedSessionWorkspaceMutation(operationId, target.copy(physicalRoot = verified.physicalRoot, sourceRelativePath = verified.sourceRelativePath))
        }

    override suspend fun rollback(staged: StagedSessionWorkspaceMutation) = withContext(Dispatchers.IO) {
        validateJournal(staged, WorkspaceMutationStage.PREPARED)
        val parent = rootPolicy.requireWorkspaceParent()
        val source = rootPolicy.resolveJournalSource(staged.target.sourceRelativePath)
        val target = stagedPath(parent, staged.operationId)
        val sourceExists = exists(source)
        val targetExists = exists(target)
        when {
            sourceExists && !targetExists -> verifyIdentity(source, staged.target.rootIdentity)
            !sourceExists && targetExists -> {
                verifyIdentity(target, staged.target.rootIdentity)
                Files.move(target, source, StandardCopyOption.ATOMIC_MOVE)
            }
            else -> throw IllegalStateException("PREPARED 删除回滚文件布局冲突")
        }
        check(database.workspaceMutationDao().deletePrepared(staged.operationId) == 1) {
            "PREPARED 删除 journal 无法清理"
        }
    }

    override suspend fun complete(staged: StagedSessionWorkspaceMutation) = withContext(Dispatchers.IO) {
        val journal = database.workspaceMutationDao().get(staged.operationId)
            ?: throw IllegalStateException("DB_COMMITTED 删除 journal 不存在")
        validateJournal(staged, WorkspaceMutationStage.DB_COMMITTED, journal)
        val parent = rootPolicy.requireWorkspaceParent()
        val source = rootPolicy.resolveJournalSource(staged.target.sourceRelativePath)
        val target = stagedPath(parent, staged.operationId)
        check(!exists(source) && exists(target)) { "DB_COMMITTED 删除文件布局冲突" }
        verifyIdentity(target, staged.target.rootIdentity)
        deleteTreeKeepingIdentityUntilLast(target)
        afterRootDeleted(staged.target.rootIdentity)
        check(database.workspaceMutationDao().deleteCommitted(staged.operationId) == 1) {
            "DB_COMMITTED 删除 journal 无法清理"
        }
    }

    private suspend fun validateJournal(
        staged: StagedSessionWorkspaceMutation,
        expectedState: WorkspaceMutationStage,
        loaded: WorkspaceMutationEntity? = null,
    ) {
        val journal = loaded ?: database.workspaceMutationDao().get(staged.operationId)
            ?: throw IllegalStateException("删除 journal 不存在")
        check(journal.operationId == staged.operationId) { "删除 journal operationId 不匹配" }
        check(journal.state == expectedState && journal.operationType == WorkspaceMutationType.DELETE) {
            "删除 journal 状态无效"
        }
        check(journal.workspaceRootUuid == staged.target.workspaceRootUuid) { "删除 journal 工作区身份不匹配" }
        check(Sha256Utils.hash(journal.payload) == journal.payloadDigest) { "删除 journal 摘要不匹配" }
        val payload = when (val decoded = WorkspaceMutationPayloadCodec.decode(journal.payloadVersion, journal.payload)) {
            is WorkspaceMutationPayloadResult.Valid -> decoded.payload
            is WorkspaceMutationPayloadResult.Invalid -> error(decoded.error.message)
        }
        val expectedTargetRelative = "${SESSION_DELETION_STAGING_DIRECTORY}/${staged.operationId}"
        check(payload.targetRelativePath == expectedTargetRelative) {
            "删除 journal stage 目标与 operationId 不匹配"
        }
        check(payload.sourceRelativePath == staged.target.sourceRelativePath) {
            "删除 journal 根路径不匹配"
        }
        val resolvedSource = rootPolicy.resolveJournalSource(payload.sourceRelativePath)
        check(SessionWorkspaceRootPolicy.isSameLocation(resolvedSource, staged.target.physicalRoot)) {
            "删除 journal 根路径与物理目录不一致"
        }
        check(payload.databaseTargetUuid == staged.target.sessionId) { "删除 journal 会话身份不匹配" }
        check(payload.expectedSha256 == staged.target.rootIdentity) { "删除 journal 根身份不匹配" }
        val parent = rootPolicy.requireWorkspaceParent()
        val proofPath = stagedPath(parent, staged.operationId).takeIf(::exists) ?: resolvedSource
        val external = usesExternalIdentity?.invoke(proofPath, staged.target.rootIdentity) ?: identityIsExternal
        check(payload.rootIdentityExternal == external) { "删除 journal 根身份布局不匹配" }
    }

    private fun validateTarget(target: SessionDeletionTarget): Pair<Path, SessionWorkspaceRootPolicy.VerifiedRoot> {
        val parent = rootPolicy.requireWorkspaceParent()
        val verified = rootPolicy.verifyPhysicalRoot(target.physicalRoot)
        if (verified.sourceRelativePath != target.sourceRelativePath) {
            throw SecurityException("会话工作区根相对路径与解析结果不一致")
        }
        verifyIdentity(verified.physicalRoot, target.rootIdentity)
        return parent to verified
    }

    private fun stagedPath(parent: Path, operationId: String): Path {
        validateOperationId(operationId)
        return parent.resolve(SESSION_DELETION_STAGING_DIRECTORY)
            .resolve(operationId).normalize()
    }

    private fun validateOperationId(operationId: String) {
        require(operationId.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "删除 operationId 无效" }
    }

    private fun exists(path: Path) = Files.exists(path, LinkOption.NOFOLLOW_LINKS)

    private fun deleteTreeKeepingIdentityUntilLast(root: Path) {
        val identityMarkers = WorkspaceInternalPaths.rootIdentityNames.map(root::resolve)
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
        afterIdentityMarkerDeleted()
        Files.delete(root)
    }

}
