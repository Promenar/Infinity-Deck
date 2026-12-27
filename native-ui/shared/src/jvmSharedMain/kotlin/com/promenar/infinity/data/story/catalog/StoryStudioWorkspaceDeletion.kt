package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.session.NoOpSessionDeletionBarrier
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.SessionDeletionBarrier
import com.promenar.infinity.data.session.SessionDeletionCoordinator
import com.promenar.infinity.data.session.SessionDeletionResult
import com.promenar.infinity.data.session.SessionDeletionTarget
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.session.SessionWorkspaceMutationJournal
import com.promenar.infinity.data.session.StagedSessionWorkspaceMutation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

/** 画室与普通会话复用同一个删除协调器，数据库提交点由房间管理器提供。 */
class StoryStudioWorkspaceDeletion(
    private val db: InfinityDatabase,
    private val resolver: RoomSessionDeletionTargetResolver,
    private val journal: SessionWorkspaceMutationJournal,
    private val gate: SessionExecutionGate,
    private val recoverSessionDeletion: suspend (String) -> Unit = {},
    private val isDatabaseOnlySession: suspend (String) -> Boolean = { id ->
        db.sessionDao().getById(id)?.let { isStudioDatabaseOnly(db, it) } ?: true
    },
    private val cancelAndJoinGeneration: suspend (String) -> Unit = {},
    private val recoverFileMutations: suspend (SessionDeletionTarget) -> Unit = {},
    private val closePendingExecution: suspend (String) -> Unit = {},
    private val acquireVectorBarrier: suspend (SessionDeletionTarget) -> SessionDeletionBarrier = { NoOpSessionDeletionBarrier },
    private val acquireDatabaseOnlyVectorBarrier: suspend (String) -> SessionDeletionBarrier = { NoOpSessionDeletionBarrier },
    private val afterDatabaseCommit: suspend (SessionDeletionTarget) -> Unit = {},
    private val cleanupSessionData: suspend (String) -> Unit = {},
    private val resumeScheduling: suspend (String) -> Unit = {},
    private val prepareDatabaseOnlyDeletion: suspend (String) -> Unit = {},
    private val withWritableOperation: suspend (suspend () -> Int) -> Int = { it() },
) {
    internal suspend fun delete(
        studioSessionId: String, commit: suspend (SessionDeletionTarget?, String?) -> Int,
    ): Int = withContext(Dispatchers.IO) {
        var deletedRooms = 0
        val coordinator = SessionDeletionCoordinator(
            gate = gate,
            recoverSessionDeletion = recoverSessionDeletion,
            resolveTarget = { id ->
                resolver.resolve(id)?.also { verifyExclusiveStudioRoot(db, it) }
            },
            isDatabaseOnlySession = isDatabaseOnlySession,
            deleteDatabaseOnly = { id ->
                check(id == studioSessionId)
                deletedRooms = commit(null, null)
                deletedRooms > 0
            },
            cancelAndJoinGeneration = cancelAndJoinGeneration,
            recoverFileMutations = recoverFileMutations,
            closePendingExecution = closePendingExecution,
            acquireVectorBarrier = acquireVectorBarrier,
            acquireDatabaseOnlyVectorBarrier = acquireDatabaseOnlyVectorBarrier,
            journal = object : SessionWorkspaceMutationJournal by journal {
                override suspend fun stage(target: SessionDeletionTarget): StagedSessionWorkspaceMutation {
                    try {
                        return journal.stage(target)
                    } catch (failure: Throwable) {
                        // stage 可能已写入 PREPARED，仍在删除锁内按持久记录恢复。
                        runCatching { recoverSessionDeletion(target.sessionId) }
                            .exceptionOrNull()?.takeIf { it !== failure }?.let(failure::addSuppressed)
                        throw failure
                    }
                }
            },
            deleteDatabase = { target, operationId -> deletedRooms = commit(target, operationId) },
            afterDatabaseCommit = afterDatabaseCommit,
            cleanupSessionData = cleanupSessionData,
        )
        withWritableOperation {
            val result = runCatching {
                when (val result = coordinator.delete(studioSessionId)) {
                    is SessionDeletionResult.Failed -> throw result.error.cause
                    else -> check(deletedRooms > 0) { "画室会话或房间绑定已变化，请重试删除" }
                }
                deletedRooms
            }
            val scheduling = withContext(NonCancellable) { runCatching { resumeScheduling(studioSessionId) } }
            result.exceptionOrNull()?.let { failure ->
                scheduling.exceptionOrNull()?.takeIf { it !== failure }?.let(failure::addSuppressed)
                throw failure
            }
            scheduling.getOrThrow()
            result.getOrThrow()
        }
    }

    /** 在房间与画室的同一个写事务中复查仅数据库分支。 */
    internal suspend fun prepareDatabaseOnly(sessionId: String) {
        check(isDatabaseOnlySession(sessionId)) { "画室已创建私有工作区，请重试删除" }
        prepareDatabaseOnlyDeletion(sessionId)
    }
}

/** 缺少根记录或目录的旧会话与共享根只删除会话数据库记录。 */
internal suspend fun isStudioDatabaseOnly(db: InfinityDatabase, studio: SessionEntity): Boolean {
    val root = studio.workspaceRootUuid?.takeIf(String::isNotBlank) ?: return true
    val path = studio.workspacePath?.takeIf(String::isNotBlank)?.let(::File) ?: return true
    val shared = db.workspaceDao().getByLocation("branch_shared", root)
    if (shared != null && db.workspaceDao().countSessionReferences(shared.id) > 0) return true
    return !path.exists() || !path.isDirectory ||
        db.fileEntryDao().getAnyStateByUuidForLifecycle(root, root) == null
}

/** 额外核对旧路径别名与解绑共享分支根，避免不同根 UUID 或旧路径指向同一物理目录时漏检。 */
internal suspend fun verifyExclusiveStudioRoot(db: InfinityDatabase, target: SessionDeletionTarget) {
    val files = db.fileEntryDao()
    check(files.countOtherSessionsForRoot(target.workspaceRootUuid, target.sessionId) == 0 &&
        files.countOtherSessionsForPhysicalRoot(target.physicalRoot.toString(), target.sessionId) == 0) {
        "画室工作区绑定已变化，请重试删除"
    }
    val otherSessions = db.sessionDao().getAllForBackup().filter { it.id != target.sessionId }
    val otherRootIds = otherSessions.mapNotNullTo(hashSetOf()) { it.workspaceRootUuid }
    db.withReadSql(
        "SELECT w.location FROM workspaces w WHERE w.kind = 'branch_shared' AND EXISTS (SELECT 1 FROM sessions s WHERE s.workspace_id = w.id AND s.id != ?)",
        arrayOf(target.sessionId),
    ) { rows ->
        while (rows.step()) {
            rows.getNullableString(0)?.takeIf(String::isNotBlank)?.let(otherRootIds::add)
        }
    }
    check(otherSessions.none { row ->
        val rawPath = row.workspacePath?.takeIf(String::isNotBlank) ?: return@none false
        runCatching { File(rawPath).canonicalFile.toPath().normalize() == target.physicalRoot }.getOrDefault(false)
    }) { "画室工作区正被其他会话使用，请重试删除" }
    check(files.getAllWorkspaceRootsForMaintenance().none { root ->
        root.uuid in otherRootIds && File(root.physicalRootPath).canonicalFile.toPath().normalize() == target.physicalRoot
    }) { "画室工作区正被其他会话使用，请重试删除" }
}
