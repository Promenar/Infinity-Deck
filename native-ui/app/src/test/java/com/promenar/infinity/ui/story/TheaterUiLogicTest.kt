package com.promenar.infinity.ui.story

import androidx.compose.runtime.saveable.SaverScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.R
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.orchestration.StoryLlmEvent
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryLlmRequest
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRouterRequest
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.MainTabsState
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TheaterUiLogicTest {
    private lateinit var db: InfinityDatabase
    private lateinit var avatarDir: File
    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            InfinityDatabase::class.java,
        ).allowMainThreadQueries().build()
        avatarDir = Files.createTempDirectory("theater-ui-test").toFile()
    }

    @After
    fun tearDown() {
        db.close()
        avatarDir.deleteRecursively()
        Dispatchers.resetMain()
    }

    @Test
    fun `主导航状态序列化应保留剧场标签与宽屏选中房间`() {
        val original = MainTabsState(
            selectedTab = AppTab.THEATER,
            settingsStack = emptyList(),
            settingsLastRoot = "theme_config",
            theaterRoomId = "room-42",
        )
        val scope = SaverScope { true }
        val saved = with(MainTabsState.Saver) { scope.save(original) }!!
        val restored = MainTabsState.Saver.restore(saved)!!

        assertThat(restored.selectedTab).isEqualTo(AppTab.THEATER)
        assertThat(restored.theaterRoomId).isEqualTo("room-42")
    }

    @Test
    fun `头像首字与调度文案映射应正确处理中英文与分隔点`() {
        assertThat(theaterActorInitial("守塔人·老陈")).isEqualTo("老")
        assertThat(theaterActorInitial("艾琳")).isEqualTo("艾")
        assertThat(theaterActorInitial("雾港主持", isGm = true)).isEqualTo("GM")
        assertThat(parseCardTags("""["克苏鲁", "调查员", ""]""")).containsExactly("克苏鲁", "调查员").inOrder()
        assertThat(schedulingLabelRes("GM_LED")).isEqualTo(R.string.theater_schedule_gm_led)
        assertThat(schedulingShortLabelRes("ROUND_ROBIN")).isEqualTo(R.string.theater_schedule_short_round_robin)
    }

    @Test
    fun `硬核防剧透锁定房间在解锁前保持玩家视角，解锁后可切换导演视角`() = runBlocking {
        val catalog = StoryCatalogRepository(db, avatarDir)
        val manager = StoryRoomManager(db, catalog)
        val room = manager.createRoom(
            StoryRoomDraft(
                title = "雾港灯塔",
                participants = listOf(StoryParticipantDraft("艾琳")),
                perspective = StoryPerspective.PLAYER,
                spoilerLocked = true,
                scheduling = StoryScheduling.MANUAL,
            ),
        )
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> =
                flowOf(StoryLlmEvent.TextDelta("回应"), StoryLlmEvent.Completed)
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway, StoryAccessPolicy(db))
        val snapshotService = StoryRoomSnapshotService(db, liveState = orchestrator.liveState)
        val vm = TheaterRoomViewModel(
            sessionId = room.sessionId,
            catalog = catalog,
            roomManager = manager,
            snapshotService = snapshotService,
            orchestrator = orchestrator,
            roomDao = db.storyRoomDao(),
            artifactDao = db.storyArtifactDao(),
            loadAgents = { emptyList() },
        )

        val initial = vm.uiState.first { it.snapshot != null }
        assertThat(initial.viewer).isEqualTo(StoryReader.Player)
        assertThat(initial.isSpoilerLocked).isTrue()

        // 锁定状态下尝试切换导演视角必须被后端拒绝且不改变视图状态
        val rejected = CompletableDeferred<String>()
        vm.setPerspective(StoryPerspective.DIRECTOR) { rejected.complete(it) }
        assertThat(withTimeout(5_000) { rejected.await() }).isNotEmpty()

        // 完结并解锁后自动切至导演视角
        var unlockError: String? = null
        vm.concludeAndUnlock { unlockError = it }
        val unlocked = withTimeout(5_000) { vm.uiState.first { it.isDirectorView } }
        assertThat(unlockError).isNull()
        assertThat(unlocked.viewer).isEqualTo(StoryReader.Director)
        assertThat(unlocked.isSpoilerLocked).isFalse()
    }

    @Test
    fun `编排器模型失败时房间视图状态收到递增错误序号且消费后清空`() = runBlocking {
        val catalog = StoryCatalogRepository(db, avatarDir)
        val manager = StoryRoomManager(db, catalog)
        val room = manager.createRoom(
            StoryRoomDraft(
                title = "贝克街测试",
                participants = listOf(StoryParticipantDraft("夏洛克")),
                perspective = StoryPerspective.PLAYER,
                spoilerLocked = false,
                scheduling = StoryScheduling.MANUAL,
            ),
        )
        val actorId = db.storyRoomDao().getParticipants(room.sessionId).single().id
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> =
                flowOf(StoryLlmEvent.Error("未配置可用聊天模型"))
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway, StoryAccessPolicy(db))
        val snapshotService = StoryRoomSnapshotService(db, liveState = orchestrator.liveState)
        val vm = TheaterRoomViewModel(
            sessionId = room.sessionId,
            catalog = catalog,
            roomManager = manager,
            snapshotService = snapshotService,
            orchestrator = orchestrator,
            roomDao = db.storyRoomDao(),
            artifactDao = db.storyArtifactDao(),
            loadAgents = { emptyList() },
        )

        vm.uiState.first { it.snapshot != null }
        vm.triggerActor(actorId) {}
        val firstErr = withTimeout(5_000) { vm.uiState.first { !it.liveState.lastError.isNullOrBlank() } }
        assertThat(firstErr.liveState.lastError).contains("未配置可用聊天模型")
        val seq1 = firstErr.liveState.errorSeq
        assertThat(seq1).isGreaterThan(0L)

        vm.consumeError()
        val cleared = withTimeout(5_000) { vm.uiState.first { it.liveState.lastError == null } }
        assertThat(cleared.liveState.lastError).isNull()

        vm.triggerActor(actorId) {}
        val secondErr = withTimeout(5_000) { vm.uiState.first { it.liveState.errorSeq > seq1 && !it.liveState.lastError.isNullOrBlank() } }
        assertThat(secondErr.liveState.errorSeq).isGreaterThan(seq1)
    }
}
