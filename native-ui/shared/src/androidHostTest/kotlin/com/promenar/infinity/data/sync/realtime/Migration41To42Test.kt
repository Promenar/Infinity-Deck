package com.promenar.infinity.data.sync.realtime

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V42_IDENTITY_HASH
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V44_IDENTITY_HASH
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.MIGRATION_41_42
import com.promenar.infinity.data.local.db.MIGRATION_42_43
import com.promenar.infinity.data.local.db.MIGRATION_43_44
import com.promenar.infinity.data.local.db.hasCompleteCurrentRoomSchema
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration41To42Test {
    @Test
    fun `真实 v41 业务行和索引经 Room 迁移及重跑保持完整`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sync-v41-to-v42.db"
        val file = context.getDatabasePath(name)
        check(file.parentFile?.isDirectory == true || file.parentFile?.mkdirs() == true) { "无法创建测试库目录" }
        context.deleteDatabase(name)
        try {
            createHistoricalDatabase(file)
            val room = Room.databaseBuilder(context, InfinityDatabase::class.java, name)
                .addMigrations(MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44).allowMainThreadQueries().build()
            try {
                val sqlite = room.openHelper.writableDatabase
                assertThat(sqlite.version).isEqualTo(44)
                val expected = exportedSchema(42)
                assertThat(expected.sqlText("identityHash")).isEqualTo(INFINITY_SCHEMA_V42_IDENTITY_HASH)
                val added = expected.getValue("entities").jsonArray.map { it.jsonObject }
                    .filter { it.sqlText("tableName") in expectedTableNames }
                assertThat(added.map { it.sqlText("tableName") }).containsExactlyElementsIn(expectedTableNames)
                assertFixture(sqlite)
                assertShape(sqlite, added)
                sqlite.execSQL("INSERT INTO sync_cas_objects (sha256, byte_size, state) VALUES ('已存在', 2, 2)")
                MIGRATION_41_42.migrate(sqlite)
                assertThat(sqlite.text("SELECT state FROM sync_cas_objects WHERE sha256 = '已存在'")).isEqualTo("2")
                assertFixture(sqlite)
                assertShape(sqlite, added)
            } finally {
                room.close()
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
                assertThat(it.hasCompleteCurrentRoomSchema(44, INFINITY_SCHEMA_V44_IDENTITY_HASH)).isTrue()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun createHistoricalDatabase(file: File) {
        val schema = exportedSchema(41)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sqlite ->
            schema.getValue("entities").jsonArray.forEach { element ->
                val entity = element.jsonObject
                val table = entity.sqlText("tableName")
                sqlite.execSQL(entity.sqlText("createSql").replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach {
                    sqlite.execSQL(it.jsonObject.sqlText("createSql").replace("\${TABLE_NAME}", table))
                }
                entity["contentSyncTriggers"]?.jsonArray?.forEach { sqlite.execSQL(it.jsonPrimitive.content) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { sqlite.execSQL(it.jsonPrimitive.content) }
            sqlite.version = 41
            sqlite.setForeignKeyConstraintsEnabled(true)
            val statements = listOf(
                """INSERT INTO agents (id, name, description, name_customized, description_customized,
                    system_prompt, model, icon, color, is_pinned, created_at, use_inherited_config)
                    VALUES ('助手', '助手', '', 0, 0, '', '', '', '', 0, 1, 1)""",
                """INSERT INTO workspaces (id, kind, display_name, location, created_at)
                    VALUES ('工作区', 'shared', '资料', '测试目录', 1)""",
                """INSERT INTO sessions (id, agent_id, title, unread, is_pinned, workspace_id, created_at, updated_at)
                    VALUES ('会话', '助手', '剧场会话', 0, 0, '工作区', 1, 8)""",
                """INSERT INTO messages (id, session_id, role, content, parent_message_id, created_at)
                    VALUES ('根', '会话', 'user', '起点', NULL, 1), ('子', '会话', 'assistant', '第二幕', '根', 2)""",
                """INSERT INTO tool_execution_ledger (session_id, assistant_message_id, tool_call_id, tool_name,
                    requires_approval, status, created_at, updated_at)
                    VALUES ('会话', '子', '调用', '测试工具', 1, 'PENDING_APPROVAL', 2, 3)""",
                """INSERT INTO story_rooms (session_id, player_snapshot_json, perspective_mode, scheduling_mode,
                    active_head_message_id, created_at, updated_at) VALUES ('会话', '{}', 'player', 'manual', '子', 1, 3)""",
                "INSERT INTO story_turn_commits (message_id, session_id, step_index, created_at) VALUES ('子', '会话', 2, 3)",
                """INSERT INTO session_resource_bindings (session_id, slot, canonical_scheme, canonical_resource_id,
                    role, access_mode, alias, grant_epoch, created_at)
                    VALUES ('会话', 'primary', 'workspace', '工作区', 'primary', 'read_write', '资料', 7, 4)""",
            )
            statements.forEach { sqlite.execSQL(it) }
        }
    }

    private fun assertFixture(sqlite: SupportSQLiteDatabase) {
        assertThat(sqlite.text("SELECT workspace_id || ':' || updated_at FROM sessions")).isEqualTo("工作区:8")
        assertThat(sqlite.text("SELECT location FROM workspaces")).isEqualTo("测试目录")
        assertThat(sqlite.text("SELECT parent_message_id || ':' || content FROM messages WHERE id = '子'")).isEqualTo("根:第二幕")
        assertThat(sqlite.text("SELECT status || ':' || assistant_message_id FROM tool_execution_ledger")).isEqualTo("PENDING_APPROVAL:子")
        assertThat(sqlite.text("SELECT active_head_message_id FROM story_rooms")).isEqualTo("子")
        assertThat(sqlite.text("SELECT step_index FROM story_turn_commits")).isEqualTo("2")
        assertThat(sqlite.text("SELECT canonical_resource_id || ':' || grant_epoch FROM session_resource_bindings")).isEqualTo("工作区:7")
        sqlite.query("PRAGMA foreign_key_check").use { assertThat(it.count).isEqualTo(0) }
    }

    private fun assertShape(sqlite: SupportSQLiteDatabase, entities: List<JsonObject>) {
        val actualNames = sqlite.rows(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND (name GLOB 'sync_*' OR name = 'session_local_workspace_bindings')",
            1,
        ).map { it.single() }
        assertThat(actualNames).containsExactlyElementsIn(expectedTableNames)
        for (entity in entities) {
            val table = entity.sqlText("tableName")
            val key = entity.getValue("primaryKey").jsonObject.getValue("columnNames").jsonArray.map { it.jsonPrimitive.content }
            val fields = entity.getValue("fields").jsonArray.map { it.jsonObject }
            val columns = fields.mapIndexed { position, field ->
                val name = field.sqlText("columnName")
                listOf(position.toString(), name, field.sqlText("affinity"),
                    if (field["notNull"]?.jsonPrimitive?.content == "true") "1" else "0", null, (key.indexOf(name) + 1).toString())
            }
            assertThat(sqlite.rows("PRAGMA table_info(`$table`)", 6)).containsExactlyElementsIn(columns).inOrder()
            val indices = entity["indices"]?.jsonArray?.map { it.jsonObject }.orEmpty()
            assertThat(sqlite.rows("PRAGMA index_list(`$table`)", 5).filter { it[3] != "pk" }.map { it[1] })
                .containsExactlyElementsIn(indices.map { it.sqlText("name") })
            for (index in indices) {
                val name = index.sqlText("name")
                val orderedColumns = index.getValue("columnNames").jsonArray.map { it.jsonPrimitive.content }
                assertThat(sqlite.rows("PRAGMA index_info(`$name`)", 3).map { it[2] })
                    .containsExactlyElementsIn(orderedColumns).inOrder()
            }
        }
    }

    private fun exportedSchema(version: Int) = Json.parseToJsonElement(
        File("shared/schemas/com.promenar.infinity.data.local.db.InfinityDatabase/$version.json").readText(),
    ).jsonObject.getValue("database").jsonObject

    private fun JsonObject.sqlText(key: String) = getValue(key).jsonPrimitive.content

    private fun SupportSQLiteDatabase.text(query: String): String? = rows(query, 1).single().single()

    private fun SupportSQLiteDatabase.rows(query: String, columns: Int): List<List<String?>> = this.query(query).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(List(columns) { cursor.getString(it) })
        }
    }

    private companion object {
        val expectedTableNames = setOf(
            "sync_replica_state", "sync_paired_peers", "sync_peer_cursors", "sync_op_log", "sync_records",
            "sync_tombstones", "sync_pending_mutations", "sync_story_commit_nodes", "session_local_workspace_bindings",
            "sync_cas_objects", "sync_cas_refs",
        )
    }
}
