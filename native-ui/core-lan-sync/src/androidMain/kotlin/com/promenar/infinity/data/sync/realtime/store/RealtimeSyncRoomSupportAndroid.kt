package com.promenar.infinity.data.sync.realtime.store

import android.database.Cursor
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery

actual suspend fun <T> RoomDatabase.runRealtimeSyncTransaction(block: suspend () -> T): T =
    withTransaction(block)

actual suspend fun <T> RoomDatabase.withRealtimeSyncReadSql(
    sql: String,
    args: Array<out Any?>,
    block: (SyncSqlReadRows) -> T,
): T = query(SimpleSQLiteQuery(sql, args)).use { cursor ->
    block(AndroidSyncSqlReadRows(cursor))
}

private class AndroidSyncSqlReadRows(private val cursor: Cursor) : SyncSqlReadRows {
    override fun step(): Boolean = cursor.moveToNext()
    override fun isNull(index: Int): Boolean = cursor.isNull(index)
    override fun getInt(index: Int): Int = cursor.getInt(index)
    override fun getLong(index: Int): Long = cursor.getLong(index)
    override fun getNullableString(index: Int): String? = cursor.getString(index)
    override fun getBlob(index: Int): ByteArray = cursor.getBlob(index)
}
