package com.promenar.infinity.data.story.catalog

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StorySceneHistoryTest : StoryTestRoom() {
    @Test fun `回退与同父分支保留独立场景和视角并支持主动清除`() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val root = room.activeHeadMessageId!!
        val station = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("站台")).id)
        val forest = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("林间")).id)
        assertEquals(1, db.storySceneAssetDao().updateRoomScene(forest.copy(manifestJson = encodeStorySceneManifest(
            StorySceneManifest(views = listOf(StorySceneViewSlot("canopy", "林冠", StoryPortraitAsset("canopy.png")))),
        ))))
        val left = message(id, "向森林出发", root)
        catalog.setActiveRoomScene(id, forest.id, "canopy", left.id)
        val right = message(id, "留在站台", root)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(station.id, snapshot().activeSceneBindingId)
        assertNull(snapshot().activeSceneViewId)

        catalog.setActiveRoomScene(id, null, anchorMessageId = right.id)
        assertNull(snapshot().activeSceneBindingId)
        suspend fun switchHead(head: String) {
            val current = db.storyRoomDao().getRoom(id)!!
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = head, headRevision = current.headRevision + 1))
        }
        switchHead(left.id)
        assertEquals(forest.id, snapshot().activeSceneBindingId)
        assertEquals("canopy", snapshot().activeSceneViewId)
        catalog.setActiveRoomScene(id, forest.id, anchorMessageId = left.id)
        assertNull(snapshot().activeSceneViewId)
        assertTrue(runCatching { catalog.setActiveRoomScene(id, forest.id, "missing", left.id) }.isFailure)
        switchHead(root)
        assertEquals(station.id, snapshot().activeSceneBindingId)
        switchHead(right.id)
        assertNull(snapshot().activeSceneBindingId)
    }

    @Test fun `房间覆盖优先并可恢复跟随全局默认`() = runBlocking<Unit> {
        val id = room().sessionId
        val defaults = StoryDefaultModels(
            sceneBackdropMode = StorySceneBackdropMode.TOP_AMBIENT,
            sceneScrimLevel = StorySceneScrimLevel.READABLE,
            opaquePortraitScenePolicy = StoryOpaquePortraitScenePolicy.PORTRAIT_FIRST,
        )
        val snapshots = StoryRoomSnapshotService(db, defaultModels = flowOf(defaults))
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(StorySceneBackdropMode.TOP_AMBIENT, snapshot().effectiveSceneBackdropMode)
        manager.updateScenePresentation(id, StorySceneBackdropMode.OFF, StorySceneScrimLevel.IMMERSIVE,
            StoryOpaquePortraitScenePolicy.SCENE_FIRST)
        val overridden = snapshot()
        assertEquals(StorySceneBackdropMode.OFF, overridden.effectiveSceneBackdropMode)
        assertEquals(StorySceneScrimLevel.IMMERSIVE, overridden.effectiveSceneScrimLevel)
        assertEquals(StoryOpaquePortraitScenePolicy.SCENE_FIRST, overridden.effectiveOpaquePortraitScenePolicy)
        manager.updateScenePresentation(id, null, null, null)
        assertEquals(StorySceneScrimLevel.READABLE, snapshot().effectiveSceneScrimLevel)
        assertEquals(StoryOpaquePortraitScenePolicy.PORTRAIT_FIRST, snapshot().effectiveOpaquePortraitScenePolicy)
    }

    @Test fun `全局场景偏好跨实例保存且未知值回退默认`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("theater-scene-preferences-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        StoryDefaultModelStore(preferences).use { store ->
            assertEquals(StorySceneBackdropMode.FULLSCREEN, store.current().sceneBackdropMode)
            assertEquals(StorySceneScrimLevel.BALANCED, store.current().sceneScrimLevel)
            assertEquals(StoryOpaquePortraitScenePolicy.SCENE_FIRST, store.current().opaquePortraitScenePolicy)
            store.setSceneBackdropMode(StorySceneBackdropMode.TOP_AMBIENT)
            store.setSceneScrimLevel(StorySceneScrimLevel.READABLE)
            store.setOpaquePortraitScenePolicy(StoryOpaquePortraitScenePolicy.PORTRAIT_FIRST)
        }
        StoryDefaultModelStore(preferences).use { store ->
            assertEquals(StorySceneBackdropMode.TOP_AMBIENT, store.current().sceneBackdropMode)
            assertEquals(StorySceneScrimLevel.READABLE, store.current().sceneScrimLevel)
            assertEquals(StoryOpaquePortraitScenePolicy.PORTRAIT_FIRST, store.current().opaquePortraitScenePolicy)
            preferences.edit().putString(StoryDefaultModelStore.KEY_DEFAULT_SCENE_BACKDROP_MODE, "UNKNOWN").commit()
            assertEquals(StorySceneBackdropMode.FULLSCREEN, store.current().sceneBackdropMode)
        }
    }

    @Test fun `视角路径支持默认图首个视角与失效视角回退`() {
        val slot = StorySceneViewSlot("entrance", "入口", StoryPortraitAsset("entrance.png"))
        val manifest = StorySceneManifest(StoryPortraitAsset("main.png"), listOf(slot))
        assertEquals("entrance.png", manifest.resolveImagePath("entrance"))
        for (id in listOf(null, "default", "unknown")) assertEquals("main.png", manifest.resolveImagePath(id))
        assertEquals("entrance.png", manifest.copy(default = null).resolveImagePath("default"))
        assertNull(StorySceneManifest().resolveImagePath(null))
    }
}
