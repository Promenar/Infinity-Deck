package com.promenar.infinity.data.local.db

import android.database.Cursor
import androidx.sqlite.db.SimpleSQLiteQuery

internal actual suspend fun <R> InfinityDatabase.withReadSql(
    sql: String,
    args: Array<out Any?>,
    block: (DatabaseReadRows) -> R,
): R = query(SimpleSQLiteQuery(sql, args)).use { block(AndroidReadRows(it)) }

private class AndroidReadRows(private val cursor: Cursor) : DatabaseReadRows {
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
