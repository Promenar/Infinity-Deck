package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.MessageEntity

@Entity(
    tableName = "story_state_board_versions",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["session_id", "id"],
            childColumns = ["session_id", "anchor_message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "anchor_message_id"], unique = true),
    ],
)
data class StoryStateBoardVersionEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "anchor_message_id")
    val anchorMessageId: String,
    val source: String,
    @ColumnInfo(name = "snapshot_json")
    val snapshotJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
