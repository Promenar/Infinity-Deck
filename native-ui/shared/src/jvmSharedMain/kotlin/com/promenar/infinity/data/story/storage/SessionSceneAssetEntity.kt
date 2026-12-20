package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_scene_assets",
    foreignKeys = [
        ForeignKey(entity = StoryRoomEntity::class, parentColumns = ["session_id"],
            childColumns = ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = StorySceneAssetEntity::class, parentColumns = ["id"],
            childColumns = ["source_scene_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index(value = ["session_id"]),
        Index(value = ["source_scene_id"]),
        Index(value = ["session_id", "sort_index"]),
    ],
)
data class SessionSceneAssetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "source_scene_id") val sourceSceneId: String? = null,
    val name: String,
    val description: String = "",
    val atmosphere: String = "",
    @ColumnInfo(name = "manifest_json") val manifestJson: String = "{}",
    @ColumnInfo(name = "sort_index") val sortIndex: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
