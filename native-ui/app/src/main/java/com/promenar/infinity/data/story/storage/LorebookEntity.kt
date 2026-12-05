package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lorebooks",
    indices = [
        Index(value = ["updated_at", "id"]),
    ],
)
data class LorebookEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "scan_depth", defaultValue = "20")
    val scanDepth: Int = 20,
    @ColumnInfo(name = "semantic_enabled", defaultValue = "0")
    val semanticEnabled: Boolean = false,
    @ColumnInfo(name = "semantic_token_budget", defaultValue = "0")
    val semanticTokenBudget: Int = 0,
    @ColumnInfo(name = "raw_extensions_json")
    val rawExtensionsJson: String = "{}",
    @ColumnInfo(name = "raw_spec_json")
    val rawSpecJson: String = "{}",
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
