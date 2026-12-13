package com.promenar.infinity.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface WorkspaceSeqDao {
    @Query("INSERT INTO workspace_seq(date_key, last_seq) VALUES(:dateKey, 1) ON CONFLICT(date_key) DO UPDATE SET last_seq = last_seq + 1")
    suspend fun upsertNextSeq(dateKey: String)

    @Query("SELECT last_seq FROM workspace_seq WHERE date_key = :dateKey")
    suspend fun getSeq(dateKey: String): Int?

    @Transaction
    suspend fun getNextSeqForDate(dateKey: String): Int {
        upsertNextSeq(dateKey)
        return getSeq(dateKey) ?: 1
    }
}
