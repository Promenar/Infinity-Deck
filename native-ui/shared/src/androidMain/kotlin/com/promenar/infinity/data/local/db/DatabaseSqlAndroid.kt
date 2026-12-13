package com.promenar.infinity.data.local.db

import com.promenar.infinity.data.backup.BackupSqlType
import android.database.Cursor
import androidx.sqlite.db.SimpleSQLiteQuery

internal actual suspend fun <R> InfinityDatabase.withReadSql(
    sql: String,
    args: Array<out Any?>,
    block: (DatabaseReadRows) -> R,
): R = query(SimpleSQLiteQuery(sql, args)).use { block(AndroidReadRows(it)) }

private class AndroidReadRows(private val cursor: Cursor) : DatabaseReadRows {
    override val columnNames: List<String> get() = cursor.columnNames.toList()
    override fun getBlob(index: Int): ByteArray = cursor.getBlob(index)
    override fun columnType(index: Int): BackupSqlType = when (cursor.getType(index)) {
        Cursor.FIELD_TYPE_NULL -> BackupSqlType.NULL
        Cursor.FIELD_TYPE_INTEGER -> BackupSqlType.INTEGER
        Cursor.FIELD_TYPE_FLOAT -> BackupSqlType.FLOAT
        Cursor.FIELD_TYPE_STRING -> BackupSqlType.STRING
        Cursor.FIELD_TYPE_BLOB -> BackupSqlType.BLOB
        else -> error("未知的 SQLite 列类型")
    }
    override val columnCount: Int get() = cursor.columnCount
    override fun columnIndex(name: String): Int = cursor.getColumnIndexOrThrow(name)
    override fun step(): Boolean = cursor.moveToNext()
    override fun isNull(index: Int): Boolean = cursor.isNull(index)
    override fun getNullableString(index: Int): String? = cursor.getString(index)
    override fun getInt(index: Int): Int = cursor.getInt(index)
    override fun getLong(index: Int): Long = cursor.getLong(index)
    override fun getDouble(index: Int): Double = cursor.getDouble(index)
}

internal actual suspend fun InfinityDatabase.executeBoundSql(sql: String, args: Array<out Any?>) {
    openHelper.writableDatabase.execSQL(sql, args)
}
