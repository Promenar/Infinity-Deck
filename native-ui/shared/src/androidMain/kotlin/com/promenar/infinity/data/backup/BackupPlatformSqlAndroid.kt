package com.promenar.infinity.data.backup

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.promenar.infinity.data.local.db.InfinityDatabase

internal actual suspend fun InfinityDatabase.insertBackupRow(
    table: String,
    values: Map<String, Any?>,
    ignoreConflicts: Boolean,
): Boolean {
    val row = ContentValues(values.size)
    values.forEach { (column, value) ->
        when (value) {
            null -> row.putNull(column)
            is String -> row.put(column, value)
            is ByteArray -> row.put(column, value)
            is Long -> row.put(column, value)
            is Double -> row.put(column, value)
            else -> throw BackupValidationException("数据库字段类型无效")
        }
    }
    val conflict = if (ignoreConflicts) SQLiteDatabase.CONFLICT_IGNORE else SQLiteDatabase.CONFLICT_NONE
    return openHelper.writableDatabase.insert(table, conflict, row) != -1L
}

internal actual fun platformProxyBackupValidator(): ((ByteArray) -> Unit)? =
    { BuiltInProxyBackupBridge.validate(it) }
