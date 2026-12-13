package com.promenar.infinity.data.backup

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql

internal actual suspend fun InfinityDatabase.insertBackupRow(
    table: String,
    values: Map<String, Any?>,
    ignoreConflicts: Boolean,
): Boolean {
    val columns = values.keys.joinToString(", ") { "`$it`" }
    val parameters = values.keys.joinToString(", ") { "?" }
    val insert = if (ignoreConflicts) "INSERT OR IGNORE" else "INSERT"
    executeBoundSql("$insert INTO `$table` ($columns) VALUES ($parameters)", values.values.toTypedArray())
    // 恢复调用方持有 Room 写事务，此处与上一条语句使用同一个连接。
    return !ignoreConflicts || withReadSql("SELECT changes()") { it.step() && it.getInt(0) == 1 }
}

internal actual fun platformProxyBackupValidator(): ((ByteArray) -> Unit)? = null
