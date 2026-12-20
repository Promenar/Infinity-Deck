package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "story_scene_assets",
    foreignKeys = [
        ForeignKey(entity = LorebookEntity::class, parentColumns = ["id"],
            childColumns = ["linked_lorebook_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index(value = ["linked_lorebook_id"])],
)
data class StorySceneAssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val atmosphere: String = "",
    @ColumnInfo(name = "tags_json") val tagsJson: String = "[]",
    @ColumnInfo(name = "linked_lorebook_id") val linkedLorebookId: String? = null,
    @ColumnInfo(name = "manifest_json") val manifestJson: String = "{}",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
