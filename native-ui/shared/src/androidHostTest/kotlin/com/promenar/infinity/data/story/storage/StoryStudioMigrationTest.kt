package com.promenar.infinity.data.story.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.MIGRATION_42_43
import com.promenar.infinity.data.local.db.MIGRATION_43_44
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V44_IDENTITY_HASH
import com.promenar.infinity.data.local.db.InfinityDatabase
import java.io.File
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StoryStudioMigrationTest {
    @Test fun `v42 房间原样迁移并新增可空引用与完整外键索引`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .callback(object : SupportSQLiteOpenHelper.Callback(42) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        db.setForeignKeyConstraintsEnabled(true)
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE sessions (id TEXT PRIMARY KEY NOT NULL)")
                        db.execSQL("CREATE TABLE lorebooks (id TEXT PRIMARY KEY NOT NULL)")
                        db.execSQL("CREATE TABLE player_personas (id TEXT PRIMARY KEY NOT NULL)")
                        db.execSQL("""
                            CREATE TABLE story_rooms (
                                session_id TEXT PRIMARY KEY NOT NULL, source_player_persona_id TEXT,
                                player_avatar_path TEXT, player_snapshot_json TEXT NOT NULL,
                                perspective_mode TEXT NOT NULL, spoiler_locked INTEGER NOT NULL DEFAULT 0,
                                concluded_at INTEGER, unlocked_at INTEGER, scheduling_mode TEXT NOT NULL,
                                max_auto_replies INTEGER NOT NULL DEFAULT 3,
                                allow_backstage_actions INTEGER NOT NULL DEFAULT 0,
                                allow_self_state_write INTEGER NOT NULL DEFAULT 0, active_head_message_id TEXT,
                                head_revision INTEGER NOT NULL DEFAULT 0, policy_revision INTEGER NOT NULL DEFAULT 0,
                                created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
                                FOREIGN KEY(session_id) REFERENCES sessions(id) ON DELETE CASCADE,
                                FOREIGN KEY(source_player_persona_id) REFERENCES player_personas(id) ON DELETE SET NULL
                            )
                        """.trimIndent())
                        db.execSQL("CREATE INDEX index_story_rooms_source_player_persona_id ON story_rooms(source_player_persona_id)")
                        db.execSQL("CREATE INDEX index_story_rooms_active_head_message_id ON story_rooms(active_head_message_id)")
                        db.execSQL("INSERT INTO sessions VALUES ('room')")
                        db.execSQL("INSERT INTO lorebooks VALUES ('book')")
                        db.execSQL("""
                            INSERT INTO story_rooms(session_id, player_snapshot_json, perspective_mode,
                                scheduling_mode, head_revision, created_at, updated_at)
                            VALUES ('room', '{"name":"旅人"}', 'PLAYER', 'MANUAL', 7, 12, 13)
                        """.trimIndent())
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build(),
        )
        try {
            val db = helper.writableDatabase
            MIGRATION_42_43.migrate(db)
            db.query("SELECT player_snapshot_json, head_revision, created_at, updated_at, studio_session_id, active_scene_binding_id FROM story_rooms").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("""{"name":"旅人"}""")
                assertThat(it.getLong(1)).isEqualTo(7L)
                assertThat(it.getLong(2)).isEqualTo(12L)
                assertThat(it.getLong(3)).isEqualTo(13L)
                assertThat(it.isNull(4)).isTrue()
                assertThat(it.isNull(5)).isTrue()
            }
            fun indexNames(table: String) = db.query("PRAGMA index_list($table)").use {
                buildSet { while (it.moveToNext()) add(it.getString(it.getColumnIndexOrThrow("name"))) }
            }
            assertThat(indexNames("story_rooms")).containsAtLeast("index_story_rooms_studio_session_id", "index_story_rooms_active_scene_binding_id")
            assertThat(indexNames("story_scene_assets")).contains("index_story_scene_assets_linked_lorebook_id")
            assertThat(indexNames("session_scene_assets")).containsAtLeast(
                "index_session_scene_assets_session_id", "index_session_scene_assets_source_scene_id",
                "index_session_scene_assets_session_id_sort_index",
            )
            db.execSQL("INSERT INTO story_scene_assets VALUES ('scene','车站','','','[]','book','{}',1,1)")
            db.execSQL("INSERT INTO session_scene_assets VALUES ('binding','room','scene','车站','','','{}',0,1,1)")
            assertThat(runCatching {
                db.execSQL("INSERT INTO session_scene_assets VALUES ('invalid','missing','scene','车站','','','{}',0,1,1)")
            }.isFailure).isTrue()
            db.execSQL("DELETE FROM lorebooks WHERE id = 'book'")
            db.query("SELECT linked_lorebook_id FROM story_scene_assets").use {
                assertThat(it.moveToFirst() && it.isNull(0)).isTrue()
            }
            db.execSQL("DELETE FROM story_scene_assets WHERE id = 'scene'")
            db.query("SELECT source_scene_id FROM session_scene_assets").use {
                assertThat(it.moveToFirst() && it.isNull(0)).isTrue()
            }
            db.execSQL("DELETE FROM story_rooms WHERE session_id = 'room'")
            db.query("SELECT COUNT(*) FROM session_scene_assets").use {
                it.moveToFirst()
                assertThat(it.getInt(0)).isEqualTo(0)
            }
            db.query("PRAGMA foreign_key_check").use { assertThat(it.moveToFirst()).isFalse() }
        } finally {
            helper.close()
        }
    }

    @Test fun `真实冻结 v42 经 Room 打开至 v44 并符合当前身份标识`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "story-studio-v42.db"
        val file = context.getDatabasePath(name)
        context.deleteDatabase(name)
        try {
            check(file.parentFile?.isDirectory == true || file.parentFile?.mkdirs() == true)
            val schema = Json.parseToJsonElement(File(
                "shared/schemas/com.promenar.infinity.data.local.db.InfinityDatabase/42.json",
            ).readText()).jsonObject.getValue("database").jsonObject
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                schema.getValue("entities").jsonArray.forEach { element ->
                    val entity = element.jsonObject
                    val table = entity.getValue("tableName").jsonPrimitive.content
                    fun sql(value: JsonElement) = value.jsonPrimitive.content.replace("\${TABLE_NAME}", table)
                    db.execSQL(sql(entity.getValue("createSql")))
                    (entity["indices"] as? JsonArray).orEmpty().forEach {
                        db.execSQL(sql(it.jsonObject.getValue("createSql")))
                    }
                    (entity["contentSyncTriggers"] as? JsonArray).orEmpty().forEach { db.execSQL(sql(it)) }
                }
                schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
                db.version = 42
                db.execSQL("""
                    INSERT INTO sessions(id, agent_id, title, unread, is_pinned, created_at, updated_at, session_mode)
                    VALUES ('room', '__theater__', '保留房间', 0, 0, 1, 2, 'theater')
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO story_rooms(session_id, player_snapshot_json, perspective_mode, scheduling_mode, created_at, updated_at)
                    VALUES ('room', '{}', 'PLAYER', 'MANUAL', 1, 2)
                """.trimIndent())
            }
            val room = Room.databaseBuilder(context, InfinityDatabase::class.java, name)
                .addMigrations(MIGRATION_42_43, MIGRATION_43_44).allowMainThreadQueries().build()
            try {
                val db = room.openHelper.writableDatabase
                assertThat(db.version).isEqualTo(44)
                db.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use {
                    assertThat(it.moveToFirst()).isTrue()
                    assertThat(it.getString(0)).isEqualTo(INFINITY_SCHEMA_V44_IDENTITY_HASH)
                }
                db.query("SELECT studio_session_id, active_scene_binding_id FROM story_rooms WHERE session_id = 'room'").use {
                    assertThat(it.moveToFirst() && it.isNull(0) && it.isNull(1)).isTrue()
                }
                db.query("PRAGMA foreign_key_check").use { assertThat(it.moveToFirst()).isFalse() }
            } finally {
                room.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

}
