package com.promenar.infinity.data.story.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StorySceneAssetDao {
    @Query("SELECT * FROM story_scene_assets ORDER BY updated_at DESC, id")
    fun observeAllScenes(): Flow<List<StorySceneAssetEntity>>
    @Query("SELECT * FROM story_scene_assets ORDER BY updated_at DESC, id")
    suspend fun listAllScenes(): List<StorySceneAssetEntity>
    @Query("SELECT * FROM story_scene_assets WHERE id = :id")
    suspend fun getScene(id: String): StorySceneAssetEntity?
    @Insert
    suspend fun insertScene(scene: StorySceneAssetEntity)
    @Update
    suspend fun updateScene(scene: StorySceneAssetEntity): Int
    @Query("DELETE FROM story_scene_assets WHERE id = :id")
    suspend fun deleteScene(id: String): Int
    @Query("SELECT COUNT(DISTINCT session_id) FROM session_scene_assets WHERE source_scene_id = :sceneId")
    suspend fun countBoundRooms(sceneId: String): Int

    @Query("SELECT * FROM session_scene_assets WHERE session_id = :sessionId ORDER BY sort_index, id")
    fun observeRoomScenes(sessionId: String): Flow<List<SessionSceneAssetEntity>>
    @Query("SELECT * FROM session_scene_assets WHERE session_id = :sessionId ORDER BY sort_index, id")
    suspend fun listRoomScenes(sessionId: String): List<SessionSceneAssetEntity>
    @Query("SELECT * FROM session_scene_assets WHERE id = :bindingId")
    suspend fun getRoomScene(bindingId: String): SessionSceneAssetEntity?
    @Insert
    suspend fun insertRoomScene(scene: SessionSceneAssetEntity)
    @Update
    suspend fun updateRoomScene(scene: SessionSceneAssetEntity): Int
    @Query("DELETE FROM session_scene_assets WHERE id = :bindingId")
    suspend fun deleteRoomScene(bindingId: String): Int
    @Query("DELETE FROM session_scene_assets WHERE session_id = :sessionId")
    suspend fun deleteRoomScenesBySession(sessionId: String): Int
    @Query("SELECT COALESCE(MAX(sort_index), -1) + 1 FROM session_scene_assets WHERE session_id = :sessionId")
    suspend fun nextSortIndex(sessionId: String): Int
    @Query("SELECT manifest_json FROM session_scene_assets")
    suspend fun listRoomSceneManifests(): List<String>
}
