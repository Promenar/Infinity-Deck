package com.promenar.infinity.data.story.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LorebookDao {
    @Upsert
    suspend fun save(lorebook: LorebookEntity)

    @Upsert
    suspend fun saveEntries(entries: List<LorebookEntryEntity>)

    @Query("SELECT * FROM lorebooks WHERE id = :id")
    suspend fun getById(id: String): LorebookEntity?

    @Query("SELECT * FROM lorebooks ORDER BY updated_at DESC, id")
    suspend fun getAll(): List<LorebookEntity>

    @Query("SELECT * FROM lorebooks ORDER BY updated_at DESC, id")
    fun observeAll(): Flow<List<LorebookEntity>>

    @Query("SELECT * FROM lorebook_entries WHERE lorebook_id = :lorebookId ORDER BY priority DESC, insertion_order, id")
    suspend fun getEntries(lorebookId: String): List<LorebookEntryEntity>

    @Query("SELECT * FROM lorebook_entries WHERE lorebook_id = :lorebookId AND enabled = 1 ORDER BY priority DESC, insertion_order, id")
    suspend fun getEnabledEntries(lorebookId: String): List<LorebookEntryEntity>

    @Query("DELETE FROM lorebook_entries WHERE lorebook_id = :lorebookId AND id = :id")
    suspend fun deleteEntry(lorebookId: String, id: String): Int

    @Query("DELETE FROM lorebooks WHERE id = :id")
    suspend fun delete(id: String): Int
}
