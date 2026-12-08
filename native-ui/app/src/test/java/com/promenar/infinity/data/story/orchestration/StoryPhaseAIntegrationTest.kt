package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.backup.*
import java.io.ByteArrayOutputStream
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.graph.StoryGraphFact
import com.promenar.infinity.data.story.graph.StoryGraphService
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryPhaseAIntegrationTest : StoryTestRoom() {
    private val rooms get() = db.storyRoomDao()
    private val artifacts get() = db.storyArtifactDao()
    private val access by lazy { StoryAccessPolicy(db) }
    private val retrieval by lazy { StoryRetrievalService(db) }
    private val graph by lazy { StoryGraphService(db) }
    private val builder by lazy { StoryTurnContextBuilder(db, retrieval, graph) }

    @Test fun `公开分支的结算与检索只读取父分支且各分支投影可往返`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("城门剧场", listOf(actor("主持", true)),
            opening = "城门", roomConfig = StoryRoomConfig(graphEnabled = true)))
        val id = room.sessionId
        val gm = rooms.getParticipants(id).single()
        val gateway = Gateway()
        var branch = "甲线"
        gateway.respond = { request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            if (branch == "乙线") assertFalse(prompt.contains("甲线"))
            if (request.tools.isEmpty()) finish("城门 ${branch}旁白")
            else if (request.messages.none { it.role == "tool" }) {
                emit(StoryLlmEvent.ToolCall(ProtocolToolCall("state", "state_define",
                    """{"target":"shared","title":"${branch}看板","fields":[{"key":"flag","label":"旗帜","type":"text","value":"${branch}旗帜"}]}""")))
                emit(StoryLlmEvent.ToolCall(ProtocolToolCall("choices", "propose_player_choices",
                    """{"choices":["${branch}开门","${branch}绕行","${branch}开门"]}""")))
                emit(StoryLlmEvent.Completed)
            } else finish("城门 ${branch}回复")
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway, access, builder, queryEmbed = {
            if (branch == "甲线") null else StoryTurnEmbedding("vec", floatArrayOf(1f))
        })
        val snapshots = StoryRoomSnapshotService(db, access, graph)
        suspend fun snapshot() = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        suspend fun gmScope() = access.openScope(id, StoryReader.Gm, StoryReader.Gm)
        suspend fun writeDerived(label: String) {
            val scope = gmScope()
            val head = requireNotNull(scope.activeHeadMessageId)
            retrieval.storeMemory(scope, label, listOf(head), "${label}向量证据", embedding = floatArrayOf(1f), embeddingModelKey = "vec")
            graph.record(scope, listOf(head), listOf(StoryGraphFact("城门", "看见", "${label}守卫")))
            retrieval.storeSummary(scope, scope.stageMessageIds().take(1), "${label}摘要", anchorAtHead = true)
            assertEquals(head, artifacts.getArtifacts(id, "SUMMARY").first { label in it.payloadJson }.anchorMessageId)
        }
        suspend fun assertBranch(label: String, status: StoryRetrievalStatus) {
            val scope = gmScope()
            val result = snapshot()
            assertEquals("${label}看板", result.stateBoard.shared.title)
            assertEquals(listOf("${label}开门", "${label}绕行"), result.quickChoices)
            assertEquals(status, (result.timeline.last() as StoryTimelineItem.Visible).retrievalTrace?.status)
            assertEquals("${label}守卫", result.graph.edges.single().target)
            assertEquals("${label}摘要", retrieval.findSummary(scope)?.text)
            val hits = retrieval.searchMemory(scope, "不匹配", queryEmbedding = floatArrayOf(1f), embeddingModelKey = "vec")
            assertEquals("${label}向量证据", hits.single().text)
        }
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id).status)
        val old = snapshot().room.activeHeadMessageId!!
        writeDerived("甲线")
        assertBranch("甲线", StoryRetrievalStatus.DEGRADED)
        assertEquals("COMPLETED", orchestrator.injectNarration(id, "甲线后续").status)
        val descendant = rooms.getRoom(id)!!.activeHeadMessageId!!
        graph.record(gmScope(), listOf(descendant), listOf(StoryGraphFact("城门", "发现", "甲线后续图谱")))
        branch = "乙线"
        orchestrator.switchBranchHead(id, room.activeHeadMessageId!!)
        assertEquals("COMPLETED", orchestrator.triggerNarratorAdvance(id).status)
        val replacement = snapshot().room.activeHeadMessageId!!
        assertNotEquals(old, replacement)
        assertEquals(room.activeHeadMessageId, rooms.getMessage(id, replacement)!!.parentMessageId)
        assertTrue(retrieval.searchMemory(gmScope(), "甲线").isEmpty())
        assertNull(retrieval.findSummary(gmScope()))
        assertTrue(snapshot().graph.edges.isEmpty())
        writeDerived("乙线")
        assertBranch("乙线", StoryRetrievalStatus.OK)
        for (kind in listOf("RETRIEVAL_TRACE", "QUICK_CHOICES", "PRESENCE_SNAPSHOT", "SUMMARY")) {
            assertTrue(artifacts.getArtifacts(id, kind).map { it.anchorMessageId }.containsAll(listOf(old, replacement)))
        }
        orchestrator.switchBranchHead(id, old)
        assertBranch("甲线", StoryRetrievalStatus.DEGRADED)
        orchestrator.switchBranchHead(id, replacement)
        assertBranch("乙线", StoryRetrievalStatus.OK)
        orchestrator.sendPlayerMessage(id, "离开城门")
        assertTrue(snapshot().quickChoices.isEmpty())
        orchestrator.switchBranchHead(id, replacement)
        assertTrue(snapshot().quickChoices.isEmpty())
    }

    @Test fun `重说按父节点恢复已在后续离场的发言者`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("往返席位", listOf(actor("主持", true), actor("旅人")), opening = "出发"))
        val id = room.sessionId
        val (gm, traveler) = rooms.getParticipants(id)
        val gateway = Gateway()
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, traveler.id).status)
        val spoken = rooms.getRoom(id)!!.activeHeadMessageId!!
        gateway.respond = { request ->
            if (request.tools.isEmpty() || request.messages.any { it.role == "tool" }) finish("旅人已离场") else {
                emit(StoryLlmEvent.ToolCall(ProtocolToolCall("presence", "set_actor_presence",
                    """{"participant_id":"${traveler.id}","presence":"ABSENT","note":"旅人已离场"}""")))
                emit(StoryLlmEvent.Completed)
            }
        }
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id).status)
        val departure = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertEquals("ABSENT", rooms.getParticipants(id).last().presence)
        gateway.respond = {
            assertTrue(it.messages.none { message -> "旅人已离场" in message.content })
            finish("旅人改说另一句")
        }
        assertEquals("COMPLETED", orchestrator.rerollMessage(id, spoken, StoryReader.Player).status)
        assertEquals("PRESENT", rooms.getParticipants(id).last().presence)
        assertNotNull(artifacts.getStateVersion(id, rooms.getRoom(id)!!.activeHeadMessageId!!))
        orchestrator.switchBranchHead(id, departure)
        assertEquals("ABSENT", rooms.getParticipants(id).last().presence)
    }

    @Test fun `检索开关独立且玩家与暂离角色无法越权取回来源`() = runBlocking<Unit> {
        val book = catalog.saveLorebook(Lorebook(name = "城门", entries = listOf(
            LorebookEntry("public", content = "公开城门词条", primaryKeys = listOf("城门")),
            LorebookEntry("private", content = "仅主持暗号", constant = true, visibleRoles = listOf("GM")),
        )))
        val draft = StoryRoomDraft("隔离", listOf(actor("主持", true), actor("甲")),
            spoilerLocked = true, opening = "城门", lorebookIds = listOf(book.id),
            scenario = StoryRoomScenario("第一幕", "公开任务", "公开前提", "隐藏真相", "隐藏时间轴", "隐藏任务"))
        val room = manager.createRoom(draft)
        val id = room.sessionId
        assertTrue(room.playerSnapshot().roomConfig.ragEnabled)
        assertFalse(room.playerSnapshot().roomConfig.graphEnabled)
        val (gm, actor) = rooms.getParticipants(id)
        val npc = StoryReader.Character(actor.id)
        manager.updateRoomScenario(id, draft.scenario!!.copy(premise = "公开设定", hiddenTruth = "越权覆盖"), false)
        assertEquals("隐藏真相", rooms.getRoom(id)!!.playerSnapshot().scenario.hiddenTruth)
        manager.updateRoomConfig(id, ragEnabled = false)
        val gateway = Gateway()
        val embedded = AtomicInteger()
        val extracted = AtomicInteger()
        val processor = StoryPostTurnProcessor(db, this, access, retrieval, graph,
            embed = { embedded.incrementAndGet(); StoryTurnEmbedding("vec", floatArrayOf(1f)) },
            extract = { extracted.incrementAndGet(); StoryPostTurnExtraction() })
        val orchestrator = StoryRoomOrchestrator(db, gateway, access, builder, postTurnProcessor = processor,
            queryEmbed = { embedded.incrementAndGet(); StoryTurnEmbedding("vec", floatArrayOf(1f)) })
        val snapshotService = StoryRoomSnapshotService(db, access, graph)
        suspend fun waitBackground() = coroutineContext.job.children.toList().joinAll()
        val root = room.activeHeadMessageId!!
        graph.record(access.openScope(id, StoryReader.Player, StoryReader.Player), listOf(root),
            listOf(StoryGraphFact("城门", "指向", "已关闭图谱内容")))
        gateway.respond = { request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            assertTrue("公开设定" in prompt && "第一幕" in prompt && "公开任务" in prompt)
            assertFalse("已关闭图谱内容" in prompt)
            assertTrue("公开城门词条" in prompt)
            assertTrue("隐藏真相" in prompt && "禁止强行拉回原定路线" in prompt)
            assertTrue("仅主持暗号" in prompt)
            assertFalse(request.tools.any { it.function.name == "propose_player_choices" })
            finish("幕后回复")
        }
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id, listOf("GM")).status)
        waitBackground()
        assertEquals(0, embedded.get())
        assertEquals(0, extracted.get())
        assertTrue(artifacts.getArtifacts(id, "MEMORY").all { it.embedding == null })
        val player = snapshotService.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals("公开设定", player.scenario.premise)
        assertEquals("", player.scenario.hiddenTruth)
        assertEquals("", player.scenario.worldTimeline)
        assertEquals("", player.scenario.privateObjective)
        assertFalse(player.room.playerSnapshotJson.contains("隐藏"))
        assertTrue(player.graph.nodes.isEmpty())
        assertTrue(player.timeline.filterIsInstance<StoryTimelineItem.Visible>().all { it.retrievalTrace == null })
        val traceRow = artifacts.getArtifacts(id, "RETRIEVAL_TRACE").single()
        val trace = Json.decodeFromString<StoryRetrievalTraceViews>(traceRow.payloadJson)
        assertEquals(1, trace.publicTrace.lorebookHitCount)
        assertEquals(2, trace.directorTrace.lorebookHitCount)
        manager.unlockSpoilers(id)
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        val director = snapshotService.observeRoomSnapshot(id, StoryReader.Director).first()!!
        assertEquals("隐藏时间轴", director.scenario.worldTimeline)
        assertEquals(2, (director.timeline.last() as StoryTimelineItem.Visible).retrievalTrace?.lorebookHitCount)

        val publicScope = access.openScope(id, StoryReader.Gm, StoryReader.Gm)
        assertFalse(builder.build(publicScope).messages.any { "隐藏真相" in it.content || "隐藏时间轴" in it.content })

        manager.updateRoomConfig(id, ragEnabled = true, graphEnabled = true)
        manager.setParticipantPresence(id, actor.id, false)
        orchestrator.injectNarration(id, "城门外发生秘密转折")
        val missed = rooms.getRoom(id)!!.activeHeadMessageId!!
        orchestrator.sendPlayerMessage(id, "城门私信约定", listOf(actor.id))
        val privateId = rooms.getRoom(id)!!.activeHeadMessageId!!
        waitBackground()
        val public = access.openScope(id, StoryReader.Player, StoryReader.Player)
        graph.record(public, listOf(missed), listOf(StoryGraphFact("城门", "经过", "秘密转折")))
        manager.setParticipantPresence(id, actor.id, true)
        val scope = access.openScope(id, npc, npc)
        assertFalse(missed in scope.stageMessageIds())
        assertTrue(root in scope.stageMessageIds())
        assertTrue(retrieval.searchMemory(scope, "秘密转折", queryEmbedding = floatArrayOf(1f),
            embeddingModelKey = "vec").none { "秘密转折" in it.text })
        assertTrue(graph.query(scope, "城门").edges.none { it.target == "秘密转折" })
        assertFalse(builder.build(scope).messages.any { "秘密转折" in it.content || "隐藏真相" in it.content })
        val actorSnapshot = snapshotService.observeRoomSnapshot(id, npc).first()!!
        assertTrue(actorSnapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().none { it.messageId == missed })
        val privateStage = access.openScope(id, npc, npc, listOf(actor.id, "PLAYER"))
        assertTrue(privateId in privateStage.stageMessageIds())
        assertTrue(retrieval.searchMemory(privateStage, "私信约定").any { "私信约定" in it.text })
        retrieval.storeSubjectiveMemory(scope, actor.id, "角色记忆", listOf(root), "角色独知线索")
        assertTrue(retrieval.searchMemory(scope, "角色独知").isEmpty())
        val inner = access.openScope(id, npc, npc, listOf(actor.id, "GM"))
        assertEquals("角色独知线索", retrieval.searchMemory(inner, "角色独知").single().text)
        manager.updateRoomConfig(id, presenceIsolationEnabled = false)
        val shared = access.openScope(id, npc, npc)
        assertTrue(graph.query(shared, "城门").edges.any { it.target == "秘密转折" })
        assertTrue(retrieval.searchMemory(shared, "秘密转折").any { "秘密转折" in it.text })
    }

    @Test fun `暂离角色不能用已知消息标识重说未见发言`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val (first, second) = rooms.getParticipants(id)
        manager.setParticipantPresence(id, second.id, false)
        val engine = StoryRoomOrchestrator(db, Gateway())
        assertEquals("COMPLETED", engine.triggerActorTurn(id, first.id).status)
        val target = rooms.getRoom(id)!!.activeHeadMessageId!!
        manager.setParticipantPresence(id, second.id, true)
        assertEquals("FAILED", engine.rerollMessage(id, target, StoryReader.Character(second.id)).status)
        assertEquals(target, rooms.getRoom(id)!!.activeHeadMessageId)
    }

    @Test fun `玩家追踪计数和回退状态不随私聊检索改变`() = runBlocking<Unit> {
        val book = catalog.saveLorebook(Lorebook(name = "词条", entries = listOf(
            LorebookEntry("first", content = "普通命中", primaryKeys = listOf("城门")),
            LorebookEntry("second", content = "私聊触发词条", primaryKeys = listOf("私聊触发")),
        )))
        val room = manager.createRoom(StoryRoomDraft("追踪", listOf(actor("主持", true)),
            opening = "公开城门", lorebookIds = listOf(book.id)))
        val id = room.sessionId
        val engine = StoryRoomOrchestrator(db, Gateway(), queryEmbed = { text ->
            if ("私聊触发" in text) error("供应商私有诊断")
            StoryTurnEmbedding("vec", floatArrayOf(1f))
        })
        suspend fun trace(text: String): StoryRetrievalTraceViews {
            val run = engine.sendPlayerMessage(id, text, listOf("GM"))
            assertEquals("COMPLETED", run.status)
            val head = rooms.getRoom(id)!!.activeHeadMessageId
            return Json.decodeFromString(artifacts.getArtifacts(id, "RETRIEVAL_TRACE").single { it.anchorMessageId == head }.payloadJson)
        }
        val before = trace("普通私聊")
        val after = trace("私聊触发")
        assertEquals(before.publicTrace, after.publicTrace)
        assertEquals(1, after.publicTrace.lorebookHitCount)
        assertNull(after.publicTrace.reasonSummary)
        assertEquals(2, after.directorTrace.lorebookHitCount)
        assertEquals(StoryRetrievalStatus.DEGRADED, after.directorTrace.status)
        assertFalse(after.directorTrace.reasonSummary.orEmpty().contains("供应商私有诊断"))
        val player = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertEquals(after.publicTrace, (player.timeline.last() as StoryTimelineItem.Visible).retrievalTrace)
    }

    @Test fun `删房级联清空全部室内行与专有媒体且取消正在运行的工作`() = runBlocking<Unit> {
        val avatarDir = File(assets.root, "avatars")
        val avatarStore = StoryAvatarStore(avatarDir)
        val sharedAvatar = avatarStore.saveImported(portraitPng())
        val inlineAvatar = avatarStore.saveImported(portraitPng())
        val agentAvatar = avatarStore.saveImported(portraitPng())
        val sharedPortrait = catalog.importPortraitAsset(portraitPng())
        val exclusivePortrait = catalog.importPortraitAsset(portraitPng())
        val override = catalog.importPortraitAsset(portraitPng())
        val orphan = catalog.importPortraitAsset(portraitPng())
        val guest = AgentEntity("日常智能体", "共享头像", avatarPath = agentAvatar, createdAt = 1)
        db.agentDao().insert(guest)
        val lore = StoryLoreEmbeddingService(db, this, route = {
            StoryLoreEmbeddingRoute("vec", { texts -> texts.map { floatArrayOf(1f) } })
        })
        val repo = StoryCatalogRepository(db, avatarDir, lore)
        val book = repo.saveLorebook(Lorebook(name = "世界书", entries = listOf(
            LorebookEntry("lore", content = "城门世界书", constant = true),
        )))
        val card = repo.saveCharacter(actor("共享演员").copy(avatarPath = sharedAvatar,
            portraitManifest = StoryPortraitManifest(sharedPortrait)).toCharacterCard(1)
            .withPortraitManifest(StoryPortraitManifest(sharedPortrait)))
        val sharedActor = repo.buildCharacterParticipantSnapshot(card.id)
        val gateway = Gateway()
        val blockEmbedding = CompletableDeferred<Unit>()
        val stoppedEmbedding = CompletableDeferred<Unit>()
        val processor = StoryPostTurnProcessor(db, this, access, retrieval, graph,
            embed = {
                if (it == "取消在途记忆") {
                    blockEmbedding.complete(Unit)
                    try { awaitCancellation() } finally { stoppedEmbedding.complete(Unit) }
                }
                StoryTurnEmbedding("vec", floatArrayOf(1f))
            }, gateway = gateway, lore = lore)
        val orchestrator = StoryRoomOrchestrator(db, gateway, access, builder, postTurnProcessor = processor)
        val controller = StoryRoomManager(db, repo, onRoomDeleted = {
            orchestrator.beginRoomDeletion(it)
            orchestrator.retryBackgroundTasks(it)
            lore.ensureIndexed(it, restart = true)
            val head = rooms.getRoom(it)!!.activeHeadMessageId!!
            assertTrue(runCatching { orchestrator.switchBranchHead(it, head) }.isFailure)
            assertTrue(runCatching { orchestrator.applyManualStateBoard(it, StoryStateBoardEnvelope()) }.isFailure)
            graph.evictSession(it)
        }, onRoomDeletionFinished = {
            graph.evictSession(it)
            orchestrator.endRoomDeletion(it)
        })
        val room = controller.createRoom(StoryRoomDraft("将删除", listOf(sharedActor,
            StoryParticipantDraft.host()),
            opening = "城门", lorebookIds = listOf(book.id),
            inlinePlayerPersona = StoryInlinePlayerDraft("内联玩家", avatarPath = inlineAvatar),
            roomConfig = StoryRoomConfig(graphEnabled = true)))
        val id = room.sessionId
        val (sharedSeat, gm) = rooms.getParticipants(id)
        rooms.saveParticipant(gm.copy(avatarPath = agentAvatar, characterSnapshotJson = storySnapshotJson.encodeToString(
            StoryActorSnapshot(portraitManifest = StoryPortraitManifest(exclusivePortrait)))))
        controller.updateParticipantInRoom(id, sharedSeat.id, StoryParticipantPatch(
            roomPortraitOverride = override, updateRoomPortraitOverride = true))
        val second = controller.createRoom(StoryRoomDraft("保留", listOf(sharedActor), opening = "共享演员"))
        val binding = rooms.getLorebookBindings(id).single()
        withTimeout(10_000) {
            lore.status.first { it[id]?.get(binding.id)?.stage?.state == StoryBackgroundStageState.SUCCESS }
        }
        assertEquals(1, rooms.getLoreEmbeddings(binding.id, binding.bindingRevision, "vec").size)
        repo.deleteLorebook(book.id)
        assertNull(rooms.getLorebookBindings(id).single().sourceLorebookId)
        assertEquals(1, rooms.getLoreEmbeddings(binding.id, binding.bindingRevision, "vec").size)
        gateway.respond = { request ->
            when (request.maxOutputTokens) {
                768 -> finish("""{"facts":[{"source":"城门","relation":"通向","target":"港口"}],"nodes":[{"name":"港口"}]}""")
                512 -> finish("前情摘要：城门通往港口")
                else -> if (request.tools.isEmpty() || request.messages.any { it.role == "tool" }) finish("城门通往港口")
                else if (request.tools.any { it.function.name == "roll_dice" }) {
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("dice", "roll_dice", """{"expression":"1d20"}""")))
                    emit(StoryLlmEvent.Completed)
                } else {
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("state", "state_define",
                        """{"target":"shared","title":"城门","fields":[{"key":"clue","label":"线索","type":"text","value":"港口"}]}""")))
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("choices", "propose_player_choices", """{"choices":["去港口","守城门"]}""")))
                    emit(StoryLlmEvent.Completed)
                }
            }
        }
        repeat(12) { orchestrator.injectNarration(id, "城门场景 ${it + 1}") }
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, sharedSeat.id).status)
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id).status)
        coroutineContext.job.children.toList().joinAll()
        assertTrue(orchestrator.compactContextNow(id, StoryReader.Player))
        val scope = access.openScope(id, StoryReader.Player, StoryReader.Player)
        val summary = retrieval.findSummary(scope)!!
        assertEquals(3, summary.coveredMessageIds.size)
        assertEquals(scope.activeHeadMessageId, artifacts.getArtifacts(id, "SUMMARY").single().anchorMessageId)
        assertEquals(12, builder.build(scope).messages.count { it.role == "user" })
        assertEquals("港口", graph.query(scope, "城门").edges.single().target)
        assertTrue(id in graph.cachedSessions())
        for (kind in listOf("MEMORY", "GRAPH", "SUMMARY", "RETRIEVAL_TRACE", "QUICK_CHOICES", "PRESENCE_SNAPSHOT")) {
            assertTrue(kind, artifacts.getArtifacts(id, kind).isNotEmpty())
        }
        assertTrue(artifacts.getAllDiceRolls(id).isNotEmpty())
        assertTrue(artifacts.getStateVersions(id).any { it.source == "TURN" })
        val entered = CompletableDeferred<Unit>()
        gateway.respond = {
            entered.complete(Unit)
            awaitCancellation()
        }
        orchestrator.injectNarration(id, "取消在途记忆")
        withTimeout(5_000) { blockEmbedding.await() }
        val running = async { orchestrator.triggerActorTurn(id, gm.id) }
        withTimeout(5_000) { entered.await() }
        assertEquals(1, controller.deleteRoom(id))
        withTimeout(5_000) { stoppedEmbedding.await() }
        assertTrue(running.isCancelled)
        assertFalse(id in graph.cachedSessions())
        assertFalse(id in processor.status.value)
        assertFalse(id in lore.status.value)
        assertNull(orchestrator.liveState.value.activeSessionId)
        val sqlite = db.openHelper.writableDatabase
        for (table in listOf("story_rooms", "session_participants", "session_lorebooks", "story_runs", "story_turn_commits",
            "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources", "messages")) {
            assertEquals(table, 0, sqlite.query("SELECT 1 FROM $table WHERE session_id = ?", arrayOf(id)).use { it.count })
        }
        assertEquals(0, sqlite.query("SELECT 1 FROM sessions WHERE id = ?", arrayOf(id)).use { it.count })
        assertEquals(0, sqlite.query("SELECT 1 FROM story_lore_embeddings").use { it.count })
        assertEquals(1, sqlite.query("SELECT 1 FROM character_cards").use { it.count })
        for (libraryTable in listOf("player_personas", "lorebooks", "lorebook_entries")) {
            assertEquals(libraryTable, 0, sqlite.query("SELECT 1 FROM $libraryTable").use { it.count })
        }
        assertEquals(0, sqlite.query("PRAGMA foreign_key_check").use { it.count })
        val graphTables = sqlite.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND (name GLOB 'kg_*' OR name = 'audit_logs')",
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        graphTables.forEach { assertEquals(it, 0, sqlite.query("SELECT 1 FROM $it").use { cursor -> cursor.count }) }
        listOf(inlineAvatar, exclusivePortrait.path, override.path).forEach { assertFalse(it, File(it).exists()) }
        listOf(sharedAvatar, agentAvatar, sharedPortrait.path).forEach { assertTrue(it, File(it).isFile) }
        assertEquals(sharedAvatar, rooms.getParticipants(second.sessionId).single().avatarPath)
        repo.sweepOrphanStoryMedia()
        assertFalse(File(orphan.path).exists())
        assertTrue(File(sharedPortrait.path).isFile)
    }

    @Test fun `语义索引未配置可降级失败可重试且刷新旧请求无法写回`() = runBlocking<Unit> {
        val calls = AtomicInteger()
        val staleStarted = CompletableDeferred<Unit>()
        val staleReleased = CompletableDeferred<Unit>()
        var mode = "未配置"
        val lore = StoryLoreEmbeddingService(db, this, route = {
            val current = mode
            if (current == "未配置") null else StoryLoreEmbeddingRoute("vec", { texts ->
                calls.incrementAndGet()
                if (current == "失败") error("供应商私有诊断")
                if (current == "旧任务") {
                    staleStarted.complete(Unit)
                    withContext(NonCancellable) { staleReleased.await() }
                }
                texts.map { floatArrayOf(1f) }
            })
        })
        val repo = StoryCatalogRepository(db, File(assets.root, "avatars"), lore)
        val controller = StoryRoomManager(db, repo)
        val book = repo.saveLorebook(Lorebook(name = "词条", entries = listOf(
            LorebookEntry("entry", content = "历史城门", primaryKeys = listOf("城门")),
        )))
        val room = controller.createRoom(StoryRoomDraft("语义索引", listOf(actor("主持", true)), opening = "城门"))
        val id = room.sessionId
        val binding = repo.bindLorebook(id, book.id)
        val snapshots = StoryRoomSnapshotService(db, access, graph, loreIndex = lore)
        val processor = StoryPostTurnProcessor(db, this, access, retrieval, graph, lore = lore)
        suspend fun waitIndex(state: StoryBackgroundStageState, revision: Long = binding.bindingRevision) =
            withTimeout(5_000) {
                lore.status.first { rooms ->
                    rooms[id]?.get(binding.id)?.let { it.stage.state == state && it.revision == revision } == true
                }
            }
        waitIndex(StoryBackgroundStageState.UNCONFIGURED)
        val scope = access.openScope(id, StoryReader.Player, StoryReader.Player)
        assertEquals(1, builder.build(scope).lore.keywordHitCount)
        mode = "失败"
        processor.retryBackgroundTasks(id)
        waitIndex(StoryBackgroundStageState.FAILED)
        val failed = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!.lorebookInfos.single()
        assertEquals(StoryBackgroundStageState.FAILED, failed.semanticStatus)
        assertEquals("世界书向量索引失败", failed.semanticError)
        mode = "旧任务"
        processor.retryBackgroundTasks(id)
        try {
            withTimeout(5_000) { staleStarted.await() }
            mode = "成功"
            val updated = repo.refreshLorebookBinding(id, binding.id)
            waitIndex(StoryBackgroundStageState.SUCCESS, updated.bindingRevision)
            assertEquals(1, rooms.getLoreEmbeddings(binding.id, updated.bindingRevision, "vec").size)
            assertEquals(1, snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!.lorebookInfos.single().indexedEntryCount)
        } finally {
            staleReleased.complete(Unit)
        }
        coroutineContext.job.children.toList().joinAll()
        assertTrue(rooms.getLoreEmbeddings(binding.id, binding.bindingRevision, "vec").isEmpty())
        controller.updateRoomConfig(id, ragEnabled = false)
        val beforeOff = calls.get()
        val refreshed = repo.refreshLorebookBinding(id, binding.id)
        coroutineContext.job.children.toList().joinAll()
        assertEquals(beforeOff, calls.get())
        assertTrue(rooms.getLoreEmbeddings(binding.id, refreshed.bindingRevision, "vec").isEmpty())
        controller.updateRoomConfig(id, ragEnabled = true)
        waitIndex(StoryBackgroundStageState.SUCCESS, refreshed.bindingRevision)
        assertEquals(beforeOff + 1, calls.get())
        assertEquals(1, repo.unbindLorebook(id, binding.id))
        coroutineContext.job.children.toList().joinAll()
        assertTrue(rooms.getLoreEmbeddings(binding.id, refreshed.bindingRevision, "vec").isEmpty())
        assertNull(lore.status.value[id])
    }

    @Test fun `便携备份二十二往返扩展房间配置和同锚产物`() = runBlocking<Unit> {
        val config = StoryRoomConfig(StoryContextBudgetPreset.DEEP, ragEnabled = false, graphEnabled = true,
            ragTopK = 9, autoCompactionThreshold = 0.65, keepRecentMessages = 8, characterWordTarget = 300,
            narratorWordTarget = 500, narratorModelId = "旁白模型")
        val scenario = StoryRoomScenario("第二幕", "调查城门", "大雨", "隐藏来源", "幕后时间轴", "保留原线索")
        val room = manager.createRoom(StoryRoomDraft("便携房间", listOf(actor("主持", true)),
            opening = "城门", roomConfig = config, scenario = scenario))
        val id = room.sessionId
        val gateway = Gateway()
        gateway.respond = { request ->
            if (request.tools.isEmpty() || request.messages.any { it.role == "tool" }) finish("选择下一步") else {
                emit(StoryLlmEvent.ToolCall(ProtocolToolCall("choices", "propose_player_choices",
                    """{"choices":["前往城门","等待天明"]}""")))
                emit(StoryLlmEvent.Completed)
            }
        }
        val gm = rooms.getParticipants(id).single()
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.triggerActorTurn(id, gm.id).status)
        val stage = access.openScope(id, StoryReader.Player, StoryReader.Player)
        retrieval.storeSummary(stage, listOf(room.activeHeadMessageId!!), "已抵达城门", anchorAtHead = true)
        val kinds = listOf("PRESENCE_SNAPSHOT", "QUICK_CHOICES", "RETRIEVAL_TRACE", "SUMMARY")
        val previous = kinds.associateWith { artifacts.getArtifacts(id, it) }
        assertTrue(previous.values.all { it.isNotEmpty() })
        val sourceLinks = previous.values.flatten().flatMap { artifacts.getArtifactSources(id, it.id) }

        val root = assets.root.toPath().toRealPath()
        val source = RoomBackupDataSource(db, FakePreferenceStore(BackupPreferenceSnapshot(emptyList(), emptySet())),
            FakeSecretStore(), setOf(root), root, "phase-a-test", journalAuthenticator = TestRestoreJournalAuthenticator,
            restoreFileOperations = TestRestoreFileOperations(), avatarRoot = root.resolve("avatars"))
        val codec = DefaultBackupPackageCodec()
        val options = BackupOptions(BackupContent.entries.toSet(), password = "fixture-phase-a".toCharArray(), encryptPackage = true)
        val data = source.snapshotTo(BackupLayer.DEFAULT, root, encrypted = true)
        val bytes = try {
            assertEquals(22, data.databaseSchemaVersion)
            ByteArrayOutputStream().use { codec.encodeTo(data, options, it); it.toByteArray() }
        } finally {
            data.wipe()
        }
        withContext(Dispatchers.IO) { db.clearAllTables() }
        codec.decodeFrom(bytes.inputStream(), options.password, root).use { backup ->
            source.validateStaged(backup)
            source.restore(backup)
        }
        val restored = rooms.getRoom(id)!!.playerSnapshot()
        assertEquals(config, restored.roomConfig)
        assertEquals(scenario, restored.scenario)
        val after = kinds.associateWith { artifacts.getArtifacts(id, it) }
        assertEquals(previous, after)
        assertEquals(sourceLinks, after.values.flatten().flatMap { artifacts.getArtifactSources(id, it.id) })
        assertEquals(0, db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { it.count })
    }

    @Test fun `头像回收保护外部文件符号链接和普通智能体引用`() = runBlocking<Unit> {
        val avatarDir = File(assets.root, "avatars")
        val store = StoryAvatarStore(avatarDir)
        val retained = store.saveImported(portraitPng())
        val previous = store.saveImported(portraitPng())
        val inline = store.saveImported(portraitPng())
        val external = assets.newFile("外部.png").apply { writeBytes(portraitPng()) }
        val link = File(avatarDir, "${storyId()}.png")
        Files.createSymbolicLink(link.toPath(), external.toPath())
        db.agentDao().insert(AgentEntity("agent", "共享", avatarPath = retained, createdAt = 1))
        val persona = catalog.savePersona(PlayerPersonaEntity(storyId(), "人设", retained, createdAt = 1, updatedAt = 1))
        catalog.deletePersona(persona.id)
        assertTrue(File(retained).isFile)
        val card = catalog.saveCharacter(actor("换头像演员").copy(avatarPath = previous).toCharacterCard(1))
        val updated = catalog.updateCharacterAvatar(card.id, portraitPng())
        assertFalse(File(previous).exists())
        assertTrue(File(updated.avatarPath!!).exists())
        val room = manager.createRoom(StoryRoomDraft("换人设", listOf(actor("换头像演员")), inlinePlayerPersona =
            StoryInlinePlayerDraft("临时", avatarPath = inline), scenario = StoryRoomScenario("保留幕次")))
        manager.switchRoomPlayerPersona(room.sessionId, null)
        assertFalse(File(inline).exists())
        assertEquals("保留幕次", rooms.getRoom(room.sessionId)!!.playerSnapshot().scenario.currentAct)
        catalog.deleteCharacter(card.id)
        assertFalse(File(updated.avatarPath).exists())
        catalog.collectUnusedAvatars(setOf(link.path, external.path))
        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertTrue(external.isFile)
    }

    private class Gateway : StoryLlmGateway {
        var respond: suspend FlowCollector<StoryLlmEvent>.(StoryLlmRequest) -> Unit = { finish("叙事") }
        override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow { respond(request) }
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
    }

    companion object {
        private suspend fun FlowCollector<StoryLlmEvent>.finish(text: String) {
            emit(StoryLlmEvent.TextDelta(text))
            emit(StoryLlmEvent.Completed)
        }
    }
}
