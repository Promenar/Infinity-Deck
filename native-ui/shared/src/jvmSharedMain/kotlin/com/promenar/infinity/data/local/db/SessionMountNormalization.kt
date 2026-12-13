package com.promenar.infinity.data.local.db

import androidx.sqlite.SQLiteConnection
import java.util.UUID

/**
 * 挂载只属于会话，保留来源的只读标记。旧版全局挂载在打开数据库时分配给会话：
 * 不升 schema 版本，从旧备份恢复的全局行也会在下次打开时得到同样处理。
 */
internal fun normalizeSessionMounts(
    connection: SQLiteConnection,
    inWriteTransaction: (() -> Unit) -> Unit,
) {
    val pending = connection.queryForSingleLong(
        "SELECT EXISTS(SELECT 1 FROM external_mounts WHERE scope_key = '')",
    ) == 1L
    if (!pending) return
    inWriteTransaction {
        val sessions = connection.queryList("SELECT id FROM sessions ORDER BY id") { it.getText(0) }
        val globals = connection.queryList(
            "SELECT id, alias FROM external_mounts WHERE scope_key = '' ORDER BY created_at, id",
        ) { it.getText(0) to it.getText(1) }
        globals.forEach { (id, originalAlias) ->
            sessions.forEach { sessionId ->
                var alias = originalAlias
                var suffix = 2
                while (connection.queryForSingleLong("SELECT 1 FROM external_mounts WHERE scope_key = ? AND alias = ?", sessionId, alias) != null) {
                    alias = "$originalAlias-${suffix++}"
                }
                connection.execSql(
                    """INSERT INTO external_mounts
                        (id, alias, source_type, source_id, scope_key, read_only, created_at, unavailable_reason)
                        SELECT ?, ?, source_type, source_id, ?, read_only, created_at, unavailable_reason
                        FROM external_mounts WHERE id = ?""".trimIndent(),
                    UUID.randomUUID().toString(), alias, sessionId, id,
                )
            }
        }
        // 不依赖连接是否启用外键，显式清理被删除挂载的导入索引。
        connection.execSql("DELETE FROM external_snapshots WHERE mount_id IN (SELECT id FROM external_mounts WHERE scope_key = '')")
        connection.execSql("DELETE FROM external_mounts WHERE scope_key = ''")
    }
}
