package com.promenar.infinity.data.local.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.SupportSQLiteConnection

internal fun normalizeSessionMounts(db: SupportSQLiteDatabase) {
    normalizeSessionMounts(SupportSQLiteConnection(db)) { normalize ->
        db.beginTransaction()
        try {
            normalize()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

/** 规整失败后继续打开数据库，后续打开时重试。 */
internal class SessionMountNormalizationCallback(
    private val onFailure: (Throwable) -> Unit,
) : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        runCatching { normalizeSessionMounts(db) }.onFailure(onFailure)
    }
}
