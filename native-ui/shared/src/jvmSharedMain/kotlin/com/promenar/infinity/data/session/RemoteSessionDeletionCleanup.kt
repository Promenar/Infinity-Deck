package com.promenar.infinity.data.session

import com.promenar.infinity.data.files.ResourceFileOperations
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.domain.files.FileRef

/** 墓碑与收尾回执一起提交，宿主退出或清理失败后仍可重放。 */
internal class RemoteSessionDeletionCleanup(private val database: InfinityDatabase) {
    private val operations = ResourceFileOperations(database)

    suspend fun record(sessionId: String) {
        val recorded = database.withReadSql(
            "SELECT 1 FROM resource_file_ops WHERE op_type = ? AND session_id = ? LIMIT 1",
            arrayOf(TYPE, sessionId),
        ) { it.step() }
        if (recorded) return
        val scope = FileRef("session:$sessionId", "/")
        val receipt = operations.begin(TYPE, scope, scope, sessionId)
        operations.phase(receipt, "committed")
    }

    suspend fun resume(cleanup: suspend (String) -> Unit) {
        for (receipt in operations.pending().filter { it.type == TYPE }) {
            check(receipt.phase == "committed") { "远端会话删除收尾回执阶段无效" }
            val sessionId = checkNotNull(receipt.sessionId)
            if (!database.sessionDao().existsById(sessionId)) cleanup(sessionId)
            operations.finish(receipt.id)
        }
    }

    /** 正常路径下本机收尾全部完成后核销对应回执，避免残留 pending 记录触发重复清理。 */
    suspend fun complete(sessionId: String) {
        for (receipt in operations.pending().filter { it.type == TYPE && it.sessionId == sessionId }) {
            operations.finish(receipt.id)
        }
    }

    private companion object {
        const val TYPE = "remote_session_cleanup"
    }
}
