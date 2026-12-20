package com.promenar.infinity.data.backup

import android.database.Cursor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.state.*
import com.promenar.infinity.data.story.storage.StoryStateBoardVersionEntity
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import kotlinx.coroutines.flow.first
import com.promenar.infinity.data.story.orchestration.StoryExternalStatus
import com.promenar.infinity.data.story.orchestration.StoryRetrievalTrace
import com.promenar.infinity.data.story.orchestration.StoryRetrievalTraceViews
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryBackupRestoreTest {
    @Test
    fun `旧新版 v2 状态板和房间收窄规则原样备份恢复`() = withFixture {
        seedTheater()
        val rooms = db.storyRoomDao()
        val dao = db.storyArtifactDao()
        val oldJson = """{"version":2,"shared":{"board":{"title":"旧公共状态","fields":[
            {"key":"bag","label":"随身","type":"text","value":"旧随身内容"}]}},"revision":3,"future_hint":true}"""
        val legacy = storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(oldJson)
        assertThat(legacy.commitMeta).isNull()
        assertThat(legacy.fieldNarrowing).isEmpty()
        val legacyCommit = storySnapshotJson.decodeFromString<StoryStateCommitMeta>(
            """{"type":"MANUAL_MIGRATION","fields":[{"cardId":null,"key":"bag"}]}""",
        )
        assertThat(legacyCommit.partitionOrders).isEmpty()
        val narrowing = StoryFieldNarrowingRecord(StoryStateTarget.Shared, "bag", "bag", StoryStateTarget.Card("PLAYER"),
            StoryFieldAcl(StoryVisibility.SECRET, listOf("PLAYER", "GM")))
        val current = StoryStateBoardEnvelope(
            cards = listOf(storyPlayerStateCard(StateBoard("主角状态", legacy.shared.board.fields))
                .copy(fieldAcl = mapOf("bag" to narrowing.acl))),
            revision = 4,
            commitMeta = StoryStateCommitMeta(StoryStateCommitType.MANUAL_MIGRATION,
                listOf(StoryStateFieldChange(null, "bag"), StoryStateFieldChange("PLAYER", "bag")),
                partitionOrders = mapOf("PLAYER" to listOf("bag"))),
            fieldNarrowing = listOf(narrowing),
        )
        val currentJson = storySnapshotJson.encodeToString(current)
        dao.insertStateVersion(StoryStateBoardVersionEntity("legacy-state", "room", "root", "INITIAL", oldJson, 1))
        dao.insertStateVersion(StoryStateBoardVersionEntity("current-state", "room", "gm-line", "MANUAL", currentJson, 2))
        val room = requireNotNull(rooms.getRoom("room"))
        val player = room.playerSnapshot().copy(stateFieldNarrowing = listOf(narrowing))
        rooms.updateRoom(room.copy(playerSnapshotJson = storySnapshotJson.encodeToString(player)))
        val archive = export()
        db.clearAllTables()
        archive.useDecoded {
            source.validateStaged(it)
            source.restore(it)
        }
        assertThat(db.openHelper.readableDatabase.version).isEqualTo(43)
        assertThat(dao.getStateVersion("room", "root")!!.snapshotJson).isEqualTo(oldJson)
        val restored = dao.getStateVersion("room", "gm-line")!!.snapshotJson
        assertThat(restored).isEqualTo(currentJson)
        assertThat(storySnapshotJson.decodeFromString<StoryStateBoardEnvelope>(restored)).isEqualTo(current)
        assertThat(rooms.getRoom("room")!!.playerSnapshot().stateFieldNarrowing).containsExactly(narrowing)
        val board = StoryRoomSnapshotService(db).observeRoomSnapshot("room", StoryReader.Player).first()!!.stateBoard
        assertThat(board.shared.fields).isEmpty()
        assertThat(board.cards.single { it.id == "PLAYER" }.partition.fields.single().value).isEqualTo(JsonPrimitive("旧随身内容"))
        assertForeignKeys()
    }

    @Test
    fun `旧主持人备份按 v41 原样恢复并统一投影`() = withFixture {
        seedTheater()
        val rooms = db.storyRoomDao()
        val legacy = rooms.getParticipants("room").single { it.kind == "GM" }.copy(
            displayName = "旧导演", secretNotes = "旧备注", promptOverride = "旧提示",
            characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(
                description = "旧人设", avatarIcon = "星号", avatarColor = "红色",
            )),
        )
        rooms.saveParticipant(legacy)
        val archive = export()
        db.clearAllTables()
        archive.useDecoded {
            source.validateStaged(it)
            source.restore(it)
        }
        assertThat(db.openHelper.readableDatabase.version).isEqualTo(43)
        val restored = rooms.getParticipants("room").single { it.kind == "GM" }
        assertThat(restored).isEqualTo(legacy)
        val projected = StoryRoomSnapshotService(db).observeRoomSnapshot("room", StoryReader.Player)
            .first()!!.participants.single { it.kind == "GM" }
        assertThat(projected.displayName).isEqualTo(STORY_HOST_DISPLAY_NAME)
        assertThat(projected.secretNotes).isEmpty()
        assertThat(projected.promptOverride).isNull()
        assertThat(projected.snapshot()).isEqualTo(StoryActorSnapshot())
        assertForeignKeys()
    }

    @Test
    fun `v22 保留外部资料弱引用及双视角回执并允许恢复后继续编辑`() = withFixture {
        seedTheater()
        val external = StoryExternalKnowledgeConfig(true, true,
            listOf(StoryExternalCollectionMount("work:novel", "chapter-4", 4, "f".repeat(64))),
            listOf("doc"), listOf("folder"), StoryCanonSpoilerPolicy.GM_BACKSTAGE_INERTIA)
        val public = StoryRetrievalTrace(externalEnabled = true, externalHitCount = 3,
            externalStatus = StoryExternalStatus.LEXICAL_ONLY, externalGraphHitCount = 1)
        val traces = StoryRetrievalTraceViews(public, public.copy(backstageHitCount = 2))
        val rooms = db.storyRoomDao()
        val original = requireNotNull(rooms.getRoom("room"))
        val player = original.playerSnapshot()
        rooms.updateRoom(original.copy(playerSnapshotJson = storySnapshotJson.encodeToString(
            player.copy(roomConfig = player.roomConfig.copy(externalKnowledge = external)))))
        db.openHelper.writableDatabase.execSQL("""INSERT INTO story_artifacts VALUES
            ('trace','room','line','RETRIEVAL_TRACE','scope','item','["GM"]',?,NULL,NULL,3)""",
            arrayOf(Json.encodeToString(traces)))
        val archive = export()
        db.clearAllTables()
        archive.useDecoded {
            assertThat(it.manifest.databaseSchemaVersion).isEqualTo(22)
            source.validateStaged(it)
            source.restore(it)
        }
        fun verifyTrace() {
            val payload = rows("story_artifacts").single { it["id"] == "trace" }.getValue("payload_json") as String
            assertThat(Json.decodeFromString<StoryRetrievalTraceViews>(payload)).isEqualTo(traces)
        }
        assertThat(rooms.getRoom("room")!!.playerSnapshot().roomConfig.externalKnowledge).isEqualTo(external)
        verifyTrace()
        val manager = StoryRoomManager(db, StoryCatalogRepository(db, avatarRoot.toFile()))
        manager.updateRoomConfig("room", ragEnabled = false)
        assertThat(rooms.getRoom("room")!!.playerSnapshot().roomConfig.externalKnowledge).isEqualTo(external)
        val disabled = external.copy(enabled = false)
        manager.updateExternalKnowledge("room", disabled, true)
        val updated = export()
        updated.useDecoded { source.restore(it) }
        assertThat(rooms.getRoom("room")!!.playerSnapshot().roomConfig.externalKnowledge).isEqualTo(disabled)
        verifyTrace()
        assertForeignKeys()
    }

    @Test
    fun `加密剧场备份往返全部表与头像并清理未完成运行`() = withFixture {
        seedTheater()
        val before = storyRows()
        val shared = listOf("agents", "sessions", "messages").associateWith(::rows)
        val archive = export()
        val run = before.getValue("story_runs").single { it["id"] == "running" }
        val stopped = run + mapOf(
            "status" to "CANCELLED", "active_slot" to null, "owner_token" to null, "checkpoint_json" to "{}",
        )
        val expected = before + ("story_runs" to (before.getValue("story_runs") - run + stopped))
        // 先覆盖仍有剧场数据的库，再从空库恢复。
        repeat(2) { index ->
            if (index == 1) db.clearAllTables()
            archive.useDecoded {
                source.validateStaged(it)
                source.restore(it)
            }
            assertThat(storyRows()).isEqualTo(expected)
            assertThat(shared.keys.associateWith(::rows)).isEqualTo(shared)
            assertForeignKeys()
        }
    }

    @Test
    fun `仅恢复核心层保留房间及已删除原卡的快照头像`() = withFixture {
        seedTheater()
        val core = export(setOf(BackupLayer.CORE))
        db.clearAllTables()
        seedTheater()
        val before = storyRows().filterKeys { it !in LIBRARY_TABLES }
        core.useDecoded { source.restore(it) }
        assertThat(storyRows().filterKeys { it !in LIBRARY_TABLES }).isEqualTo(before)
        assertForeignKeys()
    }

    @Test
    fun `恢复缺少原库资产的核心层保留房间快照并解除来源关联`() = withFixture {
        val core = export(setOf(BackupLayer.CORE))
        seedTheater()
        core.useDecoded { source.restore(it) }
        assertThat(rows("story_rooms").single()["source_player_persona_id"]).isNull()
        assertThat(rows("session_lorebooks").single()["source_lorebook_id"]).isNull()
        val guest = rows("session_participants").single { it["id"] == GUEST }
        assertThat(guest["character_card_id"]).isNull()
        assertThat(guest["source_agent_id"]).isNull()
        assertThat(guest["avatar_path"]).isEqualTo(listOf<Byte>(9, 4))
        assertThat(rows("story_runs").single { it["id"] == "running" }["active_slot"]).isEqualTo("room")
        assertForeignKeys()
    }

    @Test
    fun `v39 加密全量和分层备份在 v40 上逐字段恢复`() = withFixture {
        val location = Path.of("schemas/com.promenar.infinity.data.local.db.InfinityDatabase/39.json")
        val file = listOf(Path.of("shared").resolve(location), location).first { Files.isRegularFile(it) }
        val schema = Json.parseToJsonElement(Files.readString(file)).jsonObject.getValue("database").jsonObject
        assertThat(schema.getValue("identityHash").jsonPrimitive.content).isEqualTo("23b04cfd643c0489ca41bfd90ae84dee")
        val historicalColumns = schema.getValue("entities").jsonArray.associate { entity ->
            val descriptor = entity.jsonObject
            descriptor.getValue("tableName").jsonPrimitive.content to descriptor.getValue("fields").jsonArray
                .map { it.jsonObject.getValue("columnName").jsonPrimitive.content }.toSet()
        }
        db.agentDao().insert(AgentEntity("legacy-agent", "旧智能体", createdAt = 1))
        db.sessionDao().insert(SessionEntity("legacy", "legacy-agent", "旧会话", draft = "草稿", createdAt = 2, updatedAt = 3))
        db.messageDao().insert(MessageEntity("legacy-message", "legacy", "assistant", "旧回答", createdAt = 4))
        val shared = listOf("agents", "sessions", "messages")
        val before = shared.associateWith(::rows)
        val snapshot = source.snapshot(BackupContent.entries.toSet())
        val text = Json.parseToJsonElement(snapshot.database.decodeToString()).jsonObject
        val tables = text.getValue("tables").jsonObject.filterKeys { it !in STORY_TABLES }.mapValues { (table, list) ->
            JsonArray(list.jsonArray.map { value ->
                JsonObject(value.jsonObject.filterKeys { column -> historicalColumns[table]?.contains(column) ?: true })
            })
        }
        val legacy = snapshot.copy(
            databaseSchemaVersion = 21,
            database = JsonObject(text + mapOf("schemaVersion" to JsonPrimitive(21), "tables" to JsonObject(tables)))
                .toString().encodeToByteArray(),
        )
        val fullArchive = try { codec.encode(legacy, options) } finally { legacy.wipe(); snapshot.wipe() }
        val layeredArchive = export { entries ->
            entries.filter { it.path.split('/').getOrNull(1) !in STORY_TABLES }.map { entry ->
                val table = entry.path.split('/').getOrNull(1)
                if (table !in shared) entry else rewrite(entry) { row ->
                    JsonObject(row.filterKeys { it in historicalColumns.getValue(checkNotNull(table)) })
                }
            }
        }
        listOf(fullArchive, layeredArchive).forEach { encoded ->
            db.clearAllTables()
            encoded.useDecoded { source.restore(it) }
            assertThat(shared.associateWith(::rows)).isEqualTo(before)
            assertThat(storyRows().values.flatten()).isEmpty()
            assertForeignKeys()
        }
    }

    @Test
    fun `非法会话模式可见范围和跨房间引用在替换前被拒绝`() = withFixture {
        seedTheater()
        val mutations = listOf(
            Triple("sessions", "session_mode", "debug"),
            Triple("messages", "visible_to_json", "[]"),
            Triple("story_dice_rolls", "visible_to_json", "[\"PLAYER\",\"GM\"]"),
            Triple("story_artifacts", "visible_to_json", "[\"UNKNOWN\"]"),
            Triple("story_rooms", "active_head_message_id", "missing"),
            Triple("story_artifact_sources", "artifact_id", "missing"),
        )
        mutations.forEach { (table, column, badValue) ->
            val archive = export { entries ->
                entries.map { entry ->
                    if (entry.path.startsWith("database/$table/")) rewrite(entry) { row ->
                        JsonObject(row + (column to JsonPrimitive(badValue)))
                    } else entry
                }
            }
            checkRejected(archive)
        }
    }

    @Test
    fun `缺失损坏和越界的剧场头像均安全拒绝`() = withFixture {
        seedTheater()
        val missing = export { entries ->
            val reference = entries.filter { it.path.startsWith("database/character_cards/") }
                .flatMap { BackupDatabaseRows.read(listOf(it.blob)) }.single().getValue("avatar_path").jsonPrimitive.content
            entries.filterNot { it.path == "avatars/${reference.removePrefix("avatar:")}" }
        }
        checkRejected(missing)
        val traversal = export { entries ->
            entries.map { entry ->
                if (entry.path.startsWith("database/character_cards/")) rewrite(entry) { row ->
                    JsonObject(row + ("avatar_path" to JsonPrimitive("avatar:../outside")))
                } else entry
            }
        }
        checkRejected(traversal)
        checkRejected(export()) { backup ->
            val photo = backup.blobs.entries.first { it.key.startsWith("avatars/") }.value as BackupBlob.File
            Files.write(photo.path, ByteArray(photo.size.toInt()) { 99 })
        }
    }

    @Test
    fun `重复剧场主键被拒绝且原文件保留`() = withFixture {
        seedTheater()
        val archive = export { entries ->
            entries.map { entry ->
                if (!entry.path.startsWith("database/story_artifact_sources/")) entry else {
                    val rows = BackupDatabaseRows.read(listOf(entry.blob))
                    val repeated = (rows + rows.take(1)).joinToString("") { it.toString() + "\n" }
                    entry.copy(blob = BackupBlob.Bytes(repeated.encodeToByteArray()))
                }
            }
        }
        checkRejected(archive)
    }

    @Test
    fun `剧场头像已切换后偏好提交失败会还原数据库与原头像目录`() = withFixture {
        seedTheater()
        val archive = export()
        val paths = Files.list(avatarRoot).use { paths -> paths.toList().toSet() }
        preferences.failCommit = true
        checkRejected(archive, IllegalStateException::class.java)
        assertThat(Files.list(avatarRoot).use { it.toList().toSet() }).isEqualTo(paths)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `立绘与海报在加密流式和全量包中匿名去重并恢复到新目录`() = withFixture {
        seedTheater()
        val (still, animation, video) = seedPortraits(animatedCover = true)
        val animationPosterBytes = Files.readAllBytes(Path.of(requireNotNull(animation.posterPath)))
        val stillBytes = Files.readAllBytes(Path.of(still.path))
        val animationBytes = Files.readAllBytes(Path.of(animation.path))
        val videoBytes = Files.readAllBytes(Path.of(video.path))
        val videoPoster = requireNotNull(video.posterPath)
        val posterBytes = Files.readAllBytes(Path.of(videoPoster))
        val streaming = export()
        val fullSnapshot = source.snapshot(BackupContent.entries.toSet())
        assertThat(fullSnapshot.portraits).hasSize(5)
        val full = try { codec.encode(fullSnapshot, options) } finally { fullSnapshot.wipe() }
        for ((index, archive) in listOf(streaming, full).withIndex()) {
            val destination = root.resolve("new-story-portraits-$index")
            val restore = sourceFor(destination)
            preferences.snapshot = BackupPreferenceSnapshot(emptyList(), emptySet())
            archive.useDecoded { backup ->
                assertThat(backup.portraitBlobs()).hasSize(5)
                assertThat(backup.manifest.skipped.count { it.reason == BackupSkippedItem.REASON_PORTRAIT_DANGLING })
                    .isEqualTo(1)
                val rawCardRows = if (index == 0) {
                    BackupDatabaseRows.read(backup.blobs.filterKeys { it.startsWith("database/character_cards/") }.values.toList()).toString()
                } else backup.database.decodeToString()
                assertThat(rawCardRows).contains("portrait:")
                assertThat(rawCardRows).doesNotContain(portraitRoot.toString())
                restore.validateStaged(backup)
                restore.restore(backup)
            }

            val card = db.characterCardDao().getById("card")!!
            val manifest = card.portraitManifest()
            val over = db.storyRoomDao().getParticipants("room").single { it.id == NPC }
            val inherited = over.effectivePortraitManifest()
            val clip = requireNotNull(over.roomPortraitOverride())
            assertThat(inherited.default).isEqualTo(manifest.default)
            assertThat(manifest.expressions.keys).containsExactly("happy", "serious")
            assertThat(manifest.expressions["serious"]).isEqualTo(clip)
            assertThat(over.roomPortraitOverrideLabel()).isEqualTo("旅行")
            assertThat(clip.mediaKind).isEqualTo(StoryPortraitMediaKind.LOOP_VIDEO)
            assertThat(clip.durationMs).isEqualTo(1200L)
            listOf(
                manifest.default!!.path to stillBytes,
                manifest.expressions.getValue("happy").path to animationBytes,
                manifest.expressions.getValue("happy").posterPath!! to animationPosterBytes,
                clip.path to videoBytes,
                clip.posterPath!! to posterBytes,
            ).forEach { (raw, bytes) ->
                val path = Path.of(raw)
                assertThat(path.parent).isEqualTo(destination)
                assertThat(Files.readAllBytes(path)).isEqualTo(bytes)
            }
            assertThat(Path.of(clip.posterPath).fileName.toString().substringBeforeLast('.'))
                .isEqualTo(Path.of(clip.path).fileName.toString().substringBeforeLast('.'))
            assertThat(card.rawExtensionsJson).contains("custom_extension")
            assertThat(preferences.snapshot.entries.single().value).isEqualTo("inline_card")
            assertForeignKeys()
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `仅恢复核心层时保留本地席位立绘并在目录切换中断后恢复原文件`() = withFixture {
        seedTheater()
        val (_, _, video) = seedPortraits()
        val core = export(setOf(BackupLayer.CORE))
        val pose = db.storyRoomDao().getParticipants("room").single { it.id == NPC }.roomPortraitOverride()
        val previous = Files.list(portraitRoot).use { it.toList().associateWith(Files::readAllBytes) }
        val interrupted = sourceFor(portraitRoot, RestoreCrashHook { point ->
            if (point == RestoreCrashPoint.PORTRAITS_COMMITTED) throw SimulatedRestoreProcessDeath(point)
        })
        core.useDecoded {
            assertThat(runCatching { interrupted.restore(it) }.exceptionOrNull()).isInstanceOf(SimulatedRestoreProcessDeath::class.java)
        }
        source.recoverInterruptedRestore()
        assertThat(Files.list(portraitRoot).use { it.toList().toSet() }).isEqualTo(previous.keys)
        previous.forEach { (path, bytes) -> assertThat(Files.readAllBytes(path)).isEqualTo(bytes) }
        assertThat(db.storyRoomDao().getParticipants("room").single { it.id == NPC }.roomPortraitOverride()).isEqualTo(pose)
        core.useDecoded { source.restore(it) }
        val retained = db.storyRoomDao().getParticipants("room").single { it.id == NPC }
        assertThat(retained.roomPortraitOverride()).isEqualTo(video)
        assertThat(Files.exists(Path.of(video.posterPath!!))).isTrue()
        assertForeignKeys()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `缺失立绘分区条目和不安全引用拒绝替换`() = withFixture {
        seedTheater()
        seedPortraits()
        val missing = export { entries ->
            val first = entries.first { it.path.startsWith(PortraitBackupFiles.PREFIX) }
            entries - first
        }
        checkRejected(missing)
        checkRejected(export { entries -> entries.filterNot { it.path.startsWith(PortraitBackupFiles.PREFIX) } })
        val traversal = export { entries ->
            entries.map { entry ->
                if (!entry.path.startsWith("database/character_cards/")) entry else rewrite(entry) { row ->
                    val extensions = row.getValue("raw_extensions_json").jsonPrimitive.content
                    JsonObject(row + ("raw_extensions_json" to JsonPrimitive(
                        extensions.replaceFirst(Regex("portrait:[a-f0-9-]{36}\\.[a-z]+"), "portrait:../outside.png"),
                    )))
                }
            }
        }
        checkRejected(traversal)
        val outside = Files.write(root.resolve("not-managed.png"), portraitPng())
        val link = portraitRoot.resolve("90d9d15a-8874-44e2-9753-5eac2be0b80a.png")
        Files.createSymbolicLink(link, outside)
        val card = db.characterCardDao().getById("card")!!
        db.characterCardDao().save(card.withPortraitManifest(StoryPortraitManifest(StoryPortraitAsset(link.toString()))))
        assertThat(runCatching { export() }.isFailure).isTrue()
        assertThat(Files.size(outside)).isGreaterThan(0)
    }

    @Test
    fun `旧包中同名扩展可恢复且不会激活本机路径`() = withFixture {
        seedTheater()
        val archive = export { entries ->
            entries.map { entry ->
                if (!entry.path.startsWith("database/character_cards/")) entry else rewrite(entry) { row ->
                    JsonObject(row + ("raw_extensions_json" to JsonPrimitive(
                        """{"custom_extension":true,"infinity_portrait":{"default":{"path":"/old-device/some-file.png"}}}""",
                    )))
                }
            }
        }
        archive.useDecoded {
            assertThat(it.manifest.portraitReferences).isNull()
            source.validateStaged(it)
            source.restore(it)
        }
        val card = db.characterCardDao().getById("card")!!
        assertThat(card.portraitManifest().default).isNull()
        assertThat(card.rawExtensionsJson).isEqualTo("""{"custom_extension":true}""")
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `实际存在立绘引用时缺少受管根目录不能生成备份`() = withFixture {
        seedTheater()
        seedPortraits()
        val unconfigured = sourceFor(null)
        assertThat(runCatching { unconfigured.snapshotTo(BackupLayer.DEFAULT, root) }.exceptionOrNull())
            .isInstanceOf(BackupValidationException::class.java)
        assertThat(runCatching { unconfigured.snapshot(BackupContent.entries.toSet()) }.exceptionOrNull())
            .isInstanceOf(BackupValidationException::class.java)
    }

    private class Fixture(val db: InfinityDatabase, val root: Path) {
        val avatarRoot: Path = Files.createDirectory(root.resolve("avatars"))
        val codec = DefaultBackupPackageCodec()
        val options = BackupOptions(BackupContent.entries.toSet(), password = "fixture-password".toCharArray(), encryptPackage = true)
        val preferences = FakePreferenceStore(BackupPreferenceSnapshot(emptyList(), emptySet()))
        val portraitRoot = root.resolve(StoryPortraitStore.DIRECTORY)
        val source = sourceFor(portraitRoot)

        fun sourceFor(portraits: Path?, crashHook: RestoreCrashHook = RestoreCrashHook {}) = RoomBackupDataSource(
            db, preferences, FakeSecretStore(),
            setOf(root), root, "test", journalAuthenticator = TestRestoreJournalAuthenticator, crashHook = crashHook,
            restoreFileOperations = TestRestoreFileOperations(), avatarRoot = avatarRoot, portraitRoot = portraits,
        )
        private val sql get() = db.openHelper.writableDatabase

        suspend fun seedPortraits(animatedCover: Boolean = false): Triple<StoryPortraitAsset, StoryPortraitAsset, StoryPortraitAsset> {
            val store = StoryPortraitStore(portraitRoot.toFile(), StoryPortraitStore.VideoInspector {
                StoryPortraitStore.VideoInspection(320, 180, 1200L, portraitPng())
            })
            val still = store.importAsset(portraitPng())
            val gif = store.importAsset(portraitGif(), coverBytes = if (animatedCover) portraitPng() else null)
            val video = store.importAsset(byteArrayOf(0, 0, 0, 16) + "ftypisom".toByteArray() + ByteArray(4))
            val dangling = StoryPortraitAsset(portraitRoot.resolve("7875bd15-e3f4-475c-91b9-c6dbd6268367.png").toString())
            val manifest = StoryPortraitManifest(still, mapOf("happy" to gif, "serious" to video, "sad" to dangling))
            val card = db.characterCardDao().getById("card")!!.copy(rawExtensionsJson = """{"custom_extension":true}""")
            db.characterCardDao().save(card.withPortraitManifest(manifest))
            val seat = db.storyRoomDao().getParticipants("room").single { it.id == NPC }
            db.storyRoomDao().saveParticipant(seat.copy(characterSnapshotJson = storySnapshotJson.encodeToString(
                seat.snapshot().copy(portraitManifest = manifest, roomPortraitOverride = video, roomPortraitOverrideLabel = "旅行"),
            )))
            preferences.snapshot = BackupPreferenceSnapshot(listOf(
                BackupPreferenceEntry("settings", StoryDefaultModelStore.KEY_DEFAULT_PORTRAIT_MODE, "inline_card"),
            ), emptySet())
            return Triple(still, gif, video)
        }

        suspend fun seedTheater() {
            fun photo(index: Byte) = Files.write(avatarRoot.resolve("$index.img"), byteArrayOf(9, index)).toString()
            db.agentDao().insert(AgentEntity("guest-agent", "客串智能体", avatarPath = photo(0), createdAt = 1))
            sql.execSQL("""INSERT INTO character_cards(id,name,description_short,avatar_path,description,personality,scenario,first_message,
                alternate_greetings_json,message_examples,system_prompt,post_history_instructions,secret_notes,tags_json,model_id,
                speech_model_id,voice_id,raw_extensions_json,raw_spec_json,created_at,updated_at)
                VALUES('card','角色','简介',?,'描述','性格','场景','初次见面','[]','示例','提示','后置','秘密','[]','llm','tts','voice','{}','{}',1,2)""",
                arrayOf(photo(1)))
            sql.execSQL("""INSERT INTO player_personas(id,name,avatar_path,description,secret_notes,default_slot,created_at,updated_at)
                VALUES('persona','玩家',?,'描述','秘密',1,1,2)""", arrayOf(photo(2)))
            sql.execSQL("""INSERT INTO lorebooks(id,name,description,raw_extensions_json,raw_spec_json,created_at,updated_at)
                VALUES('book','世界书','世界','{}','{}',1,2)""")
            sql.execSQL("""INSERT INTO lorebook_entries(id,lorebook_id,name,content,primary_keys_json,secondary_keys_json,match_options_json,
                raw_extensions_json,raw_spec_json) VALUES('entry','book','词条','正文','["词条"]','[]','{}','{}','{}')""")
            db.sessionDao().insert(SessionEntity("room", THEATER_SENTINEL_AGENT_ID, "剧场", createdAt = 1, updatedAt = 2, sessionMode = "theater"))
            listOf(
                arrayOf(GM, "GM", null, null, "导演", null, 0),
                // 原卡已删除，席位快照独立持有头像。
                arrayOf(NPC, "CHARACTER", null, null, "演员", photo(3), 1),
                arrayOf(GUEST, "CHARACTER", "card", "guest-agent", "客串", photo(4), 2),
            ).forEach { args ->
                sql.execSQL("""INSERT INTO session_participants(id,session_id,kind,character_card_id,source_agent_id,display_name,
                    avatar_path,character_snapshot_json,secret_notes,speech_model_id,voice_id,presence,sort_index,created_at,updated_at)
                    VALUES(?,'room',?,?,?,?,?,'{}','秘密','tts','voice','PRESENT',?,1,2)""", args)
            }
            db.messageDao().insert(MessageEntity("root", "room", "user", "玩家", createdAt = 1, storyAuthorKind = "PLAYER"))
            db.messageDao().insert(MessageEntity("gm-line", "room", "assistant", "导演", parentMessageId = "root",
                createdAt = 2, storyAuthorKind = "GM", storyParticipantId = GM))
            db.messageDao().insert(MessageEntity("line", "room", "assistant", "私聊", parentMessageId = "gm-line",
                createdAt = 3, storyAuthorKind = "CHARACTER", storyParticipantId = NPC, visibleToJson = PRIVATE))
            db.messageDao().insert(MessageEntity("branch", "room", "assistant", "客串分支", parentMessageId = "root",
                createdAt = 4, storyAuthorKind = "CHARACTER", storyParticipantId = GUEST))
            sql.execSQL("""INSERT INTO story_rooms(session_id,source_player_persona_id,player_avatar_path,player_snapshot_json,
                perspective_mode,scheduling_mode,active_head_message_id,created_at,updated_at)
                VALUES('room','persona',?,'{}','DIRECTOR','MANUAL','line',1,2)""", arrayOf(photo(5)))
            sql.execSQL("""INSERT INTO session_lorebooks(id,session_id,source_lorebook_id,sort_index,book_snapshot_json,entry_acl_map_json,created_at,updated_at)
                VALUES('binding','room','book',0,'{}','{}',1,2)""")
            sql.execSQL("INSERT INTO story_lore_embeddings VALUES('binding',1,'entry','embed',X'FE0080FF',2)")
            sql.execSQL("""INSERT INTO story_runs(id,session_id,request_key,request_json,kind,status,active_slot,owner_token,
                expected_head_revision,expected_policy_revision,base_message_id,target_message_id,checkpoint_json,
                committed_steps,created_at,updated_at) VALUES
                ('running','room','req','{}','TURN','STREAMING','room','owner',0,0,'root','line','{"draft":"待提交"}',1,1,2),
                ('done','room','req-2','{}','TURN','COMPLETED',NULL,NULL,0,0,'root','branch','{"history":true}',1,1,2)""")
            sql.execSQL("INSERT INTO story_turn_commits VALUES('line','room','running',0,'tts','voice',3)")
            sql.execSQL("""INSERT INTO story_state_board_versions VALUES('board','room','line','GM','{"cards":[{"id":"a"},{"id":"b"}]}',3)""")
            sql.execSQL("""INSERT INTO story_dice_rolls VALUES('dice','room','line','key','GM',?,'{}','{"result":6}','["GM"]',3)""", arrayOf(GM))
            listOf("MEMORY", "STATE", "GRAPH", "SUMMARY").forEach { kind ->
                sql.execSQL("""INSERT INTO story_artifacts VALUES(?,'room','line',?,'scope','item','["GM"]','{}',X'000180FF','embed',3)""", arrayOf(kind, kind))
                sql.execSQL("INSERT INTO story_artifact_sources VALUES(?,'room','root',0)", arrayOf(kind))
                sql.execSQL("INSERT INTO story_artifact_sources VALUES(?,'room','line',1)", arrayOf(kind))
            }
        }

        fun rows(table: String): Set<Map<String, Any?>> = sql.query("SELECT * FROM `$table`").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.columnNames.mapIndexed { index, name ->
                    name to when (cursor.getType(index)) {
                        Cursor.FIELD_TYPE_NULL -> null
                        Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(index).toList()
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                        else -> cursor.getString(index).let {
                            if (name in setOf("avatar_path", "player_avatar_path")) Files.readAllBytes(Path.of(it)).toList() else it
                        }
                    }
                }.toMap())
            }
        }

        fun storyRows() = STORY_TABLES.associateWith(::rows)

        fun assertForeignKeys() {
            sql.query("PRAGMA foreign_key_check").use { assertThat(it.count).isEqualTo(0) }
        }

        suspend fun export(
            layers: Set<BackupLayer> = BackupLayer.DEFAULT,
            edit: ((List<BackupSourceEntry>) -> List<BackupSourceEntry>)? = null,
        ): ByteArray {
            val snapshot = source.snapshotTo(layers, root, encrypted = true)
            return try {
                val entries = edit?.invoke(snapshot.streamEntries) ?: snapshot.streamEntries
                val historical = entries.none { it.path.startsWith("database/character_cards/") }
                val edited = snapshot.copy(streamEntries = entries, databaseSchemaVersion = if (historical) 21 else snapshot.databaseSchemaVersion)
                java.io.ByteArrayOutputStream().use { output ->
                    codec.encodeTo(edited, options, output)
                    output.toByteArray()
                }
            } finally { snapshot.wipe() }
        }

        fun rewrite(entry: BackupSourceEntry, edit: (JsonObject) -> JsonObject): BackupSourceEntry {
            val rows = BackupDatabaseRows.read(listOf(entry.blob))
            val text = rows.joinToString(separator = "") { edit(it).toString() + "\n" }
            return entry.copy(blob = BackupBlob.Bytes(text.encodeToByteArray()))
        }

        suspend fun ByteArray.useDecoded(block: suspend (ValidatedBackup) -> Unit) {
            codec.decodeFrom(inputStream(), options.password, root).use { backup ->
                assertThat(backup.manifest.encrypted).isTrue()
                block(backup)
            }
        }

        suspend fun checkRejected(
            archive: ByteArray,
            expected: Class<out Throwable> = BackupValidationException::class.java,
            tamper: (ValidatedBackup) -> Unit = {},
        ) {
            val tables = STORY_TABLES + setOf("agents", "messages", "sessions")
            val before = tables.associateWith(::rows)
            archive.useDecoded { backup ->
                tamper(backup)
                val error = runCatching { source.restore(backup) }.exceptionOrNull()
                assertThat(error).isInstanceOf(expected)
            }
            assertThat(tables.associateWith(::rows)).isEqualTo(before)
            assertForeignKeys()
        }
    }

    private fun withFixture(block: suspend Fixture.() -> Unit) = runBlocking {
        val root = Files.createTempDirectory("story-backup").toRealPath()
        try {
            val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), InfinityDatabase::class.java)
                .allowMainThreadQueries().build()
            try { Fixture(db, root).block() } finally { db.close() }
        } finally { BackupStreams.deleteTree(root) }
    }

    private companion object {
        const val GM = "00000000-0000-4000-8000-000000000001"
        const val NPC = "00000000-0000-4000-8000-000000000002"
        const val GUEST = "00000000-0000-4000-8000-000000000003"
        const val PRIVATE = "[\"$NPC\",\"GM\"]"
        val LIBRARY_TABLES = setOf("character_cards", "player_personas", "lorebooks", "lorebook_entries", "story_scene_assets")
        val STORY_TABLES = LIBRARY_TABLES + setOf(
            "session_participants", "story_rooms", "session_lorebooks", "session_scene_assets", "story_lore_embeddings", "story_runs",
            "story_turn_commits", "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources",
        )
    }
}
