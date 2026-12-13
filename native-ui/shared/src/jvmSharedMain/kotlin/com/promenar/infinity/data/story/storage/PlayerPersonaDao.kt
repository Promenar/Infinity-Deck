package com.promenar.infinity.data.story.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PlayerPersonaDao {
    @Upsert
    protected abstract suspend fun upsert(persona: PlayerPersonaEntity)

    @Query("SELECT * FROM player_personas WHERE id = :id")
    abstract suspend fun getById(id: String): PlayerPersonaEntity?

    @Query("SELECT * FROM player_personas WHERE default_slot = 1")
    abstract suspend fun getDefault(): PlayerPersonaEntity?

    @Query("SELECT * FROM player_personas ORDER BY updated_at DESC, id")
    abstract suspend fun getAll(): List<PlayerPersonaEntity>

    @Query("SELECT * FROM player_personas ORDER BY updated_at DESC, id")
    abstract fun observeAll(): Flow<List<PlayerPersonaEntity>>

    @Query("UPDATE player_personas SET default_slot = NULL WHERE default_slot = 1 AND id != :id")
    protected abstract suspend fun clearOtherDefault(id: String)

    @Query("DELETE FROM player_personas WHERE id = :id")
    abstract suspend fun delete(id: String): Int

    @Transaction
    open suspend fun save(persona: PlayerPersonaEntity) {
        require(persona.defaultSlot == null || persona.defaultSlot == 1)
        if (persona.defaultSlot == 1) clearOtherDefault(persona.id)
        upsert(persona)
    }
}
