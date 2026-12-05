package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity

@Entity(
    tableName = "session_participants",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CharacterCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["character_card_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AgentEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_agent_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["session_id", "presence", "sort_index", "id"]),
        Index(value = ["character_card_id"]),
        Index(value = ["source_agent_id"]),
    ],
)
data class SessionParticipantEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    val kind: String,
    @ColumnInfo(name = "character_card_id")
    val characterCardId: String? = null,
    @ColumnInfo(name = "source_agent_id")
    val sourceAgentId: String? = null,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "avatar_path")
    val avatarPath: String? = null,
    @ColumnInfo(name = "character_snapshot_json")
    val characterSnapshotJson: String,
    @ColumnInfo(name = "secret_notes")
    val secretNotes: String = "",
    @ColumnInfo(name = "prompt_override")
    val promptOverride: String? = null,
    @ColumnInfo(name = "model_id")
    val modelId: String? = null,
    @ColumnInfo(name = "sampling_json")
    val samplingJson: String? = null,
    @ColumnInfo(name = "speech_model_id")
    val speechModelId: String? = null,
    @ColumnInfo(name = "voice_id")
    val voiceId: String? = null,
    val presence: String = "PRESENT",
    @ColumnInfo(name = "sort_index")
    val sortIndex: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
