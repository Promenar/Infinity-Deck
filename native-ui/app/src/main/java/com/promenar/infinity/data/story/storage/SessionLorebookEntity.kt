package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_lorebooks",
    foreignKeys = [
        ForeignKey(
            entity = StoryRoomEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = LorebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_lorebook_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["session_id", "sort_index", "id"]),
        Index(value = ["source_lorebook_id"]),
    ],
)
data class SessionLorebookEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "source_lorebook_id")
    val sourceLorebookId: String? = null,
    @ColumnInfo(name = "sort_index")
    val sortIndex: Int,
    @ColumnInfo(name = "binding_revision", defaultValue = "1")
    val bindingRevision: Long = 1,
    @ColumnInfo(name = "book_snapshot_json")
    val bookSnapshotJson: String,
    @ColumnInfo(name = "entry_acl_map_json")
    val entryAclMapJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
