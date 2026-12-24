package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.StorySceneChangeEvent
import com.promenar.infinity.data.story.catalog.StorySceneChangeEventCodec
import com.promenar.infinity.data.story.catalog.manifest
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryArtifactSourceEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import java.util.UUID

internal const val STORY_SCENE_CHANGE_SCOPE = "SCENE"
internal const val STORY_SCENE_CHANGE_ITEM = "active"

internal class StorySceneHistory(chainIds: List<String>, artifacts: List<StoryArtifactEntity>) {
    private val chainOrder = chainIds.withIndex().associate { (index, id) -> id to index }
    private val changes = artifacts.asSequence()
        .filter { it.kind == StoryArtifactKind.SCENE_CHANGE_EVENT.name && it.visibleToJson == null &&
            it.scopeKey == STORY_SCENE_CHANGE_SCOPE && it.itemKey == STORY_SCENE_CHANGE_ITEM }
        .filter { it.anchorMessageId in chainOrder }
        .sortedWith(compareByDescending<StoryArtifactEntity> { chainOrder.getValue(it.anchorMessageId) }
            .thenByDescending { it.createdAt }.thenByDescending { it.id })
        .mapNotNull { StorySceneChangeEventCodec.decode(it.payloadJson) }.toList()

    fun resolve(scenes: List<SessionSceneAssetEntity>, fallbackBindingId: String?): StorySceneChangeEvent {
        val bindings = scenes.associateBy { it.id }
        val change = changes.firstOrNull { it.sceneBindingId == null || it.sceneBindingId in bindings }
            ?: StorySceneChangeEvent(fallbackBindingId?.takeIf { it in bindings })
        val view = change.viewId?.takeIf { bindings[change.sceneBindingId]?.manifest()?.supportsView(it) == true }
        return change.copy(viewId = view)
    }
}

internal suspend fun InfinityDatabase.resolveStoryScene(
    scope: StoryScope,
    scenes: List<SessionSceneAssetEntity>? = null,
): StorySceneChangeEvent {
    val resolvedScenes = scenes ?: storySceneAssetDao().listRoomScenes(scope.sessionId)
    if (resolvedScenes.isEmpty()) return StorySceneChangeEvent(null)
    return StorySceneHistory(scope.activeChain.map { it.id },
        storyArtifactDao().getArtifacts(scope.sessionId, StoryArtifactKind.SCENE_CHANGE_EVENT.name),
    ).resolve(resolvedScenes, scope.room.activeSceneBindingId)
}

/** 调用方在更新房间的同一写事务中记录切景。首个后代事件在开场固定旧房间的底图。 */
internal suspend fun InfinityDatabase.recordStorySceneChange(
    room: StoryRoomEntity, anchor: MessageEntity, event: StorySceneChangeEvent, at: Long,
) {
    val rooms = storyRoomDao()
    val artifacts = storyArtifactDao()
    val kind = StoryArtifactKind.SCENE_CHANGE_EVENT.name
    suspend fun write(messageId: String, value: StorySceneChangeEvent, replace: Boolean) {
        val previous = artifacts.getWindowArtifacts(room.sessionId, kind, listOf(messageId))
            .firstOrNull { it.scopeKey == STORY_SCENE_CHANGE_SCOPE && it.itemKey == STORY_SCENE_CHANGE_ITEM }
        if (previous != null) {
            if (!replace || StorySceneChangeEventCodec.decode(previous.payloadJson) == value) return
            check(artifacts.deleteArtifact(room.sessionId, previous.id) == 1)
        }
        val id = previous?.id ?: UUID.nameUUIDFromBytes("story-scene:${room.sessionId}:$messageId".toByteArray()).toString()
        artifacts.insertArtifact(StoryArtifactEntity(
            id, room.sessionId, messageId, kind, STORY_SCENE_CHANGE_SCOPE, STORY_SCENE_CHANGE_ITEM,
            payloadJson = StorySceneChangeEventCodec.encode(value), createdAt = at,
        ), listOf(StoryArtifactSourceEntity(id, room.sessionId, messageId, 0)))
    }

    require(anchor.sessionId == room.sessionId)
    var root = anchor
    val visited = hashSetOf(anchor.id)
    while (true) {
        val parent = root.parentMessageId ?: break
        check(visited.add(parent)) { "剧场消息链存在循环" }
        root = checkNotNull(rooms.getMessage(room.sessionId, parent)) { "剧场消息链缺失祖先" }
    }
    if (root.id != anchor.id) write(root.id, StorySceneChangeEvent(room.activeSceneBindingId), replace = false)
    write(anchor.id, event, replace = true)
}
