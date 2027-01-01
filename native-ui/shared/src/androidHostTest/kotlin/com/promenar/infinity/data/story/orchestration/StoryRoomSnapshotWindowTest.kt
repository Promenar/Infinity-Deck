package com.promenar.infinity.data.story.orchestration

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryActorKind
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryExternalCollectionMount
import com.promenar.infinity.data.story.catalog.StoryExternalKnowledgeConfig
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StoryPortraitManifest
import com.promenar.infinity.data.story.catalog.StoryRoomConfig
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.catalog.StorySceneManifest
import com.promenar.infinity.data.story.catalog.effectivePortraitManifest
import com.promenar.infinity.data.story.catalog.portraitPng
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.external.StoryExternalTestLibrary
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.state.StoryBoardPartition
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import com.promenar.infinity.data.story.storage.StoryTurnCommitEntity
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRoomSnapshotWindowTest {
    @get:Rule val assets = TemporaryFolder()
    private lateinit var db: InfinityDatabase
    private lateinit var manager: StoryRoomManager
    private val checks = Channel<Unit>(Channel.UNLIMITED)
    private val projections = AtomicInteger()
    private val traceQueries = AtomicInteger()

    @Before fun openDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java,
        ).setQueryCallback(object : RoomDatabase.QueryCallback {
            override fun onQuery(sqlQuery: String, bindArgs: List<Any?>) {
                if (sqlQuery.contains("FROM messages WHERE session_id = ? ORDER BY id")) checks.trySend(Unit)
                if (sqlQuery.startsWith("SELECT * FROM story_state_board_versions") ||
                    (sqlQuery.startsWith("SELECT * FROM messages") && "ORDER BY created_at, rowid" in sqlQuery)
                ) projections.incrementAndGet()
                if (sqlQuery.contains("FROM story_artifacts") &&
                    StoryArtifactKind.RETRIEVAL_TRACE.name in bindArgs &&
                    ("turn-1" in bindArgs || "anchor_message_id IN" !in sqlQuery)
                ) traceQueries.incrementAndGet()
            }
        }, Executor { it.run() }).build()
        manager = StoryRoomManager(db, StoryCatalogRepository(db, assets.newFolder()))
    }

    @After fun closeDb() = db.close()

    @Test fun `相同房间窗口跨订阅复用投影且改写后失效`() = runBlocking<Unit> {
        val room = createRoom()
        val history = seedHistory(room, 2)
        val service = StoryRoomSnapshotService(db)
        suspend fun read() = checkNotNull(withTimeout(10_000) {
            service.observeRoomSnapshot(room.sessionId, StoryReader.Player, flowOf(60)).first()
        })
        val initial = read()
        val before = projections.get()
        assertSame(initial, read())
        assertEquals(before, projections.get())
        db.messageDao().updateEditedContentInSession(room.sessionId, history.last().id, "新正文")
        val edited = read()
        assertNotSame(initial, edited)
        assertEquals("新正文", edited.timeline.filterIsInstance<StoryTimelineItem.Visible>().last().content)
        assertTrue(projections.get() > before)
    }

    @Test fun `空立绘席位随角色卡更新刷新房间概览`() = runBlocking<Unit> {
        val cardId = "backdrop-card"
        val catalog = StoryCatalogRepository(db, assets.newFolder())
        catalog.saveCharacter(CharacterCardEntity(cardId, "演员", createdAt = 1, updatedAt = 1))
        val room = manager.createRoom(StoryRoomDraft("剧场", listOf(
            StoryParticipantDraft.host(),
            StoryParticipantDraft("演员", characterCardId = cardId),
        )))
        val rooms = db.storyRoomDao()
        val actor = rooms.getParticipants(room.sessionId).single { it.kind == "CHARACTER" }

        val states = Channel<StoryRoomOverviewItem>(Channel.UNLIMITED)
        val observer = launch {
            StoryRoomSnapshotService(db).observeRoomsOverview().collect { states.send(it.single()) }
        }
        try {
            suspend fun paths() = withTimeout(10_000) { states.receive() }.backdropMedia.map { it.path }
            assertEquals(emptyList<String>(), paths())
            val default = catalog.importPortraitAsset(portraitPng())
            catalog.setCharacterDefaultPortrait(cardId, default)
            assertEquals(listOf(File(default.path).canonicalPath), paths())
            val neutral = catalog.importPortraitAsset(portraitPng(96, 96))
            catalog.setCharacterExpressionPortrait(cardId, StoryMood.NEUTRAL, neutral)
            assertEquals(listOf(File(neutral.path).canonicalPath), paths())
            val synced = rooms.getParticipants(room.sessionId).single { it.kind == "CHARACTER" }
            assertEquals(StoryPortraitManifest(default, mapOf(StoryMood.NEUTRAL.key to neutral)), synced.effectivePortraitManifest())
            assertEquals(actor.snapshot(), synced.snapshot().copy(portraitManifest = actor.snapshot().portraitManifest))
            assertEquals(actor, synced.copy(characterSnapshotJson = actor.characterSnapshotJson, updatedAt = actor.updatedAt))
        } finally {
            observer.cancel()
        }
    }

    @Test fun `概览图片随视角刷新且仅取活跃分支`() = runBlocking<Unit> {
        val room = createRoom()
        val history = seedHistory(room, 2)
        val public = assets.newFile("public.png").canonicalPath
        val private = assets.newFile("private.png").canonicalPath
        val alternate = assets.newFile("alternate.png").canonicalPath
        db.withTransaction {
            db.messageDao().update(history.first().copy(images = public))
            db.messageDao().update(history.last().copy(images = private, visibleToJson = """["GM","PLAYER"]"""))
            db.messageDao().insert(history.last().copy(id = "alternate", images = alternate, createdAt = 3))
        }
        manager.setSpoilerLock(room.sessionId, true)
        val service = StoryRoomSnapshotService(db)
        suspend fun paths() = withTimeout(10_000) { service.observeRoomsOverview().first() }
            .single().backdropMedia.map { it.path }
        assertEquals(listOf(public), paths())
        manager.unlockSpoilers(room.sessionId)
        manager.setPerspective(room.sessionId, StoryPerspective.DIRECTOR)
        assertEquals(listOf(private, public), paths())
    }

    @Test fun `预览按房间和头修订隔离且流式吐字不重新投影`() = runBlocking<Unit> {
        val room = createRoom()
        val id = room.sessionId
        val (base, privateTail, oldHead) = seedHistory(room, 3)
        db.messageDao().update(privateTail.copy(visibleToJson = """["GM"]"""))
        val revision = db.storyRoomDao().getRoom(id)!!.headRevision
        val live = MutableStateFlow(StoryOrchestratorLiveState(activeSessionId = id))
        val service = StoryRoomSnapshotService(db, liveState = live)
        val snapshots = Channel<StoryRoomSnapshot>(Channel.UNLIMITED)
        val observer = launch {
            service.observeRoomSnapshot(id, StoryReader.Player).collect { it?.let { snapshot -> snapshots.send(snapshot) } }
        }
        try {
            suspend fun 下一快照() = withTimeout(10_000) { snapshots.receive() }
            val original = 下一快照()
            assertEquals(oldHead.id, original.room.activeHeadMessageId)
            val preview = StoryLiveBranchPreview(id, privateTail.id, revision)
            live.value = live.value.copy(branchPreview = preview)
            val shortened = 下一快照()
            assertEquals(listOf(base.id), shortened.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId })
            assertNull(shortened.room.activeHeadMessageId)
            assertNull(service.observeLiveState(id, StoryReader.Player).first().branchPreview)

            val before = projections.get()
            live.value = live.value.copy(streamingText = "新正文")
            assertNull(withTimeoutOrNull(100) { snapshots.receive() })
            assertEquals(before, projections.get())

            val newHead = oldHead.copy(id = "new-branch-head", parentMessageId = privateTail.id, content = "已经提交")
            db.withTransaction {
                db.messageDao().insert(newHead)
                val current = db.storyRoomDao().getRoom(id)!!
                db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = newHead.id, headRevision = revision + 1))
            }
            val committed = 下一快照()
            assertEquals(newHead.id, committed.room.activeHeadMessageId)
            assertEquals(preview, live.value.branchPreview)
            live.value = live.value.copy(branchPreview = null)
            assertNull(withTimeoutOrNull(100) { snapshots.receive() })

            val foreign = preview.copy(sessionId = "另一剧场", baseHeadRevision = revision + 1)
            val offBranch = preview.copy(baseMessageId = oldHead.id, baseHeadRevision = revision + 1)
            for (ignored in listOf(foreign, offBranch)) {
                live.value = live.value.copy(branchPreview = ignored)
                assertEquals(committed, service.observeRoomSnapshot(id, StoryReader.Player).first())
                assertNull(withTimeoutOrNull(100) { snapshots.receive() })
            }
        } finally {
            observer.cancel()
        }
    }

    @Test fun `其他会话和未挂载资料失效只检查房间指纹`() = runBlocking<Unit> {
        val files = StoryExternalTestLibrary(db)
        files.seed()
        val room = createRoom(StoryExternalKnowledgeConfig(
            enabled = true, collections = listOf(StoryExternalCollectionMount(files.work, cutoffDocId = files.first)),
        ))
        val history = seedHistory(room, 2)
        val states = Channel<StoryRoomSnapshot?>(Channel.UNLIMITED)
        val observer = launch {
            StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player, flowOf(60))
                .collect { states.send(it) }
        }
        try {
            suspend fun next() = checkNotNull(withTimeout(10_000) { states.receive() })
            val initial = next()
            assertEquals("第1章.md", initial.externalMountDiagnostics.single().cutoffTitle)

            suspend fun assertSkipped(mutate: suspend () -> Unit) {
                while (checks.tryReceive().isSuccess) Unit
                val before = projections.get()
                mutate()
                withTimeout(10_000) { checks.receive() }
                db.withTransaction { Unit }
                assertEquals(before, projections.get())
                assertNull(withTimeoutOrNull(100) { states.receive() })
            }

            assertSkipped {
                db.sessionDao().insert(SessionEntity("ordinary", "assistant", createdAt = 1, updatedAt = 1))
                db.messageDao().insert(MessageEntity("ordinary-line", "ordinary", "user", "别的会话", createdAt = 1))
            }
            assertSkipped {
                db.sessionDao().updateTitle("ordinary", "改名", 2)
                db.messageDao().updateEditedContentInSession("ordinary", "ordinary-line", "改写")
            }
            assertSkipped {
                db.withTransaction {
                    db.fileEntryDao().insertAbort(files.file("unmounted"))
                    db.openHelper.writableDatabase.execSQL("UPDATE kg_collections SET title='新共享库' WHERE id='shared'")
                }
            }

            val beforeEdit = projections.get()
            db.messageDao().updateEditedContentInSession(room.sessionId, history.first().id, "码头-1")
            val edited = next()
            assertEquals("码头-1", (edited.timeline.first() as StoryTimelineItem.Visible).content)
            assertTrue(projections.get() > beforeEdit)

            db.messageDao().update(history.first().copy(content = "码头-1", visibleToJson = """["GM"]"""))
            assertTrue(next().timeline.first() is StoryTimelineItem.HiddenPrivateEvent)

            db.fileEntryDao().update(files.file(files.first, "第一章.md", parent = files.folder))
            assertEquals("第一章.md", next().externalMountDiagnostics.single().cutoffTitle)
        } finally {
            observer.cancel()
        }
    }

    @Test fun `窗口外旧正文改写使摘要失效且完整判定日志保留旧骰子`() = runBlocking<Unit> {
        val room = createRoom()
        val id = room.sessionId
        val history = seedHistory(room, 150)
        val first = history.first()
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player)
        StoryRetrievalService(db).storeSummary(scope, listOf(first.id), "较早剧情摘要")
        db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity(
            "old-roll", id, first.id, "roll", "CHARACTER", first.storyParticipantId, "{}", "{}", createdAt = 1,
        ))
        db.storyArtifactDao().insertArtifact(StoryArtifactEntity(
            "old-trace", id, first.id, StoryArtifactKind.RETRIEVAL_TRACE.name, "PUBLIC", "trace", payloadJson = "{}", createdAt = 1,
        ))
        val head = history.last()
        val headTrace = StoryRetrievalTraceViews(StoryRetrievalTrace(memoryHitCount = 1), StoryRetrievalTrace())
        db.storyArtifactDao().insertArtifact(StoryArtifactEntity(
            "head-trace", id, head.id, StoryArtifactKind.RETRIEVAL_TRACE.name, "PUBLIC", "trace",
            payloadJson = Json.encodeToString(headTrace), createdAt = 150,
        ))
        val states = Channel<StoryRoomSnapshot?>(Channel.UNLIMITED)
        val service = StoryRoomSnapshotService(db)
        val observer = launch {
            service.observeRoomSnapshot(id, StoryReader.Player, flowOf(60)).collect { states.send(it) }
        }
        try {
            val before = checkNotNull(withTimeout(10_000) { states.receive() })
            assertEquals("较早剧情摘要", before.activeSummary?.text)
            assertEquals("old-roll", before.diceLog.single().id)
            assertEquals("turn-91", (before.timeline.first() as StoryTimelineItem.Visible).messageId)
            assertEquals(0, traceQueries.get())
            db.messageDao().updateEditedContentInSession(id, first.id, "码头-1")
            val after = checkNotNull(withTimeout(10_000) { states.receive() })
            assertNull(after.activeSummary)
            assertEquals(before.timeline, after.timeline)
            assertEquals(before.diceLog, after.diceLog)
            assertEquals(0, traceQueries.get())

            db.withTransaction {
                db.storyArtifactDao().insertTurnCommit(StoryTurnCommitEntity(head.id, id, voiceId = "voice", createdAt = 150))
                db.storyArtifactDao().insertDiceRoll(StoryDiceRollEntity(
                    "head-roll", id, head.id, "roll", "GM", head.storyParticipantId, "{}", "{}", createdAt = 150,
                ))
                db.openHelper.writableDatabase.execSQL("UPDATE story_artifacts SET payload_json = ? WHERE id = 'head-trace'",
                    arrayOf(Json.encodeToString(headTrace.copy(publicTrace = headTrace.publicTrace.copy(memoryHitCount = 2)))))
            }
            val refreshed = checkNotNull(withTimeout(10_000) { states.receive() })
            assertEquals(setOf("old-roll", "head-roll"), refreshed.diceLog.map { it.id }.toSet())
            val updated = refreshed.timeline.last() as StoryTimelineItem.Visible
            assertEquals("voice", updated.speechOverride?.voiceId)
            assertEquals("head-roll", updated.diceRolls.single().id)
            assertEquals(2, updated.retrievalTrace?.memoryHitCount)
            assertEquals(0, traceQueries.get())
        } finally {
            observer.cancel()
        }
    }

    @Test fun `分页保留完整房间元数据并以视角可呈现的活跃链计数`() = runBlocking<Unit> {
        val room = createRoom()
        val id = room.sessionId
        val history = seedHistory(room, 150)
        val first = history.first()
        val head = history.last()
        val seat = requireNotNull(first.storyParticipantId)
        val artifacts = db.storyArtifactDao()
        artifacts.insertStateVersion(StoryStateBoardVersionEntity("early-state", id, first.id, "MANUAL",
            Json.encodeToString(StoryStateBoardEnvelope(shared = StoryBoardPartition(StateBoard("旧状态板", emptyList())))), 1))
        val mood = StoryMood.entries.first().key
        artifacts.insertArtifact(StoryArtifactEntity("early-expression", id, first.id, EXPRESSION_EVENT_KIND,
            "PUBLIC", "expression:$seat", payloadJson = Json.encodeToString(StoryExpressionEvent(seat, mood)), createdAt = 1))
        val scope = StoryAccessPolicy(db).openScope(id, StoryReader.Player, StoryReader.Player)
        StoryRetrievalService(db).storeSummary(scope, listOf(first.id), "较早摘要")
        StoryGraphService(db).record(scope, listOf(first.id), listOf(StoryGraphFact("灯塔", "邻近", "码头")))
        artifacts.insertArtifact(StoryArtifactEntity("choices", id, head.id, StoryArtifactKind.QUICK_CHOICES.name,
            "PUBLIC", "choices", payloadJson = """["进入灯塔"]""", createdAt = 150))

        val service = StoryRoomSnapshotService(db)
        val full = checkNotNull(service.observeRoomSnapshot(id, StoryReader.Player).first())
        assertEquals(150, full.totalTimelineCount)
        assertFalse(full.hasOlderTimeline)
        assertEquals("旧状态板", full.stateBoard.shared.title)
        assertTrue(full.graph.edges.isNotEmpty())
        assertEquals(mood, full.actorMoods[seat])
        assertTrue(full.hasStoryTurns)
        assertEquals(listOf("进入灯塔"), full.quickChoices)
        assertEquals("较早摘要", full.activeSummary?.text)

        val limit = MutableStateFlow(60)
        val states = Channel<StoryRoomSnapshot?>(Channel.UNLIMITED)
        val observer = launch {
            service.observeRoomSnapshot(id, StoryReader.Player, limit).collect { states.send(it) }
        }
        try {
            for ((requested, size) in listOf(60 to 60, 120 to 120, 180 to 150)) {
                limit.value = requested
                val page = checkNotNull(withTimeout(10_000) { states.receive() })
                assertEquals(full.timeline.takeLast(size), page.timeline)
                assertEquals(full, page.copy(timeline = full.timeline, hasOlderTimeline = false))
                assertEquals(size < 150, page.hasOlderTimeline)
            }
        } finally {
            observer.cancel()
        }

        // 私密旁白不会生成占位，合法的 NPC 私聊保留占位，分支外发言不占窗口。
        val fork = history[139]
        val branch = listOf(
            fork.copy(id = "hidden-narrator", parentMessageId = fork.id, storyAuthorKind = "NARRATOR",
                storyParticipantId = null, visibleToJson = """["GM"]""", createdAt = 151),
            first.copy(id = "private-actor", parentMessageId = "hidden-narrator",
                visibleToJson = """["GM"]""", createdAt = 152),
            fork.copy(id = "branch-head", parentMessageId = "private-actor", createdAt = 153),
        )
        db.withTransaction {
            db.messageDao().insertAll(branch)
            val current = checkNotNull(db.storyRoomDao().getRoom(id))
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = branch.last().id, headRevision = 2))
        }
        val player = checkNotNull(service.observeRoomSnapshot(id, StoryReader.Player, flowOf(60)).first())
        assertEquals(142, player.totalTimelineCount)
        assertEquals(60, player.timeline.size)
        assertEquals("turn-83", (player.timeline.first() as StoryTimelineItem.Visible).messageId)
        assertTrue(player.timeline[58] is StoryTimelineItem.HiddenPrivateEvent)
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val director = checkNotNull(service.observeRoomSnapshot(id, StoryReader.Director, flowOf(60)).first())
        assertEquals(143, director.totalTimelineCount)
        assertEquals("turn-84", (director.timeline.first() as StoryTimelineItem.Visible).messageId)
        assertEquals(listOf("hidden-narrator", "private-actor", "branch-head"),
            director.timeline.takeLast(3).filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId })
    }

    @Test fun `全量入口兼容超过 SQLite 窗口明细绑定上限的历史`() = runBlocking<Unit> {
        val room = createRoom()
        seedHistory(room, 1_001)
        val full = withTimeout(20_000) {
            checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player).first())
        }
        assertEquals(1_001, full.timeline.size)
        assertEquals(1_001, full.totalTimelineCount)
        assertFalse(full.hasOlderTimeline)
    }

    @Test fun `模型上下文实际长度变化即刷新预算`() = runBlocking<Unit> {
        val room = createRoom()
        val actor = db.storyRoomDao().getParticipants(room.sessionId).single { it.kind == "CHARACTER" }
        db.storyRoomDao().saveParticipant(actor.copy(modelId = "actor-model"))
        val changes = MutableStateFlow(0L)
        val length = AtomicInteger(32_000)
        val gateway = object : StoryLlmGateway {
            override fun modelContextLength(modelId: String?) = if (modelId == "actor-model") length.get() else 128_000
            override suspend fun stream(request: StoryLlmRequest) = flowOf(StoryLlmEvent.Completed)
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
        val service = StoryRoomSnapshotService(db, gateway = gateway, modelChanges = changes)
        val states = Channel<StoryRoomSnapshot?>(Channel.UNLIMITED)
        val observer = launch {
            service.observeRoomSnapshot(room.sessionId, StoryReader.Player).collect { states.send(it) }
        }
        try {
            suspend fun budget(): Int {
                val snapshot = checkNotNull(withTimeout(10_000) { states.receive() })
                assertEquals(128_000, snapshot.contextBudget.modelContextLength)
                return snapshot.contextUsage.maxTokens
            }
            assertEquals(32_000, budget())
            length.set(64_000)
            changes.value++
            assertEquals(64_000, budget())
        } finally {
            observer.cancel()
        }
    }

    @Test fun `房间快照计算场景图片存在状态且渐进窗口先发L0基础态再发L1完整态`() = runBlocking<Unit> {
        val files = StoryExternalTestLibrary(db)
        files.seed()
        val room = createRoom(StoryExternalKnowledgeConfig(
            enabled = true,
            collections = listOf(StoryExternalCollectionMount(files.work, cutoffDocId = files.first)),
        ))
        seedHistory(room, 2)
        val sceneFile = assets.newFile("scene-bg.png").apply { writeBytes(portraitPng()) }
        val manifestJson = storySnapshotJson.encodeToString(
            StorySceneManifest(default = StoryPortraitAsset(sceneFile.absolutePath)),
        )
        db.storySceneAssetDao().insertRoomScene(
            SessionSceneAssetEntity(
                id = "scene-binding-1",
                sessionId = room.sessionId,
                name = "港口夜雾",
                manifestJson = manifestJson,
                createdAt = 1L,
                updatedAt = 1L,
            ),
        )
        val currentRoom = checkNotNull(db.storyRoomDao().getRoom(room.sessionId))
        db.storyRoomDao().updateRoom(currentRoom.copy(activeSceneBindingId = "scene-binding-1"))

        val service = StoryRoomSnapshotService(db)
        val progressiveItems = Channel<StoryRoomSnapshot>(Channel.UNLIMITED)
        val observer = launch {
            service.observeRoomSnapshotWindow(room.sessionId, StoryReader.Player, flowOf(60), progressive = true)
                .collect { window -> window.snapshot?.let { progressiveItems.send(it) } }
        }
        try {
            val l0 = withTimeout(10_000) { progressiveItems.receive() }
            assertTrue(l0.activeSceneImageExists)
            assertEquals("scene-binding-1", l0.activeSceneBindingId)
            assertEquals(2, l0.timeline.size)
            assertTrue(l0.externalMountDiagnostics.isEmpty())

            val l1 = withTimeout(10_000) { progressiveItems.receive() }
            assertTrue(l1.activeSceneImageExists)
            assertEquals("第1章.md", l1.externalMountDiagnostics.single().cutoffTitle)
        } finally {
            observer.cancel()
        }

        // 删除场景图片文件后，新服务读取应如实报告 activeSceneImageExists == false。
        assertTrue(sceneFile.delete())
        val afterDelete = checkNotNull(
            withTimeout(10_000) {
                StoryRoomSnapshotService(db).observeRoomSnapshot(room.sessionId, StoryReader.Player, flowOf(60)).first()
            },
        )
        assertFalse(afterDelete.activeSceneImageExists)
    }

    private suspend fun createRoom(external: StoryExternalKnowledgeConfig = StoryExternalKnowledgeConfig()) =
        manager.createRoom(StoryRoomDraft("剧场", listOf(
            StoryParticipantDraft.host(), StoryParticipantDraft("演员", StoryActorKind.CHARACTER),
        ), roomConfig = StoryRoomConfig(graphEnabled = true, quickChoicesEnabled = true, externalKnowledge = external)))

    private suspend fun seedHistory(room: StoryRoomEntity, count: Int): List<MessageEntity> = db.withTransaction {
        val seats = db.storyRoomDao().getParticipants(room.sessionId)
        val actor = seats.single { it.kind == "CHARACTER" }
        val gm = seats.single { it.kind == "GM" }
        val history = (1..count).map { index ->
            val seat = if (index == count) gm else actor
            MessageEntity("turn-$index", room.sessionId, "assistant", "灯塔-$index", createdAt = index.toLong(),
                storyAuthorKind = seat.kind, storyParticipantId = seat.id,
                parentMessageId = if (index == 1) null else "turn-${index - 1}")
        }
        db.messageDao().insertAll(history)
        db.storyRoomDao().updateRoom(room.copy(activeHeadMessageId = history.last().id, headRevision = 1))
        history
    }
}
