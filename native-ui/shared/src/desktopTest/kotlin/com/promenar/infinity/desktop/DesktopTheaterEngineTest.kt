package com.promenar.infinity.desktop

import com.promenar.infinity.utils.init
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.remote.protocol.ProtocolToolCall
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryMessageUi
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryInitialStateCardDraft
import com.promenar.infinity.data.story.catalog.StoryInitialStateDraft
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryPerspective
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import com.promenar.infinity.data.story.dice.StoryDiceEngine
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.orchestration.StoryLlmEvent
import com.promenar.infinity.data.story.orchestration.StoryLlmGateway
import com.promenar.infinity.data.story.orchestration.StoryLlmRequest
import com.promenar.infinity.data.story.orchestration.StoryRoomOrchestrator
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryRouterRequest
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.StoryStateBoardHistory
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.story.orchestration.WORLD_SETTLEMENT_KIND
import com.promenar.infinity.data.story.relation.StoryRelationEdge
import com.promenar.infinity.data.story.relation.StoryRelationKey
import com.promenar.infinity.data.story.relation.StoryRelationService
import com.promenar.infinity.data.story.relation.StoryRelationUpdate
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.retrieval.StoryArtifactStore
import com.promenar.infinity.data.story.state.STORY_PLAYER_CARD_ID
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility.ACTOR_PLAYER
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility.ACTOR_SECRET
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility.GM_ONLY
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility.PLAYER_PRIVATE
import com.promenar.infinity.data.story.state.StoryStateFieldVisibility.PUBLIC
import com.promenar.infinity.data.story.state.StoryStateTarget
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.data.story.storage.StoryVisibilityCodec
import com.promenar.infinity.data.sync.engine.SYNC_FAILURE_EVENT
import com.promenar.infinity.startup.diagnostics.AppDiagnostics
import com.promenar.infinity.utils.InfinityLogger
import java.nio.file.Path
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class DesktopTheaterEngineTest {
    @TempDir lateinit var directory: Path

    @Test
    fun `Room 41 重读角色编组 世界书 全部字段权限和手动排序`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            assertThat(db.withReadSql("PRAGMA user_version") { rows ->
                check(rows.step())
                rows.getInt(0)
            }).isEqualTo(42)
            val fingerprintCells = db.withReadSql("SELECT NULL, ?, CAST(? AS REAL), CAST(? AS REAL)", arrayOf("灯塔", 1.0, 0.12345678)) { rows ->
                check(rows.step())
                List(rows.columnCount, rows::getNullableString)
            }
            assertThat(fingerprintCells).containsExactly(null, "灯塔", "1", "0.123457").inOrder()
            val catalog = catalog(db)
            val persona = catalog.savePersona(PlayerPersonaEntity("player", "旅人", description = "寻找灯塔",
                createdAt = 1, updatedAt = 1))
            val character = catalog.saveCharacter(CharacterCardEntity("guide", "向导", createdAt = 1, updatedAt = 1))
            val book = catalog.saveLorebook(Lorebook(listOf(LorebookEntry("port", content = "灯塔守望着港湾")), name = "港湾纪事"))
            val actorFields = mapOf("oath" to ACTOR_PLAYER, "secret_plan" to ACTOR_SECRET, "cloak" to PUBLIC)
            val playerFields = mapOf("journal" to PLAYER_PRIVATE, "fate" to GM_ONLY)
            val room = StoryRoomManager(db, catalog).createRoom(StoryRoomDraft(
                title = "灯塔之约",
                participants = listOf(StoryParticipantDraft.host(), catalog.buildCharacterParticipantSnapshot(character.id)),
                playerPersonaId = persona.id,
                lorebookIds = listOf(book.id),
                perspective = StoryPerspective.DIRECTOR,
                opening = "夜雾降临。",
                initialState = StoryInitialStateDraft(
                    sharedFields = listOf(field("weather", "夜雾"), field("door", "紧闭")),
                    cards = listOf(StoryInitialStateCardDraft(actorName = "向导",
                        fields = actorFields.keys.map { field(it, it) }, fieldVisibility = actorFields)),
                    playerFields = playerFields.keys.map { field(it, it) },
                    playerFieldVisibility = playerFields,
                ),
            ))
            val id = room.sessionId
            val access = StoryAccessPolicy(db)
            val runs = StoryRunStore(db, access, System::currentTimeMillis)
            val reloaded = catalog(db)
            assertThat(reloaded.getCharacter(character.id)).isEqualTo(character)
            assertThat(reloaded.getPersona(persona.id)).isEqualTo(persona)
            assertThat(reloaded.getLorebook(book.id)?.book?.entries?.single()?.content).isEqualTo("灯塔守望着港湾")
            val cast = db.storyRoomDao().getParticipants(id)
            val actor = cast.single { it.kind == "CHARACTER" }
            assertThat(cast.map { it.kind }).containsExactly("GM", "CHARACTER")
            assertThat(actor.characterCardId).isEqualTo(character.id)
            assertThat(db.storyRoomDao().getLorebookBindings(id).single().sourceLorebookId).isEqualTo(book.id)
            assertThat(actorFields.values + playerFields.values).containsExactlyElementsIn(StoryStateFieldVisibility.entries)

            val snapshots = StoryRoomSnapshotService(db)
            val director = StoryReader.Director
            val door = checkNotNull(snapshots.observeRoomSnapshot(id, director).first()).stateBoard.shared.fields.single { it.key == "door" }
            runs.reorderOrMoveManualStateField(id, StoryStateTarget.Shared, door.id, StoryStateTarget.Shared, 0, viewer = director)
            val saved = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, director).first())
            assertThat(saved.stateBoard.shared.fields.map { it.key }).containsExactly("door", "weather").inOrder()
            val persisted = StoryStateBoardHistory.restore(
                access.openScope(id, director, StoryReader.Player), db.storyArtifactDao().getStateVersions(id),
            )
            assertThat(persisted.shared.board.fields.map { it.key }).containsExactly("door", "weather").inOrder()
            val player = checkNotNull(snapshots.observeRoomSnapshot(id, StoryReader.Player).first()).stateBoard
            assertThat(player.cards.single { it.id == STORY_PLAYER_CARD_ID }.partition.fields.map { it.key }).containsExactly("journal")
            assertThat(player.cards.single { it.ownerId == actor.id }.partition.fields.map { it.key }).containsExactly("oath", "cloak")
            assertThat(saved.stateBoard.cards.single { it.ownerId == actor.id }.partition.fields.map { it.key })
                .containsExactly("oath", "secret_plan", "cloak")
            assertThat(saved.stateBoard.cards.single { it.id == STORY_PLAYER_CARD_ID }.partition.fields.map { it.key })
                .containsExactly("journal", "fate")
        }
    }

    @Test
    fun `切换兄弟分支时消息与状态快照一同恢复`() = runBlocking<Unit> {
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val room = createRoom(db)
            val id = room.sessionId
            val root = checkNotNull(room.activeHeadMessageId)
            val access = StoryAccessPolicy(db)
            val runs = StoryRunStore(db, access, System::currentTimeMillis)
            val snapshots = StoryRoomSnapshotService(db)
            val reader = StoryReader.Director

            suspend fun branch(key: String, body: String): String {
                db.storyRoomDao().insertMessage(MessageEntity(key, id, "user", body, status = "completed",
                    parentMessageId = root, createdAt = System.currentTimeMillis(), storyAuthorKind = "PLAYER"))
                runs.switchHead(id, key)
                return runs.addManualStateField(id, StoryStateTarget.Shared, field(key, body), PUBLIC, reader).anchorMessageId
            }
            val mainHead = branch("main", "沿港岸前进")
            val alternateHead = branch("alternate", "登上观景塔")

            suspend fun verify(head: String, key: String, sibling: String) {
                runs.switchToBranch(id, key)
                val snapshot = checkNotNull(snapshots.observeRoomSnapshot(id, reader).first())
                assertThat(snapshot.room.activeHeadMessageId).isEqualTo(head)
                assertThat(snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId }).contains(key)
                assertThat(snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().map { it.messageId }).doesNotContain(sibling)
                assertThat(snapshot.stateBoard.shared.fields.map { it.key }).containsExactly(key)
                val scope = access.openScope(id, reader, StoryReader.Player)
                val versions = db.storyArtifactDao().getStateVersions(id)
                assertThat(versions.map { it.anchorMessageId }).containsAtLeast(mainHead, alternateHead)
                assertThat(StoryStateBoardHistory.restore(scope, versions).shared.board.fields.map { it.key }).containsExactly(key)
            }
            verify(mainHead, "main", "alternate")
            verify(alternateHead, "alternate", "main")
            verify(mainHead, "main", "alternate")
        }
    }

    @Test
    fun `骰子 叙述可见性 关系和世界结算贯穿真实剧场存储`() = runBlocking<Unit> {
        val dice = StoryDiceEngine { bound -> bound - 1 }
        assertThat(dice.roll("1d20", dc = 20).success).isTrue()
        assertThat(dice.roll("2d6+3", skillValue = 14).success).isFalse()
        assertThat(dice.roll("2d6+3").selected.total).isEqualTo(15L)
        assertThrows<IllegalArgumentException> { dice.roll("257d6") }
        assertThrows<IllegalArgumentException> { dice.roll("1d0") }
        assertThrows<IllegalArgumentException> { dice.roll("1d20", dc = 10, skillValue = 10) }

        DesktopDatabaseFactory.openInMemory().use { handle ->
            val db = handle.database
            val room = createRoom(db)
            val id = room.sessionId
            val root = checkNotNull(room.activeHeadMessageId)
            val actor = db.storyRoomDao().getParticipants(id).first { it.kind == "CHARACTER" }
            val access = StoryAccessPolicy(db)
            val runs = StoryRunStore(db, access, System::currentTimeMillis)
            val director = StoryReader.Director
            val player = StoryReader.Player
            val host = StoryReader.Gm
            val character = StoryReader.Character(actor.id)
            val relations = StoryRelationService(db)
            val publicEdge = StoryRelationEdge("PLAYER", actor.id, "同盟", 20)
            val privateEdge = StoryRelationEdge(actor.id, "PLAYER", "暗中保护", 40, visibility = ACTOR_SECRET)
            runs.updateRelations(id, StoryRelationUpdate(upsert = listOf(publicEdge, privateEdge)), director)
            suspend fun edges(viewer: StoryReader) = relations.read(access.openScope(id, viewer, player))
            assertThat(edges(player)).containsExactly(publicEdge)
            assertThat(edges(character)).containsExactly(publicEdge, privateEdge)
            assertThat(edges(host)).containsExactly(publicEdge, privateEdge)
            assertThat(edges(director)).containsExactly(publicEdge, privateEdge)
            val edited = publicEdge.copy(attitude = 35)
            runs.updateRelations(id, StoryRelationUpdate(upsert = listOf(edited),
                remove = listOf(StoryRelationKey(actor.id, "PLAYER"))), director)
            assertThat(edges(director)).containsExactly(edited)

            val bookmark = runs.createChapterBookmark(id, root, "灯塔序章", "从这里开始")
            assertThat(runs.listChapterBookmarks(id, director).single().id).isEqualTo(bookmark.id)
            val artifacts = StoryArtifactStore(db, System::currentTimeMillis)
            val scope = access.openScope(id, player, player)
            artifacts.save(scope, StoryArtifactKind.MEMORY, "STAGE", "landmark", listOf(root), "港湾记忆")
            assertThat(artifacts.read<String>(scope, StoryArtifactKind.MEMORY).single().payload).isEqualTo("港湾记忆")

            val backstage = MessageEntity("host-note", id, "assistant", "主持记录", status = "completed",
                parentMessageId = root, createdAt = room.createdAt + 1, storyAuthorKind = "NARRATOR", visibleToJson = """["GM"]""")
            val source = MessageEntity("private-message", id, "user", "秘密托付蓝纹书函", status = "completed",
                parentMessageId = root, createdAt = room.createdAt + 2, storyAuthorKind = "PLAYER",
                visibleToJson = StoryVisibilityCodec.encode(listOf("PLAYER", actor.id), setOf(actor.id)))
            val rooms = db.storyRoomDao()
            rooms.insertMessage(backstage)
            rooms.insertMessage(source)
            suspend fun visible(reader: StoryReader) =
                access.projectMessages(access.openScope(id, reader, player)).filterIsInstance<StoryMessageUi.Visible>().map { it.messageId }
            runs.switchHead(id, backstage.id)
            assertThat(visible(host)).containsExactly(root, backstage.id).inOrder()
            assertThat(visible(player)).containsExactly(root)
            assertThat(visible(character)).containsExactly(root)
            runs.switchHead(id, source.id)
            assertThat(visible(player)).containsExactly(root, source.id).inOrder()
            assertThat(visible(character)).containsExactly(root, source.id).inOrder()
            assertThat(visible(director)).containsExactly(root, source.id).inOrder()

            val gateway = object : StoryLlmGateway {
                override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = null
                override suspend fun stream(request: StoryLlmRequest) = flow {
                    if (request.tools.isNotEmpty() && request.messages.last().role != "tool") {
                        emit(StoryLlmEvent.ToolCall(ProtocolToolCall("open", "state_define",
                            """{"target":"shared","title":"场景","fields":[{"key":"window","label":"窗扇","type":"text","value":"打开"}]}""")))
                    } else {
                        emit(StoryLlmEvent.TextDelta("海风从敞开的窗扇吹入。"))
                    }
                    emit(StoryLlmEvent.Completed)
                }
            }
            val run = StoryRoomOrchestrator(db, gateway).settlePrivateWorldEffects(id, source.id, player)
            assertThat(run.status).isEqualTo("COMPLETED")
            val settlement = db.storyArtifactDao().getArtifacts(id, WORLD_SETTLEMENT_KIND).single()
            assertThat(db.storyArtifactDao().getArtifactSources(id, settlement.id).map { it.messageId }).containsExactly(source.id)
            assertThat(rooms.getMessage(id, settlement.anchorMessageId)?.storyAuthorKind).isEqualTo("NARRATOR")
            val snapshot = checkNotNull(StoryRoomSnapshotService(db).observeRoomSnapshot(id, player).first())
            assertThat(snapshot.stateBoard.shared.fields.single { it.key == "window" }.value).isEqualTo(JsonPrimitive("打开"))
        }
    }

    @Test
    fun `桌面日志器将剧场和跨设备同步事件脱敏写入 JSONL`() = runBlocking<Unit> {
        val logs = directory.toFile().resolve("logs")
        InfinityLogger.init(logs)
        InfinityLogger.diagnostic("theater.sync_turn", mapOf(
            "sessionId" to "desktop-theater-fixture", "operation" to "REGENERATE_SYNC_TURN",
            "outcome" to "FAILED", "segmentCount" to 2, "playerText" to "合成私聊正文",
            "authorization" to "Bearer fixture-private",
        ))
        InfinityLogger.diagnostic(SYNC_FAILURE_EVENT, mapOf(
            "stage" to "receive_restore", "code" to "BACKUP", "secret" to "合成同步密钥",
        ))
        AppDiagnostics.flush()
        val lines = logs.resolve("diagnostics").listFiles().orEmpty().filter { it.extension == "jsonl" }.flatMap { it.readLines() }
        val events = lines.associate { line ->
            val row = Json.parseToJsonElement(line).jsonObject
            row.getValue("event") to row.getValue("fields").jsonObject
        }
        val theater = events.getValue(JsonPrimitive("theater.sync_turn"))
        assertThat(theater.keys).containsExactly("sessionId", "operation", "outcome", "segmentCount")
        assertThat(theater["segmentCount"]).isEqualTo(JsonPrimitive(2))
        assertThat(events.getValue(JsonPrimitive(SYNC_FAILURE_EVENT)).keys).containsExactly("stage", "code")
        assertThat(theater["sessionId"]).isEqualTo(JsonPrimitive("desktop-theater-fixture"))
        assertThat(lines.joinToString()).doesNotContain("合成私聊正文")
        assertThat(lines.joinToString()).doesNotContain("fixture-private")
        assertThat(lines.joinToString()).doesNotContain("合成同步密钥")
        assertThat(lines.joinToString()).doesNotContain("合成")
    }

    private fun catalog(db: InfinityDatabase) = StoryCatalogRepository(db, directory.toFile().resolve("avatars"))

    private suspend fun createRoom(db: InfinityDatabase) = StoryRoomManager(db, catalog(db)).createRoom(StoryRoomDraft(
        title = "港湾试演",
        participants = listOf(StoryParticipantDraft.host(), StoryParticipantDraft("守灯人")),
        opening = "港湾天色渐暗。",
        perspective = StoryPerspective.DIRECTOR,
    ))

    private fun field(key: String, value: String) = StateField(key, key, "text", JsonPrimitive(value))
}
