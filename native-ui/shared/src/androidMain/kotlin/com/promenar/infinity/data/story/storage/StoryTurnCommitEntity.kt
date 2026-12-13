package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.MessageEntity

@Entity(
    tableName = "story_turn_commits",
    foreignKeys = [
        ForeignKey(
            entity = StoryRunEntity::class,
            parentColumns = ["id"],
            childColumns = ["run_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["session_id", "id"],
            childColumns = ["session_id", "message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["run_id", "step_index"], unique = true),
        Index(value = ["session_id", "message_id"]),
        Index(value = ["run_id"]),
    ],
)
data class StoryTurnCommitEntity(
    @PrimaryKey
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "run_id")
    val runId: String? = null,
    @ColumnInfo(name = "step_index")
    val stepIndex: Int? = null,
    @ColumnInfo(name = "speech_model_id")
    val speechModelId: String? = null,
    @ColumnInfo(name = "voice_id")
    val voiceId: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
