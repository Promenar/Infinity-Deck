package com.promenar.infinity.data.local.db

import androidx.room.RoomDatabase
import androidx.room.withTransaction

internal actual suspend fun <R> RoomDatabase.runInDatabaseTransaction(block: suspend () -> R): R =
    withTransaction(block)

internal actual suspend fun RoomDatabase.isInPlatformDatabaseTransaction(): Boolean = inTransaction()
