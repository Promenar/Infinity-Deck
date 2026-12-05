package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "player_personas",
    indices = [
        Index(value = ["default_slot"], unique = true),
    ],
)
data class PlayerPersonaEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String? = null,
    val description: String = "",
    @ColumnInfo(name = "secret_notes")
    val secretNotes: String = "",
    @ColumnInfo(name = "default_slot")
    val defaultSlot: Int? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
