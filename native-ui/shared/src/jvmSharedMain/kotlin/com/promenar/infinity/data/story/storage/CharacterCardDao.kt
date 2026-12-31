package com.promenar.infinity.data.story.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CharacterCardDao {
    @Upsert
    suspend fun save(card: CharacterCardEntity)

    @Query("SELECT * FROM character_cards WHERE id = :id")
    suspend fun getById(id: String): CharacterCardEntity?

    @Query("SELECT * FROM character_cards WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<CharacterCardEntity>

    @Query("SELECT * FROM character_cards ORDER BY updated_at DESC, id")
    suspend fun getAll(): List<CharacterCardEntity>

    @Query("SELECT * FROM character_cards ORDER BY updated_at DESC, id")
    fun observeAll(): Flow<List<CharacterCardEntity>>

    @Query("DELETE FROM character_cards WHERE id = :id")
    suspend fun delete(id: String): Int
}
