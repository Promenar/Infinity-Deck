package com.promenar.infinity.ui.story

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.skills.InMemoryPreferences
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.orchestration.StoryLlmEvent
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryLlmRequest
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRouterRequest
import com.promenar.infinity.platform.asKeyValueStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class TheaterRoomDeletionViewModelTest : StoryTestRoom() {
    @Before fun installMain() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun restoreMain() = Dispatchers.resetMain()

    @Test fun `房间删除失败保留草稿和页面 重试成功后才清空及退回`() = runBlocking<Unit> {
        val id = boundRoomWithRejectedDeletion()
        val draftStore = TheaterComposerDraftStore()
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest) = flowOf(StoryLlmEvent.Completed)
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val vm = TheaterRoomViewModel(id, catalog, manager, StoryRoomSnapshotService(db),
            StoryRoomOrchestrator(db, gateway), db.storyRoomDao(), db.storyArtifactDao(),
            loadAgents = { emptyList() }, draftStore = draftStore)
        try {
            vm.setDraftText("未发送草稿")
            val failed = CompletableDeferred<String>()
            val unexpectedDelete = CompletableDeferred<Unit>()
            vm.deleteRoom(true, onError = { failed.complete(it) }, onDeleted = { unexpectedDelete.complete(Unit) })
            assertTrue(withTimeout(5_000) { failed.await() }.isNotBlank())
            assertFalse(vm.roomDeleted)
            assertFalse(unexpectedDelete.isCompleted)
            assertNotNull(db.storyRoomDao().getRoom(id))
            assertNotNull(db.sessionDao().getById("studio"))
            assertEquals("未发送草稿", draftStore.get(id)?.draftText)
            vm.setDraftText("继续编辑")
            assertEquals("继续编辑", draftStore.get(id)?.draftText)

            db.executeBoundSql("DROP TRIGGER reject_studio_delete")
            val deleted = CompletableDeferred<Unit>()
            vm.deleteRoom(true, onError = { deleted.completeExceptionally(AssertionError(it)) },
                onDeleted = { deleted.complete(Unit) })
            withTimeout(5_000) { deleted.await() }
            assertTrue(vm.roomDeleted)
            assertNull(draftStore.get(id))
            assertNull(db.storyRoomDao().getRoom(id))
            assertNull(db.sessionDao().getById("studio"))
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test fun `剧场列表删除失败回调错误且可重试 成功才回调删除`() = runBlocking<Unit> {
        val id = boundRoomWithRejectedDeletion()
        val defaults = StoryDefaultModelStore(InMemoryPreferences().asKeyValueStore("test"))
        val vm = TheaterHubViewModel(catalog, manager, StoryRoomSnapshotService(db), defaults, { emptyList() })
        try {
            val failed = CompletableDeferred<String>()
            val unexpectedDelete = CompletableDeferred<Unit>()
            vm.deleteRoom(id, true, onError = { failed.complete(it) }, onDeleted = { unexpectedDelete.complete(Unit) })
            assertTrue(withTimeout(5_000) { failed.await() }.isNotBlank())
            assertFalse(unexpectedDelete.isCompleted)
            assertNotNull(db.storyRoomDao().getRoom(id))
            assertNotNull(db.sessionDao().getById("studio"))

            db.executeBoundSql("DROP TRIGGER reject_studio_delete")
            val deleted = CompletableDeferred<Unit>()
            vm.deleteRoom(id, true, onError = { deleted.completeExceptionally(AssertionError(it)) },
                onDeleted = { deleted.complete(Unit) })
            withTimeout(5_000) { deleted.await() }
            assertNull(db.storyRoomDao().getRoom(id))
            assertNull(db.sessionDao().getById("studio"))
        } finally {
            vm.viewModelScope.cancel()
            defaults.close()
        }
    }

    private suspend fun boundRoomWithRejectedDeletion(): String {
        val id = room().sessionId
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(id, "studio")
        db.executeBoundSql("""CREATE TRIGGER reject_studio_delete BEFORE DELETE ON sessions
            WHEN OLD.id = 'studio' BEGIN SELECT RAISE(ABORT, 'test studio delete rollback'); END""")
        return id
    }
}
