package com.promenar.infinity.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

internal expect fun sqlMigration(
    startVersion: Int,
    endVersion: Int,
    migrateConnection: (SQLiteConnection) -> Unit,
): Migration

internal fun SQLiteConnection.execSql(sql: String) {
    prepare(sql).use { it.step() }
}

internal fun SQLiteConnection.execSql(sql: String, vararg args: Any?) {
    prepare(sql).use { statement ->
        statement.bindArguments(args)
        statement.step()
    }
}

internal fun SQLiteConnection.queryForSingleString(sql: String, vararg args: Any?): String? =
    prepare(sql).use { statement ->
        statement.bindArguments(args)
        if (statement.step() && !statement.isNull(0)) statement.getText(0) else null
    }

internal fun SQLiteConnection.queryForSingleLong(sql: String, vararg args: Any?): Long? =
    prepare(sql).use { statement ->
        statement.bindArguments(args)
        if (statement.step() && !statement.isNull(0)) statement.getLong(0) else null
    }

internal fun <T> SQLiteConnection.queryList(
    sql: String,
    vararg args: Any?,
    mapper: (SQLiteStatement) -> T,
): List<T> = buildList {
    forEachSqlRow(sql, *args) { add(mapper(it)) }
}

internal fun SQLiteConnection.forEachSqlRow(
    sql: String,
    vararg args: Any?,
    consume: (SQLiteStatement) -> Unit,
) {
    prepare(sql).use { statement ->
        statement.bindArguments(args)
        while (statement.step()) consume(statement)
    }
}

internal fun SQLiteConnection.tableExists(table: String): Boolean =
    queryForSingleLong("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", table) != null

internal fun SQLiteConnection.columnExists(table: String, column: String): Boolean =
    queryForSingleLong("SELECT 1 FROM pragma_table_info(?) WHERE name = ?", table, column) != null

private fun SQLiteStatement.bindArguments(args: Array<out Any?>) {
    args.forEachIndexed { offset, value ->
        val index = offset + 1
        when (value) {
            null -> bindNull(index)
            is String -> bindText(index, value)
            is Long -> bindLong(index, value)
            is Int -> bindLong(index, value.toLong())
            is Double -> bindDouble(index, value)
            is ByteArray -> bindBlob(index, value)
            else -> error("不支持的 SQLite 参数类型：${value::class.simpleName}")
        }
    }
}
