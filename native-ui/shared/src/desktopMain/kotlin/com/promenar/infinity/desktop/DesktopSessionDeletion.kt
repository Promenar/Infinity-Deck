package com.promenar.infinity.desktop

import com.promenar.infinity.data.files.ResourceFileOperations
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.repository.PersistentFileIdentity
import com.promenar.infinity.data.repository.WorkspaceMutationRecoveryCoordinator
import com.promenar.infinity.data.session.RemoteSessionDeletionCleanup
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.RoomSessionDeletionTransaction
import com.promenar.infinity.data.session.RoomSessionWorkspaceMutationJournal
import com.promenar.infinity.data.session.SessionDeletionBarrier
import com.promenar.infinity.data.session.SessionDeletionCoordinator
import com.promenar.infinity.data.session.SessionDeletionError
import com.promenar.infinity.data.session.SessionDeletionErrorCode
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.session.SessionWorkspaceRootPolicy
import com.promenar.infinity.data.session.desktopSessionIdentityUsesXattr
import com.promenar.infinity.data.session.verifyPlatformSessionWorkspaceIdentity
import com.promenar.infinity.data.story.catalog.StoryStudioWorkspaceDeletion
import com.promenar.infinity.data.workspace.DesktopWorkspaceAccess
import com.promenar.infinity.data.workspace.PrivateWorkspaceFileRetention
import com.promenar.infinity.data.workspace.SessionKnowledgeRetention
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.files.FileRef
import com.promenar.infinity.domain.session.SessionFileRetentionMode
import com.promenar.infinity.startup.StartupWriteBarrier
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal class DesktopSessionDeletion(
    private val graph: DesktopAppGraph,
    private val gate: SessionExecutionGate,
) {
    private val db = graph.database
    private val parent = graph.paths.workspacesDir.toPath()
    private val restoreParent = graph.platformPaths.noBackupFilesDir
        .resolve(SessionWorkspaceRootPolicy.RESTORE_RUNTIME_DIRECTORY).toPath()
    private val rootPolicy = SessionWorkspaceRootPolicy(
        workspaceParent = parent,
        restoreParent = restoreParent,
        additionalParents = mapOf(
            "session_workspaces" to graph.paths.dataDir.resolve("session_workspaces").toPath(),
        ),
    )
    private val resolver = RoomSessionDeletionTargetResolver(db, parent, rootPolicy = rootPolicy)
    private val transaction = RoomSessionDeletionTransaction(db)
    private val journal = RoomSessionWorkspaceMutationJournal(
        db, parent, usesExternalIdentity = ::desktopSessionIdentityUsesXattr, rootPolicy = rootPolicy,
    )
    private val operations = ResourceFileOperations(db)
    private val runtime get() = graph.wave2S2
    private val projectsRoot = graph.sessionWorkspaceResolver.projectsRoot
    private val projects = PrivateWorkspaceFileRetention(projectsRoot, db.workspaceDao())
    private val projectRetention = DesktopSessionProjectRetention(db, projectsRoot)
    private val knowledge = SessionKnowledgeRetention(
        db, graph::ensureLibraryRoot, ::verifyPlatformSessionWorkspaceIdentity, graph.indexEvents,
    )
    private val recovery = WorkspaceMutationRecoveryCoordinator(
        workspaceParent = parent,
        loadUnfinished = { db.workspaceMutationDao().getUnfinished() },
        sessionExists = db.sessionDao()::existsById,
        deletePrepared = { check(db.workspaceMutationDao().deletePrepared(it) == 1) },
        deleteCommitted = { check(db.workspaceMutationDao().deleteCommitted(it) == 1) },
        verifyRootIdentity = ::verifyPlatformSessionWorkspaceIdentity,
        rootPolicy = rootPolicy,
    )

    suspend fun recoverPhysical() {
        projectRetention.recover()
        knowledge.recoverPhysical()
        recovery.recoverOrThrow()
    }

    suspend fun resumeAfterStartup() {
        knowledge.resumeIndexing()
        RemoteSessionDeletionCleanup(db).resume(runtime::cleanupDeletedSession)
        val pendingSessionIds = db.withReadSql(
            "SELECT session_id, payload_json FROM resource_file_ops WHERE op_type = ? AND phase = 'committed'",
            arrayOf(CLEANUP),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val colSessionId = rows.getNullableString(0)?.takeIf(String::isNotBlank)
                    val payloadSessionId = runCatching {
                        Json.decodeFromString<Receipt>(rows.getString(1)).sessionId.takeIf(String::isNotBlank)
                    }.getOrNull()
                    (payloadSessionId ?: colSessionId)?.let(::add)
                }
            }
        }.distinct()
        for (pending in pendingSessionIds) {
            if (!db.sessionDao().existsById(pending)) {
                try {
                    finishCommitted(pending)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    InfinityLogger.logError("DesktopSessionDeletion.recover", failure)
                }
            }
        }
    }

    suspend fun summary(sessionId: String) = withContext(Dispatchers.IO) {
        if (databaseOnly(sessionId)) return@withContext null
        resolver.resolve(sessionId)?.let { projects.summary(it.physicalRoot) }
    }

    suspend fun delete(sessionId: String, mode: SessionFileRetentionMode, removeWorktree: Boolean): SessionDeletionResult =
        withContext(Dispatchers.IO) {
            try {
                graph.wave4SysSync.withWritableOperation {
                    StartupWriteBarrier.requireWritable(sessionId = sessionId)
                    try {
                        val result = coordinator(removeWorktree).delete(sessionId, mode)
                        val fields = buildMap<String, Any?> {
                            put("sessionId", sessionId)
                            put("retentionMode", mode.name)
                            put("deleted", result !is SessionDeletionResult.Failed)
                            put(
                                "outcome",
                                when (result) {
                                    SessionDeletionResult.Deleted -> "Deleted"
                                    SessionDeletionResult.AlreadyDeleted -> "AlreadyDeleted"
                                    is SessionDeletionResult.DeletedKeepingFiles -> "DeletedKeepingFiles"
                                    is SessionDeletionResult.Failed -> "Failed"
                                },
                            )
                            if (result is SessionDeletionResult.Failed) put("errorCode", result.error.code.name)
                        }
                        InfinityLogger.diagnostic("session.delete", fields)
                        if (result is SessionDeletionResult.Failed) InfinityLogger.logError("DesktopSessionDeletion", result.error.cause)
                        result
                    } finally {
                        withContext(NonCancellable) {
                            if (!db.sessionDao().existsById(sessionId)) runtime.refreshDeletedSession(sessionId)
                            graph.scheduledTaskController.resumeSchedulingForSession(sessionId)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                SessionDeletionResult.Failed(SessionDeletionError(SessionDeletionErrorCode.EXECUTION, failure))
            }
        }

    /** 供剧场房间删除联动清理独立画室会话，复用会话删除身份校验、暂存日志与运行态停止链路。 */
    internal fun studioWorkspaceDeletion(): StoryStudioWorkspaceDeletion = StoryStudioWorkspaceDeletion(
        db = db,
        resolver = resolver,
        journal = journal,
        gate = gate,
        recoverSessionDeletion = { id ->
            projectRetention.recover(id)
            recovery.recoverSessionOrThrow(id)
        },
        isDatabaseOnlySession = ::databaseOnly,
        cancelAndJoinGeneration = { runtime.stopSessionForDeletion(it) },
        closePendingExecution = { runtime.closePendingSessionExecution(it) },
        acquireVectorBarrier = { target -> vectorBarrier(target.sessionId, target.workspaceRootUuid, target.fileUuids) },
        acquireDatabaseOnlyVectorBarrier = { vectorBarrier(it) },
        afterDatabaseCommit = { target ->
            graph.wave3.pendingDocumentIndexCoordinator.clearCommitted(target.workspaceRootUuid, target.fileUuids)
        },
        cleanupSessionData = { id ->
            check(!db.sessionDao().existsById(id)) { "画室会话仍存在" }
            runtime.refreshDeletedSession(id)
            runtime.cleanupDeletedSession(id)
            RemoteSessionDeletionCleanup(db).complete(id)
        },
        resumeScheduling = { graph.scheduledTaskController.resumeSchedulingForSession(it) },
        withWritableOperation = { block -> graph.wave4SysSync.withWritableOperation(block) },
    )

    /** 远端墓碑已提交，只停止任务并清理本机运行态。 */
    suspend fun finishRemote(sessionId: String) = gate.withSessionDeletionSequence(sessionId) {
        if (db.sessionDao().existsById(sessionId)) return@withSessionDeletionSequence
        try {
            gate.withDeletion(sessionId, null, beforeAdmissionsDrained = { runtime.stopSessionForDeletion(sessionId) }) {
                finishRemoteLocked(sessionId)
            }
        } finally {
            withContext(NonCancellable) { graph.scheduledTaskController.resumeSchedulingForSession(sessionId) }
        }
    }

    private suspend fun finishRemoteLocked(sessionId: String) {
        val lease = vectorBarrier(sessionId)
        try {
            lease.awaitReady()
        } catch (failure: Throwable) {
            withContext(NonCancellable) { runCatching { lease.abort() }.exceptionOrNull()?.let(failure::addSuppressed) }
            throw failure
        }
        withContext(NonCancellable) {
            closeDesktopResources(
                { lease.commit() },
                { runtime.refreshDeletedSession(sessionId) },
                { runtime.cleanupDeletedSession(sessionId) },
            )
        }
    }

    private fun coordinator(removeWorktree: Boolean) = SessionDeletionCoordinator(
        gate = gate,
        recoverSessionDeletion = { id ->
            projectRetention.recover(id)
            recovery.recoverSessionOrThrow(id)
        },
        resolveTarget = resolver::resolve,
        isDatabaseOnlySession = ::databaseOnly,
        deleteDatabaseOnly = { id ->
            transaction.deleteWithoutWorkspace(id) {
                check(databaseOnly(id)) { "会话已建立私有工作区，请重试删除" }
                recordCleanup(id, removeWorktree)
            }
        },
        cancelAndJoinGeneration = runtime::stopSessionForDeletion,
        closePendingExecution = runtime::closePendingSessionExecution,
        acquireDatabaseOnlyVectorBarrier = { vectorBarrier(it) },
        acquireVectorBarrier = { vectorBarrier(it.sessionId, it.workspaceRootUuid, it.fileUuids) },
        journal = journal,
        deleteDatabase = { target, operation ->
            transaction.delete(target, operation) {
                recordCleanup(target.sessionId, removeWorktree, target.workspaceRootUuid, target.fileUuids)
            }
        },
        deleteDatabaseKeepingFiles = { target, operation, retained ->
            transaction.deleteKeepingFiles(target, operation) {
                retained.register()
                recordCleanup(target.sessionId, removeWorktree, target.workspaceRootUuid, target.fileUuids)
            }
        },
        cleanupSessionData = ::finishCommitted,
        retainWorkspace = { target -> projectRetention.prepare(target, title(target.sessionId)) },
        archiveWorkspace = { target -> knowledge.prepare(target, title(target.sessionId)) },
    )

    private suspend fun title(id: String) = checkNotNull(db.sessionDao().getById(id)).title

    private suspend fun databaseOnly(id: String): Boolean {
        val session = db.sessionDao().getById(id) ?: return true
        val rootId = session.workspaceRootUuid?.takeIf(String::isNotBlank) ?: return true
        StartupWriteBarrier.requireWritable(rootId = rootId, sessionId = id)
        val workspaces = db.workspaceDao()
        val shared = workspaces.getByLocation("branch_shared", rootId)
        if (shared != null && workspaces.countSessionReferences(shared.id) > 0) return true
        val path = session.workspacePath?.takeIf(String::isNotBlank)?.let(::File) ?: return true
        return Files.notExists(path.toPath(), NOFOLLOW_LINKS) ||
            db.fileEntryDao().getAnyStateByUuidForLifecycle(rootId, rootId) == null
    }

    private suspend fun vectorBarrier(id: String, rootId: String = "", files: List<String> = emptyList()): SessionDeletionBarrier {
        val lease = graph.wave3.vectorizationQueue.acquireSessionDeleteBarrier(id, rootId, files)
        return object : SessionDeletionBarrier {
            override suspend fun awaitReady() = lease.awaitReady()
            override suspend fun commit() = lease.commit()
            override suspend fun abort() = lease.abort()
        }
    }

    @Serializable
    private data class Worktree(
        val directory: String, val branch: String, val base: String, val identity: String, val workspaceId: String,
    )

    @Serializable
    private data class Receipt(
        val sessionId: String = "",
        val worktree: Worktree? = null,
        val rootId: String? = null,
        val fileIds: List<String> = emptyList(),
    )

    private suspend fun recordCleanup(id: String, removeWorktree: Boolean, rootId: String? = null, fileIds: List<String> = emptyList()) {
        val row = checkNotNull(db.sessionDao().getById(id))
        val tree = if (removeWorktree && row.worktreeDirectory != null) {
            val workspace = graph.resolveS2Workspace(id) as? SessionWorkspace.Directory
                ?: error("无法确认 worktree 在分支授权工作区内")
            Worktree(workspace.root.path, checkNotNull(row.worktreeBranch), checkNotNull(row.worktreeBase),
                PersistentFileIdentity.read(workspace.root.toPath()), checkNotNull(row.workspaceId))
        } else null
        val scope = FileRef("session:$id", "/")
        // resource_file_ops.session_id 上存在唯一索引；保留文件模式（归档/晋升项目）在同一事务内已占用 session_id，
        // 桌面收尾回执将 sessionId 记入 payload_json 且 session_id 置空，避免触发唯一约束冲突。
        val receipt = operations.begin(CLEANUP, scope, scope, null, Json.encodeToString(Receipt(id, tree, rootId, fileIds)))
        operations.phase(receipt, "committed")
    }

    private suspend fun finishCommitted(id: String) {
        check(!db.sessionDao().existsById(id)) { "会话仍存在，不能清理运行态" }
        runtime.cleanupDeletedSession(id)
        val receipts = db.withReadSql(
            "SELECT operation_id, session_id, payload_json FROM resource_file_ops WHERE op_type = ? AND phase = 'committed'",
            arrayOf(CLEANUP),
        ) { rows ->
            buildList {
                while (rows.step()) {
                    val operationId = rows.getString(0)
                    val colSessionId = rows.getNullableString(1)
                    val receipt = Json.decodeFromString<Receipt>(rows.getString(2))
                    val owner = receipt.sessionId.takeIf(String::isNotBlank) ?: colSessionId
                    if (owner == id) add(operationId to receipt)
                }
            }
        }
        for ((operation, receipt) in receipts) {
            receipt.rootId?.let { graph.wave3.pendingDocumentIndexCoordinator.clearCommitted(it, receipt.fileIds) }
            receipt.worktree?.let { removeWorktree(id, it) }
            operations.finish(operation)
        }
    }

    private suspend fun removeWorktree(id: String, tree: Worktree) {
        val path = File(tree.directory).toPath()
        if (Files.notExists(path, NOFOLLOW_LINKS)) return
        check(DesktopWorkspaceAccess.root(tree.directory).path == tree.directory) { "worktree 路径已变化" }
        verifyPlatformSessionWorkspaceIdentity(path, tree.identity)
        val workspace = graph.sessionWorkspaceResolver.resolveWorkspace(tree.workspaceId) as? SessionWorkspace.Directory
            ?: error("分支的授权工作区不可用")
        check(path != workspace.root.toPath() && path.startsWith(workspace.root.toPath())) { "分支目录越出授权工作区" }
        runtime.worktrees.remove(
            SessionEntity(
                id = id, agentId = "", createdAt = 0, updatedAt = 0, workspaceId = tree.workspaceId,
                worktreeDirectory = tree.directory, worktreeBranch = tree.branch, worktreeBase = tree.base,
            ),
            repositoryDirectory = workspace.root.path,
        ) {
            verifyPlatformSessionWorkspaceIdentity(path, tree.identity)
            check(db.sessionDao().getAll().none { row ->
                row.worktreeDirectory?.let { File(it).canonicalPath == tree.directory } == true
            }) { "worktree 已被其它会话使用" }
        }.getOrThrow()
    }

    private companion object {
        const val CLEANUP = "desktop_session_cleanup"
    }
}
