package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lorebook_entries",
    foreignKeys = [
        ForeignKey(
            entity = LorebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["lorebook_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["lorebook_id", "enabled", "priority", "insertion_order", "id"]),
    ],
)
data class LorebookEntryEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "lorebook_id")
    val lorebookId: String,
    val name: String,
    val content: String,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val constant: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val selective: Boolean = false,
    @ColumnInfo(name = "secondary_logic", defaultValue = "'AND_ANY'")
    val secondaryLogic: String = "AND_ANY",
    @ColumnInfo(name = "primary_keys_json")
    val primaryKeysJson: String = "[]",
    @ColumnInfo(name = "secondary_keys_json")
    val secondaryKeysJson: String = "[]",
    @ColumnInfo(name = "match_options_json")
    val matchOptionsJson: String = "{}",
    @ColumnInfo(name = "scan_depth")
    val scanDepth: Int? = null,
    @ColumnInfo(defaultValue = "0")
    val priority: Int = 0,
    @ColumnInfo(name = "insertion_order", defaultValue = "0")
    val insertionOrder: Int = 0,
    @ColumnInfo(name = "insertion_position", defaultValue = "'BEFORE_HISTORY'")
    val insertionPosition: String = "BEFORE_HISTORY",
    @ColumnInfo(name = "visible_roles_json")
    val visibleRolesJson: String? = null,
    @ColumnInfo(name = "raw_extensions_json")
    val rawExtensionsJson: String = "{}",
    @ColumnInfo(name = "raw_spec_json")
    val rawSpecJson: String = "{}",
)
