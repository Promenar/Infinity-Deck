package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.promenar.infinity.data.local.db.entity.MessageEntity

@Entity(
    tableName = "story_artifact_sources",
    primaryKeys = ["artifact_id", "message_id"],
    foreignKeys = [
        ForeignKey(
            entity = StoryArtifactEntity::class,
            parentColumns = ["id"],
            childColumns = ["artifact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["session_id", "id"],
            childColumns = ["session_id", "message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["artifact_id", "ordinal"], unique = true),
        Index(value = ["session_id", "message_id"]),
    ],
)
data class StoryArtifactSourceEntity(
    @ColumnInfo(name = "artifact_id")
    val artifactId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "message_id")
    val messageId: String,
    val ordinal: Int,
)
