package com.promenar.infinity.data.story.storage

import com.promenar.infinity.data.story.orchestration.WORLD_SETTLEMENT_KIND
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import kotlinx.coroutines.flow.Flow

internal const val STORY_WINDOW_QUERY_BATCH_SIZE = 900

@Dao
abstract class StoryArtifactDao {
    @Query("SELECT :sessionId IN ($STORY_ROOM_SESSION_IDS)")
    protected abstract suspend fun hasRoom(sessionId: String): Boolean

    @Query("SELECT id FROM session_participants WHERE session_id = :sessionId")
    protected abstract suspend fun participantIds(sessionId: String): List<String>

    @Query("SELECT kind FROM session_participants WHERE session_id = :sessionId AND id = :id")
    protected abstract suspend fun participantKind(sessionId: String, id: String): String?

    @Query("SELECT session_id FROM story_runs WHERE id = :id")
    protected abstract suspend fun runSessionId(id: String): String?

    @Insert
    protected abstract suspend fun insertTurnCommitRow(commit: StoryTurnCommitEntity)

    @Query("SELECT * FROM story_turn_commits WHERE session_id = :sessionId AND message_id = :messageId")
    abstract suspend fun getTurnCommit(sessionId: String, messageId: String): StoryTurnCommitEntity?

    @Query("SELECT * FROM story_turn_commits WHERE session_id = :sessionId AND message_id IN (:messageIds)")
    abstract suspend fun getWindowTurnCommits(sessionId: String, messageIds: List<String>): List<StoryTurnCommitEntity>

    @Query("DELETE FROM story_turn_commits WHERE session_id = :sessionId AND message_id = :messageId")
    abstract suspend fun deleteTurnCommit(sessionId: String, messageId: String): Int


    @Query("SELECT * FROM story_turn_commits WHERE session_id = :sessionId AND run_id = :runId ORDER BY step_index, message_id")
    abstract suspend fun getRunCommits(sessionId: String, runId: String): List<StoryTurnCommitEntity>

    @Transaction
    open suspend fun insertTurnCommit(commit: StoryTurnCommitEntity) {
        require(hasRoom(commit.sessionId))
        require(commit.runId == null || runSessionId(commit.runId) == commit.sessionId) { "提交所属运行必须位于同一房间" }
        insertTurnCommitRow(commit)
    }

    @Insert
    protected abstract suspend fun insertStateVersionRow(version: StoryStateBoardVersionEntity)

    @Query("SELECT * FROM story_state_board_versions WHERE session_id = :sessionId AND anchor_message_id = :anchorId")
    abstract suspend fun getStateVersion(sessionId: String, anchorId: String): StoryStateBoardVersionEntity?

    @Update
    abstract suspend fun updateStateVersion(version: StoryStateBoardVersionEntity): Int

    @Query("SELECT * FROM story_state_board_versions WHERE session_id = :sessionId ORDER BY created_at, rowid")
    abstract fun observeStateVersions(sessionId: String): Flow<List<StoryStateBoardVersionEntity>>

    @Query("SELECT * FROM story_state_board_versions WHERE session_id = :sessionId ORDER BY created_at, rowid")
    abstract suspend fun getStateVersions(sessionId: String): List<StoryStateBoardVersionEntity>

    @Query("SELECT * FROM story_state_board_versions WHERE session_id = :sessionId ORDER BY created_at DESC, rowid DESC LIMIT 1")
    abstract suspend fun getLatestStateVersion(sessionId: String): StoryStateBoardVersionEntity?

    @Transaction
    open suspend fun insertStateVersion(version: StoryStateBoardVersionEntity) {
        require(hasRoom(version.sessionId))
        insertStateVersionRow(version)
    }

    @Insert
    protected abstract suspend fun insertDiceRollRow(roll: StoryDiceRollEntity)

    @Query("SELECT * FROM story_dice_rolls WHERE session_id = :sessionId AND anchor_message_id = :anchorId ORDER BY created_at, id")
    abstract suspend fun getDiceRolls(sessionId: String, anchorId: String): List<StoryDiceRollEntity>

    @Query("""SELECT * FROM story_dice_rolls WHERE session_id = :sessionId AND anchor_message_id IN (:anchorIds)
        ORDER BY created_at, id""")
    abstract suspend fun getWindowDiceRolls(sessionId: String, anchorIds: List<String>): List<StoryDiceRollEntity>

    @Query("SELECT * FROM story_dice_rolls WHERE session_id = :sessionId ORDER BY created_at, id")
    abstract fun observeDiceRolls(sessionId: String): Flow<List<StoryDiceRollEntity>>

    @Query("SELECT * FROM story_dice_rolls WHERE session_id = :sessionId ORDER BY created_at, id")
    abstract suspend fun getAllDiceRolls(sessionId: String): List<StoryDiceRollEntity>

    @Query("DELETE FROM story_dice_rolls WHERE session_id = :sessionId")
    internal abstract suspend fun deleteRoomDiceRolls(sessionId: String): Int

    @Query("""DELETE FROM story_artifacts WHERE session_id = :sessionId
        AND (anchor_message_id != :openingId OR kind NOT IN ('PRESENCE_SNAPSHOT', 'RELATION_SNAPSHOT'))""")
    internal abstract suspend fun deleteTrialArtifacts(sessionId: String, openingId: String): Int

    @Query("DELETE FROM story_state_board_versions WHERE session_id = :sessionId AND (anchor_message_id != :openingId OR source != 'INITIAL')")
    internal abstract suspend fun deleteTrialStateVersions(sessionId: String, openingId: String): Int

    @Transaction
    open suspend fun insertDiceRoll(roll: StoryDiceRollEntity) {
        require(hasRoom(roll.sessionId))
        val kind = roll.participantId?.let { participantKind(roll.sessionId, it) }
        validateStoryAuthor(roll.actorKind, roll.participantId, kind)
        StoryVisibilityCodec.decode(roll.visibleToJson, participantIds(roll.sessionId).toSet())
        insertDiceRollRow(roll)
    }

    @Insert
    protected abstract suspend fun insertArtifactRow(artifact: StoryArtifactEntity)

    @Insert
    protected abstract suspend fun insertSourceRows(sources: List<StoryArtifactSourceEntity>)

    @Query("SELECT * FROM story_artifacts WHERE session_id = :sessionId AND kind = :kind ORDER BY created_at DESC, id")
    abstract suspend fun getArtifacts(sessionId: String, kind: String): List<StoryArtifactEntity>

    @Query("""SELECT * FROM story_artifacts WHERE session_id = :sessionId AND kind = :kind
        AND anchor_message_id IN (:anchorIds) ORDER BY created_at DESC, id""")
    abstract suspend fun getWindowArtifacts(sessionId: String, kind: String, anchorIds: List<String>): List<StoryArtifactEntity>

    @Query("""UPDATE story_artifacts SET payload_json = :payload
        WHERE session_id = :sessionId AND id = :artifactId AND kind = 'PRESENCE_SNAPSHOT' AND visible_to_json IS NULL""")
    internal abstract suspend fun updatePresenceSnapshot(sessionId: String, artifactId: String, payload: String): Int

    @Query("SELECT * FROM story_artifacts WHERE session_id = :sessionId AND id = :artifactId")
    internal abstract suspend fun getArtifact(sessionId: String, artifactId: String): StoryArtifactEntity?

    @Query("""UPDATE story_artifacts SET payload_json = :payload WHERE session_id = :sessionId AND id = :artifactId
        AND kind IN ('CHAPTER_BOOKMARK', 'RELATION_SNAPSHOT')""")
    internal abstract suspend fun updateUserArtifactPayload(sessionId: String, artifactId: String, payload: String): Int

    @Query("SELECT * FROM story_artifact_sources WHERE session_id = :sessionId AND artifact_id = :artifactId ORDER BY ordinal")
    abstract suspend fun getArtifactSources(sessionId: String, artifactId: String): List<StoryArtifactSourceEntity>

    @Query("DELETE FROM story_artifacts WHERE session_id = :sessionId AND id = :artifactId")
    abstract suspend fun deleteArtifact(sessionId: String, artifactId: String): Int

    @Query("""
        WITH RECURSIVE subtree(id) AS (
            SELECT id FROM messages WHERE session_id = :sessionId AND id = :rootId
            UNION
            SELECT m.id FROM messages m JOIN subtree s ON m.parent_message_id = s.id
            WHERE m.session_id = :sessionId
        )
        DELETE FROM story_artifacts
        WHERE session_id = :sessionId AND kind IN ('SUMMARY', 'MEMORY', 'STATE', 'GRAPH', 'SUBJECTIVE_MEMORY')
          AND (EXISTS (
              SELECT 1 FROM story_artifact_sources src JOIN subtree s ON s.id = src.message_id
              WHERE src.session_id = :sessionId AND src.artifact_id = story_artifacts.id
          ) OR NOT EXISTS (
              SELECT 1 FROM story_artifact_sources src
              WHERE src.session_id = :sessionId AND src.artifact_id = story_artifacts.id
          ))
    """)
    internal abstract suspend fun deleteDerivedArtifactsForSubtree(sessionId: String, rootId: String): Int

    @Transaction
    open suspend fun insertArtifact(artifact: StoryArtifactEntity, sources: List<StoryArtifactSourceEntity> = emptyList()) {
        require(hasRoom(artifact.sessionId))
        require(StoryArtifactKind.entries.any { it.name == artifact.kind } ||
            artifact.kind in setOf("PRESENCE_EVENT", "EXPRESSION_EVENT", WORLD_SETTLEMENT_KIND)) { "剧场产物类型不受支持" }
        require(sources.all { it.artifactId == artifact.id && it.sessionId == artifact.sessionId }) {
            "派生记录及其来源必须位于同一房间"
        }
        StoryVisibilityCodec.decode(artifact.visibleToJson, participantIds(artifact.sessionId).toSet())
        insertArtifactRow(artifact)
        if (sources.isNotEmpty()) insertSourceRows(sources)
    }
}
