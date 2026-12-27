package com.promenar.infinity.data.story.orchestration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryContextOptions
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.state.StoryStateBoardEnvelope
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryCastProposalOrchestrationTest : StoryTestRoom() {
    private val access get() = StoryAccessPolicy(db)
    private val store get() = StoryRunStore(db, access, System::currentTimeMillis)
    private val bridge = StoryToolBridge(clock = { 20L })
    private val requests = mutableListOf<StoryLlmRequest>()
    private var settlement = batch()
    private val gateway = object : StoryLlmGateway {
        override suspend fun stream(request: StoryLlmRequest): kotlinx.coroutines.flow.Flow<StoryLlmEvent> {
            requests += request
            return if (request.tools.any { it.function.name == SETTLEMENT_TOOL }) {
                flowOf(StoryLlmEvent.ToolCall(settlement), StoryLlmEvent.Completed)
            } else flowOf(StoryLlmEvent.TextDelta("风声渐起"), StoryLlmEvent.Completed)
        }

        override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
    }

    private fun engine() = StoryRoomOrchestrator(db, gateway, roomManager = manager)

    private fun proposal(action: String, vararg fields: Pair<String, String>) =
        ProtocolToolCall(storyId(), "propose_cast_change", buildJsonObject {
            put("action", action)
            put("reason", "公开剧情需要")
            fields.forEach { (key, value) -> put(key, value) }
        }.toString())

    private fun create(name: String) =
        proposal("create_room_actor", "actor_name" to name, "description" to "负责调查的核心人物")

    private fun profile(target: String, content: String, field: String = "personality", mode: String = "replace") =
        ProtocolToolCall(storyId(), "propose_cast_change", buildJsonObject {
            put("action", "update_actor_profile")
            put("reason", "公开身份揭露")
            put("participant_id", target)
            putJsonArray("profile_changes") {
                add(buildJsonObject {
                    put("field", field)
                    put("mode", mode)
                    put("content", content)
                })
            }
        }.toString())

    private fun batch(vararg calls: ProtocolToolCall) = ProtocolToolCall(storyId(), SETTLEMENT_TOOL, buildJsonObject {
        putJsonArray("actions") {
            calls.forEach { call ->
                add(buildJsonObject {
                    put("tool", call.name)
                    put("arguments", Json.parseToJsonElement(call.arguments))
                })
            }
        }
    }.toString())

    private suspend fun context(sessionId: String, candidates: List<StoryLibraryCandidate> = emptyList()): StoryToolContext {
        val cast = manager.getCast(sessionId)
        return StoryToolContext(cast.single { it.kind == "GM" }, cast, null, hostStage = StoryHostStage.SETTLEMENT,
            hostCastProposalsEnabled = true, libraryCandidates = candidates)
    }

    private suspend fun snapshot(sessionId: String) =
        requireNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(sessionId, StoryReader.Player).first())

    private suspend fun stageProposal(
        sessionId: String, kind: StoryCastProposalKind, cardId: String? = null, targetId: String? = null,
        name: String = "新角色", changes: List<StoryCastProfileFieldChange> = emptyList(),
    ): StoryCastProposalPayload {
        val anchor = requireNotNull(db.storyRoomDao().getRoom(sessionId)?.activeHeadMessageId)
        return store.upsertCastProposalArtifact(sessionId, anchor, StoryCastProposalPayload(
            storyId(), kind, reason = "完成公开剧情", characterCardId = cardId, targetParticipantId = targetId,
            actorName = name, description = "新人物简介", profileChanges = changes, createdAt = 20L, updatedAt = 20L,
        ))
    }

    @Test fun `主持接受建角与人设提案时保留灵魂字段`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("向导")))
        val id = room.sessionId
        val engine = engine()
        val guide = manager.getCast(id).single { it.kind == "CHARACTER" }
        settlement = batch(
            proposal("create_room_actor", "actor_name" to "旅人", "description" to "入场", "appearance" to "斗篷",
                "speech_style" to "短句", "mannerisms" to "转笔", "boundaries" to "守约"),
            profile(guide.id, "不泄露同伴身份", field = "boundaries"),
        )
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val proposals = snapshot(id).castProposalsByAnchor.values.flatten()
        assertEquals(2, proposals.size)
        val create = proposals.single { it.kind == StoryCastProposalKind.CREATE_ROOM_ACTOR }
        val update = proposals.single { it.kind == StoryCastProposalKind.UPDATE_ACTOR_PROFILE }
        engine.confirmCastProposal(id, create.id, overrideDraft = actor("旅人").copy(description = "手动确认的入场设定"))
        engine.confirmCastProposal(id, update.id)
        val cast = manager.getCast(id)
        val traveler = cast.single { it.displayName == "旅人" }.snapshot()
        assertEquals(listOf("斗篷", "短句", "转笔", "守约"),
            listOf(traveler.appearance, traveler.speechStyle, traveler.mannerisms, traveler.boundaries))
        assertEquals("不泄露同伴身份", cast.single { it.id == guide.id }.snapshot().boundaries)
    }

    @Test fun `主持同回合切景并持久化绘制换景建议`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("向导")))
        val id = room.sessionId
        val station = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("车站")).id)
        val square = catalog.bindSceneToRoom(id, catalog.createSceneAsset(StorySceneAssetDraft("广场")).id)
        catalog.updateStudioConfig(id, StoryRoomStudioConfig(triggerMode = StoryStudioTriggerMode.HOST_SUGGEST))
        settlement = batch(
            ProtocolToolCall(storyId(), "set_active_scene", """{"scene_id":"${square.id}","view_id":"default"}"""),
            ProtocolToolCall(storyId(), "propose_stage_media",
                """{"title":"广场入夜","prompt":"夜色与灯笼","purpose":"scene_backdrop","scene_name":"夜间广场"}"""),
        )
        val engine = engine()
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(id).status)
        val current = snapshot(id)
        assertEquals(square.id, current.activeSceneBindingId)
        assertEquals("default", current.activeSceneViewId)
        val (displayId, suggestion) = current.mediaSuggestionsByAnchor.entries.single()
        assertTrue(current.timeline.filterIsInstance<StoryTimelineItem.Visible>().any { it.messageId == displayId })
        assertEquals(StoryStageMediaPurpose.SCENE_BACKDROP, suggestion.purpose)
        assertEquals("夜间广场", suggestion.sceneName)
        assertTrue(requests.any { request -> request.messages.any { "\"views\"" in it.content && station.id in it.content } })
        assertTrue(store.dismissMediaSuggestionArtifact(id, suggestion.id).dismissed)
        engine.switchBranchHead(id, room.activeHeadMessageId!!)
        assertEquals(station.id, snapshot(id).activeSceneBindingId)
        assertTrue(snapshot(id).mediaSuggestionsByAnchor.isEmpty())
    }

    @Test fun `房间默认开启角色提案且宿主仅注入未活跃角色库候选`() = runBlocking<Unit> {
        val active = catalog.saveCharacter(CharacterCardEntity("active-card", "已入场卡", description = "已有简介",
            createdAt = 1, updatedAt = 1))
        val candidate = catalog.saveCharacter(CharacterCardEntity("candidate-card", "待入场卡", description = "第一行简介\n第二行",
            createdAt = 2, updatedAt = 2))
        val room = room(cast = listOf(StoryParticipantDraft.host(), catalog.buildCharacterParticipantSnapshot(active.id)))
        assertTrue(room.playerSnapshot().roomConfig.hostCastProposalsEnabled)
        val engine = engine()
        settlement = batch(proposal("add_from_library", "character_card_id" to candidate.id))
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(room.sessionId).status)
        val enabled = requests.single { it.tools.any { tool -> tool.function.name == SETTLEMENT_TOOL } }
        val prompt = enabled.messages.joinToString("\n") { it.content }
        assertTrue(enabled.tools.any { it.function.name == "propose_cast_change" })
        assertTrue(prompt.contains("龙套"))
        assertTrue(prompt.contains(candidate.id))
        assertTrue(prompt.contains("第一行简介"))
        assertFalse(prompt.contains("第二行"))
        assertFalse(prompt.contains(active.id))
        val saved = snapshot(room.sessionId).castProposalsByAnchor.values.flatten().single()
        assertEquals(candidate.id, saved.characterCardId)
        assertEquals(StoryCastProposalStatus.PENDING, saved.status)
        assertEquals(2, manager.getCast(room.sessionId).size)
        settlement = batch()
        manager.updateRoomConfig(room.sessionId, hostCastProposalsEnabled = false)
        requests.clear()
        assertEquals("COMPLETED", engine.triggerNarratorAdvance(room.sessionId).status)
        val disabled = requests.single { it.tools.any { tool -> tool.function.name == SETTLEMENT_TOOL } }
        assertFalse(disabled.tools.any { it.function.name == "propose_cast_change" })
        assertFalse(disabled.tools.single { it.function.name == SETTLEMENT_TOOL }.function.parameters.contains("propose_cast_change"))
        assertFalse(disabled.messages.joinToString("\n") { it.content }.contains("角色库候选"))
        val ctx = context(room.sessionId)
        assertFalse(bridge.tools(ctx.copy(hostCastProposalsEnabled = false)).any { it.function.name == "propose_cast_change" })
        assertFalse(bridge.tools(ctx.copy(hostStage = StoryHostStage.PLANNING)).any { it.function.name == "propose_cast_change" })
        assertFalse(bridge.tools(ctx.copy(audience = listOf("GM"))).any { it.function.name == "propose_cast_change" })
    }

    @Test fun `四类动作严格校验并限制单回合数量及重复提案`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(),
            actor("甲").copy(characterCardId = null, personality = "谨慎"), actor("乙")))
        val id = room.sessionId
        val candidates = listOf(StoryLibraryCandidate("one", "旅人", "核心旅人"),
            StoryLibraryCandidate("two", "重名", ""), StoryLibraryCandidate("three", "重名", ""))
        val ctx = context(id, candidates)
        val a = ctx.cast.single { it.displayName == "甲" }
        val b = ctx.cast.single { it.displayName == "乙" }
        val buffer = StoryToolBuffer(StoryStateBoardEnvelope())
        assertEquals(StoryToolCode.INVALID_ARGUMENT, bridge.execute(ctx, buffer, proposal("add_from_library", "character_card_id" to "不存在")).code)
        assertFalse(bridge.execute(ctx, buffer, proposal("add_from_library", "character_card_id" to "重名")).ok)
        val alreadyJoined = ctx.copy(cast = ctx.cast.map { if (it.id == a.id) it.copy(characterCardId = "one") else it })
        assertFalse(bridge.execute(alreadyJoined, buffer, proposal("add_from_library", "character_card_id" to "one")).ok)
        assertFalse(bridge.execute(ctx, buffer, create("新角色").let { call ->
            call.copy(arguments = JsonObject(Json.parseToJsonElement(call.arguments).jsonObject +
                ("reason" to JsonPrimitive("多行\n理由"))).toString())
        }).ok)
        assertFalse(bridge.execute(ctx, buffer, create(" 甲 ")).ok)
        assertFalse(bridge.execute(ctx, buffer, create("新\n角色")).ok)
        assertFalse(bridge.execute(ctx, buffer, create("字".repeat(41))).ok)
        assertFalse(bridge.execute(ctx, buffer, proposal("create_room_actor", "actor_name" to "新", "description" to " ")).ok)
        assertFalse(bridge.execute(ctx, buffer, proposal("archive_actor", "participant_id" to ctx.actor.id)).ok)
        assertFalse(bridge.execute(ctx.copy(cast = ctx.cast.filter { it.id != b.id }), buffer,
            proposal("archive_actor", "participant_id" to a.id)).ok)
        assertFalse(bridge.execute(ctx, buffer, profile(a.id, "谨慎")).ok)
        assertFalse(bridge.execute(ctx, buffer, profile(a.id, "新", field = "systemPrompt")).ok)
        assertFalse(bridge.execute(ctx, buffer, profile(a.id, "新", mode = "remove")).ok)
        assertFalse(bridge.execute(ctx, buffer, profile(a.id, " ")).ok)
        val tooManyChanges = profile(a.id, "果断").let { call ->
            val args = Json.parseToJsonElement(call.arguments).jsonObject
            val change = args.getValue("profile_changes").jsonArray.single()
            call.copy(arguments = JsonObject(args + ("profile_changes" to JsonArray(List(5) { change }))).toString())
        }
        assertFalse(bridge.execute(ctx, buffer, tooManyChanges).ok)
        assertTrue(buffer.castProposals.isEmpty())

        val add = proposal("add_from_library", "character_card_id" to "旅人")
        val archive = proposal("archive_actor", "participant_id" to a.id)
        assertTrue(bridge.execute(ctx, buffer, add).ok)
        assertFalse(bridge.execute(ctx, buffer, proposal("add_from_library", "character_card_id" to "one")).ok)
        assertEquals("one", buffer.castProposals.single().characterCardId)
        assertTrue(bridge.execute(ctx, buffer, archive).ok)
        assertEquals(StoryToolCode.ACTION_LIMIT_EXCEEDED, bridge.execute(ctx, buffer, create("新角色")).code)
        assertEquals(buffer.castProposals, buffer.settlementSnapshot().castProposals)
        val profiles = StoryToolBuffer(StoryStateBoardEnvelope())
        assertTrue(bridge.execute(ctx, profiles, profile("甲", "果断")).ok)
        assertFalse(bridge.execute(ctx, profiles, profile(a.id, "开朗")).ok)
        assertTrue(bridge.execute(ctx, profiles, create("旅伴")).ok)
        assertEquals(setOf(StoryCastProposalKind.UPDATE_ACTOR_PROFILE, StoryCastProposalKind.CREATE_ROOM_ACTOR),
            profiles.castProposals.map { it.kind }.toSet())

        val atomic = StoryToolBuffer(StoryStateBoardEnvelope())
        assertFalse(bridge.execute(ctx, atomic, batch(create("旅伴"), create(" 旅伴 "))).ok)
        assertTrue(atomic.castProposals.isEmpty())
        assertEquals(StoryToolCode.ACTION_LIMIT_EXCEEDED,
            bridge.execute(ctx, atomic, batch(create("旅伴一"), create("旅伴二"), create("旅伴三"))).code)
        assertTrue(atomic.castProposals.isEmpty())
        val legacy = bridge.executeHostRound(ctx, atomic, listOf(create("旅伴")), 0).single()
        assertTrue(legacy.ok && legacy.terminal)
        assertEquals(1, atomic.castProposals.size)

        val privateMessage = MessageEntity("private", id, "user", "红石门后藏着王冠", createdAt = 3L)
        val guard = StoryWorldSettlement(privateMessage.id, listOf(privateMessage), privateMessage)
        assertFalse(bridge.tools(ctx.copy(worldSettlement = guard)).any { it.function.name == "propose_cast_change" })
        val guarded = StoryToolBuffer(StoryStateBoardEnvelope())
        val secret = create("红石门后藏着王冠")
        assertEquals(StoryToolCode.PRIVATE_WORLD_TEXT,
            bridge.execute(ctx.copy(publicEffectGuard = guard), guarded, batch(secret)).code)
        assertTrue(guarded.castProposals.isEmpty())
        assertTrue(guarded.unsafeSettlementOutput)
    }

    @Test fun `批量结算落盘且空正文主持锚点挂接到可见消息`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲"), actor("乙")))
        val id = room.sessionId
        val ctx = context(id, listOf(StoryLibraryCandidate("card", "旅人", "简介")))
        val first = StoryToolBuffer(StoryStateBoardEnvelope())
        val receipt = bridge.execute(ctx, first, batch(create("新角色"), proposal("add_from_library", "character_card_id" to "card")))
        assertTrue(receipt.ok && receipt.terminal)
        assertEquals(JsonPrimitive(2), Json.parseToJsonElement(receipt.body).jsonObject["cast_proposals_count"])
        val runs = store
        val lease = runs.acquire(id, "cast-settlement", "CONTINUE", null).run
        val scope = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val anchor = MessageEntity("cast-gm-anchor", id, "assistant", "", createdAt = 20L,
            parentMessageId = scope.activeHeadMessageId, storyAuthorKind = "GM", storyParticipantId = ctx.actor.id)
        val committed = runs.commit(lease, anchor, ctx.actor, first, scope)
        val public = MessageEntity("cast-public-anchor", id, "assistant", "公开后续", createdAt = 21L,
            parentMessageId = anchor.id, storyAuthorKind = "NARRATOR")
        val completed = runs.commit(committed, public)
        runs.finish(completed, "COMPLETED")
        val rows = db.storyArtifactDao().getArtifacts(id, StoryArtifactKind.CAST_PROPOSAL.name)
        assertEquals(2, rows.size)
        rows.forEach { row ->
            assertEquals(anchor.id, row.anchorMessageId)
            assertEquals("CAST_PROPOSAL", row.scopeKey)
            assertNull(row.visibleToJson)
            assertEquals(anchor.id, db.storyArtifactDao().getArtifactSources(id, row.id).single().messageId)
        }
        val proposals = snapshot(id).castProposalsByAnchor
        assertEquals(first.castProposals.sortedBy { it.id }, proposals.getValue(public.id))
        assertFalse(proposals.containsKey(anchor.id))
        val dismissed = engine().dismissCastProposal(id, first.castProposals.first().id)
        assertEquals(StoryCastProposalStatus.DISMISSED, dismissed.status)
        assertEquals(dismissed, snapshot(id).castProposalsByAnchor.getValue(public.id).single { it.id == dismissed.id })
        assertEquals(anchor.id, runs.getCastProposalArtifact(id, dismissed.id)?.first?.anchorMessageId)
        assertEquals(1, db.storyArtifactDao().getArtifactSources(id,
            requireNotNull(runs.getCastProposalArtifact(id, dismissed.id)).first.id).size)

        val second = StoryToolBuffer(StoryStateBoardEnvelope())
        val ctx2 = context(id)
        val secondReceipt = bridge.execute(ctx2, second, batch(
            proposal("archive_actor", "participant_id" to "甲"), profile("乙", "坚毅"),
        ))
        assertTrue(secondReceipt.ok && secondReceipt.terminal)
        val lease2 = runs.acquire(id, "cast-settlement-next", "CONTINUE", null).run
        val scope2 = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val anchor2 = MessageEntity("cast-second-anchor", id, "assistant", "角色关系发生变化", createdAt = 22L,
            parentMessageId = scope2.activeHeadMessageId, storyAuthorKind = "NARRATOR")
        val finished2 = runs.commit(lease2, anchor2, ctx2.actor, second, scope2)
        runs.finish(finished2, "COMPLETED")
        val allProposals = snapshot(id).castProposalsByAnchor
        assertEquals(second.castProposals.sortedBy { it.id }, allProposals.getValue(anchor2.id))
        assertEquals(StoryCastProposalKind.entries.toSet(), allProposals.values.flatten().map { it.kind }.toSet())
    }

    @Test fun `同一回合不同主持锚点相同建角目标只落库一次`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val ctx = context(id)
        val runs = store
        var lease = runs.acquire(id, "cast-dedup", "CONTINUE", null).run
        for ((index, name) in listOf("Dr-Kael", "dr-kael", "其他角色").withIndex()) {
            val buffer = StoryToolBuffer(StoryStateBoardEnvelope())
            assertTrue(bridge.execute(ctx, buffer, batch(create(name))).ok)
            val scope = access.openScope(id, StoryReader.Player, StoryReader.Gm)
            val msg = MessageEntity("cast-dedup-$index", id, "assistant", "主持结算", createdAt = 20L + index,
                parentMessageId = scope.activeHeadMessageId, storyAuthorKind = "GM", storyParticipantId = ctx.actor.id)
            lease = runs.commit(lease, msg, ctx.actor, buffer, scope)
        }
        runs.finish(lease, "COMPLETED")
        val retry = runs.acquire(id, "cast-dedup-retry", "CONTINUE", null).run
        val retryBuffer = StoryToolBuffer(StoryStateBoardEnvelope())
        assertTrue(bridge.execute(ctx, retryBuffer, batch(create("Dr-Kael"))).ok)
        val retryScope = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val retryAnchor = MessageEntity("cast-dedup-retry-anchor", id, "assistant", "再次结算", createdAt = 23,
            parentMessageId = retryScope.activeHeadMessageId, storyAuthorKind = "GM", storyParticipantId = ctx.actor.id)
        runs.finish(runs.commit(retry, retryAnchor, ctx.actor, retryBuffer, retryScope), "COMPLETED")
        val rows = db.storyArtifactDao().getArtifacts(id, StoryArtifactKind.CAST_PROPOSAL.name)
        val proposals = rows.map { requireNotNull(StoryCastProposalCodec.decode(it.payloadJson)) }
        assertEquals(setOf("Dr-Kael", "其他角色"), proposals.map { it.actorName }.toSet())
        assertEquals(2, rows.size)
        assertEquals("cast-dedup-0", rows.single { StoryCastProposalCodec.decode(it.payloadJson)?.actorName == "Dr-Kael" }.anchorMessageId)
    }

    @Test fun `确认新建角色和入库角色以及人设修改均保留正确作用域`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲")))
        val id = room.sessionId
        val engine = engine()
        val card = catalog.saveCharacter(CharacterCardEntity("library", "库内旅人", description = "原简介",
            personality = "谨慎", speechModelId = "speech", voiceId = "voice", createdAt = 1, updatedAt = 2))
        val local = stageProposal(id, StoryCastProposalKind.CREATE_ROOM_ACTOR, name = "本房人物")
        val created = engine.confirmCastProposal(id, local.id)
        assertEquals(StoryCastProposalStatus.APPLIED, created.status)
        val localSeat = manager.getCast(id).single { it.id == created.appliedParticipantId }
        assertNull(localSeat.characterCardId)
        assertNull(localSeat.modelId)
        assertEquals(listOf(card.id), db.characterCardDao().getAll().map { it.id })
        assertTrue(runCatching { engine.confirmCastProposal(id, local.id) }.isFailure)

        val save = stageProposal(id, StoryCastProposalKind.CREATE_ROOM_ACTOR, name = "待确认名称")
        val saved = engine.confirmCastProposal(id, save.id,
            overrideDraft = StoryParticipantDraft("用户修订", description = "用户修订简介", saveToLibrary = true),
            saveToLibrary = true)
        val savedSeat = manager.getCast(id).single { it.id == saved.appliedParticipantId }
        val savedCard = requireNotNull(catalog.getCharacter(requireNotNull(savedSeat.characterCardId)))
        assertEquals("用户修订", savedCard.name)
        assertEquals("用户修订简介", savedCard.description)

        val add = stageProposal(id, StoryCastProposalKind.ADD_FROM_LIBRARY, cardId = card.id)
        val joined = engine.confirmCastProposal(id, add.id)
        val seat = manager.getCast(id).single { it.id == joined.appliedParticipantId }
        assertEquals(card.id, seat.characterCardId)
        assertEquals(card.description, seat.profile().description)
        assertEquals(card.speechModelId, seat.speechModelId)
        assertEquals(card.voiceId, seat.voiceId)
        val duplicate = stageProposal(id, StoryCastProposalKind.ADD_FROM_LIBRARY, cardId = card.id)
        assertTrue(runCatching { engine.confirmCastProposal(id, duplicate.id) }.isFailure)
        val missing = stageProposal(id, StoryCastProposalKind.ADD_FROM_LIBRARY, cardId = "missing")
        assertTrue(runCatching { engine.confirmCastProposal(id, missing.id) }.exceptionOrNull()?.message.orEmpty().contains("已删除"))

        val update = stageProposal(id, StoryCastProposalKind.UPDATE_ACTOR_PROFILE, targetId = seat.id,
            changes = listOf(StoryCastProfileFieldChange("personality", StoryProfilePatchMode.REPLACE, "果断")))
        assertEquals(StoryCastProposalStatus.APPLIED, engine.confirmCastProposal(id, update.id).status)
        assertEquals("果断", manager.getCast(id).single { it.id == seat.id }.profile().personality)
        assertEquals(card, catalog.getCharacter(card.id))
    }

    @Test fun `归档释放活跃名额分支重放恢复并保留历史发言归因`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("归档分支",
            listOf(StoryParticipantDraft.host(), actor("退场角色")) + (1..10).map { actor("角色$it") },
            opening = "公开开场", initialState = StoryInitialStateDraft(cards = listOf(
                StoryInitialStateCardDraft(participantIndex = 1,
                    fields = listOf(StateField("marker", "退场角色专属状态", "text", JsonPrimitive("完好")))),
            )),
        ))
        val id = room.sessionId
        val original = manager.getCast(id).single { it.displayName == "退场角色" }
        val speech = message(id, "历史发言", room.activeHeadMessageId, author = "CHARACTER", seat = original.id)
        val early = message(id, "早期分支", speech.id, makeHead = false)
        val exit = message(id, "剧情弧线结束", speech.id)
        val proposal = stageProposal(id, StoryCastProposalKind.ARCHIVE_ACTOR, targetId = original.id)
        val engine = engine()
        assertEquals(StoryCastProposalStatus.APPLIED, engine.confirmCastProposal(id, proposal.id).status)
        val archived = manager.getCast(id).single { it.id == original.id }
        assertFalse(archived.isAvailable())
        assertTrue(archived.isArchivedOnBranch())
        assertFalse(manager.getCast(id).activeCharacterSeats().any { it.id == original.id })
        assertNull(StorySpeakerScheduler().manual(manager.getCast(id), "退场角色", original.id))
        val scope = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val context = StoryTurnContextBuilder(db).build(scope, StoryContextOptions(hostSettlementBoard = true))
        assertFalse(context.stateBoardText.contains("退场角色专属状态"))
        val roster = context.messages.first { it.content.contains("## 当前席位状态") }.content
            .substringAfter("## 当前席位状态").substringBefore("\n\n")
        assertFalse(roster.contains("退场角色"))
        val timeline = snapshot(id).timeline.filterIsInstance<StoryTimelineItem.Visible>()
        assertEquals(original.displayName, timeline.single { it.messageId == speech.id }.authorName)
        val join = stageProposal(id, StoryCastProposalKind.CREATE_ROOM_ACTOR, name = "接替角色")
        val added = engine.confirmCastProposal(id, join.id)
        assertEquals(12, manager.getCast(id).count { it.isActiveOnBranch() })
        assertEquals(early.id, store.switchToBranch(id, early.id).activeHeadMessageId)
        val restored = manager.getCast(id).single { it.id == original.id }
        assertTrue(restored.isActiveOnBranch())
        assertTrue(restored.isAvailable())
        val notYetJoined = manager.getCast(id).single { it.id == added.appliedParticipantId }
        assertFalse(notYetJoined.isActiveOnBranch())
        assertTrue(notYetJoined.snapshot().notYetJoinedOnBranch)
        val earlyScope = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val earlyContext = StoryTurnContextBuilder(db).build(earlyScope, StoryContextOptions(hostSettlementBoard = true))
        val earlyRoster = earlyContext.messages.first { it.content.contains("## 当前席位状态") }.content
            .substringAfter("## 当前席位状态").substringBefore("\n\n")
        assertTrue(earlyRoster.contains("退场角色"))
        assertFalse(earlyRoster.contains("接替角色"))
        assertTrue(earlyContext.stateBoardText.contains("退场角色专属状态"))
        assertTrue(snapshot(id).castProposalsByAnchor.isEmpty())
        assertEquals(exit.id, store.switchToBranch(id, exit.id).activeHeadMessageId)
        assertTrue(manager.getCast(id).single { it.id == original.id }.isArchivedOnBranch())
        assertTrue(manager.getCast(id).single { it.id == added.appliedParticipantId }.isAvailable())
    }

    @Test fun `归档提案可改为暂离以及普通提案可驳回`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲"), actor("乙")))
        val id = room.sessionId
        val seat = manager.getCast(id).single { it.displayName == "甲" }
        val engine = engine()
        val archive = stageProposal(id, StoryCastProposalKind.ARCHIVE_ACTOR, targetId = seat.id)
        val absent = engine.markCastProposalAbsentInstead(id, archive.id)
        assertEquals(StoryCastProposalStatus.DISMISSED, absent.status)
        val updated = manager.getCast(id).single { it.id == seat.id }
        assertTrue(updated.isActiveOnBranch())
        assertEquals("ABSENT", updated.presence)
        assertEquals(archive.reason, updated.snapshot().absenceNote)
        assertEquals("GM", updated.snapshot().absenceUpdatedBy)
        val create = stageProposal(id, StoryCastProposalKind.CREATE_ROOM_ACTOR)
        assertTrue(runCatching { engine.markCastProposalAbsentInstead(id, create.id) }.isFailure)
        assertEquals(StoryCastProposalStatus.DISMISSED, engine.dismissCastProposal(id, create.id).status)
        assertTrue(runCatching { engine.confirmCastProposal(id, create.id) }.isFailure)
        assertEquals(3, manager.getCast(id).size)
    }
}
