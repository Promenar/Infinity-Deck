package com.promenar.infinity.ui.story

import android.content.Context
import androidx.compose.runtime.saveable.SaverScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.R
import com.promenar.infinity.resources.*
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.catalog.SupportState
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryDefaultModelStore
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantPatch
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitDisplayMode
import com.promenar.infinity.data.story.catalog.StoryPortraitMediaKind
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StoryScheduling
import com.promenar.infinity.data.story.catalog.playerProfile
import com.promenar.infinity.data.story.catalog.profile
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.orchestration.StoryLlmEvent
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryLlmRequest
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRouterRequest
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.SettingsBackStack
import com.promenar.infinity.navigation.TheaterPaneTarget
import com.promenar.infinity.navigation.parseTheaterPaneTarget
import com.promenar.infinity.navigation.takeTheaterPageAboveMainTabs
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
import kotlinx.coroutines.launch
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
            theaterDetailRoute = NavDestinations.theaterLorebookEdit("book-7"),
        )
        val scope = SaverScope { true }
        val saved = with(MainTabsState.Saver) { scope.save(original) }!!
        val restored = MainTabsState.Saver.restore(saved)!!

        assertThat(restored.selectedTab).isEqualTo(AppTab.THEATER)
        assertThat(restored.theaterRoomId).isEqualTo("room-42")
        assertThat(restored.theaterDetailRoute).isEqualTo("theater_lorebook_edit?bookId=book-7")
    }

    @Test
    fun `展开折叠屏时剧场整页路由应正确解析并收回右列，非剧场路由保持原栈`() {
        assertThat(parseTheaterPaneTarget("theater_room/room-9")).isEqualTo(TheaterPaneTarget.Room("room-9"))
        assertThat(parseTheaterPaneTarget("theater_create_room")).isEqualTo(TheaterPaneTarget.CreateRoom)
        assertThat(parseTheaterPaneTarget("theater_create_novel_room")).isEqualTo(TheaterPaneTarget.CreateNovelRoom)
        assertThat(parseTheaterPaneTarget("theater_character_edit")).isEqualTo(TheaterPaneTarget.EditCharacter(null))
        assertThat(parseTheaterPaneTarget("theater_character_edit?cardId=card-1")).isEqualTo(TheaterPaneTarget.EditCharacter("card-1"))
        assertThat(parseTheaterPaneTarget("theater_lorebook_edit?bookId=book-2")).isEqualTo(TheaterPaneTarget.EditLorebook("book-2"))
        assertThat(parseTheaterPaneTarget("default_models")).isNull()

        val theaterStack = mutableListOf(NavDestinations.MAIN_TAB_SCAFFOLD, "theater_room/room-9")
        val fakeBackStack = object : SettingsBackStack {
            override val topRoute: String? get() = theaterStack.lastOrNull()
            override val hasPrevious: Boolean get() = theaterStack.size > 1
            override fun pop() { theaterStack.removeAt(theaterStack.lastIndex) }
            override fun push(route: String) { theaterStack.add(route) }
        }
        assertThat(fakeBackStack.takeTheaterPageAboveMainTabs()).isEqualTo("theater_room/room-9")
        assertThat(theaterStack).containsExactly(NavDestinations.MAIN_TAB_SCAFFOLD)

        // 栈顶包含非剧场页面时必须原样回滚不吞路由
        theaterStack.add("theater_room/room-9")
        theaterStack.add(NavDestinations.DEFAULT_MODELS)
        assertThat(fakeBackStack.takeTheaterPageAboveMainTabs()).isNull()
        assertThat(theaterStack).containsExactly(
            NavDestinations.MAIN_TAB_SCAFFOLD,
            "theater_room/room-9",
            NavDestinations.DEFAULT_MODELS,
        ).inOrder()
    }

    @Test
    fun `头像首字与调度文案映射应正确处理中英文与分隔点`() {
        assertThat(theaterActorInitial("守塔人·老陈")).isEqualTo("老")
        assertThat(theaterActorInitial("艾琳")).isEqualTo("艾")
        assertThat(theaterActorInitial("雾港主持", isGm = true)).isEqualTo("主")
        assertThat(parseCardTags("""["克苏鲁", "调查员", ""]""")).containsExactly("克苏鲁", "调查员").inOrder()
        assertThat(schedulingLabelRes("GM_LED")).isEqualTo(Res.string.theater_schedule_gm_led)
        assertThat(schedulingShortLabelRes("ROUND_ROBIN")).isEqualTo(Res.string.theater_schedule_short_round_robin)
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

    @Test
    fun `剧场大厅支持按多世界观筛选房间并同步剧场默认模型`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("theater_ui_logic_hub_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val defaultStore = StoryDefaultModelStore(prefs)
        val catalog = StoryCatalogRepository(db, avatarDir)
        val manager = StoryRoomManager(db, catalog)
        val bookA = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("e1", content = "雾港设定")), name = "雾港克苏鲁"))
        val bookB = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("e2", content = "赛博设定")), name = "赛博新港"))
        manager.createRoom(StoryRoomDraft("雾港第七夜", listOf(StoryParticipantDraft("艾琳")), lorebookIds = listOf(bookA.id)))
        manager.createRoom(StoryRoomDraft("九号诊所", listOf(StoryParticipantDraft("义体医生")), lorebookIds = listOf(bookB.id)))

        val vm = TheaterHubViewModel(
            catalog = catalog,
            roomManager = manager,
            snapshotService = StoryRoomSnapshotService(db, defaultModels = defaultStore.state),
            defaultModelStore = defaultStore,
            loadAgents = { emptyList() },
        )

        assertThat(TheaterHubUiState().isLoading).isTrue()
        val initial = withTimeout(5_000) { vm.uiState.first { it.rooms.size == 2 } }
        assertThat(initial.isLoading).isFalse()
        assertThat(initial.roomLorebookFilters.map { it.title }).containsExactly("雾港克苏鲁", "赛博新港")
        assertThat(initial.lorebookRoomCounts[bookA.id]).isEqualTo(1)
        assertThat(initial.lorebookRoomCounts[bookB.id]).isEqualTo(1)

        vm.selectLorebookFilter(bookA.id)
        val filtered = withTimeout(5_000) { vm.uiState.first { it.rooms.size == 1 } }
        assertThat(filtered.rooms.single().title).isEqualTo("雾港第七夜")
        assertThat(filtered.totalRoomCount).isEqualTo(2)

        vm.setDefaultChatModel("gemini-3.5-flash")
        vm.setDefaultHostModel("deepseek-v4.1")
        vm.setDefaultSpeechModel("tts-pro")
        val updatedModels = withTimeout(5_000) {
            vm.uiState.first {
                it.defaultModels.chatModelId == "gemini-3.5-flash" &&
                    it.defaultModels.hostModelId == "deepseek-v4.1" &&
                    it.defaultModels.speechModelId == "tts-pro"
            }
        }
        assertThat(updatedModels.defaultModels.chatModelId).isEqualTo("gemini-3.5-flash")
        assertThat(updatedModels.defaultModels.hostModelId).isEqualTo("deepseek-v4.1")
        assertThat(updatedModels.defaultModels.speechModelId).isEqualTo("tts-pro")

        vm.setDefaultHostModel(null)
        val clearedHost = withTimeout(5_000) { vm.uiState.first { it.defaultModels.hostModelId == null } }
        assertThat(clearedHost.defaultModels.hostModelId).isNull()
        assertThat(clearedHost.defaultModels.chatModelId).isEqualTo("gemini-3.5-flash")
    }

    @Test
    fun `房间视图支持模型与世界书热更新以及玩家与NPC人设房内热改`() = runBlocking {
        val catalog = StoryCatalogRepository(db, avatarDir)
        val manager = StoryRoomManager(db, catalog)
        val card = catalog.saveCharacter(CharacterCardEntity("card-1", "老陈", description = "原简介", createdAt = 1, updatedAt = 1))
        val persona = catalog.savePersona(PlayerPersonaEntity("p-1", "林舟", description = "夜间记者", defaultSlot = 1, createdAt = 1, updatedAt = 1))
        val book = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("e1", content = "灯塔规则")), name = "灯塔手册"))
        val room = manager.createRoom(
            StoryRoomDraft(
                title = "灯塔夜话",
                participants = listOf(catalog.buildCharacterParticipantSnapshot(card.id), StoryParticipantDraft("艾琳")),
                playerPersonaId = persona.id,
                perspective = StoryPerspective.DIRECTOR,
            ),
        )
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> =
                flowOf(StoryLlmEvent.TextDelta("收到"), StoryLlmEvent.Completed)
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

        val initial = withTimeout(5_000) { vm.uiState.first { it.snapshot != null } }
        val chenSeat = initial.snapshot!!.participants.first { it.displayName == "老陈" }

        vm.updateRoomModel("room-model-1") {}
        val withModel = withTimeout(5_000) { vm.uiState.first { it.snapshot?.session?.modelId == "room-model-1" } }
        assertThat(withModel.snapshot?.session?.modelId).isEqualTo("room-model-1")

        val boundDone = CompletableDeferred<Unit>()
        vm.bindLorebook(book.id, onSuccess = { boundDone.complete(Unit) }, onError = {})
        withTimeout(5_000) { boundDone.await() }
        val withBook = withTimeout(5_000) { vm.uiState.first { it.snapshot?.lorebookInfos?.size == 1 } }
        assertThat(withBook.snapshot?.lorebookInfos?.single()?.title).isEqualTo("灯塔手册")

        val personaDone = CompletableDeferred<Unit>()
        vm.updateRoomPlayerPersona("林舟·受伤", "右臂包扎中", null, writeBackToLibrary = false, onSuccess = { personaDone.complete(Unit) }, onError = {})
        withTimeout(5_000) { personaDone.await() }
        val withPersona = withTimeout(5_000) { vm.uiState.first { it.snapshot?.room?.playerProfile()?.name == "林舟·受伤" } }
        assertThat(withPersona.snapshot?.room?.playerProfile()?.description).isEqualTo("右臂包扎中")
        assertThat(catalog.getPersona(persona.id)?.name).isEqualTo("林舟")

        val seatDone = CompletableDeferred<Unit>()
        vm.updateParticipantInRoom(
            participantId = chenSeat.id,
            patch = StoryParticipantPatch(
                displayName = "守塔人·老陈",
                description = "已出海采购煤油",
                modelId = "npc-model-1",
                updateModelId = true,
                present = false,
                absenceNote = "前往港城采购煤油",
            ),
            writeBackToLibrary = false,
            onSuccess = { seatDone.complete(Unit) },
            onError = {},
        )
        withTimeout(5_000) { seatDone.await() }
        val afterSeat = withTimeout(5_000) {
            vm.uiState.first { state ->
                state.snapshot?.participants?.any { it.id == chenSeat.id && it.presence == "ABSENT" } == true
            }
        }
        val updatedChen = afterSeat.snapshot!!.participants.first { it.id == chenSeat.id }
        assertThat(updatedChen.displayName).isEqualTo("守塔人·老陈")
        assertThat(updatedChen.modelId).isEqualTo("npc-model-1")
        assertThat(updatedChen.profile().absenceNote).isEqualTo("前往港城采购煤油")
        assertThat(catalog.getCharacter(card.id)?.name).isEqualTo("老陈")
    }

    @Test
    fun `剧场聊天模型过滤应排除未分类嵌入重排多媒体与不可路由模型`() {
        val models = listOf(
            ModelInfo(id = "p1:gemini-3.8-flash", name = "Gemini 3.8 Flash", description = "", type = "chat", enabled = true, chatEndpointCompatible = SupportState.SUPPORTED),
            ModelInfo(id = "p1:deepseek-r1", name = "DeepSeek R1", description = "", type = "reasoning", enabled = true, chatEndpointCompatible = SupportState.SUPPORTED),
            ModelInfo(id = "p1:custom-local", name = "Custom Local", description = "", type = "unknown", enabled = true, chatEndpointCompatible = SupportState.UNKNOWN),
            ModelInfo(id = "p1:bge-m3", name = "BAAI/bge-m3", description = "", type = "embedding", enabled = true, chatEndpointCompatible = SupportState.UNSUPPORTED),
            ModelInfo(id = "p1:bge-reranker-v2-m3", name = "BGE Reranker V2 M3", description = "", type = "rerank", enabled = true, chatEndpointCompatible = SupportState.UNSUPPORTED),
            ModelInfo(id = "p1:unknown-nonchat", name = "NonChat Endpoint", description = "", type = "unknown", enabled = true, chatEndpointCompatible = SupportState.UNSUPPORTED),
            ModelInfo(id = "p1:minimax-h3", name = "MiniMax H3", description = "", remoteModelId = "MiniMax-H3", type = "unknown", enabled = true, chatEndpointCompatible = SupportState.UNKNOWN),
            ModelInfo(id = "p1:tts-1", name = "TTS-1", description = "", remoteModelId = "tts-1", type = "speech", enabled = true, chatEndpointCompatible = SupportState.UNSUPPORTED),
            ModelInfo(id = "p1:disabled-chat", name = "Disabled Chat", description = "", type = "chat", enabled = false, chatEndpointCompatible = SupportState.SUPPORTED),
        )

        assertThat(models.theaterChatModels().map { it.id })
            .containsExactly("p1:gemini-3.8-flash", "p1:deepseek-r1")
            .inOrder()
        assertThat(models.theaterSpeechModels().map { it.id })
            .containsExactly("p1:tts-1")
    }

    @Test
    fun `立绘表情文件名智能匹配与动静分类应覆盖中英文与三种素材类型`() {
        assertThat(matchMoodFromFileName("irene_happy.webp")).isEqualTo(StoryMood.HAPPY)
        assertThat(matchMoodFromFileName("艾琳-惊讶-循环.mp4")).isEqualTo(StoryMood.SURPRISED)
        assertThat(matchMoodFromFileName("serious_pose.png")).isEqualTo(StoryMood.SERIOUS)
        assertThat(matchMoodFromFileName("害羞紧张.gif")).isEqualTo(StoryMood.NERVOUS)
        assertThat(matchMoodFromFileName("愤怒.png")).isEqualTo(StoryMood.ANGRY)
        assertThat(matchMoodFromFileName("难过.webp")).isEqualTo(StoryMood.SAD)
        assertThat(matchMoodFromFileName("default_idle.png")).isEqualTo(StoryMood.NEUTRAL)
        assertThat(matchMoodFromFileName("IMG_20261206.png")).isNull()

        assertThat(StoryPortraitAsset("/a.png", StoryPortraitMediaKind.STATIC_IMAGE).isDynamicMotion()).isFalse()
        assertThat(StoryPortraitAsset("/a.webp", StoryPortraitMediaKind.ANIMATED_IMAGE).isDynamicMotion()).isTrue()
        assertThat(StoryPortraitAsset("/a.mp4", StoryPortraitMediaKind.LOOP_VIDEO).isDynamicMotion()).isTrue()

        assertThat(storyPortraitModeLabelRes(StoryPortraitDisplayMode.AMBIENT)).isEqualTo(Res.string.theater_portrait_mode_ambient)
        assertThat(storyPortraitModeLabelRes(StoryPortraitDisplayMode.INLINE_CARD)).isEqualTo(Res.string.theater_portrait_mode_inline)
        assertThat(storyPortraitModeLabelRes(StoryPortraitDisplayMode.OFF)).isEqualTo(Res.string.theater_portrait_mode_off)
    }

    @Test
    fun `房间视图支持消息编辑重生成删除与私聊结算世界效果开关联动`() = runBlocking {
        val catalog = StoryCatalogRepository(db, avatarDir)
        val manager = StoryRoomManager(db, catalog)
        val room = manager.createRoom(
            StoryRoomDraft(
                title = "全球游戏化测试",
                participants = listOf(
                    StoryParticipantDraft.host(),
                    StoryParticipantDraft("系统"),
                ),
                perspective = StoryPerspective.PLAYER,
                spoilerLocked = false,
                scheduling = StoryScheduling.GM_LED,
                opening = "开场锚点",
            ),
        )
        var callIndex = 0
        val gateway = object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> {
                val n = ++callIndex
                val isWorldSettlement = request.messages.any { it.content.contains("玩家授权世界结算") }
                if (isWorldSettlement && request.tools.isNotEmpty() && request.messages.last().role != "tool") {
                    return flowOf(
                        StoryLlmEvent.ToolCall(
                            ProtocolToolCall(
                                id = "ws-$n",
                                name = "state_define",
                                arguments = """{"target":"shared","title":"场景","fields":[{"label":"供电","key":"power","type":"text","value":"闪断"}]}""",
                            ),
                        ),
                        StoryLlmEvent.Completed,
                    )
                }
                val text = if (isWorldSettlement || request.messages.any { it.content.contains("已核准的公开外在后果") }) {
                    "站台灯管闪了一下，地面震动片刻。"
                } else {
                    "第 $n 次回复"
                }
                return flowOf(StoryLlmEvent.TextDelta(text), StoryLlmEvent.Completed)
            }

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

        val collectorJob = launch { vm.uiState.collect {} }
        try {
        val initial = withTimeout(5_000) { vm.uiState.first { it.snapshot != null } }
        val systemSeat = initial.snapshot!!.participants.first { it.displayName == "系统" }

        // 1. 公开模式下结算开关不会生效；切到私聊模式后可开启，切回公开后自动重置
        vm.toggleSettleWorldEffects()
        assertThat(vm.uiState.value.settleWorldEffects).isFalse()

        vm.setComposerMode(TheaterComposerMode.PRIVATE)
        vm.setSettleWorldEffects(true)
        val privateReady = withTimeout(5_000) {
            vm.uiState.first { it.composerMode == TheaterComposerMode.PRIVATE && it.settleWorldEffects }
        }
        assertThat(privateReady.privateTargetIds).contains(systemSeat.id)

        // 发送带世界结算的私聊：应提交玩家私聊 + NPC 私聊回复 + 旁白公开外在后果
        vm.setDraftText("请帮我扫描周围能量波动")
        var sendErr: String? = null
        vm.send { sendErr = it }
        val afterPrivateSettle = withTimeout(5_000) {
            vm.uiState.first { s ->
                s.liveState.activeSessionId == null && s.snapshot?.timeline.orEmpty()
                    .filterIsInstance<StoryTimelineItem.Visible>()
                    .any { it.authorKind == "NARRATOR" && it.content.contains("地面震动") }
            }
        }
        assertThat(sendErr).isNull()
        val visibleAfterSettle = afterPrivateSettle.snapshot!!.timeline.filterIsInstance<StoryTimelineItem.Visible>()
        val playerMsg = visibleAfterSettle.first { it.authorKind == "PLAYER" }
        val narratorMsg = visibleAfterSettle.last { it.authorKind == "NARRATOR" }
        assertThat(playerMsg.canEdit).isTrue()
        assertThat(playerMsg.canDelete).isTrue()
        assertThat(playerMsg.canRegenerate).isTrue()
        assertThat(playerMsg.canSettleWorldEffects).isTrue()

        // 2. 编辑旁白形成同父分支（branchCount == 2）
        val editedDone = CompletableDeferred<Unit>()
        vm.editMessage(narratorMsg.messageId, "站台顶灯彻底熄灭，空气里浮起静电。", onSuccess = { editedDone.complete(Unit) },
            onError = { editedDone.completeExceptionally(AssertionError(it)) })
        withTimeout(5_000) { editedDone.await() }
        val afterEdit = withTimeout(5_000) {
            vm.uiState.first { s ->
                s.snapshot?.timeline.orEmpty()
                    .filterIsInstance<StoryTimelineItem.Visible>()
                    .any { it.content.contains("顶灯彻底熄灭") && it.branchCount == 2 }
            }
        }
        val editedNarratorMsg = afterEdit.snapshot!!.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            .last { it.content.contains("顶灯彻底熄灭") }
        assertThat(editedNarratorMsg.branchCount).isEqualTo(2)

        // 3. 删除玩家消息：级联清理后续私聊与结算，活跃头回退至开场锚点
        val deletedDone = CompletableDeferred<Unit>()
        vm.deleteMessage(playerMsg.messageId, onSuccess = { deletedDone.complete(Unit) }, onError = {})
        withTimeout(5_000) { deletedDone.await() }
        val afterDelete = withTimeout(5_000) {
            vm.uiState.first { s ->
                s.snapshot?.timeline.orEmpty()
                    .filterIsInstance<StoryTimelineItem.Visible>()
                    .none { it.authorKind == "PLAYER" }
            }
        }
        assertThat(
            afterDelete.snapshot!!.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.content },
        ).containsExactly("开场锚点")

        // 4. 切回公开模式自动复位结算世界效果开关
        vm.setComposerMode(TheaterComposerMode.PUBLIC)
        val resetState = withTimeout(5_000) {
            vm.uiState.first { it.composerMode == TheaterComposerMode.PUBLIC && !it.settleWorldEffects }
        }
        assertThat(resetState.settleWorldEffects).isFalse()
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `扁平模型继承副文与内嵌原指令标题应避免嵌套括号与重复正文`() {
        assertThat(formatTheaterModelFollowLabel("跟随房间", "Qwen3.8 Flash Next"))
            .isEqualTo("跟随房间 · Qwen3.8 Flash Next")
        assertThat(formatTheaterModelFollowLabel("跟随剧场默认", "   "))
            .isEqualTo("跟随剧场默认")
        assertThat(formatTheaterModelFollowLabel("跟随剧场默认", null))
            .isEqualTo("跟随剧场默认")

        // 折叠态优先展示短选项标签，无标签时展示原指令
        assertThat(
            resolveAttachedIntentHeaderText(
                intentPrefix = "原指令",
                choiceLabel = "去仓库盘货",
                sourceIntent = "把苏晚安顿在屋里，去东区仓库查柴油和货车。",
                expanded = false,
            ),
        ).isEqualTo("原指令 · 去仓库盘货")
        assertThat(
            resolveAttachedIntentHeaderText(
                intentPrefix = "原指令",
                choiceLabel = null,
                sourceIntent = "把苏晚安顿在屋里，去东区仓库查柴油和货车。",
                expanded = false,
            ),
        ).isEqualTo("原指令 · 把苏晚安顿在屋里，去东区仓库查柴油和货车。")

        // 展开态无独立短标签或短标签与原指令相同时，标题退回「原指令」杜绝重复正文
        assertThat(
            resolveAttachedIntentHeaderText(
                intentPrefix = "原指令",
                choiceLabel = null,
                sourceIntent = "把苏晚安顿在屋里，去东区仓库查柴油和货车。",
                expanded = true,
            ),
        ).isEqualTo("原指令")
        assertThat(
            resolveAttachedIntentHeaderText(
                intentPrefix = "原指令",
                choiceLabel = "去仓库盘货",
                sourceIntent = "去仓库盘货",
                expanded = true,
            ),
        ).isEqualTo("原指令")
        assertThat(
            resolveAttachedIntentHeaderText(
                intentPrefix = "原指令",
                choiceLabel = "去仓库盘货",
                sourceIntent = "把苏晚安顿在屋里，去东区仓库查柴油和货车。",
                expanded = true,
            ),
        ).isEqualTo("原指令 · 去仓库盘货")
    }
}
