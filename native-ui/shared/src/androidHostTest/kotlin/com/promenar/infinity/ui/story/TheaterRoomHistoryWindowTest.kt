package com.promenar.infinity.ui.story

import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.orchestration.StoryLlmEvent
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryLlmRequest
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRouterRequest
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
class TheaterRoomHistoryWindowTest : StoryTestRoom() {
    @Before fun installMain() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun restoreMain() = Dispatchers.resetMain()

    @Test fun switchBranchLoadsTheSelectedBranchesRemainingTimeline() = runBlocking<Unit> {
        val room = room()
        val id = room.sessionId
        val old = message(id, "原分支", room.activeHeadMessageId)
        val oldTail = message(id, "原分支后续", old.id)
        val replacement = message(id, "新分支", room.activeHeadMessageId)
        val replacementTail = message(id, "新分支后续", replacement.id)
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest) = flowOf(StoryLlmEvent.Completed)
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val vm = TheaterRoomViewModel(id, catalog, manager, StoryRoomSnapshotService(db),
            StoryRoomOrchestrator(db, gateway), db.storyRoomDao(), db.storyArtifactDao(), loadAgents = { emptyList() })
        val errors = Channel<String>(Channel.UNLIMITED)
        val snapshots = Channel<List<String>>(Channel.UNLIMITED)
        val observer = launch {
            vm.uiState.collect { state ->
                state.snapshot?.let { snapshot ->
                    snapshots.send(snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId })
                }
            }
        }
        try {
            suspend fun awaitTail(tail: String): List<String> = withTimeout(5_000) {
                var timeline = snapshots.receive()
                while (timeline.lastOrNull() != tail) timeline = snapshots.receive()
                timeline
            }
            assertEquals(listOf(room.activeHeadMessageId, replacement.id, replacementTail.id), awaitTail(replacementTail.id))
            vm.switchBranch(old.id) { errors.trySend(it) }
            assertEquals(listOf(room.activeHeadMessageId, old.id, oldTail.id), awaitTail(oldTail.id))
            vm.switchBranch(replacement.id) { errors.trySend(it) }
            assertEquals(listOf(room.activeHeadMessageId, replacement.id, replacementTail.id), awaitTail(replacementTail.id))
            assertTrue(errors.tryReceive().isFailure)
        } finally {
            observer.cancelAndJoin()
            vm.viewModelScope.cancel()
        }
    }

    @Test fun `扩窗合并 房内视角切换无空帧热替换 退订清理旧快照 并发追加仍可定位历史`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("剧场", listOf(actor("演员"))))
        val rooms = db.storyRoomDao()
        db.withTransaction {
            db.messageDao().insertAll((1..150).map { index ->
                MessageEntity("message-$index", room.sessionId, "user", "消息 $index", createdAt = index.toLong(),
                    storyAuthorKind = "PLAYER", parentMessageId = if (index == 1) null else "message-${index - 1}")
            })
            rooms.updateRoom(room.copy(activeHeadMessageId = "message-150", headRevision = 1))
        }
        val pagingGate = AtomicReference<CompletableDeferred<Unit>?>()
        val gateway = object : StoryLlmGateway {
            override suspend fun resolveModelId(modelId: String?): String? {
                pagingGate.get()?.await()
                return modelId
            }
            override suspend fun stream(request: StoryLlmRequest) = flowOf(StoryLlmEvent.Completed)
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val vm = TheaterRoomViewModel(room.sessionId, catalog, manager, StoryRoomSnapshotService(db, gateway = gateway),
            StoryRoomOrchestrator(db, gateway), rooms, db.storyArtifactDao(), loadAgents = { emptyList() })
        val states = Channel<TheaterRoomUiState>(Channel.UNLIMITED)
        val observer = launch { vm.uiState.collect { states.send(it) } }
        try {
            suspend fun loaded(count: Int) = withTimeout(10_000) {
                vm.uiState.first { !it.loading && it.historyWindow.loadedCount == count && !it.historyWindow.loadingOlder }
            }

            assertTrue(loaded(60).historyWindow.hasOlder)
            assertEquals(150, vm.uiState.value.historyWindow.totalCount)
            pagingGate.set(CompletableDeferred())
            vm.loadOlderHistory()
            vm.loadOlderHistory()
            val paging = withTimeout(10_000) { vm.uiState.first { it.historyWindow.loadingOlder } }
            assertEquals(60, paging.historyWindow.loadedCount)
            pagingGate.getAndSet(null)?.complete(Unit)
            assertTrue(loaded(120).historyWindow.hasOlder)

            while (states.tryReceive().isSuccess) Unit
            manager.setPerspective(room.sessionId, StoryPerspective.DIRECTOR)
            val switched = withTimeout(10_000) {
                var next = states.receive()
                while (next.viewer != StoryReader.Director) {
                    assertNotNull("房内切视角不应闪出空快照", next.snapshot)
                    assertFalse("房内切视角不应闪回加载骨架屏", next.loading)
                    next = states.receive()
                }
                next
            }
            assertFalse(switched.loading)
            assertNotNull(switched.snapshot)
            assertEquals(120, switched.historyWindow.loadedCount)

            vm.ensureMessageVisible("message-25")
            db.withTransaction {
                db.messageDao().insert(MessageEntity(
                    "message-151", room.sessionId, "user", "消息 151", createdAt = 151,
                    storyAuthorKind = "PLAYER", parentMessageId = "message-150",
                ))
                val current = requireNotNull(rooms.getRoom(room.sessionId))
                rooms.updateRoom(current.copy(activeHeadMessageId = "message-151", headRevision = current.headRevision + 1))
            }
            val revealed = loaded(151)
            assertTrue(revealed.snapshot!!.timeline.filterIsInstance<StoryTimelineItem.Visible>().any { it.messageId == "message-25" })
            assertFalse(revealed.historyWindow.hasOlder)
            vm.loadOlderHistory()
            vm.ensureMessageVisible("message-1")
            assertEquals(revealed.historyWindow, vm.uiState.value.historyWindow)

            observer.cancelAndJoin()
            withTimeout(10_000) {
                while (vm.uiState.value.snapshot != null) delay(20)
            }
            manager.setPerspective(room.sessionId, StoryPerspective.PLAYER)
            assertNull(vm.uiState.value.snapshot)
            val resumed = withTimeout(10_000) { vm.uiState.first { !it.loading } }
            assertEquals(StoryReader.Player, resumed.viewer)
            assertEquals(151, resumed.historyWindow.loadedCount)
        } finally {
            pagingGate.getAndSet(null)?.complete(Unit)
            observer.cancel()
            vm.viewModelScope.cancel()
        }
    }
}
