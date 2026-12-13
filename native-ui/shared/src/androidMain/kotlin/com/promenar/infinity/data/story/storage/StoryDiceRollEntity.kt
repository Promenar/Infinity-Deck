package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.MessageEntity

@Entity(
    tableName = "story_dice_rolls",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["session_id", "id"],
            childColumns = ["session_id", "anchor_message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "anchor_message_id", "call_key"], unique = true),
        Index(value = ["participant_id"]),
    ],
)
data class StoryDiceRollEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "anchor_message_id")
    val anchorMessageId: String,
    @ColumnInfo(name = "call_key")
    val callKey: String,
    @ColumnInfo(name = "actor_kind")
    val actorKind: String,
    @ColumnInfo(name = "participant_id")
    val participantId: String? = null,
    @ColumnInfo(name = "input_json")
    val inputJson: String,
    @ColumnInfo(name = "result_json")
    val resultJson: String,
    @ColumnInfo(name = "visible_to_json")
    val visibleToJson: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
