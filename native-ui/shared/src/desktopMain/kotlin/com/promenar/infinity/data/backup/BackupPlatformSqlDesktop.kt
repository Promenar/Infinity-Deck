package com.promenar.infinity.data.backup

import androidx.room.useWriterConnection
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.bindBackupSqlArguments

internal actual suspend fun InfinityDatabase.insertBackupRow(
    table: String,
    values: Map<String, Any?>,
    ignoreConflicts: Boolean,
): Boolean {
    val columns = values.keys.joinToString(", ") { "`$it`" }
    val parameters = values.keys.joinToString(", ") { "?" }
    val insert = if (ignoreConflicts) "INSERT OR IGNORE" else "INSERT"
    val args = values.values.toTypedArray()
    return useWriterConnection { connection ->
        connection.usePrepared("$insert INTO `$table` ($columns) VALUES ($parameters)") { statement ->
            statement.bindBackupSqlArguments(args)
            statement.step()
        }
        if (!ignoreConflicts) true else connection.usePrepared("SELECT changes()") { statement ->
            statement.step() && statement.getInt(0) == 1
        }
    }
}

internal actual fun platformProxyBackupValidator(): ((ByteArray) -> Unit)? = null
