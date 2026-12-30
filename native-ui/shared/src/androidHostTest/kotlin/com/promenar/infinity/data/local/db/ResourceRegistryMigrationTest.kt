package com.promenar.infinity.data.local.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.files.UnifiedResourceRegistry
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.ExternalMountEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ResourceRegistryMigrationTest {
    @Test
    fun `v40 升级和重跑保留旧登记并合并同源目录的会话槽位`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "resource-registry-migration.db"
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "source").toFile()
        try {
            val workspace = WorkspaceEntity("shared", "shared", "主要目录", directory.canonicalPath, 1)
            val mount = ExternalMountEntity("mount", "参考资料", "real_path", directory.absolutePath, "reader", true, 2)
            fun open() = Room.databaseBuilder(context, InfinityDatabase::class.java, name)
                .addMigrations(MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44).allowMainThreadQueries().build()

            withDatabase(open()) { db ->
                db.workspaceDao().insert(workspace)
                db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
                db.sessionDao().insert(SessionEntity("writer", "agent", createdAt = 1, updatedAt = 1, workspaceId = workspace.id))
                db.sessionDao().insert(SessionEntity("reader", "agent", createdAt = 1, updatedAt = 1))
                db.externalMountDao().insert(mount)
            }
            SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlite ->
                for (table in listOf("resources", "resource_legacy_refs", "resource_source_claims", "session_resource_bindings", "resource_file_ops")) {
                    sqlite.execSQL("DROP TABLE $table")
                }
                sqlite.execSQL("UPDATE room_master_table SET identity_hash = ? WHERE id = 42", arrayOf(INFINITY_SCHEMA_V40_IDENTITY_HASH))
                // 测试从当前空库模拟 v40，重建当时尚无停用列的记忆表。
                sqlite.execSQL("DROP TABLE long_term_memories")
                sqlite.execSQL("CREATE TABLE IF NOT EXISTS `long_term_memories` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `source_agent_id` TEXT, `source_session_id` TEXT, `source_message_id` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `owner_session_id` TEXT, PRIMARY KEY(`id`))")
                sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_long_term_memories_updated_at` ON `long_term_memories` (`updated_at`)")
                sqlite.version = 40
            }
            withDatabase(open()) { db ->
                val registry = UnifiedResourceRegistry(db)
                val sqlite = db.openHelper.writableDatabase
                assertThat(sqlite.version).isEqualTo(44)
                MIGRATION_40_41.migrate(sqlite)
                registry.backfill()
                sqlite.query("SELECT COUNT(*) FROM resources").use {
                    check(it.moveToFirst())
                    assertThat(it.getInt(0)).isEqualTo(1)
                }
                assertThat(db.workspaceDao().getById(workspace.id)).isEqualTo(workspace)
                assertThat(db.externalMountDao().get(mount.id)).isEqualTo(mount)
                val primary = registry.bindings("writer").single()
                val attached = registry.bindings("reader").single()
                assertThat(primary.identity).isEqualTo(attached.identity)
                assertThat(primary.role).isEqualTo("primary")
                assertThat(primary.readOnly).isFalse()
                assertThat(attached.alias).isEqualTo("参考资料")
                assertThat(attached.role).isEqualTo("attachment")
                assertThat(attached.readOnly).isTrue()
                assertThat(attached.grantEpoch).isEqualTo(0L)
                db.externalMountDao().update(mount.copy(readOnly = false))
                assertThat(registry.bindings("reader").single().grantEpoch).isEqualTo(1L)
                assertThat(registry.bindings("reader").single().grantEpoch).isEqualTo(1L)
            }
        } finally {
            context.deleteDatabase(name)
            directory.deleteRecursively()
        }
    }

    @Test
    fun `项目移动持久占用阻止旧会话入口写入并记录待恢复状态`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java)
            .allowMainThreadQueries().build()
        withDatabase(database) { db ->
            val workspace = WorkspaceEntity("project", "project", "项目", "project", 1)
            db.workspaceDao().insert(workspace)
            db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
            val operation = com.promenar.infinity.data.files.ResourceFileOperations(db)
            val ref = com.promenar.infinity.domain.files.FileRef("workspace:project", "/")
            val destination = com.promenar.infinity.domain.files.FileRef("kb", "/project")
            var referenceBlocked = false
            val failure = runCatching {
                operation.move(ref, destination, projectId = workspace.id) { beginCleanup ->
                    beginCleanup()
                    referenceBlocked = runCatching {
                        db.sessionDao().insert(SessionEntity("new", "agent", createdAt = 2, updatedAt = 2, workspaceId = workspace.id))
                    }.isFailure
                    error("注入源清理失败")
                }
            }.exceptionOrNull()
            assertThat(failure?.message).isEqualTo("注入源清理失败")
            assertThat(referenceBlocked).isTrue()
            db.openHelper.writableDatabase.query("SELECT phase, source_uri, target_uri FROM resource_file_ops").use {
                check(it.moveToFirst())
                assertThat(it.getString(0)).isEqualTo("recovery_required")
                assertThat(it.getString(1)).isEqualTo("infinity://project/project/")
                assertThat(it.getString(2)).isEqualTo("infinity://knowledge/global/project")
            }
            assertThat(db.workspaceDao().getById(workspace.id)).isEqualTo(workspace)
        }
    }

    private suspend fun withDatabase(database: InfinityDatabase, block: suspend (InfinityDatabase) -> Unit) {
        try { block(database) } finally { database.close() }
    }

}
