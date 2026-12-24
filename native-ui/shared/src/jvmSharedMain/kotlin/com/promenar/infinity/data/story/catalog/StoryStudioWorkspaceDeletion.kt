package com.promenar.infinity.data.story.catalog

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationStage
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.SessionDeletionTarget
import com.promenar.infinity.data.session.SessionWorkspaceMutationJournal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 平台复用会话删除的根身份验证和暂存日志。
 * withStudioDeletionAccess 负责恢复已有日志、停止画室任务并在回调期间持有会话独占权。
 */
class StoryStudioWorkspaceDeletion(
    private val db: InfinityDatabase,
    private val resolver: RoomSessionDeletionTargetResolver,
    private val journal: SessionWorkspaceMutationJournal,
    private val withStudioDeletionAccess: suspend (String, suspend () -> Int) -> Int,
) {
    internal suspend fun delete(
        studioSessionId: String, commit: suspend (SessionDeletionTarget, String) -> Int,
    ): Int = withStudioDeletionAccess(studioSessionId) {
        withContext(NonCancellable + Dispatchers.IO) {
            val target = requireNotNull(resolver.resolve(studioSessionId)) { "画室会话或工作区已变化" }
            val staged = journal.stage(target)
            val result = runCatching { commit(target, staged.operationId) }
            // 依据持久化阶段判断是否提交，也涵盖媒体回收失败或共享检查跳过联动。
            val cleanup = runCatching {
                when (db.workspaceMutationDao().get(staged.operationId)?.state) {
                    WorkspaceMutationStage.DB_COMMITTED -> journal.complete(staged)
                    WorkspaceMutationStage.PREPARED -> journal.rollback(staged)
                    else -> error("画室工作区删除记录丢失")
                }
            }
            result.exceptionOrNull()?.let { failure ->
                cleanup.exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
            cleanup.getOrThrow()
            result.getOrThrow()
        }
    }
}
