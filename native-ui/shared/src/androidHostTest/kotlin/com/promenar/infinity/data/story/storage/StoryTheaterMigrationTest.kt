package com.promenar.infinity.data.story.storage

import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.INFINITY_DATABASE_MIGRATIONS
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V40_IDENTITY_HASH
import com.promenar.infinity.data.local.db.INFINITY_SCHEMA_V41_IDENTITY_HASH
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.MIGRATION_39_40
import com.promenar.infinity.data.local.db.hasCompleteCurrentRoomSchema
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryTheaterMigrationTest {
    @get:Rule val files = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val databaseName = "theater-migration.db"
    private val schemaFolder = InfinityDatabase::class.java.canonicalName!!

    @get:Rule val helper = MigrationTestHelper(object : Instrumentation() {
        override fun getTargetContext(): Context = this@StoryTheaterMigrationTest.context

        override fun getContext(): Context = object : ContextWrapper(targetContext) {
            override fun getAssets(): AssetManager = schemaAssets
        }
    }, InfinityDatabase::class.java)

    // JVM 测试复用 Room 的迁移校验器，直接从编译器导出的 JSON 加载测试资产。
    private val schemaAssets: AssetManager by lazy {
        val archive = files.newFile("schemas.apk")
        ZipOutputStream(archive.outputStream()).use { zip ->
            for (version in listOf(39, 40)) {
                val relativePath = "$schemaFolder/$version.json"
                zip.putNextEntry(ZipEntry("assets/$relativePath"))
                File("shared/schemas/$relativePath").inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        ReflectionHelpers.callConstructor(AssetManager::class.java).also { assets ->
            val cookie = ReflectionHelpers.callInstanceMethod<Int>(
                assets, "addAssetPath", ReflectionHelpers.ClassParameter.from(String::class.java, archive.absolutePath),
            )
            check(cookie > 0) { "Room Schema 测试资产加载失败" }
        }
    }

    @Test fun `从 v39 迁移保留旧行原始值且符合 Room v40 导出合同`() {
        context.deleteDatabase(databaseName)
        try {
            val oldRows = helper.createDatabase(databaseName, 39).use { db ->
                insertLegacyRows(db)
                oldTables.associateWith { table ->
                    val names = db.query("SELECT rowid AS rowid, * FROM $table LIMIT 0").use { it.columnNames.toList() }
                    names to db.readRows(table, names)
                }
            }
            helper.runMigrationsAndValidate(databaseName, 40, true, MIGRATION_39_40).use { db ->
                assertThat(db.version).isEqualTo(40)
                for ((table, snapshot) in oldRows) {
                    val (columns, rows) = snapshot
                    assertThat(db.readRows(table, columns)).isEqualTo(rows)
                }
                assertThat(db.query("SELECT session_mode FROM sessions").use { it.moveToFirst() && it.isNull(0) }).isTrue()
                assertThat(db.query("""SELECT COUNT(*) FROM messages WHERE story_author_kind IS NOT NULL
                    OR story_participant_id IS NOT NULL OR visible_to_json IS NOT NULL""").use { it.moveToFirst(); it.getInt(0) }).isEqualTo(0)
                assertThat(db.query("PRAGMA foreign_key_check").use { it.count }).isEqualTo(0)
            }
            assertTrustedPhysicalSchema(expectedHash = INFINITY_SCHEMA_V40_IDENTITY_HASH, checkCurrent = false)
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test fun `Room 用正式迁移链打开 v39 且与新装 v40 结构一致`() {
        val freshName = "theater-fresh.db"
        context.deleteDatabase(databaseName)
        context.deleteDatabase(freshName)
        try {
            helper.createDatabase(databaseName, 39).close()
            val migrated = Room.databaseBuilder(context, InfinityDatabase::class.java, databaseName)
                .addMigrations(*INFINITY_DATABASE_MIGRATIONS).allowMainThreadQueries().build()
            val fresh = Room.databaseBuilder(context, InfinityDatabase::class.java, freshName).allowMainThreadQueries().build()
            try {
                assertThat(migrated.openHelper.writableDatabase.structure()).isEqualTo(fresh.openHelper.writableDatabase.structure())
            } finally {
                migrated.close()
                fresh.close()
            }
            assertTrustedPhysicalSchema()
            SQLiteDatabase.openDatabase(context.getDatabasePath(freshName).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                assertThat(db.hasCompleteCurrentRoomSchema(41, INFINITY_SCHEMA_V41_IDENTITY_HASH)).isTrue()
                db.execSQL("DROP INDEX index_messages_story_participant_id")
                assertThat(db.hasCompleteCurrentRoomSchema(41, INFINITY_SCHEMA_V41_IDENTITY_HASH)).isFalse()
            }
        } finally {
            context.deleteDatabase(databaseName)
            context.deleteDatabase(freshName)
        }
    }

    private fun assertTrustedPhysicalSchema(
        expectedHash: String = INFINITY_SCHEMA_V41_IDENTITY_HASH,
        checkCurrent: Boolean = true,
    ) {
        SQLiteDatabase.openDatabase(context.getDatabasePath(databaseName).path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val identity = db.rawQuery("SELECT identity_hash FROM room_master_table WHERE id=42", null).use { cursor ->
                check(cursor.moveToFirst())
                cursor.getString(0)
            }
            assertThat(identity).isEqualTo(expectedHash)
            if (checkCurrent) assertThat(db.hasCompleteCurrentRoomSchema(41, identity)).isTrue()
        }
    }

    private fun insertLegacyRows(db: SupportSQLiteDatabase) {
        db.execSQL("""INSERT INTO sessions(id,agent_id,title,unread,is_pinned,created_at,updated_at)
            VALUES ('session','legacy-agent','保留原始标题',2,1,10,20)""")
        db.execSQL("""INSERT INTO messages(id,session_id,role,content,created_at,parent_message_id)
            VALUES ('parent','session','user','父消息',11,NULL),('child','session','assistant','子消息',12,'parent')""")
        db.execSQL("""INSERT INTO state_board_versions(id,session_id,anchor_message_id,source,snapshot,created_at)
            VALUES (27,'session','child','TURN','{"fields":[]}',13)""")
        db.execSQL("""INSERT INTO vectors(id,session_id,content,embedding,start_message_id,end_message_id,created_at,metadata)
            VALUES ('vector','session','记忆',X'00FF80AB01000000','parent','child',14,'{"type":"memory"}')""")
        db.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES ('graph','session','图谱',15)")
        db.execSQL("""INSERT INTO kg_nodes(id,name,type,created_at,normalized_name,collection_id)
            VALUES ('first','甲','PERSON',16,'甲','graph'),('second','乙','PERSON',17,'乙','graph')""")
        db.execSQL("""INSERT INTO kg_edges(id,source_id,target_id,relation,weight,created_at,normalized_relation,collection_id)
            VALUES ('edge','first','second','相识',0.125,18,'相识','graph')""")
        db.execSQL("""INSERT INTO kg_evidence(id,edge_id,source_type,session_id,message_id,content_hash,task_id,created_at,workspace_document)
            VALUES ('evidence','edge','session','session','child','','test',19,0)""")
        db.execSQL("""INSERT INTO context_summaries(id,session_id,start_message_id,end_message_id,summary_content,created_at)
            VALUES ('summary','session','parent','child','旧摘要',20)""")
    }

    private fun SupportSQLiteDatabase.readRows(table: String, columns: List<String>): List<List<Any?>> {
        // 文本按原始 SQLite 字节读取，避免字符串解码掩盖差异。
        val projection = columns.joinToString { "CASE typeof(`$it`) WHEN 'text' THEN CAST(`$it` AS BLOB) ELSE `$it` END" }
        return query("SELECT $projection FROM `$table` ORDER BY rowid").use { it.values() }
    }

    private fun Cursor.values(): List<List<Any?>> = buildList {
        while (moveToNext()) {
            add(List(columnCount) { index ->
                when (getType(index)) {
                    Cursor.FIELD_TYPE_NULL -> null
                    Cursor.FIELD_TYPE_INTEGER -> getLong(index)
                    Cursor.FIELD_TYPE_FLOAT -> getDouble(index).toRawBits()
                    Cursor.FIELD_TYPE_BLOB -> getBlob(index).toList()
                    else -> getString(index)
                }
            })
        }
    }

    private fun SupportSQLiteDatabase.structure(): Map<String, List<List<Any?>>> {
        val tableNames = query("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
        return buildMap {
            for (table in tableNames) {
                put("$table columns", query("PRAGMA table_info(`$table`)").use { it.values() })
                val foreignKeys = query("PRAGMA foreign_key_list(`$table`)").use { it.values() }
                put("$table references", foreignKeys.groupBy { it.first() }.values.map { group ->
                    group.sortedBy { it[1] as Long }.map { it.drop(1) }.flatten()
                }.sortedBy { it.toString() })
                val indices = query("PRAGMA index_list(`$table`)").use { it.values() }.map { it.drop(1) }.sortedBy { it.first().toString() }
                put("$table indices", indices)
                for (index in indices) {
                    val name = index.first() as String
                    put("$table $name", query("PRAGMA index_xinfo(`$name`)").use { it.values() })
                }
            }
        }
    }

    private val oldTables = listOf("sessions", "messages", "state_board_versions", "vectors", "vectors_fts", "kg_collections",
        "kg_nodes", "kg_edges", "kg_evidence", "context_summaries")
}
