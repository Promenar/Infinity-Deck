package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryStateProjection
import com.promenar.infinity.data.story.external.StoryExternalTestLibrary
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryDirectorOrchestrationTest : StoryTestRoom() {
    @Test fun `导演指令仅进入主持规划和结算且支持分支重生成与编辑删除`() = runBlocking<Unit> {
        val config = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR, ragEnabled = false)
        val room = manager.createRoom(StoryRoomDraft("导演排戏", listOf(actor("主持", true), actor("甲")),
            scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2, opening = "雨夜的站台", roomConfig = config))
        val id = room.sessionId
        val seat = manager.getCast(id).single { it.kind == "CHARACTER" }
        val gateway = relayGateway(seat.id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun visibleCue() = snapshots.observeRoomSnapshot(id, StoryReader.Director).first()!!
            .timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.authorKind == "DIRECTOR" }

        val cue = "让甲暂缓登车，保留悬念。"
        assertEquals("COMPLETED", engine.sendDirectorCue(id, cue).status)
        val original = db.storyRoomDao().getMessages(id).single { it.storyAuthorKind == "DIRECTOR" }
        assertEquals("user", original.role)
        assertNull(original.storyParticipantId)
        assertEquals("[\"GM\"]", original.visibleToJson)
        assertEquals(cue, original.content)
        assertEquals(4, gateway.requests.size)
        val (planning, speaker, settlement, narrator) = gateway.requests
        assertTrue(planning.messages.any { it.role == "user" && it.content == "【戏外导演指令】\n$cue" })
        assertTrue(planning.messages.first().content.contains("本轮导演指令"))
        assertFalse(planning.messages.first().content.contains("主角本回合公开发言"))
        assertTrue(settlement.messages.first().content.contains(cue))
        assertFalse(settlement.messages.first().content.contains("PLAYER"))
        assertFalse(settlement.tools.any { it.function.name == "propose_player_choices" })
        for (request in listOf(speaker, narrator)) {
            assertFalse(request.messages.any { it.content.contains(cue) || it.content.contains("戏外导演指令") })
        }
        val item = visibleCue()
        assertNull(item.privateAudienceNames)
        assertTrue(item.canEdit && item.canDelete && item.canRegenerate)

        gateway.requests.clear()
        assertEquals("COMPLETED", engine.regenerateFromPlayerMessage(id, original.id, StoryReader.Director).status)
        assertEquals(4, gateway.requests.size)
        assertTrue(gateway.requests.first().messages.first().content.contains(cue))

        gateway.requests.clear()
        val changedCue = "让甲改为走向候车室。"
        assertEquals("COMPLETED", engine.editAndRegeneratePlayerMessage(id, original.id, changedCue,
            StoryReader.Director, expandIntent = true).status)
        assertEquals(4, gateway.requests.size)
        val replacement = visibleCue()
        assertEquals(changedCue, replacement.content)
        assertNull(replacement.sourceIntent)
        assertTrue(gateway.requests.first().messages.first().content.contains(changedCue))
        val edited = engine.editMessage(id, replacement.messageId, "保留候车室转场。", StoryReader.Director)
        assertEquals("DIRECTOR", edited.storyAuthorKind)
        assertEquals("[\"GM\"]", edited.visibleToJson)
        engine.deleteMessage(id, edited.id, StoryReader.Director)
        assertNull(db.storyRoomDao().getMessage(id, edited.id))
    }

    @Test fun `扮演模式和空导演指令在提交前拒绝`() = runBlocking<Unit> {
        val room = room()
        val gateway = relayGateway(manager.getCast(room.sessionId).single().id)
        val engine = StoryRoomOrchestrator(db, gateway)
        val failure = runCatching { engine.sendDirectorCue(room.sessionId, "安排下一幕") }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("仅导演模式房间支持发送导演指令", failure?.message)
        val director = manager.createRoom(StoryRoomDraft("空指令", listOf(actor("甲")),
            roomConfig = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR)))
        assertTrue(runCatching { engine.sendDirectorCue(director.sessionId, "  ") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(gateway.requests.isEmpty())
        assertTrue(db.storyRoomDao().getMessages(room.sessionId).none { it.storyAuthorKind == "DIRECTOR" })
        assertTrue(db.storyRoomDao().getMessages(director.sessionId).none { it.storyAuthorKind == "DIRECTOR" })
    }

    @Test fun `公开旁白按接演开关决定是否触发主持与角色`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("旁白接演", listOf(actor("主持", true), actor("甲")),
            scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2, opening = "夜色降临"))
        val id = room.sessionId
        val gateway = relayGateway(manager.getCast(id).single { it.kind == "CHARACTER" }.id)
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.injectNarration(id, "天色渐亮", triggerRelay = false).status)
        assertTrue(gateway.requests.isEmpty())
        assertEquals("COMPLETED", engine.injectNarration(id, "门外响起脚步声", triggerRelay = true).status)
        assertEquals(4, gateway.requests.size)
        assertTrue(gateway.requests[0].messages.any { it.content.contains("门外响起脚步声") })
        assertTrue(gateway.requests[1].messages.any { it.content.contains("门外响起脚步声") })
        val messages = db.storyRoomDao().getMessages(id)
        assertEquals(listOf("天色渐亮", "门外响起脚步声"), messages.filter {
            it.storyAuthorKind == "NARRATOR" && it.role == "user" && it.parentMessageId != null
        }.map { it.content })
        assertTrue(messages.any { it.storyAuthorKind == "CHARACTER" && it.role == "assistant" })
        assertTrue(messages.any { it.storyAuthorKind == "NARRATOR" && it.role == "assistant" })
    }

    @Test fun `群像小说体提示与导演快照隐藏主角卡及快捷选择`() = runBlocking<Unit> {
        val config = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR,
            narrativeStyle = StoryNarrativeStyle.NOVEL_ENSEMBLE, quickChoicesEnabled = true)
        val room = manager.createRoom(StoryRoomDraft("群像小说", listOf(actor("主持", true), actor("甲")),
            opening = "窗外起风", roomConfig = config, initialState = StoryInitialStateDraft(
                playerFields = listOf(StateField("legacy", "旧主角属性", "text", JsonPrimitive("旧值"))),
            )))
        val id = room.sessionId
        val cast = manager.getCast(id)
        val speaker = cast.single { it.kind == "CHARACTER" }
        assertTrue(actorInstruction(speaker, null, false, config).contains("第三人称群像小说体"))
        assertTrue(narratorInstruction(config).contains("第三人称群像小说体"))
        assertTrue(narratorInstruction(config).contains("220～360 字"))
        val host = cast.single { it.kind == "GM" }
        val tools = StoryToolContext(host, cast, null, hostStage = StoryHostStage.SETTLEMENT,
            isDirectorParticipation = true, narrativeStyle = config.narrativeStyle)
        assertFalse(hostInstruction(StoryHostStage.SETTLEMENT, tools).contains("PLAYER"))
        assertFalse(hostInstruction(StoryHostStage.SETTLEMENT, tools).contains("propose_player_choices"))
        val access = StoryAccessPolicy(db)
        val scope = access.openScope(id, StoryReader.Gm, StoryReader.Gm)
        assertFalse(StoryStateProjection(db).format(scope, toolsAvailable = true, hostSettlement = true).contains("旧主角属性"))
        val service = StoryRoomSnapshotService(db)
        val snapshot = service.observeRoomSnapshot(id, StoryReader.Director).first()!!
        assertEquals(StoryParticipationMode.DIRECTOR, snapshot.participationMode)
        assertEquals(StoryNarrativeStyle.NOVEL_ENSEMBLE, snapshot.narrativeStyle)
        assertTrue(snapshot.isDirectorParticipation)
        assertTrue(snapshot.stateBoard.cards.none { it.id == STORY_PLAYER_CARD_ID })
        assertTrue(snapshot.quickChoiceItems.isEmpty())
        assertEquals(StoryParticipationMode.DIRECTOR, service.observeRoomsOverview().first().single().participationMode)
    }

    @Test fun `严格截断下仅主持资料触发语义检索且不进入公开角色上下文`() = runBlocking<Unit> {
        val library = StoryExternalTestLibrary(db)
        library.seed()
        library.chunk(library.future, "anchor 仅供主持参考的转场资料", key = "story-embedding")
        val externalConfigs = listOf(
            StoryExternalKnowledgeConfig(enabled = true, gmOnlyDocumentIds = listOf(library.future)),
            StoryExternalKnowledgeConfig(enabled = true, gmOnlyFolderIds = listOf(library.folder)),
        )
        for ((index, external) in externalConfigs.withIndex()) {
            val room = manager.createRoom(StoryRoomDraft("主持参考$index", listOf(actor("主持", true), actor("甲")),
                opening = "站台", scheduling = StoryScheduling.GM_LED, maxAutoReplies = 2,
                roomConfig = StoryRoomConfig(participationMode = StoryParticipationMode.DIRECTOR, ragEnabled = false,
                    externalKnowledge = external)))
            val gateway = relayGateway(manager.getCast(room.sessionId).single { it.kind == "CHARACTER" }.id)
            val queries = mutableListOf<String>()
            val engine = StoryRoomOrchestrator(db, gateway, queryEmbed = { query ->
                queries += query
                StoryTurnEmbedding("story-embedding", floatArrayOf(1f, 0f))
            })
            assertEquals("COMPLETED", engine.sendDirectorCue(room.sessionId, "anchor").status)
            assertTrue("anchor" in queries)
            assertTrue(gateway.requests.first().messages.any { it.content.contains("仅供主持参考的转场资料") })
            assertTrue(gateway.requests.drop(1).none { request ->
                request.messages.any { it.content.contains("仅供主持参考的转场资料") }
            })
        }
    }

    @Test fun `主持人切场同步关联演员在场状态并持久化`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("场景演员组", listOf(actor("主持", true), actor("甲"),
            actor("乙").copy(present = false)), opening = "旧场景", roomConfig = StoryRoomConfig(
                participationMode = StoryParticipationMode.DIRECTOR)))
        val id = room.sessionId
        val cast = manager.getCast(id)
        val host = cast.single { it.kind == "GM" }
        val a = cast.single { it.displayName == "甲" }
        val b = cast.single { it.displayName == "乙" }
        val asset = catalog.createSceneAsset(StorySceneAssetDraft("候车室"))
        val scene = catalog.bindSceneToRoom(id, asset.id)
        manager.updateSceneCast(id, scene.id, listOf(b.id))

        val context = StoryToolContext(host, cast, null, hostStage = StoryHostStage.SETTLEMENT,
            boundScenes = listOf(scene), sceneCastMap = mapOf(scene.id to listOf(b.id, host.id, "失效席位")))
        val buffer = StoryToolBuffer(StoryStateBoardEnvelope())
        val bridge = StoryToolBridge()
        val receipt = bridge.execute(context, buffer, ProtocolToolCall("scene", "set_active_scene", """{"scene_id":"${scene.id}"}"""))
        assertTrue(receipt.ok)
        assertEquals(listOf(b.id), Json.parseToJsonElement(receipt.body).jsonObject.getValue("synced_participant_ids")
            .jsonArray.map { it.jsonPrimitive.content })
        assertEquals(mapOf(a.id to false, b.id to true), buffer.presenceChanges.associate { it.participantId to it.present })
        val bundled = ProtocolToolCall("settle", "submit_host_settlement",
            """{"actions":[{"tool":"set_active_scene","arguments":{"scene_id":"${scene.id}"}}]}""")
        val bundledReceipt = bridge.execute(context, StoryToolBuffer(StoryStateBoardEnvelope()), bundled)
        assertTrue(bundledReceipt.ok)
        assertEquals(listOf(b.id), Json.parseToJsonElement(bundledReceipt.body).jsonObject.getValue("synced_participant_ids")
            .jsonArray.map { it.jsonPrimitive.content })

        val gateway = RecordingGateway { request ->
            if (request.tools.any { it.function.name == "submit_host_settlement" }) {
                listOf(StoryLlmEvent.ToolCall(bundled))
            } else listOf(StoryLlmEvent.TextDelta("镜头转入候车室。"))
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        assertEquals(scene.id, db.storyRoomDao().getRoom(id)!!.activeSceneBindingId)
        val updated = manager.getCast(id).associate { it.id to it.presence }
        assertEquals("PRESENT", updated[host.id])
        assertEquals("ABSENT", updated[a.id])
        assertEquals("PRESENT", updated[b.id])
        val snapshot = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Director).first()!!
        assertEquals(mapOf(scene.id to listOf(b.id)), snapshot.sceneCastMap)
    }

    private fun relayGateway(actorId: String) = RecordingGateway { request ->
        when {
            request.tools.any { it.function.name == "propose_next_speakers" } -> listOf(StoryLlmEvent.ToolCall(
                ProtocolToolCall("plan", "propose_next_speakers",
                    """{"steps":[{"participant_id":"$actorId","audience":"PUBLIC"},{"participant_id":"NARRATOR","audience":"PUBLIC"}]}""")))
            request.tools.any { it.function.name == "submit_host_settlement" } -> listOf(StoryLlmEvent.ToolCall(
                ProtocolToolCall("settle", "submit_host_settlement", """{"actions":[]}""")))
            else -> listOf(StoryLlmEvent.TextDelta("灯光缓缓变化。"))
        }
    }

    private class RecordingGateway(private val respond: (StoryLlmRequest) -> List<StoryLlmEvent>) : StoryLlmGateway {
        val requests = mutableListOf<StoryLlmRequest>()
        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null

        override suspend fun stream(request: StoryLlmRequest) = flow {
            requests += request
            respond(request).forEach { emit(it) }
            emit(StoryLlmEvent.Completed)
        }
    }
}
