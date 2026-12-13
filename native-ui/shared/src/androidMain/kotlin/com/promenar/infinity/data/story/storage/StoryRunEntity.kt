package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "story_runs",
    foreignKeys = [
        ForeignKey(
            entity = StoryRoomEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "request_key"], unique = true),
        Index(value = ["active_slot"], unique = true),
        Index(value = ["session_id", "status", "updated_at"]),
    ],
)
data class StoryRunEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "request_key")
    val requestKey: String,
    @ColumnInfo(name = "request_json")
    val requestJson: String,
    val kind: String,
    val status: String,
    @ColumnInfo(name = "active_slot")
    val activeSlot: String? = null,
    @ColumnInfo(name = "owner_token")
    val ownerToken: String? = null,
    @ColumnInfo(defaultValue = "0")
    val fence: Long = 0,
    @ColumnInfo(name = "expected_head_revision")
    val expectedHeadRevision: Long,
    @ColumnInfo(name = "expected_policy_revision")
    val expectedPolicyRevision: Long,
    @ColumnInfo(name = "base_message_id")
    val baseMessageId: String? = null,
    @ColumnInfo(name = "target_message_id")
    val targetMessageId: String? = null,
    @ColumnInfo(name = "checkpoint_json")
    val checkpointJson: String,
    @ColumnInfo(name = "committed_steps", defaultValue = "0")
    val committedSteps: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
