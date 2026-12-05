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

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryBackupRestoreTest {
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
        val file = listOf(Path.of("app").resolve(location), location).first { Files.isRegularFile(it) }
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

    private class Fixture(val db: InfinityDatabase, val root: Path) {
        val avatarRoot: Path = Files.createDirectory(root.resolve("avatars"))
        val codec = DefaultBackupPackageCodec()
        val options = BackupOptions(BackupContent.entries.toSet(), password = "fixture-password".toCharArray(), encryptPackage = true)
        val preferences = FakePreferenceStore(BackupPreferenceSnapshot(emptyList(), emptySet()))
        val source = RoomBackupDataSource(
            db, preferences, FakeSecretStore(),
            setOf(root), root, "test", journalAuthenticator = TestRestoreJournalAuthenticator,
            restoreFileOperations = TestRestoreFileOperations(), avatarRoot = avatarRoot,
        )
        private val sql get() = db.openHelper.writableDatabase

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
        val LIBRARY_TABLES = setOf("character_cards", "player_personas", "lorebooks", "lorebook_entries")
        val STORY_TABLES = LIBRARY_TABLES + setOf(
            "session_participants", "story_rooms", "session_lorebooks", "story_lore_embeddings", "story_runs",
            "story_turn_commits", "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources",
        )
    }
}
