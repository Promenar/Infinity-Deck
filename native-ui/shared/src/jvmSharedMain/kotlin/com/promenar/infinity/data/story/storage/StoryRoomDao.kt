package com.promenar.infinity.data.story.storage

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.THEATER_SESSION_MODE
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class StoryRoomDao {
    @Insert
    protected abstract suspend fun insertSession(session: SessionEntity)

    @Insert
    protected abstract suspend fun insertRoom(room: StoryRoomEntity)

    @Update
    protected abstract suspend fun updateRoomRow(room: StoryRoomEntity): Int

    @Query("SELECT * FROM story_rooms WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    abstract suspend fun getRoom(sessionId: String): StoryRoomEntity?

    @Query("SELECT * FROM story_rooms WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    abstract fun observeRoom(sessionId: String): Flow<StoryRoomEntity?>

    @Query("SELECT * FROM sessions WHERE id = :sessionId AND id IN ($STORY_ROOM_SESSION_IDS)")
    abstract suspend fun getSession(sessionId: String): SessionEntity?

    @Query("SELECT DISTINCT studio_session_id FROM story_rooms WHERE studio_session_id IS NOT NULL ORDER BY studio_session_id")
    abstract fun observeBoundStudioSessionIds(): Flow<List<String>>

    @Query("SELECT * FROM story_rooms WHERE studio_session_id = :studioSessionId")
    abstract suspend fun listRoomsByStudioSessionId(studioSessionId: String): List<StoryRoomEntity>

    @Query("UPDATE story_rooms SET studio_session_id = :studioSessionId, updated_at = :updatedAt WHERE session_id = :sessionId")
    abstract suspend fun updateStudioSessionId(sessionId: String, studioSessionId: String?, updatedAt: Long): Int

    @Query("UPDATE story_rooms SET active_scene_binding_id = :activeSceneBindingId, updated_at = :updatedAt WHERE session_id = :sessionId")
    abstract suspend fun updateActiveSceneBindingId(sessionId: String, activeSceneBindingId: String?, updatedAt: Long): Int

    @Query("UPDATE story_rooms SET studio_session_id = NULL, updated_at = :updatedAt WHERE studio_session_id = :studioSessionId")
    abstract suspend fun clearStudioSessionId(studioSessionId: String, updatedAt: Long): Int

    @Query("SELECT * FROM story_rooms WHERE session_id IN ($STORY_ROOM_SESSION_IDS)")
    abstract fun observeRooms(): Flow<List<StoryRoomEntity>>

    @Query("""SELECT * FROM sessions WHERE session_mode = 'theater' AND id IN ($STORY_ROOM_SESSION_IDS)
        ORDER BY updated_at DESC, created_at DESC""")
    abstract fun observeTheaterSessions(): Flow<List<SessionEntity>>

    @Query("""SELECT * FROM sessions WHERE session_mode = 'theater' AND id IN ($STORY_ROOM_SESSION_IDS)
        ORDER BY updated_at DESC, created_at DESC""")
    abstract suspend fun listTheaterSessions(): List<SessionEntity>

    @Query("""UPDATE sessions SET last_message = :lastMessage, updated_at = :updatedAt
        WHERE id = :sessionId AND id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun updateSessionSummary(sessionId: String, lastMessage: String?, updatedAt: Long): Int

    @Query("""UPDATE sessions SET model_id = :modelId, updated_at = :updatedAt
        WHERE id = :sessionId AND id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun updateSessionModel(sessionId: String, modelId: String?, updatedAt: Long): Int

    @Query("""UPDATE sessions SET draft = :draft
        WHERE id = :sessionId AND id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun updateSessionDraft(sessionId: String, draft: String?): Int

    @Transaction
    open suspend fun createRoom(session: SessionEntity, room: StoryRoomEntity) {
        require(session.id == room.sessionId && room.activeHeadMessageId == null)
        validateRoomPolicy(room)
        insertSession(session.copy(agentId = THEATER_SENTINEL_AGENT_ID, sessionMode = THEATER_SESSION_MODE))
        insertRoom(room)
    }

    @Transaction
    open suspend fun updateRoom(room: StoryRoomEntity): Int {
        if (getSession(room.sessionId) == null) return 0
        validateRoomPolicy(room)
        require(room.activeHeadMessageId == null || getMessage(room.sessionId, room.activeHeadMessageId) != null) {
            "活动消息必须属于当前剧场房间"
        }
        return updateRoomRow(room)
    }

    private fun validateRoomPolicy(room: StoryRoomEntity) {
        require(room.perspectiveMode in setOf("DIRECTOR", "PLAYER"))
        require(room.schedulingMode in setOf("MANUAL", "ROUND_ROBIN", "NATURAL", "GM_LED"))
    }

    @Query("UPDATE sessions SET parent_session_id = NULL, parent_session_deleted = 1 WHERE parent_session_id = :sessionId")
    protected abstract suspend fun detachBranches(sessionId: String)

    @Query("DELETE FROM sessions WHERE id = :sessionId AND session_mode = 'theater' AND EXISTS (SELECT 1 FROM story_rooms WHERE session_id = :sessionId)")
    protected abstract suspend fun deleteRoomSession(sessionId: String): Int

    @Transaction
    open suspend fun deleteRoom(sessionId: String): Int {
        if (getSession(sessionId) == null) return 0
        detachBranches(sessionId)
        return deleteRoomSession(sessionId)
    }

    @Upsert
    protected abstract suspend fun upsertParticipant(participant: SessionParticipantEntity)

    @Query("SELECT * FROM session_participants WHERE id = :id")
    protected abstract suspend fun findParticipant(id: String): SessionParticipantEntity?

    @Query("SELECT * FROM session_participants WHERE session_id = :sessionId ORDER BY sort_index, id")
    abstract suspend fun getParticipants(sessionId: String): List<SessionParticipantEntity>

    @Query("SELECT avatar_path FROM session_participants WHERE avatar_path IS NOT NULL")
    abstract suspend fun getParticipantAvatarPaths(): List<String>

    @Query("SELECT player_avatar_path FROM story_rooms WHERE player_avatar_path IS NOT NULL")
    abstract suspend fun getPlayerAvatarPaths(): List<String>

    @Query("""UPDATE session_participants SET avatar_path = :nextPath, updated_at = :updatedAt
        WHERE character_card_id = :cardId AND kind != 'GM'
          AND session_id IN ($STORY_ROOM_SESSION_IDS)
          AND (:excludeParticipantId IS NULL OR id != :excludeParticipantId)
          AND ((:previousPath IS NULL AND avatar_path IS NULL) OR avatar_path = :previousPath)""")
    abstract suspend fun syncCharacterAvatar(
        cardId: String, previousPath: String?, nextPath: String?, updatedAt: Long, excludeParticipantId: String?,
    )

    @Query("""SELECT * FROM session_participants WHERE character_card_id = :cardId AND kind != 'GM'
        AND session_id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun getCharacterPortraitParticipants(cardId: String): List<SessionParticipantEntity>

    @Query("""SELECT * FROM session_participants WHERE character_card_id IS NOT NULL AND kind != 'GM'
        AND session_id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun getLinkedPortraitParticipants(): List<SessionParticipantEntity>

    @Query("""UPDATE session_participants SET character_snapshot_json = :snapshotJson, updated_at = :updatedAt
        WHERE id = :participantId AND kind != 'GM' AND session_id IN ($STORY_ROOM_SESSION_IDS)""")
    abstract suspend fun updateParticipantPortraitSnapshot(participantId: String, snapshotJson: String, updatedAt: Long): Int

    @Query("""UPDATE story_rooms SET player_avatar_path = :nextPath, updated_at = :updatedAt
        WHERE source_player_persona_id = :personaId
          AND session_id IN ($STORY_ROOM_SESSION_IDS)
          AND ((:previousPath IS NULL AND player_avatar_path IS NULL) OR player_avatar_path = :previousPath)""")
    abstract suspend fun syncPlayerAvatar(personaId: String, previousPath: String?, nextPath: String?, updatedAt: Long)

    @Query("SELECT character_snapshot_json FROM session_participants")
    abstract suspend fun getAllParticipantSnapshots(): List<String>

    @Query("SELECT * FROM session_participants WHERE session_id = :sessionId AND presence = 'PRESENT' ORDER BY sort_index, id")
    abstract suspend fun getPresentParticipants(sessionId: String): List<SessionParticipantEntity>

    @Query("SELECT * FROM session_participants WHERE session_id = :sessionId ORDER BY sort_index, id")
    abstract fun observeParticipants(sessionId: String): Flow<List<SessionParticipantEntity>>

    /** 离席通过 ABSENT 表示，历史消息及可见范围继续引用原席位。 */
    @Transaction
    open suspend fun saveParticipant(participant: SessionParticipantEntity) {
        require(getSession(participant.sessionId) != null)
        require(StoryVisibilityCodec.isParticipantId(participant.id))
        require(participant.kind in setOf("GM", "CHARACTER"))
        require(participant.presence in setOf("PRESENT", "ABSENT"))
        val existing = findParticipant(participant.id)
        require(existing == null || (existing.sessionId == participant.sessionId && existing.kind == participant.kind)) {
            "席位所属房间与类型不可变更"
        }
        upsertParticipant(participant)
    }

    @Insert
    protected abstract suspend fun insertMessageRow(message: MessageEntity)

    @Query("SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS) AND id = :id")
    abstract suspend fun getMessage(sessionId: String, id: String): MessageEntity?

    /** 单次轻量查询会话内消息父子链，配合 Kotlin 内存校验与分批回表彻底消除 N+1 逐条查库。 */
    @Query("SELECT id, parent_message_id FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    abstract suspend fun getMessageParentLinks(sessionId: String): List<StoryMessageParentLink>

    @Query("SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS) AND id IN (:ids)")
    abstract suspend fun getMessagesByIds(sessionId: String, ids: List<String>): List<MessageEntity>

    /** 读取原始存储行。展示或提供给模型前须按观看主体执行可见性策略。 */
    @Query("SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS) ORDER BY created_at, rowid")
    abstract suspend fun getMessages(sessionId: String): List<MessageEntity>

    /** 用插入顺序比较并行状态尾部，避免时间相同或时钟回拨影响结果。 */
    @Query("SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS) ORDER BY rowid")
    abstract suspend fun getMessagesInInsertionOrder(sessionId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS) ORDER BY created_at, rowid")
    abstract fun observeMessages(sessionId: String): Flow<List<MessageEntity>>

    @Query("""SELECT * FROM messages WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS)
        AND ((:parentMessageId IS NULL AND parent_message_id IS NULL) OR parent_message_id = :parentMessageId)
        ORDER BY created_at, rowid""")
    abstract suspend fun getChildrenMessages(sessionId: String, parentMessageId: String?): List<MessageEntity>

    @Transaction
    open suspend fun insertMessage(message: MessageEntity) {
        require(getSession(message.sessionId) != null)
        val participants = getParticipants(message.sessionId).associateBy { it.id }
        validateStoryAuthor(message.storyAuthorKind, message.storyParticipantId, participants[message.storyParticipantId]?.kind)
        StoryVisibilityCodec.decode(message.visibleToJson, participants.keys)
        insertMessageRow(message)
    }

    @Query("""
        WITH RECURSIVE subtree(id) AS (
            SELECT id FROM messages WHERE session_id = :sessionId AND id = :rootId
            UNION
            SELECT m.id FROM messages m JOIN subtree s ON m.parent_message_id = s.id
            WHERE m.session_id = :sessionId
        )
        SELECT id FROM subtree
    """)
    internal abstract suspend fun getSubtreeIds(sessionId: String, rootId: String): List<String>

    @Query("DELETE FROM messages WHERE session_id = :sessionId AND id = :id AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    protected abstract suspend fun deleteMessageRow(sessionId: String, id: String): Int

    @Query("""UPDATE story_rooms SET active_head_message_id = NULL, head_revision = head_revision + 1
        WHERE session_id = :sessionId AND active_head_message_id IS NOT NULL
        AND NOT EXISTS (SELECT 1 FROM messages m WHERE m.session_id = :sessionId AND m.id = story_rooms.active_head_message_id)""")
    protected abstract suspend fun clearDeletedHead(sessionId: String)

    @Transaction
    open suspend fun deleteMessage(sessionId: String, id: String): Int {
        val deleted = deleteMessageRow(sessionId, id)
        if (deleted > 0) clearDeletedHead(sessionId)
        return deleted
    }

    @Upsert
    protected abstract suspend fun upsertLorebookBinding(binding: SessionLorebookEntity)

    @Query("SELECT * FROM session_lorebooks WHERE id = :id")
    protected abstract suspend fun findLorebookBinding(id: String): SessionLorebookEntity?

    @Transaction
    open suspend fun saveLorebookBinding(binding: SessionLorebookEntity) {
        val existing = findLorebookBinding(binding.id)
        require(existing == null || existing.sessionId == binding.sessionId) { "世界书绑定不可转移房间" }
        upsertLorebookBinding(binding)
    }

    @Query("SELECT * FROM session_lorebooks WHERE session_id = :sessionId ORDER BY sort_index, id")
    abstract suspend fun getLorebookBindings(sessionId: String): List<SessionLorebookEntity>

    @Query("SELECT * FROM session_lorebooks WHERE session_id = :sessionId ORDER BY sort_index, id")
    abstract fun observeLorebookBindings(sessionId: String): Flow<List<SessionLorebookEntity>>

    @Query("DELETE FROM session_lorebooks WHERE id = :id AND session_id = :sessionId")
    abstract suspend fun deleteLorebookBinding(sessionId: String, id: String): Int

    @Upsert
    abstract suspend fun saveLoreEmbeddings(rows: List<StoryLoreEmbeddingEntity>)

    @Query("""SELECT * FROM story_lore_embeddings
        WHERE binding_id = :bindingId AND binding_revision = :revision AND embedding_model_key = :modelKey ORDER BY entry_id""")
    abstract suspend fun getLoreEmbeddings(bindingId: String, revision: Long, modelKey: String): List<StoryLoreEmbeddingEntity>

    @Query("DELETE FROM story_lore_embeddings WHERE binding_id = :bindingId AND binding_revision != :revision")
    abstract suspend fun deleteOtherLoreEmbeddingRevisions(bindingId: String, revision: Long): Int

    @Query("DELETE FROM messages WHERE session_id = :sessionId AND id != :openingId AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    internal abstract suspend fun deleteMessagesExceptOpening(sessionId: String, openingId: String): Int

    @Query("DELETE FROM story_runs WHERE session_id = :sessionId AND session_id IN ($STORY_ROOM_SESSION_IDS)")
    internal abstract suspend fun deleteRoomRuns(sessionId: String): Int

    @Insert
    abstract suspend fun insertRun(run: StoryRunEntity)

    @Update
    abstract suspend fun updateRun(run: StoryRunEntity): Int

    @Query("SELECT * FROM story_runs WHERE active_slot IS NOT NULL")
    abstract suspend fun getActiveRuns(): List<StoryRunEntity>

    @Query("SELECT * FROM story_runs WHERE session_id = :sessionId ORDER BY created_at DESC, rowid DESC LIMIT 1")
    abstract suspend fun getLatestRun(sessionId: String): StoryRunEntity?

    @Query("SELECT COALESCE(MAX(fence), 0) FROM story_runs")
    abstract suspend fun getMaxRunFence(): Long

    @Query("SELECT * FROM story_runs WHERE id = :runId AND session_id = :sessionId")
    abstract suspend fun getRun(sessionId: String, runId: String): StoryRunEntity?

    @Query("SELECT * FROM story_runs WHERE session_id = :sessionId AND request_key = :requestKey")
    abstract suspend fun getRunByRequestKey(sessionId: String, requestKey: String): StoryRunEntity?

    @Query("SELECT * FROM story_runs WHERE session_id = :sessionId AND status = :status ORDER BY updated_at, id")
    abstract suspend fun getRunsByStatus(sessionId: String, status: String): List<StoryRunEntity>
}

data class StoryMessageParentLink(
    val id: String,
    @ColumnInfo(name = "parent_message_id") val parentMessageId: String?,
)
