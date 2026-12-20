package com.promenar.infinity.data.story.storage

/** 剧场仓储依赖的 Room 存储入口。 */
interface StoryStorage {
    fun characterCardDao(): CharacterCardDao
    fun playerPersonaDao(): PlayerPersonaDao
    fun lorebookDao(): LorebookDao
    fun storyRoomDao(): StoryRoomDao
    fun storySceneAssetDao(): StorySceneAssetDao
    fun storyArtifactDao(): StoryArtifactDao
}

internal const val STORY_ROOM_SESSION_IDS = """
    SELECT r.session_id FROM story_rooms r JOIN sessions s ON s.id = r.session_id
    WHERE s.session_mode = 'theater' AND s.agent_id = '__theater__'
"""
