package com.promenar.infinity.data.story.access

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.rag.ExtractedEdge
import com.promenar.infinity.data.rag.ExtractionResult
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.*
import com.promenar.infinity.data.story.graph.*
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.toStoryBlob
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryAntiLeakAdversarialTest : StoryTestRoom() {
    @Test fun `公开同步在手动房间先规划且只将主持私聊送给统一结算`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft(
            "门廊", listOf(StoryParticipantDraft.host(), actor("访客")), scheduling = StoryScheduling.MANUAL,
        ))
        val id = room.sessionId
        val actorId = manager.getCast(id).single { it.kind == "CHARACTER" }.id
        val publicText = "检查门廊"
        val hostText = "幕后哨兵 432193"
        val actorText = "访客哨兵 274335"
        val consequence = "木栅升起"
        val order = mutableListOf<String>()
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow {
                val prompt = request.messages.joinToString("\n") { it.content }
                check(publicText in prompt)
                val text = when {
                    "玩家授权世界结算" in prompt -> {
                        order += "结算"
                        check(hostText in prompt && actorText !in prompt)
                        if (request.messages.last().role == "tool") consequence else {
                            emit(StoryLlmEvent.ToolCall(ProtocolToolCall("effect", "state_define",
                                """{"target":"shared","title":"场景","fields":[{"key":"door","label":"门口","type":"text","value":"通路已打开"}]}""")))
                            ""
                        }
                    }
                    "幕后规划" in prompt -> {
                        order += "规划"
                        check(hostText !in prompt && actorText !in prompt)
                        emit(StoryLlmEvent.ToolCall(ProtocolToolCall("plan", "propose_next_speakers",
                            """{"steps":[{"participant_id":"$actorId","audience":"PUBLIC","visible_to":null}]}""")))
                        ""
                    }
                    actorText in prompt -> {
                        order += "私聊"
                        check(hostText !in prompt)
                        "访客点头"
                    }
                    request.tools.isEmpty() -> {
                        order += "旁白"
                        check(hostText !in prompt && actorText !in prompt && consequence in prompt)
                        "冷风吹过门廊"
                    }
                    else -> {
                        order += "公开"
                        check(hostText !in prompt && actorText !in prompt)
                        "访客向门边走去"
                    }
                }
                if (text.isNotEmpty()) emit(StoryLlmEvent.TextDelta(text))
                emit(StoryLlmEvent.Completed)
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val run = engine.sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, publicText),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, hostText, listOf("GM"), settleWorldEffects = true),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, actorText, listOf(actorId)),
        ))
        assertThat(run.status).isEqualTo("COMPLETED")
        assertThat(order).containsExactly("私聊", "规划", "公开", "结算", "结算", "旁白").inOrder()
        val reply = db.storyRoomDao().getRoom(id)!!.activeHeadMessageId!!
        assertThat(runCatching { engine.rerollMessage(id, reply, StoryReader.Player, "single-reroll") }.isFailure).isTrue()
        assertThat(db.storyRoomDao().getRunByRequestKey(id, "single-reroll")).isNull()
    }

    @Test fun `同受众私聊分轨各自回复且公开阶段只接收获准的外在后果`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft(
            "舞台", listOf(StoryParticipantDraft.host(), actor("甲")),
            scheduling = StoryScheduling.GM_LED, allowBackstageActions = true,
        ))
        val id = room.sessionId
        val npc = manager.getCast(id).single { it.kind == "CHARACTER" }
        val marked = "授权片段 917234"
        val unmarked = "禁止合并 528746"
        val markedReply = "授权回执 637812"
        val unmarkedReply = "独立回执 491263"
        val calls = mutableListOf<String>()
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow {
                val prompt = request.messages.joinToString("\n") { it.content }
                val text = when {
                    "玩家授权世界结算" in prompt -> {
                        calls += "settlement"
                        check(marked in prompt && markedReply in prompt && unmarked !in prompt && unmarkedReply !in prompt)
                        if (request.messages.last().role == "tool") "门边的铁链松开" else {
                            emit(StoryLlmEvent.ToolCall(ProtocolToolCall("effect", "state_define",
                                """{"target":"shared","title":"场景","fields":[{"key":"door","label":"门口","type":"text","value":"通路已打开"}]}""")))
                            ""
                        }
                    }
                    "幕后规划" in prompt -> {
                        calls += "planning"
                        check(listOf(marked, unmarked, markedReply, unmarkedReply).none { it in prompt })
                        emit(StoryLlmEvent.ToolCall(ProtocolToolCall("plan", "propose_next_speakers",
                            """{"steps":[{"participant_id":"${npc.id}","audience":"PUBLIC","visible_to":null}]}""")))
                        ""
                    }
                    marked in prompt -> {
                        calls += "marked"
                        check(unmarked !in prompt && unmarkedReply !in prompt)
                        markedReply
                    }
                    unmarked in prompt -> {
                        calls += "unmarked"
                        check(marked !in prompt && markedReply !in prompt)
                        unmarkedReply
                    }
                    else -> {
                        calls += if (request.tools.isEmpty()) "narrator" else "public"
                        check(listOf(markedReply, unmarkedReply).none { it in prompt })
                        "风吹过门厅"
                    }
                }
                if (text.isNotEmpty()) emit(StoryLlmEvent.TextDelta(text))
                emit(StoryLlmEvent.Completed)
            }
        }
        val actions = listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, marked, listOf(npc.id), true),
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "查看门厅"),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, unmarked, listOf(npc.id)),
        )
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, actions)
        assertThat(run.status).isEqualTo("COMPLETED")
        assertThat(calls).containsExactly("marked", "unmarked", "planning", "public", "settlement", "settlement", "narrator").inOrder()
        val messages = db.storyRoomDao().getMessages(id)
        check(messages.filter { it.visibleToJson == null }.none { row ->
            listOf(marked, unmarked, markedReply, unmarkedReply).any { it in row.content }
        })
    }

    @Test fun `同步世界结算拒绝公开工具复述和隐藏身份且允许安全重生成`() = runBlocking<Unit> {
        val retiredName = "测试隐匿席位"
        val room = room(cast = listOf(
            StoryParticipantDraft.host(), actor("守门者").copy(present = false), actor(retiredName),
        ))
        val id = room.sessionId
        val cast = manager.getCast(id)
        val keeper = cast.single { it.displayName == "守门者" }
        manager.removeParticipant(id, cast.single { it.displayName == retiredName }.id)
        val rooms = db.storyRoomDao()
        val artifacts = db.storyArtifactDao()
        val suffix = "界外标记 641825"
        var mode = 0
        var worldCalls = 0
        var narratorCalls = 0
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow {
                val guidance = request.messages.first().content
                val world = "玩家授权世界结算" in guidance
                if (world && request.messages.last().role != "tool") {
                    worldCalls++
                    check(suffix !in guidance && retiredName !in guidance)
                    val marker = if (mode == 0) suffix else "门闩"
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("field", "state_define",
                        """{"target":"shared","title":"舞台","fields":[{"key":"door","label":"$marker","type":"text","value":"松开"}]}""")))
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("entry", "set_actor_presence",
                        """{"participant_id":"${keeper.id}","presence":"PRESENT"}""")))
                } else if (world) {
                    emit(StoryLlmEvent.TextDelta(if (mode == 1) retiredName else "门边的铁链落地"))
                } else {
                    narratorCalls++
                    check(retiredName !in guidance && suffix !in guidance)
                    emit(StoryLlmEvent.TextDelta("门边传来一声闷响"))
                }
                emit(StoryLlmEvent.Completed)
            }
        }
        val engine = StoryRoomOrchestrator(db, gateway)
        val source = StorySyncActionInput(StorySyncActionChannel.PRIVATE,
            "测试前缀".repeat(510) + suffix, listOf("GM"), true)
        val first = engine.sendSyncTurn(id, listOf(source))
        assertThat(first.status).isEqualTo("FAILED")
        val root = rooms.getMessages(id).single { StorySyncTurnCodec.isTagged(it.turnContext) }
        suspend fun unchanged() {
            assertThat(rooms.getRoom(id)?.activeHeadMessageId).isEqualTo(root.id)
            assertThat(rooms.getParticipants(id).single { it.id == keeper.id }.presence).isEqualTo("ABSENT")
            assertThat(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND)).isEmpty()
            assertThat(artifacts.getStateVersions(id).map { it.source }).containsExactly("INITIAL")
        }
        unchanged()
        mode = 1
        assertThat(engine.regenerateFromPlayerMessage(id, root.id, StoryReader.Player).status).isEqualTo("FAILED")
        unchanged()
        mode = 2
        val regenerated = engine.regenerateFromPlayerMessage(id, root.id, StoryReader.Player)
        assertThat(regenerated.status).isEqualTo("COMPLETED")
        assertThat(worldCalls).isEqualTo(3)
        assertThat(narratorCalls).isEqualTo(1)
        val world = artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND).single()
        assertThat(artifacts.getArtifactSources(id, world.id).map { it.messageId }).containsExactly(root.id)
        assertThat(rooms.getParticipants(id).single { it.id == keeper.id }.presence).isEqualTo("PRESENT")
        engine.deleteMessage(id, root.id, StoryReader.Player)
        assertThat(rooms.getRoom(id)?.activeHeadMessageId).isEqualTo(room.activeHeadMessageId)
        assertThat(rooms.getParticipants(id).single { it.id == keeper.id }.presence).isEqualTo("ABSENT")
        assertThat(artifacts.getArtifacts(id, WORLD_SETTLEMENT_KIND)).isEmpty()
        assertThat(artifacts.getStateVersions(id).map { it.source }).containsExactly("INITIAL")
    }

    @Test fun `相同状态字段键的两条私聊仍保留各自受众和值`() = runBlocking<Unit> {
        val room = room(cast = listOf(StoryParticipantDraft.host(), actor("甲"), actor("乙")))
        val id = room.sessionId
        val first = manager.getCast(id).single { it.displayName == "甲" }
        val second = manager.getCast(id).single { it.displayName == "乙" }
        val firstHint = "第一轨测试输入"
        val firstValue = "第一轨状态哨兵"
        val secondValue = "第二轨状态哨兵"
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow {
                val prompt = request.messages.joinToString("\n") { it.content }
                if ("主持人定向私聊" in prompt && request.messages.last().role != "tool") {
                    val value = if (firstHint in prompt) firstValue else secondValue
                    check(firstValue !in prompt && secondValue !in prompt)
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("field", "state_define",
                        """{"target":"shared","title":"舞台","fields":[{"key":"common","label":"进度","type":"text","value":"$value"}]}""")))
                } else {
                    emit(StoryLlmEvent.TextDelta("席位确认"))
                }
                emit(StoryLlmEvent.Completed)
            }
        }
        val inputs = listOf(
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, firstHint, listOf("GM", first.id)),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, "第二轨测试输入", listOf("GM", second.id)),
        )
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, inputs)
        assertThat(run.status).isEqualTo("COMPLETED")
        suspend fun fields(seatId: String) = checkNotNull(
            StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Character(seatId)).first(),
        ).stateBoard.shared.fields.filter { it.key == "common" }
        check(fields(first.id).single().value == JsonPrimitive(firstValue))
        check(fields(second.id).single().value == JsonPrimitive(secondValue))
    }

    @Test fun `公开角色异常输出的私聊片段不会随工具回合再次发出`() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("舞台", listOf(actor("甲")), scheduling = StoryScheduling.ROUND_ROBIN))
        val id = room.sessionId
        val npc = manager.getCast(id).single()
        val sentinel = "私聊测试标记 187625"
        var publicCalls = 0
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
            override suspend fun stream(request: StoryLlmRequest) = flow {
                if ("当前一句私聊" in request.messages.first().content) {
                    emit(StoryLlmEvent.TextDelta("低声确认"))
                } else {
                    publicCalls++
                    check(request.messages.none { sentinel in it.content })
                    emit(StoryLlmEvent.TextDelta(sentinel))
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("roll", "roll_dice", """{"expression":"1d6"}""")))
                }
                emit(StoryLlmEvent.Completed)
            }
        }
        val run = StoryRoomOrchestrator(db, gateway).sendSyncTurn(id, listOf(
            StorySyncActionInput(StorySyncActionChannel.PUBLIC, "观察四周"),
            StorySyncActionInput(StorySyncActionChannel.PRIVATE, sentinel, listOf(npc.id)),
        ))
        assertThat(run.status).isEqualTo("FAILED")
        assertThat(publicCalls).isEqualTo(1)
        assertThat(db.storyArtifactDao().getAllDiceRolls(id)).isEmpty()
        check(db.storyRoomDao().getMessages(id).none { it.visibleToJson == null && sentinel in it.content })
    }

    @Test fun `后台表情事件和伪造的公开事件都不会污染玩家投影`() = runBlocking<Unit> {
        val asset = catalog.importPortraitAsset(portraitGif())
        val manifest = StoryPortraitManifest(expressions = mapOf("happy" to asset, "sad" to asset, "angry" to asset))
        val room = room(cast = listOf(
            actor("甲").copy(portraitManifest = manifest),
            StoryParticipantDraft.host(),
        ))
        val id = room.sessionId
        val (npc, gm) = manager.getCast(id)
        var mood: String? = "happy"
        val gateway = object : StoryLlmGateway {
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null

            override suspend fun stream(request: StoryLlmRequest) = flow {
                val current = mood
                if (current != null && request.messages.last().role != "tool") {
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall("expression", "set_expression", """{"mood":"$current"}""")))
                } else emit(StoryLlmEvent.TextDelta("发言"))
                emit(StoryLlmEvent.Completed)
            }
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        assertThat(orchestrator.triggerActorTurn(id, npc.id).status).isEqualTo("COMPLETED")
        mood = "sad"
        assertThat(orchestrator.triggerActorTurn(id, npc.id, listOf(npc.id, "GM")).status).isEqualTo("COMPLETED")
        mood = "angry"
        mood = null
        assertThat(orchestrator.triggerActorTurn(id, gm.id, listOf("GM")).status).isEqualTo("COMPLETED")
        // 历史 v41 数据可能仍含主持人表情，投影时统一清除。
        val hostMessage = db.storyRoomDao().getMessages(id).last()
        db.storyArtifactDao().insertArtifact(StoryArtifactEntity(
            storyId(), id, hostMessage.id, EXPRESSION_EVENT_KIND, "PRIVATE", "expression:${gm.id}",
            hostMessage.visibleToJson, Json.encodeToString(StoryExpressionEvent(gm.id, "angry")), createdAt = 1,
        ))
        assertThat(orchestrator.triggerActorTurn(id, npc.id).status).isEqualTo("COMPLETED")

        val dao = db.storyArtifactDao()
        val private = dao.getArtifacts(id, EXPRESSION_EVENT_KIND).filter { it.scopeKey == "PRIVATE" }
        assertThat(private).hasSize(2)
        for (event in private) {
            val anchor = db.storyRoomDao().getMessage(id, event.anchorMessageId)!!
            assertThat(event.visibleToJson).isEqualTo(anchor.visibleToJson)
            dao.insertArtifact(event.copy(id = storyId(), scopeKey = "PUBLIC", visibleToJson = null))
        }
        val snapshots = StoryRoomSnapshotService(db)
        val player = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertThat(player.actorMoods).containsExactly(npc.id, "happy")
        assertThat(player.timeline.filterIsInstance<StoryTimelineItem.HiddenPrivateEvent>()).hasSize(2)
        assertThat(player.timeline.filterIsInstance<StoryTimelineItem.Visible>().mapNotNull { it.expressionMood })
            .containsExactly("happy", "happy")
        val backstage = snapshots.observeRoomSnapshot(id, StoryReader.Gm).first()!!
        assertThat(backstage.actorMoods).containsExactly(npc.id, "sad")
    }

    @Test fun `公开阶段即使发言者有权限也只能注入公开数据`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙"), actor("老陈", true)))
        val seats = db.storyRoomDao().getParticipants(room.sessionId)
        val a = StoryReader.Character(seats.first { it.displayName == "甲" }.id)
        val b = StoryReader.Character(seats.first { it.displayName == "乙" }.id)
        val policy = StoryAccessPolicy(db)
        val scope = policy.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        val acl = """["GM"]"""
        assertThat(scope.access.isVisibleToReader(acl, StoryReader.Gm)).isTrue()
        assertThat(scope.access.isAllowedForStage(acl, StoryReader.Gm, null)).isFalse()
        assertThat(scope.access.isAllowedForStage(acl, StoryReader.Gm, listOf("GM"))).isTrue()
        assertThat(scope.access.isAllowedForStage(acl, StoryReader.Gm, listOf("GM", "PLAYER"))).isFalse()
        val private = com.promenar.infinity.data.story.storage.StoryVisibilityCodec.encode(listOf(a.participantId), seats.map { it.id }.toSet())
        assertThat(scope.access.isAllowedForStage(private, a, listOf(a.participantId))).isTrue()
        assertThat(scope.access.isAllowedForStage(private, b, listOf(a.participantId))).isFalse()
        assertThat(scope.access.isAllowedForStage("""[""]""", StoryReader.Gm, listOf("GM"))).isFalse()
    }

    @Test fun `成对双房间对无权观众逐项等价且有权私密阶段完整召回`() = runBlocking<Unit> {
        val card = catalog.saveCharacter(CharacterCardEntity(
            "b5ddacd4-b584-4f94-a917-fe43766d4ff2", "角色 A", systemPrompt = "{{char}}和{{user}}守住城门",
            secretNotes = "秘种独白", createdAt = 1, updatedAt = 1,
        ))
        val commonBook = catalog.saveLorebook(Lorebook(listOf(
            LorebookEntry("common", content = "公开地理", constant = true),
            LorebookEntry("semantic", content = "语义地理"),
        ), name = "城市"))
        val privateBook = catalog.saveLorebook(Lorebook(listOf(
            LorebookEntry("private", content = "秘种世界", constant = true, visibleRoles = listOf("card:${card.id}")),
            LorebookEntry("unresolved", content = "秘种未解析", constant = true,
                visibleRoles = listOf("GM", "card:afcf8375-e768-409e-a9de-0ce8de53980e")),
        ), name = "幕后"))
        val access = StoryAccessPolicy(db)
        val retrieval = StoryRetrievalService(db)
        val graph = StoryGraphService(db)
        val builder = StoryTurnContextBuilder(db, retrieval, graph)
        val options = StoryContextOptions(query = "城门 守卫", queryEmbedding = floatArrayOf(1f, 0f), embeddingModelKey = "vec")
        val codec = db.storyArtifactDao()
        val rooms = db.storyRoomDao()

        suspend fun populate(withSecrets: Boolean): AdversarialRoom {
            val aDraft = catalog.buildCharacterParticipantSnapshot(card.id).let {
                if (withSecrets) it else it.copy(secretNotes = "")
            }
            val room = manager.createRoom(StoryRoomDraft(
                "对抗房间", listOf(aDraft, actor("角色 B"), actor("主持人", true), actor("老陈")),
                lorebookIds = if (withSecrets) listOf(commonBook.id, privateBook.id) else listOf(commonBook.id),
                opening = "城门通向广场", roomConfig = StoryRoomConfig(graphEnabled = true),
            ))
            val id = room.sessionId
            val cast = rooms.getParticipants(id).associateBy { it.displayName }
            val aId = cast.getValue("角色 A").id
            val bId = cast.getValue("角色 B").id
            val gmId = cast.getValue("主持人").id
            val chenId = cast.getValue("老陈").id
            val a = StoryReader.Character(aId)
            val b = StoryReader.Character(bId)
            val start = requireNotNull(room.activeHeadMessageId)
            val semantic = commonBook.entries.single { it.content == "语义地理" }
            val binding = rooms.getLorebookBindings(id).first()
            rooms.saveLoreEmbeddings(listOf(StoryLoreEmbeddingEntity(
                binding.id, binding.bindingRevision, semantic.id, "vec", floatArrayOf(1f, 0f).toStoryBlob(), 1,
            )))
            val public = message(id, "广场守卫守护城堡", start, "CHARACTER", bId)
            val privateA = if (withSecrets) message(id, "城门 守卫 秘种暗语", public.id, "CHARACTER", aId, listOf(aId, "PLAYER")) else null
            val privateGm = if (withSecrets) message(id, "城门 守卫 秘种幕后", privateA?.id, "GM", gmId, listOf("GM", chenId)) else null
            val head = message(id, "询问城门", privateGm?.id ?: public.id)
            val publicScope = access.openScope(id, StoryReader.Player, b)
            retrieval.storeMemory(publicScope, "p1", listOf(start), "城门通向广场")
            retrieval.storeMemory(publicScope, "p2", listOf(public.id), "守卫保护城堡")
            retrieval.storeState(publicScope, "城门", "状态", "公开开启", listOf(public.id), commitMessageId = public.id)
            graph.record(publicScope, listOf(start), listOf(StoryGraphFact("城门", "通向", "广场")), listOf(
                StoryGraphNode("城门", listOf("正门")),
            ))
            graph.record(publicScope, listOf(public.id), listOf(StoryGraphFact("广场", "保护", "城堡")))
            val publicField = StateField("都城", "都城", "text", JsonPrimitive("公开状态"))
            val gmField = StateField("机关", "机关", "text", JsonPrimitive("秘种状态"))
            val aCard = StoryActorStateCard(
                "card-secret", aId, StoryVisibility.SECRET, listOf(aId), StateBoard("秘种状态卡", listOf(
                    StateField("职责", "职责", "text", JsonPrimitive("秘种字段")),
                )),
            )
            val state = StoryStateBoardEnvelope(
                shared = StoryBoardPartition(
                    StateBoard("状态板", if (withSecrets) listOf(publicField, gmField) else listOf(publicField)),
                    if (withSecrets) mapOf(gmField.key to StoryFieldAcl(StoryVisibility.SECRET, listOf("GM"))) else emptyMap(),
                ),
                cards = if (withSecrets) listOf(aCard) else emptyList(),
            )
            codec.insertStateVersion(StoryStateBoardVersionEntity(
                "state-$id", id, head.id, "TURN", Json.encodeToString(state), 1,
            ))
            if (privateA == null || privateGm == null) return AdversarialRoom(id, a, b)

            val gmScope = access.openScope(id, StoryReader.Player, StoryReader.Gm, listOf("GM"))
            val aScope = access.openScope(id, StoryReader.Player, a, listOf(aId))
            retrieval.storeMemory(aScope, "p1", listOf(privateA.id), "城门 守卫 秘种记忆",
                embedding = floatArrayOf(1f, 0f), embeddingModelKey = "vec")
            retrieval.storeState(aScope, "城门", "状态", "秘种覆盖", listOf(privateA.id), commitMessageId = privateA.id)
            retrieval.storeMemory(gmScope, "backstage", listOf(privateGm.id), "城门 守卫 秘种幕后记忆")
            val aConversation = access.openScope(id, StoryReader.Player, a, listOf(aId, "PLAYER"))
            val gmConversation = access.openScope(id, StoryReader.Player, StoryReader.Gm, listOf("GM", chenId))
            assertThat(runCatching { graph.extractionInput(publicScope, listOf(start, privateA.id)) }.isFailure).isTrue()
            assertThat(graph.extractAndRecord(aConversation, listOf(start, privateA.id)) { input ->
                assertThat(input.lines()).hasSize(2)
                assertThat(input).contains("角色 A")
                assertThat(input).contains(aId)
                ExtractionResult(emptyList(), listOf(ExtractedEdge("城门", "秘种地下室", "藏有")))
            }).isTrue()
            graph.record(gmConversation, listOf(start, privateGm.id), listOf(StoryGraphFact("广场", "藏有", "秘种幕后人物")))
            val dice = StoryDiceRollEntity(
                "dice-$id", id, head.id, "dice", "GM", gmId, "{}", """{"value":"秘种骰值"}""", """["GM"]""", 1,
            )
            codec.insertDiceRoll(dice)
            assertThat(access.projectDice(gmScope, dice)).isEqualTo(StoryDiceUi.Hidden)
            val gmReader = access.openScope(id, StoryReader.Gm, StoryReader.Gm, listOf("GM"))
            assertThat((access.projectDice(gmReader, dice) as StoryDiceUi.Visible).roll.resultJson).contains("秘种骰值")
            retrieval.storeSummary(gmScope, gmScope.stageMessages().map { it.id }, "秘种摘要：秘种幕后")
            assertThat(graph.query(gmScope, options.query!!).nodes.map { it.name }).contains("秘种幕后人物")
            assertThat(builder.build(gmScope, options).toString()).contains("秘种摘要")
            return AdversarialRoom(id, a, b)
        }

        val clean = populate(false)
        val dirty = populate(true)
        suspend fun allPublic(room: AdversarialRoom, speaker: StoryReader): StoryTurnContext =
            builder.build(access.openScope(room.id, StoryReader.Player, speaker), options)

        for ((cleanSpeaker, dirtySpeaker) in listOf(
            clean.b to dirty.b, StoryReader.Player to StoryReader.Player, StoryReader.Gm to StoryReader.Gm,
        )) {
            val before = allPublic(clean, cleanSpeaker)
            val after = allPublic(dirty, dirtySpeaker)
            assertThat(after).isEqualTo(before)
            assertThat(after.toString()).doesNotContain("秘种")
            assertThat(after.memory).hasSize(2)
            assertThat(after.stateMemory.single().value).isEqualTo("公开开启")
            assertThat(after.graph.paths.map { it.size }).contains(2)
            assertThat(after.stateBoardText).contains("公开状态")
            assertThat(after.lore.hits.map { it.reason }).containsExactly(LoreHitReason.CONSTANT, LoreHitReason.SEMANTIC)
        }

        val playerScope = access.openScope(dirty.id, StoryReader.Player, StoryReader.Player)
        val ui = access.projectMessages(playerScope)
        assertThat(ui.filterIsInstance<StoryMessageUi.HiddenPrivateEvent>().single().participantDisplayNames)
            .containsExactly("主持人", "老陈")
        assertThat(ui.toString()).doesNotContain("秘种幕后")
        assertThat(ui.toString()).contains("秘种暗语")
        val aSolo = builder.build(access.openScope(dirty.id, StoryReader.Player, dirty.a, listOf(dirty.a.participantId)), options)
        for (secret in listOf("独白", "暗语", "记忆", "覆盖", "状态卡", "字段", "世界", "地下室")) {
            assertThat(aSolo.toString()).contains("秘种$secret")
        }
        assertThat(aSolo.toString()).doesNotContain("秘种未解析")
        assertThat(aSolo.toString()).doesNotContain("秘种幕后")
        val aWithPlayer = builder.build(access.openScope(
            dirty.id, StoryReader.Player, dirty.a, listOf("PLAYER", dirty.a.participantId),
        ), options)
        assertThat(aWithPlayer.messages.toString()).contains("秘种暗语")
        assertThat(aWithPlayer.toString()).doesNotContain("秘种独白")
        assertThat(aWithPlayer.toString()).doesNotContain("秘种世界")
        val gm = builder.build(access.openScope(dirty.id, StoryReader.Player, StoryReader.Gm, listOf("GM")), options)
        for (secret in listOf("幕后", "幕后记忆", "摘要", "状态", "幕后人物")) {
            assertThat(gm.toString()).contains("秘种$secret")
        }
        assertThat(gm.toString()).doesNotContain("秘种世界")
        assertThat(gm.toString()).doesNotContain("秘种未解析")

        val mixed = codec.getArtifacts(dirty.id, "GRAPH").filter { codec.getArtifactSources(dirty.id, it.id).size == 2 }
        assertThat(mixed.map { it.visibleToJson }).containsExactly(
            StoryVisibilityCodec.encode(listOf("PLAYER", dirty.a.participantId),
                rooms.getParticipants(dirty.id).map { it.id }.toSet()),
            StoryVisibilityCodec.encode(listOf("GM", rooms.getParticipants(dirty.id).single { it.displayName == "老陈" }.id),
                rooms.getParticipants(dirty.id).map { it.id }.toSet()),
        )
    }

    @Test fun `私密阶段手工图谱不会把未分类事实提升为公开证据`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("老陈", true)))
        val access = StoryAccessPolicy(db)
        val graph = StoryGraphService(db)
        val anchor = listOf(requireNotNull(room.activeHeadMessageId))
        val public = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm)
        val private = access.openScope(room.sessionId, StoryReader.Player, StoryReader.Gm, listOf("GM"))
        graph.record(public, anchor, listOf(StoryGraphFact("城市", "通往", "广场")))
        graph.record(private, anchor, listOf(StoryGraphFact("城市", "藏有", "秘种地下室")))
        assertThat(graph.query(public, "城市").nodes.map { it.name }).containsExactly("城市", "广场")
        assertThat(graph.query(private, "城市").nodes.map { it.name }).contains("秘种地下室")
    }

    private data class AdversarialRoom(val id: String, val a: StoryReader.Character, val b: StoryReader.Character)
}
