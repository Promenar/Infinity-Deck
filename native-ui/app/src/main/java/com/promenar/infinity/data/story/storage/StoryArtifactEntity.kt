package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.MessageEntity

@Entity(
    tableName = "story_artifacts",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["session_id", "id"],
            childColumns = ["session_id", "anchor_message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "kind", "anchor_message_id", "scope_key", "item_key"], unique = true),
        Index(value = ["session_id", "kind", "created_at", "id"]),
    ],
)
data class StoryArtifactEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "anchor_message_id")
    val anchorMessageId: String,
    val kind: String,
    @ColumnInfo(name = "scope_key")
    val scopeKey: String,
    @ColumnInfo(name = "item_key")
    val itemKey: String,
    @ColumnInfo(name = "visible_to_json")
    val visibleToJson: String? = null,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    val embedding: ByteArray? = null,
    @ColumnInfo(name = "embedding_model_key")
    val embeddingModelKey: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
