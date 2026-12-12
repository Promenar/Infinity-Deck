package com.promenar.infinity.data.story.relation

import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import kotlinx.serialization.Serializable

const val STORY_RELATION_PLAYER_ID = "PLAYER"

/** 关系的私有可见域归属于起点，反向边独立保存。 */
@Serializable
data class StoryRelationEdge(
    val fromId: String,
    val toId: String,
    val label: String,
    val attitude: Int = 0,
    val note: String? = null,
    val visibility: StoryStateFieldVisibility = StoryStateFieldVisibility.PUBLIC,
) {
    internal fun normalized(): StoryRelationEdge {
        val from = fromId.trim()
        val to = toId.trim()
        val cleanLabel = label.trim()
        val cleanNote = note?.trim()?.takeIf(String::isNotEmpty)
        require(from.isNotEmpty() && to.isNotEmpty() && from != to) { "关系双方须有效且不能相同" }
        require(cleanLabel.length in 1..80) { "关系标签须为 1～80 字" }
        require(cleanNote == null || cleanNote.length <= 500) { "关系备注最多 500 字" }
        require(visibility != StoryStateFieldVisibility.PLAYER_PRIVATE || from == STORY_RELATION_PLAYER_ID) {
            "玩家私密关系须由玩家持有"
        }
        require(visibility !in setOf(StoryStateFieldVisibility.ACTOR_SECRET, StoryStateFieldVisibility.ACTOR_PLAYER) ||
            from != STORY_RELATION_PLAYER_ID) { "角色私有关系须由角色持有" }
        return copy(fromId = from, toId = to, label = cleanLabel, attitude = attitude.coerceIn(-100, 100), note = cleanNote)
    }
}

@Serializable
data class StoryRelationSnapshotPayload(val edges: List<StoryRelationEdge> = emptyList())

@Serializable
data class StoryRelationKey(val fromId: String, val toId: String)

data class StoryRelationUpdate(
    val upsert: List<StoryRelationEdge> = emptyList(),
    val remove: List<StoryRelationKey> = emptyList(),
)
