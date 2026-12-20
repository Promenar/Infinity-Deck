package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.promenar.infinity.data.local.db.entity.SessionEntity

@Entity(
    tableName = "story_rooms",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PlayerPersonaEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_player_persona_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["source_player_persona_id"]),
        Index(value = ["active_head_message_id"]),
        Index(value = ["studio_session_id"]),
        Index(value = ["active_scene_binding_id"]),
    ],
)
data class StoryRoomEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "source_player_persona_id")
    val sourcePlayerPersonaId: String? = null,
    @ColumnInfo(name = "player_avatar_path")
    val playerAvatarPath: String? = null,
    @ColumnInfo(name = "player_snapshot_json")
    val playerSnapshotJson: String,
    @ColumnInfo(name = "perspective_mode")
    val perspectiveMode: String,
    @ColumnInfo(name = "spoiler_locked", defaultValue = "0")
    val spoilerLocked: Boolean = false,
    @ColumnInfo(name = "concluded_at")
    val concludedAt: Long? = null,
    @ColumnInfo(name = "unlocked_at")
    val unlockedAt: Long? = null,
    @ColumnInfo(name = "scheduling_mode")
    val schedulingMode: String,
    @ColumnInfo(name = "max_auto_replies", defaultValue = "3")
    val maxAutoReplies: Int = 3,
    @ColumnInfo(name = "allow_backstage_actions", defaultValue = "0")
    val allowBackstageActions: Boolean = false,
    @ColumnInfo(name = "allow_self_state_write", defaultValue = "0")
    val allowSelfStateWrite: Boolean = false,
    @ColumnInfo(name = "active_head_message_id")
    val activeHeadMessageId: String? = null,
    @ColumnInfo(name = "head_revision", defaultValue = "0")
    val headRevision: Long = 0,
    @ColumnInfo(name = "policy_revision", defaultValue = "0")
    val policyRevision: Long = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "studio_session_id") val studioSessionId: String? = null,
    @ColumnInfo(name = "active_scene_binding_id") val activeSceneBindingId: String? = null,
)
