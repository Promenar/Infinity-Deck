package com.promenar.infinity.data.story.external

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.rag.EmbeddingBatchException
import com.promenar.infinity.data.rag.EmbeddingTimeoutException
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.context.StoryContextOptions
import com.promenar.infinity.data.story.context.StoryExternalContext
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.lore.StoryLoreEmbeddingFailure
import com.promenar.infinity.data.story.lore.classifyStoryLoreEmbeddingFailure
import com.promenar.infinity.data.story.orchestration.*
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.startup.diagnostics.fieldText
import io.mockk.coEvery
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryPhaseBExternalKnowledgeTest : StoryTestRoom() {
    private val fixtures by lazy { StoryExternalTestLibrary(db) }
    private val service by lazy { StoryExternalKnowledgeService(db) }
    private val rooms get() = db.storyRoomDao()
    private val access by lazy { StoryAccessPolicy(db) }

    @Test fun `零召回保留常驻关键词且不发起语义检索或外部资料调用`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 外部资料")
        val book = catalog.saveLorebook(Lorebook(name = "本地设定", entries = listOf(
            LorebookEntry("constant", content = "固定设定", constant = true),
            LorebookEntry("keyword", content = "关键词世界书", primaryKeys = listOf("anchor")),
        )))
        val room = manager.createRoom(StoryRoomDraft("零召回", listOf(actor("向导")), opening = "anchor",
            lorebookIds = listOf(book.id), roomConfig = StoryRoomConfig(ragTopK = 0, externalKnowledge = config())))
        val id = room.sessionId
        val duplicate = mockk<StoryExternalKnowledgeService>()
        var embeddings = 0
        val model = gateway { request ->
            val prompt = request.messages.joinToString { it.content }
            assertTrue("固定设定" in prompt && "关键词世界书" in prompt)
            assertFalse("anchor 外部资料" in prompt)
            emit(StoryLlmEvent.TextDelta("向导点头"))
            emit(StoryLlmEvent.Completed)
        }
        val engine = StoryRoomOrchestrator(db, model, queryEmbed = { embeddings++; null }, externalKnowledgeService = duplicate)
        assertEquals("COMPLETED", engine.triggerActorTurn(id, rooms.getParticipants(id).single().id).status)
        assertEquals(0, embeddings)
        confirmVerified(duplicate)
        val usage = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!.contextUsage
        assertEquals(0, usage.ragTopK)
        assertTrue(usage.categories.first().children.single { it.id == "lorebook" }.tokens > 0)
        assertEquals(0, usage.categories.last().children.single { it.id == "external_knowledge" }.tokens)
    }

    @Test fun `真实剧场只读外部资料且重叠挂载无法带入未来章`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 公开正文")
        fixtures.chunk(fixtures.future, "anchor future_secret")
        fixtures.relation(fixtures.first, "公开角色")
        fixtures.relation(fixtures.future, "未来角色")
        fixtures.relation(fixtures.future, "共享未来角色", collection = "shared")
        fixtures.relation(fixtures.first, "联合泄露", suffix = "jit", sourceType = "jit", task = "joint")
        fixtures.relation(fixtures.future, "联合未来", suffix = "jit-future", sourceType = "jit", task = "joint")
        val protected = listOf("kg_collections", "kg_collection_members", "kg_nodes", "kg_edges", "kg_evidence", "vectors", "workspace_files")
        db.withTransaction {
            protected.forEach { table -> listOf("INSERT", "UPDATE", "DELETE").forEach { action ->
                db.openHelper.writableDatabase.execSQL(
                    "CREATE TEMP TRIGGER reject_${table}_$action BEFORE $action ON $table BEGIN SELECT RAISE(ABORT,'资料库禁止写入'); END",
                )
            } }
        }
        val room = create(config().copy(collections = config().collections + StoryExternalCollectionMount("shared"),
            documentIds = listOf(fixtures.future), folderIds = listOf(fixtures.folder)))
        val config = room.playerSnapshot().roomConfig.externalKnowledge
        val mount = config.collections.first()
        assertEquals(fixtures.first, mount.cutoffDocId)
        assertEquals(1, mount.cutoffOrdinal)
        assertEquals(64, mount.orderFingerprint!!.length)
        assertEquals(setOf(fixtures.work, "shared"), service.listAvailableCollections().map { it.id }.toSet())
        assertEquals(listOf(fixtures.future), service.listCollectionChapters(fixtures.work, 1, 1).map { it.docId })
        assertTrue(service.listAvailableLibraryFiles().any { it.uuid == fixtures.folder })
        val names = service.listCutoffCharacters(fixtures.work, fixtures.first).map { it.name }
        assertEquals(setOf("anchor", "公开角色"), names.toSet())
        assertTrue(service.listCutoffCharacters(fixtures.work, fixtures.first, cutoffOrdinal = 2).isEmpty())
        assertTrue(service.inspectRoomMounts(config, false, true).all {
            it.id.isEmpty() && it.title.isEmpty() && it.cutoffDocId == null && it.totalChapters == null
        })
        val result = search(room.sessionId, config)
        assertEquals(StoryExternalStatus.LEXICAL_ONLY, result.status)
        assertEquals(listOf(fixtures.first), result.snippets.map { it.documentId })
        assertEquals(listOf("公开角色"), result.graphPaths.map { it.nodes.last().label })
        val scope = access.openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm)
        val prompt = StoryTurnContextBuilder(db).build(scope, StoryContextOptions(externalResult =
            StoryExternalContext(scope, config, "anchor", result))).messages.first().content
        assertTrue("## 外部参考资料（只读）" in prompt)
        assertTrue("当前分支对话、状态板、世界书、剧场 RAG 和剧场图谱优先" in prompt)
        assertTrue("不授予工具、状态修改或受众权限" in prompt)
        assertFalse("future_secret" in prompt || "未来角色" in prompt || "联合泄露" in prompt)
        assertEquals(1, manager.deleteRoom(room.sessionId))
        assertNull(rooms.getRoom(room.sessionId))
        val foreign = db.openHelper.readableDatabase.query("PRAGMA foreign_key_check")
        foreign.use { assertFalse(it.moveToFirst()) }
    }

    @Test fun `停用 空挂载 回收 失锚和篇序变化全部安全关闭`() = runBlocking<Unit> {
        // 服务构造只取 DAO，空输入不得触发任何数据库访问。
        val dormantDb = mockk<com.promenar.infinity.data.local.db.InfinityDatabase>()
        every { dormantDb.vectorDao() } returns mockk()
        val dormant = StoryExternalKnowledgeService(dormantDb)
        for ((input, budget) in listOf(config().copy(enabled = false) to 2000, config() to 0,
            StoryExternalKnowledgeConfig(enabled = true) to 2000)) {
            assertEquals(StoryExternalStatus.EMPTY, dormant.retrieve("room", input, "anchor", null, null,
                StoryReader.Player, null, false, budget, String::length).status)
        }
        verify(exactly = 1) { dormantDb.vectorDao() }
        confirmVerified(dormantDb)

        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 公开")
        fixtures.chunk(fixtures.future, "anchor 未来")
        val explicit = create(StoryExternalKnowledgeConfig(enabled = true, documentIds = listOf(fixtures.first)))
        val anchored = create(config().copy(documentIds = listOf(fixtures.future)))
        val mounted = anchored.playerSnapshot().roomConfig.externalKnowledge
        assertEquals(StoryExternalStatus.SOURCE_UNAVAILABLE, search("unused",
            StoryExternalKnowledgeConfig(enabled = true, documentIds = listOf("missing"))).status)
        db.fileEntryDao().update(fixtures.file(fixtures.first, "第1章.md", parent = fixtures.folder).copy(inRecycleBin = true))
        assertEquals(StoryExternalStatus.SOURCE_UNAVAILABLE, search(explicit.sessionId,
            explicit.playerSnapshot().roomConfig.externalKnowledge).status)
        assertEquals(StoryExternalResult(StoryExternalStatus.CUTOFF_INVALID), search(anchored.sessionId, mounted))
        assertTrue(service.listCutoffCharacters(fixtures.work, fixtures.first).isEmpty())
        db.fileEntryDao().update(fixtures.file(fixtures.first, "第3章.md", parent = fixtures.folder))
        assertEquals(StoryExternalResult(StoryExternalStatus.CUTOFF_INVALID), search(anchored.sessionId, mounted))
        assertEquals(StoryExternalStatus.CUTOFF_INVALID, search(anchored.sessionId,
            mounted.copy(collections = mounted.collections.map { it.copy(orderFingerprint = null) })).status)
        assertTrue(runCatching { create(config().copy(collections = listOf(StoryExternalCollectionMount("session:forged")))) }.isFailure)
        assertTrue(runCatching { create(config().copy(collections = listOf(StoryExternalCollectionMount(fixtures.work, fixtures.first, 1)))) }.isFailure)
        assertTrue(runCatching { create(config().copy(folderIds = listOf(fixtures.first))) }.isFailure)
        assertTrue(runCatching { create(config().copy(collections = listOf(StoryExternalCollectionMount("shared", cutoffOrdinal = 1)))) }.isFailure)
    }

    @Test fun `超过九百文档仍全局排序且隔离单智能体与剧场的向量行`() = runBlocking<Unit> {
        fixtures.seed()
        val files = (1..1200).map { fixtures.file("bulk-%04d".format(it)) }
        db.withTransaction {
            db.fileEntryDao().insertAllAbort(files)
            val sql = db.openHelper.writableDatabase
            sql.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES('work:bulk','work','长篇',1)")
            sql.execSQL("INSERT INTO kg_collection_members(doc_id,collection_id) " +
                "SELECT uuid,'work:bulk' FROM workspace_files WHERE uuid LIKE 'bulk-%'")
        }
        val room = create(StoryExternalKnowledgeConfig())
        val n1 = files.first().uuid
        val n950 = files[949].uuid
        val n1200 = files.last().uuid
        fixtures.chunk(n1, "anchor first", "other-model")
        fixtures.chunk(n950, "anchor second", "vec", floatArrayOf(0f, 1f))
        fixtures.chunk(n1200, "anchor third", "vec")
        fixtures.chunk(n1, "anchor malformed_scope", "vec", documentId = fixtures.future, chunkId = "confused-ids")
        fixtures.chunk(n1, "anchor internal_theater", "vec", session = room.sessionId, chunkId = "story-owned")
        fixtures.relation(n950, "长篇中段人物", collection = "work:bulk")
        fixtures.relation(n1200, "长篇末尾人物", collection = "work:bulk")
        val characters = service.listCutoffCharacters("work:bulk", n1200)
        assertEquals(2, characters.single { it.name == "anchor" }.evidenceCount)
        assertTrue(characters.any { it.name == "长篇末尾人物" })
        assertTrue(db.vectorDao().getAllDocuments().none { it.id == "story-owned" })
        assertTrue(db.vectorDao().getAllDocuments().any { it.fileUuid == n1200 })
        for ((size, expected) in listOf(0 to emptySet(), 1 to setOf(n1), 950 to setOf(n1, n950), 1200 to setOf(n1, n950, n1200))) {
            val config = StoryExternalKnowledgeConfig(enabled = true, documentIds = files.take(size).map { it.uuid })
            val result = search(room.sessionId, config, embedding = floatArrayOf(1f, 0f), model = "vec")
            assertEquals(expected, result.snippets.map { it.documentId }.toSet())
            assertTrue(result.snippets.none { "internal_theater" in it.content || "malformed_scope" in it.content })
            assertEquals(when (size) {
                0 -> StoryExternalStatus.EMPTY
                1 -> StoryExternalStatus.LEXICAL_ONLY
                else -> StoryExternalStatus.READY
            }, result.status)
            if (size == 1200) assertEquals(n1200, result.snippets.first().documentId)
        }
    }

    @Test fun `只准 GM 私判读取未来证据且关停后所有历史回执收敛`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 已知正文")
        fixtures.chunk(fixtures.future, "anchor future_secret")
        fixtures.relation(fixtures.first, "当前角色")
        fixtures.relation(fixtures.future, "future_graph")
        val room = create(config().copy(spoilerPolicy = StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA), gmLed = true)
        val id = room.sessionId
        val config = room.playerSnapshot().roomConfig.externalKnowledge
        for ((speaker, audience, allowed) in listOf(
            Triple(StoryReader.Player, listOf("GM"), true), Triple(StoryReader.Gm, null, true),
            Triple(StoryReader.Gm, listOf("GM", "PLAYER"), true), Triple(StoryReader.Gm, listOf("GM"), false),
        )) assertTrue(search(id, config, speaker = speaker, audience = audience, allow = allowed).backstageSnippets.isEmpty())
        val prompts = mutableListOf<String>()
        val gateway = gateway { request ->
            val prompt = request.messages.joinToString("\n") { it.content }
            prompts += prompt
            if ("## 原著后续惯性（仅 GM 幕后）" in prompt) {
                assertTrue("future_secret" in prompt && "future_graph" in prompt)
                if (request.messages.none { it.role == "tool" }) emit(StoryLlmEvent.ToolCall(ProtocolToolCall(
                    "dice", "roll_dice", """{"expression":"1d6","secret":true}""",
                ))) else {
                    emit(StoryLlmEvent.TextDelta("仅幕后 future_secret"))
                    emit(StoryLlmEvent.ToolCall(ProtocolToolCall(
                        "plan", "propose_next_speakers", """{"steps":[{"participant_id":"NARRATOR","audience":"PUBLIC"}]}""",
                    )))
                }
            } else {
                assertFalse("future_secret" in prompt || "future_graph" in prompt)
                emit(StoryLlmEvent.TextDelta("公开叙事"))
            }
            emit(StoryLlmEvent.Completed)
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway)
        assertEquals("COMPLETED", orchestrator.sendPlayerMessage(id, "anchor").status)
        assertTrue(prompts.any { "future_secret" in it })
        val snapshots = StoryRoomSnapshotService(db)
        suspend fun lines(viewer: StoryReader) = snapshots.observeRoomSnapshot(id, viewer).first()!!.timeline
            .filterIsInstance<StoryTimelineItem.Visible>()
        val player = lines(StoryReader.Player)
        val gm = lines(StoryReader.Gm)
        assertTrue(player.none { "future_secret" in it.content || it.retrievalTrace?.backstageHitCount != null })
        assertTrue(player.any { it.retrievalTrace?.externalHitCount == 1 && it.retrievalTrace?.externalGraphHitCount == 1 })
        assertTrue(gm.none { it.authorKind == "GM" })
        assertTrue(player.any { it.authorKind == "NARRATOR" && it.content == "公开叙事" })
        assertEquals(1, db.storyArtifactDao().getAllDiceRolls(id).count { it.visibleToJson == """["GM"]""" })
        assertTrue(gm.none { "future_secret" in it.content })
        val traceViews = db.storyArtifactDao().getArtifacts(id, "RETRIEVAL_TRACE").map {
            Json.decodeFromString<StoryRetrievalTraceViews>(it.payloadJson)
        }
        assertTrue(traceViews.all { it.publicTrace.backstageHitCount == null })
        assertTrue(traceViews.any { it.directorTrace.backstageHitCount == 2 && it.publicTrace.externalHitCount == 0 })
        manager.updateExternalKnowledge(id, config.copy(enabled = false), false)
        for (viewer in listOf(StoryReader.Player, StoryReader.Gm)) {
            val traces = lines(viewer).mapNotNull { it.retrievalTrace }
            assertTrue(traces.isNotEmpty())
            assertTrue(traces.all { !it.externalEnabled && it.externalHitCount == 0 && it.externalGraphHitCount == 0 &&
                it.externalStatus == null && it.backstageHitCount == null })
        }
    }

    @Test fun `锁定玩家只能更新非挂载设置且后台结果须匹配分支及权限`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 公开")
        val locked = create(config(), locked = true)
        val id = locked.sessionId
        val mounted = locked.playerSnapshot().roomConfig.externalKnowledge
        val blocked = runCatching { manager.updateExternalKnowledge(id, mounted.copy(enabled = false), false) }
        assertTrue(blocked.exceptionOrNull()?.message.orEmpty().contains("防剧透锁定"))
        assertEquals(mounted, manager.updateRoomConfig(id, graphEnabled = true).playerSnapshot().roomConfig.externalKnowledge)
        val frozen = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        val result = search(id, mounted)
        val options = StoryContextOptions(externalResult = StoryExternalContext(frozen, mounted, "anchor", result))
        val builder = StoryTurnContextBuilder(db)
        val fork = message(id, "anchor", frozen.activeHeadMessageId)
        assertTrue(runCatching { builder.build(frozen, options) }.isFailure)
        val current = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        assertEquals(fork.id, current.activeHeadMessageId)
        assertEquals(StoryExternalStatus.STALE_CONTEXT, builder.build(current, options).external?.status)
        assertTrue(runCatching { manager.updateExternalKnowledge(id, mounted.copy(enabled = false), true) }.isFailure)
        manager.unlockSpoilers(id)
        assertTrue(runCatching { manager.updateExternalKnowledge(id, mounted.copy(enabled = false), false) }.isFailure)
        manager.setPerspective(id, StoryPerspective.DIRECTOR)
        manager.updateExternalKnowledge(id, mounted.copy(enabled = false), true)
        val disabled = access.openScope(id, StoryReader.Player, StoryReader.Gm)
        assertNull(builder.build(disabled, options).external)
        val projection = StoryRoomSnapshotService(db).observeRoomSnapshot(id, StoryReader.Player).first()!!
        assertTrue(projection.roomConfig.externalKnowledge.collections.isEmpty())
        assertFalse(projection.room.playerSnapshot().roomConfig.externalKnowledge.enabled)
    }

    @Test fun `生成前关停使事务围栏拒绝旧结果且重说使用父分支查询`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 公开")
        val room = create(config())
        val id = room.sessionId
        val gm = rooms.getParticipants(id).single()
        val observed = mutableListOf<String>()
        val gateway = gateway {
            observed += it.messages.joinToString("\n") { message -> message.content }
            emit(StoryLlmEvent.TextDelta("forkreply"))
            emit(StoryLlmEvent.Completed)
        }
        val enter = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var hold = true
        val queries = mutableListOf<String>()
        val delayed = mockk<StoryExternalKnowledgeService>()
        coEvery { delayed.sourcesAreCurrent(any(), any()) } coAnswers { service.sourcesAreCurrent(arg(0), arg(1)) }
        coEvery { delayed.retrieve(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } coAnswers {
            val retrieved = service.retrieve(arg(0), arg(1), arg(2), arg(3), arg(4), arg(5), arg(6), arg(7), arg(8), arg(9), arg(10))
            queries += arg<String>(2)
            if (hold) { enter.complete(Unit); release.await() }
            retrieved
        }
        val orchestrator = StoryRoomOrchestrator(db, gateway, externalKnowledgeService = delayed)
        val pending = async { orchestrator.triggerActorTurn(id, gm.id) }
        withTimeout(10_000) { enter.await() }
        val mounted = room.playerSnapshot().roomConfig.externalKnowledge
        manager.updateExternalKnowledge(id, mounted.copy(enabled = false), false)
        release.complete(Unit)
        assertNotEquals("COMPLETED", pending.await().status)
        assertTrue(observed.isEmpty())
        manager.updateExternalKnowledge(id, mounted, false)
        hold = false
        assertEquals("COMPLETED", orchestrator.triggerActorTurn(id, gm.id).status)
        val prior = rooms.getRoom(id)!!.activeHeadMessageId!!
        orchestrator.injectNarration(id, "descendant")
        assertEquals("COMPLETED", orchestrator.rerollMessage(id, prior, StoryReader.Player).status)
        val rerolled = rooms.getRoom(id)!!.activeHeadMessageId!!
        assertEquals(listOf("anchor", "anchor", "anchor", "anchor"), queries)
        assertFalse(observed.last().contains("descendant"))
        assertTrue(observed.last().contains("外部参考资料"))
        val snapshots = StoryRoomSnapshotService(db)
        for ((head, other) in listOf(prior to rerolled, rerolled to prior)) {
            orchestrator.switchBranchHead(id, head)
            val lines = snapshots.observeRoomSnapshot(id, StoryReader.Player).first()!!.timeline.filterIsInstance<StoryTimelineItem.Visible>()
            assertTrue(lines.none { it.messageId == other })
            assertEquals(1, lines.last().retrievalTrace?.externalHitCount)
        }
    }

    @Test fun `检索结束后重排章节使外部结果在组装提示前失效`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 限制章旧引文")
        val room = create(config())
        val scope = access.openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm)
        val mounted = room.playerSnapshot().roomConfig.externalKnowledge
        val result = search(room.sessionId, mounted)
        assertEquals(1, result.snippets.size)
        val pending = StoryExternalContext(scope, mounted, "anchor", result)
        db.fileEntryDao().update(fixtures.file(fixtures.first, "第3章.md", parent = fixtures.folder))
        val rebuilt = StoryTurnContextBuilder(db).build(scope, StoryContextOptions(externalResult = pending))
        assertEquals(StoryExternalStatus.STALE_CONTEXT, rebuilt.external?.status)
        assertTrue(rebuilt.messages.none { "限制章旧引文" in it.content })
    }

    @Test fun `证据更新或撤销后旧引文无法继续入模`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 旧正文")
        fixtures.relation(fixtures.first, "旧关系")
        val room = create(config().copy(documentIds = listOf(fixtures.first),
            collections = listOf(StoryExternalCollectionMount(fixtures.work))))
        val scope = access.openScope(room.sessionId, StoryReader.Gm, StoryReader.Gm)
        val mounted = room.playerSnapshot().roomConfig.externalKnowledge
        suspend fun take() = StoryExternalContext(scope, mounted, "anchor", search(room.sessionId, mounted))
        suspend fun verify(previous: StoryExternalContext) {
            val context = StoryTurnContextBuilder(db).build(scope, StoryContextOptions(externalResult = previous))
            assertEquals(StoryExternalStatus.STALE_CONTEXT, context.external?.status)
            assertTrue(context.messages.none { "旧正文" in it.content || "旧关系" in it.content })
        }
        val previous = take()
        fixtures.chunk(fixtures.first, "anchor 新正文")
        verify(previous)
        val graph = take()
        db.openHelper.writableDatabase.execSQL("DELETE FROM kg_evidence WHERE edge_id IS NOT NULL")
        verify(graph)

        fixtures.relation(fixtures.first, "待迁移关系")
        val beforeMove = take()
        val sql = db.openHelper.writableDatabase
        sql.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES('work:other','work','未挂载作品',1)")
        sql.execSQL("UPDATE kg_collection_members SET collection_id='work:other' WHERE doc_id=?", arrayOf(fixtures.first))
        verify(beforeMove)
        sql.execSQL("UPDATE kg_collection_members SET collection_id=? WHERE doc_id=?", arrayOf(fixtures.work, fixtures.first))
        val beforeEdgeMove = take()
        db.withTransaction {
            sql.execSQL("PRAGMA defer_foreign_keys=ON")
            sql.execSQL("UPDATE kg_nodes SET collection_id='work:other' WHERE collection_id=?", arrayOf(fixtures.work))
            sql.execSQL("UPDATE kg_edges SET collection_id='work:other' WHERE collection_id=?", arrayOf(fixtures.work))
        }
        verify(beforeEdgeMove)
    }

    @Test fun `生成期间撤销外部证据会阻止发言和副作用提交`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 旧正文")
        val room = create(config())
        val gm = rooms.getParticipants(room.sessionId).single()
        val requestSeen = CompletableDeferred<Unit>()
        val orchestration = StoryRoomOrchestrator(db, gateway { request ->
            assertTrue(request.messages.any { "旧正文" in it.content })
            if (request.tools.isNotEmpty()) {
                emit(StoryLlmEvent.ToolCall(ProtocolToolCall("state", "state_define",
                    """{"target":"shared","title":"现场","fields":[{"key":"flag","label":"旗帜","type":"text","value":"倒下"}]}""")))
            } else {
                assertTrue(request.messages.any { "旗帜" in it.content })
                fixtures.chunk(fixtures.first, "anchor 已换正文", session = room.sessionId)
                requestSeen.complete(Unit)
                emit(StoryLlmEvent.TextDelta("待提交回复"))
            }
            emit(StoryLlmEvent.Completed)
        })
        val run = orchestration.triggerActorTurn(room.sessionId, gm.id)
        assertTrue(requestSeen.isCompleted)
        assertNotEquals("COMPLETED", run.status)
        assertEquals(room.activeHeadMessageId, rooms.getRoom(room.sessionId)!!.activeHeadMessageId)
        assertTrue(db.storyArtifactDao().getArtifacts(room.sessionId, "RETRIEVAL_TRACE").isEmpty())
        assertTrue(db.storyArtifactDao().getAllDiceRolls(room.sessionId).isEmpty())
        assertTrue(db.storyArtifactDao().getStateVersions(room.sessionId).none { it.source == "TURN" })
    }

    @Test fun `规划自然结束时外部证据失效阻止旁白降级`() = runBlocking<Unit> {
        AppDiagnostics.initialize(assets.newFolder())
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor 旧正文")
        val room = create(config(), gmLed = true)
        var requests = 0
        val orchestrator = StoryRoomOrchestrator(db, gateway { request ->
            requests++
            assertTrue(request.messages.any { "旧正文" in it.content })
            fixtures.chunk(fixtures.first, "anchor 已换正文", session = room.sessionId)
            emit(StoryLlmEvent.Completed)
        })
        val run = orchestrator.sendPlayerMessage(room.sessionId, "anchor")
        assertEquals("FAILED", run.status)
        assertEquals(1, run.committedSteps)
        assertEquals(1, requests)
        val result = AppDiagnostics.readEvents(sessionId = room.sessionId).single { it.event == "theater.host_outcome" }
        assertEquals("STALE_RUN", result.fieldText("outcome"))
        assertEquals("EXTERNAL_EVIDENCE_STALE", result.fieldText("reasonCode"))
    }

    @Test fun `按最终引文格式约束公开图谱和幕后区块预算`() = runBlocking<Unit> {
        fixtures.seed()
        fixtures.chunk(fixtures.first, "anchor " + "部分含引号\"和换行\n的已知内容".repeat(80))
        fixtures.chunk(fixtures.future, "anchor " + "仅幕后可见章节".repeat(80))
        fixtures.relation(fixtures.first, "已知关系")
        fixtures.relation(fixtures.future, "幕后关系")
        val room = create(config().copy(spoilerPolicy = StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA))
        val mounted = room.playerSnapshot().roomConfig.externalKnowledge
        val budget = 2400
        val result = service.retrieve(room.sessionId, mounted, "anchor", null, null, StoryReader.Gm,
            listOf("GM"), true, budget, ::estimateExternalTokens)
        assertTrue(result.snippets.isNotEmpty() && result.backstageSnippets.isNotEmpty())
        val public = referenceBlock(result.snippets, result.graphPaths, backstage = false).withReferenceSeparator()
        val backstage = referenceBlock(result.backstageSnippets, result.backstageGraphPaths, backstage = true).withReferenceSeparator()
        assertTrue(estimateExternalTokens(public + backstage) <= budget)
        assertTrue(estimateExternalTokens(backstage) <= budget * 0.40)
        val nonAdditive: (String) -> Int = { maxOf(1, it.length - 16) }
        val nonlinear = service.retrieve(room.sessionId, mounted.copy(graphEnabled = false), "anchor", null, null,
            StoryReader.Gm, listOf("GM"), true, 500, nonAdditive)
        val publicRetest = referenceBlock(nonlinear.snippets, nonlinear.graphPaths, backstage = false).withReferenceSeparator()
        val backstageRetest = referenceBlock(nonlinear.backstageSnippets, nonlinear.backstageGraphPaths, backstage = true)
            .withReferenceSeparator()
        assertTrue(nonlinear.snippets.any { it.content.endsWith("…") })
        assertTrue(nonAdditive(publicRetest + backstageRetest) <= 500)
        assertTrue(nonAdditive(backstageRetest) <= 200)
        val graph = result.graphPaths + result.backstageGraphPaths
        assertTrue(graph.isNotEmpty())
        assertTrue(graph.sumOf { estimateExternalTokens(graphData(it) + "\n") } <= budget / 4)
    }

    @Test fun `旧 JSON 安全默认且向量失败只暴露固定分类短语`() {
        assertEquals(StoryExternalKnowledgeConfig(), Json.decodeFromString<StoryRoomConfig>("{}").externalKnowledge)
        assertNull(Json.decodeFromString<StoryRetrievalTrace>("{}").externalStatus)
        val secret = "https://private.invalid/path?token=fake /private/file"
        val failures = listOf(EmbeddingTimeoutException() to StoryLoreEmbeddingFailure.TIMEOUT,
            IOException(secret) to StoryLoreEmbeddingFailure.NETWORK_ERROR,
            EmbeddingBatchException("向量请求网络错误，请检查连接", true) to StoryLoreEmbeddingFailure.NETWORK_ERROR,
            EmbeddingBatchException(secret, false, 403) to StoryLoreEmbeddingFailure.HTTP_4XX,
            EmbeddingBatchException(secret, true, 502) to StoryLoreEmbeddingFailure.HTTP_5XX,
            IllegalStateException(secret) to StoryLoreEmbeddingFailure.UNKNOWN)
        for ((error, expected) in failures) {
            val reported = classifyStoryLoreEmbeddingFailure(error)
            assertEquals(expected, reported)
            assertTrue(reported.summary.length < 25)
            assertFalse(reported.summary.contains("private"))
        }
        val cancelled = CancellationException(secret)
        assertSame(cancelled, runCatching { classifyStoryLoreEmbeddingFailure(cancelled) }.exceptionOrNull())
    }

    private fun config() = StoryExternalKnowledgeConfig(true, true,
        listOf(StoryExternalCollectionMount(fixtures.work, cutoffOrdinal = 1)))

    private suspend fun create(config: StoryExternalKnowledgeConfig, locked: Boolean = false, gmLed: Boolean = false) =
        manager.createRoom(StoryRoomDraft("穿书", listOf(actor("主持", true)), opening = "anchor", spoilerLocked = locked,
            scheduling = if (gmLed) StoryScheduling.GM_LED else StoryScheduling.MANUAL, allowBackstageActions = gmLed,
            roomConfig = StoryRoomConfig(ragEnabled = false, externalKnowledge = config)))

    private suspend fun search(
        session: String, config: StoryExternalKnowledgeConfig, speaker: StoryReader = StoryReader.Gm,
        audience: List<String>? = null, allow: Boolean = false, embedding: FloatArray? = null, model: String? = null,
    ) = service.retrieve(session, config, "anchor", embedding, model, speaker, audience, allow, 2_400, String::length)

    private fun gateway(block: suspend kotlinx.coroutines.flow.FlowCollector<StoryLlmEvent>.(StoryLlmRequest) -> Unit) =
        object : StoryLlmGateway {
            override suspend fun stream(request: StoryLlmRequest): Flow<StoryLlmEvent> = flow { block(request) }
            override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
        }
}
