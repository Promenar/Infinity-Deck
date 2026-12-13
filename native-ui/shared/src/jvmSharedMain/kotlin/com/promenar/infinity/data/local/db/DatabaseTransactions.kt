package com.promenar.infinity.data.local.db

import androidx.room.RoomDatabase

/** 在已有写事务中复用当前连接，异常或协程取消时由 Room 回滚。 */
internal expect suspend fun <R> RoomDatabase.runInDatabaseTransaction(block: suspend () -> R): R

internal expect suspend fun RoomDatabase.isInPlatformDatabaseTransaction(): Boolean
