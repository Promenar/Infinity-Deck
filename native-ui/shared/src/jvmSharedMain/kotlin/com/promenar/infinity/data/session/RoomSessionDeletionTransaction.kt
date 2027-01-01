package com.promenar.infinity.data.session

import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.isInPlatformDatabaseTransaction
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadCodec
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationPayloadResult
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationType
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.infra.util.Sha256Utils
import java.io.File

class RoomSessionDeletionTransaction(private val database: InfinityDatabase) {
    suspend fun deleteKeepingFiles(target: SessionDeletionTarget, operationId: String, register: suspend () -> Unit) {
        delete(target, operationId, register)
    }

    suspend fun deleteWithoutWorkspace(sessionId: String): Boolean =
        deleteWithoutWorkspace(sessionId) {}

    internal suspend fun deleteWithoutWorkspace(sessionId: String, register: suspend () -> Unit): Boolean =
        database.runInDatabaseTransaction {
            if (database.sessionDao().existsById(sessionId)) register()
            deleteInTransaction(sessionId)
        }

    /** 与同步墓碑和游标共用调用方的写事务，保留私有根的节点及物理文件。 */
    internal suspend fun deleteRemoteInTransaction(sessionId: String) {
        val root = database.sessionDao().getById(sessionId)?.workspaceRootUuid
        check(database.workspaceMutationDao().getPrepared().none { journal ->
            if (journal.operationType != WorkspaceMutationType.DELETE) return@none false
            when (val payload = WorkspaceMutationPayloadCodec.decode(journal.payloadVersion, journal.payload)) {
                is WorkspaceMutationPayloadResult.Invalid -> journal.workspaceRootUuid == root
                is WorkspaceMutationPayloadResult.Valid -> payload.payload.databaseTargetUuid == sessionId &&
                    WorkspaceInternalPaths.sessionStagingDirectories.any {
                        payload.payload.targetRelativePath == "$it/${journal.operationId}"
                    }
            }
        }) { "会话正在暂存私有根，远端墓碑须重试" }
        deleteInTransaction(sessionId)
        RemoteSessionDeletionCleanup(database).record(sessionId)
    }

    suspend fun delete(target: SessionDeletionTarget, operationId: String) = delete(target, operationId) {}

    internal suspend fun delete(target: SessionDeletionTarget, operationId: String, register: suspend () -> Unit) {
        database.runInDatabaseTransaction {
            validatePreparedJournal(target, operationId)
            register()
            check(deleteInTransaction(target.sessionId, target)) { "会话删除目标已变化" }
            check(database.workspaceMutationDao().markDbCommitted(operationId, System.currentTimeMillis()) == 1) {
                "删除 journal 无法进入 DB_COMMITTED"
            }
        }
    }

    private suspend fun deleteInTransaction(sessionId: String, target: SessionDeletionTarget? = null): Boolean {
        check(database.isInPlatformDatabaseTransaction()) { "会话清理须在写事务中执行" }
        val dao = database.sessionDeletionDao()
        dao.detachBranches(sessionId)
        dao.deleteAttachments(sessionId)
        dao.deleteToolLedger(sessionId)
        dao.deleteArtifacts(sessionId)
        dao.deleteContextSummaries(sessionId)
        dao.deleteTaskNodes(sessionId)
        dao.deleteAuditLogs(sessionId)
        val graph = GraphStore(database)
        graph.clearSessionGraph(sessionId)
        if (target == null) {
            dao.deleteVectorizationTasksBySession(sessionId)
            dao.deleteVectorsBySession(sessionId)
            dao.deleteFileVersionsBySession(sessionId)
        } else {
            dao.deleteVectorizationTasks(sessionId, target.workspaceRootUuid)
            dao.deleteVectors(sessionId, target.fileUuids)
            dao.deleteDocumentTags(target.fileUuids)
            target.fileUuids.forEach { graph.clearGraphForDoc(it) }
            dao.deleteFileVersions(sessionId, target.workspaceRootUuid)
        }
        dao.invalidateKgJitCache()
        dao.deleteMessages(sessionId)
        target?.let { dao.deleteWorkspaceFiles(it.workspaceRootUuid) }
        clearResourceBindings(sessionId)
        return dao.deleteSession(sessionId) == 1
    }

    private suspend fun clearResourceBindings(sessionId: String) {
        database.executeBoundSql("DELETE FROM session_resource_bindings WHERE session_id = ?", arrayOf(sessionId))
    }

    private suspend fun validatePreparedJournal(target: SessionDeletionTarget, operationId: String) {
        val journal = database.workspaceMutationDao().get(operationId)
            ?: throw IllegalStateException("删除 journal 不存在")
        check(journal.state == WorkspaceMutationStage.PREPARED && journal.operationType == WorkspaceMutationType.DELETE) {
            "删除 journal 状态无效"
        }
        check(journal.workspaceRootUuid == target.workspaceRootUuid) { "删除 journal 工作区身份不匹配" }
        check(Sha256Utils.hash(journal.payload) == journal.payloadDigest) { "删除 journal 摘要不匹配" }
        val payload = when (val decoded = WorkspaceMutationPayloadCodec.decode(journal.payloadVersion, journal.payload)) {
            is WorkspaceMutationPayloadResult.Valid -> decoded.payload
            is WorkspaceMutationPayloadResult.Invalid -> error(decoded.error.message)
        }
        check(journal.operationId == operationId) { "删除 journal operationId 不匹配" }
        check(payload.targetRelativePath == expectedStageRelativePath(operationId)) {
            "删除 journal stage 目标与 operationId 不匹配"
        }
        check(payload.databaseTargetUuid == target.sessionId) { "删除 journal 会话身份不匹配" }
        check(payload.expectedSha256 == target.rootIdentity) { "删除 journal 根身份不匹配" }
        check(payload.sourceRelativePath == target.sourceRelativePath) { "删除 journal 根路径不匹配" }
        val session = database.sessionDao().getById(target.sessionId)
            ?: throw IllegalStateException("待删除会话不存在")
        check(session.workspaceRootUuid == target.workspaceRootUuid) { "会话工作区 UUID 已变化" }
        val workspaceDao = database.workspaceDao()
        val shared = workspaceDao.getByLocation("branch_shared", target.workspaceRootUuid)
        check(shared == null || workspaceDao.countSessionReferences(shared.id) == 0) { "工作区已由分支引用" }
        val declaredSessionPath = session.workspacePath?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException("会话工作区路径缺失")
        check(SessionWorkspaceRootPolicy.isSameLocation(File(declaredSessionPath).toPath(), target.physicalRoot)) {
            "会话工作区路径已变化"
        }
    }

    private fun expectedStageRelativePath(operationId: String): String =
        "${SESSION_DELETION_STAGING_DIRECTORY}/$operationId"
}
